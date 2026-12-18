package com.autotunemobile.app;

import java.util.ArrayList;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** One session clock for the sung words, the prompter and the optional timing sheet. */
final class FlowScore {
 static final int LIMIT=12000;
 private static final Pattern LETTERS=Pattern.compile("[^\\p{L}]");
 private static final Pattern GU=Pattern.compile("gu(?=[eiéèê])");
 private static final Pattern VOWELS=Pattern.compile("[aeiouyàâäéèêëîïôöùûüÿœæ]+");
 private static final Pattern MUTE=Pattern.compile("[^aeiouyàâäéèêëîïôöùûüÿœæ]e(s|nt)?$");
 private static final Pattern TOKEN=Pattern.compile("[^\\s\\p{Z}]+");

 static final class Word {
  final String text;
  final int line,syllables,tick,startMs,endMs;
  Word(String text,int line,int syllables,int tick,int startMs,int endMs){
   this.text=text;this.line=line;this.syllables=syllables;this.tick=tick;
   this.startMs=startMs;this.endMs=endMs;
  }
 }

 final String lyrics;
 final double bpm,start;
 final int style,variant;
 final Word[] words;

 FlowScore(String lyrics,double bpm,double start,int style){
  this(lyrics,bpm,start,style,0,null);
 }
 FlowScore(String lyrics,double bpm,double start,int style,int variant,FlowBeat music){
  if(variant<0||variant>1)throw new IllegalArgumentException();
  this.variant=variant;
  if(lyrics.isEmpty()||lyrics.length()>LIMIT||!(bpm>=40&&bpm<=240)
      ||!(start>=0&&start<=3600)||style<0||style>FlowArrange.HYPER)throw new IllegalArgumentException();
  this.lyrics=lyrics;this.bpm=bpm;this.start=start;this.style=style;
  if(style>=FlowArrange.RAP){
   words=new FlowArrange(bpm,start,style,variant,music).build(lyrics);
   return;
  }
  ArrayList<Word> list=new ArrayList<>();
  int tick=style==2?1:0,lineNo=0;
  for(String line:lyrics.split("\\R",-1)){
   Matcher tokens=TOKEN.matcher(line);
   if(!tokens.find()){tick=((tick+15)/16)*16+16;continue;}
   do{
    String word=tokens.group();
    int syllables=countSyllables(word);
    int duration=Math.max(1,syllables*(style==1?3:style==2?1:2));
    if(style==2&&tick%4==0)tick++;
    list.add(new Word(word,lineNo,syllables,tick,ms(tick),ms(tick+duration)));
    tick+=duration;
    if(",.!?;:".indexOf(word.charAt(word.length()-1))>=0)tick+=style==2?1:2;
   }while(tokens.find());
   tick+=style==1?4:2;
   lineNo++;
  }
  if(list.isEmpty())throw new IllegalArgumentException();
  words=list.toArray(new Word[0]);
 }

 private int ms(int tick){return (int)Math.round(start*1000+tick*15000.0/bpm);}

 static int countSyllables(String text){
  String w=LETTERS.matcher(text.toLowerCase(Locale.ROOT)).replaceAll("");
  if(w.isEmpty())return 0;
  w=GU.matcher(w.replace("qu","q")).replaceAll("g");
  Matcher m=VOWELS.matcher(w);
  int n=0;while(m.find())n++;
  return Math.max(1,n>1&&MUTE.matcher(w).find()?n-1:n);
 }

 /** Random access also works for backwards seeks. -1 precedes the first word. */
 int previousOrCurrent(int ms){
  int lo=0,hi=words.length;
  while(lo<hi){
   int mid=(lo+hi)>>>1;
   if(words[mid].startMs<=ms)lo=mid+1;else hi=mid;
  }
  return lo-1;
 }

 /** Keep the next entrance visible throughout a rest, without lighting it early. */
 int focus(int ms){
  int i=previousOrCurrent(ms);
  if(i<0)return 0;
  if(ms>=words[i].endMs&&i+1<words.length)return i+1;
  return i;
 }

 String timingSheet(){
  StringBuilder out=new StringBuilder();
  for(int i=0;i<words.length;i++){
   Word w=words[i];
   out.append(String.format(Locale.ROOT,"%06.2f s  ·  M%d T%d.%d  ·  %s  [%d]%n",
       style<3?start+w.tick*(60.0/bpm/4):w.startMs/1000.,w.tick/16+1,w.tick%16/4+1,w.tick%4+1,w.text,w.syllables));
   if(i+1==words.length||words[i+1].line!=w.line)out.append("   — respiration —\n");
  }
  return out.toString();
 }

 String timings(){
  StringBuilder out=new StringBuilder();
  for(Word w:words)out.append(w.startMs).append(',').append(w.endMs).append(',');
  return out.toString();
 }
 void restoreTimings(String encoded){
  if(encoded.isEmpty())return;
  String[] times=encoded.split(",");
  if(times.length!=2*words.length)return;
  Word[] restored=new Word[words.length];
  int prior=0;
  for(int i=0;i<words.length;i++){
   Word w=words[i];int a=Integer.parseInt(times[2*i]),z=Integer.parseInt(times[2*i+1]);
   if(a<prior||z<=a||z>86400000)return;
   restored[i]=new Word(w.text,w.line,w.syllables,w.tick,a,z);
   prior=z;
  }
  System.arraycopy(restored,0,words,0,words.length);
 }
 /** The measured rows can change on fold/unfold without changing a single time. */
 static final class Rows {
  final int[] first,rowOf;
  final float[] widths;
  final int count;
  Rows(Word[] words,float[] sizes,float space,float available){
   first=new int[words.length+1];rowOf=new int[words.length];widths=new float[words.length];
   int row=0;
   for(int i=0;i<words.length;i++){
    if(i>0&&(words[i].line!=words[i-1].line||widths[row]+space+sizes[i]>available)){
     first[++row]=i;
    }
    rowOf[i]=row;
    widths[row]+=(i==first[row]?0:space)+sizes[i];
   }
   count=row+1;first[count]=words.length;
  }
 }
}
