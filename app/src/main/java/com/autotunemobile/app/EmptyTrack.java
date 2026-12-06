package com.autotunemobile.app;
import java.io.*;
import java.util.UUID;
/** A persistent empty voice lane, not a silent audio file. */
final class EmptyTrack {
 static final String NAME="empty.track";
 static boolean is(File f){return f!=null&&NAME.equals(f.getName());}
 static boolean visible(File dir){return new File(dir,NAME).isFile()&&new File(dir,"wet.wav").length()<=44;}
 static File create(File project)throws IOException{
  File dir=new File(project,"voix_"+UUID.randomUUID());if(!dir.mkdir())throw new IOException("Création piste impossible");
  File marker=new File(dir,NAME);try{if(!marker.createNewFile())throw new IOException("Piste existante");return marker;}catch(IOException e){dir.delete();throw e;}
 }
 static boolean audio(File f){return f!=null&&!is(f)&&f.isFile()&&f.length()>44;}
}
