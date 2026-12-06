package com.autotunemobile.app;
import java.util.*;
public class VoiceCollectionTest{
 public static void main(String[] args){Set<String> names=new HashSet<>();Set<String> configs=new HashSet<>();for(int i=0;i<VoiceCollection.ARTIST.length;i++){PresetCode p=VoiceCollection.artist(i);if(!names.add(p.name)||!configs.add(p.values.toString())||p.values.size()!=16||!PresetCode.parse(p.encode()).values.equals(p.values))throw new AssertionError("Artist "+i);if(i<8){int[] old=VocalPresets.VALUES[i+3];if(p.values.get("amount")!=old[0]||p.values.get("retune_ms")!=old[1]||p.values.get("compression")!=old[6]||p.values.get("reverb")!=old[7]||p.values.get("delay")!=old[8])throw new AssertionError("Legacy preset changed");}}
 if(names.size()!=24||VoiceCollection.FX.length!=16||VoiceCollection.FX_NAMES.length!=16||VoiceCollection.FX_DESC.length!=16)throw new AssertionError("Count");for(int[] v:VoiceCollection.FX){if(v.length!=7)throw new AssertionError();for(int i=0;i<7;i++)if(v[i]<(i==3?-100:0)||v[i]>(i==6?1:100))throw new AssertionError("FX bounds");}
 System.out.println("24 artist codes and 16 FX presets validated");}
}
