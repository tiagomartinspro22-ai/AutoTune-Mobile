#pragma once
#include "signalsmith-stretch.h"
#include <vector>
#include <algorithm>
#include <cmath>
namespace spectral {
inline std::vector<float> transpose(const std::vector<float>& input,int rate,float semis,int quality){
 signalsmith::stretch::SignalsmithStretch<float> s;
 if(quality==1)s.presetCheaper(1,rate);else s.presetDefault(1,rate);
 s.setTransposeSemitones(semis);s.setFormantFactor(1.f,true);s.setFormantBase(180.f/rate);
 int delay=s.inputLatency()+s.outputLatency();if(delay<0||delay>rate*2)throw std::runtime_error("Spectral latency");
 std::vector<float> padded(input.size()+delay,0),out(padded.size());std::copy(input.begin(),input.end(),padded.begin());
 // Process bounded blocks; compensate reported algorithmic delay.
 for(size_t at=0;at<padded.size();){int n=int(std::min<size_t>(4096,padded.size()-at));float* a[]={padded.data()+at};float* b[]={out.data()+at};s.process(a,n,b,n);at+=n;}
 return std::vector<float>(out.begin()+delay,out.begin()+delay+input.size());
}
}
