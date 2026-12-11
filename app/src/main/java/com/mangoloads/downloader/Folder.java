package com.mangoloads.downloader;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.util.*;
import android.graphics.pdf.PdfRenderer;
final class Folder {
 static Uri uri(Context c){String s=Prefs.get(c).getString("folder","");return s.isEmpty()?null:Uri.parse(s);}
 static boolean allowed(Uri u){try{return u!=null&&"com.android.externalstorage.documents".equals(u.getAuthority())&&"primary:Download/Newspaper".equals(DocumentsContract.getTreeDocumentId(u));}catch(Exception e){return false;}}
 static boolean ready(Context c){Uri u=uri(c);if(!allowed(u))return false;for(UriPermission p:c.getContentResolver().getPersistedUriPermissions())if(u.equals(p.getUri())&&p.isReadPermission()&&p.isWritePermission())return true;return false;}
 static boolean grant(Context c,Uri u,int flags){if(!allowed(u))return false;try{
  int required=Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
  if((flags&required)!=required)return false;
  ContentResolver cr=c.getContentResolver();cr.takePersistableUriPermission(u,required);
  for(UriPermission p:cr.getPersistedUriPermissions())if(!u.equals(p.getUri())){int mode=(p.isReadPermission()?Intent.FLAG_GRANT_READ_URI_PERMISSION:0)|(p.isWritePermission()?Intent.FLAG_GRANT_WRITE_URI_PERMISSION:0);if(mode!=0)cr.releasePersistableUriPermission(p.getUri(),mode);}
  return Prefs.get(c).edit().putString("folder",u.toString()).commit();
 }catch(Exception e){Logbook.error(c,"FOLDER_GRANT_ERROR",e);return false;}}
 static Uri root(Context c)throws IOException{Uri u=uri(c);if(!ready(c))throw new IOException("Folder permission required");return DocumentsContract.buildDocumentUriUsingTree(u,DocumentsContract.getTreeDocumentId(u));}
 static Uri find(Context c,String filename)throws IOException{
  Uri u=uri(c);root(c);Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(u,DocumentsContract.getTreeDocumentId(u));
  try(Cursor q=c.getContentResolver().query(children,new String[]{Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME},null,null,null)){
   if(q==null)throw new IOException("Folder inaccessible");while(q.moveToNext())if(filename.equals(q.getString(1)))return DocumentsContract.buildDocumentUriUsingTree(u,q.getString(0));
  }return null;
 }
 record Existing(String name,Uri uri) {}
 static List<Existing> pdfs(Context c)throws IOException{
  Uri u=uri(c);root(c);Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(u,DocumentsContract.getTreeDocumentId(u));List<Existing> out=new ArrayList<>();
  try(Cursor q=c.getContentResolver().query(children,new String[]{Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME},null,null,null)){
   if(q==null)throw new IOException("Folder inaccessible");while(q.moveToNext()){String name=q.getString(1);if(name!=null&&name.toLowerCase(Locale.ROOT).endsWith(".pdf"))out.add(new Existing(name,DocumentsContract.buildDocumentUriUsingTree(u,q.getString(0))));}
  }
  out.sort(Comparator.comparing(Existing::name));return out;
 }
 static int importCopy(Context c,Existing file,String filename)throws Exception{
  File tmp=File.createTempFile("import-",".part",c.getCacheDir());try{
   long count=0;try(InputStream in=c.getContentResolver().openInputStream(file.uri());OutputStream out=new FileOutputStream(tmp)){
    if(in==null)throw new IOException("Cannot read PDF");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){count+=n;if(count>500L*1024*1024)throw new IOException("File too large");out.write(b,0,n);}
   }
   int pages=validate(tmp);publish(c,tmp,filename);return pages;
  }finally{tmp.delete();}
 }
 static int validate(File f)throws IOException{
  try(InputStream in=new FileInputStream(f)){byte[] b=new byte[5];new DataInputStream(in).readFully(b);if(!Arrays.equals(b,new byte[]{37,80,68,70,45}))throw new IOException("Not PDF");}
  try(ParcelFileDescriptor fd=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY);PdfRenderer pdf=new PdfRenderer(fd)){if(pdf.getPageCount()<1)throw new IOException("Empty PDF");return pdf.getPageCount();}
 }
 static int validateUri(Context c,Uri u)throws IOException{
  try(InputStream in=c.getContentResolver().openInputStream(u)){byte[] b=new byte[5];if(in==null)throw new IOException("Cannot read PDF");new DataInputStream(in).readFully(b);if(!Arrays.equals(b,new byte[]{37,80,68,70,45}))throw new IOException("Not PDF");}
  try(ParcelFileDescriptor fd=c.getContentResolver().openFileDescriptor(u,"r");PdfRenderer pdf=new PdfRenderer(fd)){if(pdf.getPageCount()<1)throw new IOException("Empty PDF");return pdf.getPageCount();}
 }
 static synchronized Uri publish(Context c,File f,String filename)throws Exception{
  Uri existing=find(c,filename);if(existing!=null){validateUri(c,existing);return existing;}
  ContentResolver cr=c.getContentResolver();String temp="brr-"+UUID.randomUUID()+".part";Uri partial=DocumentsContract.createDocument(cr,root(c),"application/octet-stream",temp);if(partial==null)throw new IOException("Cannot create document");
  boolean success=false;
  try{
   try(InputStream in=new FileInputStream(f);OutputStream out=cr.openOutputStream(partial,"w")){if(out==null)throw new IOException("Cannot open document");byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();out.write(b,0,n);}}
   Uri renamed=DocumentsContract.renameDocument(cr,partial,filename);if(renamed==null)throw new IOException("Cannot rename document");partial=renamed;
   validateUri(c,renamed);try(Cursor q=cr.query(renamed,new String[]{Document.COLUMN_DISPLAY_NAME,Document.COLUMN_SIZE},null,null,null)){if(q==null||!q.moveToFirst()||!filename.equals(q.getString(0))||q.getLong(1)!=f.length())throw new IOException("Saved document name or size mismatch");}success=true;return renamed;
  }finally{if(!success)try{DocumentsContract.deleteDocument(cr,partial);}catch(Exception ignored){}}
 }
}
