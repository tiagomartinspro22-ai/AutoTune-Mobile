package com.autotunemobile.app;

import java.io.*;
import java.nio.file.Files;
final class UsbMixTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 static File sample(int rate,int channels,int bits,int offset)throws Exception{
  File dir=Files.createTempDirectory("hiji-mix").toFile();dir.deleteOnExit();
  ClipOffset.write(dir,offset);new File(dir,"position.ms").deleteOnExit();
  File f=new File(dir,"voice.wav");f.deleteOnExit();
  try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(f)))){
   int align=channels*bits/8;
   out.writeBytes("RIFF");VocalEngineer.le(out,36+rate*align,4);out.writeBytes("WAVEfmt ");VocalEngineer.le(out,16,4);
   for(int a:new int[]{1,channels})VocalEngineer.le(out,a,2);
   for(int a:new int[]{rate,rate*align})VocalEngineer.le(out,a,4);
   for(int a:new int[]{align,bits})VocalEngineer.le(out,a,2);
   out.writeBytes("data");VocalEngineer.le(out,rate*align,4);
   for(int i=0;i<rate;i++)for(int ch=0;ch<channels;ch++){
    long v=Math.round(Math.sin(2*Math.PI*440*i/rate)*(ch==0?.29:-.16)*Math.scalb(1.0,bits-1));
    VocalEngineer.le(out,v,bits/8);
   }
  }
  return f;
 }
 public static void main(String[] args)throws Exception{
  float[] out=new float[4096];
  for(int rate:new int[]{44100,48000,88200,96000})for(int bits:new int[]{16,24,32})for(int ch:new int[]{1,2}){
   File wav=sample(bits==16?22050:44100,ch,bits,250);
   for(float speed:new float[]{1,.85f,.75f})try(UsbMix m=new UsbMix(rate,speed)){
    m.add(wav,wav,50,100);
    float last=0;int samples=0,cross=0,frames;
    while((frames=m.next(out))>0){
     for(int i=0;i<frames;i++,samples++){
      float x=out[2*i],y=out[2*i+1];
      check(Float.isFinite(x)&&Math.abs(x)<.31&&Float.isFinite(y));
      if(samples*speed<rate*.18)check(x==0&&y==0);
      if(ch==2)check(Math.abs(x*.16+y*.29)<.0001);else check(x==y);
      if(x>0&&last<=0)cross++;last=x;
     }
    }
    check(Math.abs(samples*speed-1.2*rate)<2);
    check(Math.abs(cross*speed-440)<12);
   }
  }
  File a=sample(48000,2,24,0),b=sample(48000,2,16,0);
  try(UsbMix m=new UsbMix(48000,1)){
   m.add(a,a,0,100);m.add(b,b,0,100);m.next(out);check(Math.abs(out[54])>.56);
   m.volume(a,0);m.volume(b,0);for(int i=0;i<5;i++)m.next(out);check(out[54]==0);
  }
  System.out.println("USB mix OK: offsets, 72 PCM/rate/speed cases, stereo phase, playback pitch and mix levels");
 }
}
