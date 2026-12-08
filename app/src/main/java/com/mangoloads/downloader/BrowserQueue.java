package com.mangoloads.downloader;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.time.LocalDate;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

final class BrowserQueue {
 private static final String PREF="browser_handoff_v1",ALIAS="brr_handoff_v1";
 private static final byte[] AAD="brr-local-link-v1".getBytes(StandardCharsets.UTF_8);
 record Item(String code,String url) {}
 private static synchronized SecretKey key()throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
  if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
  KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
  g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
  return g.generateKey();
 }
 static String seal(String url)throws Exception{
  if(!SourceParser.https(url)||url.length()>4096)throw new IllegalArgumentException("Unsupported link");
  Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key());cipher.updateAAD(AAD);
  byte[] iv=cipher.getIV(),enc=cipher.doFinal(url.getBytes(StandardCharsets.UTF_8)),all=new byte[iv.length+enc.length];
  System.arraycopy(iv,0,all,0,iv.length);System.arraycopy(enc,0,all,iv.length,enc.length);
  return Base64.encodeToString(all,Base64.NO_WRAP);
 }
 static String open(String sealed)throws Exception{
  byte[] raw=Base64.decode(sealed,Base64.NO_WRAP);if(raw.length<28)throw new IllegalArgumentException("Invalid envelope");
  Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,Arrays.copyOfRange(raw,0,12)));cipher.updateAAD(AAD);
  byte[] clear=cipher.doFinal(Arrays.copyOfRange(raw,12,raw.length));
  try{String url=new String(clear,StandardCharsets.UTF_8);if(!SourceParser.https(url)||url.length()>4096)throw new IllegalArgumentException("Invalid link");return url;}finally{Arrays.fill(clear,(byte)0);}
 }
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREF,Context.MODE_PRIVATE);}
 static synchronized void put(Context c,LocalDate date,String code,String url){
  if(!"LIST".equals(code)&&!Arrays.asList(Edition.CODES).contains(code))return;
  try{
   SharedPreferences p=prefs(c);SharedPreferences.Editor edit=p.edit();
   for(String k:p.getAll().keySet())if(!k.startsWith(date+"|"))edit.remove(k);
   edit.putString(date+"|"+code,seal(url)).commit();
   Logbook.event(c,"BROWSER_HANDOFF_AVAILABLE",code);
  }catch(Exception e){Logbook.error(c,"HANDOFF_STORAGE_FAILED",e);}
 }
 static synchronized List<Item> list(Context c,LocalDate date){
  List<Item> out=new ArrayList<>();String prefix=date+"|";
  for(Map.Entry<String,?> e:prefs(c).getAll().entrySet()){
   if(!e.getKey().startsWith(prefix)||!(e.getValue() instanceof String))continue;
   String code=e.getKey().substring(prefix.length());
   if(!"LIST".equals(code)&&!Prefs.selected(c).contains(code))continue;
   try{out.add(new Item(code,open((String)e.getValue())));}catch(Exception x){Logbook.error(c,"HANDOFF_READ_FAILED",x);}
  }
  out.sort(Comparator.comparing(Item::code));return out;
 }
 static synchronized void remove(Context c,LocalDate date,String code){prefs(c).edit().remove(date+"|"+code).apply();}
 static synchronized void clear(Context c){prefs(c).edit().clear().commit();}
}
