#pragma once
#include <array>
#include <algorithm>
#include <cmath>
namespace vocalfx {
struct Params {float comp=0,space=0,echo=0,tone=0,bpm=0,duck=0,warmth=0;};
struct Stereo{float l,r;};
class Rack {
 static constexpr int N=131072, R=16384;
 struct Comb {
  std::array<float,R> buf{};int n=1,i=0;float low=0;
  void reset(int len){buf.fill(0);n=std::clamp(len,1,R);i=0;low=0;}
  float tick(float x,float feedback,float damp){float y=buf[i];low+=damp*(y-low);buf[i]=x+feedback*low;i=(i+1)%n;return y;}
 };
 struct Allpass {
  std::array<float,4096> buf{};int n=1,i=0;
  void reset(int len){buf.fill(0);n=std::clamp(len,1,4096);i=0;}
  float tick(float x){float d=buf[i],y=d-.55f*x;buf[i]=x+.55f*y;i=(i+1)%n;return y;}
 };
 std::array<float,N> delayL{},delayR{};
 std::array<float,8192> predelay{};
 std::array<Comb,4> combL{},combR{};
 std::array<Allpass,2> apL{},apR{};
 int pos=0,pre=0,rate=48000,preLen=960;
 float env=0,low=0,bright=0,dc=0,sibEnv=0,echoLP=0,echoRP=0;
 float attack=.005f,release=.0002f,loCoef=.02f,hiCoef=.4f,dcCoef=.01f,smoothCoef=.002f,echoCoef=.2f;
 Params sm{};
 float delayA=11040,delayB=16560,duckEnv=0;
 float tap(const std::array<float,N>& b,float d) const {float q=pos-d;if(q<0)q+=N;int i=int(q);float frac=q-i;return b[i]*(1-frac)+b[(i+1)%N]*frac;}
 static float coeff(float sr,float hz){return 1-std::exp(-6.283185307f*hz/sr);}
public:
 void reset(int sr){
  rate=std::clamp(sr,8000,192000);delayL.fill(0);delayR.fill(0);predelay.fill(0);pos=pre=0;preLen=std::clamp(int(rate*.021f),1,8192);
  env=low=bright=dc=sibEnv=echoLP=echoRP=duckEnv=0;sm={};delayA=rate*.23f;delayB=rate*.345f;
  attack=1-std::exp(-1.f/(rate*.006f));release=1-std::exp(-1.f/(rate*.09f));smoothCoef=1-std::exp(-1.f/(rate*.015f));
  loCoef=coeff(rate,260);hiCoef=coeff(rate,4900);dcCoef=coeff(rate,72);echoCoef=coeff(rate,3100);
  constexpr float times[]={.0297f,.0371f,.0411f,.0437f};
  for(int k=0;k<4;k++){combL[k].reset(int(rate*times[k]));combR[k].reset(int(rate*(times[k]+.0023f)));}
  apL[0].reset(int(rate*.0051f));apL[1].reset(int(rate*.0017f));apR[0].reset(int(rate*.0063f));apR[1].reset(int(rate*.0023f));
 }
 Stereo process(float x,Params p){
  if(!std::isfinite(x))x=0;
  p.comp=std::clamp(p.comp,0.f,1.f);p.space=std::clamp(p.space,0.f,1.f);p.echo=std::clamp(p.echo,0.f,1.f);p.tone=std::clamp(p.tone,-1.f,1.f);p.duck=std::clamp(p.duck,0.f,1.f);p.warmth=std::clamp(p.warmth,0.f,1.f);
  auto smooth=[&](float& a,float b){a+=smoothCoef*(b-a);if(std::abs(a-b)<.00001f)a=b;};
  smooth(sm.comp,p.comp);smooth(sm.space,p.space);smooth(sm.echo,p.echo);smooth(sm.tone,p.tone);smooth(sm.duck,p.duck);smooth(sm.warmth,p.warmth);
  // Color EQ: retain lower body for dark profiles; remove rumble only in active mixes.
  float mix=std::max({sm.comp,sm.space,sm.echo,std::abs(sm.tone),sm.warmth});
  dc+=dcCoef*(x-dc);float clean=x-.6f*mix*dc;
  low+=loCoef*(clean-low);bright+=hiCoef*(clean-bright);
  float dry=clean+sm.tone*((clean-bright)*.65f-low*.28f);
  // Broadband soft-knee compressor, no lookahead, and level-dependent de-essing.
  env+=(std::abs(dry)-env)*(std::abs(dry)>env?attack:release);
  if(sm.comp>0){
   float db=20*std::log10(std::max(env,1e-6f)),th=-12-12*sm.comp,over=db-th,knee=6,ratio=1+3.5f*sm.comp;
   float compressed=over<=-knee*.5f?0:over>=knee*.5f?over:(over+knee*.5f)*(over+knee*.5f)/(2*knee);
   dry*=std::pow(10.f,(-(1-1/ratio)*compressed+2.5f*sm.comp)/20);
  }
  float sib=clean-bright;sibEnv+=(std::abs(sib)-sibEnv)*(std::abs(sib)>sibEnv?attack:release);
  float deess=std::clamp((sibEnv-.035f)*5.f,0.f,.45f)*sm.comp;
  dry-=deess*sib;
  // Optional gentle parallel saturation: exact bypass at zero, no lookahead.
  if(sm.warmth>0){float driven=dry*(1+2*sm.warmth);float sat=driven/(1+.5f*std::abs(driven));dry+=.22f*sm.warmth*(sat-dry);}
  duckEnv+=(std::abs(dry)-duckEnv)*(std::abs(dry)>duckEnv?attack:release);
  float wetGain=1/(1+sm.duck*14*duckEnv);
  // Filtered stereo ping-pong echo with bounded feedback.
  float beat=p.bpm>=50?60.f/std::clamp(p.bpm,50.f,200.f):0.f;
  float a=std::clamp(rate*(beat>0?beat*.5f:.23f),1.f,float(N-2)),b=std::clamp(rate*(beat>0?beat*.75f:.345f),1.f,float(N-2));
  delayA+=smoothCoef*(a-delayA);delayB+=smoothCoef*(b-delayB);
  float dl=tap(delayL,delayA),dr=tap(delayR,delayB);
  echoLP+=echoCoef*(dl-echoLP);echoRP+=echoCoef*(dr-echoRP);
  delayL[pos]=dry+echoRP*.38f*sm.echo;delayR[pos]=dry+echoLP*.38f*sm.echo;pos=(pos+1)%N;
  // Diffused stereo reverb: pre-delay, damped comb bank, two allpasses per side.
  float pd=predelay[pre];predelay[pre]=dry;pre=(pre+1)%preLen;
  float rl=0,rr=0,feedback=.48f+.31f*sm.space;
  for(int k=0;k<4;k++){rl+=combL[k].tick(pd*.25f,feedback,.17f);rr+=combR[k].tick(pd*.25f,feedback,.17f);}
  for(int k=0;k<2;k++){rl=apL[k].tick(rl);rr=apR[k].tick(rr);}
  return {dry+wetGain*(sm.echo*.24f*echoLP+sm.space*.24f*rl),dry+wetGain*(sm.echo*.24f*echoRP+sm.space*.24f*rr)};
 }
};
}
