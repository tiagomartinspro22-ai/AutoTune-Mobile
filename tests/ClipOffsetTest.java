package com.autotunemobile.app;
import java.io.*;
import java.nio.file.*;
public class ClipOffsetTest{
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
 File dir=Files.createTempDirectory("clip-offset").toFile();
 check(ClipOffset.read(dir)==0);ClipOffset.write(dir,12345);check(ClipOffset.read(dir)==12345);
 check(ClipOffset.localSeek(15000,10000)==5000);check(ClipOffset.delay(5000,10000)==5000);
 check(ClipOffset.localSeek(5000,10000)==0);check(!ClipOffset.expired(9000,10000,5000));check(ClipOffset.expired(15000,10000,5000));check(ClipOffset.clamp(-2)==0);
 new File(dir,"position.ms").delete();dir.delete();System.out.println("Clip offset persistence and seek math OK");
 }
}
