package com.mangoloads.downloader;
import java.net.URI;
import java.util.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
final class SourceParser {
 record Entry(String code,String url,boolean direct) {}
 static boolean https(String value){try{URI u=URI.create(value);return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443);}catch(Exception e){return false;}}
 static boolean sameOrigin(String first,String second){
  try{return https(first)&&https(second)&&URI.create(first).getHost().equalsIgnoreCase(URI.create(second).getHost());}catch(Exception e){return false;}
 }
 static boolean pdfUrl(String value){try{return https(value)&&URI.create(value).getPath().toLowerCase(Locale.ROOT).endsWith(".pdf");}catch(Exception e){return false;}}
 static boolean officialHinduHost(String value){
  try{String h=URI.create(value).getHost().toLowerCase(Locale.ROOT);return h.equals("thehindu.com")||h.endsWith(".thehindu.com");}catch(Exception e){return false;}
 }
 static boolean restrictedHost(String value){try{String h=URI.create(value).getHost();return h!=null&&(h.equalsIgnoreCase("devuploads.com")||h.toLowerCase(Locale.ROOT).endsWith(".devuploads.com"));}catch(Exception e){return false;}}
 static boolean actionLabel(String text){String t=text.trim().toLowerCase(Locale.ROOT);return t.equals("open")||t.equals("download")||t.equals("download pdf")||t.equals("read")||t.equals("click here")||t.equals("pdf")||t.equals("link");}
 static String publication(Element a){
  String c=Edition.identify(a.text());if(c!=null)return c;
  c=Edition.identify(a.attr("title")+" "+a.attr("aria-label"));if(c!=null)return c;
  Element p=a.parent();
  for(int depth=0;depth<5&&p!=null;depth++,p=p.parent()){
   if(p.text().length()>900)break;
   c=Edition.identify(p.text());if(c!=null)return c;
   for(Element image:p.select("img[alt],img[title]")){c=Edition.identify(image.attr("alt")+" "+image.attr("title"));if(c!=null)return c;}
   Element previous=p.previousElementSibling();
   if(previous!=null&&previous.text().length()<130){c=Edition.identify(previous.text());if(c!=null)return c;}
  }
  return null;
 }
 static List<Entry> parse(String html,String url,boolean official){
  if(!https(url))throw new IllegalArgumentException("HTTPS required");
  Document doc=Jsoup.parse(html,url);LinkedHashMap<String,Entry> out=new LinkedHashMap<>();
  for(Element a:doc.select("a[href]")){
   String u=a.absUrl("href");if(!https(u))continue;
   boolean restricted=restrictedHost(u),direct=!restricted&&(pdfUrl(u)||(official&&(a.hasAttr("download")||"download".equalsIgnoreCase(a.text().trim()))));
   if(!restricted&&!direct)continue;
   String code=publication(a);if(official){code=null;Element card=a.parent();for(int depth=0;depth<4&&card!=null;depth++,card=card.parent()){String s=card.text();if(s.length()>250||s.toLowerCase(Locale.ROOT).contains("lucknow"))break;if(java.util.regex.Pattern.compile("(?i)\\bDelhi\\b").matcher(s).find()){code="TP";break;}}}if(code==null)continue;
   Entry next=new Entry(code,u,direct);Entry old=out.get(code);
   if(old==null||(!old.direct()&&direct))out.put(code,next);
  }
  return new ArrayList<>(out.values());
 }
 static String firstUrl(String text){if(text==null)return null;java.util.regex.Matcher m=java.util.regex.Pattern.compile("https://[^\\s<>]+").matcher(text);while(m.find()){String s=m.group().replaceAll("[),.;]+$","");if(https(s))return s;}return null;}
}
