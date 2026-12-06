package com.autotunemobile.app;
import java.io.*;
/** Strict RIFF PCM validation for external renders before publishing to project browser. */
final class WavImport {
 static long u32(RandomAccessFile r)throws IOException{return Integer.toUnsignedLong(Integer.reverseBytes(r.readInt()));}
 static int u16(RandomAccessFile r)throws IOException{return Short.toUnsignedInt(Short.reverseBytes(r.readShort()));}
 static void validate(File file)throws IOException{
  try(RandomAccessFile r=new RandomAccessFile(file,"r")){
   if(r.length()<44||r.readInt()!=0x52494646)throw new IOException("RIFF WAV attendu");
   long end=u32(r)+8;if(end>r.length()||end<44||r.readInt()!=0x57415645)throw new IOException("WAV incomplet");
   int align=0;boolean data=false;
   while(r.getFilePointer()+8<=end){
    int id=r.readInt();long len=u32(r),pos=r.getFilePointer(),next=pos+len+(len&1);
    if(next>end)throw new IOException("Chunk WAV incomplet");
    if(id==0x666d7420){
     if(len<16)throw new IOException("Format WAV invalide");
     int type=u16(r),ch=u16(r);long rate=u32(r),byteRate=u32(r);int a=u16(r),bits=u16(r);
     if(type!=1||ch<1||ch>2||rate<8000||rate>192000||(bits!=16&&bits!=24&&bits!=32)||a!=ch*bits/8||byteRate!=rate*a)throw new IOException("WAV PCM mono/stéréo 16/24/32 bits requis");
     align=a;
    }else if(id==0x64617461){
     if(align==0||len==0||len%align!=0)throw new IOException("Données WAV invalides");
     data=true;
    }
    r.seek(next);
   }
   if(!data)throw new IOException("Aucun audio PCM");
  }
 }
}
