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
 private static final String CHANNEL="newspapers";private static final int ACTIVE=100,DONE=101;
 private static final long LIMIT=500L*1024*1024;
 static volatile boolean active;
 private final ExecutorService executor=Executors.newSingleThreadExecutor();
 private volatile boolean cancelled,userCancelled;private volatile HttpURLConnection current;
 private QueueStore store;
 @Override public void onCreate(){super.onCreate();store=new QueueStore(this);getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Newspaper downloads",NotificationManager.IMPORTANCE_LOW));}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public int onStartCommand(Intent i,int flags,int startId){
  if(i!=null&&"cancel".equals(i.getAction())){userCancelled=true;cancelled=true;HttpURLConnection c=current;if(c!=null)c.disconnect();if(!active)stopSelf();return START_NOT_STICKY;}
  if(active)return START_STICKY;
  startForeground(ACTIVE,notification("Preparing newspapers","Checking saved queue",-1,true));
  active=true;cancelled=false;userCancelled=false;
  String key=i==null?"":i.getStringExtra("key");if(i!=null)i.removeExtra("key");
  ArrayList<String> names=i==null?null:i.getStringArrayListExtra("names"),urls=i==null?null:i.getStringArrayListExtra("urls");
  String date=i==null?null:i.getStringExtra("date");boolean retry=i!=null&&i.getBooleanExtra("retry",false);
  executor.execute(()->runQueue(names,urls,date,retry,key));return START_STICKY;
 }
 private void runQueue(ArrayList<String> names,ArrayList<String> urls,String date,boolean retry,String key){
  int ok=0,fail=0,action=0,skip=0;
  try{
   File[] stale=getCacheDir().listFiles((dir,name)->name.startsWith("paper-")&&name.endsWith(".part"));if(stale!=null)for(File f:stale)f.delete();
   if(retry)store.retry();
   if(names!=null&&urls!=null&&names.size()==urls.size()&&!urls.isEmpty()&&date!=null)skip=urls.size()-store.add(names,urls,date);
   for(QueueStore.Task t:store.all()){
    if(cancelled)break;
    if(!QueueStore.pending(t))continue;
    if(QueueStore.published(this,t)){t.state=QueueStore.DONE;t.error="";store.update(t);ok++;continue;}
    QueueStore.discardUnpublished(this,t);t.uri="";t.state=QueueStore.RUNNING;t.error="";store.update(t);
    String code=SourceParser.code(t.url);
    if(code!=null&&(key==null||key.trim().isEmpty())){t.state=QueueStore.ACTION;t.error="Authorized provider API key required";store.update(t);action++;continue;}
    try{
      for(int attempt=0;;attempt++){
       try{checkCancelled();notifyProgress("Preparing "+t.name,"Attempt "+(attempt+1),-1);String direct=code==null?t.url:resolve(code,key);transfer(direct,t);break;}
       catch(Retryable e){if(attempt>=2||cancelled)throw e;notifyProgress("Waiting to retry",t.name,-1);long delay=Math.max(e.delay,5000L*(attempt+1));if(delay>60000)throw new IOException("Server requested a later retry");waitDelay(delay);}
       catch(SocketTimeoutException|UnknownHostException|ConnectException e){if(attempt>=2||cancelled)throw e;notifyProgress("Waiting for network",t.name,-1);waitDelay(5000L*(attempt+1));}
      }
      t.state=QueueStore.DONE;t.error="";store.update(t);ok++;
    }catch(Exception e){
      if(cancelled){t.state=userCancelled?QueueStore.CANCELLED:QueueStore.QUEUED;t.error=userCancelled?"Cancelled":"Interrupted";}
      else if(e instanceof AccessRequired){t.state=QueueStore.ACTION;t.error="Provider authorization or interaction required";action++;}
      else{t.state=QueueStore.FAILED;t.error=message(e);fail++;}
      store.update(t);
    }
   }
   if(userCancelled)for(QueueStore.Task t:store.all())if(QueueStore.pending(t)){t.state=QueueStore.CANCELLED;t.error="Cancelled";store.update(t);}
  }catch(Exception e){fail++;}
  finally{
   String summary=ok+" saved, "+fail+" failed, "+action+" action required, "+skip+" duplicates skipped"+(cancelled?", interrupted":"");
   postNotification(DONE,notification("Download results",summary,-1,false));
   new Handler(Looper.getMainLooper()).post(()->{stopForeground(STOP_FOREGROUND_REMOVE);active=false;stopSelf();});
  }
 }
 private static String message(Exception e){if(e instanceof SocketTimeoutException||e instanceof UnknownHostException||e instanceof ConnectException)return "Network unavailable or timed out";String m=e.getMessage();return e instanceof IOException&&m!=null&&m.matches("^[A-Za-z0-9 ._-]{1,100}$")?m:"Transfer failed";}
 private void checkCancelled()throws IOException{if(cancelled||Thread.currentThread().isInterrupted())throw new IOException("Cancelled");}
 private void waitDelay(long millis)throws Exception{long end=SystemClock.elapsedRealtime()+millis;while(SystemClock.elapsedRealtime()<end){checkCancelled();Thread.sleep(Math.min(250,Math.max(1,end-SystemClock.elapsedRealtime())));}}
 private static final class Retryable extends IOException{final long delay;Retryable(int status,long delay){super("HTTP "+status);this.delay=delay;}}
 private static final class AccessRequired extends IOException{AccessRequired(){super("Provider authorization required");}}
 private void checkStatus(HttpURLConnection c,int status)throws IOException{
  if(status==401||status==403)throw new AccessRequired();
  if(Edition.retryable(status)){long delay=0;String retry=c.getHeaderField("Retry-After");if(retry!=null){try{delay=Math.multiplyExact(Long.parseLong(retry),1000L);}catch(Exception e){delay=61000;}}throw new Retryable(status,delay);}
  if(status!=200)throw new IOException("HTTP "+status);
 }
 private Notification notification(String title,String content,int progress,boolean ongoing){
  PendingIntent pi=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(ongoing?android.R.drawable.stat_sys_download:android.R.drawable.stat_sys_download_done).setContentTitle(title).setContentText(content).setContentIntent(pi).setOngoing(ongoing).setOnlyAlertOnce(true).setStyle(new Notification.BigTextStyle().bigText(content));
  if(ongoing){b.setProgress(100,Math.max(0,progress),progress<0);Intent c=new Intent(this,TransferService.class).setAction("cancel");b.addAction(new Notification.Action.Builder(null,"Cancel",PendingIntent.getService(this,1,c,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build());}return b.build();
 }
 private void notifyProgress(String t,String s,int p){postNotification(ACTIVE,notification(t,s,p,true));}
 private void postNotification(int id,Notification n){if(Build.VERSION.SDK_INT<33||checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)getSystemService(NotificationManager.class).notify(id,n);}
 private HttpURLConnection connect(String url)throws IOException{
  checkCancelled();if(!SourceParser.https(url))throw new IOException("HTTPS URL required");
  HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(20000);c.setReadTimeout(60000);c.setRequestProperty("Accept-Encoding","identity");current=c;return c;
 }
 private String resolve(String code,String key)throws Exception{
  String address="https://devuploads.com/api/file/direct_link?key="+URLEncoder.encode(key,"UTF-8")+"&file_code="+code;
  HttpURLConnection c=connect(address);try{
   int status=c.getResponseCode();checkStatus(c,status);
   ByteArrayOutputStream out=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){checkCancelled();if(out.size()+n>65536)throw new IOException("Provider response too large");out.write(b,0,n);}}
   JSONObject response=new JSONObject(out.toString("UTF-8"));if(response.optInt("status")!=200)throw new AccessRequired();
   String u=response.getJSONObject("result").optString("url");if(!SourceParser.https(u))throw new AccessRequired();return u;
  }finally{c.disconnect();current=null;}
 }
 private void transfer(String direct,QueueStore.Task t)throws Exception{
  File temp=File.createTempFile("paper-",".part",getCacheDir());Uri saved=null;HttpURLConnection c=null;
  try{
   String u=direct;
   for(int i=0;i<6;i++){c=connect(u);int status=c.getResponseCode();if(status==200)break;if(status>=300&&status<400){String loc=c.getHeaderField("Location");c.disconnect();c=null;current=null;if(loc==null)throw new IOException("Invalid redirect");u=new URI(u).resolve(loc).toString();}else checkStatus(c,status);}
   if(c==null)throw new IOException("Too many redirects");
   long expected=c.getContentLengthLong();if(expected>LIMIT)throw new IOException("File exceeds limit");
   String mime=c.getContentType();if(mime!=null&&(mime.toLowerCase(Locale.ROOT).startsWith("text/")||mime.toLowerCase(Locale.ROOT).contains("html")))throw new AccessRequired();
   long total=0,last=0;try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(temp)){
    byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){checkCancelled();total+=n;if(total>LIMIT)throw new IOException("File exceeds limit");out.write(b,0,n);
     long now=SystemClock.elapsedRealtime();if(now-last>1000){last=now;notifyProgress("Downloading "+t.name,(total/1024)+" KiB",expected>0?(int)Math.min(100,total*100/expected):-1);}}
   }
   c.disconnect();c=null;current=null;
   if(expected>=0&&total!=expected)throw new Retryable(503,0);
   notifyProgress("Verifying PDF",t.name,-1);
   try(InputStream in=new FileInputStream(temp)){byte[] magic=new byte[5];if(in.read(magic)!=5||!Arrays.equals(magic,new byte[]{37,80,68,70,45}))throw new IOException("Response is not a PDF");}
   try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer pdf=new PdfRenderer(fd)){if(pdf.getPageCount()<1)throw new IOException("Empty PDF");}
   checkCancelled();
   ContentValues values=new ContentValues();values.put(MediaStore.Downloads.DISPLAY_NAME,Edition.filename(t.name,t.date,t.id));values.put(MediaStore.Downloads.MIME_TYPE,"application/pdf");values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/Newspapers");values.put(MediaStore.Downloads.IS_PENDING,1);
   ContentResolver cr=getContentResolver();saved=cr.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);if(saved==null)throw new IOException("Cannot create output file");
   t.uri=saved.toString();store.update(t);
   try(InputStream in=new FileInputStream(temp);OutputStream out=cr.openOutputStream(saved)){if(out==null)throw new IOException("Cannot write output file");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){checkCancelled();out.write(b,0,n);}}
   checkCancelled();values.clear();values.put(MediaStore.Downloads.IS_PENDING,0);if(cr.update(saved,values,null,null)!=1)throw new IOException("Cannot publish PDF");saved=null;
  }finally{if(c!=null)c.disconnect();current=null;if(saved!=null){try{getContentResolver().delete(saved,null,null);}catch(Exception ignored){}t.uri="";store.update(t);}temp.delete();}
 }
 @Override public void onTimeout(int startId,int fgsType){cancelled=true;HttpURLConnection c=current;if(c!=null)c.disconnect();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 @Override public void onDestroy(){cancelled=true;HttpURLConnection c=current;if(c!=null)c.disconnect();executor.shutdownNow();active=false;super.onDestroy();}
}
