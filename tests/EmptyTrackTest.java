package com.autotunemobile.app;
import java.io.*;import java.nio.file.*;
public class EmptyTrackTest {
 public static void main(String[] args)throws Exception{File project=Files.createTempDirectory("empty").toFile();File a=EmptyTrack.create(project),b=EmptyTrack.create(project);if(a.equals(b)||!EmptyTrack.is(a)||!EmptyTrack.visible(a.getParentFile())||EmptyTrack.audio(a))throw new AssertionError();File wet=new File(a.getParentFile(),"wet.wav");try(FileOutputStream out=new FileOutputStream(wet)){out.write(new byte[64]);}if(EmptyTrack.visible(a.getParentFile())||!EmptyTrack.audio(wet)||!EmptyTrack.visible(b.getParentFile()))throw new AssertionError();System.out.println("Empty track persistence and audio filtering OK");}
}
