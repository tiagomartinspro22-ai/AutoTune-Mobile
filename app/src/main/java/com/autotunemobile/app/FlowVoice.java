package com.autotunemobile.app;

import com.github.csukuangfj.piper.phonemize.PiperPhonemize;
import java.io.*;
import java.util.zip.*;

/** The CPU model is only opened for offline renders, never on a microphone callback. */
final class FlowVoice implements Closeable {
 private static native long openModel(String dir)throws IOException;
 private static native float[] infer(long h,int[] phones,float speed)throws IOException;
 private static native void freeModel(long h);
 private long model;

 static synchronized File unpack(File parent,InputStream raw)throws IOException{
  File dir=new File(parent,"siwis-17");
  try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(raw))){
   if(new File(dir,"ready").isFile()&&new File(dir,"voice.onnx").length()>10000000)return dir;
   String root=dir.getCanonicalPath()+File.separator;
   byte[] block=new byte[65536];long total=0;
   for(ZipEntry e;(e=zip.getNextEntry())!=null;){
    if(e.isDirectory())continue;
    File file=new File(dir,e.getName());
    if(!file.getCanonicalPath().startsWith(root))throw new IOException("Archive vocale invalide");
    File p=file.getParentFile();
    if(!p.isDirectory()&&!p.mkdirs())throw new IOException("Espace de stockage insuffisant");
    try(OutputStream out=new BufferedOutputStream(new FileOutputStream(file))){
     for(int n;(n=zip.read(block))!=-1;){
      if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
      total+=n;if(total>140L*1024*1024)throw new IOException("Archive vocale trop grande");
      out.write(block,0,n);
     }
    }
   }
   if(!new File(dir,"espeak-ng-data/phontab").isFile()||new File(dir,"tokens.txt").length()<100
       ||new File(dir,"voice.onnx").length()<10000000)throw new IOException("Modèle français incomplet");
   new File(dir,"ready").createNewFile();
   return dir;
  }
 }
 FlowVoice(File dir)throws IOException{
  PiperPhonemize.init(new File(dir,"espeak-ng-data").getAbsolutePath());
  System.loadLibrary("cover_jni");
  model=openModel(dir.getAbsolutePath());if(model==0)throw new IOException("Voix non chargée");
 }
 synchronized float[] speak(String phrase,float speed)throws IOException{
  if(model==0)throw new IOException("Voix fermée");
  int[] phones=PiperPhonemize.french(phrase.replace('’','\''));
  if(phones.length==0)throw new IOException("Phrase impossible à prononcer");
  return infer(model,phones,Math.max(.78f,Math.min(1.48f,speed)));
 }
 @Override public synchronized void close(){if(model!=0){freeModel(model);model=0;}}
}
