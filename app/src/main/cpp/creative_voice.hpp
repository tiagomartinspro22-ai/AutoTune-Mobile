#pragma once
#include <array>
#include <algorithm>
#include <cmath>
#include "vocal_fx.hpp"
namespace creative {
// PurestDrive saturation core adapted from Airwindows, Chris Johnson (MIT).
// Upstream b2b3533beb4fe1940dee3f0c13e4ccf2e775c137, license in APK assets.
// No VST host or dithering here; recorder handles PCM conversion.
struct Drive {float previous=0;float tick(float x,float amount){float s=std::sin(x);float a=std::clamp(std::abs(previous+s)*.5f*amount,0.f,1.f);previous=s;return x+(s-x)*a;}};
class Rack {
 static constexpr int N=262144;
 std::array<float,N> l{},r{},mono{};
 int pos=0,sr=48000,mode=0;float phase=0,wet=0,env=0,osc=0,low=0;Drive dl,dr;
 float read(const std::array<float,N>& a,float delay)const{float q=pos-std::clamp(delay,1.f,float(N-2));if(q<0)q+=N;int i=int(q);float f=q-i;return a[i]*(1-f)+a[(i+1)&(N-1)]*f;}
 float shift(float ratio,float p)const{float g=sr*.035f;auto tap=[&](float a){float d=sr*.006f+(ratio>1?1-a:a)*g;float w=1-std::abs(2*a-1);return w*read(mono,d);};float q=p+.5f;if(q>=1)q-=1;return tap(p)+tap(q);}
public:
 void reset(int rate){sr=std::clamp(rate,8000,192000);l.fill(0);r.fill(0);mono.fill(0);pos=0;phase=wet=env=osc=low=0;mode=0;dl={};dr={};}
 vocalfx::Stereo tick(vocalfx::Stereo x,int requested,float amount,int quality){
  requested=std::clamp(requested,0,8);amount=std::clamp(amount,0.f,1.f);quality=std::clamp(quality,0,2);
  if(requested!=mode){mode=requested;wet=0;}
  if(mode==0)return x;
  wet+=.0015f*(amount-wet);float input=(x.l+x.r)*.5f;mono[pos]=input;float a=0,b=0,feedback=0;
  float hz=mode==2?(.5f):mode==1?1.0f:.7f;
  phase+=mode==1||mode==2||mode==8?std::abs((mode==2?.5f:2.f)-1.f)/(sr*.035f):hz/sr;if(phase>=1)phase-=1;
  float mod=std::sin(phase*6.2831853f);
  switch(mode){
   case 1:{float up=shift(2,phase);a=.32f*up+.15f*read(mono,sr*.031f);b=.28f*up+.18f*read(mono,sr*.047f);break;}
   case 2:{float down=shift(.5f,phase);low+=.035f*(down-low);a=b=.55f*low;break;}
   case 3:a=.32f*read(r,sr*(.21f+.006f*mod));b=.32f*read(l,sr*(.34f-.008f*mod));feedback=.40f;break;
   case 4:a=.24f*read(r,sr*(.17f+.018f*mod))+.18f*read(l,sr*.43f);b=.24f*read(l,sr*(.27f-.02f*mod))+.18f*read(r,sr*.57f);feedback=.46f;break;
   case 5:a=.35f*read(mono,sr*(.021f+.003f*mod));b=.35f*read(mono,sr*(.037f-.004f*mod));break;
   case 6:{env+=.025f*(std::abs(input)-env);osc+=95.f/sr;if(osc>=1)osc-=1;float carrier=std::sin(osc*6.2831853f)+.35f*std::sin(osc*18.849556f);a=b=env*carrier*.8f+input*carrier*.18f;break;}
   case 7:{a=dl.tick(std::clamp(x.l*2.5f,-1.5f,1.5f),.95f)*.65f;b=dr.tick(std::clamp(x.r*2.5f,-1.5f,1.5f),.95f)*.65f;break;}
   case 8:{float up=shift(2,phase);a=.23f*up+.20f*read(mono,sr*.029f);b=.23f*up+.20f*read(mono,sr*.046f);if(quality>0){a+=.12f*read(mono,sr*.071f);b+=.12f*read(mono,sr*.091f);}break;}
  }
  l[pos]=std::clamp(input+feedback*b,-1.5f,1.5f);r[pos]=std::clamp(input+feedback*a,-1.5f,1.5f);pos=(pos+1)&(N-1);
  // Preserve direct path; bounded creative blend before the existing monitor gain.
  float dry=1-wet*(mode==6?.60f:mode==7?.30f:.18f);
  return {std::clamp(dry*x.l+wet*a,-1.f,1.f),std::clamp(dry*x.r+wet*b,-1.f,1.f)};
 }
};
}
