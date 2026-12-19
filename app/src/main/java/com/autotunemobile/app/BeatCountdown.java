package com.autotunemobile.app;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** Visual count, scheduled against a single clock so a late frame never extends the bar. */
final class BeatCountdown {
 interface Listener{void beat(int remaining);}
 private final Handler h=new Handler(Looper.getMainLooper());
 private int token;
 void cancel(){token++;h.removeCallbacksAndMessages(null);}
 void start(double bpm,float speed,Listener display,Runnable done){
  cancel();
  int ticket=token;
  long now=SystemClock.uptimeMillis();
  for(int i=0;i<=4;i++){
   final int left=4-i;
   h.postAtTime(()->{
    if(ticket!=token)return;
    if(left==0)done.run();else display.beat(left);
   },now+PracticePlan.beatTime(bpm,speed,i));
  }
 }
}
