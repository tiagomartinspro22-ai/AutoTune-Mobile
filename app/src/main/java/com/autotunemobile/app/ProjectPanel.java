package com.autotunemobile.app;
import android.app.Activity;
import android.content.Intent;
import android.media.MediaPlayer;
import android.net.Uri;
import android.view.View;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Local projects, non-destructive takes and the multitrack arrangement. */
final class ProjectPanel extends LinearLayout {
 static final int EXPORT=41,IMPORT=42,INSTRUMENTAL=43,MASTER=44,COVER=45;
 private final Activity host;
 private final File root;
 private final Spinner projects,takes;
 private final Button record,stop,play,export,newProject,importWav,cleanVoice,autoVocal;
 private final TextView message;
 private final LinearLayout tools;
 private final TakeTimeline timeline;
 private int waveformRevision=0;
 private int pendingSeek=0;
 private long recStarted=0;
 private int recordOffset=0;
 private File activeTake,armedTrack,punchTarget,emptyTarget;
 private int punchLevel=100;
 private TextView armedLabel;
 private String displayedProject="";
 private final java.util.Map<File,TakeTimeline.Clip> waveCache=new HashMap<>();
 private final Set<File> previewOnly=new HashSet<>();
 private final ArrayList<File> laneFiles=new ArrayList<>();
 private final EditText name;
 private final ArrayList<File> dirs=new ArrayList<>(),wavs=new ArrayList<>();
 private MediaPlayer player;
 private final SessionPlayback session;
 private final Map<File,Integer> levels=new HashMap<>();
 private boolean preparingRecord=false,sessionPlaying=false;
 private LinearLayout mixer;
 private File instrumentalProject,coverProject;
 private Button coverOriginal,coverBacking;
 private LinearLayout coverControls;

 private File exporting,importProject;
 private Button masterButton;
 private List<MasterExport.Track> pendingMaster;
 private boolean importing=false,rendering=false;
 private boolean refreshing=false,wasRecording=false;
 private boolean confirmPunch=false;
 private final ExecutorService io=Executors.newSingleThreadExecutor();
 ProjectPanel(Activity c){
  super(c);host=c;session=new SessionPlayback(c);root=new File(c.getFilesDir(),"projects");root.mkdirs();
  setOrientation(VERTICAL);
  timeline=new TakeTimeline(c,new TakeTimeline.Listener(){public void select(int row){if(!MonitorService.nativeRecording()&&!preparingRecord&&!rendering&&row>=0&&row<laneFiles.size()){int ix=wavs.indexOf(laneFiles.get(row));if(ix>=0){takes.setSelection(ix);timeline.setSelection(row);File file=laneFiles.get(row);armedTrack=PunchEdit.canPunch(file)||EmptyTrack.is(file)?file:null;updateArmed();if(CoverPair.track(file))switchCover(CoverPair.original(file));}}}public void addTrack(){addEmptyTrack();}public void context(int row){showTrackMenu(row);}public void seek(float seconds){if(MonitorService.nativeRecording()||preparingRecord)return;boolean resume=session.active();session.stop();sessionPlaying=false;pendingSeek=ClipOffset.clamp(Math.round(seconds*1000));if(player!=null)try{player.seekTo(Math.min(pendingSeek,player.getDuration()));}catch(IllegalStateException ignored){}timeline.setPosition(seconds);if(resume)playSession();}});
  coverControls=StudioUi.row(c);coverControls.setVisibility(View.GONE);coverOriginal=StudioUi.button(c,"Original",false);coverBacking=StudioUi.button(c,"Sans voix",false);StudioUi.weighted(coverControls,coverOriginal);StudioUi.weighted(coverControls,coverBacking);addView(coverControls,new LayoutParams(-1,-2));coverOriginal.setOnClickListener(v->switchCover(true));coverBacking.setOnClickListener(v->switchCover(false));
  buildRuler(c);
  name=new EditText(c);name.setSingleLine(true);name.setHint("Nom du projet");
  newProject=StudioUi.button(c,"+ Nouveau projet",false);
  projects=new Spinner(c);
  LinearLayout transport=StudioUi.row(c);
  record=StudioUi.button(c,"● Enregistrer",true);StudioUi.weighted(transport,record);
  stop=StudioUi.button(c,"■ Fin de prise",false);StudioUi.weighted(transport,stop);
  message=StudioUi.label(c,"Démarre le monitoring USB avant une prise.",12,StudioUi.MUTED);message.setTextSize(11);message.setMaxLines(1);message.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int count){String value=s.toString();if(!message.isShown()&&!value.isEmpty()&&!value.startsWith("● REC"))Toast.makeText(host,value,Toast.LENGTH_SHORT).show();}public void afterTextChanged(android.text.Editable e){}});message.setEllipsize(android.text.TextUtils.TruncateAt.END);addView(message);
  masterButton=StudioUi.button(c,"Exporter le morceau · WAV 24 bits",true);masterButton.setOnClickListener(v->requestMaster());
  armedLabel=StudioUi.label(c,"",12,StudioUi.ACC);
  removeView(message);message.setMaxLines(3);
  LinearLayout info=StudioUi.column(c);
  info.addView(armedLabel);info.addView(message);
  addView(info,0,new LayoutParams(-1,-2));
  takes=new Spinner(c);tools=new LinearLayout(c);tools.setOrientation(VERTICAL);addView(tools);tools.addView(StudioUi.label(c,"PRISE SÉLECTIONNÉE",11,StudioUi.ACC));takes.setMinimumHeight(StudioUi.dp(c,48));tools.addView(takes);
  LinearLayout actions=StudioUi.row(c);tools.addView(actions);
  play=StudioUi.button(c,"Écouter",false);StudioUi.weighted(actions,play);
  export=StudioUi.button(c,"Exporter WAV",false);StudioUi.weighted(actions,export);
  newProject.setOnClickListener(v->{String s=name.getText().toString().trim().replaceAll("[^\\p{L}\\p{N} _-]","_");if(s.isEmpty()){message.setText("Donne un nom au projet");return;}File p=new File(root,s+"_"+System.currentTimeMillis());if(p.mkdir()){name.setText("");refresh(p);}else message.setText("Création impossible");});
  projects.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> v){}public void onItemSelected(AdapterView<?> v,View item,int pos,long id){if(!refreshing)refreshTakes();}});
  record.setOnClickListener(v->prepareRecording());
  stop.setOnClickListener(v->{session.stop();sessionPlaying=false;preparingRecord=false;finishRecording();update();});
  play.setOnClickListener(v->playSession());
  export.setOnClickListener(v->{exporting=selectedTake();if(!EmptyTrack.audio(exporting)||CoverPair.original(exporting))return;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("audio/wav").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,exporting.getParentFile().getName()+"_"+exporting.getName());host.startActivityForResult(i,EXPORT);});
  importWav=StudioUi.button(c,"Importer une voix WAV externe (Graillon / autre)",false);StudioUi.action(tools,importWav);
  importWav.setOnClickListener(v->{importProject=selectedProject();if(importProject==null||MonitorService.nativeRecording()||importing)return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);host.startActivityForResult(i,IMPORT);});
  StudioUi.section(tools,"TRAITEMENT LOCAL");
  tools.addView(StudioUi.label(c,"Traitement d’une prise sélectionnée. L’original est conservé.",12,StudioUi.MUTED));
  cleanVoice=StudioUi.button(c,"Voice Cleaner · doux",false);StudioUi.action(tools,cleanVoice);cleanVoice.setOnClickListener(v->renderVoice(VocalEngineer.CLEAN));
  autoVocal=StudioUi.button(c,"AutoMix vocal · niveau & dynamique",true);StudioUi.action(tools,autoVocal);autoVocal.setOnClickListener(v->renderVoice(VocalEngineer.MIX));
  Button flow=StudioUi.button(c,"Flow AI · paroles synchronisées",true);StudioUi.action(tools,flow);flow.setOnClickListener(v->showFlow());
  refresh(null);update();
 }
 private File selectedProject(){int i=projects.getSelectedItemPosition();return i>=0&&i<dirs.size()?dirs.get(i):null;}
 private File selectedTake(){int i=takes.getSelectedItemPosition();return i>=0&&i<wavs.size()?wavs.get(i):null;}
 private void adapter(Spinner s,ArrayList<String> labels){if(labels.isEmpty())labels.add("Aucun fichier");ArrayAdapter<String> a=new ArrayAdapter<>(host,android.R.layout.simple_spinner_item,labels);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);}
 private void refresh(File selected){refreshing=true;dirs.clear();File[] fs=root.listFiles(File::isDirectory);if(fs!=null){Arrays.sort(fs,Comparator.comparingLong(File::lastModified).reversed());dirs.addAll(Arrays.asList(fs));}ArrayList<String> a=new ArrayList<>();for(File d:dirs)a.add(d.getName());adapter(projects,a);if(selected!=null&&dirs.contains(selected))projects.setSelection(dirs.indexOf(selected));refreshing=false;refreshTakes();}
 private void refreshTakes(){File previous=selectedTake();wavs.clear();ArrayList<String> a=new ArrayList<>();File p=selectedProject();if(p!=null){File[] fs=p.listFiles(File::isDirectory);if(fs!=null){Arrays.sort(fs,Comparator.comparingLong(File::lastModified).thenComparing(File::getName));for(File folder:fs){if(folder.getName().startsWith(".")||SafeCapture.hidden(folder))continue;List<File> leaves;try{leaves=TrackEdit.leaves(folder);}catch(IOException ex){leaves=Collections.singletonList(folder);message.setText(ex.getMessage());}for(File leaf:leaves){File take=PunchEdit.active(leaf);if(EmptyTrack.visible(take)){wavs.add(new File(take,EmptyTrack.NAME));a.add("Piste voix vide");}for(String n:new String[]{CoverPair.ORIGINAL,"instrumental.audio","wet.wav","raw.wav","external.wav","clean.wav","automix.wav"}){File w=new File(take,n);if(EmptyTrack.audio(w)&&!(activeTake!=null&&take.equals(activeTake))){wavs.add(w);a.add(take.getName()+" · "+(CoverPair.track(w)||n.equals("instrumental.audio")?CoverPair.label(w):n.equals("clean.wav")?"Nettoyée":n.equals("automix.wav")?"AutoMix vocal":n.equals("external.wav")?"Rendu externe":n.equals("wet.wav")?"Traitée":"Brute"));}}}}}}adapter(takes,a);if(activeTake!=null&&wavs.contains(new File(activeTake,"wet.wav")))takes.setSelection(wavs.indexOf(new File(activeTake,"wet.wav")));else if(armedTrack!=null&&wavs.contains(armedTrack))takes.setSelection(wavs.indexOf(armedTrack));else if(previous!=null&&wavs.contains(previous))takes.setSelection(wavs.indexOf(previous));loadTimeline();}
 private void loadTimeline(){
  int rev=++waveformRevision;ArrayList<File> files=new ArrayList<>();for(File w:wavs){if(w.getName().equals("raw.wav")&&wavs.contains(new File(w.getParentFile(),"wet.wav")))continue;files.add(w);}Map<File,Integer> oldOrder=new HashMap<>();for(int i=0;i<laneFiles.size();i++)oldOrder.putIfAbsent(TrackEdit.top(laneFiles.get(i).getParentFile()),i);files.sort(Comparator.comparingInt((File w)->CoverPair.original(w)?0:w.getName().equals("instrumental.audio")?1:2).thenComparingInt(w->oldOrder.getOrDefault(TrackEdit.top(w.getParentFile()),Integer.MAX_VALUE)));laneFiles.clear();laneFiles.addAll(files);updateArmed();refreshCoverToggle();rebuildMixer();
  int backingCount=0;
  for(File f:files)if(CoverPair.original(f)||f.getName().equals("instrumental.audio"))backingCount++;
  timeline.setBackingCount(backingCount);
  String id=projectId();
  if(!id.equals(displayedProject)){
   displayedProject=id;waveCache.clear();previewOnly.clear();restoreFlow(id);
  }
  ArrayList<TakeTimeline.Clip> placeholder=new ArrayList<>();for(File file:files)placeholder.add(waveCache.getOrDefault(file,new TakeTimeline.Clip(EmptyTrack.is(file)?"Voix vide":CoverPair.track(file)||file.getName().equals("instrumental.audio")?CoverPair.label(file):file.getName().equals("external.wav")?"Audio importé":"Voix",0,new float[0])));timeline.setClips(placeholder,laneSelection());
  Map<File,TakeTimeline.Clip> cached=new HashMap<>(waveCache);Set<File> needsRead=new HashSet<>(previewOnly);
  io.execute(()->{ArrayList<TakeTimeline.Clip> clips=new ArrayList<>();
   for(File file:files){if(EmptyTrack.is(file)){clips.add(new TakeTimeline.Clip("Voix vide",0,new float[0]));continue;}TakeTimeline.Clip previous=cached.get(file);if(previous!=null&&previous.seconds>0&&!needsRead.contains(file)){clips.add(previous);continue;}
    String n=file.getName().replace(".wav","");float seconds=0;float[] peaks=new float[0];
    try{VocalEngineer.Format fmt=VocalEngineer.format(file);seconds=fmt.frames()/(float)fmt.rate;peaks=new float[512];try(RandomAccessFile r=new RandomAccessFile(file,"r")){
     for(int k=0;k<peaks.length;k++){long center=(long)(fmt.frames()*(k+.5)/peaks.length);long first=Math.max(0,center-64);r.seek(fmt.offset+first*fmt.align);int count=(int)Math.min(128,fmt.frames()-first);float max=0;for(int i=0;i<count*fmt.ch;i++){int v=0;for(int b=0;b<fmt.bits/8;b++){int x=r.read();if(x<0)throw new EOFException();v|=x<<(8*b);}if(fmt.bits<32)v=(v<<(32-fmt.bits))>>(32-fmt.bits);max=Math.max(max,(float)Math.abs(v/Math.scalb(1.0,fmt.bits-1)));}peaks[k]=max;}
    }}catch(Exception ignored){if(file.getName().equals("instrumental.audio")){android.media.MediaMetadataRetriever mm=new android.media.MediaMetadataRetriever();try{mm.setDataSource(file.getAbsolutePath());String ms=mm.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);if(ms!=null)seconds=Long.parseLong(ms)/1000f;}catch(Exception ex){}finally{try{mm.release();}catch(Exception ex){}}}}
    String label=CoverPair.track(file)||n.equals("instrumental.audio")?CoverPair.label(file):n.equals("raw")?"Voix brute":n.equals("wet")?"Voix traitée":n.equals("clean")?"Nettoyée":n.equals("automix")?"AutoMix":"Audio importé";clips.add(seconds<=0&&previous!=null?previous:new TakeTimeline.Clip(label,seconds,peaks,ClipOffset.read(file.getParentFile())/1000f));
   }
   host.runOnUiThread(()->{if(!host.isDestroyed()&&rev==waveformRevision){for(int i=0;i<files.size();i++){waveCache.put(files.get(i),clips.get(i));previewOnly.remove(files.get(i));}timeline.setClips(clips,laneSelection());}});
  });
 }
 private int laneSelection(){File w=selectedTake();if(w==null)return -1;int i=laneFiles.indexOf(w);return i>=0?i:laneFiles.indexOf(new File(w.getParentFile(),"wet.wav"));}
 private int level(File file){return levels.getOrDefault(file,host.getPreferences(Activity.MODE_PRIVATE).getInt("vol:"+file.getAbsolutePath(),EmptyTrack.is(file)||new File(file.getParentFile(),"monitor-level").exists()?100:file.getName().equals("clean.wav")||file.getName().equals("automix.wav")?0:80));}
 void attachMixer(LinearLayout destination){
  if(mixer!=null&&mixer.getParent()!=null)((android.view.ViewGroup)mixer.getParent()).removeView(mixer);
  mixer=new LinearLayout(host);mixer.setOrientation(VERTICAL);destination.addView(mixer,new LayoutParams(-1,-2));rebuildMixer();
 }
 void showMixer(){
  if(mixer!=null&&mixer.getParent()!=null)((android.view.ViewGroup)mixer.getParent()).removeView(mixer);
  mixer=new LinearLayout(host);mixer.setOrientation(VERTICAL);int pad=StudioUi.dp(host,12);mixer.setPadding(pad,pad,pad,pad);rebuildMixer();
  ScrollView s=new ScrollView(host);s.addView(mixer);new android.app.AlertDialog.Builder(host).setTitle("Mixeur · volume par piste").setView(s).setPositiveButton("Fermer",null).show();
 }
 private String gainDb(int percent){return percent==0?"−∞ dB":String.format(java.util.Locale.ROOT,"%+.1f dB",20*Math.log10(percent/100.0));}
 private void rebuildMixer(){
  if(mixer==null)return;
  mixer.removeAllViews();
  if(laneFiles.isEmpty()){
   mixer.addView(StudioUi.label(host,"Ajoute une instrumentale ou une voix pour régler son niveau.",14,StudioUi.MUTED));
   return;
  }
  HorizontalScrollView scroll=new HorizontalScrollView(host);
  mixer.addView(scroll,new LayoutParams(-1,-2));
  LinearLayout strips=StudioUi.row(host);
  scroll.addView(strips,new FrameLayout.LayoutParams(-2,-2));
  android.content.SharedPreferences prefs=host.getPreferences(Activity.MODE_PRIVATE);
  for(int i=0;i<laneFiles.size();i++){
   final File file=laneFiles.get(i);
   boolean instrumental=CoverPair.track(file)||file.getName().equals("instrumental.audio");
   String label=instrumental?CoverPair.label(file):EmptyTrack.is(file)?"Voix vide":
    file.getName().equals("wet.wav")?"Voix":file.getName().equals("external.wav")?"Import":
    file.getName().equals("clean.wav")?"Nettoyée":file.getName().equals("automix.wav")?"AutoMix":"Voix brute";
   int accent=StudioUi.track(i);
   LinearLayout strip=StudioUi.panel(host);
   strip.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
   int pad=StudioUi.dp(host,7);
   strip.setPadding(pad,pad,pad,pad);
   LayoutParams sp=new LayoutParams(StudioUi.dp(host,96),-2);
   sp.setMargins(StudioUi.dp(host,3),0,StudioUi.dp(host,3),0);strips.addView(strip,sp);
   TextView id=StudioUi.caption(host,String.format(Locale.ROOT,"%02d",i+1));
   id.setTextColor(accent);strip.addView(id);
   TextView title=StudioUi.label(host,label,12,StudioUi.FG);
   title.setMaxLines(2);title.setGravity(android.view.Gravity.CENTER);
   strip.addView(title,new LayoutParams(-1,StudioUi.dp(host,36)));
   TextView value=StudioUi.label(host,"",12,accent);
   value.setTypeface(android.graphics.Typeface.MONOSPACE);strip.addView(value);
   FrameLayout rail=new FrameLayout(host);
   strip.addView(rail,new LayoutParams(StudioUi.dp(host,56),StudioUi.dp(host,142)));
   SeekBar slider=new StudioControls.Fader(host,accent);
   slider.setMax(100);slider.setProgress(level(file));slider.setContentDescription("Gain de la piste "+(i+1)+" "+label);
   rail.addView(slider,new FrameLayout.LayoutParams(StudioUi.dp(host,142),StudioUi.dp(host,48),android.view.Gravity.CENTER));
   String restoreKey="muteRestore:"+file.getAbsolutePath();
   Button mute=StudioUi.button(host,"Mute",false);
   mute.setContentDescription("Couper ou restaurer la piste "+(i+1)+" "+label);
   strip.addView(mute,new LayoutParams(-1,-2));
   boolean inactive=instrumental&&!CoverPair.audible(file,coverGuide());
   if(inactive)strip.addView(StudioUi.label(host,"Guide inactif",10,StudioUi.MUTED));
   int[] last={slider.getProgress()==0?Math.max(1,Math.min(100,prefs.getInt(restoreKey,80))):slider.getProgress()};
   Runnable sync=()->{
    int progress=slider.getProgress();value.setText(gainDb(progress));
    boolean muted=progress==0;
    if(muted!=mute.isSelected()){
     StudioUi.styleButton(mute,muted);mute.setSelected(muted);mute.setText(muted?"Muet":"Mute");
    }
   };
   sync.run();
   Runnable save=()->prefs.edit().putInt("vol:"+file.getAbsolutePath(),slider.getProgress()).putInt(restoreKey,last[0]).apply();
   slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
    boolean dragging;
    public void onProgressChanged(SeekBar s,int progress,boolean user){
     if(progress>0)last[0]=progress;
     levels.put(file,progress);session.volume(file,progress);sync.run();
     if(!dragging)save.run();
    }
    public void onStartTrackingTouch(SeekBar s){dragging=true;}
    public void onStopTrackingTouch(SeekBar s){dragging=false;save.run();}
   });
   mute.setOnClickListener(v->slider.setProgress(slider.getProgress()>0?0:last[0]));
  }
  StudioUi.gap(mixer,10);
  mixer.addView(StudioUi.label(host,"Gain de lecture et d’export en dB. Fais glisser la console pour voir les autres pistes.",12,StudioUi.MUTED));
 }
 private boolean hasAudioTracks(){for(File file:laneFiles)if(EmptyTrack.audio(file))return true;return false;}
 private List<File> playbackFiles(){ArrayList<File> files=new ArrayList<>();for(File file:laneFiles)if(EmptyTrack.audio(file)&&CoverPair.audible(file,coverGuide())){files.add(file);levels.put(file,level(file));}return files;}
 private TextView clock;
 private Button target,editButton;
 private int clockTicks=-1;
 private ScrollView lanes;
 private void buildRuler(Activity c){
  LinearLayout toolbar=StudioUi.row(c);
  toolbar.setGravity(android.view.Gravity.CENTER_VERTICAL);
  toolbar.setPadding(StudioUi.dp(c,12),0,0,0);
  clock=StudioUi.label(c,"00:00.00",17,StudioUi.FG);
  clock.setTypeface(android.graphics.Typeface.MONOSPACE,android.graphics.Typeface.BOLD);
  clock.setSingleLine(true);
  clock.setAutoSizeTextTypeUniformWithConfiguration(11,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);
  toolbar.addView(clock,new LayoutParams(0,StudioUi.dp(c,48),1));
  Button minus=StudioUi.icon(c,16,"Dézoomer");
  Button fit=StudioUi.icon(c,22,"Afficher tout le morceau");
  Button plus=StudioUi.icon(c,0,"Zoomer");
  StudioUi.iconSlot(toolbar,minus);StudioUi.iconSlot(toolbar,fit);StudioUi.iconSlot(toolbar,plus);
  minus.setOnClickListener(v->timeline.zoomBy(1));
  fit.setOnClickListener(v->timeline.zoomBy(0));
  plus.setOnClickListener(v->timeline.zoomBy(-1));
  editButton=StudioUi.icon(c,25,"Modifier la piste sélectionnée");
  StudioUi.iconSlot(toolbar,editButton);
  editButton.setOnClickListener(v->showTrackMenu(laneSelection()));
  addView(toolbar);
  lanes=new ScrollView(c);
  lanes.setFillViewport(true);
  lanes.addView(timeline,new FrameLayout.LayoutParams(-1,-2));
  addView(lanes,new LayoutParams(-1,0,1));
 }
 void bindTarget(Button b){target=b;updateArmed();}
 void chooseTarget(){
  if(!canRecord())return;
  List<File> options=new ArrayList<>();
  ArrayList<String> labels=new ArrayList<>();
  options.add(null);labels.add("Nouvelle piste");
  for(int i=0;i<laneFiles.size();i++){
   File f=laneFiles.get(i);
   if(EmptyTrack.is(f)||PunchEdit.canPunch(f)){
    options.add(f);labels.add((EmptyTrack.is(f)?"Piste vide ":"Reprise sur la voix ")+(i+1));
   }
  }
  new android.app.AlertDialog.Builder(host).setTitle("Enregistrer sur…")
   .setSingleChoiceItems(labels.toArray(new String[0]),Math.max(0,options.indexOf(armedTrack)),(dialog,which)->{
    dialog.dismiss();if(!canRecord())return;
    File chosen=options.get(which);
    if(chosen==null){armNewVoice();return;}
    if(!laneFiles.contains(chosen)||!wavs.contains(chosen))return;
    armedTrack=chosen;takes.setSelection(wavs.indexOf(chosen));timeline.setSelection(laneFiles.indexOf(chosen));
    timeline.revealSelection();updateArmed();
   }).setNegativeButton("Annuler",null).show();
 }
 private void updateArmed(){
  int index=laneFiles.indexOf(armedTrack);
  boolean punch=index>=0&&!EmptyTrack.is(armedTrack);
  String name=index<0?"Nouvelle piste":(punch?"Reprise · ":"Piste vide · ")+(index+1);
  if(target!=null){
   target.setText(name+"  ▾");
   target.setTextColor(punch?StudioUi.GOLD:StudioUi.ACC);
   target.setContentDescription("Cible d’enregistrement, "+name+". Modifier");
  }
  if(armedLabel!=null)armedLabel.setText("REC · "+name);
 }
 void resetScroll(){if(lanes!=null)lanes.scrollTo(0,0);timeline.resetView();}
 boolean canExport(){return masterButton.isEnabled();}
 boolean canPlay(){return play.isEnabled();}

 void addEmptyTrack(){if(!canRecord())return;try{File marker=EmptyTrack.create(selectedProject());armedTrack=marker;refreshTakes();if(wavs.contains(marker))takes.setSelection(wavs.indexOf(marker));timeline.setSelection(laneSelection());timeline.revealSelection();updateArmed();message.setText("Piste vide ajoutée");update();}catch(IOException ex){message.setText(ex.getMessage());}}
 void undoTrackEdit(){
  if(!canRecord())return;stopPlayback();File project=selectedProject();try{if(TrackEdit.undoLatest(project)){armedTrack=null;refreshTakes();updateArmed();message.setText("Dernière édition annulée");}else message.setText("Aucune édition à annuler");update();}catch(IOException ex){message.setText(ex.getMessage());}
 }
 private void showTrackMenu(int row){
  if(!canRecord()||row<0||row>=laneFiles.size())return;stopPlayback();File src=laneFiles.get(row);if(CoverPair.track(src)){new android.app.AlertDialog.Builder(host).setTitle(CoverPair.label(src)).setItems(new String[]{"Écouter cette piste","Vérifier la séparation","Recalculer l’instrumentale · modèle renforcé"},(d,w)->{if(w==0){switchCover(CoverPair.original(src));if(!session.active())playSession();}else if(w==1)checkCover(src.getParentFile());else repairCover(src.getParentFile());}).setNegativeButton("Fermer",null).show();return;}int ix=wavs.indexOf(src);if(ix>=0)takes.setSelection(ix);armedTrack=PunchEdit.canPunch(src)||EmptyTrack.is(src)?src:null;timeline.setSelection(row);updateArmed();
  ArrayList<String> actions=new ArrayList<>();ArrayList<Runnable> handlers=new ArrayList<>();
  if(EmptyTrack.audio(src)){
   actions.add("✂  Couper à la tête de lecture");handlers.add(()->editTrack(src,-1));
   if(!src.getName().equals("instrumental.audio")){
    actions.add("Réduire le bruit · doux");handlers.add(()->editTrack(src,VocalEngineer.CLEAN));
    actions.add("Compression · dynamique");handlers.add(()->editTrack(src,VocalEngineer.COMP));
    actions.add("AutoMix · nettoyer et équilibrer");handlers.add(()->editTrack(src,VocalEngineer.MIX));
    actions.add("Voice Lab · timbre et harmonies");handlers.add(()->showTimbre(src));
    actions.add("Creative Voice · appliquer un effet");handlers.add(()->showCreativeEffects(src));
    actions.add("Nettoyage neuronal · DeepFilterNet (essai)");handlers.add(()->creativeRender(src,99));
    actions.add("Harmonies spectrales · Studio / Ultra");handlers.add(()->new android.app.AlertDialog.Builder(host).setTitle("Harmonies hors ligne").setItems(new String[]{"Angel · octave haute","Demon · octave basse","Eternal Choir · quinte et octave"},(d,w)->creativeRender(src,new int[]{1,2,8}[w])).setNegativeButton("Annuler",null).show());
   }
  }
  actions.add("Supprimer la piste");handlers.add(()->new android.app.AlertDialog.Builder(host).setTitle("Supprimer cette piste ?").setMessage("L’original reste récupérable avec Annuler la dernière édition.").setNegativeButton("Annuler",null).setPositiveButton("Supprimer",(d,w)->editTrack(src,-2)).show());
  actions.add("Annuler la dernière édition");handlers.add(()->undoTrackEdit());
  new android.app.AlertDialog.Builder(host).setTitle(EmptyTrack.is(src)?"Piste vide":src.getName().equals("instrumental.audio")?"Instrumentale":"Éditer la voix").setItems(actions.toArray(new String[0]),(d,w)->handlers.get(w).run()).setNegativeButton("Fermer",null).show();
 }

 void voiceLabShortcut(){if(!canRecord())return;int row=laneSelection();File file=row>=0&&row<laneFiles.size()?laneFiles.get(row):null;if(!EmptyTrack.audio(file)||CoverPair.track(file)||file.getName().equals("instrumental.audio")){Toast.makeText(host,"Sélectionne une voix enregistrée dans la timeline",Toast.LENGTH_SHORT).show();return;}showTimbre(file);}
 private void showTimbre(File src){
  if(!canRecord()||!laneFiles.contains(src))return;
  new android.app.AlertDialog.Builder(host).setTitle("Voice Lab · choisir une couleur").setItems(CreativeRender.TIMBRE_NAMES,(d,w)->timbreSettings(src,w)).setNegativeButton("Annuler",null).show();
 }
 private SeekBar labKnob(LinearLayout panel,String label,int min,int max,int value,boolean percent){
  TextView info=StudioUi.label(host,label+" : "+value+(percent?" %":" st"),14,StudioUi.FG);panel.addView(info);SeekBar slider=new SeekBar(host);slider.setMax(max-min);slider.setProgress(value-min);panel.addView(slider);slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){info.setText(label+" : "+(v+min)+(percent?" %":" st"));}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});return slider;
 }
 private void timbreSettings(File src,int index){
  if(!canRecord()||!laneFiles.contains(src))return;int[] preset=CreativeRender.TIMBRE[index];
  LinearLayout panel=new LinearLayout(host);panel.setOrientation(VERTICAL);int pad=StudioUi.dp(host,16);panel.setPadding(pad,pad,pad,pad);
  panel.addView(StudioUi.label(host,"Change la couleur vocale indépendamment de la hauteur. Rendu hors ligne, original conservé.",13,StudioUi.MUTED));
  SeekBar pitch=labKnob(panel,"Hauteur",-12,12,preset[0],false),formants=labKnob(panel,"Formants",-6,6,preset[1],false),mix=labKnob(panel,"Mélange",0,100,preset[2],true),harmony=labKnob(panel,"Deuxième voix (0 = OFF)",-12,12,preset[3],false);
  CheckBox preserve=new CheckBox(host);preserve.setText("Compenser les formants lors du changement de hauteur");preserve.setChecked(true);panel.addView(preserve);
  Spinner quality=new Spinner(host);ArrayAdapter<String> choices=new ArrayAdapter<>(host,android.R.layout.simple_spinner_item,new String[]{"Studio","Ultra"});choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);quality.setAdapter(choices);quality.setSelection(1);panel.addView(quality);
  ScrollView scroll=new ScrollView(host);scroll.addView(panel);new android.app.AlertDialog.Builder(host).setTitle(CreativeRender.TIMBRE_NAMES[index]).setView(scroll).setNegativeButton("Annuler",null).setPositiveButton("Appliquer",(d,w)->renderTimbre(src,pitch.getProgress()-12,formants.getProgress()-6,mix.getProgress(),harmony.getProgress()-12,preserve.isChecked(),quality.getSelectedItemPosition()+1)).show();
 }
 private void renderTimbre(File src,int pitch,int formants,int mix,int harmony,boolean preserve,int quality){
  if(!canRecord()||!laneFiles.contains(src))return;if(mix==0||(pitch==0&&formants==0&&harmony==0)){Toast.makeText(host,"Aucune transformation à appliquer",Toast.LENGTH_SHORT).show();return;}
  stopPlayback();rendering=true;int volume=level(src);message.setText("Voice Lab · transformation du timbre…");update();
  io.execute(()->{File out=null;String status;try{out=CreativeRender.timbre(src,pitch,formants,mix,harmony,preserve,quality);status="Timbre appliqué · original conservé";}catch(Exception|LinkageError|OutOfMemoryError ex){status="Voice Lab : "+ex.getMessage();}final File result=out;final String msg=status;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;if(result!=null){levels.put(result,volume);host.getPreferences(Activity.MODE_PRIVATE).edit().putInt("vol:"+result.getAbsolutePath(),volume).apply();armedTrack=null;refreshTakes();if(wavs.contains(result))takes.setSelection(wavs.indexOf(result));updateArmed();}message.setText(msg);update();new android.app.AlertDialog.Builder(host).setTitle("Voice Lab").setMessage(msg).setPositiveButton("OK",null).show();});});
 }
 private void showCreativeEffects(File src){String[] names=Arrays.copyOfRange(CreativeRender.NAMES,1,CreativeRender.NAMES.length);new android.app.AlertDialog.Builder(host).setTitle("Appliquer à cette voix").setItems(names,(d,w)->{int effect=w+1;LinearLayout panel=new LinearLayout(host);panel.setOrientation(VERTICAL);int pad=StudioUi.dp(host,16);panel.setPadding(pad,pad,pad,pad);TextView value=StudioUi.label(host,"Intensité : "+MonitorService.creativeAmount+" %",14,StudioUi.FG);panel.addView(value);SeekBar amount=new SeekBar(host);amount.setMax(100);amount.setProgress(MonitorService.creativeAmount);panel.addView(amount);amount.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int v,boolean u){value.setText("Intensité : "+v+" %");}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});new android.app.AlertDialog.Builder(host).setTitle(CreativeRender.NAMES[effect]).setView(panel).setNegativeButton("Annuler",null).setPositiveButton("Appliquer",(x,y)->creativeRender(src,100+effect,amount.getProgress())).show();}).setNegativeButton("Annuler",null).show();}
 private void creativeRender(File src,int mode){creativeRender(src,mode,MonitorService.creativeAmount);}
 private void creativeRender(File src,int mode,int intensity){
  if(!canRecord()||!laneFiles.contains(src))return;stopPlayback();rendering=true;int volume=level(src),quality=mode>=101?MonitorService.creativeQuality:Math.max(1,MonitorService.creativeQuality);float amount=intensity/100f,speed=MonitorService.creativeSpeed/100f,width=MonitorService.creativeWidth/100f;message.setText("Rendu créatif hors ligne…");update();
  io.execute(()->{File out=null;String status;try{out=CreativeRender.apply(host.getApplicationContext(),src,mode,quality,amount,speed,width);status="Rendu appliqué · original conservé";}catch(Exception|LinkageError ex){status="Rendu indisponible : "+ex.getMessage();}final File result=out;final String msg=status;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;if(result!=null){levels.put(result,volume);host.getPreferences(Activity.MODE_PRIVATE).edit().putInt("vol:"+result.getAbsolutePath(),volume).apply();armedTrack=null;refreshTakes();if(wavs.contains(result))takes.setSelection(wavs.indexOf(result));}message.setText(msg);update();});});
 }
 private void editTrack(File src,int mode){
  if(!canRecord()||!laneFiles.contains(src))return;stopPlayback();int at=pendingSeek,volume=level(src);rendering=true;message.setText(mode==-1?"Découpe…":mode==-2?"Suppression…":"Traitement de la voix…");update();
  io.execute(()->{List<File> outputs=Collections.emptyList();File decoded=null;String status;try{
   if(mode==-2){TrackEdit.remove(src);status="Piste supprimée · annulation disponible";}
   else if(mode==-1){File pcm=src;try{VocalEngineer.format(src);}catch(IOException ex){if(!src.getName().equals("instrumental.audio"))throw ex;decoded=File.createTempFile("cut_",".wav",host.getCacheDir());AudioDecode.decode(src,decoded);pcm=decoded;}outputs=TrackEdit.split(src,pcm,at);status="Clip découpé en deux segments";}
   else{outputs=Collections.singletonList(TrackEdit.process(src,mode));status="Traitement appliqué · original conservé";}
  }catch(Exception ex){status="Édition impossible : "+ex.getMessage();}finally{if(decoded!=null)decoded.delete();}
  final List<File> result=outputs;final String msg=status;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;for(File x:result){levels.put(x,volume);host.getPreferences(Activity.MODE_PRIVATE).edit().putInt("vol:"+x.getAbsolutePath(),volume).apply();}File first=result.isEmpty()?null:result.get(0);armedTrack=PunchEdit.canPunch(first)?first:null;refreshTakes();if(first!=null&&wavs.contains(first))takes.setSelection(wavs.indexOf(first));updateArmed();message.setText(msg);update();});
  });
 }
 void recoverHiddenTakes(){
  if(!canRecord())return;File project=selectedProject();File[] candidates=project.listFiles(d->{if(!d.isDirectory()||SafeCapture.hidden(d)||new File(d,"recovery.done").exists())return false;File raw=new File(d,"raw.wav"),wet=new File(d,"wet.wav");return d.getName().startsWith(".punch_")&&(raw.length()>44||wet.length()>44)||WavRecovery.candidate(raw)||WavRecovery.candidate(wet);});
  if(candidates==null||candidates.length==0){new android.app.AlertDialog.Builder(host).setTitle("Récupération").setMessage("Aucune prise interrompue détectée dans ce projet. Une prise valide peut déjà être visible dans la timeline. Vérifie également Annuler la reprise.").setPositiveButton("Fermer",null).show();return;}
  new android.app.AlertDialog.Builder(host).setTitle("Récupérer "+candidates.length+" prise(s) ?").setMessage("Recherche les échantillons PCM présents même si le WAV n’a pas été finalisé. Crée des copies séparées sans modifier les sources. La récupération intégrale n’est pas garantie.").setNegativeButton("Annuler",null).setPositiveButton("Récupérer",(d,w)->{
   if(!canRecord())return;rendering=true;io.execute(()->{int n=0,partial=0;for(File src:candidates)try{File out=SafeCapture.create(project,ClipOffset.read(src));boolean any=false;for(String name:new String[]{"wet.wav","raw.wav"}){File source=new File(src,name);if(source.length()<=44)continue;try{WavRecovery.repair(source,new File(out,name),name.equals("raw.wav")?1:2);any=true;}catch(IOException ignored){}}
    if(any){n++;if(!SafeCapture.valid(out))partial++;new File(src,"recovery.done").createNewFile();}
   }catch(IOException ignored){}final int count=n,parts=partial;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;refreshTakes();String msg=count+" prise(s) récupérée(s)"+(parts>0?" dont "+parts+" partielle(s)":"");message.setText(msg);new android.app.AlertDialog.Builder(host).setTitle("Récupération").setMessage(msg).setPositiveButton("OK",null).show();update();});});
  }).show();
 }
 void armNewVoice(){if(!MonitorService.nativeRecording()&&!preparingRecord&&!rendering){armedTrack=null;updateArmed();}}
 void undoLastPunch(){undoPunch();}
 void openSpectrumLab(){
  if(!canRecord()){Toast.makeText(host,"Crée ou ouvre un projet et termine les opérations en cours",Toast.LENGTH_SHORT).show();return;}
  ArrayList<File> audio=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();for(File file:laneFiles)if(EmptyTrack.audio(file)){audio.add(file);labels.add(CoverPair.track(file)||file.getName().equals("instrumental.audio")?CoverPair.label(file):"Piste "+(laneFiles.indexOf(file)+1)+" · "+file.getName());}
  if(audio.isEmpty()){Toast.makeText(host,"Ajoute une piste audio",Toast.LENGTH_SHORT).show();return;}
  new android.app.AlertDialog.Builder(host).setTitle("Spectrum Lab · choisir une piste").setItems(labels.toArray(new String[0]),(d,w)->{
   if(!canRecord()||!laneFiles.contains(audio.get(w)))return;stopPlayback();rendering=true;update();android.app.ProgressDialog progress=new android.app.ProgressDialog(host);progress.setMessage("Analyse locale…");progress.setIndeterminate(true);progress.setCancelable(false);progress.show();
   io.execute(()->{SpectrumLab.Result result=null;String error=null;try{result=SpectrumLab.scan(audio.get(w));}catch(Exception|LinkageError|OutOfMemoryError ex){error=ex.getMessage();}final SpectrumLab.Result out=result;final String failure=error;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;progress.dismiss();update();if(out!=null)SpectrumLab.show(host,labels.get(w),out);else new android.app.AlertDialog.Builder(host).setTitle("Analyse impossible").setMessage(failure==null?"Erreur du moteur spectral":failure).setPositiveButton("OK",null).show();});});
  }).setNegativeButton("Annuler",null).show();
 }
 void exportSong(){if(canExport())requestMaster();else Toast.makeText(host,"Ajoute une piste audio et termine les opérations en cours.",Toast.LENGTH_SHORT).show();}
 private void undoPunch(){if(!canRecord()||armedTrack==null||!PunchEdit.canUndo(armedTrack))return;stopPlayback();File root=PunchEdit.root(armedTrack.getParentFile());try{PunchEdit.undo(armedTrack);armedTrack=new File(PunchEdit.active(root),"wet.wav");refreshTakes();if(wavs.contains(armedTrack))takes.setSelection(wavs.indexOf(armedTrack));updateArmed();message.setText("Reprise annulée");}catch(IOException ex){message.setText(ex.getMessage());}}
 private void seedPreview(File file,TakeTimeline.Clip clip){if(clip!=null&&file.isFile()&&file.length()>44){float duration=clip.seconds;try{VocalEngineer.Format fmt=VocalEngineer.format(file);duration=fmt.frames()/(float)fmt.rate;}catch(IOException ignored){}waveCache.put(file,new TakeTimeline.Clip("Voix traitée",Math.max(.001f,duration),clip.peaks,ClipOffset.read(file.getParentFile())/1000f));previewOnly.add(file);}}
 private void finishPunch(File capture,File target,int level,String report,TakeTimeline.Clip provisional){
  rendering=true;message.setText("Assemblage de la reprise…");
  io.execute(()->{File revised=null,retained=null;String status;try{if(!SafeCapture.valid(capture)||report.startsWith("ERREUR")||report.startsWith("Prise avec interruptions"))throw new IOException("Capture interrompue");revised=PunchEdit.replace(target,capture,level);SafeCapture.merged(capture);status="Reprise appliquée · ancienne voix conservée";}catch(Exception ex){retained=new File(capture,"wet.wav");status="Capture conservée séparément · "+ex.getMessage();}
   final File result=revised,fallbackFile=retained;final String msg=status;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;armedTrack=null;if(result!=null&&provisional!=null){TakeTimeline.Clip old=waveCache.get(target);if(old!=null){float start=Math.min(old.offset,provisional.offset),end=Math.max(old.offset+old.seconds,provisional.offset+provisional.seconds);seedPreview(result,new TakeTimeline.Clip("Voix traitée",end-start,WavePreview.splice(old.peaks,old.offset,old.seconds,provisional.peaks,provisional.offset,provisional.seconds,start,end-start),start));}else seedPreview(result,provisional);}else if(fallbackFile!=null)seedPreview(fallbackFile,provisional);refreshTakes();timeline.endLive();if(result!=null&&wavs.contains(result))takes.setSelection(wavs.indexOf(result));updateArmed();message.setText(msg);update();});
  });
 }
 private void prepareRecording(){
  if(!canRecord()||!MonitorService.running)return;
  if(PunchEdit.canPunch(armedTrack)&&laneFiles.contains(armedTrack)&&!confirmPunch){new android.app.AlertDialog.Builder(host).setTitle("Réenregistrer la voix sélectionnée ?").setMessage("La reprise remplace la partie chantée à partir du curseur. L’ancienne voix reste récupérable. Choisis Nouvelle prise pour conserver les deux pistes.").setNegativeButton("Annuler",null).setNeutralButton("Nouvelle prise",(d,w)->{armedTrack=null;updateArmed();prepareRecording();}).setPositiveButton("Remplacer",(d,w)->{confirmPunch=true;prepareRecording();}).show();return;}confirmPunch=false;
  releasePlayer();session.stop();sessionPlaying=false;preparingRecord=true;recordOffset=pendingSeek;emptyTarget=EmptyTrack.is(armedTrack)&&laneFiles.contains(armedTrack)?armedTrack:null;punchTarget=PunchEdit.canPunch(armedTrack)&&laneFiles.contains(armedTrack)?armedTrack:null;punchLevel=punchTarget==null?100:level(punchTarget);message.setText("Préparation des pistes…");
  if(CoverPair.exists(selectedProject()))setCoverGuide(true);List<File> backing=playbackFiles();if(punchTarget!=null)backing.remove(punchTarget);session.prepare(backing,levels,recordOffset,new SessionPlayback.Events(){
   public void ready(){preparingRecord=false;if(!MonitorService.running||MonitorService.virtualMode){session.stop();message.setText("Monitoring indisponible");return;}File project=selectedProject();if(project==null){session.stop();return;}File take;try{take=SafeCapture.create(project,recordOffset);}catch(IOException ex){session.stop();message.setText(ex.getMessage());return;}if(!MonitorService.nativeRecordStart(take.getAbsolutePath())){session.stop();message.setText("Impossible de démarrer la prise");return;}activeTake=take;wasRecording=true;recStarted=android.os.SystemClock.elapsedRealtime();timeline.beginLive(punchTarget==null?"Nouvelle voix":"Reprise",recordOffset/1000f,emptyTarget!=null?laneFiles.indexOf(emptyTarget):punchTarget==null?-1:laneFiles.indexOf(punchTarget));if(!session.start()){finishRecording();}else message.setText("● REC · lecture des pistes + voix brute/traitée");update();}
   public void error(String msg){preparingRecord=false;if(activeTake!=null||MonitorService.nativeRecording())finishRecording();message.setText("Lecture / REC : "+msg);update();}
   public void ended(){/* Continue recording if the accompaniment ends. */}
  });update();
 }
 private void playSession(){
  if(MonitorService.nativeRecording()||preparingRecord)return;if(session.active()){stopPlayback();return;}
  List<File> files=playbackFiles();if(files.isEmpty())return;timeline.revealFlow();
  session.prepare(files,levels,pendingSeek,new SessionPlayback.Events(){public void ready(){sessionPlaying=session.start()&&session.active();}public void error(String msg){sessionPlaying=false;message.setText(msg);}public void ended(){sessionPlaying=false;pendingSeek=ClipOffset.clamp(Math.round(timeline.cursor()*1000));}}); 
 }

 private boolean coverGuide(){return host.getPreferences(Activity.MODE_PRIVATE).getBoolean("coverGuide:"+projectId(),true);}
 private void setCoverGuide(boolean guide){host.getPreferences(Activity.MODE_PRIVATE).edit().putBoolean("coverGuide:"+projectId(),guide).apply();refreshCoverToggle();rebuildMixer();}
 private void refreshCoverToggle(){boolean exists=CoverPair.exists(selectedProject()),guide=coverGuide();coverControls.setVisibility(exists?View.VISIBLE:View.GONE);coverOriginal.setText(guide?"✓ Original":"Original");coverBacking.setText(guide?"Sans voix":"✓ Sans voix");coverOriginal.setAlpha(guide?1f:.65f);coverBacking.setAlpha(guide?.65f:1f);int a=-1,b=-1;for(int i=0;i<laneFiles.size();i++){if(CoverPair.original(laneFiles.get(i)))a=i;else if(CoverPair.backing(laneFiles.get(i)))b=i;}timeline.setCoverAudible(a,b,guide);}
 private void switchCover(boolean guide){if(!canRecord()||!CoverPair.exists(selectedProject()))return;if(guide==coverGuide())return;boolean resume=session.active();stopPlayback();setCoverGuide(guide);message.setText(guide?"Lecture : musique originale":"Lecture : instrumentale sans voix");if(resume)playSession();}
 private void toggleCover(){switchCover(!coverGuide());}
 private void checkCover(File dir){if(!canRecord())return;stopPlayback();rendering=true;update();io.execute(()->{String status;try{CoverQuality.Result r=CoverQuality.inspect(new File(dir,CoverPair.ORIGINAL),new File(dir,CoverPair.BACKING));status=r.report()+"\n\n"+(r.silent()?"Instrumentale presque silencieuse. Recalcule-la.":r.copy()?"Pistes quasi identiques. Recalcule l’instrumentale.":"Les fichiers audio sont distincts. Ce test ne mesure pas les voix résiduelles. Écoute la piste Sans voix.");}catch(Exception ex){status="Vérification impossible : "+ex.getMessage();}final String report=status;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;update();new android.app.AlertDialog.Builder(host).setTitle("Contrôle de séparation").setMessage(report).setPositiveButton("OK",null).show();});});}
 private void repairCover(File dir){if(!canRecord())return;new android.app.AlertDialog.Builder(host).setTitle("Recalculer l’instrumentale ?").setMessage("UVR Voc FT, modèle renforcé d’environ 64 Mo à télécharger une seule fois. L’original et tes prises sont conservés.").setNegativeButton("Annuler",null).setPositiveButton("Recalculer",(d,w)->{if(!canRecord())return;stopPlayback();rendering=true;update();android.app.ProgressDialog progress=new android.app.ProgressDialog(host);progress.setTitle("Séparation renforcée");progress.setMessage("Préparation…");progress.setIndeterminate(true);progress.setCancelable(false);progress.show();
  io.execute(()->{String status;boolean ok=false;try{LocalCover.repair(host.getApplicationContext(),dir,msg->host.runOnUiThread(()->{if(!host.isDestroyed())progress.setMessage(msg);}));ok=true;status="Nouvelle instrumentale prête";}catch(Exception|LinkageError|OutOfMemoryError ex){status="Recalcul impossible : "+ex.getMessage();}final boolean success=ok;final String msg=status;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;progress.dismiss();if(success){File backing=new File(dir,CoverPair.BACKING);waveCache.remove(backing);previewOnly.remove(backing);setCoverGuide(false);refreshTakes();}message.setText(msg);update();new android.app.AlertDialog.Builder(host).setTitle("Reprise").setMessage(msg).setPositiveButton("OK",null).show();});});
 }).show();}
 void coverShortcut(){
  if(!canRecord())return;if(CoverPair.exists(selectedProject())){toggleCover();return;}
  chooseCover();
 }
 private void chooseCover(){if(!canRecord()||CoverPair.exists(selectedProject()))return;new android.app.AlertDialog.Builder(host).setTitle("Importer pour une reprise").setMessage("Sélectionne un fichier audio que tu es autorisé à traiter. La séparation se fait sur ton téléphone. Premier usage : téléchargement du modèle UVR (~28 Mo). Aucun morceau envoyé en ligne. Limites : 100 Mio, 10 minutes.").setNegativeButton("Annuler",null).setPositiveButton("Choisir la musique",(d,w)->{coverProject=selectedProject();host.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE),COVER);}).show();}
 void coverResult(int result,Intent data){
  File project=coverProject;coverProject=null;if(result!=Activity.RESULT_OK||data==null||data.getData()==null||project==null||!canRecord()||!project.equals(selectedProject()))return;
  Uri uri=data.getData();stopPlayback();importing=true;message.setText("Séparation IA du morceau…");update();
  android.app.ProgressDialog progress=new android.app.ProgressDialog(host);progress.setTitle("Mode Reprise");progress.setMessage("Séparation de la voix et préparation des deux pistes…");progress.setIndeterminate(true);progress.setCancelable(false);progress.show();
  io.execute(()->{File pair=null;KeyEstimator.Result detected=null;String error=null;try{pair=LocalCover.separate(host.getApplicationContext(),project,uri,msg->host.runOnUiThread(()->{if(!host.isDestroyed())progress.setMessage(msg);}));File backing=new File(pair,CoverPair.BACKING);try{VocalEngineer.Format fmt=VocalEngineer.format(backing);KeyEstimator est=new KeyEstimator(fmt.rate);try(InputStream in=VocalEngineer.audio(backing,fmt)){for(long i=0;i<fmt.frames()&&!est.full();i++){float x=0;for(int ch=0;ch<fmt.ch;ch++)x+=(float)VocalEngineer.sample(in,fmt.bits);est.push(x/fmt.ch);}}detected=est.result();}catch(Exception ignored){}}catch(Exception|LinkageError|OutOfMemoryError ex){error=ex.getMessage();}final File out=pair;final String failure=error;final KeyEstimator.Result key=detected;host.runOnUiThread(()->{importing=false;if(host.isDestroyed())return;progress.dismiss();if(out!=null){if(project.equals(selectedProject())){setCoverGuide(false);pendingSeek=0;timeline.followPosition(0);armedTrack=null;refreshTakes();if(key!=null)((MainActivity)host).autoInstrumentalKey(key);updateArmed();}message.setText("Instrumentale prête · REC utilise l’original automatiquement");}else{message.setText("Séparation impossible");new android.app.AlertDialog.Builder(host).setTitle("Mode Reprise").setMessage(failure==null?"Erreur de séparation locale":failure).setPositiveButton("OK",null).show();}update();});});
 }
 void instrumentalShortcut(){if(!hasProject()||!canRecord())return;instrumentalProject=selectedProject();host.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE),INSTRUMENTAL);}
 void instrumentalResult(int result,Intent data){
  if(result!=Activity.RESULT_OK||data==null||data.getData()==null||instrumentalProject==null||!canRecord())return;
  File project=instrumentalProject;Uri uri=data.getData();importing=true;session.stop();sessionPlaying=false;message.setText("Import et analyse de tonalité…");update();
  io.execute(()->{File dir=new File(project,"instru_"+UUID.randomUUID()),tmp=new File(dir,"import.tmp"),dst=new File(dir,"instrumental.audio");KeyEstimator.Result detected=null;String error=null;
   try{if(!dir.mkdir())throw new IOException("Dossier");try(InputStream in=host.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){if(in==null)throw new IOException("Source");byte[] bytes=new byte[32768];long total=0;int n;while((n=in.read(bytes))!=-1){total+=n;if(total>512L*1024*1024)throw new IOException("Limite 512 Mo");out.write(bytes,0,n);}}
    android.media.MediaMetadataRetriever mm=new android.media.MediaMetadataRetriever();try{mm.setDataSource(tmp.getAbsolutePath());String ms=mm.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION);if(ms==null||Long.parseLong(ms)<=0)throw new IOException("Fichier audio invalide");}finally{mm.release();}
    if(!tmp.renameTo(dst))throw new IOException("Finalisation");
    try{VocalEngineer.Format fmt=VocalEngineer.format(dst);KeyEstimator est=new KeyEstimator(fmt.rate);try(InputStream in=VocalEngineer.audio(dst,fmt)){for(long i=0;i<fmt.frames()&&!est.full();i++){float x=0;for(int ch=0;ch<fmt.ch;ch++)x+=(float)VocalEngineer.sample(in,fmt.bits);est.push(x/fmt.ch);}}detected=est.result();}catch(Exception notWav){try{detected=InstrumentalAnalyzer.analyze(host.getApplicationContext(),Uri.fromFile(dst));}catch(Exception ignored){}}
   }catch(Exception ex){tmp.delete();dst.delete();dir.delete();error=ex.getMessage();}
   final String failure=error;final KeyEstimator.Result key=detected;host.runOnUiThread(()->{importing=false;if(host.isDestroyed())return;refreshTakes();if(failure==null&&project.equals(selectedProject())){if(key!=null){((MainActivity)host).autoInstrumentalKey(key);message.setText(key.usable()?"Instrumentale · AutoTune "+key.name():"Instrumentale · tonalité incertaine : "+key.name());}else message.setText("Instrumentale importée · analyse de tonalité indisponible");}else message.setText("Import : "+failure);update();});
  });
 }
 boolean isPlaying(){return sessionPlaying&&session.active();}
 void moveStatusTo(LinearLayout destination){View info=(View)message.getParent();if(info.getParent()==this){removeView(info);destination.addView(info,1);}}
 void moveToolsTo(LinearLayout destination){removeView(tools);destination.addView(tools);}
 void playShortcut(){if(play.isEnabled())play.performClick();else message.setText("Sélectionne une prise et termine l’enregistrement.");}
 void importShortcut(){if(importWav.isEnabled())importWav.performClick();else message.setText("Crée un projet avant d’importer.");}
 void rewindShortcut(){if(preparingRecord||activeTake!=null||MonitorService.nativeRecording())return;session.stop();sessionPlaying=false;pendingSeek=0;if(player!=null)try{player.seekTo(0);}catch(IllegalStateException ignored){}timeline.followPosition(0);}
 boolean hasProject(){return selectedProject()!=null;}
 boolean isFinalizing(){return importing||rendering||preparingRecord||activeTake!=null;}
 boolean canRecord(){return hasProject()&&!importing&&!rendering&&!preparingRecord&&activeTake==null&&!MonitorService.nativeRecording();}
 String projectId(){File p=selectedProject();return p==null?"":p.getName();}
 java.util.List<String> projectIds(){ArrayList<String> ids=new ArrayList<>();File[] fs=root.listFiles(File::isDirectory);if(fs!=null){Arrays.sort(fs,Comparator.comparingLong(File::lastModified).reversed());for(File f:fs)ids.add(f.getName());}return ids;}
 boolean createProject(String name){String n=name.trim().replaceAll("[^\\p{L}\\p{N} _-]","_");if(n.isEmpty())n="Sans titre";if(n.length()>80)n=n.substring(0,80);File p=new File(root,n+"_"+System.currentTimeMillis());if(!p.mkdir())return false;resetTransport();refresh(p);return true;}
 boolean openProject(String id){if(!projectIds().contains(id))return false;resetTransport();refresh(new File(root,id));return true;}
 void stopPlayback(){if(sessionPlaying&&session.active())pendingSeek=ClipOffset.clamp(session.position());session.stop();sessionPlaying=false;preparingRecord=false;releasePlayer();timeline.setPosition(pendingSeek/1000f);}
 void resetTransport(){resetScroll();armedTrack=null;updateArmed();stopPlayback();pendingSeek=0;timeline.followPosition(0);}
 void recordShortcut(){if(preparingRecord){stopPlayback();return;}if(MonitorService.nativeRecording()){stop.performClick();return;}if(selectedProject()==null){name.requestFocus();message.setText("Crée d’abord un projet pour enregistrer.");return;}if(record.isEnabled())record.performClick();}
 private void finishRecording(){
  if(activeTake==null){if(MonitorService.nativeRecording())MonitorService.nativeRecordStop();wasRecording=false;return;}
  pendingSeek=ClipOffset.clamp(Math.round(timeline.cursor()*1000));session.stop();sessionPlaying=false;preparingRecord=false;
  String result=MonitorService.nativeRecordStop();if(CoverPair.exists(selectedProject()))setCoverGuide(false);TakeTimeline.Clip provisional=timeline.snapshotLive();File captured=activeTake,target=punchTarget,empty=emptyTarget;activeTake=null;punchTarget=null;emptyTarget=null;recStarted=0;wasRecording=false;
  if(target!=null){finishPunch(captured,target,punchLevel,result,provisional);return;}
  File wet=new File(captured,"wet.wav");seedPreview(wet,provisional);armedTrack=null;
  if(empty!=null&&SafeCapture.valid(captured)&&!result.startsWith("ERREUR")&&!result.startsWith("Prise avec interruptions")){
   rendering=true;int volume=level(empty);message.setText("Sauvegarde de la piste…");
   io.execute(()->{File filled=null;String status;try{filled=SafeCapture.fill(empty,captured);SafeCapture.merged(captured);status="Prise enregistrée";}catch(Exception ex){status="Nouvelle prise conservée séparément : "+ex.getMessage();}
    final File output=filled;final String msg=status;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;File show=output==null?wet:output;levels.put(show,volume);host.getPreferences(Activity.MODE_PRIVATE).edit().putInt("vol:"+show.getAbsolutePath(),volume).apply();seedPreview(show,provisional);refreshTakes();timeline.endLive();if(wavs.contains(show))takes.setSelection(wavs.indexOf(show));updateArmed();message.setText(msg);update();});
   });return;
  }
  refreshTakes();timeline.endLive();if(wavs.contains(wet))takes.setSelection(wavs.indexOf(wet));updateArmed();message.setText(SafeCapture.valid(captured)?result:"Prise incomplète · fichiers conservés pour récupération");
 }
 void update(){boolean rec=MonitorService.nativeRecording();if(activeTake!=null&&(!rec||MonitorService.nativeRecordFailed())){finishRecording();rec=MonitorService.nativeRecording();}wasRecording=rec;if(rec&&recStarted>0){float seconds=(android.os.SystemClock.elapsedRealtime()-recStarted)/1000f;float[] meter=MonitorService.nativeMeter();timeline.updateLive(seconds,meter!=null&&meter.length>4?meter[4]:0);}else timeline.setSelection(laneSelection());if(player!=null)try{timeline.setPosition(player.getCurrentPosition()/1000f);}catch(IllegalStateException ignored){}if(sessionPlaying&&session.active()&&!timeline.isScrubbing()){pendingSeek=ClipOffset.clamp(session.position());timeline.followPosition(pendingSeek/1000f);}boolean idle=!rec&&!importing&&!rendering&&!preparingRecord;
  int cs=Math.round(timeline.cursor()*100);
  if(cs!=clockTicks){clockTicks=cs;clock.setText(StudioScale.clock(timeline.cursor()));}
  clock.setTextColor(rec?StudioUi.REC:StudioUi.FG);
  editButton.setEnabled(idle&&laneSelection()>=0);
  editButton.setAlpha(editButton.isEnabled()?1f:.38f);
  if(target!=null)target.setEnabled(idle);
  coverOriginal.setEnabled(idle);coverBacking.setEnabled(idle);masterButton.setEnabled(idle&&hasAudioTracks());cleanVoice.setEnabled(idle&&EmptyTrack.audio(selectedTake())&&!CoverPair.track(selectedTake())&&!selectedTake().getName().equals("instrumental.audio"));autoVocal.setEnabled(idle&&EmptyTrack.audio(selectedTake())&&!CoverPair.track(selectedTake())&&!selectedTake().getName().equals("instrumental.audio"));importWav.setEnabled(idle&&selectedProject()!=null);record.setEnabled(MonitorService.running&&idle&&selectedProject()!=null);stop.setEnabled(rec);projects.setEnabled(!rec);newProject.setEnabled(!rec);play.setEnabled(!rec&&!preparingRecord&&hasAudioTracks());export.setEnabled(!rec&&EmptyTrack.audio(selectedTake())&&!CoverPair.track(selectedTake())&&!selectedTake().getName().equals("instrumental.audio"));if(rec&&player!=null)releasePlayer();}
 private void requestMaster(){
  if(!canRecord())return;stopPlayback();pendingMaster=new ArrayList<>();for(File file:laneFiles)if(EmptyTrack.audio(file)&&CoverPair.exportable(file))pendingMaster.add(new MasterExport.Track(file,ClipOffset.read(file.getParentFile()),level(file)));if(pendingMaster.isEmpty()){pendingMaster=null;return;}
  Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("audio/wav").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,projectId().replaceFirst("_[0-9]+$","")+"_mix.wav");host.startActivityForResult(i,MASTER);
 }
 void masterResult(int result,Intent data){
  List<MasterExport.Track> snapshot=pendingMaster;pendingMaster=null;if(result!=Activity.RESULT_OK||data==null||data.getData()==null||snapshot==null||!canRecord())return;
  Uri uri=data.getData();rendering=true;message.setText("Export du morceau · analyse des niveaux…");update();
  io.execute(()->{File temp=null;List<File> decoded=new ArrayList<>();String status;try{
   List<MasterExport.Track> tracks=new ArrayList<>();for(MasterExport.Track t:snapshot){File source=t.file;try{VocalEngineer.format(source);}catch(IOException e){if(!source.getName().equals("instrumental.audio"))throw e;File pcm=File.createTempFile("decoded_",".wav",host.getCacheDir());decoded.add(pcm);AudioDecode.decode(source,pcm);source=pcm;}tracks.add(new MasterExport.Track(source,t.offset,t.volume));}
   temp=File.createTempFile("master_",".wav",host.getCacheDir());if(!temp.delete())throw new IOException("Cache");MasterExport.Result report=MasterExport.render(tracks,temp);
   try(InputStream in=new FileInputStream(temp);OutputStream out=host.getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Destination");byte[] bytes=new byte[65536];int n;while((n=in.read(bytes))!=-1)out.write(bytes,0,n);}
   status=String.format(Locale.FRANCE,"Mix WAV 48 kHz / 24 bits exporté · protection %.1f dB",20*Math.log10(report.gain));
  }catch(Exception e){status="Export du mix impossible : "+e.getMessage();}finally{if(temp!=null)temp.delete();for(File file:decoded)file.delete();}
  final String msg=status;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;message.setText(msg);update();});
  });
 }
 void result(int result,Intent data){if(result!=Activity.RESULT_OK||data==null||data.getData()==null||exporting==null)return;File src=exporting;Uri uri=data.getData();io.execute(()->{try(InputStream in=new FileInputStream(src);OutputStream out=host.getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("Destination");byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);host.runOnUiThread(()->message.setText("WAV exporté"));}catch(Exception ex){host.runOnUiThread(()->message.setText("Export impossible : "+ex.getMessage()));}});}
 void importResult(int result,Intent data){
  if(result!=Activity.RESULT_OK||data==null||data.getData()==null||importProject==null||importing||MonitorService.nativeRecording())return;
  File project=importProject;Uri uri=data.getData();importing=true;message.setText("Import WAV…");update();
  io.execute(()->{
   File dir=new File(project,"externe_"+java.util.UUID.randomUUID());File tmp=new File(dir,"import.tmp"),dest=new File(dir,"external.wav");String error=null;
   try{if(!dir.mkdir())throw new IOException("Dossier");try(InputStream in=host.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){
     if(in==null)throw new IOException("Source");byte[] b=new byte[32768];long total=0;int n;while((n=in.read(b))!=-1){total+=n;if(total>512L*1024*1024)throw new IOException("Limite 512 Mo");out.write(b,0,n);}
    }WavImport.validate(tmp);if(!tmp.renameTo(dest))throw new IOException("Finalisation");
   }catch(Exception e){tmp.delete();dest.delete();dir.delete();error=e.getMessage();}
   final String failure=error;host.runOnUiThread(()->{importing=false;if(host.isDestroyed())return;refreshTakes();message.setText(failure==null?"WAV externe importé":"Import impossible : "+failure);update();});
  });
 }
 private void renderVoice(int mode){
  File src=selectedTake(),project=selectedProject();if(src!=null&&(CoverPair.track(src)||src.getName().equals("instrumental.audio"))){message.setText("Sélectionne une voix pour ce traitement");return;}if(!EmptyTrack.audio(src)||project==null||rendering||importing||MonitorService.nativeRecording())return;
  new android.app.AlertDialog.Builder(host).setTitle(mode==VocalEngineer.CLEAN?"Voice Cleaner local":"AutoMix vocal local").setMessage("Créer une nouvelle prise sans modifier l’original ? Nettoyage doux, "+(mode==VocalEngineer.MIX?"compression et ajustement de niveau.":"atténuation des bruits faibles.")+" Aucun envoi en ligne.").setNegativeButton("Annuler",null).setPositiveButton("Traiter",(d,w)->{
   if(rendering||importing||MonitorService.nativeRecording())return;
   rendering=true;releasePlayer();message.setText("Traitement local…");update();
   io.execute(()->{
    File dir=new File(project,"rendu_"+UUID.randomUUID());File tmp=new File(dir,"render.tmp"),dst=new File(dir,mode==VocalEngineer.CLEAN?"clean.wav":"automix.wav");String result;
    try{if(!dir.mkdir())throw new IOException("Dossier");VocalEngineer.Report r=VocalEngineer.render(src,tmp,mode);if(!tmp.renameTo(dst))throw new IOException("Finalisation");ClipOffset.write(dir,ClipOffset.read(src.getParentFile()));result="Rendu sauvegardé · "+r.summary();}
    catch(Exception e){tmp.delete();dst.delete();dir.delete();result="Traitement impossible : "+e.getMessage();}
    final String status=result;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;refreshTakes();if(wavs.contains(dst))takes.setSelection(wavs.indexOf(dst));message.setText(status);update();});
   });
  }).show();
 }

 /** Only the text and the user's placement choices are saved, locally per project. */
 private int flowRevision;
 private android.content.SharedPreferences flowPrefs(){
  return host.getSharedPreferences("flow_score",Activity.MODE_PRIVATE);
 }
 private void restoreFlow(String id){
  int token=++flowRevision;
  timeline.setFlow(null);
  if(id.isEmpty())return;
  android.content.SharedPreferences saved=flowPrefs();
  String text=saved.getString(id+".lyrics","");
  if(text.isEmpty()||!saved.getBoolean(id+".visible",true))return;
  String bpm=saved.getString(id+".bpm",""),start=saved.getString(id+".start","0");
  int mode=saved.getInt(id+".style",0);
  io.execute(()->{
   try{
    FlowScore score=new FlowScore(text,Double.parseDouble(bpm),Double.parseDouble(start),mode);
    host.runOnUiThread(()->{
     if(!host.isDestroyed()&&token==flowRevision&&id.equals(projectId()))timeline.setFlow(score);
    });
   }catch(IllegalArgumentException ignored){/* A bad draft must never prevent session loading. */}
  });
 }

 private EditText flowNumber(String hint,String value){
  EditText field=new EditText(host);field.setSingleLine(true);
  field.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
  field.setHint(hint);field.setText(value);field.setContentDescription(hint);
  StudioUi.editor(field);
  return field;
 }

 void showFlow(){
  if(!canRecord()){Toast.makeText(host,"Ouvre un projet et termine les opérations en cours.",Toast.LENGTH_SHORT).show();return;}
  stopPlayback();
  File backing=null;
  for(File x:laneFiles)if(x.getName().equals("instrumental.audio")&&EmptyTrack.audio(x)){backing=x;break;}
  final File source=backing;
  final String id=projectId();
  android.content.SharedPreferences saved=flowPrefs();
  String draft=saved.getString(id+".lyrics","");
  LinearLayout panel=StudioUi.column(host);
  int pad=StudioUi.dp(host,16);panel.setPadding(pad,pad,pad,pad);
  panel.addView(StudioUi.label(host,"Une phrase par ligne. Laisse une ligne vide pour faire une pause.",14,StudioUi.FG));
  EditText lyrics=new EditText(host);
  lyrics.setHint("Colle tes paroles ici…");lyrics.setMinLines(4);lyrics.setMaxLines(8);
  lyrics.setGravity(android.view.Gravity.TOP|android.view.Gravity.START);
  lyrics.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
  lyrics.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(FlowScore.LIMIT)});
  lyrics.setText(draft);StudioUi.gap(panel,10);StudioUi.editor(lyrics);panel.addView(lyrics);
  StudioUi.section(panel,"TEMPO");
  LinearLayout tempoRow=StudioUi.row(host);panel.addView(tempoRow);
  EditText bpm=flowNumber("BPM (40–240)",saved.getString(id+".bpm",""));
  StudioUi.weighted(tempoRow,bpm);
  Button detect=StudioUi.button(host,"Estimer",false);
  if(source!=null)StudioUi.weighted(tempoRow,detect);
  TextView info=StudioUi.label(host,source==null?"Entre le tempo à la main. Tu peux ajouter l’instru après.":"Vérifie le tempo avant de chanter.",12,StudioUi.MUTED);
  panel.addView(info);
  StudioUi.section(panel,"DÉPART DES PAROLES EN SECONDES");
  String initialStart=source==null?"0":Double.toString(ClipOffset.read(source.getParentFile())/1000.0);
  EditText start=flowNumber("Départ en secondes",saved.getString(id+".start",initialStart));
  LinearLayout entry=StudioUi.row(host);panel.addView(entry);StudioUi.weighted(entry,start);
  Button here=StudioUi.button(host,"Au curseur",false);StudioUi.weighted(entry,here);
  here.setOnClickListener(v->start.setText(String.format(Locale.ROOT,"%.3f",pendingSeek/1000.0)));
  Spinner style=new Spinner(host);
  ArrayAdapter<String> a=new ArrayAdapter<>(host,android.R.layout.simple_spinner_item,
      new String[]{"Naturel · croches","Mélodique · notes longues","Technique · syncopes"});
  a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
  style.setAdapter(a);style.setMinimumHeight(StudioUi.dp(host,48));panel.addView(style);
  style.setSelection(Math.max(0,Math.min(2,saved.getInt(id+".style",0))));
  TextView result=StudioUi.label(host,"",13,StudioUi.MINT);result.setVisibility(View.GONE);panel.addView(result);
  Button apply=StudioUi.button(host,"Afficher sous l’instru",true);StudioUi.action(panel,apply);
  Button copy=StudioUi.button(host,"Copier la grille détaillée",false);StudioUi.action(panel,copy);
  Button hide=StudioUi.button(host,"Masquer les paroles",false);
  if(!draft.isEmpty()&&saved.getBoolean(id+".visible",true))StudioUi.action(panel,hide);
  ScrollView scroll=new ScrollView(host);scroll.addView(panel);
  android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(host).setTitle("Flow AI · Paroles")
      .setView(scroll).setNegativeButton("Annuler",null).create();

  final int[] version={0},manualTempo={0};
  Runnable invalidate=()->{version[0]++;result.setVisibility(View.GONE);copy.setEnabled(true);apply.setEnabled(true);};
  android.text.TextWatcher changes=new android.text.TextWatcher(){
   public void beforeTextChanged(CharSequence s,int start,int count,int after){}
   public void onTextChanged(CharSequence s,int start,int before,int count){}
   public void afterTextChanged(android.text.Editable e){if(e==bpm.getText())manualTempo[0]++;invalidate.run();}
  };
  lyrics.addTextChangedListener(changes);bpm.addTextChangedListener(changes);start.addTextChangedListener(changes);
  style.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
   public void onItemSelected(AdapterView<?> parent,View item,int position,long itemId){invalidate.run();}
   public void onNothingSelected(AdapterView<?> parent){invalidate.run();}
  });
  dialog.setOnDismissListener(d->version[0]++);
  hide.setOnClickListener(v->{
   if(!id.equals(projectId()))return;
   saved.edit().putBoolean(id+".visible",false).apply();
   flowRevision++;timeline.setFlow(null);dialog.dismiss();
  });
  View.OnClickListener generate=v->{
   final boolean copying=v==copy;
   final String text=lyrics.getText().toString();
   if(text.trim().isEmpty()){lyrics.setError("Ajoute tes paroles.");lyrics.requestFocus();return;}
   double tempo,at;
   try{
    tempo=Double.parseDouble(bpm.getText().toString().trim().replace(',','.'));
    if(!(tempo>=40&&tempo<=240))throw new NumberFormatException();
   }catch(NumberFormatException ex){bpm.setError("Entre un tempo de 40 à 240 BPM.");bpm.requestFocus();return;}
   try{
    String input=start.getText().toString().trim().replace(',','.');
    at=input.isEmpty()?0:Double.parseDouble(input);
    if(!(at>=0&&at<=3600))throw new NumberFormatException();
   }catch(NumberFormatException ex){start.setError("Entre un départ de 0 à 3 600 secondes.");start.requestFocus();return;}
   final int mode=style.getSelectedItemPosition(),request=++version[0];
   apply.setEnabled(false);copy.setEnabled(false);
   result.setVisibility(View.VISIBLE);result.setText("Placement en cours…");
   io.execute(()->{
    FlowScore built=null;
    try{built=new FlowScore(text,tempo,at,mode);}catch(IllegalArgumentException ignored){}
    final FlowScore score=built;
    final String sheet=copying&&score!=null?score.timingSheet():null;
    host.runOnUiThread(()->{
     if(host.isDestroyed()||!dialog.isShowing()||request!=version[0]||!id.equals(projectId()))return;
     apply.setEnabled(true);copy.setEnabled(true);
     if(score==null){result.setText("Vérifie les paroles et le rythme.");return;}
     if(copying){
      android.content.ClipboardManager cb=(android.content.ClipboardManager)host.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
      if(cb!=null)cb.setPrimaryClip(android.content.ClipData.newPlainText("hiji Flow",sheet));
      result.setText(cb==null?"Copie indisponible.":"Grille copiée.");
      return;
     }
     saved.edit().putString(id+".lyrics",text).putString(id+".bpm",Double.toString(tempo))
         .putString(id+".start",Double.toString(at)).putInt(id+".style",mode).putBoolean(id+".visible",true).apply();
     dialog.dismiss();flowRevision++;
     ((MainActivity)host).showArrangement();
     timeline.setFlow(score);
     if(pendingSeek>=score.words[score.words.length-1].endMs)rewindShortcut();
     timeline.revealFlow();
     Toast.makeText(host,"Lance la lecture. Touche une phrase pour la reprendre.",Toast.LENGTH_SHORT).show();
    });
   });
  };
  apply.setOnClickListener(generate);copy.setOnClickListener(generate);
  detect.setOnClickListener(v->{
   if(source==null||!id.equals(projectId()))return;
   final int initial=manualTempo[0];detect.setEnabled(false);info.setText("Analyse du tempo…");
   io.execute(()->{
    File tmp=null;double found=0;
    try{
     File pcm=source;
     try{VocalEngineer.format(pcm);}catch(IOException ex){
      tmp=File.createTempFile("flow_",".wav",host.getCacheDir());AudioDecode.decode(source,tmp);pcm=tmp;
     }
     found=flowTempo(pcm);
    }catch(Exception ignored){}finally{if(tmp!=null)tmp.delete();}
    final double estimate=found;
    host.runOnUiThread(()->{
     if(host.isDestroyed()||!dialog.isShowing()||!id.equals(projectId()))return;
     detect.setEnabled(true);
     if(estimate>=40&&estimate<=240){
      String proposed=String.format(Locale.ROOT,"%.1f",estimate);
      if(initial==manualTempo[0]&&apply.isEnabled())bpm.setText(proposed);
      info.setText("Estimation · "+proposed+" BPM. Ajuste si besoin.");
     }else info.setText("Tempo incertain. Saisis le BPM à la main.");
    });
   });
  });
  dialog.show();
  if(source!=null&&bpm.length()==0)detect.performClick();
 }
 private static double flowTempo(File pcm)throws IOException{
  VocalEngineer.Format f=VocalEngineer.format(pcm);int window=Math.max(1,f.rate/100),n=(int)Math.min(4500,f.frames()/window);
  if(n<800||f.ch<1||f.ch>8)return 0;
  double[] onset=new double[n];double prev=0,sum=0;
  try(InputStream in=VocalEngineer.audio(pcm,f)){for(int i=0;i<n;i++){double energy=0;for(int j=0;j<window;j++){for(int c=0;c<f.ch;c++){double x=VocalEngineer.sample(in,f.bits);energy+=x*x;}}
   double e=Math.log1p(1000*energy/(window*(double)f.ch));onset[i]=i==0?0:Math.max(0,e-prev);prev=e;sum+=onset[i];}}
  if(sum<1e-5)return 0;double mean=sum/n;for(int i=0;i<n;i++)onset[i]-=mean;
  double best=0;int lagBest=0;
  for(int lag=25;lag<=150;lag++){double xy=0,xx=0,yy=0;for(int i=lag;i<n;i++){double x=onset[i],y=onset[i-lag];xy+=x*y;xx+=x*x;yy+=y*y;}
   double corr=xy/Math.sqrt(Math.max(1e-12,xx*yy));double tempo=60.0*f.rate/(window*lag);double score=corr*(tempo>=75&&tempo<=160?1:.92);
   if(score>best){best=score;lagBest=lag;}}
  return best>=.18&&lagBest>0?60.0*f.rate/(window*lagBest):0;
 }
 private void releasePlayer(){if(player!=null){player.release();player=null;}play.setText("Écouter");}
 void close(){if(activeTake!=null)finishRecording();session.stop();releasePlayer();io.shutdown();}
}
