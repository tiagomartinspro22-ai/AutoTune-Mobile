package com.autotunemobile.app;
import java.io.*;
import java.util.UUID;
/** Each REC gets a fresh directory; publish replacement only after valid WAVs. */
final class SafeCapture {
 static File create(File project,int offset)throws IOException{
  File d=new File(project,"prise_"+UUID.randomUUID());if(!d.mkdir())throw new IOException("Dossier de prise");
  ClipOffset.write(d,offset);new File(d,"monitor-level").createNewFile();return d;
 }
 static boolean valid(File dir){try{VocalEngineer.format(new File(dir,"wet.wav"));VocalEngineer.format(new File(dir,"raw.wav"));return true;}catch(IOException ex){return false;}}
 static void merged(File dir)throws IOException{File marker=new File(dir,"capture.merged");if(!marker.createNewFile()&&!marker.isFile())throw new IOException("Marqueur de fusion");}
 static boolean hidden(File dir){return new File(dir,"capture.merged").isFile();}
 static File fill(File empty,File capture)throws IOException{
  File root=empty.getParentFile();if(!EmptyTrack.visible(root)||!valid(capture)||TrackEdit.marker(root).exists())throw new IOException("Piste vide indisponible ou capture invalide");
  File stage=TrackEdit.stage(root),dest=TrackEdit.slot(stage,0);
  TrackEdit.copy(new File(capture,"raw.wav"),new File(dest,"raw.wav"));TrackEdit.copy(new File(capture,"wet.wav"),new File(dest,"wet.wav"));
  if(!valid(dest))throw new IOException("Copie WAV invalide");
  ClipOffset.write(dest,ClipOffset.read(capture));new File(dest,"monitor-level").createNewFile();TrackEdit.publish(root,stage,1);return new File(dest,"wet.wav");
 }
}
