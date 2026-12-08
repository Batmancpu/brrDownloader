package com.mangoloads.downloader;
import android.content.*;
import android.app.*;
import android.os.*;
import android.net.*;
import java.time.*;
import java.util.Locale;
final class Logbook {
 private static final int LIMIT=48000;
 static synchronized void event(Context c,String event,String detail){
  // Callers supply controlled event identifiers and numeric metadata only; never URLs, raw responses or exception messages.
  String clean=detail.replaceAll("[^A-Za-z0-9 ._:=,;|/-]","_");if(clean.length()>350)clean=clean.substring(0,350);
  SharedPreferences p=c.getSharedPreferences("diagnostics_v3",0);String old=p.getString("events","");
  String line=Instant.now().toString()+" "+event.replaceAll("[^A-Z0-9_]","_")+" "+clean+"\n";String next=old+line;
  if(next.length()>LIMIT){int at=next.indexOf('\n',next.length()-LIMIT);next=next.substring(at<0?next.length()-LIMIT:at+1);}
  p.edit().putString("events",next).apply();
 }
 static void error(Context c,String event,Throwable e){
  StringBuilder b=new StringBuilder(e.getClass().getSimpleName());for(StackTraceElement s:e.getStackTrace())if(s.getClassName().startsWith("com.mangoloads.downloader")){b.append(" ").append(s.getClassName()).append(".").append(s.getMethodName()).append(":").append(s.getLineNumber());if(b.length()>260)break;}event(c,event,b.toString());
 }
 static String report(Context c){
  PowerManager pm=c.getSystemService(PowerManager.class);NotificationManager nm=c.getSystemService(NotificationManager.class);ActivityManager am=c.getSystemService(ActivityManager.class);
  ConnectivityManager cm=c.getSystemService(ConnectivityManager.class);NetworkCapabilities n=cm.getNetworkCapabilities(cm.getActiveNetwork());
  String network=n==null?"offline":n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?"wifi":n.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?"cellular":"other";
  return "BRR DOWNLOADER FULL DIAGNOSTICS\nVersion "+BuildConfig.VERSION_NAME+" commit "+BuildConfig.BUILD_COMMIT+"\nAndroid "+Build.VERSION.SDK_INT+" "+Build.MANUFACTURER+" "+Build.MODEL+"\nZone "+Edition.ZONE+"\nNetwork "+network+"\nBattery saver "+pm.isPowerSaveMode()+" doze "+pm.isDeviceIdleMode()+" exempt "+pm.isIgnoringBatteryOptimizations(c.getPackageName())+" restricted "+am.isBackgroundRestricted()+"\nNotifications "+nm.areNotificationsEnabled()+"\nFolder permission "+Folder.ready(c)+"\nPrivate profile "+(PrivateProfile.load(c)!=null?"active":"locked")+"\nAutomatic "+Prefs.automatic(c)+" WiFi only "+Prefs.wifi(c)+" window "+Prefs.start(c)+"-"+Prefs.end(c)+"\nSelected "+Prefs.selected(c)+"\nCache free bytes "+c.getCacheDir().getUsableSpace()+"\n\nQUEUE\n"+QueueStore.summary(c,100)+"\nEVENTS\n"+c.getSharedPreferences("diagnostics_v3",0).getString("events","");
 }
}
