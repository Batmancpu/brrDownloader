package com.mangoloads.downloader;

import java.net.URI;
import java.util.*;
import java.util.regex.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;

final class SourceParser {
 static final String BLOG="epaperwala11.blogspot.com";
 record Entry(String name,String url) {}
 static boolean https(String value) {
   try { URI u=URI.create(value); return "https".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null && u.getUserInfo()==null && (u.getPort()==-1 || u.getPort()==443); }
   catch(Exception e){return false;}
 }
 static boolean daily(String s) {
   try { URI u=URI.create(s); return https(s) && BLOG.equalsIgnoreCase(u.getHost()) && u.getPath().matches("/[0-9]{4}/[0-9]{2}/[^/]+[.]html"); }
   catch(Exception e){return false;}
 }
 static String code(String s) {
   try { URI u=URI.create(s); if(!https(s) || !("devuploads.com".equalsIgnoreCase(u.getHost()) || "www.devuploads.com".equalsIgnoreCase(u.getHost())))return null;
     Matcher m=Pattern.compile("^/([a-zA-Z0-9]{12})(?:/[^/]*)?/?$").matcher(u.getPath());return m.matches()?m.group(1):null;
   } catch(Exception e){return null;}
 }
 static List<Entry> parse(String html,String url){
   if(!daily(url))throw new IllegalArgumentException("Unsupported source");
   Document doc=Jsoup.parse(html,url);
   LinkedHashMap<String,Entry> out=new LinkedHashMap<>();
   for(Element a:doc.select("a[href]")){
     String link=a.absUrl("href");String code=code(link);if(code==null)continue;
     String name=a.text().trim();
     if(name.isEmpty() || name.matches("(?i)(download|click here|download now|pdf|link|download pdf|download here)")){
       Element p=a.parent();
       for(int i=0;i<3 && p!=null;i++,p=p.parent()){
         String t=p.text().replaceAll("(?i)download(?: now| pdf| here)?|click here","").trim();
         if(!t.isEmpty() && t.length()<=100){name=t;break;}
       }
     }
     if(name.isEmpty() || name.length()>100 || name.matches("(?i)download.*|click here"))name="Newspaper "+(out.size()+1);
     out.putIfAbsent(code,new Entry(name,link));
   }
   return new ArrayList<>(out.values());
 }
 static String safeName(String s){
   String v=s.replaceAll("[^\\p{L}\\p{N} ._-]","_").replaceAll("^[. ]+|[. ]+$","").trim();
   if(v.isEmpty())v="Newspaper";
   return v.substring(0,Math.min(100,v.length()));
 }
}
