package com.autotunemobile.app;
public class AudientProtocolTest{
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){check(AudientProtocol.matches(0x2708,1));check(!AudientProtocol.matches(0x2708,0xd));check(!AudientProtocol.spare(0,0xfe,0));check(!AudientProtocol.spare(1,1,0));check(!AudientProtocol.spare(2,0xff,1));check(AudientProtocol.spare(3,0xfe,0));check(AudientProtocol.index(0x36,3)==0x3603);check(AudientProtocol.bool(new byte[]{1},1)==1);check(AudientProtocol.bool(new byte[]{2},1)==-1);check(AudientProtocol.bool(new byte[]{0},-1)==-1);check(AudientProtocol.attenuationOnly(AudientProtocol.DIM,1));check(AudientProtocol.attenuationOnly(AudientProtocol.MUTE,1));check(!AudientProtocol.attenuationOnly(AudientProtocol.MUTE,0));check(!AudientProtocol.attenuationOnly(AudientProtocol.VOLUME,1));System.out.println("iD22 identity, spare-interface gate and attenuation-only write gate passed");}
}
