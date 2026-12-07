package com.mangoloads.downloader;
import android.Manifest;
import android.app.*;
import android.os.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.graphics.Typeface;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import org.jsoup.Jsoup;
public class MainActivity extends Activity {
 private EditText input,key,date;
 private LinearLayout results;private TextView status,history;private Button load,download;
 private final ExecutorService io=Executors.newSingleThreadExecutor();
 private final Handler handler=new Handler(Looper.getMainLooper());
 private List<SourceParser.Entry> entries=new ArrayList<>();private final List<CheckBox> checks=new ArrayList<>();
 private final Runnable refresh=new Runnable(){public void run(){renderHistory();handler.postDelayed(this,1500);}};
 @Override public void onCreate(Bundle b){
  super.onCreate(b);ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
  int p=(int)(20*getResources().getDisplayMetrics().density);root.setPadding(p,p,p,p);scroll.addView(root);setContentView(scroll);
  TextView title=new TextView(this);title.setText("BRR Downloader");title.setTextSize(27);title.setTypeface(null,Typeface.BOLD);root.addView(title);
  TextView info=new TextView(this);info.setText("Paste a daily page or an authorized direct PDF link. Files go to Download/Newspapers. DevUploads may require an authorized API key.");root.addView(info);
  input=new EditText(this);input.setHint("Paste newspaper link");input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);input.setSaveEnabled(false);root.addView(input);
  Button paste=new Button(this);paste.setText("Paste link");root.addView(paste);paste.setOnClickListener(v->{ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(cm.hasPrimaryClip()&&cm.getPrimaryClip()!=null)input.setText(cm.getPrimaryClip().getItemAt(0).coerceToText(this));});
  key=new EditText(this);key.setHint("DevUploads API key (session only)");key.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);key.setSaveEnabled(false);root.addView(key);
  date=new EditText(this);date.setHint("Edition date YYYY-MM-DD");date.setText(Edition.today());date.setSingleLine(true);root.addView(date);
  load=new Button(this);load.setText("Find newspapers");root.addView(load);load.setOnClickListener(v->loadPage());
  status=new TextView(this);root.addView(status);results=new LinearLayout(this);results.setOrientation(LinearLayout.VERTICAL);root.addView(results);
  download=new Button(this);download.setText("Download selected");root.addView(download);download.setEnabled(false);download.setOnClickListener(v->submit());
  Button direct=new Button(this);direct.setText("Download authorized direct PDF");root.addView(direct);direct.setOnClickListener(v->{String s=input.getText().toString().trim();if(!SourceParser.https(s)||SourceParser.daily(s)||SourceParser.code(s)!=null){status.setText("Enter an authorized direct HTTPS PDF URL.");return;}start(new ArrayList<>(Collections.singletonList("Newspaper")),new ArrayList<>(Collections.singletonList(s)),false);});
  Button resume=new Button(this);resume.setText("Resume / retry saved queue");root.addView(resume);resume.setOnClickListener(v->start(new ArrayList<>(),new ArrayList<>(),true));
  Button folder=new Button(this);folder.setText("Open Downloads");root.addView(folder);folder.setOnClickListener(v->{try{startActivity(new Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS));}catch(Exception e){status.setText("Open Files, then Download/Newspapers.");}});
  history=new TextView(this);root.addView(history);Button logs=new Button(this);logs.setText("Copy diagnostics");root.addView(logs);logs.setOnClickListener(v->{((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("BRR diagnostics","BRR Downloader 0.2.0 / Android "+Build.VERSION.SDK_INT+"\n"+history.getText()));status.setText("Diagnostics copied without URLs or credentials.");});
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},9);
  accept(getIntent());
 }
 @Override protected void onResume(){super.onResume();handler.removeCallbacks(refresh);handler.post(refresh);}
 @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);accept(i);}
 private void accept(Intent i){if(Intent.ACTION_SEND.equals(i.getAction())){String s=i.getStringExtra(Intent.EXTRA_TEXT);if(s!=null){java.util.regex.Matcher m=java.util.regex.Pattern.compile("https://[^\\s]+").matcher(s);while(m.find()){String u=m.group();if(SourceParser.daily(u)){input.setText(u);loadPage();return;}}}}}
 private void renderHistory(){if(history==null)return;try{List<QueueStore.Task> tasks=new QueueStore(this).all();StringBuilder b=new StringBuilder("Saved queue / history ("+tasks.size()+")\n");for(int i=tasks.size()-1;i>=Math.max(0,tasks.size()-40);i--){QueueStore.Task t=tasks.get(i);b.append(t.date).append(" · ").append(t.name).append(" · ").append(t.state);if(!t.error.isEmpty())b.append(" · ").append(t.error);b.append('\n');}history.setText(b.toString());}catch(Exception e){history.setText("Queue could not be read.");}}
 private void loadPage(){
  String url=input.getText().toString().trim();if(!SourceParser.daily(url)){status.setText("Paste a supported ePaperWala daily page.");return;}
  load.setEnabled(false);download.setEnabled(false);results.removeAllViews();checks.clear();entries=new ArrayList<>();status.setText("Reading publication links…");
  io.execute(()->{try{
   org.jsoup.Connection.Response r=Jsoup.connect(url).timeout(20000).maxBodySize(2*1024*1024).followRedirects(false).execute();if(r.statusCode()!=200)throw new java.io.IOException();
   String html=r.body();List<SourceParser.Entry> found=SourceParser.parse(html,url);String edition=Edition.from(url,Jsoup.parse(html).title());
   runOnUiThread(()->{if(isDestroyed())return;entries=found;date.setText(edition);for(SourceParser.Entry e:found){CheckBox c=new CheckBox(this);c.setText(e.name());c.setChecked(getSharedPreferences("selection",MODE_PRIVATE).getBoolean(e.name(),true));c.setOnCheckedChangeListener((v,checked)->getSharedPreferences("selection",MODE_PRIVATE).edit().putBoolean(e.name(),checked).apply());checks.add(c);results.addView(c);Button b=new Button(this);b.setText("Open provider access");b.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(e.url())));}catch(Exception ignored){}});results.addView(b);}status.setText(found.size()+" links found. Confirm edition date before downloading.");download.setEnabled(!found.isEmpty());load.setEnabled(true);});
  }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()){status.setText("Unable to read source. Check link and network.");load.setEnabled(true);}});}});
 }
 private void submit(){ArrayList<String> names=new ArrayList<>(),urls=new ArrayList<>();for(int i=0;i<entries.size();i++)if(checks.get(i).isChecked()){names.add(entries.get(i).name());urls.add(entries.get(i).url());}if(urls.isEmpty()){status.setText("Select at least one newspaper.");return;}start(names,urls,false);}
 private void start(ArrayList<String> names,ArrayList<String> urls,boolean retry){
  String d=date.getText().toString().trim();if(!retry){try{d=java.time.LocalDate.parse(d).toString();}catch(Exception e){status.setText("Enter a valid edition date YYYY-MM-DD.");return;}}
  if(TransferService.active){status.setText("A queue is active. Wait for completion or cancel it before submitting another.");return;}
  Intent i=new Intent(this,TransferService.class);i.putStringArrayListExtra("names",names);i.putStringArrayListExtra("urls",urls);i.putExtra("date",d);i.putExtra("retry",retry);i.putExtra("key",key.getText().toString().trim());
  try{startForegroundService(i);key.setText("");status.setText("Submitted. Check notifications and saved queue.");}catch(Exception e){status.setText("Could not start transfer.");}
 }
 @Override protected void onDestroy(){handler.removeCallbacks(refresh);io.shutdownNow();super.onDestroy();}
}
