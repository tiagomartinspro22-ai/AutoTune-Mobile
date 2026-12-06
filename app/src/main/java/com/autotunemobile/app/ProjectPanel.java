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
 static final int EXPORT=41;
 private final Activity host;
 private final File root;
 private final Spinner projects,takes;
 private final Button record,stop,play,export,newProject;
 private final TextView message;
 private final EditText name;
 private final ArrayList<File> dirs=new ArrayList<>(),wavs=new ArrayList<>();
 private MediaPlayer player;
 private File exporting;
 private boolean refreshing=false,wasRecording=false;
 private final ExecutorService io=Executors.newSingleThreadExecutor();
 ProjectPanel(Activity c){
  super(c);host=c;root=new File(c.getFilesDir(),"projects");root.mkdirs();
  setOrientation(VERTICAL);addView(StudioUi.label(c,"00  /  PROJETS & PRISES",11,StudioUi.ACC));
  name=new EditText(c);name.setSingleLine(true);name.setHint("Nom du projet");addView(name);
  newProject=StudioUi.button(c,"+ Nouveau projet",false);addView(newProject);
  projects=new Spinner(c);addView(projects);
  LinearLayout transport=StudioUi.row(c);addView(transport);
  record=StudioUi.button(c,"● Enregistrer",true);StudioUi.weighted(transport,record);
  stop=StudioUi.button(c,"■ Fin de prise",false);StudioUi.weighted(transport,stop);
  message=StudioUi.label(c,"Démarre le monitoring USB avant une prise.",12,StudioUi.MUTED);addView(message);
  takes=new Spinner(c);addView(takes);
  LinearLayout actions=StudioUi.row(c);addView(actions);
  play=StudioUi.button(c,"Écouter",false);StudioUi.weighted(actions,play);
  export=StudioUi.button(c,"Exporter WAV",false);StudioUi.weighted(actions,export);
  newProject.setOnClickListener(v->{String s=name.getText().toString().trim().replaceAll("[^\\p{L}\\p{N} _-]","_");if(s.isEmpty()){message.setText("Donne un nom au projet");return;}File p=new File(root,s+"_"+System.currentTimeMillis());if(p.mkdir()){name.setText("");refresh(p);}else message.setText("Création impossible");});
  projects.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> v){}public void onItemSelected(AdapterView<?> v,View item,int pos,long id){if(!refreshing)refreshTakes();}});
  record.setOnClickListener(v->{File p=selectedProject();if(p==null){message.setText("Crée un projet");return;}if(!MonitorService.running){message.setText("Démarre le monitoring USB");return;}releasePlayer();File take=new File(p,"prise_"+System.currentTimeMillis());if(!take.mkdir()||!MonitorService.nativeRecordStart(take.getAbsolutePath())){message.setText("Impossible de démarrer la prise");return;}message.setText("REC · voix brute + traitée · WAV 24 bits");update();});
  stop.setOnClickListener(v->{message.setText(MonitorService.nativeRecordStop());refreshTakes();update();});
  play.setOnClickListener(v->{if(player!=null){releasePlayer();return;}if(MonitorService.running){message.setText("Arrête le monitoring pour écouter la prise");return;}File w=selectedTake();if(w==null)return;try{player=new MediaPlayer();player.setDataSource(w.getAbsolutePath());player.setOnCompletionListener(mp->releasePlayer());player.setOnErrorListener((mp,a,b)->{releasePlayer();message.setText("Lecture impossible");return true;});player.setOnPreparedListener(mp->{if(player==mp){mp.start();play.setText("Pause / arrêt");}});player.prepareAsync();}catch(Exception e){releasePlayer();message.setText("Lecture impossible");}});
  export.setOnClickListener(v->{exporting=selectedTake();if(exporting==null)return;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("audio/wav").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,exporting.getParentFile().getName()+"_"+exporting.getName());host.startActivityForResult(i,EXPORT);});
  refresh(null);update();
 }
 private File selectedProject(){int i=projects.getSelectedItemPosition();return i>=0&&i<dirs.size()?dirs.get(i):null;}
 private File selectedTake(){int i=takes.getSelectedItemPosition();return i>=0&&i<wavs.size()?wavs.get(i):null;}
 private void adapter(Spinner s,ArrayList<String> labels){if(labels.isEmpty())labels.add("Aucun fichier");ArrayAdapter<String> a=new ArrayAdapter<>(host,android.R.layout.simple_spinner_item,labels);a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(a);}
 private void refresh(File selected){refreshing=true;dirs.clear();File[] fs=root.listFiles(File::isDirectory);if(fs!=null){Arrays.sort(fs,Comparator.comparingLong(File::lastModified).reversed());dirs.addAll(Arrays.asList(fs));}ArrayList<String> a=new ArrayList<>();for(File d:dirs)a.add(d.getName());adapter(projects,a);if(selected!=null&&dirs.contains(selected))projects.setSelection(dirs.indexOf(selected));refreshing=false;refreshTakes();}
 private void refreshTakes(){wavs.clear();ArrayList<String> a=new ArrayList<>();File p=selectedProject();if(p!=null){File[] fs=p.listFiles(File::isDirectory);if(fs!=null){Arrays.sort(fs,Comparator.comparing(File::getName).reversed());for(File take:fs)for(String n:new String[]{"wet.wav","raw.wav"}){File w=new File(take,n);if(w.isFile()&&w.length()>44){wavs.add(w);a.add(take.getName()+" · "+(n.equals("wet.wav")?"Traitée":"Brute"));}}}}adapter(takes,a);}
 void update(){boolean rec=MonitorService.nativeRecording();if(wasRecording&&!rec){refreshTakes();String result=MonitorService.nativeRecordStop();if(!result.isEmpty())message.setText(result);}wasRecording=rec;record.setEnabled(MonitorService.running&&!rec&&selectedProject()!=null);stop.setEnabled(rec);projects.setEnabled(!rec);newProject.setEnabled(!rec);play.setEnabled(!rec&&!MonitorService.running&&selectedTake()!=null);export.setEnabled(!rec&&selectedTake()!=null);if(MonitorService.running&&player!=null)releasePlayer();}
 void result(int result,Intent data){if(result!=Activity.RESULT_OK||data==null||data.getData()==null||exporting==null)return;File src=exporting;Uri uri=data.getData();io.execute(()->{try(InputStream in=new FileInputStream(src);OutputStream out=host.getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("Destination");byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1)out.write(b,0,n);host.runOnUiThread(()->message.setText("WAV exporté"));}catch(Exception ex){host.runOnUiThread(()->message.setText("Export impossible : "+ex.getMessage()));}});}
 private void releasePlayer(){if(player!=null){player.release();player=null;}play.setText("Écouter");}
 void close(){releasePlayer();io.shutdown();}
}
