package com.autotunemobile.app;
import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.os.*;

public class MonitorService extends Service {
 static {System.loadLibrary("vocal");}
 static native String nativeStart(int input,int output,int channel,int bursts,boolean mix,int latency,int range,boolean multi,int pair,int requestedRate);
 static native boolean nativeDesk(int mic,int pair,int mode);
 static native int nativeDeskState();
 static native void nativeMonitor(int level);
 static native int[] nativeInputs();
 static native int nativeBusOpen();
 static native int nativeBusFrames(int id);
 static native boolean nativeBusPush(int id,float[] samples,int frames);
 static native boolean nativeBusStart(int id);
 static native void nativeBusStop(int id);
 static int usbRate=48000,returnLevel=65;
 static native void nativeMuteMulti();

 static boolean multiMode=false;
 static int outputPair=0;
 static native void nativeStop();
 static native void nativeAdvanced(int quality,float formant,float transition,float tracking);
 static native void nativeGain(float gain);
 static native void nativeTune(boolean on,int key,int mode,float amount,float speed,float humanize,float flex,float vibrato,boolean classic);
 static native void nativeCreative(int mode,float amount,int quality);
 static native void nativeCreativeMotion(float speed,float width);
 static int creativeMode=0,creativeAmount=65,creativeQuality=0,creativeSpeed=50,creativeWidth=100;
 static int doubles=0,octave=0,grit=0,chop=0;
 static native void nativeHyperpop(float doubles,float octave,float grit,float chop,float bpm);
 static native void nativeFx(float comp,float space,float echo,float tone,float bpm,float duck,float warmth);
 static native float[] nativeMeter();
 static native String nativeStats();
 static native boolean nativeRecordStart(String path);
 static native String nativeRecordStop();
 static native boolean nativeRecording();
 static native boolean nativeRecordFailed();
 static native boolean nativeIsActive();
 static boolean running=false, starting=false;
 static String status="Monitoring arrete";
 static final String STOP="com.autotunemobile.app.STOP";
 static int inputId=-1,outputId=-1,channel=0,bursts=2;
 static boolean mix=true;
 static boolean tune=false;
 static int key=0,scale=0,amount=100,speed=12,gain=25,humanize=10,flex=0,vibrato=65,comp=0,space=0,echo=0,tone=0;
 static boolean classic=false,tempoSync=false;
 static int quality=2,latency=0,range=4,formant=0,transition=0,tracking=50;
 static boolean linkedTransition=true;
 static int bpm=120,duck=0,warmth=0,presetIndex=-1;
 private AudioManager manager;
 private VirtualMicBridge bridge;
 static boolean virtualMode=false;
 static String virtualStatus="Inactif";
 private final Handler h=new Handler(Looper.getMainLooper());
 private final Runnable watchdog=new Runnable(){public void run(){
  if(running && !nativeIsActive()){finish("Flux audio interrompu : "+nativeStats());return;}
  if(bridge!=null)virtualStatus=bridge.status();
  if(running)h.postDelayed(this,500);
 }};
 private final AudioDeviceCallback devices=new AudioDeviceCallback(){
  @Override public void onAudioDevicesRemoved(AudioDeviceInfo[] removed){
   for(AudioDeviceInfo d:removed)if(d.getId()==inputId||d.getId()==outputId){finish("Carte son deconnectee");return;}
  }
 };
 static void applySettings(){nativeAdvanced(quality,formant/10f,linkedTransition?-1:transition,tracking);nativeTune(tune,key,scale,amount/100f,speed,humanize,flex,vibrato/100f,classic);nativeFx(comp/100f,space/100f,echo/100f,tone/100f,tempoSync?bpm:0,duck/100f,warmth/100f);nativeHyperpop(doubles/100f,octave/100f,grit/100f,chop/100f,bpm);nativeGain(gain/100f);nativeCreative(creativeMode,creativeAmount/100f,creativeQuality);nativeCreativeMotion(creativeSpeed/100f,creativeWidth/100f);}
 @Override public void onCreate(){super.onCreate();manager=(AudioManager)getSystemService(AUDIO_SERVICE);manager.registerAudioDeviceCallback(devices,h);}
 private Notification notification(){
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("monitor","Monitoring microphone",NotificationManager.IMPORTANCE_LOW));
  PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,MonitorService.class).setAction(STOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  return new Notification.Builder(this,"monitor").setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("AutoTune Mobile").setContentText("Microphone USB actif — retour casque").setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Arreter",stop).build()).build();
 }
 @Override public int onStartCommand(Intent intent,int flags,int startId){
  if(intent==null || STOP.equals(intent.getAction())){finish("Monitoring arrete");return START_NOT_STICKY;}
  if(running)return START_NOT_STICKY;
  virtualMode=intent.getBooleanExtra("virtual",false);
  try{
   if(Build.VERSION.SDK_INT>=29)startForeground(101,notification(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
   else startForeground(101,notification());
   inputId=intent.getIntExtra("input",-1);outputId=intent.getIntExtra("output",-1);
   channel=intent.getIntExtra("channel",0);bursts=intent.getIntExtra("bursts",2);mix=intent.getBooleanExtra("mix",true);
   if(inputId<0||outputId<0){finish("Route USB invalide");return START_NOT_STICKY;}
   multiMode=intent.getBooleanExtra("multi",false)&&!virtualMode;outputPair=intent.getIntExtra("pair",0);
   usbRate=intent.getIntExtra("usbRate",48000);
   nativeMonitor(returnLevel);
   applySettings();
   String r=nativeStart(inputId,outputId,channel,bursts,mix,latency,range,multiMode,outputPair,usbRate);
   starting=false;
   if(!"OK".equals(r)){finish(r);return START_NOT_STICKY;}
   running=true;applySettings();
   status=multiMode?"USB 8 canaux · retour coupé":"Monitoring actif — casque uniquement";
   if(virtualMode){try{bridge=new VirtualMicBridge(()->h.post(()->{if(virtualMode)finish("Micro virtuel déconnecté");}));bridge.start();virtualStatus="En attente ADB";}catch(java.io.IOException ex){finish("Pont virtuel indisponible : "+ex.getMessage());return START_NOT_STICKY;}}
   h.post(watchdog);
  }catch(RuntimeException ex){finish("Impossible de demarrer : "+ex.getMessage());}
  return START_NOT_STICKY;
 }
 private void stopBridge(){virtualMode=false;if(bridge!=null){bridge.close();bridge=null;}virtualStatus="Inactif";}
 private void finish(String message){stopBridge();status=message;starting=false;running=false;h.removeCallbacks(watchdog);nativeStop();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
 @Override public void onDestroy(){stopBridge();h.removeCallbacks(watchdog);manager.unregisterAudioDeviceCallback(devices);nativeStop();if(running)status="Monitoring arrete par Android";running=false;starting=false;super.onDestroy();}
 @Override public IBinder onBind(Intent intent){return null;}
}
