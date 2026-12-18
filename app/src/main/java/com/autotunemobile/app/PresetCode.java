package com.autotunemobile.app;
import java.util.*;
/** Strict data-only preset code; deliberately excludes project key, gain and hardware routing. */
final class PresetCode {
 static final Map<String,int[]> LIMITS=new LinkedHashMap<>();
 static {for(String k:new String[]{"amount","humanize","flex","vibrato","compression","reverb","delay","warmth","ducking","tracking"})LIMITS.put(k,new int[]{0,100});LIMITS.put("retune_ms",new int[]{0,200});LIMITS.put("tone",new int[]{-100,100});LIMITS.put("formant_tenths",new int[]{-30,30});LIMITS.put("classic",new int[]{0,1});LIMITS.put("transition_ms",new int[]{-1,200});LIMITS.put("tempo_sync",new int[]{0,1});}
 static final String[] POP={"doubles","octave","grit","chop"};
 static final Map<String,int[]> EXTENDED=new LinkedHashMap<>(LIMITS);
 static {for(String k:POP)EXTENDED.put(k,new int[]{0,100});}
 final String name;final Map<String,Integer> values;
 private PresetCode(String n,Map<String,Integer> v){name=n;values=Collections.unmodifiableMap(new LinkedHashMap<>(v));}
 static PresetCode parse(String text){
  if(text==null||text.length()>2048)throw new IllegalArgumentException("Code trop long");
  String[] p=text.trim().split("\\|",-1);
  if(p.length!=3||!(p[0].equals("AT1")||p[0].equals("AT2")))throw new IllegalArgumentException("Format attendu : AT1 ou AT2");
  Map<String,int[]> limits=p[0].equals("AT2")?EXTENDED:LIMITS;
  String name=p[1].trim();if(name.isEmpty()||name.length()>48||!name.matches("[\\p{L}\\p{N} ._()&+’'-]+"))throw new IllegalArgumentException("Nom de preset invalide");
  Map<String,Integer> v=new LinkedHashMap<>();
  for(String entry:p[2].split(";",-1)){String[] kv=entry.trim().split("=",-1);if(kv.length!=2)throw new IllegalArgumentException("Réglage invalide");String k=kv[0].trim(),s=kv[1].trim();int[] bounds=limits.get(k);if(bounds==null||v.containsKey(k)||!s.matches("-?[0-9]{1,3}"))throw new IllegalArgumentException("Réglage inconnu, dupliqué ou invalide : "+k);int n=Integer.parseInt(s);if(n<bounds[0]||n>bounds[1])throw new IllegalArgumentException("Hors limites : "+k);v.put(k,n);}
  if(v.size()!=limits.size())throw new IllegalArgumentException("Code incomplet : "+v.size()+"/"+limits.size()+" réglages");
  return new PresetCode(name,v);
 }
 String encode(){StringBuilder s=new StringBuilder(values.containsKey("doubles")?"AT2|":"AT1|").append(name).append('|');for(String k:(values.containsKey("doubles")?EXTENDED:LIMITS).keySet()){if(s.charAt(s.length()-1)!='|')s.append(';');s.append(k).append('=').append(values.get(k));}return s.toString();}
 static PresetCode from(String name,Map<String,Integer> values){StringBuilder s=new StringBuilder(values.containsKey("doubles")?"AT2|":"AT1|").append(name).append('|');for(Map.Entry<String,Integer> e:values.entrySet()){if(s.charAt(s.length()-1)!='|')s.append(';');s.append(e.getKey()).append('=').append(e.getValue());}return parse(s.toString());}
}
