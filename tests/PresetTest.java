package com.autotunemobile.app;
import java.util.Arrays;
import java.util.HashSet;
public class PresetTest {
 public static void main(String[] args) {
  if(VocalPresets.NAMES.length!=11||VocalPresets.VALUES.length!=11||VocalPresets.DUCK.length!=11||VocalPresets.WARMTH.length!=11)throw new AssertionError("all eleven presets required");
  HashSet<String> seen=new HashSet<>();
  for(int i=0;i<VocalPresets.NAMES.length;i++){
   int[] p=VocalPresets.VALUES[i];
   if(p.length!=10||!seen.add(Arrays.toString(p)))throw new AssertionError("bad/duplicate preset "+i);
   for(int k=0;k<10;k++){int min=k==9?-100:0,max=k==1?200:k==5?1:100;if(p[k]<min||p[k]>max)throw new AssertionError("range "+i+"/"+k);}
   if(i<3&&(p[6]!=0||p[7]!=0||p[8]!=0||p[9]!=0))throw new AssertionError("dry preset has FX");
   int d=VocalPresets.DUCK[i],w=VocalPresets.WARMTH[i];
   if(d<0||d>100||w<0||w>100||(i<3&&(d!=0||w!=0)))throw new AssertionError("extra FX range "+i);
   System.out.printf(java.util.Locale.ROOT,"%d %d %d %d %d %d %d %d %d %d %d %d%n",p[0],p[1],p[2],p[3],p[4],p[5],p[6],p[7],p[8],p[9],d,w);
  }
 }
}
