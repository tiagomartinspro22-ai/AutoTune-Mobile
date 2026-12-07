package com.autotunemobile.app;
/** Limited readback protocol adapted from BiD (MIT), iD22 profile unverified on hardware.
 * No routing, gain, firmware, or clock writes. Never claim an audio interface. */
final class AudientProtocol {
 static final int VID=0x2708,PID=0x0001,GET=0xa1,SET=0x21,REQUEST=1,MONITOR=0x36;
 static final int DIM=0x0500,MUTE=0x0400,VOLUME=0x1200,PHONES=0x0203;
 static boolean matches(int vid,int pid){return vid==VID&&pid==PID;}
 static boolean spare(int id,int clazz,int alt){return id>0&&alt==0&&(clazz==0xfe||clazz==0xff);}
 static int index(int entity,int iface){if(iface<=0||iface>255)throw new IllegalArgumentException("Interface non audio requise");return (entity<<8)|iface;}
 static int bool(byte[] b,int length){return length==1&&b.length>=1&&(b[0]==0||b[0]==1)?b[0]:-1;}
 static int signed16(byte[] b){return (short)((b[0]&255)|((b[1]&255)<<8));}
 static boolean audioControl(int id,int clazz,int subclass,int alt){return id==0&&clazz==1&&subclass==1&&alt==0;}
 static int readIndex(int entity,int iface){if(iface<0||iface>255)throw new IllegalArgumentException("Interface invalide");return (entity<<8)|iface;}
 static long u32(byte[] b){return (b[0]&255L)|((b[1]&255L)<<8)|((b[2]&255L)<<16)|((b[3]&255L)<<24);}
 static boolean attenuationOnly(int selector,int value){return (selector==DIM||selector==MUTE)&&value==1;}
 // Only the two hardware-verified switches, with a freshly read boolean state.
 static int toggleTarget(int selector,int before){return (selector==DIM||selector==MUTE)&&(before==0||before==1)?1-before:-1;}
}
