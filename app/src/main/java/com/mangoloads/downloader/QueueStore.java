package com.mangoloads.downloader;
import android.content.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.database.Cursor;
import org.json.*;
import java.util.*;
final class QueueStore {
 static final String PREF="queue_v2";
 static final String QUEUED="QUEUED", RUNNING="RUNNING", DONE="DONE", FAILED="FAILED", ACTION="ACTION_REQUIRED", CANCELLED="CANCELLED";
 final android.content.SharedPreferences prefs;
 QueueStore(Context c){prefs=c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
 static final class Task {
  String id,name,url,date,state,uri,error;
  Task(String name,String url,String date){this.name=name;this.url=url;this.date=date;id=Edition.id(date,url);state=QUEUED;uri="";error="";}
  Task(JSONObject j)throws JSONException{id=j.getString("id");name=j.getString("name");url=j.getString("url");date=j.getString("date");state=j.getString("state");uri=j.optString("uri");error=j.optString("error");}
  JSONObject json()throws JSONException{return new JSONObject().put("id",id).put("name",name).put("url",url).put("date",date).put("state",state).put("uri",uri).put("error",error);}
 }
 synchronized List<Task> all(){try{JSONArray a=new JSONArray(prefs.getString("tasks","[]"));List<Task> out=new ArrayList<>();for(int i=0;i<a.length();i++)out.add(new Task(a.getJSONObject(i)));return out;}catch(JSONException e){throw new IllegalStateException("Queue unreadable",e);}}
 synchronized void save(List<Task> a){try{JSONArray j=new JSONArray();for(Task t:a)j.put(t.json());if(!prefs.edit().putString("tasks",j.toString()).commit())throw new IllegalStateException("Queue could not be saved");}catch(JSONException e){throw new IllegalStateException(e);}}
 synchronized void update(Task task){List<Task> a=all();for(int i=0;i<a.size();i++)if(a.get(i).id.equals(task.id)){a.set(i,task);save(a);return;}throw new IllegalStateException("Task missing");}
 synchronized int add(List<String> names,List<String> urls,String date){List<Task> a=all();Set<String> ids=new HashSet<>();for(Task t:a)ids.add(t.id);int n=0;for(int i=0;i<urls.size();i++){Task t=new Task(SourceParser.safeName(names.get(i)),urls.get(i),date);if(ids.add(t.id)){a.add(t);n++;}}save(a);return n;}
 synchronized void retry(){List<Task> a=all();for(Task t:a)if(FAILED.equals(t.state)||ACTION.equals(t.state)||CANCELLED.equals(t.state)||RUNNING.equals(t.state)){t.state=QUEUED;t.error="";}save(a);}
 static boolean pending(Task t){return QUEUED.equals(t.state)||RUNNING.equals(t.state);}
 static boolean published(Context c,Task t){
  if(t.uri.isEmpty())return false;
  try(Cursor q=c.getContentResolver().query(Uri.parse(t.uri),new String[]{MediaStore.Downloads.IS_PENDING,MediaStore.Downloads.SIZE},null,null,null)){return q!=null&&q.moveToFirst()&&q.getInt(0)==0&&q.getLong(1)>0;}catch(Exception e){return false;}
 }
 static void discardUnpublished(Context c,Task t){
  if(t.uri.isEmpty())return;
  Uri u=Uri.parse(t.uri);
  try(Cursor q=c.getContentResolver().query(u,new String[]{MediaStore.Downloads.IS_PENDING},null,null,null)){if(q!=null&&q.moveToFirst()&&q.getInt(0)==1)c.getContentResolver().delete(u,null,null);}catch(Exception ignored){}
 }
}
