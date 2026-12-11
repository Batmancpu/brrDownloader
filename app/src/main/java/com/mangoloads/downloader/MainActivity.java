package com.mangoloads.downloader;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
 private static final int PICK=40;
 private LinearLayout root;private TextView history,subtitle;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final ExecutorService io=Executors.newSingleThreadExecutor();
 private boolean settings=false;private String pending;private java.time.LocalDate pendingDate;private Uri pendingShare;private boolean activationRunning;
 private final Runnable refresh=new Runnable(){public void run(){if(!settings&&history!=null){String h=QueueStore.summary(MainActivity.this,20);if(!h.contentEquals(history.getText()))history.setText(h);String s=homeStatus();if(!s.contentEquals(subtitle.getText()))subtitle.setText(s);}handler.postDelayed(this,2000);}};
 @Override public void onCreate(Bundle b){super.onCreate(b);home();if(b==null)accept(getIntent());}
 @Override protected void onResume(){super.onResume();handler.removeCallbacks(refresh);handler.post(refresh);}
 @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);accept(i);}
 private void accept(Intent i){
  if(!Intent.ACTION_SEND.equals(i.getAction()))return;
  if("application/pdf".equalsIgnoreCase(i.getType())){
   Uri uri=Build.VERSION.SDK_INT>=33?i.getParcelableExtra(Intent.EXTRA_STREAM,Uri.class):i.getParcelableExtra(Intent.EXTRA_STREAM);
   if(uri==null&&i.getClipData()!=null&&i.getClipData().getItemCount()==1)uri=i.getClipData().getItemAt(0).getUri();
   if(uri==null||!"content".equals(uri.getScheme())||checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),Intent.FLAG_GRANT_READ_URI_PERMISSION)!=PackageManager.PERMISSION_GRANTED){toast("Share a readable PDF file.");return;}
   if(!Folder.ready(this)){pendingShare=uri;pick();}else chooseImport(new Folder.Existing("Shared PDF",uri));
   return;
  }
  String link=SourceParser.firstUrl(i.getStringExtra(Intent.EXTRA_TEXT));
  if(link!=null)new AlertDialog.Builder(this).setTitle("Check this shared newspaper link?").setMessage("Use only a link you’re authorized to download.").setPositiveButton("Check",(d,w)->submit(link)).setNegativeButton("Cancel",null).show();
 }
 private int dp(int n){return (int)(n*getResources().getDisplayMetrics().density);}
 private void layout(String heading){
  ScrollView scroll=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setPadding(dp(22),dp(28),dp(22),dp(28));scroll.setFillViewport(true);scroll.addView(root);setContentView(scroll);
  if(Build.VERSION.SDK_INT>=30)root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars());v.setPadding(dp(22)+bars.left,dp(28)+bars.top,dp(22)+bars.right,dp(28)+bars.bottom);return insets;});
  if(!settings){
   boolean dark=(getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;
   scroll.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,dark?new int[]{0xff101424,0xff162445,0xff091222}:new int[]{0xff18345f,0xff305b92,0xff142d53}));
  }
  if(Build.VERSION.SDK_INT>=35){
   WindowInsetsController controller=getWindow().getInsetsController();
   if(controller!=null){
    boolean light=settings&&(getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)!=android.content.res.Configuration.UI_MODE_NIGHT_YES;
    int flags=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
    controller.setSystemBarsAppearance(light?flags:0,flags);
   }
  }
  label(heading,settings?30:17,true).setAccessibilityHeading(true);
  if(android.animation.ValueAnimator.areAnimatorsEnabled()){root.setAlpha(0.65f);root.setTranslationY(dp(6));root.animate().alpha(1f).translationY(0f).setDuration(180).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();}
 }
 private TextView label(String s,int size,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);if(!settings)t.setTextColor(Color.WHITE);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(12);root.addView(t,p);return t;}
 private void button(String title,boolean primary,Runnable run){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(16);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);b.setMinHeight(dp(!settings&&primary?74:56));b.setPadding(dp(14),dp(10),dp(14),dp(10));p.bottomMargin=dp(10);root.addView(b,p);boolean dark=(getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES;GradientDrawable bg=new GradientDrawable();bg.setColor(!settings?(primary?0xffeef5ff:0xff264973):(primary?0xff2563eb:(dark?0xff252932:0xffe8edf5)));bg.setCornerRadius(dp(18));b.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(!settings&&primary?0x332563eb:0x33ffffff),bg,null));b.setTextColor(!settings?(primary?0xff102749:Color.WHITE):(primary?Color.WHITE:(dark?0xffe5eafa:0xff17243b)));if(!settings&&primary){b.setTextSize(19);b.setTypeface(Typeface.DEFAULT,Typeface.BOLD);}b.setOnClickListener(v->run.run());}
 private void home(){
  settings=false;layout("brrDownloader");
  String date=Edition.today().format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d MMMM",Locale.ENGLISH));
  TextView mast=label("MORNING EDITION",12,true);mast.setLetterSpacing(.16f);mast.setTextColor(0xffd3e7ff);
  TextView day=label(date,31,true);day.setAccessibilityHeading(true);
  label("Download once. Read offline.",16,false).setTextColor(0xffe3eeff);
  button("Download today's newspapers",true,()->submit(null));
  LinearLayout edition=homeCard();
  label("The Hindu · Source needed",17,true).setAccessibilityHeading(true);
  label("No automatic source is connected. Import an authorized PDF in Settings, or share one to brrDownloader.",14,false).setTextColor(0xffe3eeff);
  root=edition;
  LinearLayout card=homeCard();
  TextView h=label("Your newspaper folder",18,true);h.setAccessibilityHeading(true);
  subtitle=label(homeStatus(),14,false);subtitle.setTextColor(0xffe3eeff);
  if(!Folder.ready(this))button("Connect Newspaper folder",false,this::pick);
  button("Open saved newspapers",false,this::openSaved);
  root=card;
  button("Paste & download",false,this::pasteLink);
  button("Choose an earlier date",false,this::chooseDate);
  button("Settings",false,this::showSettings);
  LinearLayout updates=homeCard();
  label("Download history",18,true).setAccessibilityHeading(true);
  history=label(QueueStore.summary(this,20),14,false);history.setTextColor(0xffe3eeff);
  root=updates;
 }
 private String homeStatus(){
  return (Folder.ready(this)?"Download/Newspaper connected":"Connect Download/Newspaper once")+"\n"+(Prefs.automatic(this)?"Morning checks on":"Morning checks off");
 }
 private LinearLayout homeCard(){
  LinearLayout parent=root, card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
  card.setPadding(dp(16),dp(14),dp(16),dp(4));
  GradientDrawable bg=new GradientDrawable();bg.setColor(0x30264d84);bg.setCornerRadius(dp(24));bg.setStroke(dp(1),0x50b6d3ff);card.setBackground(bg);
  LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(8);lp.bottomMargin=dp(14);parent.addView(card,lp);root=card;return parent;
 }
 private void pasteLink(){
  ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);ClipData clip=cm.getPrimaryClip();
  CharSequence raw=clip==null||clip.getItemCount()==0?null:clip.getItemAt(0).getText();
  String link=SourceParser.firstUrl(raw==null?null:raw.toString());
  if(link==null)toast("Copy a valid HTTPS newspaper link first.");else submit(link);
 }
 private void showSettings(){settings=true;layout("Settings");button("Back to downloads",false,this::home);button("Enable download notifications",false,this::enableNotifications);button("Import an existing PDF",false,this::importPdf);button("Links requiring manual access",false,this::browserHandoffs);
  label("Newspapers",18,true);button("Preferred newspapers",false,this::choose);button(Folder.ready(this)?"Folder: Download/Newspaper":"Choose Newspaper folder",false,this::pick);
  label("Private automation",18,true);button(PrivateProfile.load(this)==null?"Activate private source":"Private source active",false,this::activation);
  if(PrivateProfile.load(this)!=null)button("Lock private source",false,()->{PrivateProfile.lock(this);BrowserQueue.clear(this);Logbook.event(this,"PROFILE_LOCKED","");showSettings();});
  CheckBox auto=new CheckBox(this);auto.setText("Automatic morning downloads (7 AM–12 PM)");auto.setChecked(Prefs.automatic(this));root.addView(auto);auto.setOnCheckedChangeListener((v,checked)->{Prefs.get(this).edit().putBoolean("automatic",checked).apply();DownloadWorker.schedule(this);});
  CheckBox wifi=new CheckBox(this);wifi.setText("Wi-Fi only");wifi.setChecked(Prefs.wifi(this));root.addView(wifi);wifi.setOnCheckedChangeListener((v,checked)->{Prefs.get(this).edit().putBoolean("wifi",checked).apply();DownloadWorker.schedule(this);});
  label("Filenames and diagnostics",18,true);button("Abbreviation dictionary",false,()->{StringBuilder b=new StringBuilder("DD_MM_YYYY_PUBLICATION_SOURCE.pdf\n\n");for(int i=0;i<Edition.CODES.length;i++)b.append(Edition.CODES[i]).append(" — ").append(Edition.NAMES[i]).append('\n');b.append("\nEPW — Private listing source\nOFF — Official publisher\nMAN — Manually supplied PDF");new AlertDialog.Builder(this).setTitle("Abbreviations").setMessage(b.toString()).setPositiveButton("Close",null).show();});
  button("Copy full diagnostics",false,()->{io.execute(()->{String report=Logbook.report(this);runOnUiThread(()->{if(!isDestroyed()){((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("brr diagnostics",report));toast("Diagnostics copied (private links and keys excluded).");}});});});
  label("Provider status",18,true);label("Private activation enables edition discovery only. Advertising gates and sign-in requirements are not bypassed. Journey Line and Early Times have direct publisher PDF adapters. Select them under Preferred newspapers. The Hindu remains unsupported for unattended retrieval; No automatic source is enabled for The Pioneer.",14,false);
 }
 private void choose(){Set<String> current=Prefs.selected(this);boolean[] selected=new boolean[Edition.CODES.length];for(int i=0;i<selected.length;i++)selected[i]=current.contains(Edition.CODES[i]);
  String[] options=Edition.NAMES.clone();for(int i=0;i<options.length;i++)if(OfficialProvider.origin(Edition.CODES[i])!=null)options[i]+=" (automatic PDF)";
  new AlertDialog.Builder(this).setTitle("Preferred newspapers").setMultiChoiceItems(options,selected,(d,i,on)->selected[i]=on).setPositiveButton("Save",(d,w)->{Set<String> out=new HashSet<>();for(int i=0;i<selected.length;i++)if(selected[i])out.add(Edition.CODES[i]);Prefs.select(this,out);toast("Preferences saved");}).setNegativeButton("Cancel",null).show();
 }
 private void activation(){
  if(activationRunning){toast("Activation already running");return;}
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(20),dp(8),dp(20),dp(8));
  EditText input=new EditText(this);input.setHint("Private activation key");input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);input.setSaveEnabled(false);input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);input.setImeOptions(android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);input.setSingleLine(true);panel.addView(input);
  TextView count=new TextView(this);count.setText("0 / 64 characters");panel.addView(count);
  input.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int c){count.setText(s.length()+" / 64 characters");}public void afterTextChanged(android.text.Editable e){}});
  Button paste=new Button(this);paste.setAllCaps(false);paste.setText("Paste key from clipboard");panel.addView(paste);paste.setOnClickListener(v->{ClipboardManager cm=(ClipboardManager)getSystemService(CLIPBOARD_SERVICE);ClipData clip=cm.getPrimaryClip();if(clip!=null&&clip.getItemCount()>0){CharSequence value=clip.getItemAt(0).getText();if(value!=null)input.setText(value.toString().trim());}});
  AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Private source activation").setMessage("The key is processed only on this device.").setView(panel).setPositiveButton("Activate",null).setNegativeButton("Cancel",null).create();
  dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.show();
  dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   char[] pass=input.getText().toString().trim().toCharArray();if(pass.length!=64){Arrays.fill(pass,'\0');input.setError("Exactly 64 characters required");return;}
   activationRunning=true;input.setText("");input.setEnabled(false);paste.setEnabled(false);dialog.setCancelable(false);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);count.setText("Verifying and securing private profile…");
   io.execute(()->{String result;try{result=PrivateProfile.activate(this,pass)?"active":"save failed";}catch(javax.crypto.AEADBadTagException e){result="key not recognized";Logbook.error(this,"ACTIVATION_AUTH_FAILED",e);}catch(Exception e){result="local security or storage error";Logbook.error(this,"ACTIVATION_LOCAL_FAILED",e);}finally{Arrays.fill(pass,'\0');}
    String outcome=result;Logbook.event(this,"PROFILE_ACTIVATION",outcome);runOnUiThread(()->{activationRunning=false;if(isDestroyed()||isFinishing())return;dialog.dismiss();if("active".equals(outcome)){toast("Private source activated");showSettings();}else new AlertDialog.Builder(this).setTitle("Activation unsuccessful").setMessage(outcome+". Copy full diagnostics in Settings if this persists.").setPositiveButton("OK",null).show();});
   });
  });
 }
 private void pick(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);
  i.putExtra(DocumentsContract.EXTRA_INITIAL_URI,Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload"));try{startActivityForResult(i,PICK);}catch(Exception e){toast("Folder picker unavailable");}}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==PICK&&result!=RESULT_OK){pending=null;pendingDate=null;pendingShare=null;return;}if(request==PICK&&result==RESULT_OK&&data!=null){if(Folder.grant(this,data.getData(),data.getFlags())){Logbook.event(this,"FOLDER_GRANTED","exact folder");toast("Newspaper folder connected");if(pendingShare!=null){Uri shared=pendingShare;pendingShare=null;home();chooseImport(new Folder.Existing("Shared PDF",shared));}else if(pending!=null){String link=pending;pending=null;submit(link.isEmpty()?null:link,pendingDate);}else if(settings)showSettings();else home();}else toast("Select Internal storage > Download > Newspaper only.");}}
 private void submit(String link){submit(link,Edition.today());}
 private void submit(String link,java.time.LocalDate date){if(!Folder.ready(this)){pending=link==null?"":link;pendingDate=date;pick();return;}
  if(link!=null&&(SourceParser.restrictedHost(link)||SourceParser.officialHinduHost(link))){BrowserQueue.put(this,Edition.today(),"LIST",link);browserHandoffs();return;}
  if(link!=null&&SourceParser.pdfUrl(link)){new AlertDialog.Builder(this).setTitle("Which newspaper is this direct PDF?").setItems(Edition.NAMES,(d,w)->{toast(DownloadWorker.now(this,link,Edition.CODES[w],date)?"Download queued":"Could not securely queue link");}).setNegativeButton("Cancel",null).show();return;}
  if(Prefs.selected(this).isEmpty()){choose();return;}toast(DownloadWorker.now(this,link,null,date)?"Queued. You can leave the app.":"Could not securely queue link");}
 private void chooseDate(){
  java.time.LocalDate today=Edition.today();
  DatePickerDialog dialog=new DatePickerDialog(this,(picker,y,m,day)->submit(null,java.time.LocalDate.of(y,m+1,day)),today.getYear(),today.getMonthValue()-1,today.getDayOfMonth());
  dialog.getDatePicker().setMaxDate(today.atTime(12,0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli());dialog.show();
 }
 private void enableNotifications(){
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},9);
  else toast("Check Android app settings to manage notifications.");
 }
 private void openSaved(){
  if(!Folder.ready(this)){pick();return;}
  io.execute(()->{try{
   List<Folder.Existing> files=Folder.pdfs(this);files.sort((a,b)->savedSortKey(b.name()).compareTo(savedSortKey(a.name())));
   runOnUiThread(()->{if(isDestroyed()||isFinishing())return;
    if(files.isEmpty()){toast("No saved PDFs in Download/Newspaper yet.");return;}
    String[] names=files.stream().map(Folder.Existing::name).toArray(String[]::new);
    new AlertDialog.Builder(this).setTitle("Saved newspapers").setItems(names,(dialog,i)->{
     try{startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(files.get(i).uri(),"application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
     catch(ActivityNotFoundException e){toast("No PDF reader is installed.");}
     catch(SecurityException e){toast("Newspaper folder access is no longer available.");}
    }).setNegativeButton("Close",null).show();
   });
  }catch(Exception e){Logbook.error(this,"SAVED_LIST_FAILED",e);runOnUiThread(()->toast("Cannot read Newspaper folder."));}});
 }
 private static String savedSortKey(String name){
  java.util.regex.Matcher m=java.util.regex.Pattern.compile("^([0-9]{2})_?([0-9]{2})_?([0-9]{4})_").matcher(name);
  return m.find()?m.group(3)+m.group(2)+m.group(1)+name:"00000000"+name;
 }
 private void browserHandoffs(){
  io.execute(()->{List<BrowserQueue.Item> items=BrowserQueue.list(this,Edition.today());runOnUiThread(()->{if(isDestroyed()||isFinishing())return;if(items.isEmpty()){toast("No browser-required editions yet. Run a newspaper check first.");return;}
   String[] labels=new String[items.size()];for(int i=0;i<labels.length;i++)labels[i]="LIST".equals(items.get(i).code())?"Open source listing":Edition.name(items.get(i).code());
   new AlertDialog.Builder(this).setTitle("Continue in your browser").setItems(labels,(d,which)->{
    BrowserQueue.Item item=items.get(which);try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(item.url())).addCategory(Intent.CATEGORY_BROWSABLE));Logbook.event(this,"BROWSER_HANDOFF_OPENED",item.code());}
    catch(Exception e){Logbook.error(this,"BROWSER_OPEN_FAILED",e);toast("No browser could open this link.");}
   }).setNegativeButton("Close",null).show();
  });});
 }
 private void importPdf(){
  if(!Folder.ready(this)){pick();return;}io.execute(()->{try{List<Folder.Existing> files=Folder.pdfs(this);runOnUiThread(()->{if(isDestroyed()||isFinishing())return;if(files.isEmpty()){toast("No PDFs in Download/Newspaper. Save or move your browser download there first.");return;}
   String[] names=files.stream().map(Folder.Existing::name).toArray(String[]::new);
   new AlertDialog.Builder(this).setTitle("Select an existing PDF").setItems(names,(d,i)->chooseImport(files.get(i))).setNegativeButton("Close",null).show();
  });}catch(Exception e){Logbook.error(this,"IMPORT_LIST_FAILED",e);runOnUiThread(()->toast("Cannot read Newspaper folder."));}});
 }
 private void chooseImport(Folder.Existing file){
  new AlertDialog.Builder(this).setTitle("Identify the newspaper").setItems(Edition.NAMES,(d,i)->{
   String code=Edition.CODES[i];java.time.LocalDate today=Edition.today();
   new DatePickerDialog(this,(picker,y,m,day)->{
    java.time.LocalDate date=java.time.LocalDate.of(y,m+1,day);
    new AlertDialog.Builder(this).setTitle("Save a verified copy?").setMessage("Confirm the selected PDF is the complete English edition for "+date+". Your original stays unchanged.").setPositiveButton("Save",(x,z)->{
     toast("Verifying PDF");io.execute(()->{try{int pages=Folder.importCopy(this,file,Edition.filename(date,code,"MAN"));QueueStore.set(this,date,code,"MAN","DONE","User identified PDF; pages "+pages);BrowserQueue.remove(this,date,code);runOnUiThread(()->toast("PDF verified and saved."));}catch(Exception e){Logbook.error(this,"IMPORT_FAILED",e);runOnUiThread(()->toast("PDF import failed; original was not deleted."));}});
    }).setNegativeButton("Cancel",null).show();
   },today.getYear(),today.getMonthValue()-1,today.getDayOfMonth()).show();
  }).setNegativeButton("Cancel",null).show();
 }
 private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
 @Override public void onDestroy(){handler.removeCallbacks(refresh);io.shutdown();super.onDestroy();}
}
