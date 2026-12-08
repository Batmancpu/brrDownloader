package com.mangoloads.downloader;
import org.junit.Test;
import static org.junit.Assert.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
public class ProfileCryptoTest {
 @Test public void authenticatesSyntheticProfile()throws Exception{
  byte[] key=new byte[32],iv=new byte[12],aad="test-only".getBytes(StandardCharsets.UTF_8),plain="synthetic configuration".getBytes(StandardCharsets.UTF_8);
  Arrays.fill(key,(byte)42);Arrays.fill(iv,(byte)17);
  Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,new SecretKeySpec(key,"AES"),new GCMParameterSpec(128,iv));c.updateAAD(aad);
  byte[] enc=c.doFinal(plain),raw=new byte[28+enc.length];System.arraycopy(iv,0,raw,16,12);System.arraycopy(enc,0,raw,28,enc.length);
  assertArrayEquals(plain,ProfileCrypto.decrypt(key,raw,aad));
  key[0]^=1;try{ProfileCrypto.decrypt(key,raw,aad);fail("Wrong key accepted");}catch(java.security.GeneralSecurityException expected){}
  key[0]^=1;raw[raw.length-1]^=1;try{ProfileCrypto.decrypt(key,raw,aad);fail("Tampering accepted");}catch(java.security.GeneralSecurityException expected){}
 }
}
