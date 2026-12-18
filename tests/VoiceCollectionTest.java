package com.autotunemobile.app;
import java.util.*;
public class VoiceCollectionTest{
 public static void main(String[] args){Set<String> names=new HashSet<>();Set<String> configs=new HashSet<>();for(int i=0;i<VoiceCollection.ARTIST.length;i++){PresetCode p=VoiceCollection.artist(i);if(!names.add(p.name)||!configs.add(p.values.toString())||p.values.size()!=(i<24?16:20)||!PresetCode.parse(p.encode()).values.equals(p.values))throw new AssertionError("Artist "+i);if(i<8){int[] old=VocalPresets.VALUES[i+3];if(p.values.get("amount")!=old[0]||p.values.get("retune_ms")!=old[1]||p.values.get("compression")!=old[6]||p.values.get("reverb")!=old[7]||p.values.get("delay")!=old[8])throw new AssertionError("Legacy preset changed");}}
 if(names.size()!=28||VoiceCollection.FX.length!=20||VoiceCollection.FX_NAMES.length!=20||VoiceCollection.FX_DESC.length!=20)throw new AssertionError("Count");for(int[] v:VoiceCollection.FX){if(v.length!=7)throw new AssertionError();for(int i=0;i<7;i++)if(v[i]<(i==3?-100:0)||v[i]>(i==6?1:100))throw new AssertionError("FX bounds");}
 for(int i=24;i<28;i++){
  PresetCode p=VoiceCollection.artist(i);
  if(!p.encode().startsWith("AT2|")||p.values.get("formant_tenths")<=0||p.values.get("tempo_sync")!=1)throw new AssertionError();
  for(int j=0;j<4;j++)if(p.values.get(PresetCode.POP[j])!=VoiceCollection.POP[i-24][j])throw new AssertionError();
  try{PresetCode.parse(p.encode().replace("AT2|","AT1|"));throw new AssertionError();}catch(IllegalArgumentException expected){}
 }
 System.out.println("28 artist codes and 20 FX presets validated");}
}
