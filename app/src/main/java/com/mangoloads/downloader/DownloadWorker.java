package com.mangoloads.downloader;
import android.content.*;
import android.app.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import android.os.SystemClock;
import androidx.work.*;
import java.io.*;
import java.net.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.ReentrantLock;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;

public class DownloadWorker extends Worker {
 private static final String CHANNEL="downloads_v3";private static final int PROGRESS=303,FINAL=304;private static final long MAX=500L*1024*1024;
 private static final ReentrantLock LOCK=new ReentrantLock();
 private final Context c;private final long started=SystemClock.elapsedRealtime();private volatile HttpURLConnection active;
 public DownloadWorker(Context context,WorkerParameters params){super(context,params);c=context.getApplicationContext();}
 static Constraints constraints(Context c){return new Constraints.Builder().setRequiredNetworkType(Prefs.wifi(c)?NetworkType.UNMETERED:NetworkType.CONNECTED).build();}
 static void schedule(Context c){WorkManager wm=WorkManager.getInstance(c);if(!Prefs.automatic(c)){wm.cancelUniqueWork("daily-v3");return;}
  PeriodicWorkRequest r=new PeriodicWorkRequest.Builder(DownloadWorker.class,30,TimeUnit.MINUTES).setConstraints(constraints(c)).setInputData(new Data.Builder().putString("mode","daily").build()).build();wm.enqueueUniquePeriodicWork("daily-v3",ExistingPeriodicWorkPolicy.UPDATE,r);
 }
 static boolean now(Context c,String url,String paper,LocalDate date){Data.Builder d=new Data.Builder().putString("mode","manual").putString("date",date.toString());try{if(url!=null)d.putString("sealed_link",BrowserQueue.seal(url));}catch(Exception e){Logbook.error(c,"MANUAL_LINK_SEAL_FAILED",e);return false;}if(paper!=null)d.putString("paper",paper);
  OneTimeWorkRequest r=new OneTimeWorkRequest.Builder(DownloadWorker.class).setConstraints(constraints(c)).setInputData(d.build()).setBackoffCriteria(BackoffPolicy.EXPONENTIAL,30,TimeUnit.SECONDS).build();
  WorkManager.getInstance(c).enqueueUniqueWork("manual-v3",ExistingWorkPolicy.APPEND_OR_REPLACE,r);return true;
 }
 @Override public Result doWork(){
  if(!LOCK.tryLock())return Result.retry();boolean manual="manual".equals(getInputData().getString("mode"));
  try{
   LocalDate today=Edition.today();if(manual&&getInputData().getString("date")!=null)today=LocalDate.parse(getInputData().getString("date"));int hour=ZonedDateTime.now(Edition.ZONE).getHour();
   if(!manual&&(!Prefs.automatic(c)||hour<Prefs.start(c)||hour>=Prefs.end(c)))return Result.success();
   if(!Folder.ready(c)){Logbook.event(c,"FOLDER_REQUIRED","");if(manual)post(FINAL,"Choose your newspaper folder","Open Settings to grant access.",-1,false);return Result.success();}
   if(Prefs.selected(c).isEmpty()&&getInputData().getString("paper")==null){post(FINAL,"Choose newspapers","Select your preferred publications in Settings.",-1,false);return Result.success();}
   if(manual)try{setForegroundAsync(new ForegroundInfo(PROGRESS,notification("Checking newspapers","Preparing selected editions",-1,true),ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)).get(10,TimeUnit.SECONDS);}catch(Exception e){Logbook.error(c,"FOREGROUND_UNAVAILABLE",e);}
   Logbook.event(c,"WORK_START",(manual?"manual":"scheduled")+" "+today+" attempt="+getRunAttemptCount());
   Set<String> selected=Prefs.selected(c);Set<String> saved=new HashSet<>();Set<String> attempted=new HashSet<>();
   for(String paper:selected)if(already(today,paper))saved.add(paper);
   String supplied=null,sealed=getInputData().getString("sealed_link"),manualPaper=getInputData().getString("paper");if(sealed!=null)supplied=BrowserQueue.open(sealed);
   if(supplied!=null&&manualPaper!=null){selected=Collections.singleton(manualPaper);saved.retainAll(selected);attempted.add(manualPaper);if(fetchPdf(today,manualPaper,"MAN",supplied))saved.add(manualPaper);}
   else if(supplied!=null){
    discover(supplied,today,"EPW",selected,saved,attempted,false);
   }else{
    for(String code:new String[]{"JL","EAT"})if(selected.contains(code)&&!saved.contains(code)&&!isStopped()){attempted.add(code);if(officialPdf(today,code))saved.add(code);}
    PrivateProfile p=PrivateProfile.load(c);
    Set<String> privateSelected=new HashSet<>(selected);privateSelected.remove("JL");privateSelected.remove("EAT");privateSelected.remove("TH");privateSelected.removeAll(saved);
    if(p!=null&&!privateSelected.isEmpty()){discover(p.url(today),today,p.source,privateSelected,saved,attempted,false);}
    else if(p==null)Logbook.event(c,"PRIVATE_LOCKED","automatic source unavailable");
    // Undated experimental publisher discovery is not an automatic source.
   }
   for(String paper:selected)if(!saved.contains(paper)&&!attempted.contains(paper))QueueStore.set(c,today,paper,"NA","SOURCE_REQUIRED","Import an authorized PDF or connect an approved source");for(String paper:saved)BrowserQueue.remove(c,today,paper);
   Logbook.event(c,"WORK_END","saved="+saved.size()+" attempted="+attempted.size());
   if(manual||!attempted.isEmpty()){int handoffs=BrowserQueue.list(c,today).size();if(manual||!Collections.disjoint(saved,attempted))post(FINAL,"Newspaper results",saved.size()+" available · "+Math.max(0,selected.size()-saved.size())+" not saved"+(handoffs>0?" · Some require manual access.":""),-1,false); }
   return Result.success();
  }catch(Exception e){Logbook.error(c,"WORK_FAILURE",e);return getRunAttemptCount()<2?Result.retry():Result.failure();}
  finally{HttpURLConnection a=active;if(a!=null)a.disconnect();active=null;c.getSystemService(NotificationManager.class).cancel(PROGRESS);LOCK.unlock();}
 }
 boolean already(LocalDate date,String code){for(String source:new String[]{"EPW","OFF","MAN"})try{android.net.Uri u=Folder.find(c,Edition.filename(date,code,source));if(u==null)u=Folder.find(c,Edition.legacyFilename(date,code,source));if(u!=null){Folder.validateUri(c,u);QueueStore.set(c,date,code,source,"DONE","Existing verified PDF");return true;}}catch(Exception e){Logbook.error(c,"EXISTING_CHECK",e);}return false;}
 private boolean officialPdf(LocalDate date,String code){
  String url=OfficialProvider.editionUrl(code,date);if(url==null)return false;
  try{
   QueueStore.set(c,date,code,"OFF","CHECKING","Checking dated publisher edition");
   org.jsoup.Connection.Response r=Jsoup.connect(url).timeout(20000).maxBodySize(2*1024*1024).followRedirects(false).ignoreHttpErrors(true).execute();
   Logbook.event(c,"OFFICIAL_DISCOVERY",code+" status="+r.statusCode());
   if(r.statusCode()!=200){QueueStore.set(c,date,code,"OFF",r.statusCode()==401||r.statusCode()==403?"ACTION_REQUIRED":"UNAVAILABLE","Publisher response "+r.statusCode());return false;}
   OfficialProvider.Candidate candidate=OfficialProvider.parse(code,date,r.body());
   if(candidate==null){QueueStore.set(c,date,code,"OFF","UNAVAILABLE","No matching dated full-PDF link");return false;}
   Logbook.event(c,"OFFICIAL_PDF_LINK",code+" expectedPages="+candidate.expectedPages());
   return fetchPdf(date,code,"OFF",candidate.url(),candidate.expectedPages(),true);
  }catch(Exception e){Logbook.error(c,"OFFICIAL_DISCOVERY_FAILED",e);QueueStore.set(c,date,code,"OFF","RETRY_LATER","Publisher check failed");return false;}
 }
 private void discover(String url,LocalDate today,String source,Set<String> selected,Set<String> saved,Set<String> attempted,boolean official){
  if(isStopped()||!SourceParser.https(url)||SourceParser.officialHinduHost(url))return;if(SourceParser.restrictedHost(url)){BrowserQueue.put(c,today,"LIST",url);return;}
  long t=SystemClock.elapsedRealtime();try{
   org.jsoup.Connection.Response response=null;String currentUrl=url;for(int redirect=0;redirect<=4&&!isStopped();redirect++){
    response=Jsoup.connect(currentUrl).timeout(20000).maxBodySize(2*1024*1024).followRedirects(false).ignoreHttpErrors(true).execute();int status=response.statusCode();
    Logbook.event(c,"DISCOVERY_HTTP",source+" status="+status+" redirect="+redirect+" ms="+(SystemClock.elapsedRealtime()-t));
    if(status==200)break;if(status>=300&&status<400){String loc=response.header("Location");String next=loc==null?"":URI.create(currentUrl).resolve(loc).toString();if(redirect==4||!SourceParser.sameOrigin(url,next)||SourceParser.restrictedHost(next)){BrowserQueue.put(c,today,"LIST",url);return;}currentUrl=next;continue;}
    if(status==401||status==403)BrowserQueue.put(c,today,"LIST",url);return;
   }
   if(response==null||response.statusCode()!=200||isStopped())return;
   String html=response.body();Document doc=Jsoup.parse(html,currentUrl);LocalDate date=Edition.fromText(doc.title(),today);
   if(date==null){for(org.jsoup.nodes.Element h:doc.select("h1,h2,h3,time")){date=Edition.fromText(h.text(),today);if(date!=null)break;}}
   if(date==null&&official){date=Edition.fromText(doc.text(),today);}
   if(date==null||!date.equals(today)){Logbook.event(c,"EDITION_MISMATCH",source+" expected="+today+" actual="+(date==null?"unknown":date.toString()));BrowserQueue.put(c,today,"LIST",url);return;}
   List<SourceParser.Entry> entries=SourceParser.parse(html,currentUrl,official);Logbook.event(c,"PARSER",source+" recognized="+entries.size()+" links="+doc.select("a[href]").size());
   for(SourceParser.Entry e:entries){Logbook.event(c,"PARSER_ENTRY",source+" "+e.code()+" direct="+e.direct());if(isStopped()||"TH".equals(e.code())||!selected.contains(e.code())||saved.contains(e.code()))continue;attempted.add(e.code());
    if(e.direct()){if(fetchPdf(date,e.code(),source,e.url()))saved.add(e.code());}
    else{BrowserQueue.put(c,date,e.code(),e.url());QueueStore.set(c,date,e.code(),source,"ACTION_REQUIRED","Continue in browser");}
   }
   if(entries.isEmpty())BrowserQueue.put(c,today,"LIST",url);
  }catch(Exception e){Logbook.error(c,"DISCOVERY_FAILURE",e);}
 }
 private boolean fetchPdf(LocalDate date,String paper,String source,String url){return fetchPdf(date,paper,source,url,0,false);}
 private boolean fetchPdf(LocalDate date,String paper,String source,String url,int expectedPages,boolean publisherBound){
  if(already(date,paper))return true;
  if(SourceParser.restrictedHost(url)){BrowserQueue.put(c,date,paper,url);QueueStore.set(c,date,paper,source,"ACTION_REQUIRED","Continue in browser");return false;}
  for(int attempt=1;attempt<=3&&!isStopped();attempt++){
   File temp=null;HttpURLConnection h=null;
   try{
    QueueStore.set(c,date,paper,source,"DOWNLOADING","Attempt "+attempt);post(PROGRESS,"Downloading "+Edition.name(paper),"Preparing transfer",-1,true);
    String u=url;for(int redirect=0;redirect<6;redirect++){
     if(!SourceParser.https(u)||SourceParser.restrictedHost(u)||SourceParser.officialHinduHost(u)||(publisherBound&&!OfficialProvider.pdfAllowed(paper,u)))throw new AccessException();
     h=(HttpURLConnection)new URL(u).openConnection();active=h;h.setInstanceFollowRedirects(false);h.setConnectTimeout(20000);h.setReadTimeout(30000);h.setRequestProperty("Accept-Encoding","identity");
     int status=h.getResponseCode();Logbook.event(c,"TRANSFER_HTTP",source+" "+paper+" status="+status+" redirect="+redirect);
     if(status==200)break;
     if(status>=300&&status<400){String location=h.getHeaderField("Location");h.disconnect();h=null;active=null;if(location==null)throw new IOException("redirect");u=URI.create(u).resolve(location).toString();continue;}
     if(status==401||status==403)throw new AccessException();if(Edition.retryable(status)){long wait=0;String header=h.getHeaderField("Retry-After");if(header!=null)try{wait=Math.multiplyExact(Long.parseLong(header),1000);}catch(Exception e){wait=61000;}throw new RetryException(wait);}
     throw new IOException("HTTP failure");
    }
    if(h==null)throw new IOException("redirect limit");
    String mime=h.getContentType();long length=h.getContentLengthLong();Logbook.event(c,"TRANSFER_METADATA",source+" "+paper+" bytes="+length+" range="+("bytes".equalsIgnoreCase(h.getHeaderField("Accept-Ranges")))+" mime="+(mime==null?"unknown":mime.toLowerCase(Locale.ROOT).contains("pdf")?"pdf":mime.toLowerCase(Locale.ROOT).contains("html")?"html":"other"));if(length>MAX)throw new IOException("size limit");
    if(mime!=null&&(mime.toLowerCase(Locale.ROOT).startsWith("text/")||mime.toLowerCase(Locale.ROOT).contains("html")))throw new AccessException();
    temp=File.createTempFile("paper-",".part",c.getCacheDir());long bytes=0,last=0;try(InputStream in=h.getInputStream();OutputStream out=new FileOutputStream(temp)){
     byte[] buffer=new byte[65536];int n;while((n=in.read(buffer))!=-1){if(isStopped()||SystemClock.elapsedRealtime()-started>8*60*1000L)throw new InterruptedIOException();bytes+=n;if(bytes>MAX)throw new IOException("size limit");out.write(buffer,0,n);
      long now=SystemClock.elapsedRealtime();if(now-last>=1000){last=now;post(PROGRESS,"Downloading "+Edition.name(paper),(bytes/1024)+" KiB",length>0?(int)Math.min(100,bytes*100/length):-1,true);}
     }
    }
    if(length>=0&&length!=bytes)throw new RetryException(0);if(isStopped())throw new InterruptedIOException();
    int pages=Folder.validate(temp);if(expectedPages>0&&pages!=expectedPages)throw new IOException("Edition page count mismatch");Logbook.event(c,"PDF_VALID",source+" "+paper+" bytes="+bytes+" expected="+length+" pages="+pages);
    QueueStore.set(c,date,paper,source,"SAVING","PDF validated");Folder.publish(c,temp,Edition.filename(date,paper,source));Logbook.event(c,"FILE_SAVED",source+" "+paper+" pages="+pages);
    QueueStore.set(c,date,paper,source,"DONE","Pages "+pages+" bytes "+bytes);BrowserQueue.remove(c,date,paper);return true;
   }catch(AccessException e){if(!publisherBound)BrowserQueue.put(c,date,paper,url);QueueStore.set(c,date,paper,source,publisherBound?"UNAVAILABLE":"ACTION_REQUIRED",publisherBound?"Publisher PDF unavailable":"Manual access may be required");return false;}
   catch(RetryException|SocketTimeoutException|UnknownHostException|ConnectException e){Logbook.error(c,"TRANSFER_RETRY",e);long delay=e instanceof RetryException?((RetryException)e).wait:0;if(attempt==3||delay>60000){QueueStore.set(c,date,paper,source,"RETRY_LATER","Temporary network or server failure");return false;}try{Thread.sleep(Math.max(delay,attempt*3000L));}catch(InterruptedException x){Thread.currentThread().interrupt();return false;}}
   catch(Exception e){Logbook.error(c,"TRANSFER_FAILURE",e);QueueStore.set(c,date,paper,source,isStopped()?"INTERRUPTED":"FAILED",isStopped()?"Stopped by Android":"Transfer or PDF validation failed");return false;}
   finally{if(h!=null)h.disconnect();active=null;if(temp!=null)temp.delete();}
  }return false;
 }
 private static final class AccessException extends IOException{}
 private static final class RetryException extends IOException{final long wait;RetryException(long wait){this.wait=wait;}}
 private Notification notification(String title,String body,int p,boolean ongoing){
  NotificationManager nm=c.getSystemService(NotificationManager.class);nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Newspaper downloads",NotificationManager.IMPORTANCE_LOW));
  PendingIntent open=PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder n=new Notification.Builder(c,CHANNEL).setSmallIcon(ongoing?android.R.drawable.stat_sys_download:android.R.drawable.stat_sys_download_done).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(open).setOngoing(ongoing).setOnlyAlertOnce(true);
  if(ongoing)n.setProgress(100,Math.max(0,p),p<0).addAction(new Notification.Action.Builder(null,"Cancel",WorkManager.getInstance(c).createCancelPendingIntent(getId())).build());return n.build();
 }
 private void post(int id,String title,String body,int p,boolean ongoing){if(Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)c.getSystemService(NotificationManager.class).notify(id,notification(title,body,p,ongoing));}
 @Override public void onStopped(){HttpURLConnection h=active;if(h!=null)h.disconnect();c.getSystemService(NotificationManager.class).cancel(PROGRESS);super.onStopped();}
}
