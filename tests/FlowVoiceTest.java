package com.autotunemobile.app;
import java.io.*;
public final class FlowVoiceTest {
 public static void main(String[] args)throws Exception{
  File stage=FlowVoice.unpack(new File(args[0]),new FileInputStream(args[1]));
  try(FlowVoice v=new FlowVoice(stage)){
   for(String text:new String[]{"Je descends sur la plage","J'ai le cœur qui bat","La nuit s’allume, les néons dansent."}){
    float[] a=v.speak(text,1.08f);double sum=0;
    for(float sample:a)sum+=sample*sample;
    if(!(a.length>4000&&sum/a.length>1e-6&&Double.isFinite(sum)))throw new AssertionError();
    System.out.println("French guide: "+a.length+" samples, RMS "+Math.sqrt(sum/a.length));
   }
   for(int mode=3;mode<=6;mode++){
    FlowScore score=new FlowScore(FlowRender.EXAMPLE,120,0,mode);
    File dest=mode==3?new File(args[2]):new File(args[0],"test-"+mode+".wav");
    FlowRender.render(score,dest,v::speak,p->{});
    VocalEngineer.Format meta=VocalEngineer.format(dest);
    VocalEngineer.Report report=VocalEngineer.analyze(dest,meta);
    if(!(report.peak>.02&&report.peak<.97&&report.rms>.003&&Math.abs(report.frames*1000./meta.rate-FlowRender.end(score)+FlowRender.origin(score)-220)<1))throw new AssertionError(report.summary());
    System.out.println("Rendered flow "+mode+" peak "+report.peak+" RMS "+report.rms);
   }
  }
 }
}
