#pragma once
#include "signalsmith-stretch.h"
#include <vector>
#include <algorithm>
#include <cmath>
#include <stdexcept>
namespace spectral {
inline std::vector<float> transpose(const std::vector<float>& input,int rate,float semis,int quality){
 if(input.empty())return {};
 signalsmith::stretch::SignalsmithStretch<float> s(42);
 // Offline rendering: no split-computation latency is necessary.
 if(quality==1)s.presetCheaper(1,rate,false);else s.presetDefault(1,rate,false);
 s.setTransposeSemitones(semis);
 // Do not impose a fixed 180Hz formant estimate on every voice.
 // Pitch-shift only in this revision; formant preservation requires separate validation.
 s.setFormantFactor(1.f,false);
 const int need=s.outputSeekLength(1.f);
 if(need<0||need>rate*2)throw std::runtime_error("Spectral latency");
 // Use upstream's exact-length API, which handles preroll and tail explicitly.
 std::vector<float> padded(std::max(input.size(),size_t(need+1)),0.f),out(padded.size());
 std::copy(input.begin(),input.end(),padded.begin());
 float* a[]={padded.data()};float* b[]={out.data()};
 if(!s.exact(a,int(padded.size()),b,int(out.size())))throw std::runtime_error("Spectral render");
 out.resize(input.size());
 for(float x:out)if(!std::isfinite(x))throw std::runtime_error("Non-finite spectral output");
 return out;
}

 // Estimate a representative voiced F0 from short, decimated windows.
 // Always give Signalsmith a strictly positive base (silent/unvoiced fallback).
 inline float estimateBase(const std::vector<float>& x,int rate){
  int step=std::max(1,rate/8000),sr=rate/step,win=sr*45/1000,minLag=std::max(2,sr/700),maxLag=sr/65;
  std::vector<float> estimates,buf(win+maxLag);
  std::vector<float> corr(maxLag+2);
  if(x.size()<buf.size()*step)return 180.f;
  for(int k=0;k<12;k++){
   size_t at=(x.size()-buf.size()*step)*k/11;double mean=0,energy=0;
   for(size_t i=0;i<buf.size();i++){double v=0;for(int q=0;q<step;q++)v+=x[at+i*step+q];buf[i]=float(v/step);mean+=buf[i];}
   mean/=buf.size();for(float& v:buf){v-=float(mean);energy+=v*v;}
   if(energy/buf.size()<1e-6)continue;
   float best=0;for(int lag=minLag;lag<=maxLag;lag++){double dot=0,a=0,b=0;for(int i=0;i<win;i++){float u=buf[i],v=buf[i+lag];dot+=u*v;a+=u*u;b+=v*v;}corr[lag]=float(dot/std::sqrt(a*b+1e-20));best=std::max(best,corr[lag]);}
   if(best<.65f)continue;
   for(int lag=minLag+1;lag<maxLag;lag++){if(corr[lag]>=best*.92f&&corr[lag]>=corr[lag-1]&&corr[lag]>corr[lag+1]){estimates.push_back(float(sr)/lag);break;}}
  }
  if(estimates.empty())return 180.f;
  std::sort(estimates.begin(),estimates.end());return std::clamp(estimates[estimates.size()/2],65.f,700.f);
 }
 inline std::vector<float> shape(const std::vector<float>& input,int rate,float semis,float formants,bool preserve,int quality){
  if(input.empty())return {};
  if(semis==0&&formants==0)return input;
  if(!std::isfinite(semis)||!std::isfinite(formants)||std::abs(semis)>12||std::abs(formants)>6)throw std::runtime_error("Timbre parameters");
  signalsmith::stretch::SignalsmithStretch<float> s(42);
  if(quality==1)s.presetCheaper(1,rate,false);else s.presetDefault(1,rate,false);
  s.setTransposeSemitones(semis);s.setFormantBase(estimateBase(input,rate)/rate);s.setFormantSemitones(formants,preserve);
  int need=s.outputSeekLength(1.f);if(need<0||need>rate*2)throw std::runtime_error("Timbre latency");
  std::vector<float> padded(std::max(input.size(),size_t(need+1)),0.f),out(padded.size());
  std::copy(input.begin(),input.end(),padded.begin());
  float* a[]={padded.data()};float* b[]={out.data()};
  if(!s.exact(a,int(padded.size()),b,int(out.size())))throw std::runtime_error("Timbre render");
  out.resize(input.size());for(float v:out)if(!std::isfinite(v))throw std::runtime_error("Non-finite timbre output");return out;
 }
}
