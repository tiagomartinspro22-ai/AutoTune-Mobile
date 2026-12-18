package com.github.csukuangfj.piper.phonemize;

/** Small JNI binding to the upstream 1.6.1 phonemizer, also used in the host smoke test. */
public final class PiperPhonemize {
 private static native int nativeInitialize(String dir);
 private static native long nativeText(String text,String voice);
 private static native int nativeGetNumSentences(long handle);
 private static native int[] nativeGetPhonemes(long handle,int sentence);
 private static native void nativeDestroyResult(long handle);
 public static synchronized void init(String path) throws java.io.IOException {
  System.loadLibrary("piper-phonemize-jni");
  if(nativeInitialize(path)<0)throw new java.io.IOException("Dictionnaire français manquant");
 }
 public static synchronized int[] french(String text) throws java.io.IOException {
  long handle=nativeText(text,"fr-fr");
  if(handle==0)handle=nativeText(text,"fr");
  if(handle==0)throw new java.io.IOException("Prononciation française indisponible");
  try{
   int[] out=new int[1024];int n=0;
   for(int i=0;i<nativeGetNumSentences(handle);i++){
    int[] v=nativeGetPhonemes(handle,i);
    if(v==null||v.length==0)continue;
    if(v.length+n+1>out.length)throw new java.io.IOException("Raccourcis la phrase.");
    if(n>0)out[n++]=' ';
    System.arraycopy(v,0,out,n,v.length);n+=v.length;
   }
   return java.util.Arrays.copyOf(out,n);
  }finally{nativeDestroyResult(handle);}
 }
}
