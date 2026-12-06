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
 private Spinner input,output,channel,buffer,key,scale;
 private Switch tune,mix;
 private TextView status,stats;
 private SeekBar gain,amount,speed,humanize,flex,vibrato,comp,space,echo,tone;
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
 private final Runnable tick=new Runnable(){public void run(){updateStatus();h.postDelayed(this,500);}};
 private final AudioDeviceCallback devices=new AudioDeviceCallback(){
  @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d){if(!busy())refresh();}
  @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d){if(!busy())refresh();}
 };
 private boolean usb(AudioDeviceInfo d){int t=d.getType();return t==AudioDeviceInfo.TYPE_USB_DEVICE||t==AudioDeviceInfo.TYPE_USB_HEADSET||t==AudioDeviceInfo.TYPE_USB_ACCESSORY;}
 private Spinner spinner(LinearLayout l,String label,String... values){TextView t=new TextView(this);t.setText(label);l.addView(t);Spinner s=new Spinner(this);l.addView(s);adapter(s,values);return s;}
 private void adapter(Spinner s,String[] a){ArrayAdapter<String> x=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,a);x.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(x);}
 private void fill(Spinner s,ArrayList<AudioDeviceInfo> list,int flags,int id){list.clear();ArrayList<String> names=new ArrayList<>();int select=0;for(AudioDeviceInfo d:manager.getDevices(flags))if(usb(d)){if(d.getId()==id)select=list.size();list.add(d);names.add(d.getProductName()+" #"+d.getId());}if(names.isEmpty())names.add("Aucun appareil USB");adapter(s,names.toArray(new String[0]));s.setSelection(select);}
 private void refresh(){fill(input,ins,AudioManager.GET_DEVICES_INPUTS,MonitorService.inputId);fill(output,outs,AudioManager.GET_DEVICES_OUTPUTS,MonitorService.outputId);}
 private void applyTune(){if(updating)return;MonitorService.tune=tune.isChecked();MonitorService.key=key.getSelectedItemPosition();MonitorService.scale=scale.getSelectedItemPosition();MonitorService.amount=amount.getProgress();MonitorService.speed=speed.getProgress();MonitorService.humanize=humanize.getProgress();MonitorService.flex=flex.getProgress();MonitorService.vibrato=vibrato.getProgress();MonitorService.classic=classic.isChecked();MonitorService.comp=comp.getProgress();MonitorService.space=space.getProgress();MonitorService.echo=echo.getProgress();MonitorService.tone=tone.getProgress()-100;MonitorService.gain=gain.getProgress();MonitorService.applySettings();if(values!=null)values.setText("Correction "+MonitorService.amount+"% · Retune "+MonitorService.speed+" ms · Humanize "+MonitorService.humanize+"% · Comp "+MonitorService.comp+"% · Space "+MonitorService.space+"% · Echo "+MonitorService.echo+"%");}
 private void updateStatus(){boolean b=busy();input.setEnabled(!b);output.setEnabled(!b);channel.setEnabled(!b);buffer.setEnabled(!b);mix.setEnabled(!b);start.setEnabled(!b);status.setText(MonitorService.status);stats.setText(MonitorService.running?MonitorService.nativeStats():"");}
 private SeekBar knob(LinearLayout l,String label,int max,int value){TextView t=new TextView(this);t.setText(label);l.addView(t);SeekBar s=new SeekBar(this);s.setMax(max);s.setProgress(value);s.setProgressTintList(ColorStateList.valueOf(0xffa78bfa));s.setThumbTintList(ColorStateList.valueOf(0xffc4b5fd));l.addView(s);return s;}
 private void section(LinearLayout l,String name){TextView t=new TextView(this);t.setText(name);t.setTextSize(13);t.setTextColor(0xffc4b5fd);t.setPadding(0,20,0,8);l.addView(t);}
 private void preset(int[] p){updating=true;amount.setProgress(p[0]);speed.setProgress(p[1]);humanize.setProgress(p[2]);flex.setProgress(p[3]);vibrato.setProgress(p[4]);classic.setChecked(p[5]!=0);comp.setProgress(p[6]);space.setProgress(p[7]);echo.setProgress(p[8]);tone.setProgress(p[9]+100);tune.setChecked(true);updating=false;applyTune();}
 @Override public void onCreate(Bundle b){super.onCreate(b);manager=(AudioManager)getSystemService(AUDIO_SERVICE);updating=true;
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);int pad=(int)(20*getResources().getDisplayMetrics().density);l.setPadding(pad,pad,pad,pad);l.setBackgroundColor(0xff101019);sc.addView(l);setContentView(sc);
  TextView title=new TextView(this);title.setText("AUTOTUNE MOBILE · A6");title.setTextSize(28);title.setTextColor(0xffe9e2ff);l.addView(title);
  TextView help=new TextView(this);help.setText("Casque a faible volume. Couper le retour direct de la carte. Le service reste actif en arriere-plan; arreter via la notification.");l.addView(help);
  section(l,"01  /  AUDIO USB · LIVE");
  input=spinner(l,"Entree USB");output=spinner(l,"Sortie USB");channel=spinner(l,"Canal micro","1","2");channel.setSelection(MonitorService.channel);buffer=spinner(l,"Buffer sortie (bursts)","1","2","3","4","5","6","7","8");buffer.setSelection(MonitorService.bursts-1);
  mix=new Switch(this);mix.setText("Mode partage (YouTube / autres apps)");mix.setChecked(MonitorService.mix);l.addView(mix);
  Button refresh=new Button(this);refresh.setText("Detecter la carte USB");l.addView(refresh);refresh.setOnClickListener(v->{if(!busy())refresh();});
  gain=knob(l,"Gain monitoring (0-100 %)",100,MonitorService.gain);
  section(l,"02  /  PITCH CORRECTION");
  tune=new Switch(this);tune.setText("Activer la correction Skatotune");tune.setChecked(MonitorService.tune);l.addView(tune);
  key=spinner(l,"Tonalite (si connue)","C","C#","D","D#","E","F","F#","G","G#","A","A#","B");key.setSelection(MonitorService.key);
  scale=spinner(l,"Gamme","Chromatique (note proche)","Majeure","Mineure naturelle");scale.setSelection(MonitorService.scale);
  analyzeButton=new Button(this);analyzeButton.setText("Auto-Key : choisir une instrumentale");l.addView(analyzeButton);
  keyResult=new TextView(this);keyResult.setText("Importer une instru MP3, WAV, M4A ou autre audio compatible. La tonalite reste manuelle tant que tu ne confirmes pas.");l.addView(keyResult);
  applyKey=new Button(this);applyKey.setText("Appliquer la tonalite proposee");applyKey.setEnabled(false);l.addView(applyKey);
  analyzeButton.setOnClickListener(v->{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,20);});
  applyKey.setOnClickListener(v->{if(detectedKey!=null){key.setSelection(detectedKey.key);scale.setSelection(detectedKey.mode);applyTune();}});
  section(l,"03  /  PRESETS VOCALS");
  String[] labels={"Natural (sans effets)","Melodic (sans effets)","Hard Tune (sans effets)","PNL inspire — Atmosphere","Jul inspire — Bright melodic","Damso inspire — Dark close","Ninho inspire — Melodic clean","SCH inspire — Dark space","Travis Scott inspire — Wide echo","The Weeknd inspire — Smooth pop"};
  int[][] settings={{85,35,35,10,100,0,0,0,0,0},{100,12,10,0,65,0,0,0,0,0},{100,0,0,0,0,1,0,0,0,0},{100,8,12,0,45,0,50,70,55,-10},{100,3,5,0,20,1,65,25,15,55},{90,22,25,10,85,0,45,18,12,-35},{100,8,12,0,45,0,55,30,30,20},{90,16,20,5,75,0,55,40,25,-40},{100,5,8,0,25,1,65,65,70,15},{90,24,30,10,90,0,55,40,20,35}};
  Spinner style=spinner(l,"Choisir une couleur vocale (inspiration, pas reproduction exacte)",labels);
  Button use=new Button(this);use.setText("Appliquer le preset");l.addView(use);use.setOnClickListener(v->preset(settings[style.getSelectedItemPosition()]));
  values=new TextView(this);values.setTextColor(0xffc4b5fd);l.addView(values);
  amount=knob(l,"Correction 0–100 %",100,MonitorService.amount);
  speed=knob(l,"Retune 0–200 ms (pas la latence)",200,MonitorService.speed);
  humanize=knob(l,"Humanize",100,MonitorService.humanize);
  flex=knob(l,"Flex-Tune",100,MonitorService.flex);
  vibrato=knob(l,"Vibrato preserve",100,MonitorService.vibrato);
  classic=new Switch(this);classic.setText("Classic (effet marque) / OFF = Natural PSOLA");classic.setChecked(MonitorService.classic);l.addView(classic);
  section(l,"04  /  EFFETS · MIX VOCAL");
  comp=knob(l,"Compression (0 = OFF)",100,MonitorService.comp);
  space=knob(l,"Ambiance stereo (0 = OFF)",100,MonitorService.space);
  echo=knob(l,"Delay stereo (0 = OFF)",100,MonitorService.echo);
  tone=knob(l,"Couleur EQ (gauche sombre / centre neutre / droite brillante)",200,MonitorService.tone+100);
  Button dry=new Button(this);dry.setText("Couper tous les effets (garder correction)");l.addView(dry);dry.setOnClickListener(v->{updating=true;comp.setProgress(0);space.setProgress(0);echo.setProgress(0);tone.setProgress(100);updating=false;applyTune();});
  tune.setOnCheckedChangeListener((v,on)->applyTune());
  AdapterView.OnItemSelectedListener listen=new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){applyTune();}public void onNothingSelected(AdapterView<?> p){}};
  key.setOnItemSelectedListener(listen);scale.setOnItemSelectedListener(listen);
  SeekBar.OnSeekBarChangeListener knobs=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){applyTune();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};
  amount.setOnSeekBarChangeListener(knobs);speed.setOnSeekBarChangeListener(knobs);gain.setOnSeekBarChangeListener(knobs);humanize.setOnSeekBarChangeListener(knobs);flex.setOnSeekBarChangeListener(knobs);vibrato.setOnSeekBarChangeListener(knobs);comp.setOnSeekBarChangeListener(knobs);space.setOnSeekBarChangeListener(knobs);echo.setOnSeekBarChangeListener(knobs);tone.setOnSeekBarChangeListener(knobs);classic.setOnCheckedChangeListener((v,on)->applyTune());
  start=new Button(this);start.setText("Demarrer monitoring");l.addView(start);start.setOnClickListener(v->start());
  Button stop=new Button(this);stop.setText("Arreter");l.addView(stop);stop.setOnClickListener(v->{MonitorService.status="Monitoring arrete";stopService(new Intent(this,MonitorService.class));updateStatus();});
  status=new TextView(this);l.addView(status);stats=new TextView(this);stats.setTextIsSelectable(true);l.addView(stats);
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
 @Override protected void onDestroy(){h.removeCallbacks(tick);manager.unregisterAudioDeviceCallback(devices);analysis.shutdownNow();super.onDestroy();}
}
