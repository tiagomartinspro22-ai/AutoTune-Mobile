package com.autotunemobile.app;

public class PracticePlanTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  PracticePlan bars=new PracticePlan(null,700,7950,120);
  check(bars.nearest()==-1&&bars.bars(700,2).end==4700&&bars.bars(700,4).end==7950);
  check(PracticePlan.tempo(Double.NaN)==120&&PracticePlan.tempo(40)==40&&PracticePlan.tempo(240)==240);
  try{bars.bars(8000,2);throw new AssertionError();}catch(IllegalArgumentException expected){}
  check(PracticePlan.elapsed(4500,.75f)==6000&&PracticePlan.elapsed(850,.85f)==1000);
  for(int i=0;i<100;i++){
   check(PracticePlan.voice(0,i)==(i%2==0));
   check(PracticePlan.voice(1,i)&&!PracticePlan.voice(2,i));
  }
  for(int style=3;style<7;style++)for(int variant=0;variant<2;variant++)
  for(double bpm:new double[]{40,73.5,120,155,240}){
   FlowScore s=new FlowScore("J’attends demain\nLa lumière se réveille\n\nJe reprends mon chemin\nUn pas de plus",bpm,3.8,style,variant,null);
   PracticePlan p=new PracticePlan(s,0,500,110);
   check(p.phrases.length==4&&p.starts[0]==3800&&p.nearest()==0);
   check(p.phrases[2].equals("Je reprends mon chemin"));
   check(new PracticePlan(s,p.ends[1],0,90).nearest()==2);
   check(new PracticePlan(s,p.ends[3]+100,0,90).nearest()==3);
   for(int line=0;line<p.starts.length;line++){
    PracticePlan.Slice a=p.lines(line,1);
    check(a.start==p.starts[line]&&a.end>=p.ends[line]);
    if(line<3)check(a.end<=p.starts[line+1]);
    check(p.lines(line,8).end==p.ends[3]+Math.min(220,PracticePlan.beatTime(bpm,1,1)/2));
   }
   for(float speed:new float[]{.75f,.85f,1f}){
    int duration=PracticePlan.beatTime(bpm,speed,4);
    check(Math.abs(duration-240000./bpm/speed)<=.501);
    for(int beat=0;beat<4;beat++)check(PracticePlan.beatTime(bpm,speed,beat)<PracticePlan.beatTime(bpm,speed,beat+1));
   }
  }
  System.out.println("Rehearsal OK: 40 scores, 3 rates, 100 alternating passes, clip boundaries and count-ins");
 }
}
