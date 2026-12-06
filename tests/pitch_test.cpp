#include "../app/src/main/cpp/pitch.hpp"
#include <cassert>
#include <cstdio>
int main(){
 for(float frequency:{82.41f,110.f,220.f,440.f,880.f}){
  vocal::Detector d;d.reset(48000);
  for(int i=0;i<24000;i++)d.push(.3f*std::sin(6.2831853f*frequency*i/48000));
  std::printf("Expected %.2f got %.2f confidence %.2f\n",frequency,d.last.frequency,d.last.confidence);
  assert(std::abs(d.last.frequency-frequency)/frequency<.025f);
 }
 assert(vocal::targetNote(69.25f,0,0)==69);
 assert(vocal::targetNote(61.1f,0,1)==62);
 assert(vocal::targetNote(63.1f,0,2)==63);
 vocal::Processor p;p.reset(48000);
 for(int i=0;i<48000;i++){
  float x=.25f*std::sin(6.2831853f*225*i/48000);
  assert(p.process(x,false,.65f,0,0,65)==x);
 }
 assert(p.target==57);
 for(int i=0;i<48000;i++){
  float x=.25f*std::sin(6.2831853f*225*i/48000);
  float y=p.process(x,true,.65f,0,0,65);
  assert(std::isfinite(y)&&std::abs(y)<=.251f);
 }
 // Steady corrected tone: estimate F0 from rising zero crossings over the last second.
 vocal::Processor q;q.reset(48000);
 int crossings=0;float prev=0;
 for(int i=0;i<96000;i++){
  float x=.25f*std::sin(6.2831853f*230*i/48000);
  float y=q.process(x,true,1.f,0,0,40);
  if(i>=48000 && prev<=0 && y>0)crossings++;
  prev=y;
 }
 std::printf("Corrected 230 Hz -> %d Hz (expected near Bb3 233 Hz)\n",crossings);
 assert(crossings>=230&&crossings<=236);
 vocal::Detector silence;silence.reset(48000);for(int i=0;i<10000;i++)silence.push(0);assert(silence.last.frequency==0);
}
