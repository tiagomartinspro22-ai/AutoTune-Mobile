package com.autotunemobile.app;
import android.annotation.SuppressLint;
import android.content.Context;
import android.media.*;
import android.net.LocalSocket;
import android.net.LocalSocketAddress;
import android.os.Looper;
import java.io.*;
import java.lang.reflect.*;
/**
 * ADB shell entry point, adapted from MicInjector (Simon Chan, MIT).
 * Explicit opt-in; policy lifetime tied to the socket.
 */
public final class VirtualMicShell {
 private static Object invoke(Object o,String name,Class<?>[] types,Object... args)throws Exception{return o.getClass().getMethod(name,types).invoke(o,args);}
 @SuppressLint({"PrivateApi","DiscouragedPrivateApi"})
 public static void main(String[] args)throws Exception{
  if(android.os.Build.VERSION.SDK_INT<33||android.os.Process.myUid()!=2000)throw new SecurityException("Android 13+ et ADB shell requis");
  // Only explicit capture presets. Avoid UNPROCESSED used by the physical USB input.
  int preset=args.length==0?MediaRecorder.AudioSource.CAMCORDER:Integer.parseInt(args[0]);
  if(preset!=0&&preset!=1&&preset!=5&&preset!=6&&preset!=7)throw new IllegalArgumentException("Preset 0,1,5,6,7 uniquement");
  LocalSocket socket=new LocalSocket();AudioTrack track=null;Object policy=null;AudioManager manager=null;boolean registered=false;
  try{
   socket.connect(new LocalSocketAddress(VirtualMicBridge.SOCKET,LocalSocketAddress.Namespace.ABSTRACT));
   Looper.prepare();
   Class<?> at=Class.forName("android.app.ActivityThread");Object thread=at.getDeclaredMethod("systemMain").invoke(null);Context context=(Context)at.getDeclaredMethod("getSystemContext").invoke(thread);
   manager=context.getSystemService(AudioManager.class);
   AudioAttributes.Builder attrs=new AudioAttributes.Builder();
   attrs.getClass().getDeclaredMethod("setCapturePreset",int.class).invoke(attrs,preset);
   Class<?> rb=Class.forName("android.media.audiopolicy.AudioMixingRule$Builder");Object ruleBuilder=rb.getDeclaredConstructor().newInstance();
   invoke(ruleBuilder,"setTargetMixRole",new Class<?>[]{int.class},1);
   invoke(ruleBuilder,"addMixRule",new Class<?>[]{int.class,Object.class},2,attrs.build());
   Object rule=invoke(ruleBuilder,"build",new Class<?>[]{});
   Class<?> mb=Class.forName("android.media.audiopolicy.AudioMix$Builder");Object mixBuilder=mb.getDeclaredConstructor(rule.getClass()).newInstance(rule);
   AudioFormat format=new AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build();
   invoke(mixBuilder,"setFormat",new Class<?>[]{AudioFormat.class},format);
   invoke(mixBuilder,"setRouteFlags",new Class<?>[]{int.class},2);
   Object mix=invoke(mixBuilder,"build",new Class<?>[]{});
   Class<?> pb=Class.forName("android.media.audiopolicy.AudioPolicy$Builder");Object policyBuilder=pb.getDeclaredConstructor(Context.class).newInstance(context);
   invoke(policyBuilder,"addMix",new Class<?>[]{mix.getClass()},mix);policy=invoke(policyBuilder,"build",new Class<?>[]{});
   int result=(Integer)invoke(manager,"registerAudioPolicy",new Class<?>[]{policy.getClass()},policy);
   if(result!=0)throw new IOException("registerAudioPolicy="+result);registered=true;
   track=(AudioTrack)invoke(policy,"createAudioTrackSource",new Class<?>[]{mix.getClass()},mix);
   if(track==null||track.getState()!=AudioTrack.STATE_INITIALIZED)throw new IOException("AudioTrack virtuel indisponible");
   track.play();socket.getOutputStream().write(0x56);System.out.println("Politique active, preset "+preset+"; arrêt avec Ctrl+C ou depuis AutoTune.");
   InputStream in=socket.getInputStream();byte[] buffer=new byte[960];int filled=0;
   while(true){int n=in.read(buffer,filled,buffer.length-filled);if(n<0)break;filled+=n;if(filled<buffer.length)continue;int off=0;while(off<filled){int w=track.write(buffer,off,filled-off,AudioTrack.WRITE_BLOCKING);if(w<=0)throw new IOException("AudioTrack write="+w);off+=w;}filled=0;}
  }finally{if(track!=null){try{track.stop();}catch(Exception ignored){}track.release();}if(registered&&manager!=null&&policy!=null){try{invoke(manager,"unregisterAudioPolicy",new Class<?>[]{policy.getClass()},policy);}catch(Exception e){System.err.println(e);}}socket.close();}
 }
}
