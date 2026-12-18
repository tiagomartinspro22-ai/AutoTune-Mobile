package com.autotunemobile.app;
import java.util.*;
import org.json.*;
/** Portable, bounded vocal settings. No paths, commands or destructive edits. */
final class MixPatch {
 static final Map<String,int[]> LIMITS=new LinkedHashMap<>();
 static {for(String k:new String[]{"amount","humanize","flex","vibrato","compression","reverb","delay","warmth","ducking","tracking","doubles","octave","grit","chop"})LIMITS.put(k,new int[]{0,100});
 LIMITS.put("retune_ms",new int[]{0,200});LIMITS.put("tone",new int[]{-100,100});LIMITS.put("formant_tenths",new int[]{-30,30});}
 static Map<String,Integer> parse(String json)throws JSONException{
  JSONObject o=new JSONObject(json);
  if(o.length()!=3||!o.has("schema")||!o.has("target")||!o.has("settings")||!"autotune.mixpatch.v1".equals(o.getString("schema"))||!"live_vocal".equals(o.getString("target")))throw new JSONException("Format mixpatch non reconnu");
  JSONObject s=o.getJSONObject("settings");if(s.length()==0||s.length()>LIMITS.size())throw new JSONException("Réglages vides ou trop nombreux");
  Map<String,Integer> m=new LinkedHashMap<>();
  for(Iterator<String> it=s.keys();it.hasNext();){String k=it.next();int[] bounds=LIMITS.get(k);Object v=s.get(k);
   if(bounds==null||!(v instanceof Number))throw new JSONException("Réglage interdit : "+k);
   double d=((Number)v).doubleValue();if(!Double.isFinite(d)||d!=Math.rint(d)||d<bounds[0]||d>bounds[1])throw new JSONException("Valeur hors limites : "+k);m.put(k,(int)d);
  }return m;
 }
 static String encode(Map<String,Integer> m)throws JSONException{return new JSONObject().put("schema","autotune.mixpatch.v1").put("target","live_vocal").put("settings",new JSONObject(m)).toString(2);}
}
