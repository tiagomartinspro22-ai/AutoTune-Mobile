package com.autotunemobile.app;
import java.io.*;
import java.nio.file.*;
public class PunchEditTest{
 static void wav(File f,int frames,int value)throws Exception{try(OutputStream o=new FileOutputStream(f)){long b=frames*3;VocalEngineer.text(o,"RIFF");VocalEngineer.le(o,36+b+(b&1),4);VocalEngineer.text(o,"WAVEfmt ");VocalEngineer.le(o,16,4);VocalEngineer.le(o,1,2);VocalEngineer.le(o,1,2);VocalEngineer.le(o,8000,4);VocalEngineer.le(o,24000,4);VocalEngineer.le(o,3,2);VocalEngineer.le(o,24,2);VocalEngineer.text(o,"data");VocalEngineer.le(o,b,4);for(int i=0;i<frames;i++)VocalEngineer.le(o,value,3);if((b&1)!=0)o.write(0);}}
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{File d=Files.createTempDirectory("punch").toFile(),a=new File(d,"old.wav"),b=new File(d,"new.wav"),c=new File(d,"out.wav");wav(a,80,2097152);wav(b,16,4194304);PunchEdit.merge(a,b,c,0,4,0,.5);VocalEngineer.Format f=VocalEngineer.format(c);check(f.frames()==80);try(InputStream in=VocalEngineer.audio(c,f)){for(int i=0;i<80;i++){double x=VocalEngineer.sample(in,24);check(Math.abs(x-(i>=32&&i<48?.5:.125))<.00001);}}check(a.length()>44);System.out.println("Punch preserves prefix/suffix and replaces only selected range");}
}
