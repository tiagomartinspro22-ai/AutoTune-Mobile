package com.autotunemobile.app;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;
/** Shared arrangement timeline with persistent clip offsets and draggable playhead. */
final class TakeTimeline extends View {
 private static final int HEADER=38,ROW=68;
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
 private FlowLane flow;
 private int backingCount;
 private boolean downInFlow;
 void setFlow(FlowScore score){
  flow=score==null?null:new FlowLane(score,density);
  requestLayout();invalidate();
 }
 void setBackingCount(int count){backingCount=count;}
 private int flowIndex(){return Math.min(backingCount,clips.size());}
 private float flowTop(){return d(HEADER+ROW*flowIndex());}
 private float flowHeight(){return flow==null?0:d(FlowLane.HEIGHT);}
 private float rowTop(int row){return d(HEADER+ROW*row)+(row>=flowIndex()?flowHeight():0);}
 private boolean inFlow(float y){return flow!=null&&y>=flowTop()&&y<flowTop()+flowHeight();}
 private float trackY(float y){return y<flowTop()?y:y-flowHeight();}
 void revealFlow(){
  post(()->{
   if(flow==null||getParent()==null)return;
   int bottom=(int)(flowTop()+flowHeight());
   int height=((View)getParent()).getHeight();
   int top=(int)Math.max(0,flowTop()-d(ROW));
   if(height>0&&bottom-top>height)top=Math.max((int)flowTop(),bottom-height);
   requestRectangleOnScreen(new Rect(0,top,getWidth(),bottom),true);
  });
 }
 private Clip live;
 private int liveRow=-1;
 boolean isScrubbing(){return scrub;}
 private float[] liveSamples=new float[512];
 private int liveCount;
 TakeTimeline(Context c,Listener l){super(c);listener=l;setBackgroundColor(StudioUi.BG);setContentDescription("Vue des prises audio, sélectionner une ligne pour écouter");}
 void setCoverAudible(int original,int backing,boolean guide){coverOriginalRow=original;coverBackingRow=backing;coverGuide=guide;invalidate();}
 private boolean coverMuted(int i){return i==coverOriginalRow&&!coverGuide||i==coverBackingRow&&coverGuide;}
 void setClips(List<Clip> c,int sel){clips=new ArrayList<>(c);selected=sel;requestLayout();invalidate();}
 void beginLive(String name,float offset,int row){
  liveRow=row;liveCount=0;live=new Clip(name,0,new float[0],offset);
  followPosition(offset);requestLayout();if(flow!=null)revealFlow();else reveal(row<0?clips.size():row);invalidate();
 }
 void updateLive(float seconds,float peak){
  if(live==null)return;
  if(liveCount==liveSamples.length)liveSamples=Arrays.copyOf(liveSamples,2*liveCount);
  liveSamples[liveCount++]=Math.max(0,Math.min(1,peak));
  live=new Clip(live.name,seconds,liveSamples,live.offset);
  followPosition(live.offset+seconds);
 }
 Clip snapshotLive(){return live==null?null:new Clip("Voix traitée",live.seconds,Arrays.copyOf(liveSamples,liveCount),live.offset);}
 void endLive(){liveRow=-1;live=null;liveCount=0;requestLayout();invalidate();}
 void setSelection(int i){if(selected!=i){selected=i;invalidate();}}
 void setPosition(float s){if(Math.abs(s-position)>.015f){position=s;invalidate();}}
 void followPosition(float s){if(scrub)return;position=Math.max(0,s);if(position<scroll||position>scroll+secondsVisible()*.82f)scroll=Math.max(0,position-secondsVisible()*.32f);invalidate();}
 float cursor(){return position;}
 private int zoom=StudioScale.DEFAULT;
 private float fitSpan;
 private final Path handle=new Path();
 private final RectF rect=new RectF();
 private final Typeface medium=Typeface.create("sans-serif-medium",Typeface.NORMAL);
 private final float density=getResources().getDisplayMetrics().density;
 private float d(float v){return v*density;}
 private float labelWidth(){return Math.min(d(138),Math.max(d(82),getWidth()*.255f));}
 private float secondsVisible(){return fitSpan>0?fitSpan:StudioScale.WINDOWS[zoom];}
 private float pxPerSecond(){return Math.max(1,getWidth()-labelWidth())/secondsVisible();}
 private float duration(){
  float max=position;
  for(Clip clip:clips)max=Math.max(max,clip.offset+clip.seconds);
  if(live!=null)max=Math.max(max,live.offset+live.seconds);
  return max;
 }
 void zoomBy(int steps){
  float old=secondsVisible();
  if(steps==0){
   fitSpan=Math.max(3,Math.min(ClipOffset.MAX/1000f,duration()*1.04f));
   scroll=0;
  }else{
   if(fitSpan>0){
    zoom=0;
    while(zoom<StudioScale.WINDOWS.length-1 && StudioScale.WINDOWS[zoom]<fitSpan)zoom++;
    if(steps>0 && StudioScale.WINDOWS[zoom]>fitSpan)zoom--;
    fitSpan=0;
   }
   zoom=Math.max(0,Math.min(StudioScale.WINDOWS.length-1,zoom+steps));
   scroll=StudioScale.anchor(scroll,old,secondsVisible(),position,ClipOffset.MAX/1000f);
  }
  invalidate();
 }
 void resetView(){scroll=0;fitSpan=0;zoom=StudioScale.DEFAULT;invalidate();}
 private int rowCount(){return clips.size()+(live==null||liveRow>=0?0:1);}
 private void reveal(int row){
  post(()->{
   if(row>=0&&row<rowCount()){
    int top=(int)rowTop(row);
    requestRectangleOnScreen(new Rect(0,top,getWidth(),top+(int)d(ROW)),true);
   }
  });
 }
 void revealSelection(){reveal(selected);}
 @Override protected void onMeasure(int w,int h){
  setMeasuredDimension(MeasureSpec.getSize(w),resolveSize((int)(rowTop(rowCount())+d(86)),h));
 }
 private void fill(Canvas c,int color,float l,float t,float r,float b){
  p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRect(l,t,r,b,p);
 }
 private void text(Canvas c,String s,float x,float y,float size,int color){
  p.setColor(color);p.setStyle(Paint.Style.FILL);p.setTextSize(d(size));c.drawText(s,x,y,p);
 }
 private void line(Canvas c,float x,float y,float xx,float yy,int color,float width){
  p.setColor(color);p.setStrokeWidth(d(width));c.drawLine(x,y,xx,yy,p);
 }
 private String ruler(float seconds,float tick){
  int integral=Math.round(seconds);
  if(tick<1)return String.format(Locale.ROOT,tick<.1f?"%.2f":"%.1f",seconds);
  return String.format(Locale.ROOT,"%d:%02d",integral/60,integral%60);
 }
 private void waveform(Canvas c,float x,float width,float top,float bottom,int color,float[] peaks,int count){
  if(width<=0 || x+width<labelWidth() || x>getWidth())return;
  float mid=(top+bottom)/2;
  rect.set(x,top,x+width,bottom);
  p.setStyle(Paint.Style.FILL);p.setColor((color&0xffffff)|0x31000000);
  c.drawRoundRect(rect,d(6),d(6),p);
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(1));p.setColor((color&0xffffff)|0xa5000000);
  c.drawRoundRect(rect,d(6),d(6),p);
  p.setStyle(Paint.Style.FILL);
  if(count==0){
   if(Math.min(x+width,getWidth())-Math.max(labelWidth(),x)>d(100))
    text(c,"Audio importé",Math.max(x,labelWidth())+d(9),mid+d(4),11,color);
   return;
  }
  float first=Math.max(x,labelWidth()),last=Math.min(x+width,getWidth());
  line(c,first,mid,last,mid,(color&0xffffff)|0x55000000,.6f);
  // One peak envelope per visible pixel group. Never sample outside this clip.
  for(float xx=first;xx<last;xx+=d(2)){
   int begin=Math.max(0,Math.min(count-1,(int)((xx-x)/width*count)));
   int end=Math.min(count,Math.max(begin+1,(int)((xx+d(2)-x)/width*count)));
   float peak=0;for(int j=begin;j<end;j++)peak=Math.max(peak,peaks[j]);
   float amp=Math.min(1,peak)*(bottom-top)*.455f;
   line(c,xx,mid-amp,xx,mid+amp,color,1.35f);
  }
 }
 @Override protected void onDraw(Canvas c){
  super.onDraw(c);
  float left=labelWidth(),header=d(HEADER),rh=d(ROW),pp=pxPerSecond(),right=getWidth();
  int rows=rowCount();float end=rowTop(rows);
  p.setTypeface(medium);
  fill(c,StudioUi.PANEL,0,0,right,header);
  text(c,rows==1?"1 PISTE":rows+" PISTES",d(10),d(23),10,StudioUi.MUTED);
  c.save();c.clipRect(left,0,right,end);
  float step=StudioScale.tick(secondsVisible(),Math.max(1,(right-left)/density));
  for(int n=(int)(scroll/step);n*step<=scroll+secondsVisible()+step;n++){
   float x=left+(n*step-scroll)*pp;
   line(c,x,header-d(8),x,end,0xff353542,.8f);
   text(c,ruler(n*step,step),x+d(4),d(21),10,StudioUi.MUTED);
   for(int sub=1;sub<4;sub++){
    float xx=x+pp*step*sub/4;
    line(c,xx,header-d(4),xx,end,0xff1e1e28,.7f);
   }
  }
  for(int i=0;i<rows;i++){
   float y=rowTop(i);
   boolean recording=live!=null&&(i==liveRow||i==clips.size());
   int color=coverMuted(i)?0xff898795:StudioUi.track(i);
   if(i==selected||recording)fill(c,((recording?StudioUi.REC:color)&0xffffff)|0x10000000,left,y,right,y+rh);
   float top=y+d(7),bottom=y+rh-d(7);
   if(i<clips.size()){
    Clip clip=clips.get(i);
    waveform(c,left+(clip.offset-scroll)*pp,clip.seconds*pp,top,bottom,color,clip.peaks,clip.peaks.length);
   }
   if(recording)waveform(c,left+(live.offset-scroll)*pp,live.seconds*pp,top,bottom,StudioUi.REC,liveSamples,liveCount);
   line(c,left,y+rh,right,y+rh,0xff262631,1);
  }
  float play=left+(position-scroll)*pp;
  if(play>=left&&play<=right){
   int color=live==null?StudioUi.FG:StudioUi.REC;
   line(c,play,header-d(5),play,end,color,1.5f);
   handle.rewind();handle.moveTo(play-d(7),header-d(15));handle.lineTo(play+d(7),header-d(15));
   handle.lineTo(play+d(7),header-d(7));handle.lineTo(play,header);handle.lineTo(play-d(7),header-d(7));handle.close();
   p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawPath(handle,p);
  }
  c.restore();
  for(int i=0;i<rows;i++){
   float y=rowTop(i);
   boolean recording=live!=null&&(i==liveRow||i==clips.size());
   int col=recording?StudioUi.REC:coverMuted(i)?0xff9998a9:StudioUi.track(i);
   Clip clip=i==clips.size()?live:clips.get(i);
   fill(c,i==selected||recording?((col&0xffffff)|0x2d000000):0xff181820,0,y,left,y+rh);
   fill(c,col,0,y,d(i==selected?4:2),y+rh);
   String name=clip.name;
   p.setTextSize(d(12));
   int cut=p.breakText(name,true,left-d(18),null);
   if(cut<name.length())name=name.substring(0,Math.max(0,cut-1))+"…";
   text(c,(i<9?"0":"")+(i+1),d(10),y+d(18),10,col);
   text(c,name,d(10),y+d(37),12,StudioUi.FG);
   String state=recording?"● REC":coverMuted(i)?"Muette":clip.seconds>0?StudioScale.clock(clip.seconds):clip.name.contains("vide")?"Vide":"…";
   text(c,state,d(10),y+d(55),10,recording?StudioUi.REC:StudioUi.MUTED);
   line(c,0,y+rh,left,y+rh,0xff30303c,1);
  }
  line(c,left,0,left,end,0xff30303c,1);
  if(flow!=null)flow.draw(c,this,flowTop(),Math.round(position*1000),scrub);
  if(live==null){
   fill(c,0xff191821,0,end,right,end+d(50));
   text(c,"＋    Ajouter une piste voix",d(16),end+d(31),14,StudioUi.ACC);
   text(c,rows==0?"Importe une instru avec Ajouter, ou lance REC.":"Appui long sur une piste pour la modifier.",d(14),end+d(73),11,StudioUi.MUTED);
  }
 }

 private float atX(float x){return Math.max(0,Math.min(ClipOffset.MAX/1000f,scroll+(x-labelWidth())/pxPerSecond()));}
 @Override public boolean onTouchEvent(MotionEvent e){
  switch(e.getActionMasked()){
   case MotionEvent.ACTION_DOWN:
    removeCallbacks(hold);downX=e.getX();downY=e.getY();originScroll=scroll;drag=false;longPressed=false;beforeTouch=position;
    downInFlow=inFlow(downY);
    float trackDown=trackY(downY);
    heldRow=!downInFlow&&trackDown>=d(HEADER)?(int)((trackDown-d(HEADER))/d(ROW)):-1;if(live==null&&heldRow>=0&&heldRow<clips.size())postDelayed(hold,ViewConfiguration.getLongPressTimeout());else heldRow=-1;
    scrub=!downInFlow&&live==null&&trackDown<d(HEADER+clips.size()*ROW)&&downX>=labelWidth()&&(trackDown<=d(HEADER)||Math.abs(downX-(labelWidth()+(position-scroll)*pxPerSecond()))<=d(28));
    if(scrub){getParent().requestDisallowInterceptTouchEvent(true);setPosition(atX(downX));}return true;
   case MotionEvent.ACTION_MOVE:
    if(longPressed)return true;if(Math.abs(e.getX()-downX)>d(8)||Math.abs(e.getY()-downY)>d(8))removeCallbacks(hold);
    if(downInFlow){
     if(Math.abs(e.getX()-downX)>d(10)||Math.abs(e.getY()-downY)>d(10))drag=true;
     return true;
    }
    if(scrub){float x=e.getX();if(x>getWidth()-d(18))scroll=Math.min(ClipOffset.MAX/1000f-secondsVisible(),scroll+.2f);else if(x<labelWidth()+d(18))scroll=Math.max(0,scroll-.2f);setPosition(atX(x));invalidate();return true;}
    if(live==null&&downX>=labelWidth()&&Math.abs(e.getX()-downX)>d(10)){drag=true;getParent().requestDisallowInterceptTouchEvent(true);scroll=Math.max(0,Math.min(Math.max(0,duration()-secondsVisible()),originScroll+(downX-e.getX())/pxPerSecond()));invalidate();}return true;
   case MotionEvent.ACTION_UP:
    removeCallbacks(hold);getParent().requestDisallowInterceptTouchEvent(false);if(longPressed){longPressed=false;scrub=false;return true;}
    if(scrub){scrub=false;setPosition(atX(e.getX()));listener.seek(position);performClick();return true;}
    if(drag||Math.abs(e.getY()-downY)>=d(16)||live!=null)return true;
    float up=e.getY();
    if(downInFlow||inFlow(up)){
     if(downInFlow&&inFlow(up)){
      int ms=flow.seekMs(up-flowTop());
      if(ms>=0){followPosition(ms/1000f);listener.seek(position);performClick();}
     }
     return true;
    }
    float addY=rowTop(clips.size());
    if(downY>=addY&&downY<addY+d(50)&&up>=addY&&up<addY+d(50)){
     listener.addTrack();performClick();return true;
    }
    float trackUp=trackY(up);
    int row=(int)((trackUp-d(HEADER))/d(ROW));
    if(trackUp>=d(HEADER)&&row>=0&&row<clips.size())listener.select(row);
    if(e.getX()>=labelWidth()&&up<addY)listener.seek(atX(e.getX()));
    performClick();return true;
   case MotionEvent.ACTION_CANCEL:if(scrub)setPosition(beforeTouch);removeCallbacks(hold);longPressed=false;scrub=false;getParent().requestDisallowInterceptTouchEvent(false);return true;
  }return super.onTouchEvent(e);
 }
 @Override protected void onDetachedFromWindow(){removeCallbacks(hold);super.onDetachedFromWindow();}
 @Override public boolean performClick(){super.performClick();return true;}
}
