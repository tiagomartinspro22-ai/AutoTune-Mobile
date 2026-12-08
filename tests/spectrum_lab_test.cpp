#include "../app/src/main/cpp/spectrum_lab.hpp"
#include <cassert>
#include <cmath>
#include <iostream>
int main(){spectrumlab::Analyzer a;float input[spectrumlab::N*2]={},out[spectrumlab::BANDS];a.analyze(input,2,48000,out);for(float v:out)assert(v==-100.f);for(int i=0;i<spectrumlab::N;i++){float v=.5f*std::sin(6.28318530718f*1000*i/48000);input[2*i]=v;input[2*i+1]=-v;}a.analyze(input,2,48000,out);int k=std::max_element(out,out+spectrumlab::BANDS)-out;float hz=40*std::pow(20000.f/40,(k+.5f)/spectrumlab::BANDS);assert(hz>850&&hz<1150);assert(out[k]>-8&&out[k]<-5);std::cout<<"Independent extension: silence and phase-opposed stereo frequency tests passed\n";}
