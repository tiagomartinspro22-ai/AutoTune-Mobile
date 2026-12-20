package com.autotunemobile.app;
import java.io.*;
import java.util.*;

/** Rate conversion, timeline alignment and optional slow practice run off the USB callback. */
final class UsbMix implements Closeable {
 static final class Track implements Closeable {
  final File key;
  final RandomAccessFile in;
  final VocalEngineer.Format fmt;
  final long frames,start;
  final double step;
  volatile int volume;
  final byte[] cache=new byte[65536];
  long head=-1,tail=-1;
  double level;
  Track(File key,File pcm,int at,int gain,int rate)throws IOException{
   this.key=key;
   fmt=VocalEngineer.format(pcm);
   frames=fmt.frames();step=fmt.rate/(double)rate;
   start=Math.round((ClipOffset.read(key.getParentFile())-(long)at)*rate/1000.);
   level=gain*.01;volume=gain;
   in=new RandomAccessFile(pcm,"r");
  }
  void fill(long i)throws IOException{
   head=Math.max(0,i-1024);tail=Math.min(frames,head+cache.length/fmt.align);
   in.seek(fmt.offset+head*fmt.align);in.readFully(cache,0,(int)(tail-head)*fmt.align);
  }
  float read(int pos){
   int v=(cache[pos]&255)|(cache[pos+1]<<8);
   if(fmt.bits==16)return v/32768f;
   v=(v&65535)|(cache[pos+2]<<16);
   if(fmt.bits==24)return v/8388608f;
   return ((v&16777215)|(cache[pos+3]<<24))/2147483648f;
  }
  void add(float[] x,long origin,int count)throws IOException{
   double target=volume*.01;
   long first=Math.max(0,start-origin);
   if(first>=count||((origin-start)*step>=frames))return;
   if(level==0&&target==0)return;
   for(int i=(int)first;i<count;i++){
    double p=(origin+i-start)*step;
    long j=(long)p;
    if(j>=frames)break;
    if(j<head||j+1>=tail&&tail!=frames||j>=tail)fill(j);
    int a=(int)(j-head)*fmt.align,b=j+1<frames?a+fmt.align:a;
    float w=(float)(p-j);
    level+=(target-level)*.006;
    if(Math.abs(level-target)<.00001)level=target;
    float l=read(a)*(1-w)+read(b)*w,r=l;
    if(fmt.ch==2){int width=fmt.bits/8;r=read(a+width)*(1-w)+read(b+width)*w;}
    x[i*2]+=l*level;x[i*2+1]+=r*level;
   }
  }
  public void close()throws IOException{in.close();}
 }
 private final List<Track> tracks=new ArrayList<>();
 private final int rate,hop,search;
 private final float speed;
 private final float[] scratch,prior;
 private long length=0,cursor=0;
 UsbMix(int rate,float speed){
  if(rate<44100||rate>96000||speed<.7||speed>1||!Float.isFinite(speed))throw new IllegalArgumentException();
  this.rate=rate;this.speed=speed;hop=rate/50;search=rate/250;
  scratch=new float[4*(hop+search)];prior=new float[hop*2];
 }
 void add(File key,File pcm,int at,int volume)throws IOException{
  Track t=new Track(key,pcm,at,volume,rate);tracks.add(t);
  length=Math.max(length,t.start+Math.round(t.frames/t.step));
 }
 void volume(File key,int value){for(Track t:tracks)if(t.key.equals(key))t.volume=value;}
 private void mix(float[] out,long at,int frames)throws IOException{
  Arrays.fill(out,0,frames*2,0);
  for(Track t:tracks)t.add(out,at,frames);
 }
 // Similarity search on the stereo sum, common overlap for both channels.
 int next(float[] out)throws IOException{
  long remaining=Math.round(length/(double)speed)-cursor;
  if(remaining<=0)return 0;
  int n=(int)Math.min(hop,remaining);
  if(speed==1){mix(out,cursor,n);cursor+=n;return n;}
  long expected=Math.round(cursor*(double)speed);
  mix(scratch,expected-search,2*(hop+search));
  int best=search;double cost=-10;
  if(cursor>0)for(int offset=0;offset<=search*2;offset+=2){
   double xy=0,xx=.000001,yy=.000001;
   for(int j=0;j<hop*2;j+=16){
    int i=j+offset*2;
    float a=prior[j]+prior[j+1],b=scratch[i]+scratch[i+1];
    xy+=a*b;xx+=a*a;yy+=b*b;
   }
   double score=xy/Math.sqrt(xx*yy)-.085*Math.abs(offset-search)/search;
   if(score>cost){cost=score;best=offset;}
  }
  for(int i=0;i<2*n;i++){
   float w=cursor==0?1f:(i/2)/(float)hop;
   out[i]=scratch[2*best+i]*w+prior[i]*(1-w);
  }
  System.arraycopy(scratch,(best+hop)*2,prior,0,hop*2);
  cursor+=n;return n;
 }
 public void close(){
  for(Track t:tracks)try{t.close();}catch(IOException ignored){}
 }
}
