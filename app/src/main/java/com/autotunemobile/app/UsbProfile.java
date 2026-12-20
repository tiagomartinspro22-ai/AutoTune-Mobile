package com.autotunemobile.app;
import java.util.Locale;

final class UsbProfile {
 static final int[] RATES={48000,44100,88200,96000};
 static String pair(int id){return (2*id+1)+" / "+(2*id+2);}
 static boolean id22(CharSequence name){
  return name!=null&&name.toString().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","").contains("id22");
 }
 static boolean contains(int[] list,int n){
  if(list!=null)for(int item:list)if(item==n)return true;
  return false;
 }
 static boolean support(int[] list,int value){return list==null||list.length==0||contains(list,value);}
 static boolean eight(int[] in,int[] out){return support(in,8)&&support(out,8);}
 static boolean common(int[] in,int[] out,int rate){return contains(RATES,rate)&&support(in,rate)&&support(out,rate);}
 static int rate(int[] in,int[] out,int preferred){
  if(common(in,out,preferred))return preferred;
  for(int r:RATES)if(common(in,out,r))return r;
  return 0;
 }
 static int maximum(int[] counts){
  int max=0;if(counts!=null)for(int n:counts)max=Math.max(n,max);return max;
 }
}
