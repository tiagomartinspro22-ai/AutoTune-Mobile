package com.autotunemobile.app;
public class KeyEstimatorTest {
 public static void main(String[] args){
  KeyEstimator silent=new KeyEstimator(48000);
  for(int i=0;i<48000;i++)silent.push(0);
  if(silent.result().usable())throw new AssertionError("silence is not a key");
  KeyEstimator e=new KeyEstimator(48000);
  int[] progression={60,64,67,60,65,69,67,71,74,60,64,67};
  for(int i=0;i<48000*12;i++){
   int block=(i/48000)%12,base=progression[block];double hz=440*Math.pow(2,(base-69)/12.0);
   e.push((float)(.25*Math.sin(2*Math.PI*hz*i/48000)));
  }
  KeyEstimator.Result r=e.result();
  System.out.println("Synthetic C-major melody: "+r.name()+"; alternate "+r.alternate()+" score "+r.score);
  if(r.windows<12||r.score<.4)throw new AssertionError("no tonal evidence");
  if(r.key!=0&&r.alternateKey!=0&&r.key!=7&&r.alternateKey!=7)throw new AssertionError("unexpected key candidates");
 }
}
