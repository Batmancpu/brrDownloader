package com.mangoloads.downloader;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
final class Edition {
 static final ZoneId ZONE=ZoneId.of("Asia/Kolkata");
 static final String[] CODES={"TH","IE","ET","TOI","BL","BS","FE","MNT","TP","FPJ","TS","JL","EAT"};
 static final String[] NAMES={"The Hindu","The Indian Express","The Economic Times","The Times of India","BusinessLine","Business Standard","Financial Express","Mint","The Pioneer","Free Press Journal","The Statesman","Journey Line","Early Times"};
 static LocalDate today(){return LocalDate.now(ZONE);}
 static String name(String code){for(int i=0;i<CODES.length;i++)if(CODES[i].equals(code))return NAMES[i];return "Unidentified publication";}
 static String identify(String text){
  String s=text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+"," ").trim();
  if(s.isEmpty())return null;
  String[] aliases={"\\b(?:the hindu|hindu|th)\\b","\\b(?:the indian express|indian express|ie)\\b","\\b(?:the economic times|economic times|et)\\b","\\b(?:the times of india|times of india|toi)\\b","\\b(?:businessline|business line|bl)\\b","\\b(?:business standard|bs)\\b","\\b(?:financial express|fe)\\b","\\b(?:live mint|livemint|mint|mnt)\\b","\\b(?:the pioneer|pioneer|tp)\\b","\\b(?:free press journal|fpj)\\b","\\b(?:the statesman|statesman|ts)\\b","\\b(?:journey line|jl)\\b","\\b(?:early times|eat)\\b"};
  String found=null;
  for(int i=0;i<aliases.length;i++)if(Pattern.compile(aliases[i]).matcher(s).find()){
   if(found!=null)return null;found=CODES[i];
  }
  return found;
 }
 static LocalDate fromText(String text,LocalDate reference){
  Matcher m=Pattern.compile("(?<![0-9])([0-9]{1,2})\\s*[/.-]\\s*([0-9]{1,2})(?:\\s*[/.-]\\s*([0-9]{4}))?(?![0-9])").matcher(text);
  if(m.find())try{return LocalDate.of(m.group(3)==null?reference.getYear():Integer.parseInt(m.group(3)),Integer.parseInt(m.group(2)),Integer.parseInt(m.group(1)));}catch(Exception ignored){}
  Matcher longDate=Pattern.compile("(?i)\\b([0-9]{1,2}) (January|February|March|April|May|June|July|August|September|October|November|December) ([0-9]{4})\\b").matcher(text);
  if(longDate.find())try{return LocalDate.parse(longDate.group(),DateTimeFormatter.ofPattern("d MMMM uuuu",Locale.ENGLISH));}catch(Exception ignored){}
  return null;
 }
 static String id(LocalDate d,String code){if(!Arrays.asList(CODES).contains(code)&&!"UNK".equals(code))throw new IllegalArgumentException();return d+"_"+code;}
 static String filename(LocalDate d,String code,String source){if(!code.matches("[A-Z]{2,4}")||!source.matches("[A-Z0-9]{2,5}"))throw new IllegalArgumentException();return d.format(DateTimeFormatter.ofPattern("dd_MM_uuuu",Locale.ROOT))+"_"+code+"_"+source+".pdf";}
 static String legacyFilename(LocalDate d,String code,String source){return filename(d,code,source).replaceFirst("^([0-9]{2})_([0-9]{2})_([0-9]{4})_", "$1$2$3_");}
 static boolean retryable(int status){return status==408||status==429||status==500||status==502||status==503||status==504;}
}
