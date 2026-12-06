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

/** Local project browser and paired voice takes; not a multitrack mixer yet. */
final class ProjectPanel extends LinearLayout {
 static final int EXPORT=41,IMPORT=42;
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
 private File activeTake;
 private String displayedProject="";
 private final java.util.Map<File,TakeTimeline.Clip> waveCache=new HashMap<>();
 private final ArrayList<File> laneFiles=new ArrayList<>();
 private final EditText name;
 private final ArrayList<File> dirs=new ArrayList<>(),wavs=new ArrayList<>();
 private MediaPlayer player;
 private File exporting,importProject;
 private boolean importing=false,rendering=false;
 private boolean refreshing=false,wasRecording=false;
 private final ExecutorService io=Executors.newSingleThreadExecutor();
 ProjectPanel(Activity c){
  super(c);host=c;root=new File(c.getFilesDir(),"projects");root.mkdirs();
  setOrientation(VERTICAL);
  timeline=new TakeTimeline(c,new TakeTimeline.Listener(){public void select(int row){if(!MonitorService.nativeRecording()&&row>=0&&row<laneFiles.size()){int ix=wavs.indexOf(laneFiles.get(row));if(ix>=0){releasePlayer();takes.setSelection(ix);timeline.setSelection(row);}}}public void seek(float seconds){if(MonitorService.nativeRecording())return;pendingSeek=(int)(seconds*1000);if(player!=null)try{player.seekTo(Math.min(pendingSeek,player.getDuration()));}catch(IllegalStateException ignored){}timeline.setPosition(seconds);}});
  addView(timeline,new LayoutParams(-1,-2));StudioUi.gap(this,10);
  name=new EditText(c);name.setSingleLine(true);name.setHint("Nom du projet");
  newProject=StudioUi.button(c,"+ Nouveau projet",false);
  projects=new Spinner(c);
  LinearLayout transport=StudioUi.row(c);
  record=StudioUi.button(c,"● Enregistrer",true);StudioUi.weighted(transport,record);
  stop=StudioUi.button(c,"■ Fin de prise",false);StudioUi.weighted(transport,stop);
  message=StudioUi.label(c,"Démarre le monitoring USB avant une prise.",12,StudioUi.MUTED);addView(message);
  takes=new Spinner(c);tools=new LinearLayout(c);tools.setOrientation(VERTICAL);addView(tools);tools.addView(StudioUi.label(c,"PRISE SÉLECTIONNÉE",11,StudioUi.ACC));tools.addView(takes);
  LinearLayout actions=StudioUi.row(c);tools.addView(actions);
  play=StudioUi.button(c,"Écouter",false);StudioUi.weighted(actions,play);
  export=StudioUi.button(c,"Exporter WAV",false);StudioUi.weighted(actions,export);
  newProject.setOnClickListener(v->{String s=name.getText().toString().trim().replaceAll("[^\\p{L}\\p{N} _-]","_");if(s.isEmpty()){message.setText("Donne un nom au projet");return;}File p=new File(root,s+"_"+System.currentTimeMillis());if(p.mkdir()){name.setText("");refresh(p);}else message.setText("Création impossible");});
  projects.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> v){}public void onItemSelected(AdapterView<?> v,View item,int pos,long id){if(!refreshing)refreshTakes();}});
  record.setOnClickListener(v->{File p=selectedProject();if(p==null){message.setText("Crée un projet");return;}if(!MonitorService.running){message.setText("Démarre le monitoring USB");return;}releasePlayer();File take=new File(p,"prise_"+System.currentTimeMillis());if(!take.mkdir()||!MonitorService.nativeRecordStart(take.getAbsolutePath())){message.setText("Impossible de démarrer la prise");return;}activeTake=take;recStarted=android.os.SystemClock.elapsedRealtime();timeline.beginLive("Nouvelle voix");message.setText("● REC · voix brute + traitée · WAV 24 bits");update();});
  stop.setOnClickListener(v->{message.setText(MonitorService.nativeRecordStop());update();});
  play.setOnClickListener(v->{if(player!=null){releasePlayer();return;}if(MonitorService.nativeRecording()){message.setText("Termine la prise avant l’écoute");return;}File w=selectedTake();if(w==null)return;try{player=new MediaPlayer();player.setDataSource(w.getAbsolutePath());player.setOnCompletionListener(mp->releasePlayer());player.setOnErrorListener((mp,a,b)->{releasePlayer();message.setText("Lecture impossible");return true;});player.setOnPreparedListener(mp->{if(player==mp){if(pendingSeek>0)mp.seekTo(Math.min(pendingSeek,mp.getDuration()));mp.start();play.setText("Pause / arrêt");}});player.prepareAsync();}catch(Exception e){releasePlayer();message.setText("Lecture impossible");}});
  export.setOnClickListener(v->{exporting=selectedTake();if(exporting==null)return;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("audio/wav").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,exporting.getParentFile().getName()+"_"+exporting.getName());host.startActivityForResult(i,EXPORT);});
  importWav=StudioUi.button(c,"Importer une voix WAV externe (Graillon / autre)",false);tools.addView(importWav);
  importWav.setOnClickListener(v->{importProject=selectedProject();if(importProject==null||MonitorService.nativeRecording()||importing)return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("audio/*").addCategory(Intent.CATEGORY_OPENABLE);host.startActivityForResult(i,IMPORT);});
  StudioUi.gap(tools,10);tools.addView(StudioUi.label(c,"INGÉNIEUR DU SON  /  LOCAL",11,StudioUi.ACC));
  tools.addView(StudioUi.label(c,"Traitement d’une prise sélectionnée. L’original est conservé.",12,StudioUi.MUTED));
  cleanVoice=StudioUi.button(c,"Voice Cleaner · doux",false);tools.addView(cleanVoice);cleanVoice.setOnClickListener(v->renderVoice(VocalEngineer.CLEAN));
  autoVocal=StudioUi.button(c,"AutoMix vocal · niveau & dynamique",true);tools.addView(autoVocal);autoVocal.setOnClickListener(v->renderVoice(VocalEngineer.MIX));
  refresh(null);update();
 }
 private File selectedProject(){int i=projects.getSelectedItemPosition();return i>=0&&i<dirs.size()?dirs.get(i):null;}
 private File selectedTake(){int i=takes.getSelectedItemPosition();return i>=0&&i<wavs.size()?wavs.get(i):null;}
 private void adapter(Spinner s,ArrayList<String> labels){if(labels.isEmpty())labels.add("Aucun fichier");ArrayAdapter<String> a=new ArrayAdapter<>(host,android.R.layout.simple_spinner_item,labels);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);}
 private void refresh(File selected){refreshing=true;dirs.clear();File[] fs=root.listFiles(File::isDirectory);if(fs!=null){Arrays.sort(fs,Comparator.comparingLong(File::lastModified).reversed());dirs.addAll(Arrays.asList(fs));}ArrayList<String> a=new ArrayList<>();for(File d:dirs)a.add(d.getName());adapter(projects,a);if(selected!=null&&dirs.contains(selected))projects.setSelection(dirs.indexOf(selected));refreshing=false;refreshTakes();}
 private void refreshTakes(){File previous=selectedTake();wavs.clear();ArrayList<String> a=new ArrayList<>();File p=selectedProject();if(p!=null){File[] fs=p.listFiles(File::isDirectory);if(fs!=null){Arrays.sort(fs,Comparator.comparingLong(File::lastModified).thenComparing(File::getName));for(File take:fs)for(String n:new String[]{"wet.wav","raw.wav","external.wav","clean.wav","automix.wav"}){File w=new File(take,n);if(w.isFile()&&w.length()>44){wavs.add(w);a.add(take.getName()+" · "+(n.equals("clean.wav")?"Nettoyée":n.equals("automix.wav")?"AutoMix vocal":n.equals("external.wav")?"Rendu externe":n.equals("wet.wav")?"Traitée":"Brute"));}}}}adapter(takes,a);if(activeTake!=null&&wavs.contains(new File(activeTake,"wet.wav")))takes.setSelection(wavs.indexOf(new File(activeTake,"wet.wav")));else if(previous!=null&&wavs.contains(previous))takes.setSelection(wavs.indexOf(previous));loadTimeline();}
 private void loadTimeline(){
  int rev=++waveformRevision;ArrayList<File> files=new ArrayList<>();for(File w:wavs){if(w.getName().equals("raw.wav")&&wavs.contains(new File(w.getParentFile(),"wet.wav")))continue;files.add(w);}laneFiles.clear();laneFiles.addAll(files);
  String id=projectId();if(!id.equals(displayedProject)){displayedProject=id;timeline.setClips(Collections.emptyList(),-1);waveCache.clear();}
  ArrayList<TakeTimeline.Clip> placeholder=new ArrayList<>();for(File file:files)placeholder.add(waveCache.getOrDefault(file,new TakeTimeline.Clip(file.getName().equals("external.wav")?"Audio importé":"Voix",0,new float[0])));timeline.setClips(placeholder,laneSelection());
  io.execute(()->{ArrayList<TakeTimeline.Clip> clips=new ArrayList<>();
   for(File file:files){
    String n=file.getName().replace(".wav","");float seconds=0;float[] peaks=new float[0];
    try{VocalEngineer.Format fmt=VocalEngineer.format(file);seconds=fmt.frames()/(float)fmt.rate;peaks=new float[512];try(RandomAccessFile r=new RandomAccessFile(file,"r")){
     for(int k=0;k<peaks.length;k++){long center=(long)(fmt.frames()*(k+.5)/peaks.length);long first=Math.max(0,center-64);r.seek(fmt.offset+first*fmt.align);int count=(int)Math.min(128,fmt.frames()-first);float max=0;for(int i=0;i<count*fmt.ch;i++){int v=0;for(int b=0;b<fmt.bits/8;b++){int x=r.read();if(x<0)throw new EOFException();v|=x<<(8*b);}if(fmt.bits<32)v=(v<<(32-fmt.bits))>>(32-fmt.bits);max=Math.max(max,(float)Math.abs(v/Math.scalb(1.0,fmt.bits-1)));}peaks[k]=max;}
    }}catch(Exception ignored){}
    String label=n.equals("raw")?"Voix brute":n.equals("wet")?"Voix traitée":n.equals("clean")?"Nettoyée":n.equals("automix")?"AutoMix":"Audio importé";clips.add(new TakeTimeline.Clip(label,seconds,peaks));
   }
   host.runOnUiThread(()->{if(!host.isDestroyed()&&rev==waveformRevision){for(int i=0;i<files.size();i++)waveCache.put(files.get(i),clips.get(i));timeline.setClips(clips,laneSelection());}});
  });
 }
 private int laneSelection(){File w=selectedTake();if(w==null)return -1;int i=laneFiles.indexOf(w);return i>=0?i:laneFiles.indexOf(new File(w.getParentFile(),"wet.wav"));}
 void moveToolsTo(LinearLayout destination){removeView(tools);destination.addView(tools);}
 void playShortcut(){if(play.isEnabled())play.performClick();else message.setText("Sélectionne une prise et termine l’enregistrement.");}
 void importShortcut(){if(importWav.isEnabled())importWav.performClick();else message.setText("Crée un projet avant d’importer.");}
 void rewindShortcut(){pendingSeek=0;if(player!=null)try{player.seekTo(0);}catch(IllegalStateException ignored){}timeline.setPosition(0);}
 boolean hasProject(){return selectedProject()!=null;}
 boolean canRecord(){return hasProject()&&!importing&&!rendering&&!MonitorService.nativeRecording();}
 String projectId(){File p=selectedProject();return p==null?"":p.getName();}
 java.util.List<String> projectIds(){ArrayList<String> ids=new ArrayList<>();File[] fs=root.listFiles(File::isDirectory);if(fs!=null){Arrays.sort(fs,Comparator.comparingLong(File::lastModified).reversed());for(File f:fs)ids.add(f.getName());}return ids;}
 boolean createProject(String name){String n=name.trim().replaceAll("[^\\p{L}\\p{N} _-]","_");if(n.isEmpty())n="Sans titre";if(n.length()>80)n=n.substring(0,80);File p=new File(root,n+"_"+System.currentTimeMillis());if(!p.mkdir())return false;releasePlayer();pendingSeek=0;refresh(p);return true;}
 boolean openProject(String id){if(!projectIds().contains(id))return false;releasePlayer();pendingSeek=0;refresh(new File(root,id));return true;}
 void stopPlayback(){releasePlayer();pendingSeek=0;timeline.setPosition(0);}
 void recordShortcut(){if(MonitorService.nativeRecording()){stop.performClick();return;}if(selectedProject()==null){name.requestFocus();message.setText("Crée d’abord un projet pour enregistrer.");return;}if(record.isEnabled())record.performClick();}
 void update(){boolean rec=MonitorService.nativeRecording();if(wasRecording&&!rec){String result=MonitorService.nativeRecordStop();timeline.endLive();refreshTakes();activeTake=null;recStarted=0;if(!result.isEmpty())message.setText(result);}wasRecording=rec;if(rec&&recStarted>0){float seconds=(android.os.SystemClock.elapsedRealtime()-recStarted)/1000f;float[] meter=MonitorService.nativeMeter();timeline.updateLive(seconds,meter!=null&&meter.length>4?meter[4]:0);}else timeline.setSelection(laneSelection());if(player!=null)try{timeline.setPosition(player.getCurrentPosition()/1000f);}catch(IllegalStateException ignored){}boolean idle=!rec&&!importing&&!rendering;cleanVoice.setEnabled(idle&&selectedTake()!=null);autoVocal.setEnabled(idle&&selectedTake()!=null);importWav.setEnabled(idle&&selectedProject()!=null);record.setEnabled(MonitorService.running&&idle&&selectedProject()!=null);stop.setEnabled(rec);projects.setEnabled(!rec);newProject.setEnabled(!rec);play.setEnabled(!rec&&selectedTake()!=null);export.setEnabled(!rec&&selectedTake()!=null);if(rec&&player!=null)releasePlayer();}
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
  File src=selectedTake(),project=selectedProject();if(src==null||project==null||rendering||importing||MonitorService.nativeRecording())return;
  new android.app.AlertDialog.Builder(host).setTitle(mode==VocalEngineer.CLEAN?"Voice Cleaner local":"AutoMix vocal local").setMessage("Créer une nouvelle prise sans modifier l’original ? Nettoyage doux, "+(mode==VocalEngineer.MIX?"compression et ajustement de niveau.":"atténuation des bruits faibles.")+" Aucun envoi en ligne.").setNegativeButton("Annuler",null).setPositiveButton("Traiter",(d,w)->{
   if(rendering||importing||MonitorService.nativeRecording())return;
   rendering=true;releasePlayer();message.setText("Traitement local…");update();
   io.execute(()->{
    File dir=new File(project,"rendu_"+UUID.randomUUID());File tmp=new File(dir,"render.tmp"),dst=new File(dir,mode==VocalEngineer.CLEAN?"clean.wav":"automix.wav");String result;
    try{if(!dir.mkdir())throw new IOException("Dossier");VocalEngineer.Report r=VocalEngineer.render(src,tmp,mode);if(!tmp.renameTo(dst))throw new IOException("Finalisation");result="Rendu sauvegardé · "+r.summary();}
    catch(Exception e){tmp.delete();dst.delete();dir.delete();result="Traitement impossible : "+e.getMessage();}
    final String status=result;host.runOnUiThread(()->{rendering=false;if(host.isDestroyed())return;refreshTakes();if(wavs.contains(dst))takes.setSelection(wavs.indexOf(dst));message.setText(status);update();});
   });
  }).show();
 }
 private void releasePlayer(){if(player!=null){player.release();player=null;}play.setText("Écouter");}
 void close(){releasePlayer();io.shutdown();}
}
