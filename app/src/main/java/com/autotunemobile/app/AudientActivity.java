package com.autotunemobile.app;
import android.app.*;
import android.content.*;
import android.hardware.usb.*;
import android.media.*;
import android.os.*;
import android.widget.*;
import java.util.concurrent.*;
import java.util.*;
/** Experimental iD22 control panel. Explicit permission, no forced interface detach,
 * no initial writes. Read back supported monitor controls before offering DIM/CUT.
 * Based on BiD driver.h, MIT, commit 2b1cd8e9a84187202c86ab5ff00114b86be37d97. */
public final class AudientActivity extends Activity {
 private static final String ACTION="com.autotunemobile.app.AUDIENT_USB_PERMISSION";
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 private UsbManager usb;private TextView report;private Button probe,dim,cut;private boolean working,registered;
 private String selectedName;private int dimState=-1,cutState=-1;
 private final BroadcastReceiver receiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(!ACTION.equals(i.getAction())||isFinishing()||isDestroyed())return;UsbDevice d=Build.VERSION.SDK_INT>=33?i.getParcelableExtra(UsbManager.EXTRA_DEVICE,UsbDevice.class):i.getParcelableExtra(UsbManager.EXTRA_DEVICE);if(d==null||!AudientProtocol.matches(d.getVendorId(),d.getProductId())||!d.getDeviceName().equals(selectedName))return;if(i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED,false)&&usb.hasPermission(d))runProbe(d,0);else{working=false;report.setText("Autorisation USB refusée. Réessaie.");buttons();}}};
 @Override public void onCreate(Bundle state){super.onCreate(state);usb=(UsbManager)getSystemService(USB_SERVICE);
  ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);int pad=StudioUi.dp(this,16);l.setPadding(pad,pad,pad,pad);scroll.addView(l);setContentView(scroll);
  l.addView(StudioUi.label(this,"AUDIENT CONTROL · iD22",20,StudioUi.ACC));
  l.addView(StudioUi.label(this,"Pilote de contrôle expérimental. Baisse le volume physique avant les essais. Aucun réglage envoyé à la connexion.",13,StudioUi.MUTED));
  probe=StudioUi.button(this,"Détecter / lire les réglages",true);l.addView(probe);probe.setOnClickListener(v->requestProbe());
  dim=StudioUi.button(this,"Activer DIM (atténuation)",false);l.addView(dim);dim.setOnClickListener(v->confirm(AudientProtocol.DIM));
  cut=StudioUi.button(this,"Activer CUT (couper les enceintes)",false);l.addView(cut);cut.setOnClickListener(v->confirm(AudientProtocol.MUTE));
  l.addView(StudioUi.label(this,"Pour désactiver DIM/CUT, utilise les boutons physiques. Routage complet et mixeur matériel non validés.",12,StudioUi.MUTED));
  report=StudioUi.label(this,"Branche l’iD22 et son alimentation puis lance le diagnostic.",13,0xffeeeeee);report.setTextIsSelectable(true);l.addView(report);
  Button copy=StudioUi.button(this,"Copier le diagnostic",false);l.addView(copy);copy.setOnClickListener(v->{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("Audient diagnostic",report.getText()));Toast.makeText(this,"Diagnostic copié",Toast.LENGTH_SHORT).show();});
  Button back=StudioUi.button(this,"Retour au studio",false);l.addView(back);back.setOnClickListener(v->finish());
  IntentFilter filter=new IntentFilter(ACTION);androidx.core.content.ContextCompat.registerReceiver(this,receiver,filter,androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);registered=true;buttons();
 }
 private void buttons(){probe.setEnabled(!working);dim.setEnabled(!working&&dimState==0);cut.setEnabled(!working&&cutState==0);}
 private UsbDevice find(){if(usb==null)return null;for(UsbDevice d:usb.getDeviceList().values())if(AudientProtocol.matches(d.getVendorId(),d.getProductId()))return d;return null;}
 private void requestProbe(){if(working)return;dimState=cutState=-1;UsbDevice d=find();if(d==null){report.setText("iD22 USB 2708:0001 introuvable.\n"+audioRoutes());buttons();return;}selectedName=d.getDeviceName();working=true;buttons();if(usb.hasPermission(d)){runProbe(d,0);return;}try{Intent i=new Intent(ACTION).setPackage(getPackageName());PendingIntent pi=PendingIntent.getBroadcast(this,29,i,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));usb.requestPermission(d,pi);report.setText("Autorise l’accès USB à l’iD22.");}catch(Exception e){working=false;report.setText("Autorisation impossible : "+e.getMessage());buttons();}}
 private String audioRoutes(){StringBuilder s=new StringBuilder("Routes Android :\n");AudioManager a=(AudioManager)getSystemService(AUDIO_SERVICE);if(a!=null)for(AudioDeviceInfo d:a.getDevices(AudioManager.GET_DEVICES_INPUTS | AudioManager.GET_DEVICES_OUTPUTS)){int t=d.getType();if(t==AudioDeviceInfo.TYPE_USB_DEVICE||t==AudioDeviceInfo.TYPE_USB_HEADSET||t==AudioDeviceInfo.TYPE_USB_ACCESSORY)s.append(d.getProductName()).append(d.isSource()?" · entrée":"").append(d.isSink()?" · sortie":"").append(" · canaux ").append(Arrays.toString(d.getChannelCounts())).append(" · Hz ").append(Arrays.toString(d.getSampleRates())).append('\n');}return s.toString();}
 private void confirm(int selector){if(working||!AudientProtocol.attenuationOnly(selector,1))return;UsbDevice d=find();if(d==null||!usb.hasPermission(d)||!d.getDeviceName().equals(selectedName)){requestProbe();return;}new AlertDialog.Builder(this).setTitle("Commande matérielle expérimentale").setMessage("Baisse d’abord le volume physique. Envoyer uniquement "+(selector==AudientProtocol.DIM?"DIM":"CUT")+" ? Le résultat sera relu sur l’interface.").setNegativeButton("Annuler",null).setPositiveButton("Activer",(a,w)->{if(!working){working=true;buttons();runProbe(d,selector);}}).show();}
 private int readBool(UsbDeviceConnection c,int iface,int selector){byte[] data=new byte[1];return AudientProtocol.bool(data,c.controlTransfer(AudientProtocol.GET,AudientProtocol.REQUEST,selector,AudientProtocol.index(AudientProtocol.MONITOR,iface),data,1,250));}
 private String state(int n){return n<0?"non disponible":n==1?"activé":"désactivé";}
 private String readLevel(UsbDeviceConnection c,int iface,int entity,int selector){byte[] b=new byte[2];int n=c.controlTransfer(AudientProtocol.GET,AudientProtocol.REQUEST,selector,AudientProtocol.index(entity,iface),b,2,250);return n==2?String.format(Locale.ROOT,"0x%04x",AudientProtocol.signed16(b)&65535):"non disponible ("+n+")";}
 private void runProbe(UsbDevice device,int command){String routes=audioRoutes();boolean idle=!MonitorService.running&&!MonitorService.starting;worker.execute(()->{
   StringBuilder s=new StringBuilder("Audient iD22 · USB 2708:0001\n").append(routes);int ds=-1,cs=-1;UsbDeviceConnection c=null;UsbInterface claimed=null;
   try{if(!usb.hasPermission(device))throw new IllegalStateException("Autorisation USB absente");c=usb.openDevice(device);if(c==null)throw new IllegalStateException("Ouverture USB refusée");
    for(int i=0;i<device.getInterfaceCount();i++){UsbInterface in=device.getInterface(i);s.append(String.format(Locale.ROOT,"Interface %d alt %d classe %02x sous-classe %02x\n",in.getId(),in.getAlternateSetting(),in.getInterfaceClass(),in.getInterfaceSubclass()));}
    for(int i=0;i<device.getInterfaceCount();i++){UsbInterface in=device.getInterface(i);if(AudientProtocol.spare(in.getId(),in.getInterfaceClass(),in.getAlternateSetting())&&c.claimInterface(in,false)){claimed=in;break;}}
    if(claimed==null)throw new IllegalStateException("Pas d’interface de contrôle libre. Aucun pilote audio détaché.");
    int id=claimed.getId();s.append("Interface de contrôle : ").append(id).append('\n');ds=readBool(c,id,AudientProtocol.DIM);cs=readBool(c,id,AudientProtocol.MUTE);
    if(command!=0){int before=command==AudientProtocol.DIM?ds:cs;if(before!=0||!AudientProtocol.attenuationOnly(command,1))s.append("Commande annulée : état non confirmé.\n");else{byte[] one={1};int n=c.controlTransfer(AudientProtocol.SET,AudientProtocol.REQUEST,command,AudientProtocol.index(AudientProtocol.MONITOR,id),one,1,250);int after=readBool(c,id,command);s.append(n==1&&after==1?"Commande acceptée et relue. Vérifie le résultat physique.\n":"Commande non confirmée (retour "+n+", lecture "+after+").\n");ds=readBool(c,id,AudientProtocol.DIM);cs=readBool(c,id,AudientProtocol.MUTE);}}
    s.append("DIM : ").append(state(ds)).append("\nCUT : ").append(state(cs)).append("\nVolume moniteurs (brut) : ").append(readLevel(c,id,AudientProtocol.MONITOR,AudientProtocol.VOLUME)).append("\nVolume casque (brut) : ").append(readLevel(c,id,0x0c,AudientProtocol.PHONES)).append('\n');
    if(command==0&&ds<0&&cs<0&&idle){
     // The iD22 does not answer BiD requests on the DFU interface. Only
     // try read-only AudioControl if Android willingly releases the claim.
     c.releaseInterface(claimed);claimed=null;
     UsbInterface ac=null;for(int i=0;i<device.getInterfaceCount();i++){UsbInterface in=device.getInterface(i);if(in.getId()==0&&in.getAlternateSetting()==0&&in.getInterfaceClass()==1&&in.getInterfaceSubclass()==1){ac=in;break;}}
     if(ac!=null&&c.claimInterface(ac,false)){claimed=ac;s.append("AudioControl 0 accessible sans détachement · lecture seule\n");for(int selector:new int[]{0x0500,0x0400,0x1200}){int len=selector==0x1200?2:1;byte[] data=new byte[len];int n=c.controlTransfer(0xa1,1,selector,0x3600,data,len,250);s.append(String.format(Locale.ROOT,"AC GET 0x%04x : %d",selector,n));if(n==len)s.append(" · ").append(Arrays.toString(data));s.append('\n');}}
     else s.append("AudioControl 0 réservé par Android : aucun détachement forcé.\n");
    }
    s.append(ds<0&&cs<0?"Protocole non confirmé sur cette iD22. Aucun contrôle activé.":"Lecture du protocole disponible partiellement. Contrôle physique à confirmer.");
   }catch(Exception e){s.append("\nDiagnostic : ").append(e.getMessage());ds=cs=-1;}finally{if(c!=null){if(claimed!=null)try{c.releaseInterface(claimed);}catch(Exception ignored){}c.close();}}
   final int d=ds,m=cs;final String result=s.toString();runOnUiThread(()->{if(isDestroyed()||isFinishing())return;working=false;dimState=d;cutState=m;report.setText(result);buttons();});
  });}
 @Override protected void onDestroy(){if(registered)unregisterReceiver(receiver);worker.shutdownNow();super.onDestroy();}
}
