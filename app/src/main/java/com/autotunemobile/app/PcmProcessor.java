package com.autotunemobile.app;
/** Independent PCM adapter. JNI array copies are for host tests/offline work;
 * realtime native hosts should call pcm_host.h directly. */
public final class PcmProcessor implements AutoCloseable {
 static {System.loadLibrary("autotune_pcm");}
 private long handle;
 private static native long create(int rate);
 private static native void destroy(long p);
 private static native int latency(long p);
 private static native int processBlock(long p,float[] input,float[] output,int frames,float[] config,float[] telemetry);
 public PcmProcessor(int rate){handle=create(rate);if(handle==0)throw new IllegalArgumentException("Unsupported audio sample rate");}
 public synchronized int latencySamples(){check();return latency(handle);}
 public synchronized void process(float[] in,float[] out,int n,float[] config,float[] telemetry){check();if(processBlock(handle,in,out,n,config,telemetry)!=0)throw new IllegalArgumentException("Invalid PCM buffers or config");}
 private void check(){if(handle==0)throw new IllegalStateException("Closed PCM processor");}
 @Override public synchronized void close(){if(handle!=0){destroy(handle);handle=0;}}
 public static float[] preset(int index,int key,int scale){
  int[] p=VocalPresets.VALUES[index];return new float[]{1,key,scale,p[5],p[0]/100f,p[1],p[2],p[3],p[4]/100f,p[6]/100f,p[7]/100f,p[8]/100f,p[9]/100f,0,VocalPresets.DUCK[index]/100f,VocalPresets.WARMTH[index]/100f};
 }
}
