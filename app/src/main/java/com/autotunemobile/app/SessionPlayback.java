package com.autotunemobile.app;
import android.media.*;
import android.content.Context;
import android.os.*;
import java.io.File;
import java.util.*;
/** Shared-route playback of separate track files. MediaPlayer start is not sample-locked. */
final class SessionPlayback {
 interface Events {void ready();void error(String message);void ended();}
 private final Context context;
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final HashMap<File,Integer> offsets=new HashMap<>();
 private final LinkedHashMap<File,MediaPlayer> players=new LinkedHashMap<>();
 private final HashSet<MediaPlayer> prepared=new HashSet<>(),finished=new HashSet<>();
 private Events events;
 private int generation=0,position=0;
 private long started;
 private float rate=1f;
 private UsbPlayback cue;
 private boolean running=false,loading=false;
 SessionPlayback(Context c){context=c;}
 boolean active(){return running||loading;}
 boolean loading(){return loading;}
 void prepare(List<File> files,Map<File,Integer> levels,int at,Events e){
  prepareAt(files,levels,at,1f,e);
 }
 void prepareAt(List<File> files,Map<File,Integer> levels,int at,float speed,Events e){
  stop();events=e;position=Math.max(0,at);int token=generation;
  if(files.isEmpty()){e.ready();return;}
  if(files.size()>16){e.error("Limite de 16 pistes simultanées pour cette version");return;}
  loading=true;
  try{
   if(MonitorService.running&&MonitorService.multiMode){
    cue=new UsbPlayback(context);
    cue.prepare(files,levels,position,speed,new Events(){
     public void ready(){if(token==generation){loading=false;e.ready();}}
     public void ended(){if(token==generation){stop();e.ended();}}
     public void error(String msg){if(token==generation)fail(msg);}
    });
    return;
   }
   AudioDeviceInfo preferred=null;AudioManager am=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
   if(MonitorService.running)for(AudioDeviceInfo d:am.getDevices(AudioManager.GET_DEVICES_OUTPUTS))if(d.getId()==MonitorService.outputId){preferred=d;break;}
   for(File file:files){
    MediaPlayer p=new MediaPlayer();players.put(file,p);
    p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
    if(preferred!=null)p.setPreferredDevice(preferred);
    offsets.put(file,ClipOffset.read(file.getParentFile()));p.setDataSource(file.getAbsolutePath());float v=levels.getOrDefault(file,80)/100f;p.setVolume(v,v);
    p.setOnErrorListener((mp,what,extra)->{if(token==generation)fail("Lecture piste : "+file.getName()+" ("+what+")");return true;});
    p.setOnPreparedListener(mp->{if(token!=generation)return;try{int local=ClipOffset.localSeek(position,offsets.getOrDefault(file,0));if(local>0&&local<mp.getDuration()){mp.setOnSeekCompleteListener(q->markReady(q,token));mp.seekTo(local,MediaPlayer.SEEK_CLOSEST);}else markReady(mp,token);}catch(Exception ex){fail(ex.getMessage());}});
    p.setOnCompletionListener(mp->{if(token!=generation)return;finished.add(mp);if(finished.size()==players.size()){running=false;Events old=events;stop();if(old!=null)old.ended();}});
   }
   for(MediaPlayer p:players.values())p.prepareAsync();
   handler.postDelayed(()->{if(token==generation&&loading)fail("Préparation audio trop longue");},15000);
  }catch(Exception ex){fail(ex.getMessage());}
 }
 private void markReady(MediaPlayer p,int token){if(token!=generation||!loading)return;prepared.add(p);if(prepared.size()==players.size()){loading=false;events.ready();}}
 boolean start(){return start(1f);}
 // Non-unit rates are used by the isolated rehearsal player only.
 boolean start(float speed){
  if(cue!=null){
   if(!cue.start()){fail("Lecture USB indisponible");return false;}
   rate=speed;running=true;started=SystemClock.elapsedRealtime();return true;
  }
  if(players.isEmpty())return true;
  try{
   rate=speed;running=true;started=SystemClock.elapsedRealtime();int token=generation;
   for(Map.Entry<File,MediaPlayer> entry:players.entrySet()){
    MediaPlayer p=entry.getValue();
    int offset=offsets.getOrDefault(entry.getKey(),0);
    if(ClipOffset.expired(position,offset,p.getDuration())){finished.add(p);continue;}
    int delay=PracticePlan.elapsed(ClipOffset.delay(position,offset),speed);
    if(delay==0)startOne(p,speed);
    else handler.postDelayed(()->{
     if(token==generation&&running){
      try{startOne(p,speed);}catch(Exception ex){fail(ex.getMessage());}
     }
    },delay);
   }
   if(finished.size()==players.size()){Events old=events;stop();if(old!=null)old.ended();}
   return true;
  }catch(Exception ex){fail(ex.getMessage());return false;}
 }
 private static void startOne(MediaPlayer player,float speed){
  if(speed==1f){player.start();return;}
  // On Android setting a nonzero speed after preparation starts the track.
  player.setPlaybackParams(new PlaybackParams().allowDefaults().setPitch(1f).setSpeed(speed));
  if(!player.isPlaying())player.start();
 }
 int position(){return running?ClipOffset.clamp(position+Math.round((SystemClock.elapsedRealtime()-started)*(double)rate)):position;}
 void volume(File file,int percent){if(cue!=null){cue.volume(file,percent);return;}MediaPlayer p=players.get(file);if(p!=null)try{float v=percent/100f;p.setVolume(v,v);}catch(IllegalStateException ignored){}}
 private void fail(String msg){Events e=events;stop();if(e!=null)e.error(msg==null?"Erreur de lecture":msg);}
 void stop(){generation++;if(cue!=null){cue.stop();cue=null;}handler.removeCallbacksAndMessages(null);loading=running=false;for(MediaPlayer p:players.values())try{p.release();}catch(Exception ignored){}players.clear();offsets.clear();prepared.clear();finished.clear();events=null;}
}
