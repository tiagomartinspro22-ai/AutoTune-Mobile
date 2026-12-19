package com.autotunemobile.app;

import android.app.Activity;
import android.app.Dialog;
import android.content.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.concurrent.*;
import java.io.*;

/** A dialog owns its jobs. Closing it cancels analysis or rendering without publishing partial takes. */
final class FlowEditor {
 interface Listener {
  void accept(FlowScore score,File voice,int volume);
  void hide();
 }
 private final Activity host;
 private final Dialog dialog;
 private final File source;
 private final Listener listener;
 private final ExecutorService work=Executors.newSingleThreadExecutor();
 private final SharedPreferences prefs;
 private final String id;
 private final Button listen,plain,copy,analyse,chorus,firstHit,alternate,hide;
 private final Button[] styles=new Button[4];
 private final EditText lyrics,bpm,start;
 private final TextView message,info,hint;
 private final ProgressBar progress;
 private final SeekBar volume;
 private final int cursor;
 private int style,variant,revision;
 private FlowBeat map;
 private boolean analyzing,locked,published;
 private final Runnable saveDraft=this::remember;
 // The last accepted score and its guide remain paired until a render succeeds.
 private void remember(){
  if(published)return;
  String s=lyrics.getText().toString();
  SharedPreferences.Editor e=prefs.edit();
  if(s.trim().isEmpty()||s.equals(prefs.getString(id+".lyrics","")))e.remove(id+".draft");
  else e.putString(id+".draft",s);
  e.apply();
 }
 private Future<?> parse;
 private final ArrayList<View> inputs=new ArrayList<>();
 private static final String[] TIPS={
  "Accents sur les temps forts, avec un léger retard sur les contretemps.",
  "Voyelles plus longues et fins de phrases étirées.",
  "Triolets et départs décalés entre les temps.",
  "Enchaînements rapides et voix plus aiguë."
 };

 FlowEditor(Activity c,String project,File backing,int at,Listener result){
  host=c;source=backing;cursor=at;listener=result;id=project;
  prefs=c.getSharedPreferences("flow_score",Context.MODE_PRIVATE);
  style=Math.max(3,Math.min(6,prefs.getInt(id+".style",3)));
  variant=prefs.getInt(id+".variant",0)==1?1:0;
  dialog=new Dialog(c);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
  int pad=StudioUi.dp(c,16);
  LinearLayout shell=StudioUi.column(c);
  shell.setPadding(pad,pad/2,pad,pad);
  shell.setBackground(StudioUi.bg(c,StudioUi.BG,StudioUi.LINE,22));
  LinearLayout top=StudioUi.row(c);top.setGravity(Gravity.CENTER_VERTICAL);
  top.addView(StudioUi.heading(c,"Flow AI",23),new LinearLayout.LayoutParams(0,-2,1));
  Button exit=StudioUi.button(c,"Fermer",false);StudioUi.styleNav(exit,false);
  top.addView(exit);shell.addView(top);
  ScrollView scroll=new ScrollView(c);
  LinearLayout body=StudioUi.column(c);scroll.addView(body);
  shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  info=StudioUi.label(c,source==null?"Sans instru · écoute la voix seule ou ajoute un morceau.":"Analyse de l’instru…",13,StudioUi.ACC);
  body.addView(info);StudioUi.gap(body,8);
  String accepted=prefs.getString(id+".lyrics","");
  String draft=prefs.getString(id+".draft",accepted);
  lyrics=new EditText(c);lyrics.setHint("Colle tes paroles ici, une phrase par ligne.");
  lyrics.setMinLines(3);lyrics.setMaxLines(6);lyrics.setGravity(Gravity.START|Gravity.TOP);
  lyrics.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
  lyrics.setFilters(new InputFilter[]{new InputFilter.LengthFilter(FlowScore.LIMIT)});
  lyrics.setText(draft);StudioUi.editor(lyrics);body.addView(lyrics);
  lyrics.addTextChangedListener(new TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){}
   public void afterTextChanged(Editable s){
    lyrics.removeCallbacks(saveDraft);lyrics.postDelayed(saveDraft,600);
   }
  });
  if(!draft.equals(accepted)){
   TextView restored=StudioUi.label(c,"Brouillon récupéré sur ce téléphone",12,StudioUi.MINT);
   body.addView(restored);
   if(!accepted.isEmpty()){
    Button revert=StudioUi.button(c,"Revoir les paroles du projet",false);
    StudioUi.styleNav(revert,false);body.addView(revert);inputs.add(revert);
    revert.setOnClickListener(v->{
     String before=lyrics.getText().toString();
     lyrics.setText(accepted);restored.setText("Paroles du projet");
     revert.setText("Récupérer le brouillon");
     revert.setOnClickListener(j->{lyrics.setText(before);restored.setText("Brouillon récupéré");revert.setVisibility(View.GONE);});
    });
   }
  }
  lyrics.setOnTouchListener((v,e)->{
   if(v.canScrollVertically(-1)||v.canScrollVertically(1))v.getParent().requestDisallowInterceptTouchEvent(
     e.getActionMasked()!=MotionEvent.ACTION_UP&&e.getActionMasked()!=MotionEvent.ACTION_CANCEL);
   return false;
  });
  if(draft.isEmpty()){
   Button sample=StudioUi.button(c,"Essayer un exemple",false);StudioUi.styleNav(sample,false);body.addView(sample);
   sample.setOnClickListener(v->{
    if(lyrics.length()==0)lyrics.setText(FlowRender.EXAMPLE);
    sample.setVisibility(View.GONE);
   });
   inputs.add(sample);
  }
  StudioUi.section(body,"COMMENT TU VEUX POSER");
  for(int row=0;row<2;row++){
   LinearLayout r=StudioUi.row(c);body.addView(r);
   for(int col=0;col<2;col++){
    int j=2*row+col;
    styles[j]=StudioUi.button(c,FlowArrange.NAMES[j],false);
    styles[j].setOnClickListener(v->{style=j+3;mark();});
    StudioUi.weighted(r,styles[j]);inputs.add(styles[j]);
   }
  }
  hint=StudioUi.label(c,"",13,StudioUi.MUTED);body.addView(hint);
  alternate=StudioUi.button(c,"",false);StudioUi.styleNav(alternate,false);body.addView(alternate);
  alternate.setOnClickListener(v->{variant=1-variant;mark();});mark();
  LinearLayout fields=StudioUi.row(c);body.addView(fields);
  LinearLayout left=StudioUi.column(c),right=StudioUi.column(c);
  StudioUi.weighted(fields,left);StudioUi.weighted(fields,right);
  left.addView(StudioUi.caption(c,"BPM"));right.addView(StudioUi.caption(c,"DÉPART · S"));
  bpm=number("Tempo",prefs.getString(id+".bpm",source==null?"120":""));
  start=number("Départ",prefs.getString(id+".start",cursor>0?seconds(cursor):"0"));
  left.addView(bpm);right.addView(start);
  analyse=StudioUi.button(c,"Analyser",false);left.addView(analyse);
  analyse.setEnabled(source!=null);
  Button here=StudioUi.button(c,"Au curseur",false);right.addView(here);
  here.setOnClickListener(v->start.setText(seconds(cursor)));
  LinearLayout choices=StudioUi.row(c);body.addView(choices);
  firstHit=StudioUi.button(c,"1er temps",false);chorus=StudioUi.button(c,"Refrain ?",false);
  StudioUi.weighted(choices,firstHit);StudioUi.weighted(choices,chorus);
  firstHit.setVisibility(View.GONE);chorus.setVisibility(View.GONE);
  firstHit.setOnClickListener(v->{if(map!=null)start.setText(seconds(map.entry));});
  chorus.setOnClickListener(v->{if(map!=null)start.setText(seconds(map.hook));});
  StudioUi.section(body,"VOLUME DU GUIDE");
  volume=new SeekBar(c);volume.setMax(100);volume.setProgress(prefs.getInt(id+".volume",86));
  volume.setContentDescription("Volume de la voix de démonstration");
  body.addView(volume,new LinearLayout.LayoutParams(-1,StudioUi.dp(c,42)));
  body.addView(StudioUi.label(c,"La voix sert à répéter. Elle reste hors de tes prises et de l’export.",12,StudioUi.MUTED));
  StudioUi.gap(body,10);
  plain=StudioUi.button(c,"Afficher les paroles sans voix",false);StudioUi.action(body,plain);
  copy=StudioUi.button(c,"Copier la grille détaillée",false);StudioUi.action(body,copy);
  hide=StudioUi.button(c,"Masquer les paroles et le guide",false);
  if(!accepted.isEmpty()&&prefs.getBoolean(id+".visible",true))StudioUi.action(body,hide);
  hide.setOnClickListener(v->{dialog.dismiss();listener.hide();});
  Collections.addAll(inputs,lyrics,bpm,start,here,alternate,firstHit,chorus,volume,plain,copy,hide);
  StudioUi.gap(shell,6);
  progress=new ProgressBar(c,null,android.R.attr.progressBarStyleHorizontal);
  progress.setVisibility(View.GONE);shell.addView(progress,new LinearLayout.LayoutParams(-1,StudioUi.dp(c,5)));
  message=StudioUi.label(c,"",13,StudioUi.MINT);message.setVisibility(View.GONE);shell.addView(message);
  listen=StudioUi.button(c,"Écouter le flow",true);shell.addView(listen,new LinearLayout.LayoutParams(-1,-2));
  listen.setOnClickListener(v->generate(1));
  plain.setOnClickListener(v->generate(0));copy.setOnClickListener(v->generate(2));
  analyse.setOnClickListener(v->analyze(true));exit.setOnClickListener(v->dialog.dismiss());
  dialog.setContentView(shell);
  dialog.setOnDismissListener(d->{lyrics.removeCallbacks(saveDraft);remember();revision++;work.shutdownNow();});
  dialog.setCanceledOnTouchOutside(false);
 }
 private EditText number(String label,String value){
  EditText f=new EditText(host);f.setContentDescription(label);f.setHint(label);f.setSingleLine(true);
  f.setInputType(InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_FLAG_DECIMAL);
  f.setText(value);StudioUi.editor(f);return f;
 }
 private void mark(){
  for(int i=0;i<4;i++){StudioUi.styleButton(styles[i],i+3==style);styles[i].setSelected(i+3==style);}
  hint.setText(TIPS[style-3]);
  alternate.setText(variant==0?"Variante A   ·   Passer à B":"Variante B   ·   Passer à A");
 }
 private String seconds(int ms){return String.format(Locale.ROOT,"%.3f",ms/1000.);}
 private String clock(int ms){return String.format(Locale.ROOT,"%d:%02d",ms/60000,ms/1000%60);}
 private void status(String msg,boolean error){
  message.setVisibility(msg.isEmpty()?View.GONE:View.VISIBLE);
  message.setTextColor(error?StudioUi.GOLD:StudioUi.MINT);message.setText(msg);
 }
 private void lock(boolean busy){
  locked=busy;
  for(View view:inputs)view.setEnabled(!busy);
  analyse.setEnabled(!busy&&source!=null&&!analyzing);
  listen.setEnabled(!busy);listen.setText(busy?"Préparation…":"Écouter le flow");
  progress.setVisibility(busy?View.VISIBLE:View.GONE);progress.setProgress(0);
 }
 void show(){
  Window w=dialog.getWindow();
  if(w!=null){
   w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
   w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
  }
  dialog.show();
  if(w!=null)w.setLayout(Math.min(StudioUi.dp(host,540),host.getResources().getDisplayMetrics().widthPixels-StudioUi.dp(host,16)),WindowManager.LayoutParams.MATCH_PARENT);
  if(source!=null)analyze(false);
 }
 void dismiss(){dialog.dismiss();work.shutdownNow();}
 private boolean current(){return !host.isDestroyed()&&!host.isFinishing()&&dialog.isShowing();}
 private void analyze(boolean explicit){
  if(analyzing||source==null)return;
  String before=bpm.getText().toString(),startBefore=start.getText().toString();
  analyzeLabel();
  parse=work.submit(()->{
   File tmp=null;FlowBeat found=null;
   try{
    File pcm=source;
    try{VocalEngineer.format(source);}catch(IOException compressed){
     tmp=File.createTempFile("flow_",".wav",host.getCacheDir());
     AudioDecode.decode(source,tmp);pcm=tmp;
    }
    found=FlowBeat.scan(pcm,ClipOffset.read(source.getParentFile()));
   }catch(Exception ignored){}finally{if(tmp!=null)tmp.delete();}
   FlowBeat estimate=found;
   host.runOnUiThread(()->{
    if(!current()||!analyzing)return;
    analyzing=false;analyse.setEnabled(!locked);map=estimate;
    if(estimate==null||estimate.bpm==0){
     info.setText("Tempo incertain. Indique les BPM à la main.");
     return;
    }
    String tempo=Double.toString(estimate.bpm);
    if(before.equals(bpm.getText().toString())&&(explicit||before.isEmpty()))bpm.setText(tempo);
    if(cursor==0&&!prefs.contains(id+".start")&&startBefore.equals("0")&&startBefore.equals(start.getText().toString())&&estimate.entry>=0)
     start.setText(seconds(estimate.entry));
    if(estimate.entry>=0)firstHit.setVisibility(View.VISIBLE);
    if(estimate.hook>=0)chorus.setVisibility(View.VISIBLE);
    info.setText(tempo+" BPM estimés"+(estimate.entry>=0?"  ·  Départ "+clock(estimate.entry):"")
      +(estimate.hook>=0?"  ·  Refrain possible à "+clock(estimate.hook):""));
   });
  });
 }
 private void analyzeLabel(){
  analyzing=true;analyse.setEnabled(false);firstHit.setVisibility(View.GONE);chorus.setVisibility(View.GONE);
  info.setText("Analyse des basses et des accents…");
 }
 private double value(EditText input){return Double.parseDouble(input.getText().toString().trim().replace(',','.'));}
 private void generate(int action){
  if(locked)return;
  String text=lyrics.getText().toString();
  if(text.trim().isEmpty()){lyrics.requestFocus();lyrics.setError("Ajoute une phrase ou essaie l’exemple.");return;}
  double tempo,at;
  try{
   tempo=value(bpm);
   if(!(tempo>=40&&tempo<=240))throw new NumberFormatException();
  }catch(NumberFormatException e){
   if(analyzing)status("Analyse en cours. Tu peux aussi saisir le tempo.",false);
   else{bpm.requestFocus();bpm.setError("Entre 40 et 240 BPM.");}return;
  }
  try{
   at=start.length()==0?0:value(start);
   if(!(at>=0&&at<=3600))throw new NumberFormatException();
  }catch(NumberFormatException e){start.requestFocus();start.setError("Entre 0 et 3 600 secondes.");return;}
  if(analyzing){parse.cancel(true);analyzing=false;info.setText("Tempo manuel · "+tempo+" BPM");}
  if(action==1&&volume.getProgress()==0){status("Monte le volume du guide pour l’entendre.",true);return;}
  lock(true);
  final int request=++revision,volumeLevel=volume.getProgress(),mode=style,choice=variant;
  final FlowBeat rhythm=map;
  status(action==1?"Préparation de la voix française…":"Placement des mots…",false);
  work.execute(()->{
   File voice=null;
   try{
    FlowScore score=new FlowScore(text,tempo,at,mode,choice,rhythm);
    if(action==1){
     int[] last={-1};
     voice=FlowGuide.generate(host,score,p->{
      if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
      if(last[0]==p)return;last[0]=p;
      host.runOnUiThread(()->{if(current()&&revision==request){progress.setProgress(p);status("Voix française · "+p+" %",false);}});
     });
    }
    String sheet=action==2?score.timingSheet():null;
    File ready=voice;
    host.runOnUiThread(()->{
     if(!current()||request!=revision){FlowGuide.remove(ready);return;}
     lock(false);
     if(sheet!=null){
      android.content.ClipboardManager cb=(android.content.ClipboardManager)host.getSystemService(Context.CLIPBOARD_SERVICE);
      if(cb!=null)cb.setPrimaryClip(ClipData.newPlainText("Hiji Flow",sheet));
      status(cb==null?"Copie indisponible.":"Grille copiée.",cb==null);return;
     }
     published=true;lyrics.removeCallbacks(saveDraft);
     dialog.dismiss();listener.accept(score,ready,volumeLevel);
    });
   }catch(Exception|LinkageError|OutOfMemoryError ex){
    FlowGuide.remove(voice);
    String why=ex instanceof IOException&&ex.getMessage()!=null?ex.getMessage():
        "Essaie une phrase plus courte ou affiche les paroles seules.";
    host.runOnUiThread(()->{if(current()&&revision==request){lock(false);status(why,true);}});
   }
  });
 }
}
