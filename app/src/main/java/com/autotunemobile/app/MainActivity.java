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
 private Spinner input,output,channel,buffer,key,scale,qualityMode,latencyMode,voiceRange,usbPair;
 private Switch usbMulti;private Button usbArm,usbMute;
 private SeekBar formant,transition,tracking;
 private Switch linkedTransition;
 private Switch tune,mix;
 private TextView status,stats;
 private SeekBar gain,amount,speed,humanize,flex,vibrato,comp,space,echo,tone,bpm,duck,warmth;
 private Switch tempoSync;
 private PitchScope scope;
 private Button[] presetCards;
 private TextView presetTitle;
 private LinearLayout customPresetList;
 private StudioUi.PresetTile[] fxCards,artistCards;
 private TextView fxTitle,artistTitle;
 private int selectedFx=-1,selectedArtist=-1;
 private String customPresetName;
 private static final String PRESET_PREFS="vocal_codes_v1";
 private static final int MAX_CUSTOM_PRESETS=64;
 private int tickCount=0;
 private ProjectPanel projectsPanel;
 private final LinearLayout[] pages=new LinearLayout[10];
 private final ScrollView[] pageScroll=new ScrollView[10];
 private final Button[] navButtons=new Button[10];
 private LinearLayout drawer;
 private FrameLayout drawerBody;
 private TextView drawerTitle,drawerContext,projectHeading;
 private Button drawerSize;
 private boolean drawerExpanded=false;
 private FrameLayout studioContent;
 private int drawerMotion=0;
 private int lastDrawer=1;
 private TextView pageTitle,liveBadge;
 private Button recordShortcut;
 private StudioUi.TransportButton playTransport;
 private int currentPage=0;
 private boolean awaitingRecord=false,homeVisible=true;
 private TextView virtualStatusView;
 private boolean virtualRequested=false;
 private LinearLayout home,studioShell,homeList;
 private long recordDeadline;
 private static final long REC_TIMEOUT=10000;
 private java.util.Map<String,Integer> undoMix;
 private static final int PATCH_IMPORT=61,PATCH_EXPORT=62;
 private final java.util.IdentityHashMap<SeekBar,TextView> readouts=new java.util.IdentityHashMap<>();
 private final java.util.IdentityHashMap<SeekBar,String> units=new java.util.IdentityHashMap<>();
 private Switch classic;
 private TextView values;
 private Button start,analyzeButton,applyKey;
 private TextView keyResult;
 private KeyEstimator.Result detectedKey;
 private final ExecutorService analysis=Executors.newSingleThreadExecutor();
 private final Handler h=new Handler(Looper.getMainLooper());
 private final ArrayList<AudioDeviceInfo> ins=new ArrayList<>(),outs=new ArrayList<>();
 private boolean updating=false,usbWasBusy=false;
 private final Runnable usbRescan=()->{if(!isDestroyed()&&!busy()&&input!=null&&output!=null)refresh();};
 private void scheduleUsbRescan(){h.removeCallbacks(usbRescan);h.postDelayed(usbRescan,350);}
 private boolean busy(){return MonitorService.running||MonitorService.starting;}
 private final Runnable tick=new Runnable(){public void run(){boolean b=busy();if(usbWasBusy&&!b)scheduleUsbRescan();usbWasBusy=b;updateStatus();h.postDelayed(this,80);}};
 private final AudioDeviceCallback devices=new AudioDeviceCallback(){
  @Override public void onAudioDevicesAdded(AudioDeviceInfo[] d){if(!busy())refresh();scheduleUsbRescan();}
  @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] d){if(!busy())refresh();scheduleUsbRescan();}
 };
 private boolean usb(AudioDeviceInfo d){int t=d.getType();return t==AudioDeviceInfo.TYPE_USB_DEVICE||t==AudioDeviceInfo.TYPE_USB_HEADSET||t==AudioDeviceInfo.TYPE_USB_ACCESSORY;}
 private Spinner spinner(LinearLayout l,String label,String... values){TextView t=StudioUi.label(this,label,12,StudioUi.MUTED);l.addView(t);Spinner s=new Spinner(this);l.addView(s);adapter(s,values);return s;}
 private void adapter(Spinner s,String[] a){ArrayAdapter<String> x=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,a);x.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(x);}
 private void fill(Spinner s,ArrayList<AudioDeviceInfo> list,int flags,int id){list.clear();ArrayList<String> names=new ArrayList<>();int select=0;for(AudioDeviceInfo d:manager.getDevices(flags))if(usb(d)){if(d.getId()==id)select=list.size();list.add(d);names.add(d.getProductName()+" #"+d.getId());}if(names.isEmpty())names.add("Aucun appareil USB");adapter(s,names.toArray(new String[0]));s.setSelection(select);}
 private int selectedUsb(Spinner spinner,ArrayList<AudioDeviceInfo> list,int fallback){int i=spinner.getSelectedItemPosition();return i>=0&&i<list.size()?list.get(i).getId():fallback;}
 private void refresh(){int inId=selectedUsb(input,ins,MonitorService.inputId),outId=selectedUsb(output,outs,MonitorService.outputId);fill(input,ins,AudioManager.GET_DEVICES_INPUTS,inId);fill(output,outs,AudioManager.GET_DEVICES_OUTPUTS,outId);}
 private void applyTune(){if(updating||warmth==null||tracking==null)return;MonitorService.quality=qualityMode.getSelectedItemPosition();MonitorService.latency=latencyMode.getSelectedItemPosition();MonitorService.range=voiceRange.getSelectedItemPosition();MonitorService.formant=formant.getProgress()-30;MonitorService.transition=transition.getProgress();MonitorService.tracking=tracking.getProgress();MonitorService.linkedTransition=linkedTransition.isChecked();MonitorService.tune=tune.isChecked();MonitorService.key=key.getSelectedItemPosition();MonitorService.scale=scale.getSelectedItemPosition();MonitorService.amount=amount.getProgress();MonitorService.speed=speed.getProgress();MonitorService.humanize=humanize.getProgress();MonitorService.flex=flex.getProgress();MonitorService.vibrato=vibrato.getProgress();MonitorService.classic=classic.isChecked();MonitorService.comp=comp.getProgress();MonitorService.space=space.getProgress();MonitorService.echo=echo.getProgress();MonitorService.tone=tone.getProgress()-100;MonitorService.gain=gain.getProgress();MonitorService.bpm=bpm.getProgress()+50;MonitorService.tempoSync=tempoSync.isChecked();MonitorService.duck=duck.getProgress();MonitorService.warmth=warmth.getProgress();MonitorService.applySettings();if(values!=null)values.setText("Correction "+MonitorService.amount+"% · Retune "+MonitorService.speed+" ms · Humanize "+MonitorService.humanize+"% · Comp "+MonitorService.comp+"% · Space "+MonitorService.space+"% · Echo "+MonitorService.echo+"% · "+(MonitorService.tempoSync?MonitorService.bpm+" BPM":"Free delay"));}
 private void updateStatus(){if(virtualStatusView!=null)virtualStatusView.setText(MonitorService.virtualMode?MonitorService.virtualStatus:"Micro virtuel inactif");if(projectsPanel!=null)projectsPanel.update();if(awaitingRecord){if(MonitorService.running){awaitingRecord=false;projectsPanel.recordShortcut();}else if((checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED&&!MonitorService.starting)||android.os.SystemClock.elapsedRealtime()>recordDeadline){awaitingRecord=false;Toast.makeText(this,MonitorService.status,Toast.LENGTH_LONG).show();}}boolean b=busy();input.setEnabled(!b);output.setEnabled(!b);channel.setEnabled(!b);buffer.setEnabled(!b);if(usbMulti!=null){usbMulti.setEnabled(!b);usbPair.setEnabled(!b&&usbMulti.isChecked());usbArm.setEnabled(MonitorService.running&&MonitorService.multiMode&&!MonitorService.nativeMultiArmed());usbMute.setEnabled(MonitorService.running&&MonitorService.multiMode);}mix.setEnabled(!b);start.setEnabled(!MonitorService.starting);start.setText(MonitorService.running?"Casque ✓":"Casque");latencyMode.setEnabled(!b);voiceRange.setEnabled(!b);status.setText(MonitorService.status);if(liveBadge!=null){boolean rec=MonitorService.nativeRecording();liveBadge.setText(rec?"● REC":MonitorService.running?"● LIVE":MonitorService.starting?"CONNEXION":"● OFFLINE");liveBadge.setTextColor(rec?0xffff849b:MonitorService.running?0xff77e8c1:StudioUi.MUTED);StudioUi.recordState(recordShortcut,rec,awaitingRecord);if(playTransport!=null)playTransport.glyph(projectsPanel.isPlaying()?14:11);recordShortcut.setEnabled(!awaitingRecord&&projectsPanel.hasProject());}if(++tickCount%6==0)stats.setText(MonitorService.running?MonitorService.nativeStats():"");if(scope!=null)scope.update(MonitorService.running?MonitorService.nativeMeter():null,MonitorService.key,MonitorService.scale);}
 private String formatted(SeekBar s){String u=units.get(s);int p=s.getProgress();if("formant".equals(u))return String.format(Locale.FRANCE,"%+.1f st",(p-30)/10f);if("tone".equals(u))return String.format(Locale.FRANCE,"%+d",p-100);if("BPM".equals(u))return (p+50)+" BPM";return p+("ms".equals(u)?" ms":" %");}
 private SeekBar knob(LinearLayout l,String label,int max,int value){
  LinearLayout row=StudioUi.row(this);row.setGravity(android.view.Gravity.CENTER_VERTICAL);l.addView(row);
  TextView t=StudioUi.label(this,label,13,StudioUi.FG);row.addView(t,new LinearLayout.LayoutParams(0,-2,1));
  TextView number=StudioUi.label(this,"",13,StudioUi.ACC);number.setTypeface(android.graphics.Typeface.MONOSPACE,android.graphics.Typeface.BOLD);row.addView(number);
  SeekBar s=new SeekBar(this);s.setMax(max);s.setProgress(value);s.setContentDescription(label);s.setProgressTintList(ColorStateList.valueOf(StudioUi.ACC));s.setThumbTintList(ColorStateList.valueOf(0xffe4d7ff));
  s.setMinimumHeight(StudioUi.dp(this,44));l.addView(s);
  String unit=label.startsWith("Formants")?"formant":label.startsWith("EQ")?"tone":label.startsWith("Tempo")?"BPM":max==200?"ms":"%";
  units.put(s,unit);readouts.put(s,number);number.setText(formatted(s));return s;
 }
 private void updateReadout(SeekBar s){TextView t=readouts.get(s);if(t!=null)t.setText(formatted(s));}
 private boolean motionEnabled(){return android.os.Build.VERSION.SDK_INT<26||android.animation.ValueAnimator.areAnimatorsEnabled();}
 private void resizeDrawer(){
  if(drawerBody==null||studioContent==null||drawer.getVisibility()!=View.VISIBLE)return;
  int h=studioContent.getHeight();if(h<=0)h=Math.max(StudioUi.dp(this,150),getResources().getDisplayMetrics().heightPixels-StudioUi.dp(this,160));
  int available=Math.max(1,h-StudioUi.dp(this,62));
  int wanted=(int)(h*(drawerExpanded?.77f:.49f));
  int target=Math.max(1,Math.min(wanted,available));
  android.view.ViewGroup.LayoutParams lp=drawerBody.getLayoutParams();if(lp.height!=target){lp.height=target;drawerBody.setLayoutParams(lp);}
  drawerSize.setText(drawerExpanded?"⌄":"⌃");
 }
 private void showPage(int index){
  int previous=currentPage;currentPage=Math.max(0,Math.min(pages.length-1,index));
  final int token=++drawerMotion;
  String[] titles={"Studio","AutoTune · MAX","FX · Presets","Interface audio","Ingénieur du son","Perfect Voice","FX Pro","Réglages et outils","Mixeur","Ajouter une piste"};
  pageScroll[0].setVisibility(View.VISIBLE);
  for(int i=1;i<pages.length;i++){if(navButtons[i]!=null)StudioUi.styleNav(navButtons[i],i==currentPage);pageScroll[i].animate().cancel();pageScroll[i].setAlpha(1f);}
  drawer.animate().cancel();
  boolean animate=motionEnabled()&&studioContent!=null&&studioContent.getHeight()>0;
  if(currentPage==0){
   if(drawer.getVisibility()==View.VISIBLE&&animate){
    drawer.animate().translationY(Math.max(drawer.getHeight(),StudioUi.dp(this,100))).alpha(.65f).setDuration(180).setInterpolator(new android.view.animation.AccelerateInterpolator()).withEndAction(()->{
     if(token==drawerMotion&&currentPage==0){drawer.setVisibility(View.GONE);drawer.setTranslationY(0);drawer.setAlpha(1f);for(int i=1;i<pages.length;i++)pageScroll[i].setVisibility(View.GONE);}
    }).start();
   }else{drawer.setVisibility(View.GONE);drawer.setTranslationY(0);drawer.setAlpha(1f);for(int i=1;i<pages.length;i++)pageScroll[i].setVisibility(View.GONE);}
  }else{
   boolean opening=previous==0||drawer.getVisibility()!=View.VISIBLE;
   for(int i=1;i<pages.length;i++)pageScroll[i].setVisibility(i==currentPage?View.VISIBLE:View.GONE);
   drawerTitle.setText(titles[currentPage]);
   drawerContext.setText(currentPage==1||currentPage==2||currentPage==5||currentPage==6?"Chaîne du micro en direct · réglages globaux":currentPage==4?"Traitement de la prise sélectionnée / échange ChatGPT":currentPage==7?"Options avancées et export":currentPage==8?"Volume par piste":currentPage==9?"Instrumentale ou voix":"Monitoring USB");
   drawer.setVisibility(View.VISIBLE);lastDrawer=currentPage;resizeDrawer();
   if(opening&&animate){
    float distance=drawerBody.getLayoutParams().height+StudioUi.dp(this,66);
    drawer.setTranslationY(distance);drawer.setAlpha(.85f);
    drawer.animate().translationY(0).alpha(1f).setDuration(230).setInterpolator(new android.view.animation.DecelerateInterpolator(1.7f)).start();
   }else{
    drawer.setTranslationY(0);drawer.setAlpha(1f);
    if(animate&&previous!=currentPage){ScrollView sc=pageScroll[currentPage];sc.setAlpha(.55f);sc.animate().alpha(1f).setDuration(150).start();}
   }
  }
  String project=projectsPanel==null?"":projectsPanel.projectId().replaceFirst("_[0-9]+$","");
  pageTitle.setText(project.isEmpty()?"hiji · Studio":project);
 }
 private void toggleDrawer(int index){showPage(currentPage==index?0:index);}
 private void buildEasyFx(LinearLayout l){
  LinearLayout panel=StudioUi.panel(this);l.addView(panel);LinearLayout header=StudioUi.row(this);panel.addView(header);TextView title=StudioUi.label(this,"EFFETS EXPRESS",17,StudioUi.FG);StudioUi.weighted(header,title);Button pro=StudioUi.button(this,"⚙ FX Pro",false);header.addView(pro);pro.setOnClickListener(v->showPage(6));
  fxTitle=StudioUi.label(this,"Choisis une ambiance",12,StudioUi.ACC);panel.addView(fxTitle);panel.addView(StudioUi.label(this,"Effets uniquement · conserve ton AutoTune et la tonalité.",12,StudioUi.MUTED));
  fxCards=new StudioUi.PresetTile[VoiceCollection.FX_NAMES.length];for(int i=0;i<fxCards.length;i+=2){LinearLayout row=StudioUi.row(this);panel.addView(row);for(int k=0;k<2;k++){final int ix=i+k;StudioUi.PresetTile btn=StudioUi.tile(this,VoiceCollection.FX_NAMES[ix],VoiceCollection.FX_DESC[ix],ix%10,true);StudioUi.tileSlot(row,btn);fxCards[ix]=btn;btn.setContentDescription(VoiceCollection.FX_NAMES[ix]+" : "+VoiceCollection.FX_DESC[ix]);btn.setOnClickListener(v->applyEasyFx(ix));}}
 }
 private void buildPerfectVoice(LinearLayout l){
  buildCreative(l);
  LinearLayout panel=StudioUi.panel(this);l.addView(panel);panel.addView(StudioUi.label(this,"PERFECT VOICE",23,StudioUi.FG));panel.addView(StudioUi.label(this,"AutoTune + effets · un seul choix",13,StudioUi.ACC));panel.addView(StudioUi.label(this,"Inspirations artistiques non officielles. La tonalité du projet et le niveau du casque sont conservés.",12,StudioUi.MUTED));artistTitle=StudioUi.label(this,"Choisis une signature vocale",12,StudioUi.ACC);panel.addView(artistTitle);
  EditText search=new EditText(this);search.setSingleLine(true);search.setHint("Rechercher un artiste");panel.addView(search);
  artistCards=new StudioUi.PresetTile[VoiceCollection.ARTIST.length];ArrayList<LinearLayout> rows=new ArrayList<>();for(int i=0;i<artistCards.length;i+=2){LinearLayout row=StudioUi.row(this);rows.add(row);panel.addView(row);for(int k=0;k<2;k++){final int ix=i+k;StudioUi.PresetTile btn=StudioUi.tile(this,VoiceCollection.ARTIST[ix],VoiceCollection.STYLE[ix],-1,false);StudioUi.tileSlot(row,btn);artistCards[ix]=btn;btn.setOnClickListener(v->{if(applyCode(VoiceCollection.artist(ix))){MonitorService.creativeMode=0;MonitorService.applySettings();markCreative();selectedArtist=ix;selectedFx=-1;refreshCollection();}});btn.setOnLongClickListener(v->{copyCode(VoiceCollection.artist(ix).encode());return true;});}}
  search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){String q=s.toString().trim().toLowerCase(Locale.ROOT);for(int i=0;i<artistCards.length;i++)artistCards[i].setVisibility((VoiceCollection.ARTIST[i]+" "+VoiceCollection.STYLE[i]).toLowerCase(Locale.ROOT).contains(q)?View.VISIBLE:View.GONE);for(int i=0;i<rows.size();i++)rows.get(i).setVisibility(artistCards[2*i].getVisibility()==View.VISIBLE||artistCards[2*i+1].getVisibility()==View.VISIBLE?View.VISIBLE:View.GONE);}public void afterTextChanged(android.text.Editable e){}});
  Button custom=StudioUi.button(this,"＋ Ajouter un code personnalisé",false);panel.addView(custom);custom.setOnClickListener(v->presetCodeDialog());
 }
 private StudioUi.PresetTile[] creativeCards;
 private void buildCreative(LinearLayout l){
  LinearLayout box=StudioUi.panel(this);l.addView(box);box.addView(StudioUi.label(this,"CREATIVE VOICE",20,StudioUi.FG));box.addView(StudioUi.label(this,"Textures vocales · écoute en direct",12,StudioUi.MUTED));
  Button lab=StudioUi.button(this,"Voice Lab · timbre et harmonies",false);box.addView(lab);lab.setOnClickListener(v->projectsPanel.voiceLabShortcut());
  creativeCards=new StudioUi.PresetTile[CreativeRender.NAMES.length];for(int i=0;i<creativeCards.length;i+=2){LinearLayout row=StudioUi.row(this);box.addView(row);for(int k=0;k<2;k++){int ix=i+k;if(ix>=creativeCards.length){StudioUi.tileSlot(row,new View(this));continue;}StudioUi.PresetTile tile=StudioUi.tile(this,CreativeRender.NAMES[ix],CreativeRender.DESC[ix],ix%10,false);creativeCards[ix]=tile;StudioUi.tileSlot(row,tile);tile.setOnClickListener(v->{if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de changer d’effet",Toast.LENGTH_SHORT).show();return;}MonitorService.creativeMode=ix;MonitorService.applySettings();markCreative();});}}
  SeekBar intensity=knob(box,"Intensité créative",100,MonitorService.creativeAmount);intensity.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){updateReadout(s);MonitorService.creativeAmount=v;MonitorService.nativeCreative(MonitorService.creativeMode,v/100f,MonitorService.creativeQuality);}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});
  SeekBar movement=knob(box,"Mouvement / hauteur du vocodeur",100,MonitorService.creativeSpeed);SeekBar width=knob(box,"Largeur stéréo · effets 9 à 20",150,MonitorService.creativeWidth);
  SeekBar.OnSeekBarChangeListener motion=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){updateReadout(s);MonitorService.creativeSpeed=movement.getProgress();MonitorService.creativeWidth=width.getProgress();MonitorService.nativeCreativeMotion(MonitorService.creativeSpeed/100f,MonitorService.creativeWidth/100f);}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};movement.setOnSeekBarChangeListener(motion);width.setOnSeekBarChangeListener(motion);
  Spinner mode=new Spinner(this);ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"LIVE · effet léger","STUDIO · rendu spectral","ULTRA · rendu spectral détaillé"});a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);mode.setAdapter(a);mode.setSelection(MonitorService.creativeQuality);box.addView(mode);mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){MonitorService.creativeQuality=pos;MonitorService.nativeCreative(MonitorService.creativeMode,MonitorService.creativeAmount/100f,pos);}public void onNothingSelected(AdapterView<?> p){}});
  box.addView(StudioUi.label(this,"Appui long sur une voix : applique un effet créatif après REC, ou choisis les harmonies spectrales / nettoyage neuronal. CPU ARM64.",11,StudioUi.MUTED));markCreative();
 }
 private void markCreative(){if(creativeCards!=null)for(int i=0;i<creativeCards.length;i++)creativeCards[i].mark(i==MonitorService.creativeMode);}
 private void refreshCollection(){if(fxCards!=null){for(int i=0;i<fxCards.length;i++)fxCards[i].mark(i==selectedFx);if(fxTitle!=null)fxTitle.setText(selectedFx<0?"Réglages personnalisés":VoiceCollection.FX_NAMES[selectedFx]+" · "+VoiceCollection.FX_DESC[selectedFx]);}if(artistCards!=null){for(int i=0;i<artistCards.length;i++)artistCards[i].mark(i==selectedArtist);if(artistTitle!=null)artistTitle.setText(selectedArtist<0?"Choisis une signature vocale":VoiceCollection.ARTIST[selectedArtist]+" · "+VoiceCollection.STYLE[selectedArtist]);}}
 private void applyEasyFx(int ix){
  if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de changer d’effet",Toast.LENGTH_SHORT).show();return;}int[] v=VoiceCollection.FX[ix];undoMix=snapshotMix();updating=true;comp.setProgress(v[0]);space.setProgress(v[1]);echo.setProgress(v[2]);tone.setProgress(v[3]+100);warmth.setProgress(v[4]);duck.setProgress(v[5]);tempoSync.setChecked(v[6]==1);selectedFx=ix;selectedArtist=-1;MonitorService.presetIndex=-1;customPresetName=null;updating=false;applyTune();showPreset();
 }
 private void section(LinearLayout l,String name){TextView t=new TextView(this);t.setText(name);t.setTextSize(13);t.setTextColor(0xffc4b5fd);t.setPadding(0,20,0,8);l.addView(t);}
 private void preset(int index){if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de changer de preset",Toast.LENGTH_SHORT).show();return;}customPresetName=null;selectedArtist=-1;selectedFx=-1;int[] p=VocalPresets.VALUES[index];MonitorService.presetIndex=index;updating=true;amount.setProgress(p[0]);speed.setProgress(p[1]);humanize.setProgress(p[2]);flex.setProgress(p[3]);vibrato.setProgress(p[4]);classic.setChecked(p[5]!=0);comp.setProgress(p[6]);space.setProgress(p[7]);echo.setProgress(p[8]);tone.setProgress(p[9]+100);duck.setProgress(VocalPresets.DUCK[index]);warmth.setProgress(VocalPresets.WARMTH[index]);tune.setChecked(true);updating=false;applyTune();showPreset();}
 private void showPreset(){refreshCollection();if(presetCards==null)return;for(int i=0;i<presetCards.length;i++)StudioUi.styleButton(presetCards[i],i==MonitorService.presetIndex);if(presetTitle!=null)presetTitle.setText(MonitorService.presetIndex<0?(customPresetName==null?"PERSONNALISÉ":customPresetName):VocalPresets.NAMES[MonitorService.presetIndex]);}
 private LinearLayout fold(LinearLayout root,String title,boolean open){Button toggle=StudioUi.button(this,title+(open?"  −":"  +"),false);root.addView(toggle);LinearLayout panel=StudioUi.panel(this);root.addView(panel);panel.setVisibility(open?View.VISIBLE:View.GONE);toggle.setOnClickListener(v->{boolean show=panel.getVisibility()!=View.VISIBLE;panel.setVisibility(show?View.VISIBLE:View.GONE);toggle.setText(title+(show?"  −":"  +"));});StudioUi.gap(root,10);return panel;}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);manager=(AudioManager)getSystemService(AUDIO_SERVICE);updating=true;
  getWindow().setStatusBarColor(StudioUi.BG);getWindow().setNavigationBarColor(StudioUi.BG);
  LinearLayout shell=new LinearLayout(this);shell.setOrientation(LinearLayout.VERTICAL);shell.setBackgroundColor(StudioUi.BG);studioShell=shell;FrameLayout root=new FrameLayout(this);root.setBackgroundColor(StudioUi.BG);if(Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());android.graphics.Insets ime=insets.getInsets(android.view.WindowInsets.Type.ime());v.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));return insets;});}else root.setFitsSystemWindows(true);setContentView(root);root.requestApplyInsets();root.addView(shell,new FrameLayout.LayoutParams(-1,-1));home=new LinearLayout(this);home.setOrientation(LinearLayout.VERTICAL);home.setBackgroundColor(StudioUi.BG);int hp=StudioUi.dp(this,20);home.setPadding(hp,hp,hp,hp);root.addView(home,new FrameLayout.LayoutParams(-1,-1));
  int pad=StudioUi.dp(this,12);
  LinearLayout top=StudioUi.row(this);top.setGravity(android.view.Gravity.CENTER_VERTICAL);top.setPadding(0,0,StudioUi.dp(this,12),0);top.setBackgroundColor(0xff19191d);shell.addView(top,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,46)));
  Button back=StudioUi.transport(this,13,"Retour aux projets",false);top.addView(back,new LinearLayout.LayoutParams(StudioUi.dp(this,44),StudioUi.dp(this,44)));back.setOnClickListener(v->showHome());
  LinearLayout identity=new LinearLayout(this);identity.setOrientation(LinearLayout.VERTICAL);identity.setPadding(0,0,0,0);top.addView(identity,new LinearLayout.LayoutParams(0,-2,1));
  pageTitle=StudioUi.label(this,"hiji · Studio",20,StudioUi.FG);pageTitle.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);pageTitle.setSingleLine(true);pageTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);identity.addView(pageTitle);
  
  liveBadge=StudioUi.label(this,"● OFFLINE",12,StudioUi.MUTED);top.addView(liveBadge);
  status=StudioUi.label(this,"",11,StudioUi.MUTED);status.setMaxLines(2);
  FrameLayout content=new FrameLayout(this);studioContent=content;content.setClipChildren(true);shell.addView(content,new LinearLayout.LayoutParams(-1,0,1));
  drawer=new LinearLayout(this);drawer.setOrientation(LinearLayout.VERTICAL);drawer.setBackground(StudioUi.bg(this,0xff14141c,0xff3d3451,18));drawer.setClickable(true);drawer.setElevation(StudioUi.dp(this,8));drawer.setVisibility(View.GONE);
  LinearLayout grip=StudioUi.row(this);grip.setGravity(android.view.Gravity.CENTER_VERTICAL);drawer.addView(grip);
  LinearLayout desc=new LinearLayout(this);desc.setOrientation(LinearLayout.VERTICAL);int dp=StudioUi.dp(this,12);desc.setPadding(dp,dp,0,dp);grip.addView(desc,new LinearLayout.LayoutParams(0,-2,1));
  drawerTitle=StudioUi.label(this,"AutoTune",17,StudioUi.FG);desc.addView(drawerTitle);drawerContext=StudioUi.label(this,"",10,StudioUi.MUTED);desc.addView(drawerContext);
  drawerSize=StudioUi.button(this,"⌃",false);grip.addView(drawerSize,new LinearLayout.LayoutParams(StudioUi.dp(this,48),-2));drawerSize.setContentDescription("Agrandir ou réduire le panneau");drawerSize.setOnClickListener(v->{drawerExpanded=!drawerExpanded;resizeDrawer();});
  Button closeDrawer=StudioUi.button(this,"×",false);grip.addView(closeDrawer,new LinearLayout.LayoutParams(StudioUi.dp(this,48),-2));closeDrawer.setContentDescription("Fermer le panneau");closeDrawer.setOnClickListener(v->showPage(0));
  drawerBody=new FrameLayout(this);drawer.addView(drawerBody,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,160)));
  for(int i=0;i<pages.length;i++){ScrollView sc=new ScrollView(this);sc.setFillViewport(i==0);sc.setClipToPadding(false);pageScroll[i]=sc;(i==0?content:drawerBody).addView(sc,new FrameLayout.LayoutParams(-1,-1));LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(i==0?0:pad,i==0?0:pad,i==0?0:pad,pad);sc.addView(panel);pages[i]=panel;}
  content.addView(drawer,new FrameLayout.LayoutParams(-1,-2,android.view.Gravity.BOTTOM));
  content.addOnLayoutChangeListener((v,l,t,r,bt,ol,ot,or,ob)->{if(bt-t!=ob-ot&&currentPage!=0)resizeDrawer();});
  LinearLayout transport=StudioUi.row(this);transport.setGravity(android.view.Gravity.CENTER_VERTICAL);transport.setPadding(StudioUi.dp(this,8),0,StudioUi.dp(this,8),0);transport.setBackgroundColor(0xff19191d);shell.addView(transport,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,54)));
  Button rewind=StudioUi.transport(this,10,"Retour au début",false);StudioUi.transportSlot(transport,rewind);rewind.setOnClickListener(v->projectsPanel.rewindShortcut());
  recordShortcut=StudioUi.transport(this,0,"Enregistrer",true);StudioUi.transportSlot(transport,recordShortcut);recordShortcut.setOnClickListener(v->requestRecord());
  playTransport=StudioUi.transport(this,11,"Lecture ou pause",false);Button play=playTransport;StudioUi.transportSlot(transport,play);play.setOnClickListener(v->projectsPanel.playShortcut());
  Button stop=StudioUi.transport(this,12,"Arrêt",false);StudioUi.transportSlot(transport,stop);stop.setOnClickListener(v->{if(MonitorService.nativeRecording())projectsPanel.recordShortcut();else projectsPanel.stopPlayback();awaitingRecord=false;updateStatus();});
  View rule=new View(this);rule.setBackgroundColor(0xff39393e);LinearLayout.LayoutParams ruleParams=new LinearLayout.LayoutParams(-1,StudioUi.dp(this,1));ruleParams.setMargins(StudioUi.dp(this,8),0,StudioUi.dp(this,8),0);shell.addView(rule,ruleParams);
  LinearLayout nav=StudioUi.row(this);nav.setBackgroundColor(0xff19191d);nav.setPadding(StudioUi.dp(this,2),0,StudioUi.dp(this,2),StudioUi.dp(this,2));shell.addView(nav);
  Button add=StudioUi.compact(this,"Instru","Ajouter une instrumentale",0);StudioUi.weighted(nav,add);add.setOnClickListener(v->toggleDrawer(9));navButtons[9]=add;
  Button fx=StudioUi.compact(this,"FX","Effets vocaux",1);StudioUi.weighted(nav,fx);fx.setOnClickListener(v->toggleDrawer(2));navButtons[2]=fx;
  Button auto=StudioUi.compact(this,"Tune","AutoTune",2);StudioUi.weighted(nav,auto);auto.setOnClickListener(v->toggleDrawer(1));navButtons[1]=auto;
  Button perfect=StudioUi.compact(this,"Perfect","Perfect Voice",3);StudioUi.weighted(nav,perfect);perfect.setOnClickListener(v->toggleDrawer(5));navButtons[5]=perfect;
  Button mixerButton=StudioUi.compact(this,"Mix","Mixeur",4);StudioUi.weighted(nav,mixerButton);mixerButton.setOnClickListener(v->toggleDrawer(8));navButtons[8]=mixerButton;
  Button settings=StudioUi.compact(this,"Plus","Réglages et outils du studio",5);StudioUi.weighted(nav,settings);settings.setOnClickListener(v->toggleDrawer(7));navButtons[7]=settings;
  start=StudioUi.button(this,"Casque",false);start.setOnClickListener(v->{if(MonitorService.nativeRecording()){toggleDrawer(3);}else if(MonitorService.running){stopService(new Intent(this,MonitorService.class));}else start();});
  LinearLayout more=pages[7];more.addView(StudioUi.label(this,"OUTILS DU STUDIO",17,StudioUi.FG));more.addView(status);more.addView(start);
  Button usbNav=StudioUi.button(this,"Audio USB · réglages",false);more.addView(usbNav);usbNav.setOnClickListener(v->showPage(3));
  Button engineer=StudioUi.button(this,"Ingénieur du son",false);more.addView(engineer);engineer.setOnClickListener(v->showPage(4));
  Button pro=StudioUi.button(this,"FX Pro",false);more.addView(pro);pro.setOnClickListener(v->showPage(6));
  Button newVoice=StudioUi.button(this,"＋ Ajouter une piste vide",false);more.addView(newVoice);newVoice.setOnClickListener(v->{projectsPanel.addEmptyTrack();showPage(0);});
  Button undoTool=StudioUi.button(this,"Annuler la reprise",false);more.addView(undoTool);undoTool.setOnClickListener(v->projectsPanel.undoLastPunch());
  Button undoEdit=StudioUi.button(this,"Annuler la dernière édition",false);more.addView(undoEdit);undoEdit.setOnClickListener(v->projectsPanel.undoTrackEdit());
  Button recover=StudioUi.button(this,"Récupérer les prises perdues",false);more.addView(recover);recover.setOnClickListener(v->projectsPanel.recoverHiddenTakes());
  Button audient=StudioUi.button(this,"Audient Control · iD22 (expérimental)",false);more.addView(audient);audient.setOnClickListener(v->{if(MonitorService.nativeRecording()||projectsPanel.isFinalizing()){Toast.makeText(this,"Termine la prise ou le rendu avant le diagnostic",Toast.LENGTH_SHORT).show();return;}projectsPanel.stopPlayback();startActivity(new Intent(this,AudientActivity.class));});
  Button surprise=StudioUi.button(this,"✨ Surprise du studio",true);more.addView(surprise);surprise.setOnClickListener(v->projectsPanel.openSpectrumLab());
  Button exportSong=StudioUi.button(this,"Exporter le morceau",true);more.addView(exportSong);exportSong.setOnClickListener(v->projectsPanel.exportSong());
  LinearLayout l=pages[0];
  projectsPanel=new ProjectPanel(this);l.addView(projectsPanel,new LinearLayout.LayoutParams(-1,0,1));projectsPanel.moveToolsTo(pages[4]);projectsPanel.attachMixer(pages[8]);projectsPanel.moveStatusTo(more);
  LinearLayout addPanel=pages[9];Button addInstrumental=StudioUi.button(this,"＋ Instrumentale",true);addPanel.addView(addInstrumental);addInstrumental.setOnClickListener(v->{showPage(0);projectsPanel.instrumentalShortcut();});
  Button cover=StudioUi.button(this,"＋ Reprise · séparation locale",false);addPanel.addView(cover);cover.setOnClickListener(v->{showPage(0);projectsPanel.coverShortcut();});
  Button addVoice=StudioUi.button(this,"＋ Ajouter une piste vide",false);addPanel.addView(addVoice);addVoice.setOnClickListener(v->{projectsPanel.addEmptyTrack();showPage(0);});
  Button addExternal=StudioUi.button(this,"Importer une voix WAV",false);addPanel.addView(addExternal);addExternal.setOnClickListener(v->{showPage(0);projectsPanel.importShortcut();});
  l=pages[1];
  scope=new PitchScope(this);l.addView(scope,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,235)));StudioUi.gap(l,12);
  LinearLayout presets=StudioUi.panel(this);l.addView(presets);presets.addView(StudioUi.label(this,"01  /  VOCAL COLLECTION",11,StudioUi.ACC));
  presetTitle=StudioUi.label(this,"PERSONNALISÉ",20,StudioUi.FG);presets.addView(presetTitle);
  presets.addView(StudioUi.label(this,"Correction et presets personnels · artistes dans Perfect Voice",11,StudioUi.MUTED));
  String[] shortNames={"Natural","Melodic","Hard Tune"};
  presetCards=new Button[shortNames.length];int cols=getResources().getConfiguration().screenWidthDp>=600?3:2;
  for(int i=0;i<shortNames.length;i+=cols){LinearLayout row=StudioUi.row(this);presets.addView(row);for(int k=0;k<cols;k++){int ix=i+k;if(ix>=shortNames.length){StudioUi.weighted(row,new View(this));continue;}Button card=StudioUi.button(this,shortNames[ix],false);presetCards[ix]=card;StudioUi.weighted(row,card);card.setOnClickListener(v->preset(ix));}}
  LinearLayout customRow=StudioUi.row(this);presets.addView(customRow);TextView customTitle=StudioUi.label(this,"MES PRESETS",11,StudioUi.ACC);StudioUi.weighted(customRow,customTitle);Button addCode=StudioUi.button(this,"＋",true);addCode.setContentDescription("Ajouter un preset par code");customRow.addView(addCode,new LinearLayout.LayoutParams(StudioUi.dp(this,52),-2));addCode.setOnClickListener(v->presetCodeDialog());
  customPresetList=new LinearLayout(this);customPresetList.setOrientation(LinearLayout.VERTICAL);presets.addView(customPresetList);refreshCustomPresets();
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
  l=pages[2];buildEasyFx(l);
  l=pages[5];buildPerfectVoice(l);
  l=pages[6];Button returnFx=StudioUi.button(this,"‹ FX simples",false);l.addView(returnFx);returnFx.setOnClickListener(v->showPage(2));
  LinearLayout mixPanel=StudioUi.panel(this);l.addView(mixPanel);mixPanel.addView(StudioUi.label(this,"CHAÎNE VOCALE  /  LIVE",11,StudioUi.ACC));mixPanel.addView(StudioUi.label(this,"Compression → Couleur → Ambiance",17,StudioUi.FG));StudioUi.gap(mixPanel,8);
  comp=knob(mixPanel,"Compression · 0 = OFF",100,MonitorService.comp);
  space=knob(mixPanel,"Reverb stéréo",100,MonitorService.space);
  echo=knob(mixPanel,"Delay stéréo",100,MonitorService.echo);
  tone=knob(mixPanel,"EQ · sombre / neutre / brillant",200,MonitorService.tone+100);
  warmth=knob(mixPanel,"Chaleur harmonique",100,MonitorService.warmth);
  duck=knob(mixPanel,"Ducking des effets pendant le chant",100,MonitorService.duck);
  tempoSync=new Switch(this);tempoSync.setText("Synchroniser le delay au tempo");tempoSync.setChecked(MonitorService.tempoSync);mixPanel.addView(tempoSync);
  bpm=knob(mixPanel,"Tempo · 50–200 BPM",150,MonitorService.bpm-50);
  Button dry=StudioUi.button(this,"Couper les effets · garder la correction",false);mixPanel.addView(dry);dry.setOnClickListener(v->applyEasyFx(0));
  StudioUi.gap(l,12);
  l=pages[4];
  LinearLayout ai=StudioUi.panel(this);l.addView(ai);ai.addView(StudioUi.label(this,"ASSISTANT MIX  /  EXPÉRIMENTAL",11,StudioUi.ACC));
  ai.addView(StudioUi.label(this,"Échange de réglages JSON avec ChatGPT. Aucun fichier audio envoyé automatiquement.",13,StudioUi.MUTED));
  Button shareMix=StudioUi.button(this,"Exporter mes réglages",false);ai.addView(shareMix);shareMix.setOnClickListener(v->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"vocal.mixpatch.json"),PATCH_EXPORT));
  Button loadMix=StudioUi.button(this,"Importer une proposition ChatGPT",true);ai.addView(loadMix);loadMix.setOnClickListener(v->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE),PATCH_IMPORT));
  Button undo=StudioUi.button(this,"Annuler le dernier mix importé",false);ai.addView(undo);undo.setOnClickListener(v->{if(undoMix==null){Toast.makeText(this,"Aucun mix à annuler",Toast.LENGTH_SHORT).show();return;}if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de modifier le mix",Toast.LENGTH_SHORT).show();return;}java.util.Map<String,Integer> prev=undoMix;undoMix=null;applyMix(prev);});
  l=pages[3];
  LinearLayout usb=StudioUi.panel(this);l.addView(usb);usb.addView(StudioUi.label(this,"INTERFACE AUDIO  /  USB",11,StudioUi.ACC));
  usb.addView(StudioUi.label(this,"Casque à faible volume. Retour direct de la carte coupé. Arrêt via la notification.",12,StudioUi.MUTED));
  input=spinner(usb,"Entrée USB");output=spinner(usb,"Sortie USB");channel=spinner(usb,"Canal micro","1","2","3","4","5","6","7","8");channel.setSelection(MonitorService.channel);buffer=spinner(usb,"Buffer sortie (bursts)","1","2","3","4","5","6","7","8");buffer.setSelection(MonitorService.bursts-1);
  usbMulti=new Switch(this);usbMulti.setText("Audient / USB 8 canaux (essai)");usbMulti.setChecked(MonitorService.multiMode);usb.addView(usbMulti);
  usbPair=spinner(usb,"Paire USB de retour (pas le routage optique)","1 / 2","3 / 4","5 / 6","7 / 8");usbPair.setSelection(MonitorService.outputPair);
  Button useAudientPair=StudioUi.button(this,"Utiliser la paire Audient confirmée",false);usb.addView(useAudientPair);useAudientPair.setOnClickListener(v->{if(busy()){Toast.makeText(this,"Arrête le monitoring",Toast.LENGTH_SHORT).show();return;}int p=getSharedPreferences("audient_route",MODE_PRIVATE).getInt("pair",-1);if(p<0||p>3){Toast.makeText(this,"Confirme d’abord le test sonore dans Audient Control",Toast.LENGTH_LONG).show();return;}usbMulti.setChecked(true);usbPair.setSelection(p);Toast.makeText(this,"Paire sélectionnée · retour vocal démarrera muet",Toast.LENGTH_SHORT).show();});
  usb.addView(StudioUi.label(this,"Mode 8 canaux : commence muet, vocal plafonné à −18 dBFS. Baisse le volume physique et éloigne le micro des enceintes. Les paires ne sont pas encore identifiées. Ce n’est pas une protection anti-larsen.",12,StudioUi.MUTED));
  usbArm=StudioUi.button(this,"Activer le retour vocal",true);usb.addView(usbArm);usbArm.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Retour vocal USB").setMessage("Volume physique au minimum, micro éloigné des enceintes. Activer uniquement la paire choisie ?").setNegativeButton("Annuler",null).setPositiveButton("Activer",(d,w)->{if(MonitorService.nativeArmMulti())MonitorService.status="USB 8 canaux · retour vocal armé";updateStatus();}).show());
  usbMute=StudioUi.button(this,"STOP · couper le retour et la lecture",false);usb.addView(usbMute);usbMute.setOnClickListener(v->{MonitorService.nativeMuteMulti();projectsPanel.stopPlayback();if(MonitorService.running)MonitorService.status="Retour vocal coupé";updateStatus();});
  mix=new Switch(this);mix.setText("Partage audio (YouTube / autres apps)");mix.setChecked(MonitorService.mix);usb.addView(mix);
  Button refresh=StudioUi.button(this,"Détecter la carte USB",false);usb.addView(refresh);refresh.setOnClickListener(v->{if(!busy())refresh();scheduleUsbRescan();});
  gain=knob(usb,"Niveau voix · casque et prise",100,MonitorService.gain);
  stats=StudioUi.label(this,"",11,StudioUi.MUTED);stats.setTextIsSelectable(true);usb.addView(stats);
  if(MonitorService.inputId<0){usb.setVisibility(View.VISIBLE);}
  showPreset();
  tune.setOnCheckedChangeListener((v,on)->applyTune());
  AdapterView.OnItemSelectedListener listen=new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){applyTune();}public void onNothingSelected(AdapterView<?> p){}};
  key.setOnItemSelectedListener(listen);scale.setOnItemSelectedListener(listen);qualityMode.setOnItemSelectedListener(listen);latencyMode.setOnItemSelectedListener(listen);voiceRange.setOnItemSelectedListener(listen);
  SeekBar.OnSeekBarChangeListener knobs=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){if(u){selectedFx=-1;selectedArtist=-1;refreshCollection();}updateReadout(s);applyTune();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};
  formant.setOnSeekBarChangeListener(knobs);tracking.setOnSeekBarChangeListener(knobs);transition.setOnSeekBarChangeListener(knobs);linkedTransition.setOnCheckedChangeListener((v,on)->applyTune());amount.setOnSeekBarChangeListener(knobs);speed.setOnSeekBarChangeListener(knobs);gain.setOnSeekBarChangeListener(knobs);humanize.setOnSeekBarChangeListener(knobs);flex.setOnSeekBarChangeListener(knobs);vibrato.setOnSeekBarChangeListener(knobs);comp.setOnSeekBarChangeListener(knobs);space.setOnSeekBarChangeListener(knobs);echo.setOnSeekBarChangeListener(knobs);tone.setOnSeekBarChangeListener(knobs);warmth.setOnSeekBarChangeListener(knobs);duck.setOnSeekBarChangeListener(knobs);bpm.setOnSeekBarChangeListener(knobs);tempoSync.setOnCheckedChangeListener((v,on)->applyTune());classic.setOnCheckedChangeListener((v,on)->applyTune());
  refresh();manager.registerAudioDeviceCallback(devices,h);updating=false;applyTune();showPage(b==null?0:b.getInt("studioPage",0));buildHome();if(b!=null&&!b.getBoolean("homeVisible",true)&&projectsPanel.openProject(b.getString("projectId",""))){openStudio();showPage(b.getInt("studioPage",0));}else showHome();updateStatus();
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!busy())requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},2);
 }
 private void start(){if(busy())return;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);return;}
  refresh();
  if(ins.isEmpty()||outs.isEmpty()){scheduleUsbRescan();MonitorService.status="Route audio USB non disponible · reconnecte la carte et relance Détecter";awaitingRecord=false;updateStatus();showPage(3);Toast.makeText(this,MonitorService.status,Toast.LENGTH_LONG).show();return;}
  boolean multi=usbMulti.isChecked()&&!virtualRequested;if(!multi&&channel.getSelectedItemPosition()>1){Toast.makeText(this,"Choisis le canal 1 ou 2, ou active USB 8 canaux",Toast.LENGTH_LONG).show();awaitingRecord=false;return;}
  applyTune();
  MonitorService.starting=true;MonitorService.status="Demarrage...";
  Intent i=new Intent(this,MonitorService.class).putExtra("input",ins.get(input.getSelectedItemPosition()).getId()).putExtra("output",outs.get(output.getSelectedItemPosition()).getId()).putExtra("channel",channel.getSelectedItemPosition()).putExtra("bursts",buffer.getSelectedItemPosition()+1).putExtra("mix",true).putExtra("virtual",virtualRequested).putExtra("multi",multi).putExtra("pair",usbPair.getSelectedItemPosition());
  try{startForegroundService(i);}catch(RuntimeException ex){MonitorService.starting=false;MonitorService.status="Erreur : "+ex.getMessage();}
  updateStatus();
 }
 private java.util.Map<String,SeekBar> mixControls(){
  java.util.Map<String,SeekBar> m=new java.util.LinkedHashMap<>();m.put("amount",amount);m.put("retune_ms",speed);m.put("humanize",humanize);m.put("flex",flex);m.put("vibrato",vibrato);m.put("compression",comp);m.put("reverb",space);m.put("delay",echo);m.put("tone",tone);m.put("warmth",warmth);m.put("ducking",duck);m.put("formant_tenths",formant);m.put("tracking",tracking);return m;
 }
 private int offset(String key){return "tone".equals(key)?100:"formant_tenths".equals(key)?30:0;}
 private java.util.Map<String,Integer> snapshotMix(){java.util.Map<String,Integer> m=new java.util.LinkedHashMap<>();for(java.util.Map.Entry<String,SeekBar> e:mixControls().entrySet())m.put(e.getKey(),e.getValue().getProgress()-offset(e.getKey()));return m;}
 private void applyMix(java.util.Map<String,Integer> patch){customPresetName=null;selectedArtist=-1;selectedFx=-1;updating=true;for(java.util.Map.Entry<String,Integer> e:patch.entrySet())mixControls().get(e.getKey()).setProgress(e.getValue()+offset(e.getKey()));MonitorService.presetIndex=-1;updating=false;applyTune();showPreset();}
 private android.content.SharedPreferences presetPrefs(){return getSharedPreferences(PRESET_PREFS,MODE_PRIVATE);}
 private void refreshCustomPresets(){
  if(customPresetList==null)return;customPresetList.removeAllViews();
  java.util.TreeMap<String,?> saved=new java.util.TreeMap<>(presetPrefs().getAll());
  if(saved.isEmpty())customPresetList.addView(StudioUi.label(this,"Colle un code ChatGPT avec le bouton +.",12,StudioUi.MUTED));
  for(java.util.Map.Entry<String,?> entry:saved.entrySet()){
   if(!(entry.getValue() instanceof String))continue;final PresetCode code;try{code=PresetCode.parse((String)entry.getValue());}catch(IllegalArgumentException ex){continue;}
   LinearLayout row=StudioUi.row(this);customPresetList.addView(row);Button apply=StudioUi.button(this,code.name,false);StudioUi.weighted(row,apply);apply.setOnClickListener(v->applyCode(code));apply.setOnLongClickListener(v->{new android.app.AlertDialog.Builder(this).setTitle(code.name).setItems(new String[]{"Copier le code","Supprimer le preset"},(d,which)->{if(which==0)copyCode(code.encode());else new android.app.AlertDialog.Builder(this).setTitle("Supprimer "+code.name+" ?").setNegativeButton("Annuler",null).setPositiveButton("Supprimer",(x,y)->{presetPrefs().edit().remove(entry.getKey()).apply();refreshCustomPresets();}).show();}).show();return true;});
  }
 }
 private void copyCode(String code){android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cb.setPrimaryClip(android.content.ClipData.newPlainText("Preset AutoTune",code));Toast.makeText(this,"Code copié",Toast.LENGTH_SHORT).show();}
 private boolean applyCode(PresetCode code){
  if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de changer de preset",Toast.LENGTH_SHORT).show();return false;}
  undoMix=snapshotMix();selectedArtist=-1;selectedFx=-1;updating=true;for(java.util.Map.Entry<String,SeekBar> e:mixControls().entrySet())e.getValue().setProgress(code.values.get(e.getKey())+offset(e.getKey()));
  classic.setChecked(code.values.get("classic")==1);int tr=code.values.get("transition_ms");linkedTransition.setChecked(tr<0);transition.setProgress(Math.max(0,tr));tempoSync.setChecked(code.values.get("tempo_sync")==1);tune.setChecked(true);MonitorService.presetIndex=-1;customPresetName=code.name;updating=false;applyTune();showPreset();return true;
 }
 private void saveCode(PresetCode code){
  if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de changer de preset",Toast.LENGTH_SHORT).show();return;}
  if(!presetPrefs().contains(code.name)&&presetPrefs().getAll().size()>=MAX_CUSTOM_PRESETS){Toast.makeText(this,"Limite de 64 presets : supprime un preset",Toast.LENGTH_LONG).show();return;}
  if(!presetPrefs().edit().putString(code.name,code.encode()).commit()){Toast.makeText(this,"Sauvegarde impossible",Toast.LENGTH_LONG).show();return;}applyCode(code);refreshCustomPresets();
 }
 private void presetCodeDialog(){
  if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de changer de preset",Toast.LENGTH_SHORT).show();return;}
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);int pad=StudioUi.dp(this,16);panel.setPadding(pad,pad,pad,pad);panel.addView(StudioUi.label(this,"Colle un code AT1 généré par ChatGPT. Il contient l’AutoTune et les effets, sans modifier la tonalité de ton morceau ni le niveau du monitoring.",13,StudioUi.MUTED));
  EditText codeInput=new EditText(this);codeInput.setHint("AT1|Nom|amount=...");codeInput.setMinLines(4);codeInput.setMaxLines(9);codeInput.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);codeInput.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(2048)});panel.addView(codeInput);
  Button paste=StudioUi.button(this,"Coller depuis le presse-papiers",false);panel.addView(paste);paste.setOnClickListener(v->{android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);android.content.ClipData data=cb.getPrimaryClip();if(data!=null&&data.getItemCount()>0)codeInput.setText(data.getItemAt(0).coerceToText(this));});
  Button format=StudioUi.button(this,"Copier un exemple à envoyer à ChatGPT",false);panel.addView(format);format.setOnClickListener(v->{try{java.util.Map<String,Integer> values=snapshotMix();values.put("classic",classic.isChecked()?1:0);values.put("transition_ms",linkedTransition.isChecked()?-1:transition.getProgress());values.put("tempo_sync",tempoSync.isChecked()?1:0);copyCode(PresetCode.from("Mon preset",values).encode());}catch(Exception ex){codeInput.setError(ex.getMessage());}});
  android.app.AlertDialog d=new android.app.AlertDialog.Builder(this).setTitle("Ajouter un preset par code").setView(panel).setNegativeButton("Annuler",null).setPositiveButton("Enregistrer",null).create();
  d.setOnShowListener(v->d.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(w->{try{PresetCode code=PresetCode.parse(codeInput.getText().toString());String msg="Retune : "+code.values.get("retune_ms")+" ms · correction : "+code.values.get("amount")+" %\\nCompression : "+code.values.get("compression")+" % · réverb : "+code.values.get("reverb")+" % · delay : "+code.values.get("delay")+" %"+(presetPrefs().contains(code.name)?"\\nCe preset existe : remplacer ?":"");new android.app.AlertDialog.Builder(this).setTitle(code.name).setMessage(msg).setNegativeButton("Retour",null).setPositiveButton("Enregistrer et appliquer",(x,y)->{saveCode(code);d.dismiss();}).show();}catch(IllegalArgumentException ex){codeInput.setError(ex.getMessage());}}));d.show();
 }
 private void patchResult(int request,int result,Intent data){
  if(result!=RESULT_OK||data==null||data.getData()==null)return;
  Uri uri=data.getData();
  if(request==PATCH_EXPORT){
   try{String json=MixPatch.encode(snapshotMix());analysis.execute(()->{try(java.io.OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new java.io.IOException("Destination");out.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));runOnUiThread(()->{if(!isDestroyed())Toast.makeText(this,"Réglages exportés",Toast.LENGTH_SHORT).show();});}catch(Exception e){patchError(e);}});}catch(Exception e){patchError(e);}return;
  }
  analysis.execute(()->{try(java.io.InputStream in=getContentResolver().openInputStream(uri)){
   if(in==null)throw new java.io.IOException("Source");java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] b=new byte[2048];int n;while((n=in.read(b))!=-1){if(out.size()+n>16384)throw new java.io.IOException("Fichier trop grand");out.write(b,0,n);}
   java.util.Map<String,Integer> patch=MixPatch.parse(out.toString("UTF-8"));
   runOnUiThread(()->{if(isDestroyed())return;StringBuilder preview=new StringBuilder();java.util.Map<String,Integer> before=snapshotMix();for(java.util.Map.Entry<String,Integer> e:patch.entrySet())preview.append(e.getKey()).append(" : ").append(before.get(e.getKey())).append(" → ").append(e.getValue()).append("\n");
   new android.app.AlertDialog.Builder(this).setTitle("Vérifier le mix proposé").setMessage(preview.toString()).setNegativeButton("Annuler",null).setPositiveButton("Appliquer",(d,w)->{if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de modifier le mix",Toast.LENGTH_SHORT).show();return;}undoMix=snapshotMix();applyMix(patch);}).show();});
  }catch(Exception e){patchError(e);}});
 }
 void autoInstrumentalKey(KeyEstimator.Result r){detectedKey=r;applyKey.setEnabled(r.windows>=12);keyResult.setText("Auto-Key : "+r.name()+(r.usable()?" · appliquée":" · à confirmer"));if(r.usable()){updating=true;key.setSelection(r.key);scale.setSelection(r.mode);tune.setChecked(true);updating=false;applyTune();}}
 private void patchError(Exception e){runOnUiThread(()->{if(!isDestroyed())Toast.makeText(this,"Mixpatch : "+e.getMessage(),Toast.LENGTH_LONG).show();});}
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==PATCH_IMPORT||request==PATCH_EXPORT){patchResult(request,result,data);return;}
  if(request==ProjectPanel.COVER){projectsPanel.coverResult(result,data);return;}
  if(request==ProjectPanel.MASTER){projectsPanel.masterResult(result,data);return;}
  if(request==ProjectPanel.EXPORT){projectsPanel.result(result,data);return;}
  if(request==ProjectPanel.INSTRUMENTAL){projectsPanel.instrumentalResult(result,data);return;}
  if(request==ProjectPanel.IMPORT){projectsPanel.importResult(result,data);return;}
  if(request!=20||result!=RESULT_OK||data==null||data.getData()==null)return;
  Uri uri=data.getData();detectedKey=null;applyKey.setEnabled(false);analyzeButton.setEnabled(false);keyResult.setText("Analyse hors ligne de l'instrumentale...");
  analysis.execute(()->{
   try{KeyEstimator.Result r=InstrumentalAnalyzer.analyze(getApplicationContext(),uri);
    runOnUiThread(()->{if(isDestroyed())return;detectedKey=r;analyzeButton.setEnabled(true);applyKey.setEnabled(r.windows>=12);keyResult.setText(String.format(Locale.FRANCE,"%s : %s | Alternative : %s\nScore %.2f / marge %.2f. %s",r.usable()?"Tonalite probable":"Tonalite incertaine",r.name(),r.alternate(),r.score,r.margin,r.windows<12?"Audio insuffisant.":r.usable()?"Ecouter puis appliquer.":"Verifier avant d'appliquer."));});
   }catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;analyzeButton.setEnabled(true);keyResult.setText("Analyse impossible : "+e.getMessage());});}
  });
 }
 @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putInt("studioPage",currentPage);b.putBoolean("homeVisible",homeVisible);b.putString("projectId",projectsPanel.projectId());}
 private void buildHome(){
  home.addView(StudioUi.label(this,"AUTOTUNE STUDIO",28,StudioUi.FG));home.addView(StudioUi.label(this,"MAX  /  TON ESPACE CRÉATIF",12,StudioUi.ACC));StudioUi.gap(home,24);
  Button create=StudioUi.button(this,"＋  Nouveau projet",true);home.addView(create);create.setOnClickListener(v->{EditText n=new EditText(this);n.setSingleLine(true);n.setHint("Nom du morceau");new android.app.AlertDialog.Builder(this).setTitle("Nouveau projet").setView(n).setNegativeButton("Annuler",null).setPositiveButton("Créer",(d,w)->{if(projectsPanel.createProject(n.getText().toString()))openStudio();else Toast.makeText(this,"Création impossible",Toast.LENGTH_LONG).show();}).show();});
  StudioUi.gap(home,8);Button vm=StudioUi.button(this,"Micro virtuel · expérimental",false);home.addView(vm);vm.setOnClickListener(v->virtualDialog());
  StudioUi.gap(home,20);home.addView(StudioUi.label(this,"Mes projets",20,StudioUi.FG));ScrollView sc=new ScrollView(this);home.addView(sc,new LinearLayout.LayoutParams(-1,0,1));homeList=new LinearLayout(this);homeList.setOrientation(LinearLayout.VERTICAL);sc.addView(homeList);
 }
 private void showHome(){if(MonitorService.nativeRecording()||awaitingRecord||projectsPanel.isFinalizing()){Toast.makeText(this,"Termine la prise avant de quitter",Toast.LENGTH_SHORT).show();return;}projectsPanel.stopPlayback();if(MonitorService.running||MonitorService.starting)stopService(new Intent(this,MonitorService.class));homeVisible=true;homeList.removeAllViews();for(String id:projectsPanel.projectIds()){Button item=StudioUi.button(this,id.replaceFirst("_[0-9]+$",""),false);homeList.addView(item);StudioUi.gap(homeList,6);item.setOnClickListener(v->{if(projectsPanel.openProject(id))openStudio();});}if(homeList.getChildCount()==0)homeList.addView(StudioUi.label(this,"Crée ton premier morceau.",14,StudioUi.MUTED));studioShell.setVisibility(View.GONE);home.setVisibility(View.VISIBLE);}
 private void openStudio(){virtualRequested=false;if(MonitorService.virtualMode)stopService(new Intent(this,MonitorService.class));homeVisible=false;home.setVisibility(View.GONE);studioShell.setVisibility(View.VISIBLE);showPage(0);updateStatus();}
 private void virtualDialog(){
  if(Build.VERSION.SDK_INT<33){Toast.makeText(this,"Android 13 minimum",Toast.LENGTH_LONG).show();return;}
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);int pad=StudioUi.dp(this,16);panel.setPadding(pad,pad,pad,pad);
  panel.addView(StudioUi.label(this,"Micro USB + Skatotune MAX. Le routage nécessite ADB et une carte 48 kHz. Commencer avec la caméra (preset 5), puis tester les vocaux (1) et VoIP (7). Les appels opérateur ne sont pas validés.",13,StudioUi.FG));
  virtualStatusView=StudioUi.label(this,MonitorService.virtualStatus,13,StudioUi.ACC);panel.addView(virtualStatusView);
  String cmd="adb shell 'CLASSPATH=$(pm path com.autotunemobile.studio | head -n 1 | cut -d: -f2) app_process /system/bin com.autotunemobile.app.VirtualMicShell 5'";
  Button copy=StudioUi.button(this,"Copier commande ADB",false);panel.addView(copy);copy.setOnClickListener(v->{android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cb.setPrimaryClip(android.content.ClipData.newPlainText("ADB",cmd));});
  Button enable=StudioUi.button(this,"Démarrer le pont USB",true);panel.addView(enable);enable.setOnClickListener(v->{if(busy()){Toast.makeText(this,"Arrête le monitoring actuel",Toast.LENGTH_LONG).show();return;}refresh();if(ins.isEmpty()||outs.isEmpty()){Toast.makeText(this,"Branche la carte son USB",Toast.LENGTH_LONG).show();return;}virtualRequested=true;start();});
  Button stop=StudioUi.button(this,"Arrêter le micro virtuel",false);panel.addView(stop);stop.setOnClickListener(v->{virtualRequested=false;if(MonitorService.virtualMode||MonitorService.starting)stopService(new Intent(this,MonitorService.class));});
  new android.app.AlertDialog.Builder(this).setTitle("Micro virtuel · LAB").setView(panel).setPositiveButton("Fermer",null).show();
 }
 private void requestRecord(){if(MonitorService.virtualMode){Toast.makeText(this,"Arrête le micro virtuel avant REC",Toast.LENGTH_LONG).show();return;}if(MonitorService.nativeRecording()){projectsPanel.recordShortcut();return;}if(awaitingRecord||!projectsPanel.canRecord())return;projectsPanel.stopPlayback();if(MonitorService.running){projectsPanel.recordShortcut();return;}awaitingRecord=true;recordDeadline=android.os.SystemClock.elapsedRealtime()+REC_TIMEOUT;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);return;}start();}
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){super.onRequestPermissionsResult(request,permissions,grants);if(request==1&&virtualRequested&&!awaitingRecord){if(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED)start();else virtualRequested=false;return;}if(request==1&&awaitingRecord){if(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED){recordDeadline=android.os.SystemClock.elapsedRealtime()+REC_TIMEOUT;start();}else{awaitingRecord=false;Toast.makeText(this,"Permission micro nécessaire",Toast.LENGTH_LONG).show();}}}
 @Override public void onBackPressed(){if(!homeVisible){if(currentPage!=0)showPage(0);else showHome();return;}super.onBackPressed();}
 @Override protected void onResume(){super.onResume();if(!busy())refresh();scheduleUsbRescan();h.removeCallbacks(tick);h.post(tick);}
 @Override protected void onPause(){h.removeCallbacks(tick);super.onPause();}
 @Override protected void onDestroy(){drawerMotion++;if(drawer!=null)drawer.animate().cancel();h.removeCallbacks(tick);h.removeCallbacks(usbRescan);manager.unregisterAudioDeviceCallback(devices);analysis.shutdownNow();if(projectsPanel!=null)projectsPanel.close();super.onDestroy();}
}
