package com.autotunemobile.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;
import java.io.File;
import java.util.*;

/** A rehearsal owns its own players. It cannot arm tracks, create takes or alter the mix. */
final class PracticeDialog {
 interface Listener {void cue(int start);void flow();}
 private final Activity host;
 private final Dialog dialog;
 private final SharedPreferences prefs;
 private final String key;
 private final Map<File,Integer> backing;
 private final File guide;
 private final int guideLevel;
 private final SessionPlayback player;
 private final Handler timer=new Handler(Looper.getMainLooper());
 private final BeatCountdown count=new BeatCountdown();
 private final Button start,move,previous,next,select;
 private final TextView range,status;
 private final Screen screen;
 private final LinearLayout body;
 private final Button[] length=new Button[4],speeds=new Button[3],voices=new Button[3];
 private final CheckBox intro;
 private static final float[] RATES={.75f,.85f,1f};
 private static final int[] SIZES={1,2,4,8};
 private PracticePlan plan;
 private PracticePlan.Slice slice;
 private int line,span,speed,mode,pass,revision,anchor;
 private boolean busy;
 private long started;
 private final int pad;
 private AlertDialog popup;
 private final boolean withWords;
 private String tempoString(){
  double n=plan.bpm;
  return (n==Math.rint(n)?Integer.toString((int)n):String.format(Locale.FRANCE,"%.1f",n))+" BPM";
 }
 PracticeDialog(Activity a,SharedPreferences settings,String project,PracticePlan data,
                Map<File,Integer> tracks,File voice,int volume,Listener listener){
  host=a;plan=data;prefs=settings;key=project+".practice.";backing=tracks;guide=voice;guideLevel=volume;
  player=new SessionPlayback(host);
  withWords=plan.score!=null;
  line=plan.nearest();anchor=plan.cursor;
  if(plan.trackEnd>0&&anchor>=plan.trackEnd)anchor=0;
  speed=bounded("speed",2,2);
  mode=guide==null?PracticePlan.SOLO:bounded("mode",0,2);
  span=bounded(withWords?"lines":"bars",withWords?0:2,3);
  pad=StudioUi.dp(host,14);
  dialog=new Dialog(host);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
  LinearLayout shell=StudioUi.column(host);
  shell.setPadding(pad,pad/2,pad,pad);shell.setBackground(StudioUi.bg(host,StudioUi.BG,StudioUi.LINE,22));
  LinearLayout top=StudioUi.row(host);top.setGravity(Gravity.CENTER_VERTICAL);shell.addView(top);
  top.addView(StudioUi.heading(host,"Répéter",23),new LinearLayout.LayoutParams(0,-2,1));
  Button exit=StudioUi.button(host,"Fermer",false);StudioUi.styleNav(exit,false);top.addView(exit);
  exit.setOnClickListener(v->dismiss());
  ScrollView scroll=new ScrollView(host);body=StudioUi.column(host);scroll.addView(body);
  shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  status=StudioUi.heading(host,"",18);status.setGravity(Gravity.CENTER);status.setTextColor(StudioUi.MINT);
  status.setPadding(0,pad/2,0,pad/2);body.addView(status);
  screen=new Screen();body.addView(screen,new LinearLayout.LayoutParams(-1,StudioUi.dp(host,withWords?168:98)));
  range=StudioUi.label(host,"",13,StudioUi.MUTED);range.setGravity(Gravity.CENTER);range.setPadding(0,pad/2,0,pad/2);body.addView(range);
  LinearLayout nav=row();previous=StudioUi.icon(host,13,withWords?"Phrase précédente":"Mesure précédente");
  next=StudioUi.icon(host,20,withWords?"Phrase suivante":"Mesure suivante");
  select=StudioUi.button(host,"",false);
  StudioUi.iconSlot(nav,previous);StudioUi.weighted(nav,select);StudioUi.iconSlot(nav,next);
  previous.setOnClickListener(v->step(-1));next.setOnClickListener(v->step(1));
  select.setOnClickListener(v->{pause();if(withWords)pickLine();else enterStart();});
  StudioUi.gap(body,6);
  LinearLayout lengths=row();
  for(int i=0;i<4;i++){
   final int k=i;
   length[i]=choice(lengths,SIZES[i]+(withWords?(i==0?" phrase":" phrases"):" mes."));
   length[i].setOnClickListener(v->{pause();span=k;saveInt(withWords?"lines":"bars",k);refresh();});
  }
  if(guide!=null){
   StudioUi.section(body,"VOIX GUIDE");
   LinearLayout modes=row();
   String[] names={"En alternance","Toujours","Sans voix"};
   for(int i=0;i<3;i++){
    final int k=i;voices[i]=choice(modes,names[i]);
    voices[i].setOnClickListener(v->{pause();mode=k;saveInt("mode",k);refresh();});
   }
   TextView help=StudioUi.label(host,backing.isEmpty()?"Sans instru, à toi de poser dans le silence après le guide.":"En alternance, écoute le guide puis pose sur l’instru seul.",12,StudioUi.MUTED);
   help.setPadding(0,pad/2,0,0);body.addView(help);
  }else{
   StudioUi.gap(body,6);
   Button add=StudioUi.button(host,withWords?"Générer le guide dans Flow AI":"Ajouter les paroles dans Flow AI",false);
   StudioUi.styleNav(add,false);StudioUi.action(body,add);
   add.setOnClickListener(v->{dismiss();listener.flow();});
  }
  StudioUi.section(body,"VITESSE DE RÉPÉTITION");
  LinearLayout rates=row();
  for(int i=0;i<3;i++){
   final int k=i;speeds[i]=choice(rates,Math.round(RATES[i]*100)+" %");
   speeds[i].setOnClickListener(v->{pause();speed=k;saveInt("speed",k);refresh();});
  }
  if(!withWords){
   StudioUi.gap(body,6);
   Button tempo=StudioUi.button(host,"Régler le tempo",false);StudioUi.styleNav(tempo,false);StudioUi.action(body,tempo);
   tempo.setOnClickListener(v->{pause();editNumber(true);});
  }
  StudioUi.gap(body,6);
  intro=check("4 temps avant chaque tour","intro",true);
  intro.setOnCheckedChangeListener((b,on)->{saveBool("intro",on);pause();refresh();});
  CheckBox rec=check("4 temps avant REC dans ce projet","rec",false);
  rec.setOnCheckedChangeListener((b,on)->saveBool("rec",on));
  body.addView(StudioUi.label(host,"Décompte visuel. La boucle ne lance jamais le micro.",12,StudioUi.MUTED));
  StudioUi.gap(body,10);
  move=StudioUi.button(host,"Placer le curseur au début du passage",false);StudioUi.action(body,move);
  move.setOnClickListener(v->{if(slice!=null){int at=slice.start;dismiss();listener.cue(at);}});
  StudioUi.gap(shell,8);
  start=StudioUi.button(host,"Lancer la boucle",true);
  shell.addView(start,new LinearLayout.LayoutParams(-1,-2));
  start.setOnClickListener(v->{
   if(busy){pause();refresh();}
   else if(slice!=null){scroll.fullScroll(View.FOCUS_UP);pass=0;busy=true;start.setText("Arrêter la boucle");turn();}
  });
  screen.setOnClickListener(v->{if(start.isEnabled())start.performClick();});
  dialog.setContentView(shell);dialog.setCanceledOnTouchOutside(false);
  dialog.setOnDismissListener(d->pause());dialog.setOnCancelListener(d->pause());
  refresh();
 }
 private int bounded(String field,int fallback,int max){
  return Math.min(max,Math.max(0,prefs.getInt(key+field,fallback)));
 }
 private void saveInt(String field,int n){prefs.edit().putInt(key+field,n).apply();}
 private void saveBool(String field,boolean b){prefs.edit().putBoolean(key+field,b).apply();}
 private LinearLayout row(){LinearLayout r=StudioUi.row(host);r.setGravity(Gravity.CENTER_VERTICAL);body.addView(r);return r;}
 private CheckBox check(String label,String field,boolean fallback){
  CheckBox box=new CheckBox(host);box.setText(label);box.setTextSize(14);box.setTextColor(StudioUi.FG);
  box.setMinHeight(StudioUi.dp(host,44));box.setChecked(prefs.getBoolean(key+field,fallback));body.addView(box);return box;
 }
 private Button choice(LinearLayout parent,String text){
  Button b=StudioUi.button(host,text,false);b.setTextSize(13);b.setPadding(3,3,3,3);
  StudioUi.weighted(parent,b);return b;
 }
 private void mark(Button[] buttons,int active){
  for(int i=0;i<buttons.length;i++)if(buttons[i]!=null){
   StudioUi.styleButton(buttons[i],i==active);buttons[i].setSelected(i==active);
  }
 }
 private void refresh(){
  mark(speeds,speed);mark(voices,mode);mark(length,span);
  previous.setEnabled(withWords?line>0:anchor>0);
  next.setEnabled(withWords?line<plan.starts.length-1:canStep());
  previous.setAlpha(previous.isEnabled()?1f:.3f);next.setAlpha(next.isEnabled()?1f:.3f);
  select.setText(withWords?"Phrase "+(line+1)+" / "+plan.starts.length+"   ▾":"Début   "+PracticePlan.stamp(anchor)+"   ▾");
  slice=null;
  try{
   slice=withWords?plan.lines(line,SIZES[span]):plan.bars(anchor,SIZES[span]);
  }catch(IllegalArgumentException ex){status.setText(ex.getMessage());}
  start.setEnabled(slice!=null&&(withWords||!backing.isEmpty()));
  move.setEnabled(slice!=null);
  if(slice==null)return;
  range.setText(slice.label()+"     •     "+tempoString());
  if(withWords)screen.lane.focusSection(slice.start,slice.end);
  screen.display(slice.start,0);
  status.setText(!start.isEnabled()?"Ajoute une instru ou des paroles":mode==0?"Écoute, puis à toi":mode==1?"Avec la voix guide":"À toi de poser");
  status.setTextColor(StudioUi.MINT);
 }
 private int moved(int direction){
  return ClipOffset.clamp((long)anchor+direction*PracticePlan.beatTime(plan.bpm,1,4));
 }
 private boolean canStep(){int at=moved(1);return at<ClipOffset.MAX&&(plan.trackEnd==0||at<plan.trackEnd);}
 private void step(int direction){
  pause();
  if(withWords)line=Math.min(plan.starts.length-1,Math.max(0,line+direction));
  else anchor=moved(direction);
  refresh();
 }
 private void pickLine(){
  String[] labels=new String[plan.phrases.length];
  for(int i=0;i<labels.length;i++)labels[i]=PracticePlan.stamp(plan.starts[i])+"    "+plan.phrases[i];
  popup=new AlertDialog.Builder(host).setTitle("Choisis la première phrase")
    .setSingleChoiceItems(labels,line,(d,i)->{line=i;d.dismiss();refresh();})
    .setNegativeButton("Fermer",null).show();
  popup.getListView().setSelection(line);
 }
 private void enterStart(){editNumber(false);}
 private void editNumber(boolean tempo){
  EditText field=new EditText(host);field.setSingleLine(true);
  field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
  field.setText(Double.toString(tempo?plan.bpm:anchor/1000.));field.selectAll();
  popup=new AlertDialog.Builder(host).setTitle(tempo?"Tempo en BPM":"Début en secondes")
    .setView(field).setPositiveButton("Valider",null).setNegativeButton("Annuler",null).show();
  popup.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
   try{
    double d=Double.parseDouble(field.getText().toString().replace(',','.'));
    if(tempo){
     if(!(d>=40&&d<=240))throw new NumberFormatException();
     plan=new PracticePlan(null,plan.cursor,plan.trackEnd,d);
     prefs.edit().putString(key+"tempo",Double.toString(d)).apply();
    }else{
     long ms=Math.round(1000*d);
     if(!(d>=0)||ms>=ClipOffset.MAX||(plan.trackEnd>0&&ms>=plan.trackEnd))throw new NumberFormatException();
     anchor=(int)ms;
    }
    popup.dismiss();refresh();
   }catch(NumberFormatException e){field.setError(tempo?"Entre 40 et 240 BPM.":"Choisis un point avant la fin du morceau.");}
  });
 }
 void show(){
  Window w=dialog.getWindow();
  if(w!=null)w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
  dialog.show();
  if(w!=null)w.setLayout(Math.min(StudioUi.dp(host,550),host.getResources().getDisplayMetrics().widthPixels-StudioUi.dp(host,12)),WindowManager.LayoutParams.MATCH_PARENT);
 }
 void dismiss(){pause();if(popup!=null)popup.dismiss();dialog.dismiss();}
 void pause(){
  ++revision;busy=false;timer.removeCallbacksAndMessages(null);count.cancel();player.stop();
  if(dialog.getWindow()!=null)dialog.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  start.setText("Lancer la boucle");if(dialog.isShowing())refresh();
 }
 private boolean valid(int ticket){
  return busy&&ticket==revision&&dialog.isShowing()&&!host.isDestroyed()&&!host.isFinishing();
 }
 private void turn(){
  if(!busy||!dialog.isShowing())return;
  final int ticket=++revision;
  boolean guided=guide!=null&&PracticePlan.voice(mode,pass);
  String title=(guided?"Écoute le guide":"À toi")+"   ·   Tour "+(pass+1);
  status.setTextColor(guided?StudioUi.ACC:StudioUi.MINT);
  status.setText("Préparation…");screen.display(slice.start,0);
  if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
  List<File> files=new ArrayList<>(backing.keySet());
  HashMap<File,Integer> mix=new HashMap<>(backing);
  if(guided){
   for(File f:files)mix.put(f,Math.round(mix.get(f)*.58f));
   files.add(guide);mix.put(guide,guideLevel);
  }
  player.prepareAt(files,mix,slice.start,RATES[speed],new SessionPlayback.Events(){
   public void ready(){
    if(!valid(ticket))return;
    status.setText(title);
    Runnable begin=()->{
     if(!valid(ticket))return;
     started=SystemClock.elapsedRealtime();
     if(!player.start(RATES[speed])||!valid(ticket))return;
     frame(ticket);
    };
    if(intro.isChecked())count.start(plan.bpm,RATES[speed],n->{
     if(valid(ticket))screen.display(slice.start,n);
    },begin);
    else begin.run();
   }
   public void ended(){/* Keep the words rolling through rests, even on a silent turn. */}
   public void error(String message){
    if(valid(ticket)){pause();status.setTextColor(StudioUi.GOLD);
     status.setText(speed==2?message:"Lecture impossible au ralenti. Essaie à 100 %.");}
   }
  });
 }
 private void frame(int ticket){
  if(!valid(ticket))return;
  long wall=SystemClock.elapsedRealtime()-started;
  int remaining=PracticePlan.elapsed(slice.length(),RATES[speed])-(int)wall;
  if(remaining<=0){player.stop();pass++;turn();return;}
  screen.display(Math.min(slice.end-1,slice.start+(int)Math.round(wall*(double)RATES[speed])),0);
  timer.postDelayed(()->frame(ticket),Math.min(32,remaining));
 }
 private final class Screen extends View {
  final FlowLane lane;
  private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
  private int position,number;
  private final float d;
  Screen(){
   super(PracticeDialog.this.host);
   d=getResources().getDisplayMetrics().density;
   lane=withWords?new FlowLane(plan.score,d):null;
   setContentDescription("Lancer ou arrêter la répétition");setBackground(StudioUi.bg(host,0xff191625,StudioUi.LINE,14));
   ink.setTextAlign(Paint.Align.CENTER);ink.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
  }
  void display(int pos,int n){position=pos;number=n;invalidate();}
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);if(slice==null)return;
   float w=getWidth(),h=getHeight();
   if(number==0&&lane!=null)lane.draw(c,this,0,position,false);
   else{
    float beat=(position-slice.start)*(float)plan.bpm/60000;
    int slot=number>0?4-number:((int)beat)%4;
    int color=number>0?StudioUi.GOLD:StudioUi.MINT;
    ink.setColor(color);ink.setTextSize((number>0?44:23)*d);
    c.drawText(number>0?Integer.toString(number):"Mesure "+(1+(int)beat/4)+"   ·   Temps "+(slot+1),w/2,h*.50f,ink);
    for(int i=0;i<4;i++){
     ink.setColor(i==slot?color:0xff524b68);c.drawCircle(w/2+(i-1.5f)*29*d,h*.72f,(i==slot?6:4)*d,ink);
    }
   }
   float t=(position-slice.start)/(float)slice.length();
   ink.setColor(0xff3d374f);c.drawRect(0,h-4*d,w,h,ink);
   ink.setColor(StudioUi.MINT);c.drawRect(0,h-4*d,w*t,h,ink);
  }
 }
}
