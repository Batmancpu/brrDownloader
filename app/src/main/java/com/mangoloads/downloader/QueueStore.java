package com.mangoloads.downloader;
import android.content.*;
import org.json.*;
import java.time.*;
import java.util.*;
final class QueueStore {
 static final String P="queue_v3";
 static synchronized void set(Context c,LocalDate d,String code,String source,String state,String detail){
  SharedPreferences p=c.getSharedPreferences(P,0);String id=Edition.id(d,code);try{
   JSONObject j=new JSONObject().put("date",d.toString()).put("code",code).put("source",source).put("state",state).put("detail",detail).put("updated",System.currentTimeMillis());
   if(!p.edit().putString(id,j.toString()).commit())throw new IllegalStateException("Queue write failed");
  }catch(JSONException e){throw new IllegalStateException(e);}
  Logbook.event(c,"QUEUE",d+" "+code+" "+source+" "+state+" "+detail);
 }
 static synchronized String state(Context c,LocalDate d,String code){try{return new JSONObject(c.getSharedPreferences(P,0).getString(Edition.id(d,code),"{}")).optString("state");}catch(Exception e){return "";}}
 static String display(String state){return switch(state){
  case "DONE" -> "Ready to read";case "CHECKING" -> "Looking for edition";case "DOWNLOADING" -> "Downloading";
  case "SAVING" -> "Saving PDF";case "SOURCE_REQUIRED" -> "Source needed";case "ACTION_REQUIRED" -> "Manual access required";case "UNAVAILABLE" -> "Edition not available";
  case "RETRY_LATER" -> "Try again later";case "INTERRUPTED" -> "Interrupted"; case "FAILED" -> "Could not save";default -> state;
 };}
 static synchronized String summary(Context c,int max){List<JSONObject> all=new ArrayList<>();for(Object v:c.getSharedPreferences(P,0).getAll().values())try{all.add(new JSONObject(String.valueOf(v)));}catch(Exception ignored){}
  all.sort((a,b)->Long.compare(b.optLong("updated"),a.optLong("updated")));StringBuilder s=new StringBuilder();for(int i=0;i<Math.min(max,all.size());i++){JSONObject j=all.get(i);s.append(j.optString("date")).append("  ").append(Edition.name(j.optString("code"))).append("  ").append(display(j.optString("state"))).append(" · ").append(j.optString("detail")).append('\n');}return s.length()==0?"No downloads yet.":s.toString();}
}
