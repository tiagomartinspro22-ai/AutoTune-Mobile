package com.autotunemobile.app;
public class AudientDescriptorsTest{
 public static void main(String[] args){byte[] b={9,4,0,0,0,1,1,32,0,5,0x24,1,0,0,6,0x24,9,0x14,0,5,9,4,1,0,0,1,2,32,0,6,0x24,9,0x36,0,4,0,0};var e=AudientDescriptors.entities(b);if(e.size()!=1||e.get(0).id!=0x14||e.get(0).stringIndex!=5||!AudientDescriptors.hex(e.get(0).raw).equals("062409140005"))throw new AssertionError();
  byte[] malformed={9,4,0,0,0,1,1,32,0,2,4,6,0x24,9,0x14,0,5};
  if(!AudientDescriptors.entities(malformed).isEmpty())throw new AssertionError("stale interface context");
  byte[] config={9,4,0,0,0,1,1,32,0,9,2,9,0,0,1,0,(byte)128,50,6,0x24,9,0x14,0,5};
  if(!AudientDescriptors.entities(config).isEmpty())throw new AssertionError("stale configuration context");
 }
}
