#pragma once
#include <array>
#include <algorithm>
#include <cmath>

namespace vocal {
inline float midi(float hz){return 69.f+12.f*std::log2(hz/440.f);}
inline float hz(float m){return 440.f*std::exp2((m-69.f)/12.f);}
inline int targetNote(float m,int key,int mode){
 int base=static_cast<int>(std::round(m)), best=base;
 float dist=100.f;
 const int mask=mode==1?0xAB5:mode==2?0x5AD:0xFFF;
 for(int k=base-3;k<=base+3;k++){
  int pc=((k-key)%12+12)%12;
  if((mask&(1<<pc)) && std::abs(m-k)<dist){best=k;dist=std::abs(m-k);}
 }
 return best;
}
struct Reading{float frequency=0, confidence=0;};
class Detector {
 std::array<float,640> history{};
 std::array<float,640> frame{};
 std::array<float,300> diff{};
 int pos=0,filled=0,decim=4,count=0,hopCount=0,window=240,maxLag=200,minLag=10,hop=120;
 float sum=0,rate=12000;
public:
 Reading last;
 void reset(int sampleRate){
  *this=Detector{};
  decim=std::max(1,sampleRate/12000);
  rate=float(sampleRate)/decim;
  window=std::clamp(int(rate*.020f),100,300);
  maxLag=std::clamp(int(rate/65.f),40,280);
  minLag=std::max(2,int(rate/1100.f));hop=std::max(1,int(rate*.010f));
 }
 bool push(float x){
  sum+=x;
  if(++count<decim)return false;
  history[pos]=sum/decim;pos=(pos+1)%history.size();sum=0;count=0;
  filled=std::min(filled+1,int(history.size()));
  if(++hopCount<hop || filled<window+maxLag+2)return false;
  hopCount=0;
  int n=window+maxLag+2, start=(pos+int(history.size())-n)%int(history.size());
  float power=0;
  for(int i=0;i<n;i++){frame[i]=history[(start+i)%history.size()];power+=frame[i]*frame[i];}
  last={};
  if(power/n<0.000004f)return true;
  float cumulative=0;diff[0]=1;
  for(int lag=1;lag<=maxLag;lag++){
   float d=0;
   for(int j=0;j<window;j++){float v=frame[j]-frame[j+lag];d+=v*v;}
   cumulative+=d;diff[lag]=cumulative>1e-12f?d*lag/cumulative:1.f;
  }
  int best=-1;
  for(int k=minLag;k<maxLag;k++)if(diff[k]<.15f){
   while(k+1<=maxLag && diff[k+1]<diff[k])++k;
   best=k;break;
  }
  if(best<0)return true;
  float shift=0;
  if(best>0 && best<maxLag){
   float a=diff[best-1],b=diff[best],c=diff[best+1],den=a-2*b+c;
   if(std::abs(den)>1e-8f)shift=std::clamp(.5f*(a-c)/den,-.5f,.5f);
  }
  last={rate/(best+shift),1-diff[best]};return true;
 }
};
// Period-aligned dual read heads: separated by one estimated input pitch period.
// This is an experimental time-domain shifter, not a fully validated PSOLA engine.
// Correction strength scales pitch distance, never a permanent dry/wet blend.
class Processor {
 Detector detector;
 std::array<float,8192> delay{};
 int index=0,rate=48000,hold=-1;
 float phase=.25f,ratio=1,goal=1,wet=0,wetGoal=0;
 float period=218.f,periodGoal=218.f,centerMidi=0.f;
 bool voiced=false;
 float tap(float d) const{
  float p=float(index)-d;
  while(p<0)p+=delay.size();
  int i=int(p);float f=p-i;
  return delay[i]*(1-f)+delay[(i+1)%delay.size()]*f;
 }
public:
 Reading reading;
 int target=-1;
 float cents=0;
 void reset(int sr){*this=Processor{};rate=sr;period=periodGoal=sr/220.f;detector.reset(sr);}
 float process(float x,bool enabled,float strength,int key,int mode,float speedMs){
  if(detector.push(x)){
   reading=detector.last;
   if(reading.frequency>=65 && reading.frequency<=1100 && reading.confidence>.8f){
    float m=midi(reading.frequency);
    if(!voiced || std::abs(centerMidi-m)>2.f)centerMidi=m;
    else centerMidi+=.14f*(m-centerMidi);
    periodGoal=std::clamp(rate/reading.frequency,32.f,1600.f);
    int next=targetNote(centerMidi,key,mode);
    if(hold>=0 && targetNote(float(hold),key,mode)==hold && std::abs(centerMidi-hold)<.62f)next=hold;
    hold=next;target=next;cents=(next-m)*100;
    float distance=(next-centerMidi)*100;
    float correction=std::copysign(std::max(0.f,std::abs(distance)-8.f),distance)*strength;
    goal=std::exp2(std::clamp(correction,-150.f,150.f)/1200.f);
    // Keep a single wet signal on voiced passages, even for near-zero correction.
    wetGoal=enabled && strength>0?1.f:0.f;
    if(!voiced && wet<.01f){period=periodGoal;phase=.25f;ratio=1.f;}
    voiced=true;
   }else{target=-1;hold=-1;cents=0;goal=1;wetGoal=0;voiced=false;}
  }
  if(!enabled || strength<=0){wetGoal=0;goal=1;}
  ratio+=(goal-ratio)/(std::max(10.f,speedMs)*.001f*rate);
  period+=(periodGoal-period)/(rate*.012f);
  wet+=(wetGoal-wet)/(rate*.004f);
  if(wet<.001f && wetGoal==0)wet=0;
  if(wet>.999f && wetGoal==1)wet=1;
  delay[index]=x;
  float y=x;
  if(wet>0){
   float p2=phase+.5f;if(p2>=1)p2-=1;
   // Complementary Hann windows; read heads are separated by exactly one period.
   float w=.5f-.5f*std::cos(6.28318530718f*phase);
   float shifted=w*tap(2+phase*2*period)+(1-w)*tap(2+p2*2*period);
   phase+=(1-ratio)/(2*period);
   if(phase<0)phase+=1;if(phase>=1)phase-=1;
   y=wet==1?shifted:x+(shifted-x)*wet;
  }
  index=(index+1)%delay.size();
  return y;
 }
};
}
