package com.autotunemobile.app;
import java.io.*;
import java.nio.file.*;
public class VocalEngineerTest {
 public static void main(String[] args)throws Exception{
  File dir=Files.createTempDirectory("vocal-engineer").toFile(),src=new File(dir,"input.wav"),clean=new File(dir,"clean.wav"),mix=new File(dir,"mix.wav");
  try{
   int rate=48000,n=rate*2;
   try(OutputStream o=new BufferedOutputStream(new FileOutputStream(src))){
    VocalEngineer.text(o,"RIFF");VocalEngineer.le(o,36+2*n,4);VocalEngineer.text(o,"WAVEfmt ");VocalEngineer.le(o,16,4);VocalEngineer.le(o,1,2);VocalEngineer.le(o,1,2);VocalEngineer.le(o,rate,4);VocalEngineer.le(o,rate*2,4);VocalEngineer.le(o,2,2);VocalEngineer.le(o,16,2);VocalEngineer.text(o,"data");VocalEngineer.le(o,n*2,4);
    for(int i=0;i<n;i++)VocalEngineer.le(o,Math.round(32767*(i<rate/2?.002:.22)*Math.sin(i*2*Math.PI*220/rate)),2);
   }
   byte[] original=Files.readAllBytes(src.toPath());
   VocalEngineer.Report a=VocalEngineer.render(src,clean,VocalEngineer.CLEAN),b=VocalEngineer.render(src,mix,VocalEngineer.MIX);
   if(a.frames!=n||b.frames!=n||b.peak>.85||b.peak<.25||a.rms<=0)throw new AssertionError("Invalid rendered signal");
   if(!java.util.Arrays.equals(original,Files.readAllBytes(src.toPath())))throw new AssertionError("Original changed");
   boolean refused=false;try{VocalEngineer.render(src,mix,VocalEngineer.MIX);}catch(IOException e){refused=true;}if(!refused)throw new AssertionError("overwrite accepted");
   System.out.println("Clean: "+a.summary()+" | Mix: "+b.summary());
  }finally{for(File f:new File[]{src,clean,mix})f.delete();dir.delete();}
 }
}
