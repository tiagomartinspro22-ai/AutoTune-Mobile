#pragma once
#include <algorithm>
#include <cmath>
namespace usbmulti {
constexpr int MAX_CHANNELS=8,MAX_FRAMES=8192;
inline bool pairValid(int channels,int pair){return channels>=2&&channels<=MAX_CHANNELS&&pair>=0&&pair<channels/2;}
inline void route(float* dst,int channels,int pair,float l,float r){if(pairValid(channels,pair)){dst[pair*2]=l;dst[pair*2+1]=r;}}
class Guard {
 float ramp=0,step=.0002f;
public:
 static constexpr float ceiling=.12589254f; // -18 dBFS sample peak
 void reset(int rate){ramp=0;step=1.f/(.1f*std::max(8000,rate));}
 void process(float& l,float& r,bool armed){if(!armed||!std::isfinite(l)||!std::isfinite(r)){ramp=0;l=r=0;return;}ramp=std::min(1.f,ramp+step);float peak=std::max(std::abs(l),std::abs(r));float gain=peak>ceiling?ceiling/peak:1.f;l*=gain*ramp;r*=gain*ramp;}
};
}
