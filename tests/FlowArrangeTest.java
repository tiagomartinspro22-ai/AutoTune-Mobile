package com.autotunemobile.app;
import java.io.*;
import java.util.*;

public final class FlowArrangeTest {
 static void check(boolean yes){if(!yes)throw new AssertionError();}
 static void backing(File f,int tempo,boolean silence)throws Exception{
  int sr=16000;
  int n=(int)(sr*(.62+128*60./tempo));
  Random rand=new Random(14);
  try(OutputStream s=new BufferedOutputStream(new FileOutputStream(f))){
   VocalEngineer.text(s,"RIFF");VocalEngineer.le(s,36+2*n,4);VocalEngineer.text(s,"WAVEfmt ");
   VocalEngineer.le(s,16,4);VocalEngineer.le(s,1,2);VocalEngineer.le(s,1,2);
   VocalEngineer.le(s,sr,4);VocalEngineer.le(s,2*sr,4);VocalEngineer.le(s,2,2);
   VocalEngineer.le(s,16,2);VocalEngineer.text(s,"data");VocalEngineer.le(s,n*2,4);
   for(int i=0;i<n;i++){
    double t=i/(double)sr-.62,pos=t*tempo/60;int b=(int)pos;
    double u=(pos-b)*60/tempo;
    boolean hook=b%64>=16&&b%64<32;
    double media=0;
    if(t>=0&&!silence){
     media=(b%2==0?.58:.26)*Math.sin(2*Math.PI*62*u)*Math.exp(-u*21);
     if(b%2==1)media+=.52*(2*rand.nextDouble()-1)*Math.exp(-u*28);
     if(hook)media+=.22*Math.sin(2*Math.PI*91*t)+.06*(rand.nextDouble()-.5);
    }
    VocalEngineer.le(s,Math.round(30500*media),2);
   }
  }
 }
 public static void main(String[] args)throws Exception{
  File file=File.createTempFile("flow-test",".wav");
  try{
   for(int bpm:new int[]{85,100,120,140,155,170}){
    backing(file,bpm,false);
    FlowBeat b=FlowBeat.scan(file,2000);
    System.out.println(bpm+" -> "+b.bpm+", entry "+b.entry+", hook "+b.hook+", kicks "+b.kicks+", snares "+b.snares);
    check(Math.abs(b.bpm-bpm)<.3&&Math.abs(b.entry-2620)<35);
    check(b.hook>0&&Math.abs(b.hook-(2620+16*60000.0/bpm))<75);
    check(b.kicks>10&&b.snares>10);
    String txt="Ce soir mes souvenirs partent en fumée\nOn court vers la ville alors que le temps s’enfuit\n\nJe reviens";
    Set<String> shapes=new HashSet<>();
    for(int style=3;style<7;style++)for(int variant=0;variant<2;variant++){
     FlowScore s=new FlowScore(txt,bpm,2.620,style,variant,b);
     check(s.words[0].startMs==2620);
     int end=0;
     for(FlowScore.Word w:s.words){check(w.startMs>=end&&w.endMs>w.startMs);end=w.endMs;}
     check(s.words.length==txt.split("\\s+").length);
     shapes.add(s.timings());
     FlowScore restored=new FlowScore(txt,bpm,2.620,style,variant,null);
     restored.restoreTimings(s.timings());
     check(restored.timings().equals(s.timings()));
    }
    check(shapes.size()==8);
   }
   backing(file,130,true);
   FlowBeat none=FlowBeat.scan(file,0);check(none.bpm==0&&none.hook<0&&none.entry<0);
  }finally{file.delete();}
 }
}
