#pragma once
#include <array>
#include <atomic>
#include <cstdint>
#include <algorithm>
#include <cmath>

namespace usbdesk {
// One producer, serialized off the audio thread, and exactly one real-time reader.
// Generation tags let a new seek dismiss old audio without rewinding a live buffer.
class Bus {
 static constexpr uint32_t N=32768;
 struct Cell {int tag;float l,r;};
 std::array<Cell,N> q{};
 std::atomic<uint32_t> rd{0},wr{0};
 std::atomic<int> owner{0},playing{0};
 int serial=0;
 public:
 int acquire(){
  if(++serial==0x7fffffff)serial=1;
  playing.store(0);owner.store(serial);return serial;
 }
 void close(){owner.store(0);playing.store(0);}
 void release(int id){if(owner.load()==id)close();}
 bool begin(int id){if(!owns(id))return false;playing.store(id);return true;}
 bool owns(int id)const{return id>0&&owner.load()==id;}
 int queued(int id)const{
  if(!owns(id))return -1;
  uint32_t a=rd.load(std::memory_order_acquire);
  return int(wr.load(std::memory_order_acquire)-a);
 }
 bool push(int id,const float* x,int frames){
  if(!owns(id)||frames<1||frames>2048||!x)return false;
  auto b=wr.load(std::memory_order_relaxed);
  if(b-rd.load(std::memory_order_acquire)+uint32_t(frames)>N)return false;
  for(int i=0;i<frames;i++)q[(b+i)&(N-1)]={id,x[i*2],x[i*2+1]};
  wr.store(b+frames,std::memory_order_release);return true;
 }
 // No wait, memory allocation, JNI calls or file I/O in render.
 void pull(float* buf,int frames){
  uint32_t a=rd.load(std::memory_order_relaxed),b=wr.load(std::memory_order_acquire);
  std::fill_n(buf,2*frames,0.f);
  const int tag=owner.load(),go=playing.load();
  int i=0;
  uint32_t budget=std::max(2048u,uint32_t(std::max(0,frames)));
  while(a!=b&&i<frames&&budget--){
   const auto& c=q[a&(N-1)];
   if(c.tag==tag){
    if(go!=tag)break;
    buf[i*2]=std::isfinite(c.l)?c.l:0;
    buf[i*2+1]=std::isfinite(c.r)?c.r:0;i++;
   }
   a++;
  }
  rd.store(a,std::memory_order_release);
 }
};
struct Desk {
 // One word so a render callback never observes a new pair with the old arm state.
 // Mode 0 muted, 1 voice + tracks, 2 tracks alone, 3 quiet one-shot test.
 std::atomic<int> route{0};
 std::atomic<int> monitor{65};
 std::atomic<int> peaks[8]{};
 int toneFrame=0,lastRoute=0,sr=48000;
 static int code(int mic,int pair,int mode){return mic|(pair<<4)|(mode<<8);}
 static int mode(int word){return (word>>8)&3;}
 static int mic(int word){return word&15;}
 static int pair(int word){return (word>>4)&15;}
 void reset(int rate,int ch,int pair){
  sr=rate;route=code(ch,pair,0);toneFrame=lastRoute=0;
  for(auto& m:peaks)m.store(0);
 }
 void scan(const float* src,int n,int channels){
  if(!src||n<=0||channels<=0)return;
  const int count=std::min(channels,8);
  float block[8]={};
  for(int i=0;i<n;++i)for(int c=0;c<count;++c){
   float x=src[i*channels+c];
   if(std::isfinite(x))block[c]=std::max(block[c],std::abs(x));
  }
  for(int c=0;c<count;c++){
   int v=int(10000*std::min(1.f,block[c]));
   int old=peaks[c].load(std::memory_order_relaxed);
   while(v>old&&!peaks[c].compare_exchange_weak(old,v,std::memory_order_relaxed)){}
  }
 }
 float test(int state){
  if(state!=lastRoute){toneFrame=0;lastRoute=state;}
  if(mode(state)!=3)return 0;
  int i=toneFrame++,len=sr*3/5;
  if(i>=len){
   int expected=state;
   route.compare_exchange_strong(expected,state&255);
   return 0;
  }
  float fade=std::min(1.f,std::min(i,len-1-i)/(sr*.018f));
  return .00794f*fade*std::sin(6.28318530718f*440.f*i/sr);
 }
};
}
