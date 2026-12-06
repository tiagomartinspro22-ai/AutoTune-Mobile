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
 private final LinkedHashMap<File,MediaPlayer> players=new LinkedHashMap<>();
 private final HashSet<MediaPlayer> prepared=new HashSet<>(),finished=new HashSet<>();
 private Events events;
 private int generation=0,position=0;
 private long started;
 private boolean running=false,loading=false;
 SessionPlayback(Context c){context=c;}
 boolean active(){return running||loading;}
 boolean loading(){return loading;}
 void prepare(List<File> files,Map<File,Integer> levels,int at,Events e){
  stop();events=e;position=Math.max(0,at);int token=generation;
  if(files.isEmpty()){e.ready();return;}
  if(files.size()>16){e.error("Limite de 16 pistes simultanées pour cette version");return;}
  loading=true;
  try{
   AudioDeviceInfo preferred=null;AudioManager am=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
   if(MonitorService.running)for(AudioDeviceInfo d:am.getDevices(AudioManager.GET_DEVICES_OUTPUTS))if(d.getId()==MonitorService.outputId){preferred=d;break;}
   for(File file:files){
    MediaPlayer p=new MediaPlayer();players.put(file,p);
    p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
    if(preferred!=null)p.setPreferredDevice(preferred);
    p.setDataSource(file.getAbsolutePath());float v=levels.getOrDefault(file,80)/100f;p.setVolume(v,v);
    p.setOnErrorListener((mp,what,extra)->{if(token==generation)fail("Lecture piste : "+file.getName()+" ("+what+")");return true;});
    p.setOnPreparedListener(mp->{if(token!=generation)return;try{if(position>0&&position<mp.getDuration()){mp.setOnSeekCompleteListener(q->markReady(q,token));mp.seekTo(position);}else markReady(mp,token);}catch(Exception ex){fail(ex.getMessage());}});
    p.setOnCompletionListener(mp->{if(token!=generation)return;finished.add(mp);if(finished.size()==players.size()){running=false;Events old=events;stop();if(old!=null)old.ended();}});
   }
   for(MediaPlayer p:players.values())p.prepareAsync();
   new Handler(Looper.getMainLooper()).postDelayed(()->{if(token==generation&&loading)fail("Préparation audio trop longue");},15000);
  }catch(Exception ex){fail(ex.getMessage());}
 }
 private void markReady(MediaPlayer p,int token){if(token!=generation||!loading)return;prepared.add(p);if(prepared.size()==players.size()){loading=false;events.ready();}}
 boolean start(){
  if(players.isEmpty())return true;
  try{running=true;started=SystemClock.elapsedRealtime();for(MediaPlayer p:players.values()){if(position>=p.getDuration()){finished.add(p);continue;}p.start();}if(finished.size()==players.size()){Events old=events;stop();if(old!=null)old.ended();}return true;}catch(Exception ex){fail(ex.getMessage());return false;}
 }
 int position(){return running?position+(int)(SystemClock.elapsedRealtime()-started):position;}
 void volume(File file,int percent){MediaPlayer p=players.get(file);if(p!=null)try{float v=percent/100f;p.setVolume(v,v);}catch(IllegalStateException ignored){}}
 private void fail(String msg){Events e=events;stop();if(e!=null)e.error(msg==null?"Erreur de lecture":msg);}
 void stop(){generation++;loading=running=false;for(MediaPlayer p:players.values())try{p.release();}catch(Exception ignored){}players.clear();prepared.clear();finished.clear();events=null;}
}
