package com.mangoloads.downloader;

import android.Manifest;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.jsoup.Jsoup;

public class MainActivity extends Activity {
 private EditText input,key; private LinearLayout results; private TextView status; private Button load,download; private final ExecutorService io=Executors.newSingleThreadExecutor();
 private List<SourceParser.Entry> entries=new ArrayList<>(); private final List<CheckBox> checks=new ArrayList<>();
 @Override public void onCreate(Bundle b){
  super.onCreate(b); ScrollView scroll=new ScrollView(this); LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);int p=(int)(20*getResources().getDisplayMetrics().density);root.setPadding(p,p,p,p);scroll.addView(root);setContentView(scroll);
  TextView title=new TextView(this);title.setText("BRR Downloader");title.setTextSize(27);title.setTypeface(null,Typeface.BOLD);root.addView(title);
  TextView info=new TextView(this);info.setText("Paste a daily ePaperWala page or an authorized direct HTTPS PDF link. Files are saved to Download/Newspapers. Provider access may require your own authorized API key.");root.addView(info);
  input=new EditText(this);input.setHint("Paste newspaper link");input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);root.addView(input);
  key=new EditText(this);key.setHint("DevUploads API key (optional, session only)");key.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);key.setSaveEnabled(false);root.addView(key);
  load=new Button(this);load.setText("Find newspapers");root.addView(load);load.setOnClickListener(v->loadPage());
  status=new TextView(this);root.addView(status);
  results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);root.addView(results);
  download=new Button(this);download.setText("Download selected");root.addView(download);download.setEnabled(false);download.setOnClickListener(v->submit());
  Button direct=new Button(this);direct.setText("Download authorized direct PDF");root.addView(direct);direct.setOnClickListener(v->{String s=input.getText().toString().trim();if(!SourceParser.https(s)||SourceParser.daily(s)||SourceParser.code(s)!=null){status.setText("Enter an authorized direct HTTPS file URL, not a listing or access page.");return;}start(new ArrayList<>(Collections.singletonList("Newspaper")),new ArrayList<>(Collections.singletonList(s)),"");});
  Button folder=new Button(this);folder.setText("Open Downloads");root.addView(folder);folder.setOnClickListener(v->{try{startActivity(new Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS));}catch(Exception e){status.setText("Open your Files app, then Download/Newspapers.");}});
  if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},9);
  accept(getIntent());
 }
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);accept(i);}
 private void accept(Intent i){if(Intent.ACTION_SEND.equals(i.getAction())){String s=i.getStringExtra(Intent.EXTRA_TEXT);if(s!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("https://[^\\s]+").matcher(s);if(m.find())input.setText(m.group());}}}
 private void loadPage(){
  String url=input.getText().toString().trim();if(!SourceParser.daily(url)){status.setText("Paste a supported ePaperWala daily page.");return;}
  load.setEnabled(false);download.setEnabled(false);results.removeAllViews();checks.clear();status.setText("Reading publication links…");
  io.execute(()->{try{
   org.jsoup.Connection.Response response=Jsoup.connect(url).timeout(20000).maxBodySize(2*1024*1024).followRedirects(false).execute();
   if(response.statusCode()!=200)throw new java.io.IOException("Source response "+response.statusCode());
   List<SourceParser.Entry> found=SourceParser.parse(response.body(),url);
   runOnUiThread(()->{if(isDestroyed())return;entries=found;for(SourceParser.Entry e:found){CheckBox c=new CheckBox(this);c.setText(e.name());c.setChecked(true);checks.add(c);results.addView(c);Button b=new Button(this);b.setText("Open provider access");b.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(e.url())));}catch(Exception ignored){}});results.addView(b);}status.setText(found.size()+" provider links found. Direct unattended retrieval requires supported authorized API access.");download.setEnabled(!found.isEmpty());load.setEnabled(true);});
  }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()){status.setText("Unable to read source. Check the link and network.");load.setEnabled(true);}});}});
 }
 private void submit(){String k=key.getText().toString().trim();if(k.isEmpty()){status.setText("No authorized API key supplied. Use Open provider access to complete the normal access flow; no hidden automation is attempted.");return;}
  ArrayList<String> names=new ArrayList<>(),urls=new ArrayList<>();for(int i=0;i<entries.size();i++)if(checks.get(i).isChecked()){names.add(entries.get(i).name());urls.add(entries.get(i).url());}
  if(urls.isEmpty()){status.setText("Select at least one publication.");return;}start(names,urls,k);key.setText("");
 }
 private void start(ArrayList<String> names,ArrayList<String> urls,String k){Intent i=new Intent(this,TransferService.class);i.putStringArrayListExtra("names",names);i.putStringArrayListExtra("urls",urls);i.putExtra("key",k);try{startForegroundService(i);status.setText("Submitted. Check notifications for progress and results.");}catch(Exception e){status.setText("Could not start background transfer.");}}
 @Override protected void onDestroy(){io.shutdownNow();super.onDestroy();}
}
