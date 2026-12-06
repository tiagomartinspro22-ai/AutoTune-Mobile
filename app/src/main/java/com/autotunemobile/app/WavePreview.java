package com.autotunemobile.app;
/** Temporary waveform while finalized PCM is read. No audio mutation. */
final class WavePreview {
 static float[] splice(float[] original,float originalStart,float originalDuration,float[] captured,float capturedStart,float capturedDuration,float start,float duration){
  float[] result=new float[512];if(duration<=0)return result;
  for(int i=0;i<result.length;i++){float time=start+(i+.5f)*duration/result.length;
   if(time>=capturedStart&&time<capturedStart+capturedDuration)result[i]=sample(captured,time,capturedStart,capturedDuration);
   else result[i]=sample(original,time,originalStart,originalDuration);
  }return result;
 }
 private static float sample(float[] p,float time,float start,float duration){if(p.length==0||duration<=0||time<start||time>=start+duration)return 0;return p[Math.min(p.length-1,Math.max(0,(int)((time-start)/duration*p.length)))];}
}
