package com.autotunemobile.app;

import java.util.Arrays;

public final class FlowScoreTest {
 private static void check(boolean yes){if(!yes)throw new AssertionError();}
 private static void reject(String text,double bpm,double offset,int mode){
  try{new FlowScore(text,bpm,offset,mode);throw new AssertionError();}
  catch(IllegalArgumentException expected){}
 }
 public static void main(String[] args){
  FlowScore s=new FlowScore("Je pars,\r\nTu viens\n\nReviens",120,2,0);
  check(s.words.length==5);
  check(s.focus(0)==0&&s.previousOrCurrent(1999)==-1);
  check(s.words[0].startMs==2000&&s.words[0].endMs==2250);
  check(s.focus(2250)==1&&s.words[1].text.equals("pars,"));
  check(s.focus(2520)==2&&s.words[2].startMs==3000);
  check(s.focus(3000)==2&&s.focus(3250)==3);
  check(s.words[4].startMs==6000&&s.focus(5200)==4);
  check(s.focus(999999)==4&&s.focus(2250)==1);
  check(s.timingSheet().contains("M1 T1.3  ·  pars,  [1]"));
  FlowScore fast=new FlowScore("j’ai vu ton cœur",120,0,2);
  check(fast.words[0].startMs==125&&fast.words[3].startMs==625);
  check(fast.words[0].text.equals("j’ai")&&fast.words[3].text.equals("cœur"));
  FlowScore slow=new FlowScore("La\nnuit",120,0,1);
  check(slow.words[0].endMs==375&&slow.words[1].startMs==875);
  float[] sizes={20,45,20,45,120};
  FlowScore.Rows wide=new FlowScore.Rows(s.words,sizes,6,320);
  FlowScore.Rows narrow=new FlowScore.Rows(s.words,sizes,6,70);
  check(wide.count==3&&wide.first[3]==5&&wide.rowOf[2]==1&&wide.widths[0]==71);
  check(narrow.count==5&&narrow.rowOf[4]==4);
  for(int mode=0;mode<3;mode++){
   char[] chars=new char[12000];
   Arrays.fill(chars,'a');for(int i=1;i<chars.length;i+=2)chars[i]=' ';
   FlowScore full=new FlowScore(new String(chars),137.6,.01,mode);
   check(full.words.length==6000);
   for(int i=full.words.length-1;i>=0;i--){
    FlowScore.Word w=full.words[i];
    check(full.focus(w.startMs)==i&&full.focus(w.endMs-1)==i);
    check(full.previousOrCurrent(w.startMs-1)==i-1);
    check(Math.abs(w.startMs-(10+w.tick*15000.0/137.6))<=0.50001);
   }
  }
  reject("\n  \u00a0",120,0,0);reject("la",39,0,0);reject("la",241,0,0);
  reject("la",Double.NaN,0,0);reject("la",120,-1,0);reject("la",120,3601,0);reject("la",120,0,7);
  System.out.println("FlowScore OK: cues, rests, phrase breaks, seeking, styles, widths, limits, 18,000 words");
 }
}
