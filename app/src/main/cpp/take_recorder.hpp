#pragma once
#include <array>
#include <atomic>
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <cstdint>
#include <string>
#include <thread>
#include <unistd.h>

namespace studio {
struct Frame {float raw,l,r;};
class Wav24 {
 FILE* file=nullptr; uint32_t bytes=0,rate=0,ch=0;
 static void u16(FILE* f,uint32_t x){unsigned char b[2]={static_cast<unsigned char>(x),static_cast<unsigned char>(x>>8)};fwrite(b,1,2,f);}
 static void u32(FILE* f,uint32_t x){unsigned char b[4]={static_cast<unsigned char>(x),static_cast<unsigned char>(x>>8),static_cast<unsigned char>(x>>16),static_cast<unsigned char>(x>>24)};fwrite(b,1,4,f);}
 void header(){fwrite("RIFF",1,4,file);u32(file,36+bytes+(bytes&1));fwrite("WAVEfmt ",1,8,file);u32(file,16);u16(file,1);u16(file,ch);u32(file,rate);u32(file,rate*ch*3);u16(file,ch*3);u16(file,24);fwrite("data",1,4,file);u32(file,bytes);}
public:
 bool open(const std::string& path,uint32_t sr,uint32_t channels){file=fopen(path.c_str(),"wbx");if(!file)return false;bytes=0;rate=sr;ch=channels;header();return fflush(file)==0&&!ferror(file);}
 static void encode(float x,unsigned char* b){if(!std::isfinite(x))x=0;int32_t q=static_cast<int32_t>(std::lround(std::clamp(x,-1.f,1.f)*8388607));uint32_t u=static_cast<uint32_t>(q);b[0]=u&255;b[1]=(u>>8)&255;b[2]=(u>>16)&255;}
 bool write(const unsigned char* b,size_t n){if(!file||n>0xffff0000u-bytes)return false;size_t written=fwrite(b,1,n,file);bytes+=written;return written==n;}
 bool checkpoint(){if(!file)return false;bool ok=!ferror(file);if(bytes&1)ok=fputc(0,file)!=EOF&&ok;if(fflush(file)!=0)ok=false;if(fseek(file,0,SEEK_SET)==0){header();if(fflush(file)!=0||ferror(file))ok=false;}else ok=false;if(fsync(fileno(file))!=0)ok=false;if(fseek(file,44L+bytes,SEEK_SET)!=0)ok=false;return ok;}
 bool close(){if(!file)return true;bool ok=checkpoint();ok=fclose(file)==0&&ok;file=nullptr;return ok;}
 ~Wav24(){close();}
};
class Recorder {
 static constexpr uint32_t N=65536;
 std::array<Frame,N> ring{};
 std::atomic<uint32_t> head{0},tail{0},inflight{0},lost{0},holes{0};
 std::atomic<bool> accepting{false},finish{false},bad{false};
 std::thread worker;
 Wav24 raw,wet;
 uint32_t written=0,sampleRate=48000;
 void drain(){
  std::array<unsigned char,3072> a{};std::array<unsigned char,6144> b{};
  uint32_t checkpointFrames=0;
  while(true){
   uint32_t t=tail.load(std::memory_order_relaxed),h=head.load(std::memory_order_acquire),n=std::min(h-t,1024u);
   if(n==0){if(finish.load())break;std::this_thread::sleep_for(std::chrono::milliseconds(2));continue;}
   for(uint32_t i=0;i<n;i++){auto x=ring[(t+i)%N];Wav24::encode(x.raw,a.data()+3*i);Wav24::encode(x.l,b.data()+6*i);Wav24::encode(x.r,b.data()+6*i+3);}
   if(!bad.load()){if(!raw.write(a.data(),3*n)||!wet.write(b.data(),6*n)){bad=true;accepting=false;}else{written+=n;if(written-checkpointFrames>=sampleRate*3u){if(!raw.checkpoint()||!wet.checkpoint()){bad=true;accepting=false;}checkpointFrames=written;}}}
   tail.store(t+n,std::memory_order_release);
  }
  bool ok1=raw.close(),ok2=wet.close();if(!ok1||!ok2)bad=true;
 }
public:
 bool recording()const{return accepting.load();}
 bool pending()const{return worker.joinable();}
 bool failed()const{return bad.load();}
 uint32_t queued()const{return head.load(std::memory_order_acquire)-tail.load(std::memory_order_acquire);}
 bool start(const std::string& dir,uint32_t rate){
  if(worker.joinable())return false;
  head=tail=lost=holes=0;bad=false;finish=false;written=0;sampleRate=rate;
  if(!raw.open(dir+"/raw.wav",rate,1)||!wet.open(dir+"/wet.wav",rate,2)){raw.close();wet.close();return false;}
  try{worker=std::thread([this]{drain();});}catch(...){raw.close();wet.close();return false;}
  accepting=true;return true;
 }
 // Only one callback producer; never allocates, blocks or writes files.
 void push(const Frame* data,uint32_t count,uint32_t missing=0){
  inflight.fetch_add(1);
  if(accepting.load()){
   uint32_t h=head.load(std::memory_order_relaxed),t=tail.load(std::memory_order_acquire);
   if(count<=N-(h-t)){for(uint32_t i=0;i<count;i++)ring[(h+i)%N]=data[i];head.store(h+count,std::memory_order_release);}
   else lost.fetch_add(count);
   holes.fetch_add(missing);
  }
  inflight.fetch_sub(1);
 }
 std::string stop(){
  accepting=false;
  if(!worker.joinable())return "Aucune prise active";
  while(inflight.load()!=0)std::this_thread::yield();
  finish=true;worker.join();
  char b[180];snprintf(b,sizeof(b),"%s : %u frames, %u perdues, %u entree manquante",bad.load()?"ERREUR disque":lost.load()||holes.load()?"Prise avec interruptions":"Prise WAV sauvegardee",written,lost.load(),holes.load());
  return b;
 }
 ~Recorder(){stop();}
};
}
