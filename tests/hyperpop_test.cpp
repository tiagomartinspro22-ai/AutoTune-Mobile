#include "hyperpop.hpp"
#include <cassert>
#include <cstdio>
#include <limits>
int main(){
 {
  hyperpop::Rack r;r.reset(48000);
  const float nan=std::numeric_limits<float>::quiet_NaN(), inf=std::numeric_limits<float>::infinity();
  for(int i=0;i<48000;i++){
   auto y=r.tick({.2f,.3f},{nan,inf,-inf,nan,nan});
   assert(y.l==.2f&&y.r==.3f);
  }
  for(int i=0;i<48000;i++){
   auto y=r.tick({.2f,.3f},{.5f,.5f,.5f,.5f,120});
   assert(std::isfinite(y.l)&&std::isfinite(y.r));
  }
 }
 {
  hyperpop::Rack r;r.reset(48000);
  for(int i=0;i<96000;i++){
   hyperpop::Params p{(i/12000)%2?.7f:0,(i/6000)%2?.5f:0,.3f,0,120};
   auto y=r.tick({.2f,.2f},p);
   assert(std::isfinite(y.l)&&std::isfinite(y.r)&&std::abs(y.l)<.96f&&std::abs(y.r)<.96f);
  }
 }
 for(int sr:{44100,48000,96000,192000}){
  for(int mode=0;mode<6;mode++){
   hyperpop::Rack r;r.reset(sr);
   hyperpop::Params p{mode==1||mode==5?.7f:0,mode==2||mode==5?.53f:0,mode==3||mode==5?.55f:0,mode==4||mode==5?.76f:0,155};
   double diff=0,side=0,octA=0,octB=0;
   float peak=0;
   for(int i=0;i<sr*2;i++){
    double phase=2*3.141592653589793*242.42424*i/sr;
    float x=.28f*std::sin(phase);
    auto y=r.tick({x,x},p);
    if(!mode)assert(x==y.l&&x==y.r);
    assert(std::isfinite(y.l)&&std::isfinite(y.r));
    peak=std::max(peak,std::abs(y.l));
    diff+=std::abs(y.l-x);side+=std::abs(y.l-y.r);
    octA+=y.l*std::cos(2*phase);octB+=y.l*std::sin(2*phase);
   }
   if(mode==2)assert(std::hypot(octA,octB)/sr>.015);
   if(mode==1||mode==5)assert(side/sr>.01);
   if(mode)assert(diff/sr>.002);
   for(int i=0;i<sr;i++){
    auto y=r.tick({2.f,-2.f},p);if(mode)assert(std::abs(y.l)<.96f&&std::abs(y.r)<.96f);
   }
   for(int i=0;i<sr;i++)r.tick({0,0},{});
   auto y=r.tick({.2f,.3f},{});assert(y.l==.2f&&y.r==.3f);
   printf("Hyperpop %d @ %d Hz: delta %.4f, side %.4f, peak %.4f\n",mode,sr,diff/sr,side/sr,peak);
  }
 }
}
