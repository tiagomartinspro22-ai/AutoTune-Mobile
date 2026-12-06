package com.autotunemobile.app;
import android.content.Context;
import android.widget.*;
/** Embeddable independent studio panel; host owns audio and implements listener.
 * No BandLab private classes or resources are used. */
public final class HostVocalPanel extends LinearLayout {
 public interface Listener {void onConfig(float[] parameters);}
 private final Listener listener;
 private int preset=0,key=0,scale=0;
 private final PitchScope scope;
 private final TextView label;
 private final SeekBar amount,retune;
 private boolean updating=false;
 public HostVocalPanel(Context c,Listener l){
  super(c);listener=l;setOrientation(VERTICAL);setBackgroundColor(StudioUi.BG);int pad=StudioUi.dp(c,12);setPadding(pad,pad,pad,pad);
  addView(StudioUi.label(c,"AUTOTUNE  /  STUDIO",24,StudioUi.FG));
  scope=new PitchScope(c);addView(scope,new LayoutParams(-1,StudioUi.dp(c,230)));
  label=StudioUi.label(c,VocalPresets.NAMES[0],17,StudioUi.ACC);addView(label);
  Spinner styles=new Spinner(c);styles.setAdapter(new ArrayAdapter<String>(c,android.R.layout.simple_spinner_dropdown_item,VocalPresets.NAMES));addView(styles);
  Spinner keys=new Spinner(c);keys.setAdapter(new ArrayAdapter<String>(c,android.R.layout.simple_spinner_dropdown_item,new String[]{"C","C#","D","D#","E","F","F#","G","G#","A","A#","B"}));addView(keys);
  Spinner scales=new Spinner(c);scales.setAdapter(new ArrayAdapter<String>(c,android.R.layout.simple_spinner_dropdown_item,new String[]{"Chromatique","Majeure","Mineure"}));addView(scales);
  addView(StudioUi.label(c,"Correction",13,StudioUi.FG));amount=new SeekBar(c);amount.setMax(100);amount.setProgress(85);addView(amount);
  addView(StudioUi.label(c,"Retune (ms)",13,StudioUi.FG));retune=new SeekBar(c);retune.setMax(200);retune.setProgress(35);addView(retune);
  AdapterView.OnItemSelectedListener select=new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> v){}public void onItemSelected(AdapterView<?> v,android.view.View item,int pos,long id){
   if(v==styles){preset=pos;updating=true;amount.setProgress(VocalPresets.VALUES[pos][0]);retune.setProgress(VocalPresets.VALUES[pos][1]);updating=false;label.setText(VocalPresets.NAMES[pos]);}
   else if(v==keys)key=pos;else scale=pos;publish();
  }};
  styles.setOnItemSelectedListener(select);keys.setOnItemSelectedListener(select);scales.setOnItemSelectedListener(select);
  SeekBar.OnSeekBarChangeListener change=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean fromUser){publish();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};
  amount.setOnSeekBarChangeListener(change);retune.setOnSeekBarChangeListener(change);
 }
 private void publish(){if(updating||listener==null)return;float[] p=PcmProcessor.preset(preset,key,scale);p[4]=amount.getProgress()/100f;p[5]=retune.getProgress();listener.onConfig(p);}
 public void showTelemetry(float[] meter){scope.update(meter,key,scale);}
}
