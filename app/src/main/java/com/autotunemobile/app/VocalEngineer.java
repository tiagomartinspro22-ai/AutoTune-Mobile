package com.autotunemobile.app;
import java.io.*;
import java.util.*;
/** Offline, deterministic single-take processing; no network or AI API.
 * Linked channels, causal high-pass, soft downward expansion and compression.
 * Two-pass peak normalization, 24-bit PCM output. Never modifies the input.
 */
final class VocalEngineer {
 static final int CLEAN=0,MIX=1,COMP=2;
 static final class Format {
  int rate,ch,bits,align;long offset,bytes;
  long frames(){return bytes/align;}
 }
 static final class Report {
  final double peak,rms,noise;final long frames;
  Report(double p,double r,double n,long f){peak=p;rms=r;noise=n;frames=f;}
  String summary(){return String.format(Locale.FRANCE,"Pic %.1f dBFS · RMS %.1f dBFS · bruit estimé %.1f dBFS",db(peak),db(rms),db(noise));}
 }
 static double db(double x){return 20*Math.log10(Math.max(1e-8,x));}
 static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
 static Format format(File f)throws IOException{
  WavImport.validate(f);Format a=new Format();
  try(RandomAccessFile r=new RandomAccessFile(f,"r")){
   r.seek(4);long end=WavImport.u32(r)+8;r.seek(12);
   while(r.getFilePointer()+8<=end){
    int id=r.readInt();long len=WavImport.u32(r),pos=r.getFilePointer();
    if(id==0x666d7420){WavImport.u16(r);a.ch=WavImport.u16(r);a.rate=(int)WavImport.u32(r);WavImport.u32(r);a.align=WavImport.u16(r);a.bits=WavImport.u16(r);}
    if(id==0x64617461){a.offset=pos;a.bytes=len;break;}
    r.seek(pos+len+(len&1));
   }
  }
  if(a.offset==0||a.align==0||a.frames()<1||a.bytes>512L*1024*1024)throw new IOException("Prise WAV invalide ou trop grande");
  return a;
 }
 static InputStream audio(File f,Format a)throws IOException{FileInputStream in=new FileInputStream(f);try{in.getChannel().position(a.offset);return new BufferedInputStream(in,65536);}catch(IOException e){in.close();throw e;}}
 static double sample(InputStream in,int bits)throws IOException{
  int n=bits/8,v=0;for(int k=0;k<n;k++){int b=in.read();if(b<0)throw new EOFException();v|=b<<(8*k);}
  if(bits<32)v=(v<<(32-bits))>>(32-bits);
  return v/Math.scalb(1.0,bits-1);
 }
 static Report analyze(File src,Format a)throws IOException{
  double peak=0,sum=0,block=0;long cnt=0;int window=Math.max(1,a.rate/50),used=0;
  long[] hist=new long[101];long windows=0;
  try(InputStream in=audio(src,a)){
   for(long i=0;i<a.frames();i++){for(int c=0;c<a.ch;c++){double x=sample(in,a.bits);peak=Math.max(peak,Math.abs(x));sum+=x*x;block+=x*x;cnt++;}
    if(++used==window||i+1==a.frames()){double level=db(Math.sqrt(block/(used*a.ch)));int bin=(int)clamp(Math.round(level)+100,0,100);hist[bin]++;windows++;block=0;used=0;}
   }
  }
  // 10th percentile of short-window RMS; not a noise measurement when singing continuously.
  long goal=Math.max(1,(windows+9)/10),acc=0;int bin=0;for(;bin<100;bin++){acc+=hist[bin];if(acc>=goal)break;}
  return new Report(peak,Math.sqrt(sum/Math.max(1,cnt)),Math.pow(10,(bin-100)/20.0),a.frames());
 }
 static final class Chain {
  final double hp,attack,release,gAttack,gRelease,threshold;final boolean mix,compressOnly;
  final double[] prevX,prevY;double env=0,gain=1;
  Chain(Format a,Report r,int mode){
   mix=mode==MIX||mode==COMP;compressOnly=mode==COMP;hp=Math.exp(-2*Math.PI*75/a.rate);
   attack=1-Math.exp(-1.0/(a.rate*.008));release=1-Math.exp(-1.0/(a.rate*.12));
   gAttack=1-Math.exp(-1.0/(a.rate*.005));gRelease=1-Math.exp(-1.0/(a.rate*.16));
   // Conservative threshold cap avoids suppressing soft syllables in noisy/continuous vocals.
   threshold=clamp(r.noise*2,.0005,.012);
   prevX=new double[a.ch];prevY=new double[a.ch];
  }
  void process(double[] x){
   double level=0;
   for(int c=0;c<x.length;c++){double v=compressOnly?x[c]:hp*(prevY[c]+x[c]-prevX[c]);prevX[c]=x[c];prevY[c]=v;x[c]=v;level=Math.max(level,Math.abs(v));}
   env+=(level-env)*(level>env?attack:release);
   double desired=clamp(Math.sqrt(env/threshold),.32,1);
   gain+=(desired-gain)*(desired>gain?gAttack:gRelease);
   double comp=mix?Math.pow(10,-Math.max(0,db(env)+18)*.58/20):1;
   for(int c=0;c<x.length;c++)x[c]*=(compressOnly?1:gain)*comp;
  }
 }
 static void le(OutputStream o,long v,int n)throws IOException{for(int i=0;i<n;i++)o.write((int)(v>>(i*8))&255);}
 static void text(OutputStream o,String s)throws IOException{o.write(s.getBytes(java.nio.charset.StandardCharsets.US_ASCII));}
 static double pass(File src,Format a,Report r,int mode,OutputStream out,double gain)throws IOException{
  Chain chain=new Chain(a,r,mode);double peak=0;double[] x=new double[a.ch];
  try(InputStream in=audio(src,a)){for(long i=0;i<a.frames();i++){if((i&8191)==0&&Thread.currentThread().isInterrupted())throw new InterruptedIOException();
   for(int c=0;c<a.ch;c++)x[c]=sample(in,a.bits);chain.process(x);
   for(double v:x){peak=Math.max(peak,Math.abs(v));if(out!=null)le(out,Math.round(clamp(v*gain,-1,1)*8388607),3);}
  }}return peak;
 }
 static Report render(File src,File dst,int mode)throws IOException{
  if(mode!=CLEAN&&mode!=MIX&&mode!=COMP)throw new IOException("Mode inconnu");
  if(src.getCanonicalFile().equals(dst.getCanonicalFile())||dst.exists())throw new IOException("Destination existante");
  Format a=format(src);Report r=analyze(src,a);double peak=pass(src,a,r,mode,null,1);
  // Clean maintains input level; mix targets -1.5 dBFS, capped at +12 dB gain.
  double gain=mode==MIX&&peak>1e-7?Math.min(4,Math.pow(10,-1.5/20)/peak):1;
  long bytes=a.frames()*a.ch*3,pad=bytes&1;
  if(bytes+36+pad>0xffffffffL)throw new IOException("WAV trop grand");
  boolean ok=false;
  try{try(OutputStream o=new BufferedOutputStream(new FileOutputStream(dst),65536)){
   text(o,"RIFF");le(o,36+bytes+pad,4);text(o,"WAVEfmt ");le(o,16,4);le(o,1,2);le(o,a.ch,2);le(o,a.rate,4);le(o,a.rate*a.ch*3L,4);le(o,a.ch*3,2);le(o,24,2);text(o,"data");le(o,bytes,4);
   pass(src,a,r,mode,o,gain);if(pad!=0)o.write(0);
  }WavImport.validate(dst);ok=true;}finally{if(!ok)dst.delete();}
  return analyze(dst,format(dst));
 }
}
