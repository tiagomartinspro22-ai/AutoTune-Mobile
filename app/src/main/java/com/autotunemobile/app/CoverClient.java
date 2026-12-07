package com.autotunemobile.app;
import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
/** Explicitly configured HTTPS endpoint; no third-party hardcoded host, no redirects. */
final class CoverClient {
 static URL endpoint(String value)throws IOException{try{URI uri=new URI(value.trim());if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||uri.getQuery()!=null||uri.getFragment()!=null)throw new IOException("Adresse HTTPS du serveur requise");return new URL(uri.toString().replaceAll("/+$","")+"/v1/separate");}catch(URISyntaxException ex){throw new IOException("Adresse serveur invalide");}}
 static File separate(Context context,File project,Uri uri,String server,String token)throws IOException{
  if(token==null||token.trim().isEmpty())throw new IOException("Clé serveur requise");
  File upload=File.createTempFile("cover_upload_",".audio",context.getCacheDir());
  HttpsURLConnection http=null;
  try{
   try(InputStream in=context.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(upload)){if(in==null)throw new IOException("Audio inaccessible");CoverPair.copy(in,out,CoverPair.UPLOAD_MAX);}
   http=(HttpsURLConnection)endpoint(server).openConnection();http.setInstanceFollowRedirects(false);http.setConnectTimeout(20000);http.setReadTimeout(900000);http.setRequestMethod("POST");http.setDoOutput(true);http.setRequestProperty("Authorization","Bearer "+token);http.setRequestProperty("Content-Type","application/octet-stream");http.setRequestProperty("Accept","application/zip");http.setFixedLengthStreamingMode(upload.length());
   try(InputStream in=new FileInputStream(upload);OutputStream out=http.getOutputStream()){CoverPair.copy(in,out,CoverPair.UPLOAD_MAX);}
   int status=http.getResponseCode();if(status!=200)throw new IOException(status==401?"Clé serveur incorrecte":status==429?"Serveur occupé":status==413?"Audio trop volumineux":"Séparation serveur : HTTP "+status);
   String content=http.getContentType();if(content==null||!content.toLowerCase(java.util.Locale.ROOT).startsWith("application/zip"))throw new IOException("Réponse de séparation inattendue");
   try(InputStream in=http.getInputStream()){return CoverPair.unpack(project,in);}
  }finally{if(http!=null)http.disconnect();upload.delete();}
 }
}
