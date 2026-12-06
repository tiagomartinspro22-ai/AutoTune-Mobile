package com.autotunemobile.app;
import android.Manifest;
import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioDeviceCallback;
import android.media.AudioManager;
import android.widget.*;
import android.view.View;
import java.util.ArrayList;

public class MainActivity extends Activity {
 static {System.loadLibrary("vocal");}
 private native String nativeStart(int input,int output,int channel,int bursts);
 private native void nativeStop();
 private native void nativeGain(float gain);
 private native String nativeStats();
 private AudioManager manager;
 private Spinner input,output,channel,buffer;
 private TextView status,stats;
 private SeekBar gain,amount,speed;
 private Spinner key,scale;
 private Switch tune;
 private native void nativeTune(boolean on,int key,int mode,float amount,float speed);
 private void applyTune(){nativeTune(tune.isChecked(),key.getSelectedItemPosition(),scale.getSelectedItemPosition(),amount.getProgress()/100f,speed.getProgress()+10f);}
 private boolean running;
 private final Handler h=new Handler();
 private final ArrayList<AudioDeviceInfo> ins=new ArrayList<>(),outs=new ArrayList<>();
 private final Runnable tick=new Runnable(){public void run(){if(running) stats.setText(nativeStats());h.postDelayed(this,500);}};
 private final AudioDeviceCallback devices=new AudioDeviceCallback(){
  @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d){if(!running) refresh();}
  @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d){if(running){stop();status.setText("Route modifiee : redemarrer manuellement");}refresh();}
 };
 private boolean usb(AudioDeviceInfo d){int t=d.getType();return t==AudioDeviceInfo.TYPE_USB_DEVICE||t==AudioDeviceInfo.TYPE_USB_HEADSET||t==AudioDeviceInfo.TYPE_USB_ACCESSORY;}
 private Spinner spinner(LinearLayout l,String label,String... values){TextView t=new TextView(this);t.setText(label);l.addView(t);Spinner s=new Spinner(this);l.addView(s);adapter(s,values);return s;}
 private void adapter(Spinner s,String[] a){ArrayAdapter<String> x=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,a);x.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(x);}
 private void fill(Spinner s,ArrayList<AudioDeviceInfo> list,int flags){list.clear();ArrayList<String> names=new ArrayList<>();for(AudioDeviceInfo d:manager.getDevices(flags))if(usb(d)){list.add(d);names.add(d.getProductName()+" #"+d.getId());}if(names.isEmpty())names.add("Aucun appareil USB");adapter(s,names.toArray(new String[0]));}
 private void refresh(){fill(input,ins,AudioManager.GET_DEVICES_INPUTS);fill(output,outs,AudioManager.GET_DEVICES_OUTPUTS);}
 private void stop(){nativeStop();running=false;input.setEnabled(true);output.setEnabled(true);channel.setEnabled(true);buffer.setEnabled(true);status.setText("Monitoring arrete");stats.setText("");}
 @Override public void onCreate(Bundle b){super.onCreate(b);manager=(AudioManager)getSystemService(AUDIO_SERVICE);
  ScrollView sc=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);int pad=(int)(20*getResources().getDisplayMetrics().density);l.setPadding(pad,pad,pad,pad);sc.addView(l);setContentView(sc);
  TextView title=new TextView(this);title.setText("AutoTune Mobile | Alpha 2 preview");title.setTextSize(25);l.addView(title);
  TextView help=new TextView(this);help.setText("Test USB uniquement. Casque a faible volume. Correction experimentale facultative. Couper le monitoring direct de la carte pour tester le logiciel.");l.addView(help);
  input=spinner(l,"Entree USB");output=spinner(l,"Sortie USB");channel=spinner(l,"Canal micro","1","2");buffer=spinner(l,"Buffer sortie (bursts)","1","2","3","4","5","6","7","8");buffer.setSelection(1);
  Button refresh=new Button(this);refresh.setText("Detecter la carte USB");l.addView(refresh);refresh.setOnClickListener(v->{if(!running)refresh();});
  TextView gl=new TextView(this);gl.setText("Gain monitoring (25 % initial)");l.addView(gl);gain=new SeekBar(this);gain.setMax(100);gain.setProgress(25);l.addView(gain);gain.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){nativeGain(p/100f);}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
  tune=new Switch(this);tune.setText("Auto-Tune experimental (OFF par defaut)");l.addView(tune);
  key=spinner(l,"Tonalite (si connue)","C","C#","D","D#","E","F","F#","G","G#","A","A#","B");
  scale=spinner(l,"Gamme","Chromatique (automatique note proche)","Majeure","Mineure naturelle");
  TextView al=new TextView(this);al.setText("Intensite correction 0-100 %");l.addView(al);amount=new SeekBar(this);amount.setMax(100);amount.setProgress(65);l.addView(amount);
  TextView sl=new TextView(this);sl.setText("Lissage 10-200 ms (65 ms initial; pas la latence)");l.addView(sl);speed=new SeekBar(this);speed.setMax(190);speed.setProgress(55);l.addView(speed);
  TextView cl=new TextView(this);cl.setText("Compression : OFF");l.addView(cl);
  tune.setOnCheckedChangeListener((v,on)->applyTune());
  android.widget.AdapterView.OnItemSelectedListener listen=new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){applyTune();}public void onNothingSelected(android.widget.AdapterView<?> p){}};
  key.setOnItemSelectedListener(listen);scale.setOnItemSelectedListener(listen);
  SeekBar.OnSeekBarChangeListener knobs=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){applyTune();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};
  amount.setOnSeekBarChangeListener(knobs);speed.setOnSeekBarChangeListener(knobs);
  Button start=new Button(this);start.setText("Demarrer monitoring");l.addView(start);start.setOnClickListener(v->start());
  Button stop=new Button(this);stop.setText("Arreter");l.addView(stop);stop.setOnClickListener(v->stop());
  status=new TextView(this);l.addView(status);stats=new TextView(this);stats.setTextIsSelectable(true);l.addView(stats);
  refresh();manager.registerAudioDeviceCallback(devices,h);h.post(tick);
 }
 private void start(){if(running)return;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);status.setText("Autoriser puis appuyer sur Demarrer");return;}
 if(ins.isEmpty()||outs.isEmpty()){status.setText("Brancher une carte son USB avec entree et sortie");return;}
 gain.setProgress(25);applyTune();
 String result=nativeStart(ins.get(input.getSelectedItemPosition()).getId(),outs.get(output.getSelectedItemPosition()).getId(),channel.getSelectedItemPosition(),buffer.getSelectedItemPosition()+1);
 running=result.equals("OK");status.setText(running?"Monitoring actif — casque uniquement":result);
 if(running){input.setEnabled(false);output.setEnabled(false);channel.setEnabled(false);buffer.setEnabled(false);}
 }
 @Override protected void onPause(){super.onPause();if(running)stop();}
 @Override protected void onDestroy(){h.removeCallbacks(tick);manager.unregisterAudioDeviceCallback(devices);nativeStop();super.onDestroy();}
}
