#include "usb_bus.hpp"
#include "usb_multichannel.hpp"
#include <cassert>
#include <cstdio>
int main(){
 usbdesk::Bus b;float buf[512],dst[512];
 for(int i=0;i<256;i++){buf[i*2]=.04f;buf[i*2+1]=-.013f;}
 for(int j=0;j<600;j++){
  int old=b.acquire();assert(b.push(old,buf,256));b.pull(dst,256);
  assert(dst[0]==0&&b.queued(old)==256);
  int id=b.acquire();assert(!b.begin(old)&&!b.push(old,buf,256));b.release(old);
  assert(b.push(id,buf,256)&&b.begin(id));b.pull(dst,256);
  for(int i=0;i<512;i++){assert(dst[i]==buf[i]);} assert(b.queued(id)==0);
  b.release(id);b.pull(dst,256);assert(dst[3]==0);
 }
 usbdesk::Desk d;
 float wide[20]={};wide[17]=.75f;wide[19]=1.f;d.scan(wide,2,10);assert(d.peaks[7]==7500);d.scan(nullptr,2,8);
 {usbdesk::Bus seek;int old=seek.acquire();float stale[4096]={};for(int k=0;k<8;k++)assert(seek.push(old,stale,2048));int fresh=seek.acquire();assert(seek.push(fresh,buf,256)&&seek.begin(fresh));seek.pull(dst,256);assert(seek.queued(fresh)==16640-2048);for(int k=0;k<8;k++)seek.pull(dst,256);assert(dst[0]==buf[0]);}
 for(int rate:{44100,48000,88200,96000}){
  for(int mic=0;mic<8;mic++)for(int pair=0;pair<4;pair++){
   d.reset(rate,mic,pair);assert(d.mode(d.route)==0);
   float in[16]={};in[8+mic]=.5;d.scan(in,2,8);
   for(int c=0;c<8;c++)assert(d.peaks[c]==(c==mic?5000:0));
   int state=d.code(mic,pair,3);d.route=state;
   assert(d.pair(state)==pair&&d.mic(state)==mic);
   float pk=0;
   for(int j=0;j<rate;j++){
    float tone=d.test(d.route);float out[8]={};usbmulti::route(out,8,d.pair(state),tone,tone);
    for(int k=0;k<8;k++)assert(out[k]==(k/2==pair?tone:0));
    pk=std::max(pk,std::abs(tone));
   }
   assert(d.mode(d.route)==0&&pk<.008f&&pk>.0078f);
  }
 }
 puts("USB desk: 600 seeks, 8 inputs, 4 pairs, 4 rates, tone level and auto-mute OK");
}
