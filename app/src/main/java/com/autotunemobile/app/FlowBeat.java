package com.autotunemobile.app;

import java.io.*;
import java.util.Arrays;

/** Compact 5 ms onset map. Kick/snare and hook locations are acoustic estimates. */
final class FlowBeat {
 final int offset, length;
 final float[] low,high,bass,pulse;
 double bpm;
 int entry=-1,hook=-1,kicks,snares;
 private FlowBeat(int n,int offset){
  this.offset=offset;length=n*5;
  low=new float[n];high=new float[n];bass=new float[n];pulse=new float[n];
 }
 static FlowBeat scan(File pcm,int offset) throws IOException {
  VocalEngineer.Format f=VocalEngineer.format(pcm);
  int n=(int)Math.min(120000,f.frames()*200/f.rate);
  FlowBeat b=new FlowBeat(n,offset);
  if(n<400)return b;
  double lf=0,mf=0,lp=1-Math.exp(-2*Math.PI*155/f.rate),mp=1-Math.exp(-2*Math.PI*2150/f.rate);
  double prevL=0,prevH=0,prevM=0;
  int width=f.bits/8;
  byte[] buf=new byte[((f.rate+199)/200)*f.align];
  try(DataInputStream in=new DataInputStream(VocalEngineer.audio(pcm,f))){
   for(int i=0;i<n;i++){
    if((i&255)==0&&Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    int frames=(int)((long)(i+1)*f.rate/200-(long)i*f.rate/200);
    in.readFully(buf,0,frames*f.align);
    double l=0,m=0,h=0;
    for(int p=0;p<frames*f.align;p+=f.align){
     int q=p+width-1;
     double x=(buf[q]*256+(buf[q-1]&255))/32768.0;
     if(f.ch==2)x=.5*(x+(buf[q+width]*256+(buf[q+width-1]&255))/32768.0);
     lf+=lp*(x-lf);mf+=mp*(x-mf);
     l+=lf*lf;m+=(mf-lf)*(mf-lf);h+=(x-mf)*(x-mf);
    }
    l=Math.log1p(900*l/frames);m=Math.log1p(1300*m/frames);h=Math.log1p(3000*h/frames);
    b.bass[i]=(float)l;
    b.low[i]=(float)Math.max(0,l-prevL);
    b.high[i]=(float)Math.max(0,h-prevH);
    b.pulse[i]=(float)Math.max(0,m-prevM);
    prevL=prevL*.64+l*.36;prevM=prevM*.64+m*.36;prevH=prevH*.64+h*.36;
   }
  }
  norm(b.low);norm(b.high);norm(b.pulse);
  for(int i=0;i<n;i++){
   b.high[i]=.6f*b.high[i]+.4f*b.pulse[i];
   b.pulse[i]=.56f*b.low[i]+.44f*b.high[i];
  }
  float[] raw=b.pulse.clone();
  int lastKick=-24,lastSnare=-24;
  for(int i=0;i<n;i++){
   b.pulse[i]=.4f*raw[i]+.22f*(raw[Math.max(0,i-1)]+raw[Math.min(n-1,i+1)])
       +.08f*(raw[Math.max(0,i-2)]+raw[Math.min(n-1,i+2)]);
   if(b.low[i]>.57f&&i-lastKick>22){b.kicks++;lastKick=i;}
   if(b.high[i]>.57f&&b.low[i]<.58f&&i-lastSnare>26){b.snares++;lastSnare=i;}
  }
  b.detect();
  return b;
 }
 private static void norm(float[] x){
  float[] s=x.clone();Arrays.sort(s);float scale=Math.max(.16f,s[(int)(s.length*.988)]);
  for(int i=0;i<x.length;i++)x[i]=Math.min(1.5f,x[i]/scale);
 }
 private double corr(float[] x,int lag){
  double xx=0,yy=0,xy=0;
  int stride=Math.max(1,x.length/30000);
  for(int i=lag;i<x.length;i+=stride){
   double a=x[i],b=x[i-lag];xx+=a*a;yy+=b*b;xy+=a*b;
  }
  return xy/Math.sqrt(1e-10+xx*yy);
 }
 private static double at(double[] a,double i){
  int k=(int)i;return a[k]+(i-k)*(a[k+1]-a[k]);
 }
 private void detect(){
  int n=pulse.length;float[] x=new float[n];double mean=0;
  for(float p:pulse)mean+=p/n;
  if(mean<.0001)return;
  for(int i=0;i<n;i++)x[i]=(float)(pulse[i]-mean);
  double[] ac=new double[804];
  for(int i=50;i<ac.length;i++)ac[i]=corr(x,i);
  double best=.18,period=0;
  for(int k=1000;k<=4000;k++){
   double lag=k/20.,tempo=12000/lag;
   double fit=at(ac,lag)+.52*at(ac,lag*2)+.32*at(ac,lag*3)+.21*at(ac,lag*4);
   if(lag>=100)fit-=.22*Math.max(0,at(ac,lag*.5));
   fit*=tempo<78?.86:tempo>178?.90:1;
   if(fit>best){best=fit;period=lag;}
  }
  if(period==0)return;
  // Refine from the repeated attacks. Sub-frame precision matters over long verses.
  double slope=period,origin=0,max=-1;
  for(int p=0;p<Math.round(period);p++){
   double sum=0;
   for(double z=p;z<n;z+=period)sum+=pulse[(int)z]+.22*low[(int)z];
   if(sum>max){max=sum;origin=p;}
  }
  for(int pass=0;pass<3;pass++){
   double sw=0,sx=0,sy=0,sxx=0,sxy=0;
   for(int k=0;k*slope+origin<n;k++){
    int guess=(int)Math.round(k*slope+origin),pk=-1;double peak=.13;
    for(int j=Math.max(0,guess-10);j<=Math.min(n-1,guess+10);j++){
     double v=(pulse[j]+.18*low[j])*(1-.025*Math.abs(j-guess));
     if(v>peak){peak=v;pk=j;}
    }
    if(pk<0)continue;
    sw+=peak;sx+=k*peak;sy+=pk*peak;sxx+=k*k*peak;sxy+=k*pk*peak;
   }
   if(sw<2||sw*sxx-sx*sx<1e-5)return;
   double fit=(sxy*sw-sx*sy)/(sw*sxx-sx*sx);
   if(Math.abs(fit-period)>.65)break;
   slope=fit;origin=(sy-slope*sx)/sw;
  }
  bpm=Math.round(12000/slope*100)/100.;
  if(Math.abs(bpm-Math.rint(bpm))<.055)bpm=Math.rint(bpm);
  if(!(bpm>=40&&bpm<=240)){bpm=0;return;}
  while(origin>slope*.9)origin-=slope;
  for(double t=origin;t<n;t+=slope){
   int g=(int)Math.round(t),k=localPeak(g,7,0);
   if(k>=0&&pulse[k]>.15){
    entry=offset+Math.max(0,(k-1)*5);break;
   }
  }
  if(entry>=0)hook=chorus(slope,(entry-offset)/5);
 }
 /** Compare non-overlapping four-bar passages; require a repeated, energetic motif. */
 private int chorus(double period,int first){
  int beats=(int)((pulse.length-first)/period);
  if(beats<48)return -1;
  double[][] v=new double[beats][5];
  double avg=0,avgBass=0;
  for(int b=0;b<beats;b++){
   int l=(int)(first+b*period),r=(int)(first+(b+1)*period);
   for(int i=l;i<r;i++){
    v[b][0]+=bass[i]/(r-l);
    v[b][1]+=low[i]/(r-l);v[b][2]+=high[i]/(r-l);
    int slot=i-l<(r-l)/2?3:4;v[b][slot]=Math.max(v[b][slot],pulse[i]);
   }
   avgBass+=v[b][0]/beats;
  }
  double[] level=new double[beats];
  for(int b=0;b<beats;b++){
   v[b][0]/=Math.max(.15,avgBass);
   v[b][1]*=6;v[b][2]*=6;
   level[b]=.5*v[b][0]+v[b][1]+v[b][2]+.3*(v[b][3]+v[b][4]);
   avg+=level[b]/beats;
  }
  double best=0;int selected=-1;
  for(int b=4;b+16<=beats;b+=4){
   double loud=0,before=0;for(int k=0;k<16;k++)loud+=level[b+k]/16;
   for(int k=b-4;k<b;k++)before+=level[k]/4;
   if(loud<avg*1.065||loud<before*1.12)continue;
   for(int j=b+16;j+16<=beats;j+=4){
    double dot=0,aa=0,bb=0,again=0;
    for(int k=0;k<16;k++){
     again+=level[j+k]/16;
     for(int q=0;q<5;q++){
      double a=v[b+k][q],c=v[j+k][q];dot+=a*c;aa+=a*a;bb+=c*c;
     }
    }
    double sim=2*dot/(aa+bb+1e-6);
    double score=sim*(loud-.32*before+.26*again);
    if(sim>.86&&again>avg*1.04&&score>best){best=score;selected=b;}
   }
  }
  return selected<0?-1:offset+(int)Math.round((first+selected*period)*5);
 }
 private int localPeak(int frame,int window,int kind){
  int pk=-1;double best=.10;
  for(int i=Math.max(0,frame-window);i<=Math.min(frame+window,pulse.length-1);i++){
   double weight=kind==1?.35*low[i]:kind==2?.4*high[i]:0;
   double value=(pulse[i]+weight)*(1-.5*Math.abs(i-frame)/(window+1.));
   if(value>best){best=value;pk=i;}
  }
  return pk;
 }
 int snap(int when,int window,int kind){
  int pk=localPeak(Math.round((when-offset)/5f),window/5,kind);
  return pk<0?when:Math.max(0,Math.min(when+window,Math.max(when-window,offset+pk*5-5)));
 }
 float energy(int ms){
  int j=(ms-offset)/5;if(j<0||j>=bass.length)return 0;
  float sum=0;int end=Math.min(bass.length,j+100);
  for(int i=j;i<end;i++)sum+=bass[i];
  return Math.min(1,sum/(end-j)/3);
 }
}
