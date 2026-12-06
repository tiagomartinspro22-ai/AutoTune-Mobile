#include "../app/src/main/cpp/vocal_fx.hpp"
#include <cassert>
#include <cmath>
#include <cstdio>
#include <fstream>
#include <memory>
int main(int argc,char** argv){
 auto r=std::make_unique<vocalfx::Rack>();
 for(int sr:{44100,48000,96000}){
  r->reset(sr);for(int i=0;i<sr;i++){float x=.3f*std::sin(i*.1f);auto y=r->process(x,{});assert(y.l==x&&y.r==x);}
 }
 assert(argc==2);std::ifstream in(argv[1]);int v[12],count=0;
 while(in>>v[0]){
  for(int i=1;i<12;i++){in>>v[i];assert(in);}
  for(int sr:{44100,48000}){
   r->reset(sr);vocalfx::Params p{v[6]/100.f,v[7]/100.f,v[8]/100.f,v[9]/100.f,0.f,v[10]/100.f,v[11]/100.f};
   double tail=0,stereo=0,energy=0;float peak=0;
   for(int i=0;i<sr*3;++i){
    float x=i<sr?(.23f*std::sin(6.2831853f*173*i/sr)+.06f*std::sin(6.2831853f*346*i/sr))*(.5f+.5f*std::sin(i*.0005f)):0;
    auto y=r->process(x,p);assert(std::isfinite(y.l)&&std::isfinite(y.r));peak=std::max({peak,std::abs(y.l),std::abs(y.r)});
    if(count<3)assert(y.l==x&&y.r==x);
    if(i>sr+sr/20){tail+=y.l*y.l+y.r*y.r;stereo+=std::abs(y.l-y.r);}
    if(i<sr)energy+=y.l*y.l+y.r*y.r;
   }
   assert(peak<.95f&&energy>1);
   if(v[7]>0||v[8]>0)assert(tail>1e-5&&stereo>.001);
   printf("preset %d @ %d Hz: peak %.4f, tail %.6f, stereo %.4f\n",count,sr,peak,tail,stereo);
  }
  ++count;
 }
 assert(count==11);
 // New optional effects: bounded and finite, with tempo changes and dry-path zero-delay.
 r->reset(48000);
 for(int i=0;i<144000;i++){auto y=r->process(i<48000?.25f*std::sin(i*.1f):0.f,{.5f,.5f,.5f,.2f,i<72000?90.f:140.f,.4f,.3f});assert(std::isfinite(y.l)&&std::isfinite(y.r)&&std::abs(y.l)<1.5f&&std::abs(y.r)<1.5f);}
 r->reset(48000);
 for(int i=0;i<240000;i++){auto y=r->process(i%100==0?.5f:0.f,{.7f,.8f,.8f,.5f});assert(std::isfinite(y.l)&&std::isfinite(y.r)&&std::abs(y.l)<2&&std::abs(y.r)<2);}
}
