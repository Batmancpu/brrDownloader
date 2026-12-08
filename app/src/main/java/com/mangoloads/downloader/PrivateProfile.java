package com.mangoloads.downloader;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.time.LocalDate;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.*;

final class PrivateProfile {
 private static final String BLOB="7J6n5dIqLv46jbuyH2GTdSfe03POzsY9wBXgMmGAzMtiw5BLg3iCBzdjwBF+GEoKLCbINKwWZ2vXa6/ZYQt+KgT02pcMQtDRjPh9jHRKZ/Q7JSVXpPec2c4XL/VnXx4fhb3vGoe37mQ+tQDw9jRoTQqYWHqam0E4Ov2mjWwMfkNFT8XdYTs6zrjJACt5wZQiiHmUL4dhTfUckk2E5gH+t6fJ7MyfUg==";
 private static final String ALIAS="brr_profile_v1";
 private static final byte[] AAD="brrDownloader-private-profile-v1".getBytes(StandardCharsets.UTF_8);
 final String host,template,source;
 private PrivateProfile(JSONObject j)throws Exception{
  host=j.getString("host");template=j.getString("template");source=j.getString("source");
  if(!SourceParser.https(url(LocalDate.of(2026,1,1)))||!host.equalsIgnoreCase(java.net.URI.create(url(LocalDate.of(2026,1,1))).getHost())||!source.matches("[A-Z0-9]{2,5}"))throw new IllegalArgumentException("Invalid profile");
 }
 String url(LocalDate d){return template.replace("{yyyy}",String.format(java.util.Locale.ROOT,"%04d",d.getYear())).replace("{MM}",String.format(java.util.Locale.ROOT,"%02d",d.getMonthValue())).replace("{dd}",String.format(java.util.Locale.ROOT,"%02d",d.getDayOfMonth())).replace("{d}",Integer.toString(d.getDayOfMonth())).replace("{M}",Integer.toString(d.getMonthValue()));}
 private static synchronized SecretKey localKey()throws Exception{
  KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
  if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
  KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
  g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build());
  return g.generateKey();
 }
 static synchronized boolean activate(Context c,char[] pass)throws Exception{
  if(pass.length!=64){Arrays.fill(pass,'\0');return false;}
  byte[] raw=Base64.decode(BLOB,Base64.NO_WRAP),key=null,plain=null;
  PBEKeySpec spec=new PBEKeySpec(pass,Arrays.copyOfRange(raw,0,16),600000,256);
  try{
   Logbook.event(c,"ACTIVATION_KDF","begin");
   key=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
   plain=ProfileCrypto.decrypt(key,raw,AAD);
   Logbook.event(c,"ACTIVATION_AUTHENTICATED","ciphertext verified");
   new PrivateProfile(new JSONObject(new String(plain,StandardCharsets.UTF_8)));
   Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
   cipher.init(Cipher.ENCRYPT_MODE,localKey());cipher.updateAAD(AAD);byte[] enc=cipher.doFinal(plain);
   Logbook.event(c,"ACTIVATION_SEALED","keystore encryption completed");
   byte[] iv=cipher.getIV(),joined=new byte[iv.length+enc.length];System.arraycopy(iv,0,joined,0,iv.length);System.arraycopy(enc,0,joined,iv.length,enc.length);
   if(!c.getSharedPreferences("private_profile",0).edit().putString("sealed",Base64.encodeToString(joined,Base64.NO_WRAP)).commit())throw new java.io.IOException("Profile save failed");
   if(load(c)==null){lock(c);throw new java.security.GeneralSecurityException("Profile readback failed");}
   return true;
  }finally{spec.clearPassword();Arrays.fill(pass,'\0');if(key!=null)Arrays.fill(key,(byte)0);if(plain!=null)Arrays.fill(plain,(byte)0);}
 }
 static synchronized PrivateProfile load(Context c){
  byte[] plain=null;
  try{
   String val=c.getSharedPreferences("private_profile",0).getString("sealed","");if(val.isEmpty())return null;
   byte[] raw=Base64.decode(val,Base64.NO_WRAP);Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
   cipher.init(Cipher.DECRYPT_MODE,localKey(),new GCMParameterSpec(128,Arrays.copyOfRange(raw,0,12)));cipher.updateAAD(AAD);
   plain=cipher.doFinal(Arrays.copyOfRange(raw,12,raw.length));return new PrivateProfile(new JSONObject(new String(plain,StandardCharsets.UTF_8)));
  }catch(Exception e){Logbook.error(c,"PROFILE_READ_FAILED",e);return null;}finally{if(plain!=null)Arrays.fill(plain,(byte)0);}
 }
 static synchronized void lock(Context c){c.getSharedPreferences("private_profile",0).edit().clear().commit();}
}
