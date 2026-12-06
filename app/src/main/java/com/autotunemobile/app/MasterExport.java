package com.autotunemobile.app;
import java.io.*;
import java.util.*;
/** Offline stereo mix at 48 kHz, streaming source frames, peak-safe 24-bit PCM. */
final class MasterExport {
 static final int RATE=48000;
 static final long MAX_FRAMES=RATE*30L*60;
 static final class Track {
  final File file;final int offset,volume;
  Track(File f,int o,int v){file=f;offset=ClipOffset.clamp(o);volume=Math.max(0,Math.min(100,v));}
 }
 static final class Result {final double peak,gain;final long frames;Result(double p,double g,long n){peak=p;gain=g;frames=n;}}
 static final class Reader implements Closeable {
  final VocalEngineer.Format f;final InputStream in;final long start,length;final double gain;
  long index=0;double l,r,nextL,nextR;
  Reader(Track t)throws IOException{f=VocalEngineer.format(t.file);start=Math.round(t.offset*RATE/1000.0);length=(long)Math.ceil(f.frames()*(double)RATE/f.rate);gain=t.volume/100.0;in=VocalEngineer.audio(t.file,f);try{l=VocalEngineer.sample(in,f.bits);r=f.ch==2?VocalEngineer.sample(in,f.bits):l;advanceNext();}catch(IOException e){in.close();throw e;}}
  void advanceNext()throws IOException{if(index+1<f.frames()){nextL=VocalEngineer.sample(in,f.bits);nextR=f.ch==2?VocalEngineer.sample(in,f.bits):nextL;}else{nextL=l;nextR=r;}}
  void mix(long frame,double[] sum)throws IOException{long local=frame-start;if(local<0||local>=length)return;double pos=local*(double)f.rate/RATE;long want=Math.min(f.frames()-1,(long)pos);while(index<want){l=nextL;r=nextR;index++;advanceNext();}double frac=pos-want;sum[0]+=(l+(nextL-l)*frac)*gain;sum[1]+=(r+(nextR-r)*frac)*gain;}
  public void close()throws IOException{in.close();}
 }
 static double pass(List<Track> tracks,long frames,OutputStream out,double gain)throws IOException{
  List<Reader> readers=new ArrayList<>();double peak=0;double[] sum=new double[2];
  try{for(Track t:tracks)if(t.volume>0)readers.add(new Reader(t));for(long i=0;i<frames;i++){if((i&8191)==0&&Thread.currentThread().isInterrupted())throw new InterruptedIOException();sum[0]=sum[1]=0;for(Reader r:readers)r.mix(i,sum);for(double x:sum){peak=Math.max(peak,Math.abs(x));if(out!=null)VocalEngineer.le(out,Math.round(VocalEngineer.clamp(x*gain,-1,1)*8388607),3);}}}finally{for(Reader r:readers)try{r.close();}catch(IOException ignored){}}
  return peak;
 }
 static Result render(List<Track> tracks,File dest)throws IOException{
  if(tracks.isEmpty()||tracks.size()>32||dest.exists())throw new IOException("Export : 1 à 32 pistes, destination nouvelle");
  long frames=0;for(Track t:tracks){VocalEngineer.Format f=VocalEngineer.format(t.file);frames=Math.max(frames,Math.round(t.offset*RATE/1000.0)+(long)Math.ceil(f.frames()*(double)RATE/f.rate));}
  if(frames<=0||frames>MAX_FRAMES)throw new IOException("Durée maximale : 30 minutes");
  double peak=pass(tracks,frames,null,1),gain=peak>0?Math.min(1,Math.pow(10,-1/20.0)/peak):1;long bytes=frames*6;boolean ok=false;
  try{try(OutputStream out=new BufferedOutputStream(new FileOutputStream(dest),65536)){VocalEngineer.text(out,"RIFF");VocalEngineer.le(out,36+bytes,4);VocalEngineer.text(out,"WAVEfmt ");VocalEngineer.le(out,16,4);VocalEngineer.le(out,1,2);VocalEngineer.le(out,2,2);VocalEngineer.le(out,RATE,4);VocalEngineer.le(out,RATE*6,4);VocalEngineer.le(out,6,2);VocalEngineer.le(out,24,2);VocalEngineer.text(out,"data");VocalEngineer.le(out,bytes,4);pass(tracks,frames,out,gain);}WavImport.validate(dest);ok=true;}finally{if(!ok)dest.delete();}
  return new Result(peak,gain,frames);
 }
}
