package com.mangoloads.downloader;
import android.content.*;
import java.util.*;
final class Prefs {
 static SharedPreferences get(Context c){return c.getSharedPreferences("settings_v3",Context.MODE_PRIVATE);}
 static Set<String> selected(Context c){return new HashSet<>(get(c).getStringSet("papers",Collections.singleton("TH")));}
 static void select(Context c,Set<String> s){get(c).edit().putStringSet("papers",new HashSet<>(s)).apply();}
 static boolean automatic(Context c){return get(c).getBoolean("automatic",false);}
 static boolean wifi(Context c){return get(c).getBoolean("wifi",false);}
 static int start(Context c){return get(c).getInt("start",7);}
 static int end(Context c){return get(c).getInt("end",12);}
}
