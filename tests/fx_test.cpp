#include "../app/src/main/cpp/vocal_fx.hpp"
#include <cassert>
#include <cmath>
int main(){vocalfx::Rack r;r.reset(48000);for(int i=0;i<48000;i++){float x=.3f*std::sin(i*.1f);auto y=r.process(x,{});assert(y.l==x&&y.r==x);}for(int i=0;i<240000;i++){auto y=r.process(i%100==0?.5f:0.f,{.7f,.8f,.8f,.5f});assert(std::isfinite(y.l)&&std::isfinite(y.r)&&std::abs(y.l)<2&&std::abs(y.r)<2);}}
