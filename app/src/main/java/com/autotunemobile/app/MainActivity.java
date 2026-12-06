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
import java.util.ArrayList;

public class MainActivity extends Activity {
 private AudioManager manager;
 private Spinner input,output,channel,buffer,key,scale;
 private Switch tune,mix;
 private TextView status,stats;
 private SeekBar gain,amount,speed;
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
 private void applyTune(){if(updating)return;MonitorService.tune=tune.isChecked();MonitorService.key=key.getSelectedItemPosition();MonitorService.scale=scale.getSelectedItemPosition();MonitorService.amount=amount.getProgress();MonitorService.speed=speed.getProgress()+10;MonitorService.gain=gain.getProgress();MonitorService.applySettings();}
 private void updateStatus(){boolean b=busy();input.setEnabled(!b);output.setEnabled(!b);channel.setEnabled(!b);buffer.setEnabled(!b);mix.setEnabled(!b);start.setEnabled(!b);status.setText(MonitorService.status);stats.setText(MonitorService.running?MonitorService.nativeStats():"");}
 private SeekBar knob(LinearLayout l,String label,int max,int value){TextView t=new TextView(this);t.setText(label);l.addView(t);SeekBar s=new SeekBar(this);s.setMax(max);s.setProgress(value);l.addView(s);return s;}
 @Override public void onCreate(Bundle b){super.onCreate(b);manager=(AudioManager)getSystemService(AUDIO_SERVICE);updating=true;
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);int pad=(int)(20*getResources().getDisplayMetrics().density);l.setPadding(pad,pad,pad,pad);sc.addView(l);setContentView(sc);
  TextView title=new TextView(this);title.setText("AutoTune Mobile | Alpha 4");title.setTextSize(25);l.addView(title);
  TextView help=new TextView(this);help.setText("Casque a faible volume. Couper le retour direct de la carte. Le service reste actif en arriere-plan; arreter via la notification.");l.addView(help);
  input=spinner(l,"Entree USB");output=spinner(l,"Sortie USB");channel=spinner(l,"Canal micro","1","2");channel.setSelection(MonitorService.channel);buffer=spinner(l,"Buffer sortie (bursts)","1","2","3","4","5","6","7","8");buffer.setSelection(MonitorService.bursts-1);
  mix=new Switch(this);mix.setText("Mode partage (YouTube / autres apps)");mix.setChecked(MonitorService.mix);l.addView(mix);
  Button refresh=new Button(this);refresh.setText("Detecter la carte USB");l.addView(refresh);refresh.setOnClickListener(v->{if(!busy())refresh();});
  gain=knob(l,"Gain monitoring (0-100 %)",100,MonitorService.gain);
  tune=new Switch(this);tune.setText("Correction vocale naturelle (experimental)");tune.setChecked(MonitorService.tune);l.addView(tune);
  key=spinner(l,"Tonalite (si connue)","C","C#","D","D#","E","F","F#","G","G#","A","A#","B");key.setSelection(MonitorService.key);
  scale=spinner(l,"Gamme","Chromatique (note proche)","Majeure","Mineure naturelle");scale.setSelection(MonitorService.scale);
  analyzeButton=new Button(this);analyzeButton.setText("Auto-Key : choisir une instrumentale");l.addView(analyzeButton);
  keyResult=new TextView(this);keyResult.setText("Importer une instru MP3, WAV, M4A ou autre audio compatible. La tonalite reste manuelle tant que tu ne confirmes pas.");l.addView(keyResult);
  applyKey=new Button(this);applyKey.setText("Appliquer la tonalite proposee");applyKey.setEnabled(false);l.addView(applyKey);
  analyzeButton.setOnClickListener(v->{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,20);});
  applyKey.setOnClickListener(v->{if(detectedKey!=null){key.setSelection(detectedKey.key);scale.setSelection(detectedKey.mode);applyTune();}});
  amount=knob(l,"Intensite correction 0-100 %",100,MonitorService.amount);
  speed=knob(l,"Lissage 10-200 ms (65 ms initial; pas la latence)",190,MonitorService.speed-10);
  TextView cl=new TextView(this);cl.setText("Compression : OFF");l.addView(cl);
  tune.setOnCheckedChangeListener((v,on)->applyTune());
  AdapterView.OnItemSelectedListener listen=new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){applyTune();}public void onNothingSelected(AdapterView<?> p){}};
  key.setOnItemSelectedListener(listen);scale.setOnItemSelectedListener(listen);
  SeekBar.OnSeekBarChangeListener knobs=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){applyTune();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};
  amount.setOnSeekBarChangeListener(knobs);speed.setOnSeekBarChangeListener(knobs);gain.setOnSeekBarChangeListener(knobs);
  start=new Button(this);start.setText("Demarrer monitoring");l.addView(start);start.setOnClickListener(v->start());
  Button stop=new Button(this);stop.setText("Arreter");l.addView(stop);stop.setOnClickListener(v->{MonitorService.status="Monitoring arrete";stopService(new Intent(this,MonitorService.class));updateStatus();});
  status=new TextView(this);l.addView(status);stats=new TextView(this);stats.setTextIsSelectable(true);l.addView(stats);
  refresh();manager.registerAudioDeviceCallback(devices,h);updating=false;updateStatus();
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!busy())requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},2);
 }
 private void start(){if(busy())return;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);return;}
  if(ins.isEmpty()||outs.isEmpty()){MonitorService.status="Brancher une carte son USB";updateStatus();return;}
  gain.setProgress(25);applyTune();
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
