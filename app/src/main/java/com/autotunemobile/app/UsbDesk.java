package com.autotunemobile.app;

import android.app.*;
import android.content.*;
import android.media.AudioDeviceInfo;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;

/** One panel for real USB endpoints, live input meters, and a single protected cue pair. */
final class UsbDesk {
 private final Activity host;
 private final SharedPreferences prefs;
 private final TextView name,summary,guide,levelTitle,route;
 private final Button[] pairs=new Button[4],rates=new Button[4];
 private final Strip[] inputs=new Strip[8];
 private final LinearLayout details,lower,actions;
 private final Switch multi;
 private final Button test,remember,music,both,off,connect,diagnose,scan;
 private final Runnable haltPlayback;
 private int inputId=-1,outputId=-1,channel,pair,rate=48000,trial=-1,lastMode=-1;
 private boolean known,routing,eightPossible,live,available;
 private int[] inRates={},outRates={};
 private int liveWord;
 private final int dp;
 UsbDesk(Activity a,LinearLayout parent,Button connect,Runnable rescan,Runnable halt,Runnable diagnostic){
  host=a;this.connect=connect;haltPlayback=halt;dp=StudioUi.dp(host,12);
  prefs=host.getSharedPreferences("audient_route",Context.MODE_PRIVATE);
  LinearLayout header=StudioUi.panel(host);parent.addView(header);
  LinearLayout title=StudioUi.row(host);title.setGravity(Gravity.CENTER_VERTICAL);header.addView(title);
  name=StudioUi.heading(host,"Carte USB",19);StudioUi.ellipsis(name);title.addView(name,new LinearLayout.LayoutParams(0,-2,1));
  scan=StudioUi.button(host,"Détecter",false);StudioUi.styleNav(scan,false);title.addView(scan);
  scan.setOnClickListener(v->rescan.run());
  summary=StudioUi.label(host,"",13,StudioUi.MUTED);header.addView(summary);
  multi=new Switch(host);multi.setText("Mode studio   ·   8 entrées / 8 sorties");
  multi.setTextColor(StudioUi.FG);multi.setTextSize(14);multi.setMinimumHeight(4*dp);header.addView(multi);
  multi.setOnCheckedChangeListener((b,on)->{
   if(routing)return;
   if(known&&eightPossible)prefs.edit().putBoolean("use8",on).apply();
   if(on&&known)channel=Math.max(0,Math.min(7,prefs.getInt("mic",0)));
   if(!on)channel=Math.min(channel,1);
   showMode();
  });
  header.addView(connect,new LinearLayout.LayoutParams(-1,-2));
  route=StudioUi.label(a,"",13,StudioUi.MINT);route.setPadding(0,dp/2,0,0);header.addView(route);
  StudioUi.section(parent,"ENTRÉE MICRO");
  LinearLayout upper=StudioUi.row(host);parent.addView(upper);lower=StudioUi.row(host);parent.addView(lower);
  for(int i=0;i<8;i++){
   final int k=i;Strip s=new Strip(a,i);inputs[i]=s;
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,StudioUi.dp(host,65),1);
   lp.setMargins(4,4,4,4);(i<4?upper:lower).addView(s,lp);s.setOnClickListener(v->select(k,pair));
  }
  guide=StudioUi.label(host,"",12,StudioUi.MUTED);guide.setPadding(0,dp/2,0,0);parent.addView(guide);
  actions=StudioUi.column(host);parent.addView(actions);
  StudioUi.section(actions,"SORTIE USB   ·   PAIRE STÉRÉO");
  LinearLayout pr=StudioUi.row(host);actions.addView(pr);
  for(int i=0;i<4;i++){final int k=i;pairs[i]=small(pr,UsbProfile.pair(i));pairs[i].setOnClickListener(v->select(channel,k));}
  LinearLayout confirm=StudioUi.row(host);actions.addView(confirm);
  test=small(confirm,"Tester à faible niveau");remember=small(confirm,"J’entends ici");
  test.setOnClickListener(v->ask(3));
  remember.setOnClickListener(v->{
   if(trial!=pair||!known||!live)return;
   prefs.edit().putInt("pair",pair).putInt("observation_"+pair,1).apply();
   trial=-1;mark();
   Toast.makeText(host,"Paire "+UsbProfile.pair(pair)+" mémorisée sur cet appareil",Toast.LENGTH_SHORT).show();
  });
  actions.addView(StudioUi.label(host,"Pour l’optique, essaie 7 / 8 en premier. La sortie physique dépend du mixeur de la carte.",12,StudioUi.MUTED));
  StudioUi.section(actions,"ÉCOUTE   ·   SANS EFFET SUR LA PRISE");
  LinearLayout send=StudioUi.row(host);actions.addView(send);
  music=small(send,"Pistes seules");both=small(send,"Voix + pistes");
  music.setOnClickListener(v->ask(2));both.setOnClickListener(v->ask(1));
  off=StudioUi.button(host,"Couper le retour USB",false);off.setTextColor(StudioUi.REC);StudioUi.action(actions,off);
  off.setOnClickListener(v->mute());
  levelTitle=StudioUi.label(host,"",13,StudioUi.ACC);actions.addView(levelTitle);
  SeekBar monitor=new SeekBar(host);monitor.setMax(100);monitor.setProgress(MonitorService.returnLevel);
  monitor.setContentDescription("Niveau d’écoute USB");monitor.setMinimumHeight(4*dp);actions.addView(monitor);
  monitor.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar s,int v,boolean user){MonitorService.returnLevel=v;MonitorService.nativeMonitor(v);showLevel();}
   public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}
  });showLevel();
  actions.addView(StudioUi.label(host,"Retour coupé à la connexion et à chaque changement de canal. Crête du retour limitée à −18 dBFS. Le signal de test reste à −42 dBFS.",12,StudioUi.MUTED));
  details=StudioUi.column(host);parent.addView(details);
  StudioUi.section(details,"FRÉQUENCE USB   ·   kHz");
  LinearLayout hz=StudioUi.row(host);details.addView(hz);
  String[] label={"48","44,1","88,2","96"};
  for(int i=0;i<4;i++){
   final int k=i;rates[i]=small(hz,label[i]);
   rates[i].setOnClickListener(v->{rate=UsbProfile.RATES[k];if(known)prefs.edit().putInt("rate",rate).apply();mark();});
  }
  StudioUi.gap(parent,8);
  diagnose=StudioUi.button(host,"iD22   ·   Diagnostic, DIM et CUT",false);StudioUi.action(parent,diagnose);
  diagnose.setOnClickListener(v->diagnostic.run());
  parent.addView(StudioUi.label(host,"Les commandes matérielles restent accessibles à l’arrêt. Coupe le retour direct de la carte si tu entends ta voix en double.",12,StudioUi.MUTED));
  showMode();
 }
 private Button small(LinearLayout row,String text){
  Button b=StudioUi.button(host,text,false);b.setPadding(4,4,4,4);b.setTextSize(13);StudioUi.weighted(row,b);return b;
 }
 private void showLevel(){levelTitle.setText("Retour casque / enceintes   ·   "+MonitorService.returnLevel+" %");}
 private static void write(TextView v,String s){if(!s.contentEquals(v.getText()))v.setText(s);}
 private void showMode(){
  int vis=multi.isChecked()?View.VISIBLE:View.GONE;
  lower.setVisibility(vis);actions.setVisibility(vis);details.setVisibility(vis);
  for(int i=2;i<4;i++)inputs[i].setVisibility(vis);
  guide.setText(multi.isChecked()?"Chante et choisis la barre qui bouge. Le canal sélectionné est celui de la prise.":"Choisis le canal de ton micro. Commence au casque à faible volume.");
  mark();update();
 }
 private void mark(){
  for(int i=0;i<8;i++){inputs[i].setSelected(i==channel);inputs[i].invalidate();}
  int heard=known?prefs.getInt("pair",-1):-1;
  for(int k=0;k<4;k++){
   write(pairs[k],UsbProfile.pair(k)+(heard==k?" ✓":""));
   pairs[k].setSelected(k==pair);StudioUi.styleButton(pairs[k],k==pair);
   rates[k].setSelected(UsbProfile.RATES[k]==rate);StudioUi.styleButton(rates[k],rates[k].isSelected());
  }
 }
 void bind(AudioDeviceInfo in,AudioDeviceInfo out){
  int i=in==null?-1:in.getId(),o=out==null?-1:out.getId();
  boolean changed=i!=inputId||o!=outputId;
  inputId=i;outputId=o;available=in!=null&&out!=null;
  known=available&&UsbProfile.id22(in.getProductName())&&UsbProfile.id22(out.getProductName());
  eightPossible=available&&UsbProfile.eight(in.getChannelCounts(),out.getChannelCounts());
  name.setText(known?"Audient iD22":available?in.getProductName():"Carte USB");
  if(available){
   int a=UsbProfile.maximum(in.getChannelCounts()),b=UsbProfile.maximum(out.getChannelCounts());
   summary.setText((a>0?a:"?")+" entrées  •  "+(b>0?b:"?")+" sorties annoncées"+(known&&!eightPossible?"\nAndroid ne propose pas 8 canaux dans les deux sens.":""));
   inRates=in.getSampleRates();outRates=out.getSampleRates();
  }else{
   summary.setText("Branche la carte alimentée, puis touche Détecter. Il faut une entrée et une sortie USB.");
   inRates=outRates=new int[0];
  }
  routing=true;
  if(MonitorService.running){
   multi.setChecked(MonitorService.multiMode);channel=MonitorService.channel;pair=MonitorService.outputPair;rate=MonitorService.usbRate;
  }else if(changed&&!MonitorService.starting){
   trial=-1;multi.setChecked(known&&eightPossible&&prefs.getBoolean("use8",true));
   channel=known?Math.max(0,Math.min(multi.isChecked()?7:1,prefs.getInt("mic",0))):0;
   pair=known?Math.max(0,Math.min(3,prefs.getInt("pair",0))):0;
   rate=UsbProfile.rate(inRates,outRates,known?prefs.getInt("rate",48000):48000);
  }
  routing=false;showMode();
 }
 private void select(int mic,int out){
  boolean change=mic!=channel||out!=pair;
  if(!change||MonitorService.starting||MonitorService.nativeRecording())return;
  if(MonitorService.running){
   if(!live||!MonitorService.nativeDesk(mic,out,0))return;
   MonitorService.channel=mic;MonitorService.outputPair=out;MonitorService.status="Retour coupé · nouvelle sélection";
  }
  channel=mic;pair=out;trial=-1;
  if(known)prefs.edit().putInt("mic",mic).apply();
  mark();update();
 }
 void mute(){
  MonitorService.nativeMuteMulti();trial=-1;
  if(live)MonitorService.status="Retour USB coupé";
  update();
 }
 private void ask(int target){
  if(!live||target==3&&MonitorService.nativeRecording())return;
  int i=inputId,o=outputId,ch=channel,p=pair;
  boolean probe=target==3;
  if(probe){mute();haltPlayback.run();}
  new AlertDialog.Builder(host).setTitle((probe?"Essai":"Écoute")+" sur "+UsbProfile.pair(p))
   .setMessage("Baisse le volume physique de la carte. "+(probe?"Un signal de 0,6 s sera envoyé, retour micro coupé.":target==1?"Utilise le casque pour le retour vocal. Éloigne le micro des enceintes.":"Seules les pistes seront envoyées sur cette paire."))
   .setNegativeButton("Annuler",null).setPositiveButton(probe?"Tester":"Écouter",(d,w)->{
    if(!live||inputId!=i||outputId!=o||channel!=ch||pair!=p||MonitorService.inputId!=i||MonitorService.outputId!=o)return;
    if(MonitorService.nativeDesk(ch,p,target)){
     trial=probe?p:-1;
     MonitorService.status=probe?"Essai USB · retour coupé":target==1?"Retour voix + pistes":"Retour pistes seules";
    }
    update();
   }).show();
 }
 void update(){
  boolean busy=MonitorService.running||MonitorService.starting;
  boolean recording=MonitorService.running&&MonitorService.nativeRecording();
  live=MonitorService.running&&MonitorService.multiMode;
  liveWord=live?MonitorService.nativeDeskState():0;
  int mode=liveWord>>8;
  if(!live)trial=-1;
  multi.setEnabled(!busy&&eightPossible);
  scan.setEnabled(!busy);diagnose.setEnabled(!busy);
  connect.setEnabled(!MonitorService.starting&&(MonitorService.running||available)&&!recording);
  write(connect,MonitorService.running?"Déconnecter la carte":MonitorService.starting?"Connexion…":multi.isChecked()?"Connecter en 8 canaux":"Démarrer en stéréo");
  String state=!live?MonitorService.status:(mode==1?"Voix + pistes":mode==2?"Pistes seules":mode==3?"Test en cours":"Retour coupé")+"   ·   "+UsbProfile.pair(pair)+"   ·   "+rate+" Hz";
  write(route,state);route.setTextColor(live&&mode==0?StudioUi.GOLD:StudioUi.MINT);
  boolean editable=!busy||live&&!recording&&mode!=3;
  int[] peaks=live?MonitorService.nativeInputs():null;
  for(int i=0;i<8;i++){
   inputs[i].setEnabled(editable);inputs[i].show(peaks!=null?peaks[i]/10000f:0);
  }
  for(int k=0;k<4;k++){
   pairs[k].setEnabled(editable);
   rates[k].setEnabled(!busy&&UsbProfile.common(inRates,outRates,UsbProfile.RATES[k]));
  }
  if(mode!=lastMode){
   StudioUi.styleButton(music,mode==2);StudioUi.styleButton(both,mode==1);lastMode=mode;
  }
  test.setEnabled(live&&!recording&&mode!=3);
  remember.setVisibility(known?View.VISIBLE:View.GONE);remember.setEnabled(live&&trial==pair&&mode==0);
  music.setEnabled(live&&mode!=3);both.setEnabled(live&&mode!=3);off.setEnabled(live);
 }
 int mic(){return channel;}
 int pair(){return multi.isChecked()?pair:0;}
 boolean multi(){return multi.isChecked();}
 int rate(){return rate;}
 private static final class Strip extends View {
  private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
  private final String label;
  private final float d;
  private float level;
  Strip(Activity c,int k){
   super(c);d=getResources().getDisplayMetrics().density;label="IN "+(k+1);
   setContentDescription("Entrée micro "+(k+1));setFocusable(true);
   ink.setTextAlign(Paint.Align.CENTER);ink.setTypeface(Typeface.DEFAULT_BOLD);
  }
  void show(float x){float v=Math.max(x,.78f*level);if(v<.0001f)v=0;if(level!=v){level=v;invalidate();}}
  @Override protected void onDraw(Canvas c){
   super.onDraw(c);float w=getWidth(),h=getHeight(),t=d*8;
   ink.setColor(isSelected()?0xff302944:StudioUi.PANEL);c.drawRoundRect(0,0,w,h,t,t,ink);
   ink.setColor(isSelected()?StudioUi.ACC:StudioUi.LINE);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(isSelected()?2*d:d);
   c.drawRoundRect(d,d,w-d,h-d,t,t,ink);ink.setStyle(Paint.Style.FILL);
   ink.setColor(isSelected()?StudioUi.ACC:StudioUi.FG);ink.setTextSize(12*d);c.drawText(label,w/2,18*d,ink);
   double db=20*Math.log10(Math.max(.00001,level));float v=(float)Math.max(0,Math.min(1,1+db/54));
   ink.setColor(0xff3f4050);c.drawRoundRect(t,27*d,w-t,33*d,d*3,d*3,ink);
   ink.setColor(level>.95?StudioUi.REC:StudioUi.MINT);if(v>0)c.drawRoundRect(t,27*d,t+(w-t*2)*v,33*d,d*3,d*3,ink);
   ink.setTextSize(11*d);ink.setColor(level>.95?StudioUi.REC:StudioUi.MUTED);
   c.drawText(level==0?"—":level>=1?"CLIP":Math.round(db)+" dB",w/2,52*d,ink);
  }
 }
}
