#include "../app/src/main/cpp/pcm_host.h"
#include <cassert>
#include <cmath>
#include <cstdio>
int main(){
 assert(at_api_version()==1);assert(!at_create(8000));
 void* p=at_create(48000);assert(p);assert(at_latency(p)>0);
 ATParams a{};a.version=1;a.amount=1;a.scale=1;a.key=0;
 float in[128]{},out[256]{};ATTelemetry t{};
 for(int i=0;i<128;i++)in[i]=.15f*std::sin(i*.1f);
 assert(at_process(p,in,out,128,&a,&t)==0);
 for(int i=0;i<128;i++)assert(out[2*i]==in[i]&&out[2*i+1]==in[i]);
 assert(at_process(p,in,out,8193,&a,&t)==-1);
 a.enabled=1;int crossing=0,sample=0;float last=0;
 for(int b=0;b<750;b++){
  for(float& x:in)x=.25f*std::sin(6.283185307179586*229*sample++/48000);
  assert(at_process(p,in,out,128,&a,&t)==0);
  for(int i=0;i<128;i++){float y=out[2*i];assert(std::isfinite(y));if(b>=375&&last<=0&&y>0)crossing++;last=y;}
 }
 printf("Actual PCM host waveform: %d Hz crossings, target 220 Hz\n",crossing);
 assert(std::abs(crossing-220)<=5);assert(std::abs(t.target_midi-57)<.1f);
 at_destroy(p);
}
