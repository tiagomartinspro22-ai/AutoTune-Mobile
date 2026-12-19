package com.autotunemobile.app;

import java.util.ArrayList;
import java.util.Locale;

/** Milliseconds in the original project are kept separate from wall time while practising. */
final class PracticePlan {
 static final int ALTERNATE=0,GUIDED=1,SOLO=2;
 final FlowScore score;
 final int[] starts,ends;
 final String[] phrases;
 final int cursor,trackEnd;
 final double bpm;

 PracticePlan(FlowScore score,int cursor,int trackEnd,double bpm){
  this.score=score;
  this.cursor=ClipOffset.clamp(cursor);
  this.trackEnd=ClipOffset.clamp(trackEnd);
  this.bpm=tempo(score==null?bpm:score.bpm);
  ArrayList<Integer> from=new ArrayList<>(),to=new ArrayList<>();
  ArrayList<String> labels=new ArrayList<>();
  if(score!=null)for(int i=0;i<score.words.length;){
   FlowScore.Word w=score.words[i];
   from.add(w.startMs);
   StringBuilder b=new StringBuilder();
   do{
    if(b.length()!=0)b.append(' ');
    b.append(score.words[i++].text);
   }while(i<score.words.length&&score.words[i].line==w.line);
   labels.add(b.toString());
   to.add(score.words[i-1].endMs);
  }
  phrases=labels.toArray(new String[0]);
  starts=new int[from.size()];ends=new int[from.size()];
  for(int i=0;i<starts.length;i++){starts[i]=from.get(i);ends[i]=to.get(i);}
 }
 static double tempo(double bpm){return bpm>=40&&bpm<=240?bpm:120;}
 static boolean voice(int mode,int pass){return mode==GUIDED||mode==ALTERNATE&&(pass&1)==0;}
 static int elapsed(int mediaMs,float speed){
  if(!(speed>=.5f&&speed<=1))throw new IllegalArgumentException("Vitesse hors limites");
  return (int)Math.round(Math.max(0,mediaMs)/(double)speed);
 }
 static int beatTime(double bpm,float speed,int beat){
  return (int)Math.round(60000.*beat/tempo(bpm)/speed);
 }
 int nearest(){
  for(int i=0;i<starts.length;i++)if(cursor<ends[i])return i;
  return starts.length-1;
 }
 static String stamp(int ms){
  return String.format(Locale.ROOT,"%d:%02d.%d",ms/60000,ms/1000%60,ms/100%10);
 }
 static final class Slice {
  final int start,end;
  Slice(int from,int to){
   start=ClipOffset.clamp(from);end=ClipOffset.clamp(to);
   if(end<=start)throw new IllegalArgumentException("Reviens avant la fin du morceau.");
  }
  int length(){return end-start;}
  String label(){return stamp(start)+"   →   "+stamp(end);}
 }
 Slice lines(int line,int count){
  if(line<0||line>=starts.length||count<1||count>8)throw new IllegalArgumentException();
  int last=Math.min(starts.length,line+count)-1;
  int tail=ends[last]+Math.min(220,beatTime(bpm,1,1)/2);
  if(last+1<starts.length)tail=Math.min(tail,starts[last+1]);
  return new Slice(starts[line],tail);
 }
 Slice bars(int start,int count){
  if(count<1||count>8)throw new IllegalArgumentException();
  int limit=trackEnd;
  if(ends.length>0)limit=Math.max(limit,ends[ends.length-1]+220);
  int end=ClipOffset.clamp((long)start+beatTime(bpm,1,count*4));
  return new Slice(start,limit==0?end:Math.min(limit,end));
 }
}
