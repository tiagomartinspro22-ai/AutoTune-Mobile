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
import android.view.Gravity;
import android.content.res.ColorStateList;
import java.util.ArrayList;

public class MainActivity extends Activity {
 private AudioManager manager;
 private Spinner input,output,buffer,key,scale,qualityMode,latencyMode,voiceRange;
 private UsbDesk desk;
 private Button quickMute;
 private SeekBar formant,transition,tracking;
 private SeekBar doubles,octave,grit,chop;
 private void setPop(int n){
  int[] p=n>=0?VoiceCollection.POP[n]:new int[4];
  doubles.setProgress(p[0]);octave.setProgress(p[1]);grit.setProgress(p[2]);chop.setProgress(p[3]);
  if(n>=0)matchFlowTempo();
 }
 private void matchFlowTempo(){
  String value=getSharedPreferences("flow_score",MODE_PRIVATE).getString(projectsPanel.projectId()+".bpm","");
  try{int tempo=(int)Math.round(Double.parseDouble(value));
   if(tempo>=50&&tempo<=200)bpm.setProgress(tempo-50);
  }catch(NumberFormatException ignored){}
 }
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
 private TextView drawerTitle,drawerContext;
 private Button drawerSize;
 private boolean drawerExpanded=false;
 private FrameLayout studioContent;


 private TextView pageTitle,liveBadge;
 private Button recordShortcut;
 private StudioUi.TransportButton playTransport;
 private int currentPage=0;
 private boolean awaitingRecord=false,homeVisible=true,waitingMonitorPermission=false;
 private TextView virtualStatusView;
 private boolean virtualRequested=false;
 private LinearLayout studioShell;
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
 private Spinner spinner(LinearLayout l,String label,String... values){TextView t=StudioUi.label(this,label,12,StudioUi.MUTED);l.addView(t);Spinner s=new Spinner(this);s.setMinimumHeight(StudioUi.dp(this,48));l.addView(s);adapter(s,values);return s;}
 private void adapter(Spinner s,String[] a){ArrayAdapter<String> x=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,a);x.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(x);}
 private void fill(Spinner s,ArrayList<AudioDeviceInfo> list,int flags,int id){list.clear();ArrayList<String> names=new ArrayList<>();int select=0;for(AudioDeviceInfo d:manager.getDevices(flags))if(usb(d)){if(d.getId()==id||id<0&&UsbProfile.id22(d.getProductName()))select=list.size();list.add(d);names.add(d.getProductName()+" #"+d.getId());}if(names.isEmpty())names.add("Aucun appareil USB");adapter(s,names.toArray(new String[0]));s.setSelection(select);}
 private int selectedUsb(Spinner spinner,ArrayList<AudioDeviceInfo> list,int fallback){int i=spinner.getSelectedItemPosition();return i>=0&&i<list.size()?list.get(i).getId():fallback;}
 private void refresh(){int inId=selectedUsb(input,ins,MonitorService.inputId),outId=selectedUsb(output,outs,MonitorService.outputId);fill(input,ins,AudioManager.GET_DEVICES_INPUTS,inId);fill(output,outs,AudioManager.GET_DEVICES_OUTPUTS,outId);bindDesk();}
 private void bindDesk(){
  if(desk==null)return;
  int i=input.getSelectedItemPosition(),o=output.getSelectedItemPosition();
  desk.bind(i>=0&&i<ins.size()?ins.get(i):null,o>=0&&o<outs.size()?outs.get(o):null);
 }
 private void applyTune(){if(updating||warmth==null||tracking==null||chop==null)return;MonitorService.quality=qualityMode.getSelectedItemPosition();MonitorService.latency=latencyMode.getSelectedItemPosition();MonitorService.range=voiceRange.getSelectedItemPosition();MonitorService.formant=formant.getProgress()-30;MonitorService.transition=transition.getProgress();MonitorService.tracking=tracking.getProgress();MonitorService.linkedTransition=linkedTransition.isChecked();MonitorService.tune=tune.isChecked();MonitorService.key=key.getSelectedItemPosition();MonitorService.scale=scale.getSelectedItemPosition();MonitorService.amount=amount.getProgress();MonitorService.speed=speed.getProgress();MonitorService.humanize=humanize.getProgress();MonitorService.flex=flex.getProgress();MonitorService.vibrato=vibrato.getProgress();MonitorService.classic=classic.isChecked();MonitorService.comp=comp.getProgress();MonitorService.space=space.getProgress();MonitorService.echo=echo.getProgress();MonitorService.tone=tone.getProgress()-100;MonitorService.gain=gain.getProgress();MonitorService.bpm=bpm.getProgress()+50;MonitorService.tempoSync=tempoSync.isChecked();MonitorService.duck=duck.getProgress();MonitorService.warmth=warmth.getProgress();
  MonitorService.doubles=doubles.getProgress();MonitorService.octave=octave.getProgress();
  MonitorService.grit=grit.getProgress();MonitorService.chop=chop.getProgress();
  MonitorService.applySettings();if(values!=null)values.setText("Correction "+MonitorService.amount+"% · Retune "+MonitorService.speed+" ms · Humanize "+MonitorService.humanize+"% · Comp "+MonitorService.comp+"% · Space "+MonitorService.space+"% · Echo "+MonitorService.echo+"% · "+(MonitorService.tempoSync?MonitorService.bpm+" BPM":"Free delay"));}
 private void updateStatus(){if(virtualStatusView!=null)virtualStatusView.setText(MonitorService.virtualMode?MonitorService.virtualStatus:"Micro virtuel inactif");if(projectsPanel!=null)projectsPanel.update();if(awaitingRecord){if(MonitorService.running){awaitingRecord=false;projectsPanel.recordShortcut();}else if((checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED&&!MonitorService.starting)||android.os.SystemClock.elapsedRealtime()>recordDeadline){awaitingRecord=false;Toast.makeText(this,MonitorService.status,Toast.LENGTH_LONG).show();}}boolean b=busy();input.setEnabled(!b);output.setEnabled(!b);buffer.setEnabled(!b);mix.setEnabled(!b);
  if(desk!=null)desk.update();
  if(quickMute!=null){
   boolean active=MonitorService.running&&MonitorService.multiMode;
   quickMute.setVisibility(active?View.VISIBLE:View.GONE);
   if(active){
    int send=MonitorService.nativeDeskState()>>8;
    String label=send==0?"Muet":"Couper";
    if(!label.contentEquals(quickMute.getText()))quickMute.setText(label);
    quickMute.setTextColor(send==0?StudioUi.GOLD:StudioUi.REC);
   }
  }
  latencyMode.setEnabled(!b);voiceRange.setEnabled(!b);status.setText(MonitorService.status);if(liveBadge!=null)updateStudioMeter();if(++tickCount%6==0)stats.setText(MonitorService.running?MonitorService.nativeStats():"");}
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
 private LinearLayout sessionBar,nav;
 private StudioControls.PeakBar peak;
 private TextView meterTitle;
 private Button exportButton;
 private ProjectLibrary home;
 private boolean sidePanel;
 private void tab(int index,String name,int icon,String description){
  Button item=StudioUi.compact(this,name,description,icon);
  item.setSingleLine(true);item.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  StudioUi.weighted(nav,item);navButtons[index]=item;
  item.setOnClickListener(v->toggleDrawer(index));
 }
 private void resizeDrawer(){
  int w=studioContent.getWidth(),h=studioContent.getHeight();
  if(w<=0||h<=0)return;
  boolean shown=currentPage!=0;
  sidePanel=w>=StudioUi.dp(this,680);
  int side=shown&&sidePanel?Math.max(StudioUi.dp(this,320),Math.min(w/2,StudioUi.dp(this,420))):0;
  FrameLayout.LayoutParams base=(FrameLayout.LayoutParams)pages[0].getLayoutParams();
  if(base.getMarginEnd()!=side){base.setMarginEnd(side);pages[0].setLayoutParams(base);}
  if(!shown)return;
  boolean small=h<StudioUi.dp(this,350);
  drawerSize.setVisibility(small||sidePanel?View.GONE:View.VISIBLE);
  drawerSize.setCompoundDrawablesWithIntrinsicBounds(new StudioUi.GlyphDrawable(this,drawerExpanded?19:18),null,null,null);
  drawerSize.setContentDescription(drawerExpanded?"Réduire le panneau":"Agrandir le panneau");
  FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)drawer.getLayoutParams();
  int height=sidePanel||small||drawerExpanded?h:Math.min(h,Math.max(StudioUi.dp(this,318),(int)(h*.69f)));
  int width=sidePanel?side:-1;
  if(lp.height!=height||lp.width!=width){lp.height=height;lp.width=width;drawer.setLayoutParams(lp);}
 }
 void showArrangement(){showPage(0);}
 private void showPage(int index){
  int previous=currentPage;
  currentPage=Math.max(0,Math.min(pages.length-1,index));
  String[] titles={"Studio","Auto-Tune","Effets","Carte son","Ingénieur du son","Perfect Voice","FX Pro","Outils du studio","Mixeur","Ajouter une piste"};
  String[] notes={"","Correction du micro","Préréglages du micro","Entrées et sorties USB","Prise sélectionnée","Voix en direct","Réglages du micro","Projet et matériel","Gain par piste","Audio ou piste vide"};
  if(previous!=currentPage&&getCurrentFocus() instanceof EditText){
   View focus=getCurrentFocus();
   getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(),0);
   focus.clearFocus();
  }
  for(int i=1;i<pages.length;i++){
   if(navButtons[i]!=null)StudioUi.styleNav(navButtons[i],i==currentPage||i==2&&currentPage==6||i==7&&currentPage==4);
   pageScroll[i].setVisibility(i==currentPage?View.VISIBLE:View.GONE);
  }
  drawer.animate().cancel();drawer.setTranslationY(0);drawer.setTranslationX(0);drawer.setAlpha(1);
  drawer.setVisibility(currentPage==0?View.GONE:View.VISIBLE);
  drawerTitle.setText(titles[currentPage]);drawerContext.setText(notes[currentPage]);
  resizeDrawer();
  if(currentPage!=0&&motionEnabled()&&studioContent.getHeight()>0&&previous!=currentPage){
   drawer.setAlpha(.65f);
   if(previous==0){
    if(sidePanel)drawer.setTranslationX(StudioUi.dp(this,18));
    else drawer.setTranslationY(StudioUi.dp(this,24));
   }
   drawer.animate().alpha(1).translationX(0).translationY(0).setDuration(155)
    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
  }
  String project=projectsPanel==null?"":projectsPanel.projectId().replaceFirst("_[0-9]+$","");
  pageTitle.setText(project.isEmpty()?"hiji":project);
 }
 private SeekBar dial(LinearLayout row,String name,String unit,int max,int value,int color){
  LinearLayout cell=StudioUi.column(this);cell.setGravity(Gravity.CENTER_HORIZONTAL);
  StudioUi.weighted(row,cell);
  TextView label=StudioUi.label(this,name,12,StudioUi.FG);
  label.setGravity(Gravity.CENTER);label.setMaxLines(2);cell.addView(label,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,34)));
  StudioControls.Dial s=new StudioControls.Dial(this,color);s.setMax(max);s.setProgress(value);
  s.setContentDescription(name);cell.addView(s,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,84)));
  TextView number=StudioUi.label(this,"",13,color);number.setTypeface(android.graphics.Typeface.MONOSPACE);
  cell.addView(number);units.put(s,unit);readouts.put(s,number);number.setText(formatted(s));return s;
 }
 private void updateStudioMeter(){
  boolean rec=MonitorService.nativeRecording(),running=MonitorService.running;
  String state=rec?"● REC":running&&MonitorService.multiMode?"USB "+UsbProfile.pair(MonitorService.outputPair):running?"● LIVE":MonitorService.starting?"Connexion…":ins.isEmpty()||outs.isEmpty()?"USB déconnecté":"USB disponible";
  if(!state.contentEquals(liveBadge.getText()))liveBadge.setText(state);
  liveBadge.setTextColor(rec?StudioUi.REC:running?StudioUi.MINT:StudioUi.MUTED);
  StudioUi.recordState(recordShortcut,rec,awaitingRecord);
  recordShortcut.setEnabled(rec||(!awaitingRecord&&projectsPanel.canRecord()));
  boolean playing=projectsPanel.isPlaying();
  playTransport.glyph(playing?14:11);playTransport.setContentDescription(playing?"Pause":"Lecture");
  playTransport.setEnabled(projectsPanel.canPlay());playTransport.setAlpha(playTransport.isEnabled()?1f:.38f);
  exportButton.setEnabled(projectsPanel.canExport());exportButton.setAlpha(exportButton.isEnabled()?1f:.38f);
  float[] meter=running?MonitorService.nativeMeter():null;
  float level=meter!=null&&meter.length>4?meter[4]:0;
  peak.sample(level);
  String value=!running?"VOIX":level<=.001f?"−∞ dB":Math.round(20*Math.log10(level))+" dB";
  if(!value.contentEquals(meterTitle.getText()))meterTitle.setText(value);
  if(scope!=null)scope.update(meter,MonitorService.key,MonitorService.scale);
 }

 private void toggleDrawer(int index){showPage(currentPage==index?0:index);}
 private void buildEasyFx(LinearLayout l){
  LinearLayout panel=StudioUi.panel(this);l.addView(panel);LinearLayout header=StudioUi.row(this);panel.addView(header);TextView title=StudioUi.label(this,"Préréglages",17,StudioUi.FG);StudioUi.weighted(header,title);Button pro=StudioUi.button(this,"FX Pro",false);header.addView(pro);pro.setOnClickListener(v->showPage(6));
  fxTitle=StudioUi.label(this,"Choisis une ambiance",12,StudioUi.ACC);panel.addView(fxTitle);panel.addView(StudioUi.label(this,"Effets uniquement · conserve ton AutoTune et la tonalité.",12,StudioUi.MUTED));
  fxCards=new StudioUi.PresetTile[VoiceCollection.FX_NAMES.length];for(int i=0;i<fxCards.length;i+=2){LinearLayout row=StudioUi.row(this);panel.addView(row);for(int k=0;k<2;k++){final int ix=(i+k+VoiceCollection.POP_FX)%fxCards.length;StudioUi.PresetTile btn=StudioUi.tile(this,VoiceCollection.FX_NAMES[ix],VoiceCollection.FX_DESC[ix],ix%10,true);StudioUi.tileSlot(row,btn);fxCards[ix]=btn;btn.setContentDescription(VoiceCollection.FX_NAMES[ix]+" : "+VoiceCollection.FX_DESC[ix]);btn.setOnClickListener(v->applyEasyFx(ix));}}
 }
 private void buildPerfectVoice(LinearLayout l){
  LinearLayout tabs=StudioUi.row(this);l.addView(tabs);
  Button artists=StudioUi.button(this,"Artistes",true),creative=StudioUi.button(this,"Textures",false);
  StudioUi.weighted(tabs,artists);StudioUi.weighted(tabs,creative);StudioUi.gap(l,8);
  LinearLayout textures=StudioUi.column(this);buildCreative(textures);textures.setVisibility(View.GONE);l.addView(textures);
  LinearLayout panel=StudioUi.panel(this);l.addView(panel);panel.addView(StudioUi.label(this,"AutoTune + effets · un seul choix",13,StudioUi.ACC));panel.addView(StudioUi.label(this,"Inspirations artistiques non officielles. La tonalité du projet et le niveau du casque sont conservés.",12,StudioUi.MUTED));artistTitle=StudioUi.label(this,"Choisis une signature vocale",12,StudioUi.ACC);panel.addView(artistTitle);
  artists.setOnClickListener(v->{panel.setVisibility(View.VISIBLE);textures.setVisibility(View.GONE);StudioUi.styleButton(artists,true);StudioUi.styleButton(creative,false);});
  creative.setOnClickListener(v->{panel.setVisibility(View.GONE);textures.setVisibility(View.VISIBLE);StudioUi.styleButton(artists,false);StudioUi.styleButton(creative,true);});
  EditText search=new EditText(this);StudioUi.editor(search);search.setSingleLine(true);search.setHint("Rechercher un artiste");StudioUi.gap(panel,8);panel.addView(search);
  artistCards=new StudioUi.PresetTile[VoiceCollection.ARTIST.length];ArrayList<LinearLayout> rows=new ArrayList<>();for(int i=0;i<artistCards.length;i+=2){LinearLayout row=StudioUi.row(this);rows.add(row);panel.addView(row);for(int k=0;k<2;k++){final int ix=(i+k+VoiceCollection.POP_START)%artistCards.length;StudioUi.PresetTile btn=StudioUi.tile(this,VoiceCollection.ARTIST[ix],VoiceCollection.STYLE[ix],-1,false);StudioUi.tileSlot(row,btn);artistCards[ix]=btn;btn.setOnClickListener(v->{if(applyCode(VoiceCollection.artist(ix))){MonitorService.creativeMode=0;MonitorService.applySettings();markCreative();selectedArtist=ix;selectedFx=-1;refreshCollection();}});btn.setOnLongClickListener(v->{copyCode(VoiceCollection.artist(ix).encode());return true;});}}
  search.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){String q=s.toString().trim().toLowerCase(Locale.ROOT);for(int i=0;i<artistCards.length;i++)artistCards[i].setVisibility((VoiceCollection.ARTIST[i]+" "+VoiceCollection.STYLE[i]).toLowerCase(Locale.ROOT).contains(q)?View.VISIBLE:View.GONE);for(int i=0;i<rows.size();i++)rows.get(i).setVisibility(rows.get(i).getChildAt(0).getVisibility()==View.VISIBLE||rows.get(i).getChildAt(1).getVisibility()==View.VISIBLE?View.VISIBLE:View.GONE);}public void afterTextChanged(android.text.Editable e){}});
  Button custom=StudioUi.button(this,"＋ Ajouter un code personnalisé",false);panel.addView(custom);custom.setOnClickListener(v->presetCodeDialog());
 }
 private StudioUi.PresetTile[] creativeCards;
 private void buildCreative(LinearLayout l){
  LinearLayout box=StudioUi.panel(this);l.addView(box);box.addView(StudioUi.heading(this,"Textures",20));box.addView(StudioUi.label(this,"Textures vocales · écoute en direct",12,StudioUi.MUTED));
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
  if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de changer d’effet",Toast.LENGTH_SHORT).show();return;}int[] v=VoiceCollection.FX[ix];undoMix=snapshotMix();updating=true;setPop(ix-VoiceCollection.POP_FX);if(ix==0){MonitorService.creativeMode=0;markCreative();}comp.setProgress(v[0]);space.setProgress(v[1]);echo.setProgress(v[2]);tone.setProgress(v[3]+100);warmth.setProgress(v[4]);duck.setProgress(v[5]);tempoSync.setChecked(v[6]==1);selectedFx=ix;selectedArtist=-1;MonitorService.presetIndex=-1;customPresetName=null;updating=false;applyTune();showPreset();
 }
 private void section(LinearLayout l,String name){TextView t=new TextView(this);t.setText(name);t.setTextSize(13);t.setTextColor(0xffc4b5fd);t.setPadding(0,20,0,8);l.addView(t);}
 private void preset(int index){if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de changer de preset",Toast.LENGTH_SHORT).show();return;}customPresetName=null;selectedArtist=-1;selectedFx=-1;int[] p=VocalPresets.VALUES[index];MonitorService.presetIndex=index;updating=true;setPop(-1);formant.setProgress(30);amount.setProgress(p[0]);speed.setProgress(p[1]);humanize.setProgress(p[2]);flex.setProgress(p[3]);vibrato.setProgress(p[4]);classic.setChecked(p[5]!=0);comp.setProgress(p[6]);space.setProgress(p[7]);echo.setProgress(p[8]);tone.setProgress(p[9]+100);duck.setProgress(VocalPresets.DUCK[index]);warmth.setProgress(VocalPresets.WARMTH[index]);tune.setChecked(true);updating=false;applyTune();showPreset();}
 private void showPreset(){refreshCollection();if(presetCards==null)return;for(int i=0;i<presetCards.length;i++)StudioUi.styleButton(presetCards[i],i==MonitorService.presetIndex);if(presetTitle!=null)presetTitle.setText(MonitorService.presetIndex<0?(customPresetName==null?"PERSONNALISÉ":customPresetName):VocalPresets.NAMES[MonitorService.presetIndex]);}
 private LinearLayout fold(LinearLayout root,String title,boolean open){Button toggle=StudioUi.button(this,title+(open?"  −":"  +"),false);root.addView(toggle);LinearLayout panel=StudioUi.panel(this);root.addView(panel);panel.setVisibility(open?View.VISIBLE:View.GONE);toggle.setOnClickListener(v->{boolean show=panel.getVisibility()!=View.VISIBLE;panel.setVisibility(show?View.VISIBLE:View.GONE);toggle.setText(title+(show?"  −":"  +"));});StudioUi.gap(root,10);return panel;}
 @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);manager=(AudioManager)getSystemService(AUDIO_SERVICE);updating=true;
  getWindow().setStatusBarColor(StudioUi.BG);getWindow().setNavigationBarColor(StudioUi.BG);
  LinearLayout shell=new LinearLayout(this);shell.setOrientation(LinearLayout.VERTICAL);shell.setBackgroundColor(StudioUi.BG);studioShell=shell;FrameLayout root=new FrameLayout(this);root.setBackgroundColor(StudioUi.BG);if(Build.VERSION.SDK_INT>=30){getWindow().setDecorFitsSystemWindows(false);root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());android.graphics.Insets ime=insets.getInsets(android.view.WindowInsets.Type.ime());v.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,ime.bottom));
    int visibility=ime.bottom>bars.bottom?View.GONE:View.VISIBLE;
    if(nav!=null)nav.setVisibility(visibility);
    if(sessionBar!=null)sessionBar.setVisibility(visibility);
    return insets;});}else root.setFitsSystemWindows(true);setContentView(root);root.requestApplyInsets();root.addView(shell,new FrameLayout.LayoutParams(-1,-1));
  int pad=StudioUi.dp(this,12);
  LinearLayout top=StudioUi.row(this);
  top.setGravity(Gravity.CENTER_VERTICAL);top.setBackgroundColor(StudioUi.PANEL);
  shell.addView(top,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,54)));
  Button back=StudioUi.transport(this,13,"Retour aux projets",false);
  StudioUi.iconSlot(top,back);back.setOnClickListener(v->showHome());
  LinearLayout identity=StudioUi.column(this);
  top.addView(identity,new LinearLayout.LayoutParams(0,-2,1));
  pageTitle=StudioUi.heading(this,"hiji",17);StudioUi.ellipsis(pageTitle);identity.addView(pageTitle);
  liveBadge=StudioUi.label(this,"",11,StudioUi.MUTED);
  StudioUi.ellipsis(liveBadge);identity.addView(liveBadge);
  quickMute=StudioUi.button(this,"Muet",false);quickMute.setVisibility(View.GONE);
  quickMute.setTextSize(12);quickMute.setOnClickListener(v->{
   if(desk==null)return;
   if((MonitorService.nativeDeskState()>>8)==0)showPage(3);else desk.mute();
  });top.addView(quickMute);
  Button route=StudioUi.icon(this,6,"Régler le retour casque et la carte USB");
  StudioUi.iconSlot(top,route);route.setOnClickListener(v->toggleDrawer(3));navButtons[3]=route;
  exportButton=StudioUi.icon(this,15,"Exporter le morceau en WAV 24 bits");
  StudioUi.iconSlot(top,exportButton);exportButton.setOnClickListener(v->projectsPanel.exportSong());
  status=StudioUi.label(this,"",12,StudioUi.MUTED);status.setMaxLines(4);
  FrameLayout content=new FrameLayout(this);
  studioContent=content;content.setClipChildren(true);
  shell.addView(content,new LinearLayout.LayoutParams(-1,0,1));
  drawer=StudioUi.column(this);
  drawer.setBackground(StudioUi.bg(this,0xff14141c,StudioUi.LINE,17));
  drawer.setClickable(true);drawer.setElevation(StudioUi.dp(this,10));drawer.setVisibility(View.GONE);
  LinearLayout grip=StudioUi.row(this);
  grip.setGravity(Gravity.CENTER_VERTICAL);
  drawer.addView(grip,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,58)));
  LinearLayout desc=StudioUi.column(this);
  desc.setPadding(StudioUi.dp(this,16),0,0,0);
  grip.addView(desc,new LinearLayout.LayoutParams(0,-2,1));
  drawerTitle=StudioUi.heading(this,"",17);StudioUi.ellipsis(drawerTitle);desc.addView(drawerTitle);
  drawerContext=StudioUi.label(this,"",11,StudioUi.MUTED);StudioUi.ellipsis(drawerContext);desc.addView(drawerContext);
  drawerSize=StudioUi.icon(this,18,"Agrandir le panneau");StudioUi.iconSlot(grip,drawerSize);
  drawerSize.setOnClickListener(v->{drawerExpanded=!drawerExpanded;resizeDrawer();});
  Button closeDrawer=StudioUi.icon(this,17,"Fermer le panneau");
  StudioUi.iconSlot(grip,closeDrawer);closeDrawer.setOnClickListener(v->showPage(0));
  StudioUi.line(drawer);
  drawerBody=new FrameLayout(this);drawer.addView(drawerBody,new LinearLayout.LayoutParams(-1,0,1));
  pages[0]=StudioUi.column(this);
  content.addView(pages[0],new FrameLayout.LayoutParams(-1,-1));
  for(int i=1;i<pages.length;i++){
   ScrollView sc=new ScrollView(this);
   sc.setClipToPadding(false);pageScroll[i]=sc;sc.setVisibility(View.GONE);
   drawerBody.addView(sc,new FrameLayout.LayoutParams(-1,-1));
   LinearLayout panel=StudioUi.column(this);panel.setPadding(pad,pad,pad,pad*2);
   sc.addView(panel);pages[i]=panel;
  }
  content.addView(drawer,new FrameLayout.LayoutParams(-1,-1,Gravity.BOTTOM|Gravity.END));
  content.addOnLayoutChangeListener((v,l,t,r,bt,ol,ot,or,ob)->{
   if(bt-t!=ob-ot||r-l!=or-ol)resizeDrawer();
  });
  StudioUi.line(shell);
  sessionBar=StudioUi.row(this);sessionBar.setGravity(Gravity.CENTER_VERTICAL);
  sessionBar.setBackgroundColor(StudioUi.PANEL);sessionBar.setPadding(pad,0,pad,0);
  shell.addView(sessionBar,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,48)));
  Button target=StudioUi.button(this,"Nouvelle piste",false);
  target.setBackground(StudioUi.bg(this,0xff292437,0,12));target.setTextSize(13);StudioUi.ellipsis(target);
  target.setOnClickListener(v->{if(!awaitingRecord)projectsPanel.chooseTarget();});
  sessionBar.addView(target,new LinearLayout.LayoutParams(0,StudioUi.dp(this,42),1.6f));
  LinearLayout meter=StudioUi.column(this);meter.setPadding(pad,0,pad,0);
  sessionBar.addView(meter,new LinearLayout.LayoutParams(0,-2,1f));
  meterTitle=StudioUi.label(this,"VOIX",10,StudioUi.MUTED);StudioUi.ellipsis(meterTitle);
  meter.addView(meterTitle);StudioUi.gap(meter,4);
  peak=new StudioControls.PeakBar(this);meter.addView(peak,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,6)));
  Button flow=StudioUi.button(this,"Flow AI",false);
  StudioUi.styleNav(flow,false);flow.setTextColor(StudioUi.ACC);flow.setOnClickListener(v->projectsPanel.showFlow());
  sessionBar.addView(flow);
  LinearLayout transport=StudioUi.row(this);
  transport.setGravity(Gravity.CENTER);transport.setBackgroundColor(StudioUi.PANEL);
  shell.addView(transport,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,64)));
  Button rewind=StudioUi.transport(this,10,"Retour au début",false);
  StudioUi.transportSlot(transport,rewind);rewind.setOnClickListener(v->projectsPanel.rewindShortcut());
  playTransport=StudioUi.transport(this,11,"Lecture",false);
  StudioUi.transportSlot(transport,playTransport);playTransport.setOnClickListener(v->projectsPanel.playShortcut());
  recordShortcut=StudioUi.transport(this,0,"Enregistrer",true);
  StudioUi.transportSlot(transport,recordShortcut);recordShortcut.setOnClickListener(v->requestRecord());
  Button stop=StudioUi.transport(this,12,"Arrêt",false);
  StudioUi.transportSlot(transport,stop);
  stop.setOnClickListener(v->{if(MonitorService.nativeRecording())projectsPanel.recordShortcut();else projectsPanel.stopPlayback();awaitingRecord=false;updateStatus();});
  Button repeat=StudioUi.compact(this,"Répéter","Répéter un passage en boucle",30);
  repeat.setTextColor(StudioUi.ACC);repeat.setSingleLine(true);
  StudioUi.transportSlot(transport,repeat);
  repeat.setOnClickListener(v->{if(!awaitingRecord)projectsPanel.showPractice();});
  repeat.setOnLongClickListener(v->target.performClick());
  StudioUi.line(shell);
  nav=StudioUi.row(this);nav.setBackgroundColor(StudioUi.PANEL);shell.addView(nav);
  tab(9,"Ajouter",0,"Ajouter une piste");
  tab(1,"Tune",2,"Correction vocale");
  tab(2,"FX",1,"Effets vocaux");
  tab(5,"Voix",3,"Perfect Voice et effets créatifs");
  tab(8,"Mix",24,"Mixeur");
  tab(7,"Plus",4,"Outils, édition et réglages");
  start=StudioUi.button(this,"Activer le retour casque",true);
  start.setOnClickListener(v->{
   if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de couper le retour",Toast.LENGTH_SHORT).show();}
   else if(MonitorService.running){if(MonitorService.multiMode){desk.mute();projectsPanel.stopPlayback();}stopService(new Intent(this,MonitorService.class));}
   else start();
  });
  LinearLayout more=pages[7];
  StudioUi.section(more,"SESSION");
  more.addView(status);
  StudioUi.gap(more,8);
  Button usbNav=StudioUi.button(this,"Carte son et retour casque",false);
  StudioUi.action(more,usbNav);usbNav.setOnClickListener(v->showPage(3));
  Button engineer=StudioUi.button(this,"Ingénieur du son",false);
  StudioUi.action(more,engineer);engineer.setOnClickListener(v->showPage(4));
  Button pro=StudioUi.button(this,"FX Pro",false);StudioUi.action(more,pro);pro.setOnClickListener(v->showPage(6));
  Button surprise=StudioUi.button(this,"Spectrum Lab · analyser une piste",false);
  StudioUi.action(more,surprise);surprise.setOnClickListener(v->projectsPanel.openSpectrumLab());
  StudioUi.section(more,"ÉDITION ET RÉCUPÉRATION");
  Button undoTool=StudioUi.button(this,"Annuler la reprise",false);StudioUi.action(more,undoTool);undoTool.setOnClickListener(v->projectsPanel.undoLastPunch());
  Button undoEdit=StudioUi.button(this,"Annuler la dernière édition",false);StudioUi.action(more,undoEdit);undoEdit.setOnClickListener(v->projectsPanel.undoTrackEdit());
  Button recover=StudioUi.button(this,"Récupérer les prises perdues",false);StudioUi.action(more,recover);recover.setOnClickListener(v->projectsPanel.recoverHiddenTakes());
  StudioUi.section(more,"MATÉRIEL ET EXPORT");
  Button audient=StudioUi.button(this,"Audient iD22 · diagnostic",false);
  StudioUi.action(more,audient);audient.setOnClickListener(v->{
   if(busy()||MonitorService.nativeRecording()||projectsPanel.isFinalizing()){Toast.makeText(this,"Déconnecte le retour et termine la prise avant le diagnostic",Toast.LENGTH_SHORT).show();return;}
   projectsPanel.stopPlayback();startActivity(new Intent(this,AudientActivity.class));
  });
  Button exportSong=StudioUi.button(this,"Exporter le mix · WAV 24 bits",true);StudioUi.action(more,exportSong);exportSong.setOnClickListener(v->projectsPanel.exportSong());
  LinearLayout l=pages[0];
  projectsPanel=new ProjectPanel(this);l.addView(projectsPanel,new LinearLayout.LayoutParams(-1,0,1));
  projectsPanel.bindTarget(target);projectsPanel.moveToolsTo(pages[4]);projectsPanel.attachMixer(pages[8]);projectsPanel.moveStatusTo(more);
  LinearLayout addPanel=pages[9];
  StudioUi.section(addPanel,"ACCOMPAGNEMENT");
  Button addInstrumental=StudioUi.button(this,"Importer une instrumentale",true);
  StudioUi.action(addPanel,addInstrumental);addInstrumental.setOnClickListener(v->{showPage(0);projectsPanel.instrumentalShortcut();});
  Button cover=StudioUi.button(this,"Reprise · séparer la voix",false);
  StudioUi.action(addPanel,cover);cover.setOnClickListener(v->{showPage(0);projectsPanel.coverShortcut();});
  StudioUi.section(addPanel,"VOIX");
  Button addVoice=StudioUi.button(this,"Créer une piste vide",false);
  StudioUi.action(addPanel,addVoice);addVoice.setOnClickListener(v->{projectsPanel.addEmptyTrack();showPage(0);});
  Button addExternal=StudioUi.button(this,"Importer une voix WAV",false);
  StudioUi.action(addPanel,addExternal);addExternal.setOnClickListener(v->{showPage(0);projectsPanel.importShortcut();});

  l=pages[1];
  scope=new PitchScope(this);l.addView(scope,new LinearLayout.LayoutParams(-1,StudioUi.dp(this,200)));StudioUi.gap(l,12);
  LinearLayout presets=StudioUi.panel(this);l.addView(presets);presets.addView(StudioUi.label(this,"PRÉRÉGLAGES",11,StudioUi.ACC));
  presetTitle=StudioUi.label(this,"PERSONNALISÉ",20,StudioUi.FG);presets.addView(presetTitle);
  presets.addView(StudioUi.label(this,"Correction et presets personnels · artistes dans Perfect Voice",11,StudioUi.MUTED));
  String[] shortNames={"Natural","Melodic","Hard Tune"};
  presetCards=new Button[shortNames.length];int cols=3;
  for(int i=0;i<shortNames.length;i+=cols){LinearLayout row=StudioUi.row(this);presets.addView(row);for(int k=0;k<cols;k++){int ix=i+k;if(ix>=shortNames.length){StudioUi.weighted(row,new View(this));continue;}Button card=StudioUi.button(this,shortNames[ix],false);presetCards[ix]=card;StudioUi.weighted(row,card);card.setOnClickListener(v->preset(ix));}}
  LinearLayout customRow=StudioUi.row(this);presets.addView(customRow);TextView customTitle=StudioUi.label(this,"MES PRESETS",11,StudioUi.ACC);StudioUi.weighted(customRow,customTitle);Button addCode=StudioUi.button(this,"＋",true);addCode.setContentDescription("Ajouter un preset par code");customRow.addView(addCode,new LinearLayout.LayoutParams(StudioUi.dp(this,52),-2));addCode.setOnClickListener(v->presetCodeDialog());
  customPresetList=new LinearLayout(this);customPresetList.setOrientation(LinearLayout.VERTICAL);presets.addView(customPresetList);refreshCustomPresets();
  StudioUi.gap(l,12);
  LinearLayout pitch=StudioUi.panel(this);l.addView(pitch,0);pitch.addView(StudioUi.label(this,"TONALITÉ ET GAMME",11,StudioUi.ACC));
  tune=new Switch(this);tune.setMinimumHeight(StudioUi.dp(this,48));tune.setText("Correction vocale");tune.setChecked(MonitorService.tune);pitch.addView(tune);
  LinearLayout musical=StudioUi.row(this);pitch.addView(musical);
  LinearLayout left=StudioUi.column(this),right=StudioUi.column(this);
  musical.addView(left,new LinearLayout.LayoutParams(0,-2,1));
  musical.addView(right,new LinearLayout.LayoutParams(0,-2,2));
  key=spinner(left,"Tonalité","C","C#","D","D#","E","F","F#","G","G#","A","A#","B");key.setSelection(MonitorService.key);
  scale=spinner(right,"Gamme","Chromatique","Majeure","Mineure naturelle");scale.setSelection(MonitorService.scale);
  StudioUi.gap(pitch,6);
  voiceRange=spinner(pitch,"Tessiture · réglable à l’arrêt","Grave · 55–600 Hz","Alto / ténor · 80–1 000 Hz","Soprano · 140–1 400 Hz","Large · 55–1 400 Hz","Aigus stables · 55–1 400 Hz");
  if(!busy())MonitorService.range=Math.max(0,Math.min(4,getSharedPreferences("voice_profile",MODE_PRIVATE).getInt("range",4)));
  voiceRange.setSelection(MonitorService.range);
  pitch.addView(StudioUi.label(this,"Aigus stables limite les sauts de note pendant le vibrato et garde tes graves.",12,StudioUi.MINT));
  StudioUi.gap(pitch,8);
  amount=knob(pitch,"Correction",100,MonitorService.amount);
  speed=knob(pitch,"Retune",200,MonitorService.speed);
  analyzeButton=StudioUi.button(this,"Détecter la tonalité d’un fichier",false);pitch.addView(analyzeButton);
  keyResult=StudioUi.label(this,"Importer un fichier audio, puis confirmer la tonalité.",12,StudioUi.MUTED);pitch.addView(keyResult);
  applyKey=StudioUi.button(this,"Appliquer la tonalité proposée",false);applyKey.setEnabled(false);pitch.addView(applyKey);LinearLayout.LayoutParams pitchParams=new LinearLayout.LayoutParams(-1,-2);pitchParams.bottomMargin=pad;pitch.setLayoutParams(pitchParams);
  analyzeButton.setOnClickListener(v->{Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,20);});
  applyKey.setOnClickListener(v->{if(detectedKey!=null){key.setSelection(detectedKey.key);scale.setSelection(detectedKey.mode);applyTune();}});
  values=StudioUi.label(this,"",11,StudioUi.ACC);StudioUi.gap(presets,8);presets.addView(values);
  StudioUi.gap(l,10);
  LinearLayout adv=fold(l,"Réglages vocaux avancés · MAX",false);
  qualityMode=spinner(adv,"Qualité DSP","Eco","HQ (mode précédent)","MAX (plus de CPU)");qualityMode.setSelection(MonitorService.quality);
  latencyMode=spinner(adv,"Latence du moteur · modifier à l'arrêt","Live","Live+ (10 ms DSP)","Studio (40 ms DSP)");latencyMode.setSelection(MonitorService.latency);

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
  StudioUi.gap(l,10);
  LinearLayout mixPanel=StudioUi.panel(this);l.addView(mixPanel);
  mixPanel.addView(StudioUi.caption(this,"CHAÎNE VOCALE"));
  StudioUi.gap(mixPanel,5);
  mixPanel.addView(StudioUi.label(this,"Glisse vers le haut ou le bas. Touche à gauche ou à droite pour ajuster d’un cran.",12,StudioUi.MUTED));
  LinearLayout colorRow=StudioUi.row(this);mixPanel.addView(colorRow);
  comp=dial(colorRow,"Comp.","%",100,MonitorService.comp,StudioUi.ACC);
  tone=dial(colorRow,"Couleur","tone",200,MonitorService.tone+100,StudioUi.GOLD);
  warmth=dial(colorRow,"Chaleur","%",100,MonitorService.warmth,StudioUi.GOLD);
  StudioUi.gap(mixPanel,8);
  LinearLayout roomRow=StudioUi.row(this);mixPanel.addView(roomRow);
  space=dial(roomRow,"Réverb","%",100,MonitorService.space,StudioUi.MINT);
  echo=dial(roomRow,"Delay","%",100,MonitorService.echo,StudioUi.MINT);
  duck=dial(roomRow,"Ducking","%",100,MonitorService.duck,StudioUi.ACC);
  StudioUi.gap(mixPanel,12);
  StudioUi.section(mixPanel,"HYPERPOP");
  LinearLayout hyperRow=StudioUi.row(this);mixPanel.addView(hyperRow);
  doubles=dial(hyperRow,"Double","%",100,MonitorService.doubles,StudioUi.ACC);
  octave=dial(hyperRow,"Octave +12","%",100,MonitorService.octave,StudioUi.MINT);
  LinearLayout gritRow=StudioUi.row(this);mixPanel.addView(gritRow);
  grit=dial(gritRow,"Grain","%",100,MonitorService.grit,StudioUi.GOLD);
  chop=dial(gritRow,"Découpe","%",100,MonitorService.chop,StudioUi.ACC);
  mixPanel.addView(StudioUi.label(this,"La découpe suit les BPM. Pour adoucir les aigus, baisse le grain puis l’octave.",12,StudioUi.MUTED));
  StudioUi.gap(mixPanel,8);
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
  desk=new UsbDesk(this,l,start,()->{if(!busy())refresh();scheduleUsbRescan();},()->projectsPanel.stopPlayback(),()->audient.performClick());
  LinearLayout usb=fold(l,"Appareils et réglages audio",false);
  input=spinner(usb,"Entrée USB");output=spinner(usb,"Sortie USB");
  AdapterView.OnItemSelectedListener pickRoute=new AdapterView.OnItemSelectedListener(){
   public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(!busy())bindDesk();}
   public void onNothingSelected(AdapterView<?> p){}
  };
  input.setOnItemSelectedListener(pickRoute);output.setOnItemSelectedListener(pickRoute);
  buffer=spinner(usb,"Tampon de sortie · augmente si ça craque","1","2","3","4","5","6","7","8");
  buffer.setSelection(MonitorService.bursts-1);
  mix=new Switch(this);mix.setText("Partage audio avec les autres applis");mix.setChecked(MonitorService.mix);usb.addView(mix);
  StudioUi.gap(usb,12);
  gain=knob(usb,"Niveau voix · prise traitée",100,MonitorService.gain);
  usb.addView(StudioUi.label(this,"Ce niveau règle aussi ta voix dans le retour. Le réglage d’écoute en mode studio est indépendant.",12,StudioUi.MUTED));
  StudioUi.gap(usb,12);
  stats=StudioUi.label(this,"",11,StudioUi.MUTED);stats.setTextIsSelectable(true);usb.addView(stats);
  Button copyAudio=StudioUi.button(this,"Copier le diagnostic audio",false);
  usb.addView(copyAudio);copyAudio.setOnClickListener(v->{
   StringBuilder data=new StringBuilder("Hiji 19 · ").append(MonitorService.status).append("\n");
   for(AudioDeviceInfo d:ins)data.append("IN ").append(d.getProductName()).append(" ").append(java.util.Arrays.toString(d.getChannelCounts())).append(" · ").append(java.util.Arrays.toString(d.getSampleRates())).append("\n");
   for(AudioDeviceInfo d:outs)data.append("OUT ").append(d.getProductName()).append(" ").append(java.util.Arrays.toString(d.getChannelCounts())).append(" · ").append(java.util.Arrays.toString(d.getSampleRates())).append("\n");
   data.append("Micro ").append(desk.mic()+1).append(" · paire ").append(UsbProfile.pair(desk.pair())).append(" · profil ").append(voiceRange.getSelectedItem()).append("\n").append(MonitorService.nativeStats());
   android.content.ClipboardManager cb=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
   if(cb!=null)cb.setPrimaryClip(android.content.ClipData.newPlainText("Hiji USB",data));
  });
  showPreset();
  tune.setOnCheckedChangeListener((v,on)->applyTune());
  AdapterView.OnItemSelectedListener listen=new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){applyTune();}public void onNothingSelected(AdapterView<?> p){}};
  key.setOnItemSelectedListener(listen);scale.setOnItemSelectedListener(listen);qualityMode.setOnItemSelectedListener(listen);latencyMode.setOnItemSelectedListener(listen);voiceRange.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   public void onItemSelected(AdapterView<?> p,View v,int pos,long id){
    if(!busy()&&!updating){MonitorService.range=pos;getSharedPreferences("voice_profile",MODE_PRIVATE).edit().putInt("range",pos).apply();applyTune();}
   }
   public void onNothingSelected(AdapterView<?> p){}
  });
  SeekBar.OnSeekBarChangeListener knobs=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){if((u||(!updating&&s instanceof StudioControls.Dial))&&(selectedFx>=0||selectedArtist>=0||MonitorService.presetIndex>=0||customPresetName!=null)){selectedFx=-1;selectedArtist=-1;MonitorService.presetIndex=-1;customPresetName=null;showPreset();}updateReadout(s);applyTune();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};
  doubles.setOnSeekBarChangeListener(knobs);octave.setOnSeekBarChangeListener(knobs);
  grit.setOnSeekBarChangeListener(knobs);chop.setOnSeekBarChangeListener(knobs);
  formant.setOnSeekBarChangeListener(knobs);tracking.setOnSeekBarChangeListener(knobs);transition.setOnSeekBarChangeListener(knobs);linkedTransition.setOnCheckedChangeListener((v,on)->applyTune());amount.setOnSeekBarChangeListener(knobs);speed.setOnSeekBarChangeListener(knobs);gain.setOnSeekBarChangeListener(knobs);humanize.setOnSeekBarChangeListener(knobs);flex.setOnSeekBarChangeListener(knobs);vibrato.setOnSeekBarChangeListener(knobs);comp.setOnSeekBarChangeListener(knobs);space.setOnSeekBarChangeListener(knobs);echo.setOnSeekBarChangeListener(knobs);tone.setOnSeekBarChangeListener(knobs);warmth.setOnSeekBarChangeListener(knobs);duck.setOnSeekBarChangeListener(knobs);bpm.setOnSeekBarChangeListener(knobs);tempoSync.setOnCheckedChangeListener((v,on)->applyTune());classic.setOnCheckedChangeListener((v,on)->applyTune());
  refresh();manager.registerAudioDeviceCallback(devices,h);updating=false;applyTune();showPage(b==null?0:b.getInt("studioPage",0));home=new ProjectLibrary(this,projectsPanel,this::openStudio,this::virtualDialog);root.addView(home,new FrameLayout.LayoutParams(-1,-1));if(b!=null&&!b.getBoolean("homeVisible",true)&&projectsPanel.openProject(b.getString("projectId",""))){openStudio();showPage(b.getInt("studioPage",0));}else showHome();updateStatus();
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!busy())requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},2);
 }
 private void start(){if(busy())return;if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){waitingMonitorPermission=!awaitingRecord&&!virtualRequested;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},1);return;}
  refresh();
  if(ins.isEmpty()||outs.isEmpty()){scheduleUsbRescan();MonitorService.status="Route audio USB non disponible · reconnecte la carte et relance Détecter";awaitingRecord=false;updateStatus();showPage(3);Toast.makeText(this,MonitorService.status,Toast.LENGTH_LONG).show();return;}
  boolean multi=desk.multi()&&!virtualRequested;
  if(awaitingRecord&&multi)Toast.makeText(this,"REC · retour USB coupé. Touche Muet pour choisir ton écoute.",Toast.LENGTH_LONG).show();
  int inIndex=input.getSelectedItemPosition(),outIndex=output.getSelectedItemPosition();
  if(inIndex<0||inIndex>=ins.size()||outIndex<0||outIndex>=outs.size()||multi&&desk.rate()==0||!multi&&desk.mic()>1){
   awaitingRecord=false;showPage(3);
   Toast.makeText(this,"Vérifie les appareils, la fréquence et le canal du micro.",Toast.LENGTH_LONG).show();return;
  }
  if(multi&&projectsPanel!=null)projectsPanel.stopPlayback();
  applyTune();
  MonitorService.starting=true;MonitorService.status="Connexion…";
  Intent i=new Intent(this,MonitorService.class).putExtra("input",ins.get(inIndex).getId()).putExtra("output",outs.get(outIndex).getId())
     .putExtra("channel",desk.mic()).putExtra("bursts",buffer.getSelectedItemPosition()+1).putExtra("mix",mix.isChecked())
     .putExtra("virtual",virtualRequested).putExtra("multi",multi).putExtra("pair",desk.pair()).putExtra("usbRate",desk.rate());
  try{startForegroundService(i);}catch(RuntimeException ex){MonitorService.starting=false;MonitorService.status="Erreur : "+ex.getMessage();}
  updateStatus();
 }
 private java.util.Map<String,SeekBar> mixControls(){
  java.util.Map<String,SeekBar> m=new java.util.LinkedHashMap<>();m.put("amount",amount);m.put("retune_ms",speed);m.put("humanize",humanize);m.put("flex",flex);m.put("vibrato",vibrato);m.put("compression",comp);m.put("reverb",space);m.put("delay",echo);m.put("tone",tone);m.put("warmth",warmth);m.put("ducking",duck);m.put("formant_tenths",formant);m.put("tracking",tracking);m.put("doubles",doubles);m.put("octave",octave);m.put("grit",grit);m.put("chop",chop);return m;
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
  undoMix=snapshotMix();selectedArtist=-1;selectedFx=-1;updating=true;for(java.util.Map.Entry<String,SeekBar> e:mixControls().entrySet())e.getValue().setProgress(code.values.getOrDefault(e.getKey(),0)+offset(e.getKey()));
  if(code.values.containsKey("doubles"))matchFlowTempo();
  classic.setChecked(code.values.get("classic")==1);int tr=code.values.get("transition_ms");linkedTransition.setChecked(tr<0);transition.setProgress(Math.max(0,tr));tempoSync.setChecked(code.values.get("tempo_sync")==1);tune.setChecked(true);MonitorService.presetIndex=-1;customPresetName=code.name;updating=false;applyTune();showPreset();return true;
 }
 private void saveCode(PresetCode code){
  if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de changer de preset",Toast.LENGTH_SHORT).show();return;}
  if(!presetPrefs().contains(code.name)&&presetPrefs().getAll().size()>=MAX_CUSTOM_PRESETS){Toast.makeText(this,"Limite de 64 presets : supprime un preset",Toast.LENGTH_LONG).show();return;}
  if(!presetPrefs().edit().putString(code.name,code.encode()).commit()){Toast.makeText(this,"Sauvegarde impossible",Toast.LENGTH_LONG).show();return;}applyCode(code);refreshCustomPresets();
 }
 private void presetCodeDialog(){
  if(MonitorService.nativeRecording()){Toast.makeText(this,"Termine la prise avant de changer de preset",Toast.LENGTH_SHORT).show();return;}
  LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);int pad=StudioUi.dp(this,16);panel.setPadding(pad,pad,pad,pad);panel.addView(StudioUi.label(this,"Colle un code AT1 ou AT2 généré par ChatGPT. Il contient l’AutoTune et les effets, sans modifier la tonalité de ton morceau ni le niveau du monitoring.",13,StudioUi.MUTED));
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
 private void showHome(){
  if(MonitorService.nativeRecording()||awaitingRecord||projectsPanel.isFinalizing()){
   Toast.makeText(this,"Termine la prise ou le rendu avant de quitter",Toast.LENGTH_SHORT).show();return;
  }
  projectsPanel.stopPlayback();
  if(MonitorService.running||MonitorService.starting)stopService(new Intent(this,MonitorService.class));
  homeVisible=true;
  showPage(0);
  home.refresh();studioShell.setVisibility(View.GONE);home.setVisibility(View.VISIBLE);
 }
 private void openStudio(){virtualRequested=false;if(MonitorService.virtualMode)stopService(new Intent(this,MonitorService.class));homeVisible=false;home.setVisibility(View.GONE);studioShell.setVisibility(View.VISIBLE);for(int i=1;i<pages.length;i++)pageScroll[i].scrollTo(0,0);showPage(0);updateStatus();}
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
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){super.onRequestPermissionsResult(request,permissions,grants);if(request==1&&waitingMonitorPermission){waitingMonitorPermission=false;if(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED&&!homeVisible)start();return;}if(request==1&&virtualRequested&&!awaitingRecord){if(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED)start();else virtualRequested=false;return;}if(request==1&&awaitingRecord){if(grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED){recordDeadline=android.os.SystemClock.elapsedRealtime()+REC_TIMEOUT;start();}else{awaitingRecord=false;Toast.makeText(this,"Permission micro nécessaire",Toast.LENGTH_LONG).show();}}}
 @Override public void onBackPressed(){if(!homeVisible){if(currentPage!=0)showPage(0);else showHome();return;}super.onBackPressed();}
 @Override protected void onResume(){super.onResume();if(!busy())refresh();scheduleUsbRescan();h.removeCallbacks(tick);h.post(tick);}
 @Override protected void onPause(){if(projectsPanel!=null)projectsPanel.pausePractice();h.removeCallbacks(tick);super.onPause();}
 @Override protected void onDestroy(){if(drawer!=null)drawer.animate().cancel();h.removeCallbacks(tick);h.removeCallbacks(usbRescan);manager.unregisterAudioDeviceCallback(devices);analysis.shutdownNow();if(projectsPanel!=null)projectsPanel.close();super.onDestroy();}
}
