package com.autotunemobile.app;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/** Draw inside the arrangement, in its own space between backing and vocals. */
final class FlowLane {
 static final int HEIGHT=160;
 private static final int CENTER=91,STEP=39;
 private final FlowScore score;
 private final Paint type=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
 private final Paint tag=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final float d;
 private final float[] sizes;
 private final String tempo;
 private int width,center=-1,lastTime=-1;
 private float space,baseline;
 private FlowScore.Rows rows;
 private long transition;
 private int sectionStart=-1,sectionEnd=Integer.MAX_VALUE;
 void focusSection(int start,int end){
  sectionStart=start;sectionEnd=end;center=-1;transition=0;
 }

 FlowLane(FlowScore score,float density){
  this.score=score;d=density;sizes=new float[score.words.length];
  type.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
  tag.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  tag.setTextSize(11*d);
  tempo=(score.bpm==Math.rint(score.bpm)?Integer.toString((int)score.bpm):
      Double.toString(score.bpm).replace('.',','))+" BPM";
 }

 private void layout(int w){
  width=w;center=-1;transition=0;
  type.setTextSize(Math.max(17*d,Math.min(w*.055f,24*d)));
  baseline=-(type.ascent()+type.descent())*.5f;
  space=type.measureText(" ")+2*d;
  for(int i=0;i<sizes.length;i++)sizes[i]=type.measureText(score.words[i].text);
  rows=new FlowScore.Rows(score.words,sizes,space,w-36*d);
 }

 void draw(Canvas c,View view,float top,int ms,boolean scrub){
  int w=view.getWidth();
  if(w<=40*d)return;
  if(w!=width)layout(w);
  int focus=score.focus(ms);
  if(sectionStart>=0)focus=Math.min(focus,Math.max(0,score.previousOrCurrent(sectionEnd-1)));
  FlowScore.Word current=score.words[focus];
  int target=rows.rowOf[focus];
  long now=SystemClock.uptimeMillis();
  boolean jump=scrub||ms<lastTime||ms-lastTime>240;
  if(target!=center||jump){
   transition=!jump&&center>=0&&target==center+1&&ValueAnimator.areAnimatorsEnabled()?now:0;
   center=target;
  }
  lastTime=ms;
  float moving=transition==0?0:Math.max(0,1-(now-transition)/145f);
  if(moving>0)view.postInvalidateOnAnimation();
  float shift=moving*moving;
  c.save();
  c.translate(0,top);
  fill.setColor(0xff191625);c.drawRect(0,0,w,HEIGHT*d,fill);
  fill.setColor(StudioUi.ACC);c.drawRect(0,0,3*d,HEIGHT*d,fill);
  tag.setColor(StudioUi.ACC);
  c.drawText(score.style<3?"FLOW AI":FlowArrange.NAMES[score.style-3]+" "+(score.variant==0?"A":"B"),14*d,20*d,tag);
  tag.setColor(StudioUi.MUTED);
  if(w>320*d)c.drawText(tempo,95*d,20*d,tag);
  double phase=(ms-score.start*1000.)*score.bpm/60000.;
  if(w>365*d&&ms<score.words[score.words.length-1].endMs){
   int beat=Math.floorMod((int)Math.floor(phase),4);
   for(int i=0;i<4;i++){
    fill.setColor(i==beat?StudioUi.MINT:0xff625a75);
    c.drawCircle(w*.53f+(i-1.5f)*12*d,16*d,(i==beat?3.5f:2.4f)*d,fill);
   }
  }
  String status;
  if(ms>=score.words[score.words.length-1].endMs)status="Fin des paroles";
  else if(current.startMs-ms>=500){
   status=(focus==0?"Départ dans ":"Reprise dans ")+((current.startMs-ms+999)/1000)+" s";
   tag.setColor(StudioUi.MINT);
  }else if(ms<current.startMs&&current.startMs-ms>=150){
   tag.setColor(StudioUi.MINT);status="Respire";
  }else if(sectionStart>=0)status=PracticePlan.stamp(ms);
  else status=(target+1)+" / "+rows.count;
  c.drawText(status,w-14*d-tag.measureText(status),20*d,tag);
  c.clipRect(0,30*d,w,HEIGHT*d);
  for(int r=Math.max(0,target-2);r<=Math.min(rows.count-1,target+1);r++){
   if(sectionStart>=0&&(score.words[rows.first[r]].startMs>=sectionEnd||
      score.words[rows.first[r+1]-1].endMs<=sectionStart))continue;
   float rel=r-target+shift;
   float strength=1-Math.min(1,Math.abs(rel));
   float scale=Math.min(.81f+.19f*strength,(w-32*d)/Math.max(1,rows.widths[r]));
   float y=(CENTER+rel*STEP)*d;
   c.save();c.translate(w*.5f,y);c.scale(scale,scale);
   float x=-rows.widths[r]/2;
   for(int i=rows.first[r];i<rows.first[r+1];i++){
    FlowScore.Word word=score.words[i];
    boolean active=i==focus&&ms>=word.startMs&&ms<word.endMs;
    if(active){
     fill.setColor(StudioUi.MINT);
     c.drawRoundRect(x-3*d,-type.getTextSize()*.7f,x+sizes[i]+3*d,type.getTextSize()*.7f,6*d,6*d,fill);
     type.setColor(0xff0a2421);
    }else{
     type.setColor(r==target?StudioUi.FG:r<target?0xff9892aa:0xffccc4dc);
     type.setAlpha((int)(255*Math.max(0,Math.min(1,2-Math.abs(rel)))));
    }
    c.drawText(word.text,x,baseline,type);
    x+=sizes[i]+space;
   }
   c.restore();
  }
  c.restore();
 }

 /** A lyric tap cues the beginning of that visible phrase. */
 int seekMs(float localY){
  if(rows==null||center<0||localY<30*d)return -1;
  int row=center+Math.round((localY/d-CENTER)/STEP);
  return row<0||row>=rows.count?-1:score.words[rows.first[row]].startMs;
 }
}
