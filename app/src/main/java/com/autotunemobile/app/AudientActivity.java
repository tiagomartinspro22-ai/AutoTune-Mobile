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
 private UsbManager usb;private TextView report;private Button detect,probe,exclusive,dim,cut,testPair,savePair;private Spinner pairChoice;private TextView pairHistory;private Button silentPair;private int testedPair=-1;private boolean working,registered,exclusiveMode;
 private volatile int usbEpoch=0;
 private String selectedName;private int dimState=-1,cutState=-1;
 private final BroadcastReceiver receiver=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(isFinishing()||isDestroyed())return;if(UsbManager.ACTION_USB_DEVICE_DETACHED.equals(i.getAction())){UsbDevice gone=Build.VERSION.SDK_INT>=33?i.getParcelableExtra(UsbManager.EXTRA_DEVICE,UsbDevice.class):i.getParcelableExtra(UsbManager.EXTRA_DEVICE);if(gone!=null&&AudientProtocol.matches(gone.getVendorId(),gone.getProductId())){usbEpoch++;selectedName=null;dimState=cutState=-1;testedPair=-1;working=false;report.setText("iD22 déconnectée. Relance le diagnostic après reconnexion.");buttons();}return;}if(!ACTION.equals(i.getAction()))return;UsbDevice d=Build.VERSION.SDK_INT>=33?i.getParcelableExtra(UsbManager.EXTRA_DEVICE,UsbDevice.class):i.getParcelableExtra(UsbManager.EXTRA_DEVICE);if(d==null||!AudientProtocol.matches(d.getVendorId(),d.getProductId())||!d.getDeviceName().equals(selectedName))return;if(i.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED,false)&&usb.hasPermission(d))runProbe(d,0);else{working=false;report.setText("Autorisation USB refusée. Réessaie.");buttons();}}};
 @Override public void onCreate(Bundle state){super.onCreate(state);usb=(UsbManager)getSystemService(USB_SERVICE);
  ScrollView scroll=new ScrollView(this);
  scroll.setBackgroundColor(StudioUi.BG);scroll.setFitsSystemWindows(true);
  LinearLayout l=StudioUi.column(this);
  int pad=StudioUi.dp(this,16);l.setPadding(pad,pad,pad,pad);scroll.addView(l);setContentView(scroll);
  LinearLayout header=StudioUi.row(this);
  header.setGravity(android.view.Gravity.CENTER_VERTICAL);l.addView(header);
  Button close=StudioUi.icon(this,13,"Retour au studio");
  close.setOnClickListener(v->finish());StudioUi.iconSlot(header,close);
  header.addView(StudioUi.heading(this,"Audient iD22",23));
  StudioUi.section(l,"DÉTECTION ET DIAGNOSTIC");
  l.addView(StudioUi.label(this,"Pilote de contrôle expérimental. Baisse le volume physique avant les essais. Aucun réglage envoyé à la connexion.",13,StudioUi.MUTED));
  StudioUi.gap(l,10);
  detect=StudioUi.button(this,"Détecter la carte · sans ouvrir USB",true);StudioUi.action(l,detect);detect.setOnClickListener(v->passiveScan());
  probe=StudioUi.button(this,"Diagnostic du mixeur · interface 3 uniquement",false);StudioUi.action(l,probe);probe.setOnClickListener(v->requestProbe());
  exclusive=StudioUi.button(this,"Contrôle direct iD22 · interface 0",true);StudioUi.action(l,exclusive);exclusive.setOnClickListener(v->requestExclusive());
  StudioUi.section(l,"MONITEURS");
  dim=StudioUi.button(this,"Activer DIM (atténuation)",false);StudioUi.action(l,dim);dim.setOnClickListener(v->confirm(AudientProtocol.DIM));
  cut=StudioUi.button(this,"Activer CUT (couper les enceintes)",false);StudioUi.action(l,cut);cut.setOnClickListener(v->confirm(AudientProtocol.MUTE));
  l.addView(StudioUi.label(this,"DIM et CUT : activation et désactivation avec lecture de confirmation. Avant de désactiver, baisse le volume de tes enceintes. Routage complet non validé.",12,StudioUi.MUTED));
  StudioUi.section(l,"ESSAI DES PAIRES USB");
  pairChoice=new Spinner(this);ArrayAdapter<String> pairs=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,new String[]{"1 / 2","3 / 4","5 / 6","7 / 8"});pairs.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);pairChoice.setAdapter(pairs);pairChoice.setSelection(3);pairChoice.setMinimumHeight(StudioUi.dp(this,48));l.addView(pairChoice);
  testPair=StudioUi.button(this,"Tester la paire · signal faible",true);StudioUi.action(l,testPair);testPair.setOnClickListener(v->testOpticalPair());
  savePair=StudioUi.button(this,"J’ai entendu le signal dans mes enceintes",false);StudioUi.action(l,savePair);savePair.setOnClickListener(v->recordPair(true));
  silentPair=StudioUi.button(this,"Signal non entendu",false);StudioUi.action(l,silentPair);silentPair.setOnClickListener(v->recordPair(false));
  pairHistory=StudioUi.label(this,"",13,StudioUi.FG);l.addView(pairHistory);refreshPairHistory();
  l.addView(StudioUi.label(this,"Le test ne change pas le routage matériel. Commence à faible volume, micro coupé. Si la route Android disparaît après le diagnostic direct, reconnecte le câble.",12,StudioUi.MUTED));
  StudioUi.section(l,"RAPPORT DE DIAGNOSTIC");
  report=StudioUi.label(this,"Branche l’iD22 et son alimentation puis lance le diagnostic.",13,0xffeeeeee);report.setTextIsSelectable(true);report.setBackground(StudioUi.bg(this,StudioUi.PANEL,StudioUi.LINE,12));report.setPadding(pad,pad,pad,pad);StudioUi.action(l,report);
  Button copy=StudioUi.button(this,"Copier le diagnostic",false);StudioUi.action(l,copy);copy.setOnClickListener(v->{android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);cm.setPrimaryClip(ClipData.newPlainText("Audient diagnostic",report.getText()+"\n\n"+pairHistory.getText()));Toast.makeText(this,"Diagnostic copié",Toast.LENGTH_SHORT).show();});
  Button back=StudioUi.button(this,"Retour au studio",false);StudioUi.action(l,back);back.setOnClickListener(v->finish());
  IntentFilter filter=new IntentFilter(ACTION);filter.addAction(UsbManager.ACTION_USB_DEVICE_DETACHED);androidx.core.content.ContextCompat.registerReceiver(this,receiver,filter,androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);registered=true;buttons();passiveScan();
 }
 private void refreshPairHistory(){
  android.content.SharedPreferences prefs=getSharedPreferences("audient_route",MODE_PRIVATE);
  StringBuilder summary=new StringBuilder("Historique des essais · observations manuelles\n");
  for(int p=0;p<4;p++){int value=prefs.getInt("observation_"+p,0);summary.append(p*2+1).append("/").append(p*2+2).append(" : ").append(value==1?"entendu":value==2?"non entendu":"non renseigné").append('\n');}
  summary.append("Ces observations ne prouvent ni le port optique ni son format.");pairHistory.setText(summary.toString());
 }
 private void recordPair(boolean heard){
  if(working||MonitorService.running||MonitorService.starting||testedPair<0)return;
  android.content.SharedPreferences prefs=getSharedPreferences("audient_route",MODE_PRIVATE);
  android.content.SharedPreferences.Editor edit=prefs.edit().putInt("observation_"+testedPair,heard?1:2);
  if(heard)edit.putInt("pair",testedPair);else if(prefs.getInt("pair",-1)==testedPair)edit.remove("pair");
  edit.apply();testedPair=-1;refreshPairHistory();buttons();
 }
 private void buttons(){boolean free=!working&&!MonitorService.running&&!MonitorService.starting;testPair.setEnabled(free);pairChoice.setEnabled(free);savePair.setEnabled(free&&testedPair>=0);silentPair.setEnabled(free&&testedPair>=0);detect.setEnabled(!working);probe.setEnabled(!working);exclusive.setEnabled(!working&&!MonitorService.running&&!MonitorService.starting);boolean idle=!MonitorService.running&&!MonitorService.starting;dim.setEnabled(!working&&dimState>=0&&idle);cut.setEnabled(!working&&cutState>=0&&idle);dim.setText(dimState==1?"DIM actif · Désactiver":dimState==0?"DIM inactif · Activer":"DIM · état inconnu");cut.setText(cutState==1?"CUT actif · Désactiver":cutState==0?"CUT inactif · Activer":"CUT · état inconnu");}
 private void testOpticalPair(){if(working||MonitorService.running||MonitorService.starting)return;int p=pairChoice.getSelectedItemPosition();final int epoch=usbEpoch;new AlertDialog.Builder(this).setTitle("Test optique à faible niveau").setMessage("Arrête toute lecture et laisse le micro coupé. Baisse tes enceintes avant de lancer ce bref signal. Le test ne modifie aucun réglage matériel.").setNegativeButton("Annuler",null).setPositiveButton("Tester",(d,w)->{if(epoch!=usbEpoch||working||MonitorService.running||MonitorService.starting)return;working=true;testedPair=-1;buttons();report.setText("Test de la paire USB…");worker.execute(()->{String msg;boolean ok=false;try{msg=AudientPairTest.run(this,p,()->epoch!=usbEpoch);ok=true;}catch(Exception e){msg="Test impossible : "+e.getMessage();}final String result=msg;final boolean sent=ok;runOnUiThread(()->{if(isDestroyed()||isFinishing()||epoch!=usbEpoch)return;working=false;testedPair=sent?p:-1;report.setText(result);buttons();});});}).show();}
 private UsbDevice find(){if(usb==null)return null;for(UsbDevice d:usb.getDeviceList().values())if(AudientProtocol.matches(d.getVendorId(),d.getProductId()))return d;return null;}
 private void passiveScan(){if(working)return;dimState=cutState=-1;selectedName=null;UsbDevice d=find();StringBuilder s=new StringBuilder();s.append(d!=null?"Audient iD22 détectée par USB Host (2708:0001)\n":"iD22 non visible par USB Host\n");if(usb!=null){s.append("Périphériques USB visibles : ").append(usb.getDeviceList().size()).append("\n");for(UsbDevice item:usb.getDeviceList().values())s.append(String.format(Locale.ROOT,"%04x:%04x · %s\n",item.getVendorId(),item.getProductId(),item.getProductName()));}s.append(audioRoutes());s.append("\nDétection passive : aucune ouverture, aucune interface réclamée, aucune commande envoyée.\nSi USB Host détecte la carte mais aucune route audio ne s’affiche, Android n’a pas encore publié sa route audio. Arrête le monitoring et reconnecte la carte.");report.setText(s.toString());buttons();}
 private void requestProbe(){requestProbe(false);}
 private void requestExclusive(){if(working)return;if(MonitorService.running||MonitorService.starting){Toast.makeText(this,"Arrête le monitoring avant le contrôle direct",Toast.LENGTH_LONG).show();return;}new AlertDialog.Builder(this).setTitle("Contrôle USB exclusif temporaire").setMessage("Coupe tes enceintes et toute lecture audio. Android va temporairement libérer son interface de contrôle. Seules des lectures seront envoyées. Le pilote sera libéré à la fin ; reconnecte le câble USB si les routes ne reviennent pas. Aucun changement de fréquence, routage ou firmware.").setNegativeButton("Annuler",null).setPositiveButton("Tester",(d,w)->requestProbe(true)).show();}
 private void requestProbe(boolean direct){if(working)return;if(direct&&(MonitorService.running||MonitorService.starting))return;exclusiveMode=direct;dimState=cutState=-1;UsbDevice d=find();if(d==null){passiveScan();return;}selectedName=d.getDeviceName();working=true;buttons();if(usb.hasPermission(d)){runProbe(d,0);return;}try{Intent i=new Intent(ACTION).setPackage(getPackageName());PendingIntent pi=PendingIntent.getBroadcast(this,29,i,PendingIntent.FLAG_UPDATE_CURRENT|(Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0));usb.requestPermission(d,pi);report.setText("Autorise l’accès USB à l’iD22.");}catch(Exception e){working=false;report.setText("Autorisation impossible : "+e.getMessage());buttons();}}
 private String audioRoutes(){StringBuilder s=new StringBuilder("Routes Android :\n");AudioManager a=(AudioManager)getSystemService(AUDIO_SERVICE);if(a!=null)for(AudioDeviceInfo d:a.getDevices(AudioManager.GET_DEVICES_INPUTS | AudioManager.GET_DEVICES_OUTPUTS)){int t=d.getType();if(t==AudioDeviceInfo.TYPE_USB_DEVICE||t==AudioDeviceInfo.TYPE_USB_HEADSET||t==AudioDeviceInfo.TYPE_USB_ACCESSORY)s.append(d.getProductName()).append(d.isSource()?" · entrée":"").append(d.isSink()?" · sortie":"").append(" · canaux ").append(Arrays.toString(d.getChannelCounts())).append(" · Hz ").append(Arrays.toString(d.getSampleRates())).append('\n');}return s.toString();}
 private void confirm(int selector){
  if(working)return;
  int before=selector==AudientProtocol.DIM?dimState:selector==AudientProtocol.MUTE?cutState:-1;
  int target=AudientProtocol.toggleTarget(selector,before);if(target<0)return;
  if(MonitorService.running||MonitorService.starting){Toast.makeText(this,"Arrête le monitoring avant toute commande",Toast.LENGTH_LONG).show();return;}
  UsbDevice d=find();if(d==null||!usb.hasPermission(d)||!d.getDeviceName().equals(selectedName)){if(exclusiveMode)requestExclusive();else requestProbe();return;}
  final int epoch=usbEpoch;String action=target==1?"Activer":"Désactiver",name=selector==AudientProtocol.DIM?"DIM":"CUT";
  new AlertDialog.Builder(this).setTitle(action+" "+name+" ?").setMessage(target==0?"Le niveau des enceintes peut remonter brusquement. Coupe la lecture et baisse leur volume physique avant de confirmer.":"Le réglage sera envoyé à la carte, puis relu. Garde le volume physique bas.").setNegativeButton("Annuler",null).setPositiveButton(action,(dialog,w)->{if(epoch==usbEpoch&&!working&&!MonitorService.running&&!MonitorService.starting){working=true;buttons();runProbe(d,selector,target);}}).show();
 }
 private int readBool(UsbDeviceConnection c,int iface,int selector){byte[] data=new byte[1];return AudientProtocol.bool(data,c.controlTransfer(AudientProtocol.GET,AudientProtocol.REQUEST,selector,AudientProtocol.readIndex(AudientProtocol.MONITOR,iface),data,1,250));}
 private String state(int n){return n<0?"non disponible":n==1?"activé":"désactivé";}
 private String readLevel(UsbDeviceConnection c,int iface,int entity,int selector){byte[] b=new byte[2];int n=c.controlTransfer(AudientProtocol.GET,AudientProtocol.REQUEST,selector,AudientProtocol.readIndex(entity,iface),b,2,250);return n==2?String.format(Locale.ROOT,"0x%04x",AudientProtocol.signed16(b)&65535):"non disponible ("+n+")";}
 private String read32(UsbDeviceConnection c,int iface,int entity,int selector,boolean format){byte[] b=new byte[4];int n=c.controlTransfer(AudientProtocol.GET,1,selector,AudientProtocol.readIndex(entity,iface),b,4,250);if(n!=4)return "non disponible ("+n+")";long v=AudientProtocol.u32(b);return format?(v==0?"ADAT (à vérifier)":v==1?"S/PDIF (à vérifier)":"inconnu "+v):v+" (brut, Hz à vérifier)";}
 private String descriptorName(UsbDeviceConnection c,int index,int lang){if(index==0||lang==0)return "";byte[] b=new byte[255];int n=c.controlTransfer(0x80,6,0x0300|index,lang,b,b.length,250);if(n<2||(b[1]&255)!=3)return "";int len=Math.min(n,b[0]&255);return len>=2?new String(b,2,(len-2)&~1,java.nio.charset.StandardCharsets.UTF_16LE):"";}
 private void appendDescriptors(UsbDeviceConnection c,StringBuilder s){byte[] raw=c.getRawDescriptors();if(raw==null){s.append("Descripteurs USB indisponibles\n");return;}byte[] languages=new byte[255];int n=c.controlTransfer(0x80,6,0x0300,0,languages,languages.length,250);int lang=n>=4&&(languages[1]&255)==3?(languages[2]&255)|((languages[3]&255)<<8):0;s.append("\nEntités AudioControl (identifiants réels) :\n");for(AudientDescriptors.Entity entity:AudientDescriptors.entities(raw)){s.append(String.format(Locale.ROOT,"Type %02x ID %02x string %d %s · %s\n",entity.subtype,entity.id,entity.stringIndex,descriptorName(c,entity.stringIndex,lang),AudientDescriptors.hex(entity.raw)));}s.append("\nInterfaces USB et endpoints :\n").append(AudientDescriptors.interfaces(raw));s.append("Descripteurs USB bruts : ").append(AudientDescriptors.hex(raw)).append("\n");}
 private void runProbe(UsbDevice device,int command){runProbe(device,command,-1);}
 private void runProbe(UsbDevice device,int command,int target){String routes=audioRoutes();final boolean direct=exclusiveMode;final int epoch=usbEpoch;worker.execute(()->{
   StringBuilder s=new StringBuilder("Audient iD22 · USB 2708:0001\n").append(routes);int ds=-1,cs=-1;UsbDeviceConnection c=null;UsbInterface claimed=null;
   try{if(epoch!=usbEpoch)throw new IllegalStateException("Session USB expirée");if(!usb.hasPermission(device))throw new IllegalStateException("Autorisation USB absente");c=usb.openDevice(device);if(c==null)throw new IllegalStateException("Ouverture USB refusée");
    for(int i=0;i<device.getInterfaceCount();i++){UsbInterface in=device.getInterface(i);s.append(String.format(Locale.ROOT,"Interface %d alt %d classe %02x sous-classe %02x\n",in.getId(),in.getAlternateSetting(),in.getInterfaceClass(),in.getInterfaceSubclass()));}
    if(direct){if(MonitorService.running||MonitorService.starting)throw new IllegalStateException("Monitoring actif : contrôle exclusif annulé");for(int i=0;i<device.getInterfaceCount();i++){UsbInterface in=device.getInterface(i);if(AudientProtocol.audioControl(in.getId(),in.getInterfaceClass(),in.getInterfaceSubclass(),in.getAlternateSetting())&&c.claimInterface(in,true)){claimed=in;break;}}if(claimed==null)throw new IllegalStateException("Android refuse le contrôle exclusif de l’interface 0");s.append("Mode exclusif temporaire · interface AudioControl 0\n");}else{for(int i=0;i<device.getInterfaceCount();i++){UsbInterface in=device.getInterface(i);if(AudientProtocol.spare(in.getId(),in.getInterfaceClass(),in.getAlternateSetting())&&c.claimInterface(in,false)){claimed=in;break;}}if(claimed==null)throw new IllegalStateException("Pas d’interface de contrôle libre. Aucun pilote audio détaché.");}
    int id=claimed.getId();s.append("Interface de contrôle : ").append(id).append('\n');ds=readBool(c,id,AudientProtocol.DIM);cs=readBool(c,id,AudientProtocol.MUTE);
    if(command!=0){
     int before=command==AudientProtocol.DIM?ds:command==AudientProtocol.MUTE?cs:-1;
     if(epoch!=usbEpoch||MonitorService.running||MonitorService.starting||AudientProtocol.toggleTarget(command,before)!=target)s.append("Commande annulée : état modifié, inconnu ou monitoring actif. Relis les réglages.\n");
     else{byte[] value={(byte)target};int n=c.controlTransfer(AudientProtocol.SET,AudientProtocol.REQUEST,command,AudientProtocol.readIndex(AudientProtocol.MONITOR,id),value,1,250);int after=readBool(c,id,command);s.append(n==1&&after==target?"Commande acceptée et relue. Vérifie le voyant physique.\n":"Commande non confirmée (retour "+n+", lecture "+after+").\n");ds=readBool(c,id,AudientProtocol.DIM);cs=readBool(c,id,AudientProtocol.MUTE);}
    }
    s.append("DIM : ").append(state(ds)).append("\nCUT : ").append(state(cs)).append("\nVolume moniteurs (brut) : ").append(readLevel(c,id,AudientProtocol.MONITOR,AudientProtocol.VOLUME)).append("\nVolume casque (brut) : ").append(readLevel(c,id,0x0c,AudientProtocol.PHONES)).append('\n');
    if(command==0){appendDescriptors(c,s);s.append("Horloge : ").append(read32(c,id,0x3e,0x0600,false)).append('\n');s.append("Optique entrée : ").append(read32(c,id,0x01,0x0000,true)).append('\n');s.append("Optique sortie : ").append(read32(c,id,0x14,0x0100,true)).append('\n');s.append("Routage DSP : lecture suspendue tant que les sélecteurs iD22 ne sont pas documentés. Utilise le test des paires USB.\n");}
    s.append(ds<0&&cs<0?"Protocole non confirmé sur cette iD22. Aucun contrôle activé.":"Lecture du protocole disponible partiellement. Contrôle physique à confirmer.");
   }catch(Exception e){s.append("\nDiagnostic : ").append(e.getMessage());ds=cs=-1;}finally{if(c!=null){if(claimed!=null)try{s.append("\nInterface libérée : ").append(c.releaseInterface(claimed));}catch(Exception ignored){s.append("\nLibération non confirmée");}c.close();if(direct)s.append("\nSi le son ne revient pas, débranche puis rebranche uniquement le câble USB.");}}
   final int d=ds,m=cs;final String result=s.toString();runOnUiThread(()->{if(isDestroyed()||isFinishing()||epoch!=usbEpoch)return;working=false;dimState=d;cutState=m;report.setText(result);buttons();});
  });}
 @Override protected void onDestroy(){usbEpoch++;if(registered)unregisterReceiver(receiver);worker.shutdownNow();super.onDestroy();}
}
