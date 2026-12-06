package com.autotunemobile.app;
import java.io.*;
import java.util.*;
/** Publish an edit by a single pointer after all replacement audio is ready.
 * Original audio and every completed revision remain available for undo. */
final class TrackEdit {
 static File marker(File root){return new File(root,"edit.active");}
 static File node(File dir){return PunchEdit.root(dir);}
 static List<File> children(File root)throws IOException{
  File mark=marker(root);if(!mark.exists())return null;
  try(DataInputStream in=new DataInputStream(new FileInputStream(mark))){String id=in.readUTF();int count=in.readInt();if(!id.matches("edit_[a-f0-9-]+")||count<0||count>2)throw new IOException("Révision de piste invalide");
   List<File> out=new ArrayList<>();for(int i=0;i<count;i++){File d=new File(new File(new File(root,".edits"),id),i==0?"a":"b");if(!d.isDirectory())throw new IOException("Révision manquante");out.add(d);}return out;}
 }
 static List<File> leaves(File root)throws IOException{List<File> out=new ArrayList<>();collect(root,out,0);return out;}
 private static void collect(File root,List<File> out,int depth)throws IOException{if(depth>32)throw new IOException("Trop de révisions imbriquées");List<File> c=children(root);if(c==null){out.add(root);return;}for(File x:c)collect(x,out,depth+1);}
 static File top(File folder){File d=node(folder);while(d.getParentFile()!=null&&d.getParentFile().getParentFile()!=null&&d.getParentFile().getParentFile().getName().equals(".edits"))d=d.getParentFile().getParentFile().getParentFile();return d;}
 static File stage(File root)throws IOException{File base=new File(root,".edits");if(!base.isDirectory()&&!base.mkdir())throw new IOException("Dossier édition");File d=new File(base,"edit_"+UUID.randomUUID());if(!d.mkdir())throw new IOException("Nouvelle édition");return d;}
 static File slot(File stage,int i)throws IOException{File d=new File(stage,i==0?"a":"b");if(!d.mkdir())throw new IOException("Segment");return d;}
 static void publish(File root,File stage,int count)throws IOException{
  if(marker(root).exists()||count<0||count>2)throw new IOException("Piste déjà modifiée");
  File tmp=new File(root,"edit.tmp");try(FileOutputStream file=new FileOutputStream(tmp);DataOutputStream out=new DataOutputStream(file)){out.writeUTF(stage.getName());out.writeInt(count);out.flush();file.getFD().sync();}
  if(!tmp.renameTo(marker(root))){tmp.delete();throw new IOException("Activation de l’édition impossible");}
 }
 static void remove(File source)throws IOException{File root=node(source.getParentFile());publish(root,stage(root),0);}
 static File latest(File root)throws IOException{File best=marker(root).exists()?root:null;List<File> c=children(root);if(c!=null)for(File d:c){File next=latest(d);if(next!=null&&(best==null||marker(next).lastModified()>=marker(best).lastModified()))best=next;}return best;}
 static boolean undoLatest(File project)throws IOException{File best=null;File[] roots=project.listFiles(File::isDirectory);if(roots!=null)for(File d:roots)if(!d.getName().startsWith(".")){File x=latest(d);if(x!=null&&(best==null||marker(x).lastModified()>=marker(best).lastModified()))best=x;}if(best==null)return false;if(!marker(best).delete())throw new IOException("Annulation impossible");return true;}
 static void copy(File src,File dst)throws IOException{try(InputStream in=new FileInputStream(src);OutputStream out=new FileOutputStream(dst)){byte[] b=new byte[65536];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}}
 static void slice(File src,File dst,long first,long count)throws IOException{
  VocalEngineer.Format f=VocalEngineer.format(src);if(first<0||count<=0||first+count>f.frames())throw new IOException("Coupe hors du clip");
  long bytes=count*f.align;try(RandomAccessFile in=new RandomAccessFile(src,"r");OutputStream out=new BufferedOutputStream(new FileOutputStream(dst),65536)){
   VocalEngineer.text(out,"RIFF");VocalEngineer.le(out,36+bytes+(bytes&1),4);VocalEngineer.text(out,"WAVEfmt ");VocalEngineer.le(out,16,4);VocalEngineer.le(out,1,2);VocalEngineer.le(out,f.ch,2);VocalEngineer.le(out,f.rate,4);VocalEngineer.le(out,f.rate*f.align,4);VocalEngineer.le(out,f.align,2);VocalEngineer.le(out,f.bits,2);VocalEngineer.text(out,"data");VocalEngineer.le(out,bytes,4);in.seek(f.offset+first*f.align);
   byte[] buf=new byte[65536];long left=bytes;while(left>0){int n=(int)Math.min(left,buf.length);in.readFully(buf,0,n);out.write(buf,0,n);left-=n;}if((bytes&1)!=0)out.write(0);
  }WavImport.validate(dst);
 }
 static void splitFile(File src,File a,File b,int deltaMs)throws IOException{VocalEngineer.Format f=VocalEngineer.format(src);long at=Math.round(deltaMs*f.rate/1000.0);if(at<=0||at>=f.frames())throw new IOException("Place le curseur à l’intérieur du clip");slice(src,a,0,at);slice(src,b,at,f.frames()-at);}
 static List<File> split(File source,File pcm,int cursor)throws IOException{
  File original=source.getParentFile(),root=node(original);int offset=ClipOffset.read(original),delta=cursor-offset;File st=stage(root),a=slot(st,0),b=slot(st,1);String name=source.getName();
  File left=new File(a,name),right=new File(b,name);splitFile(pcm,left,right,delta);
  if(name.equals("wet.wav")&&new File(original,"raw.wav").isFile())splitFile(new File(original,"raw.wav"),new File(a,"raw.wav"),new File(b,"raw.wav"),delta);
  ClipOffset.write(a,offset);ClipOffset.write(b,cursor);publish(root,st,2);return Arrays.asList(left,right);
 }
 static File process(File source,int mode)throws IOException{
  File original=source.getParentFile(),root=node(original),st=stage(root),d=slot(st,0),dst=new File(d,source.getName());
  VocalEngineer.render(source,dst,mode);
  if(source.getName().equals("wet.wav")&&new File(original,"raw.wav").isFile())copy(new File(original,"raw.wav"),new File(d,"raw.wav"));
  ClipOffset.write(d,ClipOffset.read(original));publish(root,st,1);return dst;
 }
}
