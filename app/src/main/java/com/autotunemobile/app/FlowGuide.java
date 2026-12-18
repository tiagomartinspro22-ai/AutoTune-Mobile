package com.autotunemobile.app;

import android.content.Context;
import java.io.*;
import java.util.UUID;

/** Temporary playback stem in private cache, outside the user's takes and master. */
final class FlowGuide {
 static File resolve(Context c,String key){
  if(!key.matches("guide-[0-9a-f-]{36}"))return null;
  File file=new File(new File(c.getCacheDir(),key),"voice.wav");
  return file.isFile()&&file.length()>44?file:null;
 }
 static void remove(File wav){
  if(wav==null||!wav.getParentFile().getName().matches("guide-[0-9a-f-]{36}"))return;
  wav.delete();
  File dir=wav.getParentFile();
  new File(dir,"position.ms").delete();new File(dir,"position.tmp").delete();dir.delete();
 }
 static File generate(Context c,FlowScore score,FlowRender.Progress updates)throws IOException{
  File dir=new File(c.getCacheDir(),"guide-"+UUID.randomUUID());
  if(!dir.mkdir())throw new IOException("Espace de stockage insuffisant");
  File file=new File(dir,"voice.wav");
  boolean ok=false;
  try{
   ClipOffset.write(dir,FlowRender.origin(score));
   if(score.lyrics.equals(FlowRender.EXAMPLE)&&score.style==FlowArrange.RAP&&score.variant==0
       &&score.start==0&&score.bpm==120&&score.timings().equals(new FlowScore(score.lyrics,120,0,3).timings())){
    try(InputStream in=c.getAssets().open("flow/example.wav");OutputStream out=new FileOutputStream(file)){
     CoverPair.copy(in,out,2000000);
    }
    WavImport.validate(file);
   }else{
    File pack=FlowVoice.unpack(c.getNoBackupFilesDir(),c.getAssets().open("flow/voice.zip"));
    try(FlowVoice v=new FlowVoice(pack)){
     FlowRender.render(score,file,v::speak,updates);
    }
   }
   ok=true;return file;
  }finally{if(!ok)remove(file);}
 }
}
