#pragma once
#include "vocal_fx.hpp"
#include <algorithm>
#include <array>
#include <cmath>

namespace hyperpop {
struct Params {float doubles=0,octave=0,grit=0,chop=0,tempo=120;};

// Zero look-ahead: all delay taps are parallel to the centered lead.
class Rack {
 static constexpr int N=16384;
 std::array<float,N> tape{},shine{};
 int pos=0,rate=48000;
 float lphase=0,rphase=.35f,ophase=0,beat=0;
 float low=0,air=0,aa=0,sibilant=0,cut=1,sm=0,fc=0,hc=0,alias=0;
 Params wet{};
 float tap(const std::array<float,N>& a,float delay)const{
  float p=pos-delay;if(p<0)p+=N;
  int i=int(p);float f=p-i;
  return a[i&(N-1)]*(1-f)+a[(i+1)&(N-1)]*f;
 }
 void advance(float& ph,float ratio,float window){
  ph+=(1-ratio)/(window*rate);
  if(ph>=1)ph-=1;
  if(ph<0)ph+=1;
 }
 float shift(const std::array<float,N>& buf,float& ph,float ratio,float base,float window){
  float n=window*rate;
  advance(ph,ratio,window);
  float q=ph<.5f?ph+.5f:ph-.5f;
  float tri=1-std::abs(ph*2-1);
  float g=tri*tri*(3-2*tri);
  return tap(buf,base*rate+n*ph)*g+tap(buf,base*rate+n*q)*(1-g);
 }
 static float soft(float x){
  float a=std::abs(x);
  if(a<.76f)return x;
  return std::copysign(.76f+.195f*(a-.76f)/(.195f+a-.76f),x);
 }
public:
 void reset(int sr){
  rate=std::clamp(sr,8000,192000);tape.fill(0);shine.fill(0);
  pos=0;lphase=.1f;rphase=.67f;ophase=beat=low=air=aa=sibilant=0;cut=1;wet={};
  auto lp=[&](float hz){return 1.f-std::exp(-6.2831853f*hz/rate);};
  sm=lp(17);fc=lp(1350);hc=lp(6200);alias=lp(std::min(4000.f,.16f*rate));
 }
 vocalfx::Stereo tick(vocalfx::Stereo in,Params p){
  if(!std::isfinite(in.l)||!std::isfinite(in.r))in={0,0};
  auto smooth=[&](float& x,float y){x+=sm*((std::isfinite(y)?std::clamp(y,0.f,1.f):0.f)-x);if(x<.00001f)x=0;};
  smooth(wet.doubles,p.doubles);smooth(wet.octave,p.octave);smooth(wet.grit,p.grit);smooth(wet.chop,p.chop);
  float x=(in.l+in.r)*.5f;
  low+=fc*(x-low);air+=hc*(x-air);
  float ess=std::abs(x-air);
  sibilant+=(ess>sibilant?.055f:.001f)*(ess-sibilant);
  float protect=1/(1+14*sibilant);
  aa+=alias*(x-aa);
  tape[pos]=x;shine[pos]=aa;
  beat+=(std::isfinite(p.tempo)?std::clamp(p.tempo,50.f,200.f):120.f)/(60.f*rate);
  if(beat>=1)beat-=1;
  if(wet.doubles+wet.octave+wet.grit+wet.chop==0){pos=(pos+1)&(N-1);return in;}
  // Two independent detuned layers, plus a filtered upper octave.
  float left=0,right=0,upper=0;
  if(wet.doubles>0){left=shift(tape,lphase,.9951f,.006f,.016f);right=shift(tape,rphase,1.0064f,.010f,.019f);}
  else{advance(lphase,.9951f,.016f);advance(rphase,1.0064f,.019f);}
  if(wet.octave>0)upper=shift(shine,ophase,2.f,.005f,.033f);
  else advance(ophase,2.f,.033f);
  float edge=(air-low)*6.8f;
  float grit=wet.grit*protect*(.175f*edge/(1+std::abs(edge))+.07f*(x-air));
  float oct=wet.octave*.41f*upper*protect;
  float dub=wet.doubles*.42f;
  float compensate=1/(1+.17f*wet.doubles+.14f*wet.octave+.19f*wet.grit);
  // Alternating sixteenth cuts with smoothed edges; leave the main consonants audible.
  float pattern=(beat<.34f||(beat>.5f&&beat<.675f)||beat>.8f)?1.f:.12f;
  cut+=std::min(.2f,410.f/rate)*(pattern-cut);
  float g=compensate*(1-wet.chop*(1-cut));
  pos=(pos+1)&(N-1);
  return {soft(g*(in.l+grit+oct+dub*left)),soft(g*(in.r+grit+oct+dub*right))};
 }
};
}
