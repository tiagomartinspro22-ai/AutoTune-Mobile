package com.autotunemobile.app;

import android.content.Context;
import android.os.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** One cue feed for 8-channel AAudio. Never sends a failed route to a phone speaker. */
final class UsbPlayback {
 private final Handler ui=new Handler(Looper.getMainLooper());
 private final File cache;
 private final int id,rate;
 private volatile boolean closed,started;
 private volatile UsbMix mix;
 private final Map<File,Integer> levels=new ConcurrentHashMap<>();
 private Thread worker;
 UsbPlayback(Context host){
  cache=host.getCacheDir();rate=MonitorService.usbRate;id=MonitorService.nativeBusOpen();
 }
 private File pcm(File f)throws Exception{
  try{VocalEngineer.format(f);return f;}catch(IOException compressed){
   String stamp=UUID.nameUUIDFromBytes((f.getAbsolutePath()+"-"+f.length()+"-"+f.lastModified()).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
   File ready=new File(cache,"usb-"+stamp+".wav");
   if(ready.isFile()){try{VocalEngineer.format(ready);return ready;}catch(IOException ignored){ready.delete();}}
   File tmp=File.createTempFile("prepare-usb-",".wav",cache);
   try{
    AudioDecode.decode(f,tmp);
    if(closed)throw new InterruptedException();
    if(!tmp.renameTo(ready)&&!ready.isFile())throw new IOException("Cache audio indisponible");
    return ready;
   }finally{if(tmp.exists())tmp.delete();}
  }
 }
 void prepare(List<File> input,Map<File,Integer> gains,int position,float speed,SessionPlayback.Events events){
  List<File> files=new ArrayList<>(input);
  for(File f:files)levels.put(f,gains.getOrDefault(f,80));
  worker=new Thread(()->{
   try(UsbMix feed=new UsbMix(rate,speed)){
    if(id==0)throw new IOException("Retour USB indisponible");
    for(File f:files){if(closed)return;feed.add(f,pcm(f),position,levels.get(f));}
    mix=feed;
    for(File f:files)feed.volume(f,levels.get(f));
    boolean announced=false;
    float[] buffer=new float[4096];
    int target=rate/10;
    long progress=SystemClock.elapsedRealtime();
    while(!closed){
     int q=MonitorService.nativeBusFrames(id);
     if(q<0)throw new IOException("Retour USB interrompu");
     if(q>=target){
      if(started&&SystemClock.elapsedRealtime()-progress>4000)throw new IOException("La carte ne lit plus les pistes");
      if(!started)progress=SystemClock.elapsedRealtime();
      Thread.sleep(6);continue;
     }
     int n=feed.next(buffer);
     if(n>0&&!MonitorService.nativeBusPush(id,buffer,n))throw new IOException("Lecture USB interrompue");
     progress=SystemClock.elapsedRealtime();
     if(!announced&&(n==0||q+n>=target)){
      announced=true;ui.post(()->{if(!closed)events.ready();});
     }
     if(n==0){
      while(!closed){
       int left=MonitorService.nativeBusFrames(id);
       if(left<0)throw new IOException("Retour USB interrompu");
       if(started&&left==0){ui.post(()->{if(!closed)events.ended();});return;}
       if(!started)progress=SystemClock.elapsedRealtime();
       if(SystemClock.elapsedRealtime()-progress>4000)throw new IOException("Lecture USB bloquée");
       Thread.sleep(8);
      }
     }
    }
   }catch(Exception|OutOfMemoryError ex){
    if(!closed)ui.post(()->{if(!closed)events.error("Lecture iD22 · "+(ex.getMessage()==null?"fichier indisponible":ex.getMessage()));});
   }finally{mix=null;}
  },"Hiji USB playback");
  worker.start();
 }
 boolean start(){return started=!closed&&MonitorService.nativeBusStart(id);}
 void volume(File f,int v){levels.put(f,v);UsbMix live=mix;if(live!=null)live.volume(f,v);}
 void stop(){
  closed=true;ui.removeCallbacksAndMessages(null);if(worker!=null)worker.interrupt();
  if(id>0)MonitorService.nativeBusStop(id);
 }
}
