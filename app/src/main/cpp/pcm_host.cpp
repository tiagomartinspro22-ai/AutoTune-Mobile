#include "pcm_host.h"
#include "vocal_fx.hpp"
#include <algorithm>
#include <array>
#include <cmath>
#include <cstddef>
#include <memory>
extern "C" {
void* skato_create(uint32_t);
void skato_destroy(void*);
uint32_t skato_latency(const void*);
void skato_process(void*,float*,size_t,int,int,int,float,float,float,float,float,int,ATTelemetry*);
}
namespace {
struct Instance {
 void* pitch=nullptr;
 vocalfx::Rack fx;
 std::array<float,8192> mono{};
 ~Instance(){if(pitch)skato_destroy(pitch);}
};
float safe(float x,float min,float max,float def=0){return std::isfinite(x)?std::clamp(x,min,max):def;}
}
extern "C" uint32_t at_api_version(){return 1;}
extern "C" void* at_create(uint32_t rate){
 if(rate<44100||rate>192000)return nullptr;
 try{
  auto p=std::make_unique<Instance>();
  p->pitch=skato_create(rate);if(!p->pitch)return nullptr;
  p->fx.reset(rate);return p.release();
 }catch(...){return nullptr;}
}
extern "C" void at_destroy(void* p){delete static_cast<Instance*>(p);}
extern "C" uint32_t at_latency(const void* p){return p?skato_latency(static_cast<const Instance*>(p)->pitch):0;}
extern "C" int32_t at_process(void* handle,const float* input,float* stereo,uint32_t frames,const ATParams* a,ATTelemetry* tele){
 if(!handle||!input||!stereo||!a||a->version!=1||frames==0||frames>8192)return -1;
 auto& p=*static_cast<Instance*>(handle);
 for(uint32_t i=0;i<frames;i++)p.mono[i]=safe(input[i],-4,4);
 ATTelemetry t{0,-1,0,0,-1};
 skato_process(p.pitch,p.mono.data(),frames,a->enabled?1:0,std::clamp(a->key,0,11),std::clamp(a->scale,0,2),safe(a->amount,0,1),safe(a->retune_ms,0,200,20),safe(a->humanize,0,100),safe(a->flex,0,100),safe(a->vibrato,0,1),a->classic?1:0,&t);
 vocalfx::Params fx{safe(a->comp,0,1),safe(a->space,0,1),safe(a->echo,0,1),safe(a->tone,-1,1),safe(a->bpm,0,200),safe(a->duck,0,1),safe(a->warmth,0,1)};
 for(uint32_t i=0;i<frames;i++){
  auto y=p.fx.process(safe(p.mono[i],-4,4),fx);
  stereo[2*i]=safe(y.l,-1,1);stereo[2*i+1]=safe(y.r,-1,1);
 }
 if(tele)*tele=t;
 return 0;
}
