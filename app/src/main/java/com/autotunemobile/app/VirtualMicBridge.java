package com.autotunemobile.app;
import android.net.LocalServerSocket;
import android.net.LocalSocket;
import java.io.*;
/** Same-device shell-only PCM bridge. No network listener, no recording files. */
final class VirtualMicBridge implements AutoCloseable {
 static final String SOCKET="com.autotunemobile.studio.vmic";
 static native boolean nativeEnable();
 static native void nativeDisable();
 static native int nativeRead(short[] dst);
 private volatile boolean closed=false;
 private LocalServerSocket server;
 private volatile LocalSocket client;
 private Thread worker;
 private volatile String status="En attente ADB";
 private final Runnable ended;
 VirtualMicBridge(Runnable ended)throws IOException{this.ended=ended;server=new LocalServerSocket(SOCKET);}
 String status(){return status;}
 void start(){worker=new Thread(this::run,"virtual-mic-pcm");worker.start();}
 private void run(){
  try{
   while(!closed){LocalSocket c=server.accept();if(c.getPeerCredentials().getUid()!=2000){c.close();continue;}client=c;break;}
   if(closed||client==null)return;
   client.setSoTimeout(15000);
   // Helper must register the policy and start its AudioTrack before requesting PCM.
   if(client.getInputStream().read()!=0x56)throw new IOException("Routage ADB non confirmé");
   if(!nativeEnable())throw new IOException("Flux USB 48 kHz requis");
   status="Flux PCM actif · réception externe à vérifier";
   OutputStream out=client.getOutputStream();short[] samples=new short[480];byte[] bytes=new byte[960];
   while(!closed){int n=nativeRead(samples);if(n<0)break;if(n==0){Thread.sleep(3);continue;}for(int i=0;i<n;i++){bytes[2*i]=(byte)samples[i];bytes[2*i+1]=(byte)(samples[i]>>8);}out.write(bytes,0,n*2);}
  }catch(Exception e){if(!closed)status="Micro virtuel : "+e.getMessage();}
  finally{nativeDisable();close();ended.run();}
 }
 @Override public void close(){closed=true;nativeDisable();try{if(client!=null)client.close();}catch(IOException ignored){}try{if(server!=null)server.close();}catch(IOException ignored){}}
}
