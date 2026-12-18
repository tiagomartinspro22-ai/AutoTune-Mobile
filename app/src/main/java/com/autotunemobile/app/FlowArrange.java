package com.autotunemobile.app;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Plan at phrase level, then allocate syllables to subdivisions within each phrase. */
final class FlowArrange {
 static final int RAP=3,MELODY=4,TRAP=5,HYPER=6;
 static final String[] NAMES={"Rap","Mélodique","Trap","Hyperpop"};
 private static final Pattern TOKEN=Pattern.compile("[^\\s\\p{Z}]+");
 private static final class Part {
  final String text;
  final int syl;
  final boolean pause;
  Part(String s){
   text=s;syl=FlowScore.countSyllables(s);
   pause=",.:!?;…".indexOf(s.charAt(s.length()-1))>=0;
  }
 }
 private final double beat;
 private final int origin,style,variant;
 private final FlowBeat music;
 private final ArrayList<FlowScore.Word> words=new ArrayList<>();
 private int line=0,halfBars=0;
 FlowArrange(double bpm,double start,int style,int variant,FlowBeat music){
  this.style=style;this.variant=variant;this.music=music;
  beat=60000/bpm;origin=(int)Math.round(1000*start);
 }
 private int ms(double beats){return origin+(int)Math.round(beats*beat);}
 FlowScore.Word[] build(String text){
  int max=style==MELODY?11:style==HYPER?16:14;
  for(String raw:text.split("\\R",-1)){
   Matcher m=TOKEN.matcher(raw);
   ArrayList<Part> group=new ArrayList<>();
   int syllables=0;
   while(m.find()){
    Part p=new Part(m.group());
    if(!group.isEmpty()&&(syllables+p.syl>max||group.size()>=12||
        syllables>=max*.55&&group.get(group.size()-1).pause)){
     arrange(group,syllables);group.clear();syllables=0;
    }
    group.add(p);syllables+=Math.max(1,p.syl);
   }
   if(group.isEmpty()){halfBars+=2;continue;}
   arrange(group,syllables);
  }
  if(words.isEmpty())throw new IllegalArgumentException();
  return words.toArray(new FlowScore.Word[0]);
 }
 private void arrange(List<Part> group,int syl){
  int n=group.size();
  int feel=(line+variant)%4;
  double from=halfBars*2.;
  float drive=music==null?.45f:music.energy(ms(from));
  int[] pace={147,212,139,122};
  double need=syl*pace[style-RAP]*(1.04-.08*drive)+185;
  int units=syl<=3&&need<beat*1.95?1:2;
  while(need>units*2*beat*1.06)units+=2;
  int length=2*units;
  double breath=Math.min(length*.24,Math.max(160/beat,style==MELODY?.55:feel==1?.66:.4));
  double delay=words.isEmpty()?0:style==TRAP?(feel%2==1?.333:0):
      style==HYPER?(feel==0?.25:0):style==MELODY?(feel==2?.25:0):(feel==1?.25:0);
  double span=length-breath-delay;
  double[] weights=new double[n];
  double sum=0;
  for(int i=0;i<n;i++){
   Part p=group.get(i);
   int pos=(i+feel*2)%6;
   double ratio;
   switch(style){
    case TRAP:ratio=new double[]{.67,.67,.76,1.42,.79,1.3}[pos];break;
    case MELODY:ratio=(i==n-1?1.86:pos%3==0?1.22:.94);break;
    case HYPER:ratio=new double[]{1.32,.68,.67,.67,.92,1.4}[pos];break;
    default:ratio=new double[]{1.18,.92,1.03,.86,.92,1.09}[pos];
   }
   if(i==n-1&&style!=MELODY)ratio*=1.22;
   weights[i]=(.56+.58*Math.max(1,p.syl))*ratio+(p.pause&&i<n-1?.74:0);
   sum+=weights[i];
  }
  int[] boundaries=new int[n+1];
  boundaries[0]=ms(from+delay);boundaries[n]=ms(from+length-breath);
  int min=Math.min(style==MELODY?150:style==HYPER?86:100,(boundaries[n]-boundaries[0])/(n+1));
  if(music!=null&&!words.isEmpty())boundaries[0]=music.snap(boundaries[0],42,1);
  double cumulative=0;
  for(int i=1;i<n;i++){
   cumulative+=weights[i-1];
   double desired=from+delay+span*cumulative/sum;
   int grid=style==TRAP?3:style==HYPER?8:4;
   double quant=Math.rint(desired*grid)/grid;
   double swing=(style==RAP&&Math.round(quant*4)%2==1?.045:0);
   int target=ms(.84*quant+.16*desired+swing);
   if(music!=null)target=music.snap(target,(int)Math.min(54,beat*.10),i==n-1?2:i%2==0?1:0);
   boundaries[i]=Math.max(boundaries[i-1]+min,Math.min(target,boundaries[n]-(n-i)*min));
  }
  for(int i=0;i<n;i++){
   Part p=group.get(i);
   int a=boundaries[i],z=boundaries[i+1];
   if(i<n-1&&p.pause)z-=Math.min(155,(z-a)/3);
   int tick=(int)Math.round(4*(a-origin)/beat);
   words.add(new FlowScore.Word(p.text,line,p.syl,tick,a,z));
  }
  line++;halfBars+=units;
 }
}
