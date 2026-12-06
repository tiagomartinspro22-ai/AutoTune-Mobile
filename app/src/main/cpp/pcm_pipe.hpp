#pragma once
#include <array>
#include <atomic>
#include <algorithm>
#include <cmath>
#include <cstdint>
namespace studio {
// Single callback producer, single socket consumer. No blocking or allocation.
class PcmPipe {
 static constexpr uint32_t N=32768;
 std::array<int16_t,N> data{};
 std::atomic<uint32_t> head{0},tail{0},drops{0};
public:
 void reset(){head=0;tail=0;drops=0;} // only while producer and consumer stopped
 void push(float l,float r){
  uint32_t h=head.load(std::memory_order_relaxed),t=tail.load(std::memory_order_acquire);
  if(h-t>=N){drops.fetch_add(1,std::memory_order_relaxed);return;}
  float v=(l+r)*.5f;if(!std::isfinite(v))v=0;
  data[h%N]=static_cast<int16_t>(std::lround(std::clamp(v,-1.f,1.f)*32767.f));
  head.store(h+1,std::memory_order_release);
 }
 uint32_t read(int16_t* out,uint32_t cap){
  uint32_t t=tail.load(std::memory_order_relaxed),h=head.load(std::memory_order_acquire),n=std::min(h-t,cap);
  for(uint32_t i=0;i<n;i++)out[i]=data[(t+i)%N];
  tail.store(t+n,std::memory_order_release);return n;
 }
 uint32_t dropped()const{return drops.load();}
};
}
