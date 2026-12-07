package com.autotunemobile.app;
import java.io.*;
import java.util.UUID;
import java.util.zip.*;
/** Publish both aligned backing files as one directory; never expose a partial pair. */
final class CoverPair {
 static final String ORIGINAL="cover.reference.wav",BACKING="instrumental.audio";
 static final long UPLOAD_MAX=100L*1024*1024, WAV_MAX=128L*1024*1024;
 static boolean original(File f){return f!=null&&ORIGINAL.equals(f.getName());}
 static boolean backing(File f){return f!=null&&BACKING.equals(f.getName())&&f.getParentFile().getName().startsWith("cover_");}
 static boolean track(File f){return original(f)||backing(f);}
 static boolean audible(File f,boolean guide){return original(f)?guide:backing(f)?!guide:true;}
 static boolean exportable(File f){return !original(f);}
 static String label(File f){return original(f)?"Original · guide":backing(f)?"Instru sans voix":"Instrumentale";}
 static boolean exists(File p){File[] files=p==null?null:p.listFiles(d->d.isDirectory()&&d.getName().startsWith("cover_"));return files!=null&&files.length>0;}
 static void copy(InputStream in,OutputStream out,long max)throws IOException{byte[] buf=new byte[65536];long total=0;int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();total+=n;if(total>max)throw new IOException("Fichier trop volumineux");out.write(buf,0,n);}if(total==0)throw new IOException("Audio vide");}
 static File publish(File project,File stage)throws IOException{
  File original=new File(stage,ORIGINAL),backing=new File(stage,BACKING);VocalEngineer.Format a=VocalEngineer.format(original),b=VocalEngineer.format(backing);
  if(a.rate!=b.rate||a.ch!=b.ch||a.frames()!=b.frames()||a.frames()>600L*a.rate)throw new IOException("Pistes non synchronisées ou durée supérieure à 10 minutes");
  WavImport.validate(original);WavImport.validate(backing);ClipOffset.write(stage,0);File dest=new File(project,"cover_"+UUID.randomUUID());if(exists(project)||!stage.renameTo(dest))throw new IOException("Publication de la reprise impossible");return dest;
 }
 static File unpack(File project,InputStream input)throws IOException{
  if(exists(project))throw new IOException("Ce projet possède déjà une reprise");
  File stage=new File(project,".cover_"+UUID.randomUUID());if(!stage.mkdir())throw new IOException("Dossier reprise");
  File original=new File(stage,ORIGINAL),backing=new File(stage,BACKING);boolean published=false;
  try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(input))){
   ZipEntry e;while((e=zip.getNextEntry())!=null){File file=e.getName().equals("original.wav")?original:e.getName().equals("instrumental.wav")?backing:null;if(file==null||e.isDirectory()||file.exists())throw new IOException("Réponse serveur invalide");try(FileOutputStream out=new FileOutputStream(file)){copy(zip,out,WAV_MAX);out.getFD().sync();}zip.closeEntry();}
   File result=publish(project,stage);published=true;return result;
  }finally{if(!published){original.delete();backing.delete();new File(stage,"position.ms").delete();stage.delete();}}
 }
}
