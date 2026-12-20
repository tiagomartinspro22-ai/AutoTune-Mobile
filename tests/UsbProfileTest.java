package com.autotunemobile.app;
public class UsbProfileTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
  check(UsbProfile.id22("AUDIENT iD22 USB")&&UsbProfile.id22("iD-22")&&!UsbProfile.id22("AudioBox GO"));
  int[] stereo={1,2},usb={8},both={2,8},unknown={};
  check(UsbProfile.eight(usb,usb)&&UsbProfile.eight(both,usb));
  check(!UsbProfile.eight(usb,stereo)&&!UsbProfile.eight(stereo,usb));
  check(UsbProfile.eight(unknown,unknown));
  check(UsbProfile.rate(unknown,unknown,48000)==48000);
  check(UsbProfile.rate(new int[]{44100,96000},new int[]{48000,96000},48000)==96000);
  check(UsbProfile.rate(new int[]{44100},new int[]{96000},44100)==0);
  check(UsbProfile.pair(3).equals("7 / 8"));
  System.out.println("USB profile OK: asymmetric routes, iD22 detection, common rates");
 }
}
