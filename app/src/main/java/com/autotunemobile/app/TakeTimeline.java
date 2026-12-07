package com.autotunemobile.app;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;
/** Shared arrangement timeline with persistent clip offsets and draggable playhead. */
final class TakeTimeline extends View {
 static final int[] COLORS={0xffa990e8,0xff65a6dc,0xff65c3b0,0xffc9a46e,0xffb88bc3,0xff80b8c5};
 private static final int HEADER=26,ROW=64;
 static final class Clip {
  final String name;final float seconds,offset;final float[] peaks;
  Clip(String n,float s,float[] p){this(n,s,p,0);}
  Clip(String n,float s,float[] p,float o){name=n;seconds=s;peaks=p;offset=o;}
 }
 interface Listener{void select(int row);void seek(float seconds);void addTrack();void context(int row);}
 private final Paint p=new Paint(3);private final Listener listener;
 private int coverOriginalRow=-1,coverBackingRow=-1;private boolean coverGuide=true;
 private List<Clip> clips=Collections.emptyList();private int selected=-1;private float position=0,scroll=0,downX,downY,originScroll;private boolean drag,scrub,longPressed;
 private float beforeTouch;
 private int heldRow=-1;
 private final Runnable hold=this::onHold;
 private void onHold(){if(heldRow<0||drag||live!=null||getParent()==null)return;longPressed=true;scrub=false;setPosition(beforeTouch);getParent().requestDisallowInterceptTouchEvent(true);performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);listener.context(heldRow);}
 private Clip live;
 private int liveRow=-1;
 boolean isScrubbing(){return scrub;}
 private final ArrayList<Float> livePeaks=new ArrayList<>();
 TakeTimeline(Context c,Listener l){super(c);listener=l;setBackgroundColor(0xff08080c);setContentDescription("Vue des prises audio, sélectionner une ligne pour écouter");}
 void setCoverAudible(int original,int backing,boolean guide){coverOriginalRow=original;coverBackingRow=backing;coverGuide=guide;invalidate();}
 private boolean coverMuted(int i){return i==coverOriginalRow&&!coverGuide||i==coverBackingRow&&coverGuide;}
 void setClips(List<Clip> c,int sel){clips=new ArrayList<>(c);selected=sel;requestLayout();invalidate();}
 void beginLive(String name,float offset,int row){liveRow=row;livePeaks.clear();live=new Clip(name,0,new float[0],offset);followPosition(offset);requestLayout();invalidate();}
 void updateLive(float seconds,float peak){if(live==null)return;if(livePeaks.size()<45000)livePeaks.add(Math.max(0,Math.min(1,peak)));float[] a=new float[livePeaks.size()];for(int i=0;i<a.length;i++)a[i]=livePeaks.get(i);live=new Clip(live.name,seconds,a,live.offset);followPosition(live.offset+seconds);invalidate();}
 Clip snapshotLive(){return live==null?null:new Clip("Voix traitée",live.seconds,live.peaks.clone(),live.offset);}
 void endLive(){liveRow=-1;live=null;livePeaks.clear();requestLayout();invalidate();}
 private List<Clip> visibleClips(){ArrayList<Clip> all=new ArrayList<>(clips);if(live!=null&&liveRow<0)all.add(live);return all;}
 void setSelection(int i){if(selected!=i){selected=i;invalidate();}}
 void setPosition(float s){if(Math.abs(s-position)>.015f){position=s;invalidate();}}
 void followPosition(float s){if(scrub)return;position=Math.max(0,s);if(position<scroll||position>scroll+secondsVisible()*.82f)scroll=Math.max(0,position-secondsVisible()*.32f);invalidate();}
 float cursor(){return position;}
 private float d(float v){return StudioUi.dp(getContext(),v);}
 private float labelWidth(){return Math.min(d(176),getWidth()*.28f);}
 private float secondsVisible(){return 12f;}
 private float pxPerSecond(){return Math.max(1,getWidth()-labelWidth())/secondsVisible();}
 private float duration(){float max=12;for(Clip c:visibleClips())max=Math.max(max,c.offset+c.seconds);return max;}
 @Override protected void onMeasure(int w,int h){setMeasuredDimension(MeasureSpec.getSize(w),resolveSize((int)d(HEADER+Math.max(4,clips.size()+(live==null||liveRow>=0?0:1))*ROW+58),h));}
 private void fill(Canvas c,int color,float l,float t,float r,float b){p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRect(l,t,r,b,p);}
 private void text(Canvas c,String s,float x,float y,float size,int color){p.setColor(color);p.setStyle(Paint.Style.FILL);p.setTextSize(d(size));c.drawText(s,x,y,p);}
 private void line(Canvas c,float x,float y,float xx,float yy,int color,float width){p.setColor(color);p.setStrokeWidth(d(width));c.drawLine(x,y,xx,yy,p);}
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);List<Clip> rows=visibleClips();float left=labelWidth(),header=d(HEADER),rh=d(ROW),pp=pxPerSecond(),right=getWidth();
  fill(c,0xff101318,0,0,right,header);text(c,String.format(Locale.FRANCE,"%02d:%04.1f",(int)position/60,position%60),d(8),d(17),11,0xffdad7e4);
  c.save();c.clipRect(left,0,right,getHeight());
  for(int s=(int)Math.floor(scroll);s<=scroll+secondsVisible()+1;s++){float x=left+(s-scroll)*pp;line(c,x,0,x,getHeight(),s%2==0?0xff30303e:0xff1a1a23,1);if(s%2==0)text(c,s+"s",x+d(4),d(17),11,0xffb5b1c6);}
  for(int i=0;i<rows.size();i++){Clip clip=rows.get(i);float y=header+i*rh;int col=coverMuted(i)?0xff666575:i==clips.size()?0xffff536b:COLORS[i%COLORS.length];float x=left+(clip.offset-scroll)*pp,w=clip.seconds*pp;
   if((i==selected||i==clips.size()))fill(c,(col&0xffffff)|0x18000000,left,y,right,y+rh);
   float top=y+d(5),bottom=y+rh-d(6);
   if(w>0&&x+w>left){RectF rect=new RectF(x,top,x+w,bottom);p.setColor((col&0xffffff)|0x29000000);p.setStyle(Paint.Style.FILL);c.drawRoundRect(rect,d(2),d(2),p);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(1));p.setColor(col);c.drawRoundRect(rect,d(2),d(2),p);p.setStyle(Paint.Style.FILL);
    if(clip.peaks.length>0){float mid=(top+bottom)/2;int first=Math.max(0,(int)((left-x)/w*clip.peaks.length));int last=Math.min(clip.peaks.length,(int)((right-x)/w*clip.peaks.length)+1);for(int k=first;k<last;k++){float xx=x+w*(k+.5f)/clip.peaks.length;float amp=clip.peaks[k]*(bottom-top)*.43f;line(c,xx,mid-amp,xx,mid+amp,col,1);}}
   }
   if(live!=null&&i==liveRow){float lx=left+(live.offset-scroll)*pp,lw=live.seconds*pp;fill(c,0xff73283c,lx,top,lx+lw,bottom);for(int k=0;k<live.peaks.length;k++){float xx=lx+lw*(k+.5f)/Math.max(1,live.peaks.length);float amp=live.peaks[k]*(bottom-top)*.43f;line(c,xx,(top+bottom)/2-amp,xx,(top+bottom)/2+amp,0xffff536b,1);}}
   line(c,left,y+rh,right,y+rh,0xff20202a,1);
  }
  float play=left+(position-scroll)*pp;if(play>=left&&play<=right){line(c,play,header,play,getHeight(),0xfff9f7ff,1.3f);p.setColor(0xfff9f7ff);c.drawCircle(play,header,d(5),p);Path handle=new Path();handle.moveTo(play-d(8),header-d(12));handle.lineTo(play+d(8),header-d(12));handle.lineTo(play,header);handle.close();c.drawPath(handle,p);}c.restore();
  for(int i=0;i<rows.size();i++){float y=header+i*rh;int col=coverMuted(i)?0xff666575:i==clips.size()?0xffff536b:COLORS[i%COLORS.length];fill(c,(i==selected||i==clips.size())?((col&0xffffff)|0x33000000):0xff191923,0,y,left,y+rh);
   String n=rows.get(i).name;p.setTextSize(d(12));while(n.length()>1&&p.measureText(n)>left-d(14)){n=n.substring(0,n.length()-1);}text(c,n,d(8),y+d(26),12,col);
   text(c,(i==coverOriginalRow||i==coverBackingRow)?(coverMuted(i)?"Muette":"Audible"):(i==selected||i==clips.size())? (i==clips.size()||live!=null&&i==liveRow?"● REC":"Sélectionnée"):rows.get(i).seconds==0?"Vide":"",d(8),y+d(45),10,0xffc2bed2);line(c,0,y+rh,left,y+rh,0xff252530,1);
  }
  float plusY=header+rows.size()*rh;fill(c,0xff14141c,0,plusY,right,plusY+d(46));text(c,"＋ Ajouter une piste",d(14),plusY+d(28),13,StudioUi.ACC);line(c,0,plusY+d(46),right,plusY+d(46),0xff252530,1);
  line(c,left,0,left,getHeight(),0xff343344,1);
 }
 private float atX(float x){return Math.max(0,Math.min(ClipOffset.MAX/1000f,scroll+(x-labelWidth())/pxPerSecond()));}
 @Override public boolean onTouchEvent(MotionEvent e){
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:
    removeCallbacks(hold);downX=e.getX();downY=e.getY();originScroll=scroll;drag=false;longPressed=false;beforeTouch=position;heldRow=downY>=d(HEADER)?(int)((downY-d(HEADER))/d(ROW)):-1;if(live==null&&heldRow>=0&&heldRow<clips.size())postDelayed(hold,ViewConfiguration.getLongPressTimeout());else heldRow=-1;
    scrub=live==null&&downY<d(HEADER+clips.size()*ROW)&&downX>=labelWidth()&&(downY<=d(HEADER)||Math.abs(downX-(labelWidth()+(position-scroll)*pxPerSecond()))<=d(28));
    if(scrub){getParent().requestDisallowInterceptTouchEvent(true);setPosition(atX(downX));}return true;
   case MotionEvent.ACTION_MOVE:
    if(longPressed)return true;if(Math.abs(e.getX()-downX)>d(8)||Math.abs(e.getY()-downY)>d(8))removeCallbacks(hold);
    if(scrub){float x=e.getX();if(x>getWidth()-d(18))scroll=Math.min(ClipOffset.MAX/1000f-secondsVisible(),scroll+.2f);else if(x<labelWidth()+d(18))scroll=Math.max(0,scroll-.2f);setPosition(atX(x));invalidate();return true;}
    if(downX>=labelWidth()&&Math.abs(e.getX()-downX)>d(10)){drag=true;getParent().requestDisallowInterceptTouchEvent(true);scroll=Math.max(0,Math.min(Math.max(0,duration()-secondsVisible()),originScroll+(downX-e.getX())/pxPerSecond()));invalidate();}return true;
   case MotionEvent.ACTION_UP:
    removeCallbacks(hold);getParent().requestDisallowInterceptTouchEvent(false);if(longPressed){longPressed=false;scrub=false;return true;}
    if(scrub){scrub=false;setPosition(atX(e.getX()));listener.seek(position);performClick();return true;}
    if(!drag&&Math.abs(e.getY()-downY)<d(16)&&live==null){float addY=d(HEADER+clips.size()*ROW);if(downY>=addY&&downY<addY+d(46)&&e.getY()>=addY&&e.getY()<addY+d(46)){listener.addTrack();performClick();return true;}int row=(int)((e.getY()-d(HEADER))/d(ROW));if(e.getY()>=d(HEADER)&&row>=0&&row<clips.size())listener.select(row);if(e.getX()>=labelWidth())listener.seek(atX(e.getX()));performClick();}return true;
   case MotionEvent.ACTION_CANCEL:removeCallbacks(hold);longPressed=false;scrub=false;getParent().requestDisallowInterceptTouchEvent(false);return true;
  }return super.onTouchEvent(e);
 }
 @Override protected void onDetachedFromWindow(){removeCallbacks(hold);super.onDetachedFromWindow();}
 @Override public boolean performClick(){super.performClick();return true;}
}
