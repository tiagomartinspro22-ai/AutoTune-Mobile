package com.autotunemobile.app;
import java.util.*;
/** Bounded, read-only USB descriptor inventory. Do not infer wire write codes from names. */
final class AudientDescriptors {
 static final class Entity {final int subtype,id,stringIndex;final byte[] raw;Entity(int t,int i,int s,byte[] r){subtype=t;id=i;stringIndex=s;raw=r;}}
 static List<Entity> entities(byte[] bytes){
  ArrayList<Entity> out=new ArrayList<>();boolean ac=false;
  if(bytes==null)return out;
  for(int p=0;p+2<=bytes.length;){int len=bytes[p]&255,type=bytes[p+1]&255;if(len<2||p+len>bytes.length)break;
   if(type==2||type==4)ac=false;
   if(type==4&&len>=9)ac=(bytes[p+2]&255)==0&&(bytes[p+3]&255)==0&&(bytes[p+5]&255)==1&&(bytes[p+6]&255)==1;
   if(ac&&type==0x24&&len>=5){int sub=bytes[p+2]&255,id=bytes[p+3]&255;if(sub!=1){int str=(sub==2||sub==3||sub==6||sub==9||sub==10||sub==11||sub==12)?bytes[p+len-1]&255:0;out.add(new Entity(sub,id,str,Arrays.copyOfRange(bytes,p,p+len)));}}
   p+=len;
  }return out;
 }
 static String interfaces(byte[] bytes){
  StringBuilder out=new StringBuilder();if(bytes==null)return "";
  boolean inInterface=false;
  for(int p=0;p+2<=bytes.length;){int len=bytes[p]&255,type=bytes[p+1]&255;if(len<2||p+len>bytes.length)break;
   if(type==2||type==4)inInterface=false;
   if(type==4&&len>=9){inInterface=true;out.append(String.format(Locale.ROOT,"Interface %d alt %d class %02x/%02x protocol %02x endpoints %d%n",bytes[p+2]&255,bytes[p+3]&255,bytes[p+5]&255,bytes[p+6]&255,bytes[p+7]&255,bytes[p+4]&255));}
   if(inInterface&&type==0x24&&len>=3)out.append(String.format(Locale.ROOT,"  Class descriptor subtype %02x raw %s%n",bytes[p+2]&255,hex(Arrays.copyOfRange(bytes,p,p+len))));
   if(inInterface&&type==5&&len>=7)out.append(String.format(Locale.ROOT,"  Endpoint %02x attributes %02x maxPacketRaw %d interval %d%n",bytes[p+2]&255,bytes[p+3]&255,(bytes[p+4]&255)|((bytes[p+5]&255)<<8),bytes[p+6]&255));
   p+=len;
  }return out.toString();
 }
 static String hex(byte[] b){StringBuilder s=new StringBuilder();if(b!=null)for(int i=0;i<Math.min(8192,b.length);i++)s.append(String.format(Locale.ROOT,"%02x",b[i]&255));return s.toString();}
}
