#include <stdexcept>
#include "../app/src/main/cpp/creative_voice.hpp"
#include "../app/src/main/cpp/spectral_voice.hpp"
#include <cassert>
#include <memory>
#include <iostream>
int main(){auto r=std::make_unique<creative::Rack>();for(int mode=0;mode<=creative::MAX_MODE;mode++){r->reset(48000);double energy=0,diff=0;for(int i=0;i<48000;i++){float x=.3f*std::sin(i*6.2831853f*180/48000);auto y=r->tick({x,x},mode,.8f,1);assert(std::isfinite(y.l)&&std::isfinite(y.r)&&std::abs(y.l)<=1&&std::abs(y.r)<=1);energy+=y.l*y.l;diff+=std::abs(y.l-x);}assert(energy>1);if(mode==0)assert(diff==0);else assert(diff>1);}
 // A real vocoder must become quiet when the modulator becomes silent.
 r->reset(48000);double voiced=0,silent=0;
 for(int i=0;i<96000;i++){float x=i<48000?.25f*std::sin(i*6.2831853f*220/48000):0;auto y=r->tick({x,x},19,1,1);if(i>=24000&&i<48000)voiced+=y.l*y.l;if(i>=84000)silent+=y.l*y.l;}
 assert(voiced>0.01&&silent<voiced*.01);
 std::vector<float> x(48000);for(int i=0;i<48000;i++)x[i]=.2f*std::sin(i*6.2831853f*220/48000);auto y=spectral::transpose(x,48000,12,1);assert(y.size()==x.size());double a=0,b=0;for(int i=12000;i<36000;i++){assert(std::isfinite(y[i]));a+=y[i]*std::sin(i*6.2831853f*440/48000);b+=y[i]*std::cos(i*6.2831853f*440/48000);}std::cout<<"Octave 440Hz correlation = "<<std::hypot(a,b)<<std::endl;assert(std::hypot(a,b)>100);double originalA=0,originalB=0;for(int i=12000;i<36000;i++){originalA+=y[i]*std::sin(i*6.2831853f*220/48000);originalB+=y[i]*std::cos(i*6.2831853f*220/48000);}assert(std::hypot(a,b)>2*std::hypot(originalA,originalB));std::cout<<"20 creative modes, bypass and spectral octave tested\n";}
