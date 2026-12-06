package com.autotunemobile.app;
import java.io.*;import java.nio.file.*;
public class WavRecoveryTest {
 public static void main(String[] args)throws Exception{File d=Files.createTempDirectory("recover").toFile(),src=new File(d,"raw.wav"),dst=new File(d,"fixed.wav");try(OutputStream o=new FileOutputStream(src)){VocalEngineer.text(o,"RIFF");VocalEngineer.le(o,36,4);VocalEngineer.text(o,"WAVEfmt ");VocalEngineer.le(o,16,4);VocalEngineer.le(o,1,2);VocalEngineer.le(o,1,2);VocalEngineer.le(o,48000,4);VocalEngineer.le(o,144000,4);VocalEngineer.le(o,3,2);VocalEngineer.le(o,24,2);VocalEngineer.text(o,"data");VocalEngineer.le(o,0,4);for(int i=0;i<481;i++)VocalEngineer.le(o,i,3);}
 long before=src.length();if(!WavRecovery.candidate(src)||WavRecovery.repair(src,dst,1)!=481||VocalEngineer.format(dst).frames()!=481||src.length()!=before)throw new AssertionError();try(InputStream in=VocalEngineer.audio(dst,VocalEngineer.format(dst))){for(int i=0;i<481;i++)if(Math.abs(VocalEngineer.sample(in,24)-i/8388608.0)>1e-10)throw new AssertionError();}
 System.out.println("Interrupted WAV header recovered without modifying source");}
}
