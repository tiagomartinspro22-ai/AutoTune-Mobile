package com.autotunemobile.app;
import android.Manifest;
import android.app.Activity;
import android.os.*;
import android.content.Intent;
import android.net.Uri;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.content.pm.PackageManager;
import android.media.*;
import android.widget.*;
import android.view.View;
import android.content.res.ColorStateList;
import java.util.ArrayList;

public class MainActivity extends Activity {
 private AudioManager manager;
 private Spinner input,output,channel,buffer,key,scale,qualityMode,latencyMode,voiceRange;
 private SeekBar formant,transition,tracking;
 private Switch linkedTransition;
 private Switch tune,mix;
 private TextView status,stats;
 private SeekBar gain,amount,speed,humanize,flex,vibrato,comp,space,echo,tone,bpm,duck,warmth;
 private Switch tempoSync;
 private PitchScope scope;
 private Button[] presetCards;
 private TextView presetTitle;
 private int tickCount=0;
 private ProjectPanel projectsPanel;
 private Switch classic;
 private TextView values;
 private Button start,analyzeButton,applyKey;
 private TextView keyResult;
 private KeyEstimator.Result detectedKey;
 private final ExecutorService analysis=Executors.newSingleThreadExecutor();
 private final Handler h=new Handler(Looper.getMainLooper());
 private final ArrayList<AudioDeviceInfo> ins=new ArrayList<>(),outs=new ArrayList<>();
 private boolean updating=false;
 private boolean busy(){return MonitorService.running||MonitorService.starting;}
 private final Runnable tick=new Runnable(){public void run(){updateStatus();h.postDelayed(this,80);}};
 private final AudioDeviceCallback devices=new AudioDeviceCallback(){
  @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d){if(!busy())refresh();}
  @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d){if(!busy())refresh();}
 };
 private boolean usb(AudioDeviceInfo d){int t=d.getType();return t==AudioDeviceInfo.TYPE_USB_DEVICE||t==AudioDeviceInfo.TYPE_USB_HEADSET||t==AudioDeviceInfo.TYPE_USB_ACCESSORY;}
 private Spinner spinner(LinearLayout l,String label,String... values){TextView t=StudioUi.label(this,label,12,StudioUi.MUTED);l.addView(t);Spinner s=new Spinner(this);l.addView(s);adapter(s,values);return s;}
 private void adapter(Spinner s,String[] a){ArrayAdapter<String> x=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,a);x.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(x);}
 private void fill(Spinner s,ArrayList<AudioDeviceInfo> list,int flags,int id){list.clear();ArrayList<String> names=new ArrayList<>();int select=0;for(AudioDeviceInfo d:manager.getDevices(flags))if(usb(d)){if(d.getId()==id)select=list.size();list.add(d);names.add(d.getProductName()+" #"+d.getId());}if(names.isEmpty())names.add("Aucun appareil USB");adapter(s,names.toArray(new String[0]));s.setSelection(select);}
 private void refresh(){fill(input,ins,AudioManager.GET_DEVICES_INPUTS,MonitorService.inputId);fill(output,outs,AudioManager.GET_DEVICES_OUTPUTS,MonitorService.outputId);}
 private void applyTune(){if(updating||warmth==null||tracking==null)return;MonitorService.quality=qualityMode.getSelectedItemPosition();MonitorService.latency=latencyMode.getSelectedItemPosition();MonitorService.range=voiceRange.getSelectedItemPosition();MonitorService.formant=formant.getProgress()-30;MonitorService.transition=transition.getProgress();MonitorService.tracking=tracking.getProgress();MonitorService.linkedTransition=linkedTransition.isChecked();MonitorService.tune=tune.isChecked();MonitorService.key=key.getSelectedItemPosition();MonitorService.scale=scale.getSelectedItemPosition();MonitorService.amount=amount.getProgress();MonitorService.speed=speed.getProgress();MonitorService.humanize=humanize.getProgress();MonitorService.flex=flex.getProgress();MonitorService.vibrato=vibrato.getProgress();MonitorService.classic=classic.isChecked();MonitorService.comp=comp.getProgress();MonitorService.space=space.getProgress();MonitorService.echo=echo.getProgress();MonitorService.tone=tone.getProgress()-100;MonitorService.gain=gain.getProgress();MonitorService.bpm=bpm.getProgress()+50;MonitorService.tempoSync=tempoSync.isChecked();MonitorService.duck=duck.getProgress();MonitorService.warmth=warmth.getProgress();MonitorService.applySettings();if(values!=null)values.setText("Correction "+MonitorService.amount+"% · Retune "+MonitorService.speed+" ms · Humanize "+MonitorService.humanize+"% · Comp "+MonitorService.comp+"% · Space "+MonitorService.space+"% · Echo "+MonitorService.echo+"% · "+(MonitorService.tempoSync?MonitorService.bpm+" BPM":"Free delay"));}
 private void updateStatus(){if(projectsPanel!=null)projectsPanel.update();boolean b=busy();input.setEnabled(!b);output.setEnabled(!b);channel.setEnabled(!b);buffer.setEnabled(!b);mix.setEnabled(!b);start.setEnabled(!b);latencyMode.setEnabled(!b);voiceRange.setEnabled(!b);status.setText(MonitorService.status);if(++tickCount%6==0)stats.setText(MonitorService.running?MonitorService.nativeStats():"");if(scope!=null)scope.update(MonitorService.running?MonitorService.nativeMeter():null,MonitorService.key,MonitorService.scale);}
 private SeekBar knob(LinearLayout l,String label,int max,int value){TextView t=StudioUi.label(this,label,13,StudioUi.FG);l.addView(t);SeekBar s=new SeekBar(this);s.setMax(max);s.setProgress(value);s.setProgressTintList(ColorStateList.valueOf(0xffa78bfa));s.setThumbTintList(ColorStateList.valueOf(0xffc4b5fd));l.addView(s);return s;}
 private void section(LinearLayout l,String name){TextView t=new TextView(this);t.setText(name);t.setTextSize(13);t.setTextColor(0xffc4b5fd);t.setPadding(0,20,0,8);l.addView(t);}
 private void preset(int index){int[] p=VocalPresets.VALUES[index];MonitorService.presetIndex=index;updating=true;amount.setProgress(p[0]);speed.setProgress(p[1]);humanize.setProgress(p[2]);flex.setProgress(p[3]);vibrato.setProgress(p[4]);classic.setChecked(p[5]!=0);comp.setProgress(p[6]);space.setProgress(p[7]);echo.setProgress(p[8]);tone.setProgress(p[9]+100);duck.setProgress(VocalPresets.DUCK[index]);warmth.setProgress(VocalPresets.WARMTH[index]);tune.setChecked(true);updating=false;applyTune();showPreset();}
 private void showPreset(){if(presetCards==null)return;for(int i=0;i<presetCards.length;i++)StudioUi.styleButton(presetCards[i],i==MonitorService.presetIndex);if(presetTitle!=null)presetTitle.setText(MonitorService.presetIndex<0?"PERSONNALISÉ":VocalPresets.NAMES[MonitorService.presetIndex]);}
 private LinearLayout fold(LinearLayout root,String title,boolean open){Button toggle=StudioUi.button(this,title+(open?"  −":"  +"),false);root.addView(toggle);LinearLayout panel=StudioUi.panel(this);root.addView(panel);panel.setVisibility(open?View.VISIBLE:View.GONE);toggle.setOnClickListener(v->{boolean show=panel.getVisibility()!=View.VISIBLE;panel.setVisibility(show?View.VISIBLE:View.GONE);toggle.setText(title+(show?"  −":"  +"));});StudioUi.gap(root,10);return panel;}
 @Override public void onCreate(Bundle b){super.onCreate(b);manager=(AudioManager)getSystemService(AUDIO_SERVICE);updating=true;
  getWindow().setStatusBarColor(StudioUi.BG);getWindow().setNavigationBarColor(StudioUi.BG);
  LinearLayout shell=new LinearLayout(this);shell.setOrientation(LinearLayout.VERTICAL);shell.setBackgroundColor(StudioUi.BG);setContentView(shell);
  LinearLayout header=StudioUi.panel(this);shell.addView(header);
  TextView brand=StudioUi.label(this,"AUTOTUNE",27,StudioUi.FG);brand.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);header.addView(brand);
  header.addView(StudioUi.label(this,"MOBILE  /  STUDIO DAW  ·  A9.2 MAX",11,StudioUi.ACC));
  LinearLayout transport=StudioUi.row(this);header.addView(transport);
  start=StudioUi.button(this,"▶  Monitoring",true);StudioUi.weighted(transport,start);start.setOnClickListener(v->start());
  Button stop=StudioUi.button(this,"■  Arrêter",false);StudioUi.weighted(transport,stop);stop.setOnClickListener(v->{MonitorService.status="Monitoring arrêté";stopService(new Intent(this,MonitorService.class));updateStatus();});
  status=StudioUi.label(this,"",12,StudioUi.MUTED);header.addView(status);
  ScrollView sc=new ScrollView(this);shell.addView(sc,new LinearLayout.LayoutParams(-1,0,1));LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);int pad=StudioUi.dp(this,14);l.setPadding(pad,pad,pad,pad);sc.addView(l);
  LinearLayout projectCard=StudioUi.panel(this);l.addView(projectCard);projectsPanel=new ProjectPanel(this);projectCard.addView(projectsPanel);StudioUi.gap(l,12);
  scope=new PitchScope(this);l.addView(scope,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,235)));StudioUi.gap(l,12);
  LinearLayout presets=StudioUi.panel(this);l.addView(presets);presets.addView(StudioUi.label(this,"01  /  VOCAL COLLECTION",11,StudioUi.ACC));
  presetTitle=StudioUi.label(this,"PERSONNALISÉ",20,StudioUi.FG);presets.addView(presetTitle);
  presets.addView(StudioUi.label(this,"Inspirations artistiques · non officielles",11,StudioUi.MUTED));
  String[] shortNames={"Natural","Melodic","Hard Tune","PNL · Air","Jul · Bright","Damso · Deep","Ninho · Clean","SCH · Dark","Travis · Wide","Weeknd · Smooth","YUZMV · Intime"};
  presetCards=new Button[shortNames.length];int cols=getResources().getConfiguration().screenWidthDp>=600?3:2;
  for(int i=0;i<shortNames.length;i+=cols){LinearLayout row=StudioUi.row(this);presets.addView(row);for(int k=0;k<cols;k++){int ix=i+k;if(ix>=shortNames.length){StudioUi.weighted(row,new View(this));continue;}Button card=StudioUi.button(this,shortNames[ix],false);presetCards[ix]=card;StudioUi.weighted(row,card);card.setOnClickListener(v->preset(ix));}}
  StudioUi.gap(l,12);
  LinearLayout pitch=StudioUi.panel(this);l.addView(pitch);pitch.addView(StudioUi.label(this,"02  /  PITCH ENGINE",11,StudioUi.ACC));
  tune=new Switch(this);tune.setText("Correction Skatotune");tune.setChecked(MonitorService.tune);pitch.addView(tune);
  key=spinner(pitch,"Tonalité","C","C#","D","D#","E","F","F#","G","G#","A","A#","B");key.setSelection(MonitorService.key);
  scale=spinner(pitch,"Gamme","Chromatique","Majeure","Mineure naturelle");scale.setSelection(MonitorService.scale);
  analyzeButton=StudioUi.button(this,"Analyser une instrumentale · Auto-Key",true);pitch.addView(analyzeButton);
  keyResult=StudioUi.label(this,"Importer un fichier audio, puis confirmer la tonalité.",12,StudioUi.MUTED);pitch.addView(keyResult);
  applyKey=StudioUi.button(this,"Appliquer la tonalité proposée",false);applyKey.setEnabled(false);pitch.addView(applyKey);
  analyzeButton.setOnClickListener(v->{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,20);});
  applyKey.setOnClickListener(v->{if(detectedKey!=null){key.setSelection(detectedKey.key);scale.setSelection(detectedKey.mode);applyTune();}});
  values=StudioUi.label(this,"",11,StudioUi.ACC);pitch.addView(values);
  amount=knob(pitch,"Intensité de correction",100,MonitorService.amount);
  speed=knob(pitch,"Retune · 0–200 ms",200,MonitorService.speed);StudioUi.gap(l,10);
  LinearLayout adv=fold(l,"Réglages vocaux avancés · MAX",false);
  qualityMode=spinner(adv,"Qualité DSP","Eco","HQ (mode précédent)","MAX (plus de CPU)");qualityMode.setSelection(MonitorService.quality);
  latencyMode=spinner(adv,"Latence du moteur · modifier à l'arrêt","Live","Live+ (10 ms DSP)","Studio (40 ms DSP)");latencyMode.setSelection(MonitorService.latency);
  voiceRange=spinner(adv,"Tessiture · modifier à l'arrêt","Grave 55–600 Hz","Alto / ténor 80–1000 Hz","Soprano 140–1400 Hz","Large 55–1400 Hz");voiceRange.setSelection(MonitorService.range);
  adv.addView(StudioUi.label(this,"Live conseillé pour le casque. Studio ajoute un délai et n'est pas encore compensé dans les prises.",12,StudioUi.MUTED));
  formant=knob(adv,"Formants · −3 à +3 demi-tons",60,MonitorService.formant+30);
  tracking=knob(adv,"Tracking · sensibilité de détection",100,MonitorService.tracking);
  linkedTransition=new Switch(this);linkedTransition.setText("Transition liée au Retune");linkedTransition.setChecked(MonitorService.linkedTransition);adv.addView(linkedTransition);
  transition=knob(adv,"Transition indépendante · 0–200 ms",200,MonitorService.transition);
  humanize=knob(adv,"Humanize",100,MonitorService.humanize);
  flex=knob(adv,"Flex-Tune",100,MonitorService.flex);
  vibrato=knob(adv,"Vibrato préservé",100,MonitorService.vibrato);
  classic=new Switch(this);classic.setText("Classic / OFF = Natural PSOLA");classic.setChecked(MonitorService.classic);adv.addView(classic);
  LinearLayout mixPanel=fold(l,"03  /  MIX VOCAL",true);
  comp=knob(mixPanel,"Compression · 0 = OFF",100,MonitorService.comp);
  space=knob(mixPanel,"Reverb stéréo",100,MonitorService.space);
  echo=knob(mixPanel,"Delay stéréo",100,MonitorService.echo);
  tone=knob(mixPanel,"EQ · sombre / neutre / brillant",200,MonitorService.tone+100);
  warmth=knob(mixPanel,"Chaleur harmonique",100,MonitorService.warmth);
  duck=knob(mixPanel,"Ducking des effets pendant le chant",100,MonitorService.duck);
  tempoSync=new Switch(this);tempoSync.setText("Synchroniser le delay au tempo");tempoSync.setChecked(MonitorService.tempoSync);mixPanel.addView(tempoSync);
  bpm=knob(mixPanel,"Tempo · 50–200 BPM",150,MonitorService.bpm-50);
  Button dry=StudioUi.button(this,"Couper les effets · garder la correction",false);mixPanel.addView(dry);dry.setOnClickListener(v->{updating=true;comp.setProgress(0);space.setProgress(0);echo.setProgress(0);tone.setProgress(100);duck.setProgress(0);warmth.setProgress(0);updating=false;applyTune();});
  LinearLayout usb=fold(l,"04  /  AUDIO USB & DIAGNOSTIC",false);
  usb.addView(StudioUi.label(this,"Casque à faible volume. Retour direct de la carte coupé. Arrêt via la notification.",12,StudioUi.MUTED));
  input=spinner(usb,"Entrée USB");output=spinner(usb,"Sortie USB");channel=spinner(usb,"Canal micro","1","2");channel.setSelection(MonitorService.channel);buffer=spinner(usb,"Buffer sortie (bursts)","1","2","3","4","5","6","7","8");buffer.setSelection(MonitorService.bursts-1);
  mix=new Switch(this);mix.setText("Partage audio (YouTube / autres apps)");mix.setChecked(MonitorService.mix);usb.addView(mix);
  Button refresh=StudioUi.button(this,"Détecter la carte USB",false);usb.addView(refresh);refresh.setOnClickListener(v->{if(!busy())refresh();});
  gain=knob(usb,"Gain monitoring",100,MonitorService.gain);
  stats=StudioUi.label(this,"",11,StudioUi.MUTED);stats.setTextIsSelectable(true);usb.addView(stats);
  if(MonitorService.inputId<0){usb.setVisibility(View.VISIBLE);}
  showPreset();
  tune.setOnCheckedChangeListener((v,on)->applyTune());
  AdapterView.OnItemSelectedListener listen=new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){applyTune();}public void onNothingSelected(AdapterView<?> p){}};
  key.setOnItemSelectedListener(listen);scale.setOnItemSelectedListener(listen);qualityMode.setOnItemSelectedListener(listen);latencyMode.setOnItemSelectedListener(listen);voiceRange.setOnItemSelectedListener(listen);
  SeekBar.OnSeekBarChangeListener knobs=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){applyTune();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};
  formant.setOnSeekBarChangeListener(knobs);tracking.setOnSeekBarChangeListener(knobs);transition.setOnSeekBarChangeListener(knobs);linkedTransition.setOnCheckedChangeListener((v,on)->applyTune());amount.setOnSeekBarChangeListener(knobs);speed.setOnSeekBarChangeListener(knobs);gain.setOnSeekBarChangeListener(knobs);humanize.setOnSeekBarChangeListener(knobs);flex.setOnSeekBarChangeListener(knobs);vibrato.setOnSeekBarChangeListener(knobs);comp.setOnSeekBarChangeListener(knobs);space.setOnSeekBarChangeListener(knobs);echo.setOnSeekBarChangeListener(knobs);tone.setOnSeekBarChangeListener(knobs);warmth.setOnSeekBarChangeListener(knobs);duck.setOnSeekBarChangeListener(knobs);bpm.setOnSeekBarChangeListener(knobs);tempoSync.setOnCheckedChangeListener((v,on)->applyTune());classic.setOnCheckedChangeListener((v,on)->applyTune());
  refresh();manager.registerAudioDeviceCallback(devices,h);updating=false;applyTune();updateStatus();
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!busy())requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},2);
 }
 private void start(){if(busy())return;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);return;}
  if(ins.isEmpty()||outs.isEmpty()){MonitorService.status="Brancher une carte son USB";updateStatus();return;}
  applyTune();
  MonitorService.starting=true;MonitorService.status="Demarrage...";
  Intent i=new Intent(this,MonitorService.class).putExtra("input",ins.get(input.getSelectedItemPosition()).getId()).putExtra("output",outs.get(output.getSelectedItemPosition()).getId()).putExtra("channel",channel.getSelectedItemPosition()).putExtra("bursts",buffer.getSelectedItemPosition()+1).putExtra("mix",mix.isChecked());
  try{startForegroundService(i);}catch(RuntimeException ex){MonitorService.starting=false;MonitorService.status="Erreur : "+ex.getMessage();}
  updateStatus();
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==ProjectPanel.EXPORT){projectsPanel.result(result,data);return;}
  if(request==ProjectPanel.IMPORT){projectsPanel.importResult(result,data);return;}
  if(request!=20||result!=RESULT_OK||data==null||data.getData()==null)return;
  Uri uri=data.getData();detectedKey=null;applyKey.setEnabled(false);analyzeButton.setEnabled(false);keyResult.setText("Analyse hors ligne de l'instrumentale...");
  analysis.execute(()->{
   try{KeyEstimator.Result r=InstrumentalAnalyzer.analyze(getApplicationContext(),uri);
    runOnUiThread(()->{if(isDestroyed())return;detectedKey=r;analyzeButton.setEnabled(true);applyKey.setEnabled(r.windows>=12);keyResult.setText(String.format(Locale.FRANCE,"%s : %s | Alternative : %s\nScore %.2f / marge %.2f. %s",r.usable()?"Tonalite probable":"Tonalite incertaine",r.name(),r.alternate(),r.score,r.margin,r.windows<12?"Audio insuffisant.":r.usable()?"Ecouter puis appliquer.":"Verifier avant d'appliquer."));});
   }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;analyzeButton.setEnabled(true);keyResult.setText("Analyse impossible : "+e.getMessage());});}
  });
 }
 @Override protected void onResume(){super.onResume();if(!busy())refresh();h.removeCallbacks(tick);h.post(tick);}
 @Override protected void onPause(){h.removeCallbacks(tick);super.onPause();}
 @Override protected void onDestroy(){h.removeCallbacks(tick);manager.unregisterAudioDeviceCallback(devices);analysis.shutdownNow();if(projectsPanel!=null)projectsPanel.close();super.onDestroy();}
}
