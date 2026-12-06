package com.autotunemobile.app;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;
/** Real take overview. Clips start at zero until arrangement offsets are implemented. */
final class TakeTimeline extends View {
 static final int[] COLORS={0xffff536b,0xff51aaff,0xffbd70ff,0xff38dcaa,0xffffbd62,0xff69dae9};
 static final class Clip {
  final String name;final float seconds;final float[] peaks;
  Clip(String n,float s,float[] p){name=n;seconds=s;peaks=p;}
 }
 interface Listener{void select(int row);void seek(float seconds);}
 private final Paint p=new Paint(3);private final Listener listener;
 private List<Clip> clips=Collections.emptyList();private int selected=-1;private float position=0,scroll=0,downX,downY,originScroll;private boolean drag;
 private Clip live;
 private final ArrayList<Float> livePeaks=new ArrayList<>();
 TakeTimeline(Context c,Listener l){super(c);listener=l;setBackgroundColor(0xff08080c);setContentDescription("Vue des prises audio, sélectionner une ligne pour écouter");}
 void setClips(List<Clip> c,int sel){clips=new ArrayList<>(c);selected=sel;requestLayout();invalidate();}
 void beginLive(String name){livePeaks.clear();live=new Clip(name,0,new float[0]);position=0;scroll=0;requestLayout();invalidate();}
 void updateLive(float seconds,float peak){if(live==null)return;if(livePeaks.size()<45000)livePeaks.add(Math.max(0,Math.min(1,peak)));float[] a=new float[livePeaks.size()];for(int i=0;i<a.length;i++)a[i]=livePeaks.get(i);live=new Clip(live.name,seconds,a);position=seconds;if(position>scroll+secondsVisible()*.85f)scroll=Math.max(0,position-secondsVisible()*.85f);invalidate();}
 void endLive(){live=null;livePeaks.clear();requestLayout();invalidate();}
 private List<Clip> visibleClips(){ArrayList<Clip> all=new ArrayList<>(clips);if(live!=null)all.add(live);return all;}
 void setSelection(int i){if(selected!=i){selected=i;invalidate();}}
 void setPosition(float s){if(Math.abs(s-position)>.015f){position=s;invalidate();}}
 private float d(float v){return StudioUi.dp(getContext(),v);}
 private float labelWidth(){return Math.min(d(160),getWidth()*.41f);}
 private float secondsVisible(){return 12f;}
 private float pxPerSecond(){return Math.max(1,getWidth()-labelWidth())/secondsVisible();}
 private float duration(){float max=12;for(Clip c:visibleClips())max=Math.max(max,c.seconds);return max;}
 @Override protected void onMeasure(int w,int h){setMeasuredDimension(MeasureSpec.getSize(w),resolveSize((int)d(48+Math.max(4,clips.size()+(live==null?0:1))*86+20),h));}
 private void fill(Canvas c,int color,float l,float t,float r,float b){p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRect(l,t,r,b,p);}
 private void text(Canvas c,String s,float x,float y,float size,int color){p.setColor(color);p.setStyle(Paint.Style.FILL);p.setTextSize(d(size));c.drawText(s,x,y,p);}
 private void line(Canvas c,float x,float y,float xx,float yy,int color,float width){p.setColor(color);p.setStrokeWidth(d(width));c.drawLine(x,y,xx,yy,p);}
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);List<Clip> rows=visibleClips();float left=labelWidth(),header=d(42),rh=d(86),pp=pxPerSecond(),right=getWidth();
  fill(c,0xff101018,0,0,right,header);text(c,String.format(Locale.FRANCE,"%02d:%04.1f",(int)position/60,position%60),d(12),d(26),13,0xfff5f2ff);
  c.save();c.clipRect(left,0,right,getHeight());
  for(int s=(int)Math.floor(scroll);s<=scroll+secondsVisible()+1;s++){float x=left+(s-scroll)*pp;line(c,x,0,x,getHeight(),s%2==0?0xff30303e:0xff1a1a23,1);if(s%2==0)text(c,s+"s",x+d(4),d(17),11,0xffb5b1c6);}
  for(int i=0;i<rows.size();i++){Clip clip=rows.get(i);float y=header+i*rh;int col=i==clips.size()?0xffff536b:COLORS[i%COLORS.length];float x=left-scroll*pp,w=clip.seconds*pp;
   if((i==selected||i==clips.size()))fill(c,(col&0xffffff)|0x18000000,left,y,right,y+rh);
   float top=y+d(12),bottom=y+rh-d(12);
   if(w>0&&x+w>left){RectF rect=new RectF(x,top,x+w,bottom);p.setColor((col&0xffffff)|0x29000000);p.setStyle(Paint.Style.FILL);c.drawRoundRect(rect,d(8),d(8),p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(1));p.setColor(col);c.drawRoundRect(rect,d(8),d(8),p);p.setStyle(Paint.Style.FILL);
    if(clip.peaks.length>0){float mid=(top+bottom)/2;int first=Math.max(0,(int)((left-x)/w*clip.peaks.length));int last=Math.min(clip.peaks.length,(int)((right-x)/w*clip.peaks.length)+1);for(int k=first;k<last;k++){float xx=x+w*(k+.5f)/clip.peaks.length;float amp=clip.peaks[k]*(bottom-top)*.43f;line(c,xx,mid-amp,xx,mid+amp,col,1);}}
   }
   line(c,left,y+rh,right,y+rh,0xff20202a,1);
  }
  float play=left+(position-scroll)*pp;if(play>=left&&play<=right){line(c,play,header,play,getHeight(),0xfff9f7ff,1.3f);p.setColor(0xfff9f7ff);c.drawCircle(play,header,d(3),p);}c.restore();
  for(int i=0;i<rows.size();i++){float y=header+i*rh;int col=i==clips.size()?0xffff536b:COLORS[i%COLORS.length];fill(c,(i==selected||i==clips.size())?((col&0xffffff)|0x33000000):0xff101018,0,y,left,y+rh);
   text(c,"●",d(11),y+d(30),14,col);String n=rows.get(i).name;while(n.length()>1&&p.measureText(n)>left-d(35)){n=n.substring(0,n.length()-1);}text(c,n,d(30),y+d(30),12,col);
   text(c,(i==selected||i==clips.size())? (i==clips.size()?"● REC":"Sélectionnée"):"Écouter",d(30),y+d(55),11,0xffc2bed2);line(c,0,y+rh,left,y+rh,0xff252530,1);
  }
  if(rows.isEmpty())text(c,"Aucune prise · ajoute un WAV",d(12),header+d(30),12,0xffa6a4c0);
  line(c,left,0,left,getHeight(),0xff343344,1);
 }
 @Override public boolean onTouchEvent(android.view.MotionEvent e){
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:downX=e.getX();downY=e.getY();originScroll=scroll;drag=false;return true;
   case MotionEvent.ACTION_MOVE:if(downX>=labelWidth()&&Math.abs(e.getX()-downX)>d(12)){drag=true;getParent().requestDisallowInterceptTouchEvent(true);scroll=Math.max(0,Math.min(duration()-secondsVisible(),originScroll+(downX-e.getX())/pxPerSecond()));invalidate();}return true;
   case MotionEvent.ACTION_UP:getParent().requestDisallowInterceptTouchEvent(false);if(!drag&&Math.abs(e.getY()-downY)<d(16)){int row=(int)((e.getY()-d(42))/d(86));if(e.getY()>=d(42)&&row>=0&&row<clips.size())listener.select(row);if(e.getX()>=labelWidth())listener.seek(Math.max(0,scroll+(e.getX()-labelWidth())/pxPerSecond()));performClick();}return true;
   case MotionEvent.ACTION_CANCEL:getParent().requestDisallowInterceptTouchEvent(false);return true;
  }return super.onTouchEvent(e);
 }
 @Override public boolean performClick(){super.performClick();return true;}
}
