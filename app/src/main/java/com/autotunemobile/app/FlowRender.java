package com.autotunemobile.app;
import java.io.*;
import java.util.*;

/** Offline vocal guide. Phrase synthesis preserves liaison, with local time warps between word anchors. */
final class FlowRender {
 static final String EXAMPLE="J’entends la ville qui résonne\nSous les néons je reprends vie\nLa pluie dessine nos visages\nOn rentrera quand il fera jour";
 static final int RATE=22050;
 interface Synth {float[] say(String part,float speed)throws IOException;}
 interface Progress {void update(int percent)throws IOException;}
 private static int frame(int ms){return (int)Math.round(ms*(RATE/1000.));}
 private static int clamp(int x,int a,int b){return Math.max(a,Math.min(x,b));}
 private static void cancel()throws IOException{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();}
 static int origin(FlowScore s){return Math.max(0,s.words[0].startMs-3000);}
 static int end(FlowScore s){return s.words[s.words.length-1].endMs;}
 static void render(FlowScore score,File dest,Synth synth,Progress progress)throws IOException{
  int origin=origin(score);
  if(end(score)-origin>900000)throw new IOException("Pour le guide vocal, sélectionne au maximum 15 minutes de paroles.");
  int frames=frame(end(score)-origin+220);
  FlowScore.Word[] words=score.words;
  boolean ok=false;
  try{
   try(DataOutputStream out=new DataOutputStream(new BufferedOutputStream(new FileOutputStream(dest),65536))){
    header(out,frames);int cursor=0;
    for(int i=0;i<words.length;){
     cancel();progress.update(100*i/words.length);
     int j=i+1;
     while(j<words.length&&words[j].line==words[i].line&&words[j].startMs-words[j-1].endMs<105)j++;
     StringBuilder line=new StringBuilder();int units=0;
     for(int k=i;k<j;k++){
      if(k>i)line.append(' ');
      line.append(words[k].text);units+=Math.max(1,words[k].syllables);
     }
     if(line.length()>260)throw new IOException("Raccourcis la ligne "+(words[i].line+1)+" pour générer la voix.");
     int start=frame(words[i].startMs-origin),stop=frame(words[j-1].endMs-origin);
     int span=stop-start;
     if(span>RATE*30)throw new IOException("Phrase trop longue pour la voix. Coupe la ligne "+(words[i].line+1)+".");
     float speed=(float)Math.max(.86,Math.min(1.40,Math.sqrt((units*.178+.115)*RATE/span)));
     if(line.toString().matches(".*[\\p{L}\\p{N}].*")){
      float[] voice=synth.say(line.toString(),speed);
      if(voice==null||voice.length<150)throw new IOException("La voix n’a pas produit de son.");
      cancel();
      float[] fitted=fit(voice,words,i,j,span,score.style,score.variant);
      while(cursor<start){out.writeShort(0);cursor++;}
      writePhrase(out,fitted);
      cursor+=fitted.length;
     }
     i=j;
    }
    while(cursor<frames){out.writeShort(0);cursor++;}
    progress.update(100);cancel();
   }
   WavImport.validate(dest);ok=true;
  }finally{if(!ok)dest.delete();}
 }
 private static void header(OutputStream out,int n)throws IOException{
  VocalEngineer.text(out,"RIFF");VocalEngineer.le(out,36+n*2,4);VocalEngineer.text(out,"WAVEfmt ");
  VocalEngineer.le(out,16,4);VocalEngineer.le(out,1,2);VocalEngineer.le(out,1,2);
  VocalEngineer.le(out,RATE,4);VocalEngineer.le(out,RATE*2,4);VocalEngineer.le(out,2,2);
  VocalEngineer.le(out,16,2);VocalEngineer.text(out,"data");VocalEngineer.le(out,2*n,4);
 }
 private static void writePhrase(DataOutputStream out,float[] x)throws IOException{
  double sum=0,peak=.001;
  for(float v:x){sum+=v*v;peak=Math.max(peak,Math.abs(v));}
  double gain=Math.min(6,Math.min(.94/peak,.19/Math.sqrt(1e-10+sum/x.length)));
  for(int k=0;k<x.length;k++){
   double fade=Math.min(1,Math.min(k/90.,(x.length-1-k)/220.));
   out.writeShort(Short.reverseBytes((short)Math.round(32767*x[k]*gain*fade)));
  }
 }
 private static float[] fit(float[] src,FlowScore.Word[] words,int first,int limit,int total,int style,int variant)throws IOException{
  float pk=0;int left=0,right=src.length;
  for(float f:src)if(Float.isFinite(f))pk=Math.max(pk,Math.abs(f));
  if(pk<.0001f)throw new IOException("La phrase est inaudible.");
  while(left<right&&Math.abs(src[left])<pk*.022f)left++;
  while(right>left&&Math.abs(src[right-1])<pk*.014f)right--;
  left=Math.max(0,left-240);right=Math.min(src.length,right+500);
  int n=limit-first;
  int[] a=new int[n+1],b=new int[n+1];a[0]=left;a[n]=right;b[n]=total;
  double[] units=new double[n];double weight=0;
  for(int i=0;i<n;i++){
   FlowScore.Word w=words[first+i];
   units[i]=.38+.53*Math.max(1,w.syllables)+.045*Math.min(12,w.text.length());
   if(i==n-1)units[i]+=.3;
   weight+=units[i];
  }
  // Favor inter-word energy valleys near the relative phonetic duration.
  double done=0;
  for(int i=1;i<n;i++){
   done+=units[i-1];
   int pred=left+(int)Math.round((right-left)*done/weight);
   int margin=Math.min(1700,(int)((right-left)*Math.min(units[i-1],units[i])*.36/weight));
   int best=pred;double min=Double.MAX_VALUE;
   for(int k=Math.max(left,pred-margin);k<=Math.min(right-1,pred+margin);k+=40){
    double e=0;
    for(int s=Math.max(0,k-110);s<Math.min(src.length,k+110);s+=4)e+=src[s]*src[s];
    double bias=(k-pred)/(double)Math.max(1,margin);
    double cost=Math.log(.002+e)+1.55*bias*bias;
    if(cost<min){min=cost;best=k;}
   }
   a[i]=clamp(best,a[i-1]+1,right-(n-i));
   b[i]=clamp(frame(words[first+i].startMs-words[first].startMs),b[i-1]+1,total-(n-i));
  }
  // WSOLA. Lock each window to the score while selecting a nearby phase-matched join.
  final int hop=308,search=136;
  float[] output=new float[total+2*hop],chunk=new float[2*hop];
  double pitch=1;
  int word=0;
  for(int o=0;o<total;o+=hop){
   cancel();
   while(word+1<n&&o>=b[word+1])word++;
   double t=(o-b[word])/(double)(b[word+1]-b[word]);
   int wanted=a[word]+(int)Math.round(t*(a[word+1]-a[word]));
   int motif=(word+words[first].line+variant*2)%4;
   double semis;
   switch(style){
    case FlowArrange.MELODY:semis=(motif==0?0:motif==1?2:motif==2?3:-2)+.22*Math.sin(32.*o/RATE);break;
    case FlowArrange.TRAP:semis=-1.65+(motif==2?1.5:0);break;
    case FlowArrange.HYPER:semis=2.1+(motif==1?1.9:0);break;
    default:semis=-.64+(motif==0?.72:0);
   }
   pitch+=.34*(Math.pow(2,semis/12)-pitch);
   int pick=wanted;
   if(o!=0){
    double best=-2;
    int lo=Math.max(left,wanted-search),hi=Math.min(right-1,wanted+search);
    for(int q=lo;q<=hi;q+=3){
     double xy=0,xx=1e-8,yy=1e-8;
     for(int i=0;i<hop;i+=6){
      int k=q+(int)(i*pitch);if(k>=right)break;
      double x=src[k],y=output[o+i];xy+=x*y;xx+=x*x;yy+=y*y;
     }
     double v=xy/Math.sqrt(xx*yy)-.09*Math.abs(q-wanted)/search;
     if(v>best){best=v;pick=q;}
    }
   }
   for(int i=0;i<chunk.length;i++){
    double p=pick+i*pitch;int k=(int)p;
    chunk[i]=k+1>=right?0:(float)(src[k]+(src[k+1]-src[k])*(p-k));
   }
   for(int i=0;i<hop;i++){
    float mix=o==0?1:i/(float)hop;
    output[o+i]+=mix*(chunk[i]-output[o+i]);
    output[o+hop+i]=chunk[hop+i];
   }
  }
  return Arrays.copyOf(output,total);
 }
}
