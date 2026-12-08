#pragma once
#include "vendor/kissfft/kiss_fft.h"
#include <array>
#include <algorithm>
#include <cmath>
#include <stdexcept>
namespace spectrumlab {
constexpr int N=4096,BANDS=64;
class Analyzer {
 kiss_fft_cfg cfg;
 std::array<kiss_fft_cpx,N> in{},out{};
 std::array<float,N> window{};
 std::array<float,N/2+1> power{};
 float windowSum=0;
 public:
 Analyzer():cfg(kiss_fft_alloc(N,0,nullptr,nullptr)){if(!cfg)throw std::bad_alloc();for(int i=0;i<N;i++){window[i]=.5f-.5f*std::cos(6.283185307179586f*i/(N-1));windowSum+=window[i];}}
 ~Analyzer(){kiss_fft_free(cfg);}
 Analyzer(const Analyzer&)=delete;Analyzer& operator=(const Analyzer&)=delete;
 // Average channel powers rather than downmixing (avoids stereo phase cancellation).
 void analyze(const float* samples,int channels,int rate,float* result){
  if(channels<1||channels>2||rate<8000||rate>192000)throw std::invalid_argument("format");
  power.fill(0);
  for(int ch=0;ch<channels;ch++){for(int i=0;i<N;i++){float v=samples[i*channels+ch];in[i]={std::isfinite(v)?v*window[i]:0.f,0.f};}
   kiss_fft(cfg,in.data(),out.data());
   for(int k=0;k<=N/2;k++){float r=out[k].r,im=out[k].i;power[k]+=(r*r+im*im)/(channels*windowSum*windowSum)*4.f;}}
  const float lo=40.f,hi=std::min(20000.f,rate*.5f),span=std::log(hi/lo);
  // Log-frequency peak spectrum; values represent peak amplitude dBFS per band.
  // Empty low-frequency bands sample the nearest bin, rather than inventing detail.
  for(int band=0;band<BANDS;band++){float low=lo*std::exp(span*band/BANDS),high=lo*std::exp(span*(band+1)/BANDS);
   int begin=std::clamp(int(std::ceil(low*N/rate)),1,N/2),end=std::clamp(int(std::ceil(high*N/rate))-1,1,N/2);
   if(end<begin)begin=end=std::clamp(int(std::lround(std::sqrt(low*high)*N/rate)),1,N/2);
   float p=0;for(int k=begin;k<=end;k++)p=std::max(p,power[k]);result[band]=std::clamp(10.f*std::log10(std::max(p,1e-10f)),-100.f,0.f);}
 }
};
}
