#pragma once
#include <array>
#include <algorithm>
#include <cmath>
#include <cstddef>
namespace vocalfx {
struct Params {float comp=0,space=0,echo=0,tone=0;};
struct Stereo{float l,r;};
class Rack {
 static constexpr int N=131072;
 std::array<float,N> delay{};
 std::array<float,8192> roomL{},roomR{};
 int pos=0,lp=0,rp=0,rate=48000;
 float env=0,low=0,high=0,prev=0;
 float attack=.005f,release=.0002f,loCoef=.02f,hiCoef=.4f;
 Params sm{};
public:
 void reset(int sr){rate=sr;delay.fill(0);roomL.fill(0);roomR.fill(0);pos=lp=rp=0;env=low=high=prev=0;sm={};attack=1-std::exp(-1.f/(sr*.006f));release=1-std::exp(-1.f/(sr*.09f));loCoef=1-std::exp(-6.2831853f*95/sr);hiCoef=1-std::exp(-6.2831853f*4200/sr);}
 Stereo process(float x,Params p){
  if(!std::isfinite(x))x=0;
  auto smooth=[](float& a,float b){a+=.002f*(b-a);if(std::abs(a-b)<.00001f)a=b;};
  smooth(sm.comp,p.comp);smooth(sm.space,p.space);smooth(sm.echo,p.echo);smooth(sm.tone,p.tone);
  // EQ: optional low cut and presence shelf. Neutral is exact bypass.
  low+=loCoef*(x-low);high+=hiCoef*(x-high);
  float dry=x+std::abs(sm.tone)*(-.65f*low)+(x-high)*sm.tone*.3f;
  env+=(std::abs(dry)-env)*(std::abs(dry)>env?attack:release);
  if(sm.comp>0){float threshold=.13f,ratio=1+3*sm.comp;float reduction=env>threshold?std::pow(threshold/env,1-1/ratio):1;dry*=reduction*(1+.35f*sm.comp);}
  // Fixed delays are effects only: no dry-path delay or lookahead.
  int a=std::clamp(int(rate*.23f),1,N-1),b=std::clamp(int(rate*.31f),1,N-1);
  float dl=delay[(pos-a+N)%N],dr=delay[(pos-b+N)%N];
  delay[pos]=std::clamp(dry+(dl+dr)*.13f*sm.echo,-1.5f,1.5f);pos=(pos+1)%N;
  int nl=std::clamp(int(rate*.037f),1,8192),nr=std::clamp(int(rate*.053f),1,8192);
  float rl=roomL[lp],rr=roomR[rp];
  roomL[lp]=std::clamp(dry*.4f+rr*.46f*sm.space,-1.5f,1.5f);
  roomR[rp]=std::clamp(dry*.4f+rl*.43f*sm.space,-1.5f,1.5f);
  lp=(lp+1)%nl;rp=(rp+1)%nr;
  return {dry+sm.echo*.24f*dl+sm.space*.22f*rl,dry+sm.echo*.24f*dr+sm.space*.22f*rr};
 }
};
}
