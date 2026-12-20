package com.autotunemobile.app;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Arrays;

/** Rolling sampled telemetry. Corrected pitch is engine estimate, not independent analysis. */
public final class PitchScope extends View {
 private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
 private final float[] raw=new float[100], out=new float[100], target=new float[100];
 private boolean active;
 private int next=0,used=0,key=0,mode=0;
 private float peak=0,confidence=0,dsp=0,hz=0,lastCenter=60;
 private static final String[] NOTES={"C","C#","D","D#","E","F","F#","G","G#","A","A#","B"};
 public PitchScope(Context c){super(c);Arrays.fill(raw,-1);Arrays.fill(out,-1);Arrays.fill(target,-1);setContentDescription("Courbe de hauteur vocale et niveau du microphone");}
 public void update(float[] a,int k,int m){
  if(!active&&a==null&&key==k&&mode==m)return;
  active=a!=null;key=k;mode=m;
  if(a==null||a.length<6){next=used=0;peak=confidence=dsp=hz=0;lastCenter=60;invalidate();return;}
  raw[next]=a[0]>0?(float)(69+12*Math.log(a[0]/440)/Math.log(2)):-1;
  hz=a[0];if(raw[next]>0)lastCenter=raw[next];
  target[next]=a[1];out[next]=a[2];peak=a[4];confidence=a[3];dsp=a[5];next=(next+1)%raw.length;used=Math.min(used+1,raw.length);invalidate();
 }
 private float d(float v){return v*getResources().getDisplayMetrics().density;}
 private void text(Canvas c,String t,float x,float y,float size,int color){p.setColor(color);p.setTextSize(d(size));p.setStyle(Paint.Style.FILL);c.drawText(t,x,y,p);}
 private void fill(Canvas c,float l,float t,float r,float b,int color){p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRect(l,t,r,b,p);}
 private boolean allowed(int pc){int bit=Math.floorMod(pc-key,12);return mode==0||((mode==1?0xAB5:0x5AD)&(1<<bit))!=0;}
 private String note(float m){if(m<0||!Float.isFinite(m))return "—";int n=Math.round(m);return NOTES[Math.floorMod(n,12)]+(n/12-1);}
 private void trace(Canvas c,float[] a,float left,float top,float w,float h,int low,int color){
  Path path=new Path();boolean pen=false;
  for(int i=0;i<used;i++){int j=(next-used+i+raw.length)%raw.length;float v=a[j];if(v<low||v>low+12||!Float.isFinite(v)){pen=false;continue;}float x=left+w*(raw.length-used+i)/(raw.length-1),y=top+h*(low+12-v)/12;if(pen)path.lineTo(x,y);else path.moveTo(x,y);pen=true;}
  p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(2));p.setStrokeJoin(Paint.Join.ROUND);p.setColor(color);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
 }
 @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight(),pad=d(12),left=d(36),top=d(49),bottom=h-d(67),gh=bottom-top;
  if(gh<d(40)||w<d(120))return;
  p.setColor(StudioUi.PANEL);c.drawRoundRect(0,0,w,h,d(19),d(19),p);
  int j=(next+raw.length-1)%raw.length;float center=lastCenter;int low=Math.round(center)-6;
  text(c,used>0?"HAUTEUR VOCALE":"MICRO INACTIF",pad,d(21),11,StudioUi.MUTED);
  text(c,note(used>0?raw[j]:-1)+"  →  "+note(used>0?target[j]:-1),pad,d(39),15,0xfff0eaff);
  if(used>0&&hz>0&&w>d(235)){
   String pitch=Math.round(hz)+" Hz";p.setTextSize(d(13));
   text(c,pitch,w-pad-p.measureText(pitch),d(39),13,confidence>.45f?StudioUi.MINT:StudioUi.GOLD);
  }
  String latency=used>0?String.format(java.util.Locale.FRANCE,"DSP %.1f ms",dsp):"";p.setTextSize(d(11));text(c,latency,w-pad-p.measureText(latency),d(21),11,StudioUi.MINT);
  for(int k=0;k<12;k++){float y=top+k*gh/12;int midi=low+11-k;if(allowed(Math.floorMod(midi,12)))fill(c,left,y,w-pad,y+gh/12,0xff23213a);p.setColor(0xff343449);p.setStrokeWidth(1);c.drawLine(left,y,w-pad,y,p);if(k%2==0)text(c,NOTES[Math.floorMod(midi,12)],pad,y+d(10),9,StudioUi.MUTED);}
  for(int k=0;k<6;k++){float x=left+(w-pad-left)*k/5;p.setColor(0xff303141);c.drawLine(x,top,x,bottom,p);}
  trace(c,target,left,top,w-pad-left,gh,low,0xff8e78dc);trace(c,raw,left,top,w-pad-left,gh,low,0xffb5b4ce);trace(c,out,left,top,w-pad-left,gh,low,StudioUi.MINT);
  text(c,"Entrée",pad,bottom+d(16),10,0xffb5b4ce);text(c,"Cible",pad+d(57),bottom+d(16),10,StudioUi.ACC);text(c,"Sortie estimée",pad+d(106),bottom+d(16),10,StudioUi.MINT);
  float meterY=bottom+d(23);fill(c,pad,meterY,w-pad,meterY+d(5),0xff343449);fill(c,pad,meterY,pad+(w-2*pad)*Math.max(0,Math.min(1,peak)),meterY+d(5),peak>.9?0xffff8c96:StudioUi.MINT);
  float kw=(w-2*pad)/12;
  for(int i=0;i<12;i++){float x=pad+i*kw;fill(c,x+1,h-d(31),x+kw-1,h-d(7),allowed(i)?0xff7863bc:0xff333348);if(kw>d(15))text(c,NOTES[i],x+d(2),h-d(15),8,0xfff5efff);}
 }
}
