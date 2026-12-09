package com.autotunemobile.app;
import android.media.*;
import android.content.Context;
import android.os.SystemClock;
import java.io.IOException;
import java.util.Locale;
/** Diagnostic only: a quiet short stereo tone on one USB pair; no live input. */
final class AudientPairTest {
 static String run(Context c,int pair,java.util.function.BooleanSupplier cancelled)throws Exception{
  if(pair<0||pair>3)throw new IOException("Paire invalide");if(MonitorService.running||MonitorService.starting)throw new IOException("Arrête le monitoring");
  AudioManager am=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE);AudioDeviceInfo target=null;
  for(AudioDeviceInfo d:am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)){int type=d.getType();if((type==AudioDeviceInfo.TYPE_USB_DEVICE||type==AudioDeviceInfo.TYPE_USB_HEADSET)&&d.getProductName().toString().toLowerCase(Locale.ROOT).contains("id22")){if(target!=null)throw new IOException("Plusieurs routes iD22 : sélection ambiguë");target=d;}}
  if(target==null)throw new IOException("Route iD22 absente : reconnecte le câble USB");
  final int rate=48000,channels=8,block=480;AudioTrack t=null;
  try{
   AudioFormat fmt=new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelIndexMask(0xff).build();
   t=new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()).setAudioFormat(fmt).setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(rate/5*channels*2).build();
   if(t.getState()!=AudioTrack.STATE_INITIALIZED||t.getChannelCount()!=8)throw new IOException("AudioTrack 8 canaux non accepté");
   if(!t.setPreferredDevice(target))throw new IOException("Route USB refusée");
   if(cancelled.getAsBoolean()||MonitorService.running||MonitorService.starting)throw new InterruptedException();t.setVolume(1f);short[] pcm=new short[block*channels];t.play();
   // Only silence until Android confirms the actual selected output.
   long until=SystemClock.elapsedRealtime()+1200;int written=0;
   while(SystemClock.elapsedRealtime()<until){if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted()||MonitorService.running||MonitorService.starting)throw new InterruptedException();AudioDeviceInfo routed=t.getRoutedDevice();if(routed!=null&&routed.getId()==target.getId())break;int n=t.write(pcm,0,pcm.length,AudioTrack.WRITE_NON_BLOCKING);if(n<0)throw new IOException("Écriture silence "+n);written+=n/channels;SystemClock.sleep(10);}
   AudioDeviceInfo routed=t.getRoutedDevice();if(routed==null||routed.getId()!=target.getId())throw new IOException("Route réelle non confirmée : aucun signal envoyé");
   for(int b=0;b<70;b++){if((cancelled.getAsBoolean()||Thread.currentThread().isInterrupted())||MonitorService.running||MonitorService.starting)throw new InterruptedException();routed=t.getRoutedDevice();if(routed==null||routed.getId()!=target.getId())throw new IOException("Route USB perdue");java.util.Arrays.fill(pcm,(short)0);
    for(int i=0;i<block;i++){int frame=b*block+i;double fade=Math.min(1,Math.min(frame,70*block-1-frame)/480.0);short sample=(short)Math.round(260*fade*Math.sin(2*Math.PI*440*frame/rate));pcm[i*channels+pair*2]=sample;pcm[i*channels+pair*2+1]=sample;}
    int offset=0;long deadline=SystemClock.elapsedRealtime()+500;while(offset<pcm.length){if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted()||MonitorService.running||MonitorService.starting)throw new InterruptedException();routed=t.getRoutedDevice();if(routed==null||routed.getId()!=target.getId())throw new IOException("Route USB perdue");int n=t.write(pcm,offset,pcm.length-offset,AudioTrack.WRITE_NON_BLOCKING);if(n<0||SystemClock.elapsedRealtime()>deadline)throw new IOException("Écriture interrompue "+n);offset+=n;if(n==0)SystemClock.sleep(2);}written+=block;}
   long drain=SystemClock.elapsedRealtime()+1500;while(Integer.toUnsignedLong(t.getPlaybackHeadPosition())<written&&SystemClock.elapsedRealtime()<drain){if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted()||MonitorService.running||MonitorService.starting)throw new InterruptedException();routed=t.getRoutedDevice();if(routed==null||routed.getId()!=target.getId())throw new IOException("Route USB perdue pendant la lecture");SystemClock.sleep(10);}
   if(cancelled.getAsBoolean()||Thread.currentThread().isInterrupted()||MonitorService.running||MonitorService.starting)throw new InterruptedException();
   if(Integer.toUnsignedLong(t.getPlaybackHeadPosition())<written)throw new IOException("Lecture du signal non terminée : résultat non enregistrable");
   routed=t.getRoutedDevice();if(routed==null||routed.getId()!=target.getId())throw new IOException("Route USB perdue avant la fin");
   return "Paire "+(pair*2+1)+"/"+(pair*2+2)+" : signal 440 Hz envoyé à l’iD22 à environ −42 dBFS. Confirme à l’oreille si tes enceintes l’ont reçu. Le port optique et son format ne sont pas prouvés par Android.";
  }finally{if(t!=null){try{t.pause();t.flush();}catch(Exception ignored){}t.release();}}
 }
}
