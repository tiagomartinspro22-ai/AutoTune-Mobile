#pragma once
#include <algorithm>
#include <array>
#include <cmath>
#include "Effects/flanger.h"
#include "Effects/phaser.h"
#include "Filters/svf.h"
namespace daisyvoice {
struct Stereo{float l,r;};
class Rack {
 static constexpr int Bands=12;
 daisysp::Flanger fl{},fr{};
 daisysp::PhaserEngine pl{},pr{};
 std::array<daisysp::Svf,Bands> analysis{},carrier{};
 std::array<float,Bands> envelopes{};
 daisysp::Svf airL{},airR{},bodyL{},bodyR{};
 int rate=48000,counter=0;float phase=0,attack=0,release=0;
 static float blep(float p,float dt){if(p<dt){float t=p/dt;return t+t-t*t-1;}if(p>1-dt){float t=(p-1)/dt;return t*t+t+t+1;}return 0;}
 static void filter(daisysp::Svf& f,int rate,float hz,float res){f.Init(rate);f.SetDrive(0);f.SetRes(res);f.SetFreq(std::min(hz,rate*.30f));}
public:
 void reset(int sr){
  rate=sr;counter=0;phase=0;envelopes.fill(0);attack=1-std::exp(-1.f/(rate*.004f));release=1-std::exp(-1.f/(rate*.055f));
  fl.Init(rate);fr.Init(rate);fl.SetDelayMs(2.f);fr.SetDelayMs(3.f);fl.SetFeedback(.48f);fr.SetFeedback(.42f);fl.SetLfoDepth(.75f);fr.SetLfoDepth(.72f);
  pl.Init(rate);pr.Init(rate);pl.SetFreq(620.f);pr.SetFreq(890.f);pl.SetLfoDepth(.78f);pr.SetLfoDepth(.72f);pl.SetFeedback(.42f);pr.SetFeedback(.38f);
  for(int i=0;i<Bands;i++){float hz=130.f*std::pow(1.43f,float(i));filter(analysis[i],rate,hz,.68f);filter(carrier[i],rate,hz,.68f);}
  filter(airL,rate,3600,.22f);filter(airR,rate,3600,.22f);filter(bodyL,rate,240,.3f);filter(bodyR,rate,240,.3f);
 }
 Stereo tick(float left,float right,int mode,float speed){
  float input=(left+right)*.5f;
  if((counter++&127)==0){float hz=.08f+2.6f*speed;if(mode==17){fl.SetLfoFreq(hz);fr.SetLfoFreq(hz*1.17f);}if(mode==18){pl.SetLfoFreq(hz);pr.SetLfoFreq(hz*1.13f);}}
  switch(mode){
   case 17:return {fl.Process(left),fr.Process(right)};
   case 18:return {pl.Process(left),pr.Process(right)};
   case 19:{
    // Original filter-bank vocoder using DaisySP's 24 SVFs. Fixed saw carrier;
    // motion control sets carrier pitch, not a pitch-tracking claim.
    float dt=(75.f+165.f*speed)/rate;phase+=dt;if(phase>=1)phase-=1;
    float saw=2*phase-1-blep(phase,dt);float sum=0;
    for(int i=0;i<Bands;i++){analysis[i].Process(input);float a=std::abs(analysis[i].Band());envelopes[i]+=(a-envelopes[i])*(a>envelopes[i]?attack:release);carrier[i].Process(saw*.40f);sum+=carrier[i].Band()*envelopes[i];}
    float v=std::tanh(sum*2.7f);return {v,v};
   }
   case 20:{
    airL.Process(left);airR.Process(right);bodyL.Process(left);bodyR.Process(right);
    return {left+.32f*airL.High()-.12f*bodyL.Low(),right+.32f*airR.High()-.12f*bodyR.Low()};
   }
  }return {left,right};
 }
};
}
