#include "../app/src/main/cpp/spectral_voice.hpp"
#include <cassert>
#include <iostream>
double tone(const std::vector<float>& x,double hz,int sr){double a=0,b=0;for(int i=sr/3;i<sr*2/3;i++){double ph=i*6.283185307179586*hz/sr;a+=x[i]*std::sin(ph);b+=x[i]*std::cos(ph);}return std::hypot(a,b);}
int main(){const int sr=48000;std::vector<float> x(sr);for(int i=0;i<sr;i++){double ph=6.283185307179586*180*i/sr;x[i]=.16f*std::sin(ph)+.12f*std::sin(2*ph)+.10f*std::sin(3*ph)+.05f*std::sin(5*ph)+.03f*std::sin(8*ph);}
 float base=spectral::estimateBase(x,sr);assert(base>165&&base<195);assert(spectral::shape(x,sr,0,0,true,2)==x);
 auto y=spectral::shape(x,sr,0,3,true,2);assert(y.size()==x.size());double change=0,energy=0;for(int i=sr/3;i<sr*2/3;i++){assert(std::isfinite(y[i]));change+=std::abs(y[i]-x[i]);energy+=y[i]*y[i];}assert(change>1&&energy>1);double fundamental=tone(y,180,sr),off=tone(y,200,sr);std::cout<<"F0 "<<base<<", formant-only harmonic correlation "<<fundamental<<", off-grid "<<off<<std::endl;assert(fundamental>off*2&&fundamental>5);
 auto z=spectral::shape(x,sr,7,0,false,2);assert(z.size()==x.size());assert(tone(z,180*std::pow(2.,7./12),sr)>5);
 std::vector<float> silence(4800);auto q=spectral::shape(silence,sr,0,-3,true,2);for(float v:q)assert(std::isfinite(v)&&std::abs(v)<1e-5f);
 std::cout<<"Voice Lab F0 estimate, bypass, formant-only, pitch and silence verified\n";
}
