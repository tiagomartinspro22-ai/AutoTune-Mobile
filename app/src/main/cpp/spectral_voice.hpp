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
}
