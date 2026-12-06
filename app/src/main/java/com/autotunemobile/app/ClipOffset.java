package com.autotunemobile.app;
import java.io.*;
/** Position in milliseconds, relative to session zero. Legacy takes start at zero. */
final class ClipOffset {
 static final int MAX=24*60*60*1000;
 static int clamp(long ms){return (int)Math.max(0,Math.min(MAX,ms));}
 static int read(File dir){try(DataInputStream in=new DataInputStream(new FileInputStream(new File(dir,"position.ms")))){return clamp(in.readInt());}catch(IOException ex){return 0;}}
 static void write(File dir,int ms)throws IOException{
  File tmp=new File(dir,"position.tmp"),dst=new File(dir,"position.ms");
  try(FileOutputStream file=new FileOutputStream(tmp);DataOutputStream out=new DataOutputStream(file)){out.writeInt(clamp(ms));out.flush();file.getFD().sync();}
  if(!tmp.renameTo(dst)){tmp.delete();throw new IOException("Position de clip non sauvegardée");}
 }
 static int localSeek(int cursor,int offset){return Math.max(0,clamp(cursor)-clamp(offset));}
 static int delay(int cursor,int offset){return Math.max(0,clamp(offset)-clamp(cursor));}
 static boolean expired(int cursor,int offset,int duration){return (long)clamp(cursor)>=clamp(offset)+(long)Math.max(0,duration);}
}
