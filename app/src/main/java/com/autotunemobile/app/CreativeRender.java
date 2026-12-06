package com.autotunemobile.app;
import java.io.*;
import java.nio.*;
import android.content.Context;
/** Offline isolated processing. Original remains untouched via TrackEdit publication. */
final class CreativeRender {
 static {System.loadLibrary("vocal");}
 static native float[] nativeShift(float[] samples,int rate,float semi,int quality);
 static final String[] NAMES={"Sans effet créatif","Angel Voice","Demon Voice","Astral","Dreamscape","Ghost Voice","Cyber Voice","Analog Gold","Eternal Choir"};
 static final String[] DESC={"Bypass","Octave aérienne","Octave profonde","Échos croisés","Delay psychédélique","Doubles stéréo","Modulation robotique","Saturation PurestDrive","Chœur et doublages"};
 static void wavHeader(OutputStream o,int rate,int ch,long frames)throws IOException{long bytes=frames*ch*3;VocalEngineer.text(o,"RIFF");VocalEngineer.le(o,36+bytes+(bytes&1),4);VocalEngineer.text(o,"WAVEfmt ");VocalEngineer.le(o,16,4);VocalEngineer.le(o,1,2);VocalEngineer.le(o,ch,2);VocalEngineer.le(o,rate,4);VocalEngineer.le(o,rate*ch*3L,4);VocalEngineer.le(o,ch*3,2);VocalEngineer.le(o,24,2);VocalEngineer.text(o,"data");VocalEngineer.le(o,bytes,4);}
 static void sample(OutputStream out,double x)throws IOException{VocalEngineer.le(out,Math.round(VocalEngineer.clamp(Double.isFinite(x)?x:0,-1,1)*8388607),3);}
 static float[] shifted(float[] x,int rate,float semis,int quality)throws IOException{float[] y=nativeShift(x,rate,semis,quality);if(y==null||y.length!=x.length)throw new IOException("Rendu spectral indisponible");return y;}
 static void spectral(File src,File dst,int mode,int quality)throws IOException{
  VocalEngineer.Format f=VocalEngineer.format(src);if(f.frames()>f.rate*120L)throw new IOException("Rendu spectral limité à 2 minutes par clip");
  int n=(int)f.frames();float[] x=new float[n];try(InputStream in=VocalEngineer.audio(src,f)){for(int i=0;i<n;i++){double a=VocalEngineer.sample(in,f.bits);x[i]=(float)(f.ch==2?(a+VocalEngineer.sample(in,f.bits))*.5:a);}}
  float[] a=shifted(x,f.rate,mode==2?-12:mode==8?7:12,quality),b=mode==8?shifted(x,f.rate,12,quality):a;
  try(InputStream in=VocalEngineer.audio(src,f);OutputStream out=new BufferedOutputStream(new FileOutputStream(dst),65536)){wavHeader(out,f.rate,2,n);for(int i=0;i<n;i++){double l=VocalEngineer.sample(in,f.bits),r=f.ch==2?VocalEngineer.sample(in,f.bits):l;sample(out,.70*l+.25*a[i]);sample(out,.70*r+.25*b[i]);}}WavImport.validate(dst);
 }
 static void denoise(Context c,File src,File dst)throws Exception{
  VocalEngineer.Format f=VocalEngineer.format(src);if(f.rate!=48000)throw new IOException("DeepFilterNet requiert une prise à 48 kHz");
  Class<?> type=Class.forName("com.rikorose.deepfilternet.NativeDeepFilterNet");Object[] model=new Object[f.ch];int bytes=0;
  try{
   for(int ch=0;ch<f.ch;ch++){model[ch]=type.getConstructor(Context.class).newInstance(c.getApplicationContext());long deadline=System.nanoTime()+30_000_000_000L;int n;do{n=((Number)type.getMethod("getFrameLength").invoke(model[ch])).intValue();if(n>0)break;Thread.sleep(50);}while(System.nanoTime()<deadline);
    if(n<=0||n>65536||(n&1)!=0||(bytes!=0&&n!=bytes))throw new IOException("Modèle de nettoyage non chargé");bytes=n;type.getMethod("setAttenuationLimit",float.class).invoke(model[ch],12f);}
   ByteBuffer[] frame=new ByteBuffer[f.ch];for(int ch=0;ch<f.ch;ch++)frame[ch]=ByteBuffer.allocateDirect(bytes).order(ByteOrder.LITTLE_ENDIAN);
   int block=bytes/2;java.lang.reflect.Method process=type.getMethod("processFrame",ByteBuffer.class);
   try(InputStream in=VocalEngineer.audio(src,f);OutputStream out=new BufferedOutputStream(new FileOutputStream(dst),65536)){wavHeader(out,f.rate,f.ch,f.frames());long remain=f.frames();
    while(remain>0){int count=(int)Math.min(remain,block);for(ByteBuffer buf:frame)buf.clear();for(int i=0;i<block;i++)for(int ch=0;ch<f.ch;ch++){double x=i<count?VocalEngineer.sample(in,f.bits):0;frame[ch].putShort((short)Math.round(VocalEngineer.clamp(x,-1,1)*32767));}
     for(int ch=0;ch<f.ch;ch++){frame[ch].rewind();Object result=process.invoke(model[ch],frame[ch]);if(!(result instanceof Number)||!Float.isFinite(((Number)result).floatValue()))throw new IOException("DeepFilterNet : trame invalide");frame[ch].rewind();}
     for(int i=0;i<count;i++)for(int ch=0;ch<f.ch;ch++)sample(out,frame[ch].getShort()/32768.0);remain-=count;if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    }if((f.frames()*f.ch*3&1)!=0)out.write(0);
   }WavImport.validate(dst);
  }finally{for(Object item:model)if(item!=null)try{type.getMethod("release").invoke(item);}catch(Exception ignored){}}
 }
 static File apply(Context context,File source,int mode,int quality)throws Exception{
  File original=source.getParentFile(),root=TrackEdit.node(original),stage=TrackEdit.stage(root),d=TrackEdit.slot(stage,0),dst=new File(d,source.getName());
  if(mode==99)denoise(context,source,dst);else spectral(source,dst,mode,quality);
  if(source.getName().equals("wet.wav")&&new File(original,"raw.wav").isFile())TrackEdit.copy(new File(original,"raw.wav"),new File(d,"raw.wav"));
  ClipOffset.write(d,ClipOffset.read(original));TrackEdit.publish(root,stage,1);return dst;
 }
}
