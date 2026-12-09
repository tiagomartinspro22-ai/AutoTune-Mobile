package com.autotunemobile.app;
import android.app.*;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.Locale;
/** Offline read-only analysis of a selected project audio file. */
final class SpectrumLab {
 static final int N=4096,BANDS=64,MAX_WINDOWS=192;
 static native float[] nativeAnalyze(float[] samples,int channels,int rate,int windows);
 static final class Result {final float[] db;final int windows,rate;final double seconds;Result(float[] d,int w,int r,double s){db=d;windows=w;rate=r;seconds=s;}}
 static Result scan(File file)throws IOException{
  System.loadLibrary("spectrum_lab");VocalEngineer.Format f=VocalEngineer.format(file);int windows=(int)Math.min(MAX_WINDOWS,Math.max(1,(f.frames()+N-1)/N));
  float[] samples=new float[windows*N*f.ch];byte[] raw=new byte[N*f.align];long last=Math.max(0,f.frames()-N);
  try(RandomAccessFile r=new RandomAccessFile(file,"r")){for(int w=0;w<windows;w++){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();long start=windows==1?0:Math.round(last*(double)w/(windows-1));int frames=(int)Math.min(N,f.frames()-start);r.seek(f.offset+start*f.align);r.readFully(raw,0,frames*f.align);int bytes=f.bits/8;
   for(int i=0;i<frames*f.ch;i++){int v=0;for(int k=0;k<bytes;k++)v|=(raw[i*bytes+k]&255)<<(8*k);if(f.bits<32)v=(v<<(32-f.bits))>>(32-f.bits);samples[w*N*f.ch+i]=(float)(v/Math.scalb(1.0,f.bits-1));}
  }}
  float[] out=nativeAnalyze(samples,f.ch,f.rate,windows);if(out==null||out.length!=windows*BANDS)throw new IOException("Analyse indisponible");return new Result(out,windows,f.rate,f.frames()/(double)f.rate);
 }
 static void show(Activity host,String name,Result r){
  LinearLayout l=new LinearLayout(host);l.setOrientation(LinearLayout.VERTICAL);int p=StudioUi.dp(host,12);l.setPadding(p,p,p,p);
  l.addView(StudioUi.label(host,name+" · "+String.format(Locale.FRANCE,"%.1f s · %d Hz",r.seconds,r.rate),13,StudioUi.MUTED));
  l.addView(StudioUi.label(host,"Spectre temporel · touche le graphique pour inspecter un instant",13,StudioUi.FG));
  TextView info=StudioUi.label(host,"",13,StudioUi.FG);Plot plot=new Plot(host,r,info);l.addView(plot,new LinearLayout.LayoutParams(-1,StudioUi.dp(host,280)));l.addView(info);
  l.addView(StudioUi.label(host,"Fenêtres FFT espacées sur le morceau. Mesure spectrale indicative, pas une mesure LUFS ni une correction automatique.",11,StudioUi.MUTED));
  ScrollView scroll=new ScrollView(host);scroll.addView(l);new AlertDialog.Builder(host).setTitle("Spectrum Lab").setView(scroll).setPositiveButton("Fermer",null).show();
 }
 private static final class Plot extends View {
  final Result r;final TextView info;final Paint paint=new Paint(3);final int[] palette=new int[256];final Bitmap heatmap;final RectF bounds=new RectF();final String endLabel;static final int[] TICKS={50,100,250,1000,4000,16000};static final String[] TICK_LABELS={"50","100","250","1k","4k","16k"};int selected=0;
  Plot(Context c,Result r,TextView i){super(c);this.r=r;info=i;endLabel=String.format(Locale.FRANCE,"%.1f s",r.seconds);for(int k=0;k<palette.length;k++){float v=k/255f;palette[k]=Color.HSVToColor(new float[]{260-210*v,.85f,.12f+.88f*v});}int[] pixels=new int[r.windows*BANDS];for(int x=0;x<r.windows;x++)for(int b=0;b<BANDS;b++)pixels[(BANDS-1-b)*r.windows+x]=color(r.db[x*BANDS+b]);heatmap=Bitmap.createBitmap(pixels,r.windows,BANDS,Bitmap.Config.ARGB_8888);setContentDescription("Spectrogramme, temps en abscisse et fréquence en ordonnée");refresh();}
  float d(float v){return StudioUi.dp(getContext(),v);}
  int color(float db){float v=Math.max(0,Math.min(1,(db+80)/80));return palette[Math.round(v*255)];}
  float freq(int b){return 40*(float)Math.pow(Math.min(20000,r.rate*.5)/40,(b+.5)/BANDS);}
  void refresh(){int band=0;for(int b=1;b<BANDS;b++)if(r.db[selected*BANDS+b]>r.db[selected*BANDS+band])band=b;double sec=r.windows==1?0:Math.max(0,r.seconds-N/(double)r.rate)*selected/(r.windows-1);info.setText(String.format(Locale.FRANCE,"%.1f s · bande dominante ≈ %.0f Hz · %.1f dBFS",sec,freq(band),r.db[selected*BANDS+band]));}
  void text(Canvas c,String s,float x,float y){paint.setColor(0xffc7c2d4);paint.setTextSize(d(10));c.drawText(s,x,y,paint);}
  @Override protected void onDraw(Canvas c){super.onDraw(c);float left=d(42),top=d(6),right=getWidth()-d(5),bottom=getHeight()-d(25),w=Math.max(1,right-left),h=Math.max(1,bottom-top);
   c.drawColor(0xff101018);paint.setFilterBitmap(false);bounds.set(left,top,right,bottom);c.drawBitmap(heatmap,null,bounds,paint);
   for(int k=0;k<TICKS.length;k++){int hz=TICKS[k];if(hz>Math.min(20000,r.rate/2))continue;float y=bottom-h*(float)(Math.log(hz/40.0)/Math.log(Math.min(20000,r.rate*.5)/40));text(c,TICK_LABELS[k],d(3),y+d(3));}
   float x=left+w*(selected+.5f)/r.windows;paint.setColor(Color.WHITE);paint.setStrokeWidth(d(1));c.drawLine(x,top,x,bottom,paint);text(c,"0 s",left,bottom+d(16));String end=endLabel;paint.setTextSize(d(10));text(c,end,right-paint.measureText(end),bottom+d(16));
  }
  @Override public boolean onTouchEvent(android.view.MotionEvent e){if(e.getActionMasked()==MotionEvent.ACTION_DOWN||e.getActionMasked()==MotionEvent.ACTION_MOVE||e.getActionMasked()==MotionEvent.ACTION_UP){selected=Math.max(0,Math.min(r.windows-1,(int)((e.getX()-d(42))/Math.max(1,getWidth()-d(47))*r.windows)));refresh();invalidate();if(e.getActionMasked()==MotionEvent.ACTION_UP)performClick();return true;}return super.onTouchEvent(e);}
  @Override public boolean performClick(){super.performClick();return true;}
 }
}
