#include "../app/src/main/cpp/usb_multichannel.hpp"
#include <cassert>
#include <limits>
int main(){for(int p=0;p<4;p++){float x[8]={};usbmulti::route(x,8,p,.25f,-.5f);for(int i=0;i<8;i++)assert(x[i]==(i==p*2?.25f:i==p*2+1?-.5f:0.f));}float x[2]={};usbmulti::route(x,2,1,1,1);assert(x[0]==0&&x[1]==0);usbmulti::route(x,2,0,.2f,.3f);assert(x[0]==.2f&&x[1]==.3f);usbmulti::Guard g;g.reset(48000);float l=1,r=-1;g.process(l,r,false);assert(l==0&&r==0);for(int i=0;i<6000;i++){l=1;r=-1;g.process(l,r,true);assert(std::abs(l)<=usbmulti::Guard::ceiling+1e-6f&&std::abs(r)<=usbmulti::Guard::ceiling+1e-6f);}assert(l>.12f);l=1;r=1;g.process(l,r,false);assert(l==0&&r==0);l=std::numeric_limits<float>::quiet_NaN();r=1;g.process(l,r,true);assert(l==0&&r==0);}
