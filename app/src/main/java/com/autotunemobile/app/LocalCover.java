package com.autotunemobile.app;
import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.net.*;
import java.security.*;
import java.util.UUID;
import javax.net.ssl.HttpsURLConnection;
/** Local UVR separation. Only the public model weights travel over the network. */
final class LocalCover {
 interface Progress {void update(String msg);}
 static final int RATE=44100,CORE=RATE*10,MARGIN=RATE,MAX_SECONDS=600;
 static final String BASE_URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/source-separation-models/";
 static final String BASIC="UVR_MDXNET_9482.onnx",STRONG="UVR-MDX-NET-Voc_FT.onnx";
 private static native long nativeOpen(String model)throws IOException;
 private static native float[] nativeBlock(long handle,float[] audio)throws IOException;
 private static native void nativeClose(long handle);
 static File modelFile(Context c,boolean strong){return new File(c.getFilesDir(),"cover-models/"+(strong?STRONG:BASIC));}
 static String expected(Context c,boolean strong)throws IOException{try(BufferedReader r=new BufferedReader(new InputStreamReader(c.getAssets().open(strong?"cover/uvr-ft.sha256":"cover/uvr.sha256")))){String h=r.readLine();if(h==null||!h.matches("[0-9a-f]{64}"))throw new IOException("Empreinte modèle manquante");return h;}}
 static String sha(File f)throws Exception{MessageDigest d=MessageDigest.getInstance("SHA-256");try(InputStream in=new BufferedInputStream(new FileInputStream(f))){byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1)d.update(buf,0,n);}StringBuilder s=new StringBuilder();for(byte v:d.digest())s.append(String.format(java.util.Locale.ROOT,"%02x",v&255));return s.toString();}
 static File ensureModel(Context c,Progress progress,boolean strong)throws Exception{
  String hash=expected(c,strong);File dst=modelFile(c,strong);if(dst.isFile()&&hash.equals(sha(dst)))return dst;
  File parent=dst.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Dossier modèle");File tmp=new File(parent,"download.tmp");tmp.delete();
  progress.update(strong?"Téléchargement UVR Voc FT (~64 Mo)…":"Premier téléchargement du modèle UVR (~28 Mo)…");
  HttpsURLConnection http=null;
  try{URL url=new URL(BASE_URL+(strong?STRONG:BASIC));for(int redirects=0;;redirects++){if(redirects>5||!"https".equals(url.getProtocol()))throw new IOException("Redirection modèle invalide");String host=url.getHost();if(!host.equals("github.com")&&!host.endsWith(".githubusercontent.com"))throw new IOException("Hôte modèle inattendu");http=(HttpsURLConnection)url.openConnection();http.setConnectTimeout(20000);http.setReadTimeout(30000);http.setInstanceFollowRedirects(false);int status=http.getResponseCode();if(status>=300&&status<400){String loc=http.getHeaderField("Location");if(loc==null)throw new IOException("Redirection sans adresse");URL next=new URL(url,loc);http.disconnect();http=null;url=next;continue;}if(status!=200)throw new IOException("Téléchargement modèle : HTTP "+status);break;}
   try(InputStream in=http.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){CoverPair.copy(in,out,128L*1024*1024);out.getFD().sync();}
   if(!hash.equals(sha(tmp)))throw new IOException("Empreinte du modèle incorrecte");if(!tmp.renameTo(dst))throw new IOException("Installation du modèle impossible");return dst;
  }finally{if(http!=null)http.disconnect();tmp.delete();}
 }
 static void pcm16(OutputStream out,float x)throws IOException{VocalEngineer.le(out,Math.round(Math.max(-1f,Math.min(1f,x))*32767),2);}
 static void header(OutputStream out,long frames)throws IOException{VocalEngineer.text(out,"RIFF");VocalEngineer.le(out,36+4*frames,4);VocalEngineer.text(out,"WAVEfmt ");VocalEngineer.le(out,16,4);VocalEngineer.le(out,1,2);VocalEngineer.le(out,2,2);VocalEngineer.le(out,RATE,4);VocalEngineer.le(out,RATE*4,4);VocalEngineer.le(out,4,2);VocalEngineer.le(out,16,2);VocalEngineer.text(out,"data");VocalEngineer.le(out,frames*4,4);}
 static float[] frame(InputStream in,VocalEngineer.Format f)throws IOException{float l=(float)VocalEngineer.sample(in,f.bits);return new float[]{l,f.ch==2?(float)VocalEngineer.sample(in,f.bits):l};}
 // Streaming conversion to 44.1k stereo, same reference provided to model.
 static void normalize(File src,File dst)throws IOException{
  VocalEngineer.Format f=VocalEngineer.format(src);if(f.frames()>MAX_SECONDS*(long)f.rate)throw new IOException("Limite : 10 minutes");long n=Math.max(1,Math.round(f.frames()*(double)RATE/f.rate));
  try(InputStream in=VocalEngineer.audio(src,f);OutputStream out=new BufferedOutputStream(new FileOutputStream(dst),65536)){
   header(out,n);float[] a=frame(in,f),b=f.frames()>1?frame(in,f):a;long index=0;
   for(long i=0;i<n;i++){double pos=i*(double)f.rate/RATE;long want=Math.min(f.frames()-1,(long)pos);while(index<want){a=b;index++;b=index+1<f.frames()?frame(in,f):a;}float frac=(float)Math.min(1,pos-want);pcm16(out,a[0]+frac*(b[0]-a[0]));pcm16(out,a[1]+frac*(b[1]-a[1]));}
  }WavImport.validate(dst);
 }
 static float[] load(RandomAccessFile r,long offset,int frames)throws IOException{float[] a=new float[frames*2];byte[] bytes=new byte[frames*4];r.seek(44+offset*4);r.readFully(bytes);for(int i=0;i<a.length;i++)a[i]=(short)((bytes[2*i]&255)|((bytes[2*i+1]&255)<<8))/32768f;return a;}
 static File separate(Context c,File project,Uri uri,Progress progress)throws Exception{
  if(CoverPair.exists(project))throw new IOException("Ce projet possède déjà une reprise");
  File model=ensureModel(c,progress,false);System.loadLibrary("cover_jni");File stage=new File(project,".cover_"+UUID.randomUUID());if(!stage.mkdir())throw new IOException("Dossier reprise");
  File upload=new File(stage,"input.audio"),decoded=new File(stage,"decoded.wav"),original=new File(stage,CoverPair.ORIGINAL),backing=new File(stage,CoverPair.BACKING);boolean published=false;
  try{progress.update("Préparation audio locale…");try(InputStream in=c.getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(upload)){if(in==null)throw new IOException("Audio inaccessible");CoverPair.copy(in,out,CoverPair.UPLOAD_MAX);}
   File pcm=upload;try{VocalEngineer.format(pcm);}catch(IOException ex){AudioDecode.decode(upload,decoded);pcm=decoded;}normalize(pcm,original);upload.delete();decoded.delete();
   render(model,original,backing,progress);CoverQuality.requireDistinct(original,backing);progress.update("Validation des deux pistes…");File result=CoverPair.publish(project,stage);published=true;return result;
  }finally{if(!published){File[] files=stage.listFiles();if(files!=null)for(File file:files)file.delete();stage.delete();}}
 }

 static void render(File model,File original,File backing,Progress progress)throws Exception{
  System.loadLibrary("cover_jni");VocalEngineer.Format f=VocalEngineer.format(original);if(f.rate!=RATE||f.ch!=2||f.bits!=16||f.offset!=44)throw new IOException("Original PCM stéréo 44,1 kHz attendu");long n=f.frames(),handle=0;
  try{progress.update("Chargement de l’IA sur le téléphone…");handle=nativeOpen(model.getAbsolutePath());if(handle==0)throw new IOException("Moteur UVR non chargé");
   try(RandomAccessFile r=new RandomAccessFile(original,"r");FileOutputStream stream=new FileOutputStream(backing);BufferedOutputStream out=new BufferedOutputStream(stream,65536)){header(out,n);
    for(long start=0;start<n;start+=CORE){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();long from=Math.max(0,start-MARGIN),end=Math.min(n,start+CORE+MARGIN);int count=(int)(end-from),skip=(int)(start-from),write=(int)Math.min(CORE,n-start);progress.update("Séparation locale · "+(100*start/n)+" %");
     float[] separated=nativeBlock(handle,load(r,from,count));if(separated==null||separated.length!=count*2)throw new IOException("Résultat IA invalide");for(int i=skip*2;i<(skip+write)*2;i++)pcm16(out,separated[i]);}
    out.flush();stream.getFD().sync();
   }
   WavImport.validate(backing);
  }finally{if(handle!=0)nativeClose(handle);}
 }
 static void repair(Context c,File dir,Progress progress)throws Exception{
  File original=new File(dir,CoverPair.ORIGINAL),backing=new File(dir,CoverPair.BACKING),tmp=new File(dir,".backing_"+UUID.randomUUID()+".tmp");if(!CoverPair.backing(backing)||!original.isFile()||!backing.isFile())throw new IOException("Paire originale introuvable");
  try{File model=ensureModel(c,progress,true);render(model,original,tmp,progress);CoverQuality.requireDistinct(original,tmp);progress.update("Validation de la nouvelle instrumentale…");
   // Preserve the existing backing in a hidden backup before atomic replacement.
   File backup=new File(dir,".backing_previous_"+UUID.randomUUID()+".wav");try(InputStream in=new FileInputStream(backing);FileOutputStream out=new FileOutputStream(backup)){CoverPair.copy(in,out,CoverPair.WAV_MAX);out.getFD().sync();}
   java.nio.file.Files.move(tmp.toPath(),backing.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
  }finally{tmp.delete();}
 }
}
