package com.mangoloads.downloader;
import java.time.*;
import java.net.URI;
import java.util.regex.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
final class Edition {
 static String today(){return LocalDate.now(ZoneId.of("Asia/Kolkata")).toString();}
 static String from(String url,String heading){
   try{
    String[] parts=URI.create(url).getPath().split("/");
    int year=Integer.parseInt(parts[1]),month=Integer.parseInt(parts[2]);
    Matcher m=Pattern.compile("(?<![0-9])([0-9]{1,2})\\s*[/.-]\\s*([0-9]{1,2})(?![0-9])").matcher(heading);
    if(m.find() && Integer.parseInt(m.group(2))==month)return LocalDate.of(year,month,Integer.parseInt(m.group(1))).toString();
    String slug=parts[3].replace(".html","");
    for(String suffix:new String[]{String.format(java.util.Locale.ROOT,"%02d",month),Integer.toString(month)}){
      if(slug.endsWith(suffix)){String day=slug.substring(0,slug.length()-suffix.length());if(day.matches("[0-9]{1,2}"))return LocalDate.of(year,month,Integer.parseInt(day)).toString();}
    }
    if(slug.matches("[0-9]{1,2}"))return LocalDate.of(year,month,Integer.parseInt(slug)).toString();
   }catch(Exception ignored){}
   return "";
 }
 static String id(String date,String url){
   try{String code=SourceParser.code(url);byte[] b=MessageDigest.getInstance("SHA-256").digest((date+"\n"+(code==null?url:code)).getBytes(StandardCharsets.UTF_8));StringBuilder s=new StringBuilder();for(byte x:b)s.append(String.format(java.util.Locale.ROOT,"%02x",x&255));return s.toString();}
   catch(Exception e){throw new IllegalStateException(e);}
 }
 static boolean retryable(int status){return status==408||status==429||status==500||status==502||status==503||status==504;}
 static String filename(String name,String date,String id){return SourceParser.safeName(name)+" - "+date+" - "+id.substring(0,10)+".pdf";}
}
