package com.mangoloads.downloader;

import android.app.*;
import android.content.*;
import android.os.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.graphics.pdf.PdfRenderer;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.JSONObject;

public class TransferService extends Service {
 private static final String CHANNEL="newspapers";
 private static final int ACTIVE=100, DONE=101;
 private static final long LIMIT=500L*1024*1024;
 private final ExecutorService executor=Executors.newSingleThreadExecutor();
 private volatile boolean cancelled; private volatile HttpURLConnection current; private boolean busy;
 @Override public void onCreate(){super.onCreate();NotificationManager n=getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel(CHANNEL,"Newspaper downloads",NotificationManager.IMPORTANCE_LOW));}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i!=null && "cancel".equals(i.getAction())){cancelled=true;HttpURLConnection c=current;if(c!=null)c.disconnect();return START_NOT_STICKY;}
  if(busy)return START_NOT_STICKY;
  startForeground(ACTIVE,notification("Preparing download","Checking request",-1,true));
  if(i==null){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
  ArrayList<String> names=i.getStringArrayListExtra("names"),urls=i.getStringArrayListExtra("urls");String key=i.getStringExtra("key");i.removeExtra("key");
  if(names==null||urls==null||names.size()!=urls.size()||urls.isEmpty()){stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();return START_NOT_STICKY;}
  busy=true;cancelled=false;
  executor.execute(()->{int ok=0,fail=0;String last="";for(int j=0;j<urls.size()&&!cancelled;j++){
    String name=SourceParser.safeName(names.get(j));String src=urls.get(j);
    try{notifyProgress("Preparing "+name,(j+1)+" of "+urls.size(),-1);String code=SourceParser.code(src);
      String direct=code==null?src:resolve(code,key);
      transfer(direct,name);ok++;
    }catch(Exception e){fail++;last=e instanceof IOException && e.getMessage()!=null && e.getMessage().matches("^[A-Za-z0-9 ._-]{1,100}$")?e.getMessage():"Transfer failed"; }
  }
  String summary=ok+" saved, "+fail+" failed"+(cancelled?", cancelled":"")+(last.isEmpty()?"":". "+last);
  postNotification(DONE,notification("Download results",summary,-1,false));stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();});
  return START_NOT_STICKY;
 }
 private Notification notification(String title,String text,int progress,boolean ongoing){
  Intent open=new Intent(this,MainActivity.class);PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle(title).setContentText(text).setContentIntent(pi).setOngoing(ongoing).setOnlyAlertOnce(true).setStyle(new Notification.BigTextStyle().bigText(text));
  if(ongoing){b.setProgress(100,Math.max(0,progress),progress<0);Intent c=new Intent(this,TransferService.class).setAction("cancel");b.addAction(new Notification.Action.Builder(null,"Cancel",PendingIntent.getService(this,1,c,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build());}
  return b.build();
 }
 private void notifyProgress(String t,String s,int p){postNotification(ACTIVE,notification(t,s,p,true));}
 private void postNotification(int id,Notification notification){if(Build.VERSION.SDK_INT<33 || checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)getSystemService(NotificationManager.class).notify(id,notification);}
 private HttpURLConnection connect(String url)throws IOException{
  if(!SourceParser.https(url))throw new IOException("HTTPS URL required");
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(20000);c.setReadTimeout(60000);c.setRequestProperty("Accept-Encoding","identity");current=c;return c;
 }
 private String resolve(String code,String key)throws Exception{
  if(key==null||key.trim().isEmpty())throw new IOException("Authorized provider API key required");
  String address="https://devuploads.com/api/file/direct_link?key="+URLEncoder.encode(key,"UTF-8")+"&file_code="+code;
  HttpURLConnection c=connect(address);try{
   if(c.getResponseCode()!=200)throw new IOException("Provider authorization or API failed");
   ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>65536)throw new IOException("Provider response too large");out.write(b,0,n);}}
   JSONObject response=new JSONObject(out.toString("UTF-8"));if(response.optInt("status")!=200)throw new IOException("Provider did not authorize this file");
   String u=response.getJSONObject("result").getString("url");if(!SourceParser.https(u))throw new IOException("Provider returned no secure direct URL");return u;
  }finally{c.disconnect();current=null;}
 }
 private void transfer(String direct,String name)throws Exception{
  File temp=File.createTempFile("paper-", ".part", getCacheDir());Uri saved=null;
  try{
   String u=direct;HttpURLConnection c=null;
   for(int i=0;i<6;i++){if(cancelled)throw new IOException("Cancelled");c=connect(u);int code=c.getResponseCode();if(code==200)break;if(code>=300&&code<400){String loc=c.getHeaderField("Location");c.disconnect();c=null;if(loc==null)throw new IOException("Invalid redirect");u=new URI(u).resolve(loc).toString();}else{c.disconnect();throw new IOException("HTTP "+code);}}
   if(c==null)throw new IOException("Too many redirects");
   long expected=c.getContentLengthLong();if(expected>LIMIT){c.disconnect();throw new IOException("File exceeds limit");}
   long total=0,last=0;
   try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(temp)){
    byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){if(cancelled)throw new IOException("Cancelled");total+=n;if(total>LIMIT)throw new IOException("File exceeds limit");out.write(b,0,n);
     long now=SystemClock.elapsedRealtime();if(now-last>1000){last=now;notifyProgress("Downloading "+name,(total/1024)+" KiB",expected>0?(int)(total*100/expected):-1);}}
   }finally{c.disconnect();current=null;}
   if(expected>=0 && total!=expected)throw new IOException("Incomplete file");
   try(InputStream in=new FileInputStream(temp)){byte[] magic=new byte[5];if(in.read(magic)!=5||!Arrays.equals(magic,new byte[]{37,80,68,70,45}))throw new IOException("Response is not a PDF");}
   try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer pdf=new PdfRenderer(fd)){if(pdf.getPageCount()<1)throw new IOException("Empty PDF");}
   if(cancelled)throw new IOException("Cancelled");
   String file= name+" - "+java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))+".pdf";
   ContentValues values=new ContentValues();values.put(MediaStore.Downloads.DISPLAY_NAME,file);values.put(MediaStore.Downloads.MIME_TYPE,"application/pdf");values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Newspapers");values.put(MediaStore.Downloads.IS_PENDING,1);
   ContentResolver cr=getContentResolver();saved=cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);if(saved==null)throw new IOException("Cannot create output file");
   try(InputStream in=new FileInputStream(temp);OutputStream out=cr.openOutputStream(saved)){if(out==null)throw new IOException("Cannot write output file");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){if(cancelled)throw new IOException("Cancelled");out.write(b,0,n);}}
   values.clear();values.put(MediaStore.Downloads.IS_PENDING,0);if(cr.update(saved,values,null,null)!=1)throw new IOException("Cannot publish PDF");saved=null;
  }finally{if(saved!=null)getContentResolver().delete(saved,null,null);temp.delete();}
 }
 @Override public void onTimeout(int startId,int fgsType){cancelled=true;HttpURLConnection c=current;if(c!=null)c.disconnect();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 @Override public void onDestroy(){cancelled=true;HttpURLConnection c=current;if(c!=null)c.disconnect();executor.shutdownNow();super.onDestroy();}
}
