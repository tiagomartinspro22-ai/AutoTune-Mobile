#include <jni.h>
#include <aaudio/AAudio.h>
#include <atomic>
#include <algorithm>
#include <array>
#include <cmath>
#include <cstdio>
#include <mutex>
#include <cstddef>
#include <cstdint>
#include "vocal_fx.hpp"
#include "take_recorder.hpp"
#include "creative_voice.hpp"
#include "pcm_pipe.hpp"
extern "C" {
struct SkatoTelemetry {float hz,target_midi,cents_error,confidence,output_midi;};
void* skato_create_configured(uint32_t rate,int latency,int range);
void skato_advanced(void*,int,float,float,float);
void skato_destroy(void*);
uint32_t skato_latency(const void*);
void skato_process(void*,float*,size_t,int,int,int,float,float,float,float,float,int,SkatoTelemetry*);
}

namespace {
std::mutex lifecycle;
AAudioStream *in=nullptr,*out=nullptr;
std::atomic<bool> active{false};
std::atomic<int> error{0}, shortReads{0}, peak{0};
std::atomic<float> gain{0.25f};
int channels=1, selected=0;
void* skato=nullptr;
std::atomic<int> dspLatency{0};
std::array<float,8192> mono{};
std::atomic<bool> tuning{false};
std::atomic<int> key{0},mode{0},note{-1},freq10{0},cents10{0},confidence{0};
std::atomic<float> strength{1.f},speedMs{12.f},humanize{10.f},flexTune{0.f},vibrato{.65f};
std::atomic<int> quality{1};
std::atomic<float> formant{0},transition{-1},tracking{50};
std::atomic<int> classic{0},outputMidi100{-100},rateNow{48000};
std::atomic<float> bpm{0},duck{0},warmth{0};
std::atomic<float> comp{0},space{0},echo{0},tone{0};
vocalfx::Rack rack;
creative::Rack creativeRack;
std::atomic<int> creativeMode{0},creativeQuality{0};
std::atomic<float> creativeAmount{.65f},creativeSpeed{.5f},creativeWidth{1.f};
studio::Recorder recorder;
studio::PcmPipe virtualPcm;
std::atomic<bool> virtualEnabled{false};
std::array<studio::Frame,8192> capture{};
std::string lastTake;
std::array<float,8192> scratch{};
void errorCallback(AAudioStream*,void*,aaudio_result_t e){ error.store(e); active.store(false); }
aaudio_data_callback_result_t render(AAudioStream*,void*,void* audio,int32_t frames){
 auto* dst=static_cast<float*>(audio);
 std::fill_n(dst,frames*2,0.f);
 if(!active.load()) return AAUDIO_CALLBACK_RESULT_STOP;
 if(frames<=0 || frames*channels>static_cast<int>(scratch.size())) {shortReads++;return AAUDIO_CALLBACK_RESULT_CONTINUE;}
 auto n=AAudioStream_read(in,scratch.data(),frames,0);
 if(n<0){error.store(n);active.store(false);return AAUDIO_CALLBACK_RESULT_STOP;}
 if(n!=frames) shortReads++;
 float p=0.f,g=gain.load();
 for(int i=0;i<n;++i){
  float x=scratch[i*channels+selected];
  if(!std::isfinite(x)) x=0.f;
  p=std::max(p,std::abs(x));
  mono[i]=x;
  capture[i].raw=x;
 }
 SkatoTelemetry t{0,-1,0,0,-1};
 if(skato && n>0){skato_advanced(skato,quality.load(),formant.load(),transition.load(),tracking.load());skato_process(skato,mono.data(),size_t(n),tuning.load()?1:0,key.load(),mode.load(),strength.load(),speedMs.load(),humanize.load(),flexTune.load(),vibrato.load(),classic.load(),&t);}
 vocalfx::Params fx{comp.load(),space.load(),echo.load(),tone.load(),bpm.load(),duck.load(),warmth.load()};
 for(int i=0;i<n;++i){
  float processed=std::isfinite(mono[i])?mono[i]:0.f;
  auto y=rack.process(processed,fx);
  y=creativeRack.tick(y,creativeMode.load(std::memory_order_relaxed),creativeAmount.load(std::memory_order_relaxed),creativeQuality.load(std::memory_order_relaxed),creativeSpeed.load(std::memory_order_relaxed),creativeWidth.load(std::memory_order_relaxed));
  capture[i].l=y.l;capture[i].r=y.r;
  if(virtualEnabled.load(std::memory_order_relaxed))virtualPcm.push(y.l,y.r);
  dst[2*i]=std::clamp(y.l*g,-0.95f,0.95f);dst[2*i+1]=std::clamp(y.r*g,-0.95f,0.95f);
  capture[i].l=dst[2*i];capture[i].r=dst[2*i+1]; // wet take matches digital headset feed; raw unchanged
 }
 if(virtualEnabled.load(std::memory_order_relaxed))for(int i=n;i<frames;i++)virtualPcm.push(0,0);
 if(recorder.recording()){for(int i=n;i<frames;i++)capture[i]={};recorder.push(capture.data(),frames,frames-n);}
 outputMidi100.store(std::isfinite(t.output_midi)?int(std::lround(t.output_midi*100)):-100);
 note.store(t.target_midi>=0?int(std::lround(t.target_midi)):-1);
 freq10.store(int(t.hz*10));cents10.store(int(t.cents_error*10));confidence.store(int(t.confidence*100));
 peak.store(static_cast<int>(std::min(p,1.f)*1000));
 return AAUDIO_CALLBACK_RESULT_CONTINUE;
}
void closeAll(){
 virtualEnabled=false;
 active.store(false);
 if(out){AAudioStream_requestStop(out);AAudioStream_close(out);out=nullptr;}
 if(in){AAudioStream_requestStop(in);AAudioStream_close(in);in=nullptr;}
 if(recorder.pending())lastTake=recorder.stop();
 if(skato){skato_destroy(skato);skato=nullptr;}dspLatency=0;
}
aaudio_result_t openStream(AAudioStream** stream, bool output,int device,int rate,int count,bool exclusive){
 AAudioStreamBuilder* b=nullptr;
 auto r=AAudio_createStreamBuilder(&b); if(r!=AAUDIO_OK) return r;
 AAudioStreamBuilder_setDirection(b,output?AAUDIO_DIRECTION_OUTPUT:AAUDIO_DIRECTION_INPUT);
 AAudioStreamBuilder_setDeviceId(b,device);
 AAudioStreamBuilder_setPerformanceMode(b,AAUDIO_PERFORMANCE_MODE_LOW_LATENCY);
 AAudioStreamBuilder_setSharingMode(b,exclusive?AAUDIO_SHARING_MODE_EXCLUSIVE:AAUDIO_SHARING_MODE_SHARED);
 AAudioStreamBuilder_setFormat(b,AAUDIO_FORMAT_PCM_FLOAT);
 AAudioStreamBuilder_setChannelCount(b,count);
 if(rate>0) AAudioStreamBuilder_setSampleRate(b,rate);
 AAudioStreamBuilder_setErrorCallback(b,errorCallback,nullptr);
 if(output){AAudioStreamBuilder_setUsage(b,AAUDIO_USAGE_MEDIA);AAudioStreamBuilder_setDataCallback(b,render,nullptr);}
 else AAudioStreamBuilder_setInputPreset(b,AAUDIO_INPUT_PRESET_UNPROCESSED);
 r=AAudioStreamBuilder_openStream(b,stream);
 AAudioStreamBuilder_delete(b);return r;
}
}
extern "C" JNIEXPORT jstring JNICALL Java_com_autotunemobile_app_MonitorService_nativeStart(JNIEnv* env,jobject,jint inputId,jint outputId,jint channel,jint bursts,jboolean mix,jint latency,jint range){
 std::lock_guard<std::mutex> lock(lifecycle); closeAll();error=0;shortReads=0;peak=0;gain=0.25f;
 auto fail=[&](const char* stage,int r){char s[180];snprintf(s,sizeof(s),"%s: %s (%d)",stage,AAudio_convertResultToText(r),r);closeAll();return env->NewStringUTF(s);};
 auto r=openStream(&out,true,outputId,0,2,!mix);
 if(r!=AAUDIO_OK && !mix) r=openStream(&out,true,outputId,0,2,false);
 if(r!=AAUDIO_OK) return fail("Sortie",r);
 int rate=AAudioStream_getSampleRate(out);
 r=openStream(&in,false,inputId,rate,2,true);
 if(r!=AAUDIO_OK) r=openStream(&in,false,inputId,rate,2,false);
 if(r!=AAUDIO_OK && channel==0) r=openStream(&in,false,inputId,rate,1,false);
 if(r!=AAUDIO_OK) return fail("Entree",r);
 channels=AAudioStream_getChannelCount(in);selected=channel;
 if(channels<1 || channels>2 || selected>=channels || AAudioStream_getChannelCount(out)!=2 || AAudioStream_getFormat(out)!=AAUDIO_FORMAT_PCM_FLOAT || AAudioStream_getFormat(in)!=AAUDIO_FORMAT_PCM_FLOAT || AAudioStream_getSampleRate(in)!=rate)
 return fail("Format incompatible",AAUDIO_ERROR_INVALID_FORMAT);
 if(AAudioStream_getDeviceId(in)!=inputId || AAudioStream_getDeviceId(out)!=outputId) return fail("Route USB non obtenue",AAUDIO_ERROR_UNAVAILABLE);
 AAudioStream_setBufferSizeInFrames(out,AAudioStream_getFramesPerBurst(out)*std::clamp(static_cast<int>(bursts),1,8));
 skato=skato_create_configured(rate,latency,range);
 if(!skato)return fail("Skatotune: frequence incompatible",AAUDIO_ERROR_INVALID_RATE);
 rack.reset(rate);creativeRack.reset(rate);rateNow=rate;outputMidi100=-100;dspLatency=skato_latency(skato);note=-1;freq10=0;cents10=0;confidence=0;
 r=AAudioStream_requestStart(in);if(r!=AAUDIO_OK) return fail("Demarrage entree",r);
 active=true;
 r=AAudioStream_requestStart(out);if(r!=AAUDIO_OK) return fail("Demarrage sortie",r);
 return env->NewStringUTF("OK");
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_autotunemobile_app_MonitorService_nativeIsActive(JNIEnv*,jclass){return active.load()?JNI_TRUE:JNI_FALSE;}
extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_MonitorService_nativeStop(JNIEnv*,jobject){std::lock_guard<std::mutex> lock(lifecycle);closeAll();}
extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_MonitorService_nativeGain(JNIEnv*,jobject,jfloat value){gain.store(std::clamp(value,0.f,1.f));}
extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_MonitorService_nativeTune(JNIEnv*,jobject,jboolean on,jint k,jint m,jfloat amount,jfloat speed,jfloat human,jfloat flex,jfloat vib,jboolean cl){
 tuning.store(on);key.store(std::clamp(int(k),0,11));mode.store(std::clamp(int(m),0,2));strength.store(std::clamp(amount,0.f,1.f));speedMs.store(std::clamp(speed,0.f,200.f));humanize.store(std::clamp(human,0.f,100.f));flexTune.store(std::clamp(flex,0.f,100.f));vibrato.store(std::clamp(vib,0.f,1.f));classic.store(cl?1:0);
}
extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_MonitorService_nativeFx(JNIEnv*,jclass,jfloat c,jfloat s,jfloat d,jfloat t,jfloat tempo,jfloat du,jfloat wa){
 comp.store(std::clamp(c,0.f,1.f));space.store(std::clamp(s,0.f,1.f));echo.store(std::clamp(d,0.f,1.f));tone.store(std::clamp(t,-1.f,1.f));bpm.store(std::clamp(tempo,0.f,200.f));duck.store(std::clamp(du,0.f,1.f));warmth.store(std::clamp(wa,0.f,1.f));
}
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_autotunemobile_app_MonitorService_nativeMeter(JNIEnv* env,jclass){
 float a[]={freq10.load()/10.f,note.load()*1.f,outputMidi100.load()/100.f,confidence.load()/100.f,peak.load()/1000.f,1000.f*dspLatency.load()/std::max(1,rateNow.load())};
 auto arr=env->NewFloatArray(6);if(arr)env->SetFloatArrayRegion(arr,0,6,a);return arr;
}
extern "C" JNIEXPORT jstring JNICALL Java_com_autotunemobile_app_MonitorService_nativeStats(JNIEnv* env,jobject){
 std::lock_guard<std::mutex> lock(lifecycle);
 char s[1000];
 const char* names[]={"C","C#","D","D#","E","F","F#","G","G#","A","A#","B"};
 int target=note.load();
 char targetName[24]="--";
 if(target>=0)snprintf(targetName,sizeof(targetName),"%s%d",names[target%12],target/12-1);
 if(!in||!out) return env->NewStringUTF("Arrete");
 int rate=AAudioStream_getSampleRate(out),b=AAudioStream_getBufferSizeInFrames(out),ib=AAudioStream_getBufferSizeInFrames(in);
 snprintf(s,sizeof(s),"Actif : %s | Erreur : %d\nUSB entree %d / sortie %d\n%d Hz | entree %d canaux\nBuffer sortie %d frames (%.2f ms)\nBuffer entree %d frames (%.2f ms)\nBurst sortie %d | mode %d / partage %d\nXruns entree %d / sortie %d\nLectures courtes %d | Pic %.1f %%\nDurees buffers != latence aller-retour\nF0 %.1f Hz | confiance %d %%\nCible %s | ecart %.1f cents\nCorrection %s | compression %.0f %%\nSkatotune %s %s : %.2f ms DSP (hors USB)",
 active.load()?"oui":"non",error.load(),AAudioStream_getDeviceId(in),AAudioStream_getDeviceId(out),rate,channels,b,1000.0*b/rate,ib,1000.0*ib/rate,AAudioStream_getFramesPerBurst(out),AAudioStream_getPerformanceMode(out),AAudioStream_getSharingMode(out),AAudioStream_getXRunCount(in),AAudioStream_getXRunCount(out),shortReads.load(),peak.load()/10.0,freq10.load()/10.0,confidence.load(),targetName,cents10.load()/10.0,tuning.load()?"ON (Skatotune)":"OFF",100.0*comp.load(),classic.load()?"Classic":"PSOLA",quality.load()==2?"MAX":quality.load()==0?"Eco":"HQ",1000.0*dspLatency.load()/rate);
 return env->NewStringUTF(s);
}

extern "C" JNIEXPORT jboolean JNICALL Java_com_autotunemobile_app_MonitorService_nativeRecordStart(JNIEnv* env,jclass,jstring path){
 std::lock_guard<std::mutex> lock(lifecycle);if(!active.load()||!path||recorder.pending())return JNI_FALSE;
 const char* s=env->GetStringUTFChars(path,nullptr);if(!s)return JNI_FALSE;std::string dir(s);env->ReleaseStringUTFChars(path,s);lastTake.clear();return recorder.start(dir,rateNow.load())?JNI_TRUE:JNI_FALSE;
}
extern "C" JNIEXPORT jstring JNICALL Java_com_autotunemobile_app_MonitorService_nativeRecordStop(JNIEnv* env,jclass){std::lock_guard<std::mutex> lock(lifecycle);if(recorder.pending())lastTake=recorder.stop();return env->NewStringUTF(lastTake.c_str());}
extern "C" JNIEXPORT jboolean JNICALL Java_com_autotunemobile_app_MonitorService_nativeRecording(JNIEnv*,jclass){std::lock_guard<std::mutex> lock(lifecycle);return recorder.pending()?JNI_TRUE:JNI_FALSE;}
extern "C" JNIEXPORT jboolean JNICALL Java_com_autotunemobile_app_MonitorService_nativeRecordFailed(JNIEnv*,jclass){std::lock_guard<std::mutex> lock(lifecycle);return recorder.pending()&&recorder.failed()?JNI_TRUE:JNI_FALSE;}

extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_MonitorService_nativeAdvanced(JNIEnv*,jclass,jint q,jfloat f,jfloat tr,jfloat track){quality.store(std::clamp(int(q),0,2));formant.store(std::clamp(f,-3.f,3.f));transition.store(std::clamp(tr,-1.f,200.f));tracking.store(std::clamp(track,0.f,100.f));}

extern "C" JNIEXPORT jboolean JNICALL Java_com_autotunemobile_app_VirtualMicBridge_nativeEnable(JNIEnv*,jclass){
 std::lock_guard<std::mutex> lock(lifecycle);if(!active.load()||recorder.pending()||rateNow.load()!=48000)return JNI_FALSE;virtualEnabled=true;return JNI_TRUE;
}
extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_VirtualMicBridge_nativeDisable(JNIEnv*,jclass){virtualEnabled=false;}
extern "C" JNIEXPORT jint JNICALL Java_com_autotunemobile_app_VirtualMicBridge_nativeRead(JNIEnv* env,jclass,jshortArray dst){
 if(!virtualEnabled.load()||!active.load()||!dst)return -1;
 int16_t block[960];uint32_t n=virtualPcm.read(block,std::min<int>(960,env->GetArrayLength(dst)));if(n)env->SetShortArrayRegion(dst,0,n,block);return n;
}

extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_MonitorService_nativeCreative(JNIEnv*,jclass,jint mode,jfloat amount,jint quality){creativeMode.store(std::clamp(int(mode),0,creative::MAX_MODE));creativeAmount.store(std::clamp(float(amount),0.f,1.f));creativeQuality.store(std::clamp(int(quality),0,2));}

extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_MonitorService_nativeCreativeMotion(JNIEnv*,jclass,jfloat speed,jfloat width){creativeSpeed.store(std::clamp(float(speed),0.f,1.f));creativeWidth.store(std::clamp(float(width),0.f,1.5f));}
