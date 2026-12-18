package com.autotunemobile.app;
import java.util.*;
/** Creative chains. Artist names identify inspirations, not endorsements or measured studio presets. */
final class VoiceCollection {
 static final String[] FX_NAMES={"Sans FX","Voix nette","Voix radio","Studio chaud","Rap percutant","Sombre intime","Pop brillante","Ambiance douce","Grande salle","Écho mélodique","Écho spatial","Saturé doux","Voix lointaine","Atmosphère nocturne","Reverb courte","Delay discret","Hyperpop proche","Hyperpop large","Hyperpop cristal","Hyperpop glitch"};
 // compression, reverb, delay, tone, warmth, ducking, tempo-sync
 static final int[][] FX={
 {0,0,0,0,0,0,0},{42,8,0,8,5,45,0},{58,7,5,24,12,45,0},{46,12,8,-12,28,40,0},
 {68,10,7,12,23,50,0},{48,18,8,-34,22,55,0},{52,23,14,30,12,45,0},{38,34,16,0,9,55,0},
 {37,72,14,-5,9,60,0},{42,22,42,5,12,58,1},{46,48,66,-10,15,65,1},{52,10,8,-10,65,40,0},
 {35,75,38,-30,10,20,0},{48,55,40,-32,25,60,1},{38,18,0,0,8,45,0},{40,8,22,0,8,55,0},
 {59,16,13,16,18,57,1},{66,34,29,25,26,63,1},{51,48,31,20,9,65,1},{65,17,27,17,25,48,1}
 };
 static final String[] FX_DESC={"Correction seule","Clarté et présence","Dynamique et présence","Couleur chaleureuse","Compression et présence","Grave et proche","Lumineuse et ouverte","Espace léger","Réverb longue","Delay au tempo","Espace et répétitions","Harmoniques prononcées","Effet distant","Ambiance sombre","Petit espace","Écho léger","Double et grain léger","Octave et stéréo","Aigus aériens","Découpe au tempo"};
 static final String[] ARTIST={"PNL","Jul","Damso","Ninho","SCH","Travis Scott","The Weeknd","YUZMV","Booba","Gazo","Hamza","Tiakola","SDM","Nekfeu","Dinos","Luidji","Naps","Soolking","Lomepal","Freeze Corleone","Future","Don Toliver","Post Malone","T-Pain","55ASKY · Couplet","55ASKY · Refrain","Hyperpop · Cristal","Hyperpop · Glitch"};
 static final String[] STYLE={"Aérien mélodique","Brillant chanté","Grave et intime","Mélodique précis","Sombre cinématique","Écho large","Pop nocturne","Mélancolique","Grave mélodique","Rap sombre","Trap aérienne","Mélodie lumineuse","Rap proche","Naturel précis","Intime mélodique","Soul douce","Pop urbaine","Mélodie solaire","Pop intime","Rap sec sombre","Trap chantée","Mélodie spatiale","Pop mélodique","Correction marquée","Proche et nerveux","Large et saturé","Octave aérienne","Découpe rythmique"};
 // Stereo double, octave, edge, chop. Both the artist chains and FX-only cards use these.
 static final int[][] POP={{30,9,31,0},{76,39,66,0},{57,72,16,0},{43,25,69,76}};
 static final int POP_START=24,POP_FX=16;
 static final int[] FORMANTS={11,19,24,8};
 // amount, retune, humanize, flex, vibrato, classic, compression, reverb, delay, tone, warmth, duck, tracking
 static final int[][] NEW={
 {96,14,18,5,55,0,65,23,18,-22,30,55,65},
 {92,20,20,8,65,0,70,12,8,-25,24,50,60},
 {100,6,6,0,32,1,55,53,43,-5,18,58,65},
 {100,8,8,2,45,0,53,30,24,18,14,54,60},
 {92,24,24,10,80,0,68,12,7,-17,24,50,60},
 {82,38,38,15,90,0,50,10,5,5,12,55,55},
 {94,17,25,7,75,0,55,24,15,-18,20,55,60},
 {90,23,30,10,85,0,43,32,20,-8,18,50,60},
 {100,7,8,0,35,0,58,24,20,30,14,50,60},
 {98,12,15,4,62,0,52,30,22,23,16,50,60},
 {88,30,35,12,90,0,45,18,12,4,16,45,55},
 {76,44,40,18,85,0,62,8,5,-25,20,60,55},
 {100,3,4,0,18,1,63,38,32,-8,20,55,65},
 {100,6,8,0,32,0,53,58,48,8,16,60,65},
 {94,17,23,5,78,0,50,32,22,6,22,50,60},
 {100,0,0,0,0,1,57,20,16,12,12,45,65},
 {99,8,12,4,43,0,59,16,13,16,18,57,66},
 {100,2,2,0,17,0,66,34,29,25,26,63,73},
 {100,5,7,0,35,0,51,48,31,20,9,65,64},
 {100,0,0,0,5,1,65,17,27,17,25,48,75}
 };
 static PresetCode artist(int i){
  if(i<0||i>=ARTIST.length)throw new IllegalArgumentException("Artiste");
  int[] a;int warm,duck,tracking;
  if(i<8){a=VocalPresets.VALUES[i+3];warm=VocalPresets.WARMTH[i+3];duck=VocalPresets.DUCK[i+3];tracking=50;}
  else{a=NEW[i-8];warm=a[10];duck=a[11];tracking=a[12];}
  Map<String,Integer> v=new LinkedHashMap<>();
  v.put("amount",a[0]);v.put("retune_ms",a[1]);v.put("humanize",a[2]);v.put("flex",a[3]);v.put("vibrato",a[4]);v.put("classic",a[5]);v.put("compression",a[6]);v.put("reverb",a[7]);v.put("delay",a[8]);v.put("tone",a[9]);v.put("warmth",warm);v.put("ducking",duck);v.put("tracking",tracking);v.put("formant_tenths",0);v.put("transition_ms",-1);v.put("tempo_sync",0);
  if(i>=POP_START){
   int pos=i-POP_START;
   v.put("formant_tenths",FORMANTS[pos]);v.put("tempo_sync",1);
   for(int j=0;j<4;j++)v.put(PresetCode.POP[j],POP[pos][j]);
  }
  return PresetCode.from(ARTIST[i].replace(" · "," - ")+" - "+STYLE[i],v);
 }
}
