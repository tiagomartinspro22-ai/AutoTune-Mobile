package com.autotunemobile.app;
import java.io.*;
/** Recover only our recorder's canonical PCM24 layout, to a NEW file. */
final class WavRecovery {
 static boolean valid(File f){try{VocalEngineer.format(f);return true;}catch(IOException ex){return false;}}
 static boolean candidate(File f){return f.isFile()&&f.length()>44&&(!valid(f)||hasTrailingPcm(f));}
 static boolean hasTrailingPcm(File f){try(RandomAccessFile r=new RandomAccessFile(f,"r")){if(r.length()<44)return false;r.seek(40);long bytes=WavImport.u32(r);return r.length()>44+bytes+(bytes&1);}catch(IOException ex){return false;}}
 static long repair(File src,File dst,int expectedChannels)throws IOException{
  if(dst.exists()||src.getCanonicalFile().equals(dst.getCanonicalFile()))throw new IOException("Destination existante");
  boolean ok=false;
  try(RandomAccessFile in=new RandomAccessFile(src,"r")){
   if(in.length()<47||in.readInt()!=0x52494646)throw new IOException("Enregistrement RIFF attendu");in.skipBytes(4);
   if(in.readInt()!=0x57415645||in.readInt()!=0x666d7420||WavImport.u32(in)!=16||WavImport.u16(in)!=1)throw new IOException("Format natif non reconnu");
   int ch=WavImport.u16(in);long rate=WavImport.u32(in),byteRate=WavImport.u32(in);int align=WavImport.u16(in),bits=WavImport.u16(in);
   if(ch!=expectedChannels||rate<8000||rate>192000||bits!=24||align!=ch*3||byteRate!=rate*align||in.readInt()!=0x64617461)throw new IOException("Format PCM24 non reconnu");
   long declared=WavImport.u32(in),available=in.length()-44,bytes=available-available%align;
   if(declared>0&&available==declared+(declared&1)&&declared%align==0)bytes=declared;
   if(bytes<=0||bytes>512L*1024*1024)throw new IOException("Aucun PCM récupérable ou prise trop grande");
   try(OutputStream out=new BufferedOutputStream(new FileOutputStream(dst),65536)){
    VocalEngineer.text(out,"RIFF");VocalEngineer.le(out,36+bytes+(bytes&1),4);VocalEngineer.text(out,"WAVEfmt ");VocalEngineer.le(out,16,4);VocalEngineer.le(out,1,2);VocalEngineer.le(out,ch,2);VocalEngineer.le(out,rate,4);VocalEngineer.le(out,byteRate,4);VocalEngineer.le(out,align,2);VocalEngineer.le(out,24,2);VocalEngineer.text(out,"data");VocalEngineer.le(out,bytes,4);
    byte[] buf=new byte[65536];long left=bytes;while(left>0){int n=(int)Math.min(left,buf.length);in.readFully(buf,0,n);out.write(buf,0,n);left-=n;}if((bytes&1)!=0)out.write(0);
   }WavImport.validate(dst);ok=true;return bytes/align;
  }finally{if(!ok)dst.delete();}
 }
}
