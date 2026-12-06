package com.autotunemobile.app;
import java.io.*;
public class WavImportTest {
 public static void main(String[] args)throws Exception{
  File f=File.createTempFile("wavtest",".wav");
  try{
   byte[] b={82,73,70,70,42,0,0,0,87,65,86,69,102,109,116,32,16,0,0,0,1,0,1,0,(byte)128,(byte)187,0,0,(byte)128,50,2,0,3,0,24,0,100,97,116,97,6,0,0,0,0,0,0,0,0,0};
   try(FileOutputStream s=new FileOutputStream(f)){s.write(b);}
   WavImport.validate(f);
   try(RandomAccessFile r=new RandomAccessFile(f,"rw")){r.setLength(45);}
   boolean bad=false;try{WavImport.validate(f);}catch(IOException e){bad=true;}if(!bad)throw new AssertionError("truncated WAV accepted");
  }finally{f.delete();}
 }
}
