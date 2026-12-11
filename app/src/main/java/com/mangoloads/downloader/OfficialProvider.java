package com.mangoloads.downloader;

import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

/** Only publisher-exposed, unauthenticated full-issue download links. */
final class OfficialProvider {
 record Candidate(String url,int expectedPages) {}
 static String origin(String code){
  if("JL".equals(code))return "https://epaper.journeyline.in";
  if("EAT".equals(code))return "https://epaper.earlytimes.in";
  return null;
 }
 static String editionUrl(String code,LocalDate date){String origin=origin(code);return origin==null?null:origin+"/edition/"+date;}
 static boolean pdfAllowed(String code,String url){
  String origin=origin(code);if(origin==null||!SourceParser.sameOrigin(origin,url))return false;
  try{return URI.create(url).getPath().matches("/files/[A-Za-z0-9_-]+/v[0-9]+/edition\\.pdf");}catch(Exception e){return false;}
 }
 private static boolean titleMatches(String title,String expectedDate){
  // The same publisher can rotate its title to a different date at midnight.
  String normalized=title.replaceAll("[\\s\\p{Z}]+"," ");
  return java.util.regex.Pattern.compile("(?i)(?<![0-9])"+java.util.regex.Pattern.quote(expectedDate)+"(?![0-9])").matcher(normalized).find();
 }
 static Candidate parse(String code,LocalDate date,String html){
  String base=editionUrl(code,date);if(base==null)return null;
  Document doc=Jsoup.parse(html,base);
  String expectedDate=date.format(DateTimeFormatter.ofPattern("d MMMM uuuu",Locale.ENGLISH));
  String title=doc.title()+" "+doc.select("h1").text();
  String name="JL".equals(code)?"journey line":"early times";
  if(!title.toLowerCase(Locale.ROOT).contains(name)||!titleMatches(title,expectedDate))return null;
  for(Element a:doc.select("a[href]")){
   String label=a.text().trim().toLowerCase(Locale.ROOT);
   if(!label.equals("download the pdf")&&!label.equals("download pdf"))continue;
   String url=a.absUrl("href");
   if(!pdfAllowed(code,url))continue;
   // The public reader identifies a full edition. Only use an exact page count
   // when it is published in the page, never assume every issue has 12 pages.
   int pages=0;java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)main edition\\s*[·|–-]\\s*(\\d{1,3})\\s+pages").matcher(doc.text());
   if(m.find())pages=Integer.parseInt(m.group(1));
   return new Candidate(url,pages);
  }
  return null;
 }
}
