package com.autotunemobile.app;
import java.io.*;
import java.util.UUID;
/** Non-destructive paired WAV splice. A single atomic pointer selects the revision. */
final class PunchEdit {
 static File root(File dir){File p=dir.getParentFile();return p!=null&&p.getName().equals(".revisions")?p.getParentFile():dir;}
 static File active(File dir){File r=root(dir);try(DataInputStream in=new DataInputStream(new FileInputStream(new File(r,"active.rev")))){String id=in.readUTF();if(!id.matches("rev_[a-f0-9-]+"))return r;File v=new File(new File(r,".revisions"),id);if(new File(v,"wet.wav").isFile()&&new File(v,"raw.wav").isFile())return v;}catch(IOException ignored){}return r;}
 static void point(File root,String id)throws IOException{File tmp=new File(root,"active.tmp");try(FileOutputStream file=new FileOutputStream(tmp);DataOutputStream out=new DataOutputStream(file)){out.writeUTF(id);out.flush();file.getFD().sync();}if(!tmp.renameTo(new File(root,"active.rev")))throw new IOException("Révision non activée");}
 static boolean canPunch(File file){return file!=null&&file.getName().equals("wet.wav")&&new File(file.getParentFile(),"raw.wav").isFile();}
 static boolean canUndo(File file){return file!=null&&!active(file.getParentFile()).equals(root(file.getParentFile()));}
 static void undo(File file)throws IOException{File root=root(file.getParentFile()),v=active(root);if(v.equals(root))return;String prev;try(DataInputStream in=new DataInputStream(new FileInputStream(new File(v,"previous.rev")))){prev=in.readUTF();}point(root,prev);}
 static void merge(File old,File fresh,File dest,int oldMs,int newMs,int startMs,double oldGain)throws IOException{
  VocalEngineer.Format a=VocalEngineer.format(old),b=VocalEngineer.format(fresh);
  if(a.rate!=b.rate||a.ch!=b.ch||a.bits!=b.bits||a.bits!=24)throw new IOException("Réenregistrement : formats différents (prise originale conservée)");
  long first=Math.round((oldMs-startMs)*a.rate/1000.0),at=Math.round((newMs-startMs)*a.rate/1000.0),end=at+b.frames(),frames=Math.max(first+a.frames(),end),bytes=frames*a.align;
  if(bytes<=0||bytes>512L*1024*1024)throw new IOException("Prise trop longue");
  try(InputStream oldIn=VocalEngineer.audio(old,a);InputStream newIn=VocalEngineer.audio(fresh,b);OutputStream out=new BufferedOutputStream(new FileOutputStream(dest))){
   VocalEngineer.text(out,"RIFF");VocalEngineer.le(out,36+bytes+(bytes&1),4);VocalEngineer.text(out,"WAVEfmt ");VocalEngineer.le(out,16,4);VocalEngineer.le(out,1,2);VocalEngineer.le(out,a.ch,2);VocalEngineer.le(out,a.rate,4);VocalEngineer.le(out,a.rate*a.align,4);VocalEngineer.le(out,a.align,2);VocalEngineer.le(out,24,2);VocalEngineer.text(out,"data");VocalEngineer.le(out,bytes,4);
   for(long i=0;i<frames;i++){boolean o=i>=first&&i<first+a.frames(),n=i>=at&&i<end;for(int ch=0;ch<a.ch;ch++){double x=o?VocalEngineer.sample(oldIn,24)*oldGain:0;double y=n?VocalEngineer.sample(newIn,24):x;VocalEngineer.le(out,Math.round(Math.max(-1,Math.min(1,y))*8388607),3);}}
   if((bytes&1)!=0)out.write(0);
  }WavImport.validate(dest);
 }
 static File replace(File target,File capture,int level)throws IOException{
  File original=target.getParentFile(),root=root(original),revs=new File(root,".revisions");if(!revs.isDirectory()&&!revs.mkdir())throw new IOException("Dossier révisions");
  File next=new File(revs,"rev_"+UUID.randomUUID());if(!next.mkdir())throw new IOException("Nouvelle révision");
  int oldMs=ClipOffset.read(original),newMs=ClipOffset.read(capture),start=Math.min(oldMs,newMs);
  merge(new File(original,"raw.wav"),new File(capture,"raw.wav"),new File(next,"raw.wav"),oldMs,newMs,start,1);
  merge(new File(original,"wet.wav"),new File(capture,"wet.wav"),new File(next,"wet.wav"),oldMs,newMs,start,level/100.0);
  ClipOffset.write(next,start);new File(next,"monitor-level").createNewFile();
  try(DataOutputStream out=new DataOutputStream(new FileOutputStream(new File(next,"previous.rev")))){out.writeUTF(original.equals(root)?"":original.getName());}
  point(root,next.getName());return new File(next,"wet.wav");
 }
}
