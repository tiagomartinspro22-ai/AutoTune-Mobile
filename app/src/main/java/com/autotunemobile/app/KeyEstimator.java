package com.autotunemobile.app;

import java.util.Arrays;

/** Offline key estimation from the backing track, not the microphone.
 *  FFT chroma, local peak interpolation, spectral whitening and template correlation.
 *  A key estimate is a suggestion, not a guarantee of the correct melody.
 */
public final class KeyEstimator {
 private static final int N=8192, HOP=4096, MAX_WINDOWS=1500;
 private static final double[] MAJOR={6.35,2.23,3.48,2.33,4.38,4.09,2.52,5.19,2.39,3.66,2.29,2.88};
 private static final double[] MINOR={6.33,2.68,3.52,5.38,2.60,3.53,2.54,4.75,3.98,2.69,3.34,3.17};
 private static final String[] NAMES={"C","C#","D","D#","E","F","F#","G","G#","A","A#","B"};
 private final double[] samples=new double[N], re=new double[N], im=new double[N], power=new double[N/2], chroma=new double[12], window=new double[N];
 private int count=0, windows=0, useful=0,rate;
 public KeyEstimator(int sampleRate){rate=sampleRate;for(int i=0;i<N;i++)window[i]=.5-.5*Math.cos(2*Math.PI*i/(N-1));}
 public boolean full(){return windows>=MAX_WINDOWS;}
 public void push(float sample){if(full())return;samples[count++]=Float.isFinite(sample)?sample:0;if(count==N){analyze();System.arraycopy(samples,HOP,samples,0,N-HOP);count=N-HOP;}}
 private void analyze(){
  windows++;double rms=0;for(int i=0;i<N;i++){rms+=samples[i]*samples[i];re[i]=samples[i]*window[i];im[i]=0;}
  if(rms/N<1e-7)return;
  for(int i=1,j=0;i<N;i++){int b=N>>1;for(; (j&b)!=0;b>>=1)j^=b;j^=b;if(i<j){double x=re[i];re[i]=re[j];re[j]=x;}}
  for(int len=2;len<=N;len<<=1){double angle=-2*Math.PI/len,wr0=Math.cos(angle),wi0=Math.sin(angle);for(int i=0;i<N;i+=len){double wr=1,wi=0;for(int j=0;j<len/2;j++){int a=i+j,b=a+len/2;double xr=re[b]*wr-im[b]*wi,xi=re[b]*wi+im[b]*wr;re[b]=re[a]-xr;im[b]=im[a]-xi;re[a]+=xr;im[a]+=xi;double next=wr*wr0-wi*wi0;wi=wr*wi0+wi*wr0;wr=next;}}}
  for(int i=0;i<power.length;i++)power[i]=Math.hypot(re[i],im[i]);
  double[] local=new double[12];double total=0;
  int low=Math.max(2,(int)Math.ceil(55.0*N/rate)),high=Math.min(power.length-2,(int)(2100.0*N/rate));
  double max=0;for(int i=low;i<=high;i++)max=Math.max(max,power[i]);
  if(max<=0)return;
  for(int i=low;i<=high;i++){
   double a=power[i-1],b=power[i],c=power[i+1];
   if(b<a||b<=c||b<max*.025)continue;
   double d=a-2*b+c,frac=Math.abs(d)>1e-12?Math.max(-.5,Math.min(.5,.5*(a-c)/d)):0;
   double hz=(i+frac)*rate/N,m=69+12*Math.log(hz/440)/Math.log(2);
   int note=(int)Math.round(m),pc=Math.floorMod(note,12);
   double tuning=Math.abs(m-note);if(tuning>.43)continue;
   // Bass and midrange carry more harmonic information than bright percussion.
   double weight=Math.sqrt(b/max)*Math.pow(220/Math.max(110,hz),.30)*(1-tuning);
   local[pc]+=weight;total+=weight;
  }
  if(total<.001)return;
  useful++;for(int i=0;i<12;i++)chroma[i]+=local[i]/total;
 }
 private static double corr(double[] x,double[] profile,int key){
  double ax=0,ay=0;for(int i=0;i<12;i++){ax+=x[i];ay+=profile[i];}ax/=12;ay/=12;
  double dot=0,xx=0,yy=0;for(int i=0;i<12;i++){double a=x[(i+key)%12]-ax,b=profile[i]-ay;dot+=a*b;xx+=a*a;yy+=b*b;}
  return xx*yy>1e-20?dot/Math.sqrt(xx*yy):0;
 }
 public static final class Result {
  public final int key,mode,alternateKey,alternateMode,windows;
  public final double score,margin;
  Result(int key,int mode,int alt,int altMode,int windows,double score,double margin){this.key=key;this.mode=mode;alternateKey=alt;alternateMode=altMode;this.windows=windows;this.score=score;this.margin=margin;}
  public boolean usable(){return windows>=12&&score>=.55&&margin>=.055;}
  public String name(){return NAMES[key]+(mode==1?" majeur":" mineur");}
  public String alternate(){return NAMES[alternateKey]+(alternateMode==1?" majeur":" mineur");}
 }
 public Result result(){
  double best=-2,second=-2;int bi=0,si=0;
  for(int i=0;i<24;i++){double v=corr(chroma,i<12?MAJOR:MINOR,i%12);if(v>best){second=best;si=bi;best=v;bi=i;}else if(v>second){second=v;si=i;}}
  return new Result(bi%12,bi/12+1,si%12,si/12+1,useful,best,best-second);
 }
}
