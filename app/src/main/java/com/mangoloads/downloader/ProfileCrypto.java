package com.mangoloads.downloader;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
final class ProfileCrypto {
 static byte[] decrypt(byte[] key,byte[] raw,byte[] aad)throws java.security.GeneralSecurityException {
  if(key.length!=32||raw.length<44)throw new java.security.GeneralSecurityException("Invalid profile envelope");
  Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
  cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,Arrays.copyOfRange(raw,16,28)));
  cipher.updateAAD(aad);
  return cipher.doFinal(Arrays.copyOfRange(raw,28,raw.length));
 }
}
