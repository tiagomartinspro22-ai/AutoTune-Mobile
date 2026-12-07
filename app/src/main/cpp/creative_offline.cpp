#include <jni.h>
#include <memory>
#include <cstdint>
#include "creative_voice.hpp"
namespace {
struct State{creative::Rack rack;int mode,quality;float amount,speed,width;State(int rate,int m,float a,int q,float s,float w):mode(m),quality(q),amount(a),speed(s),width(w){rack.reset(rate);}};
}
extern "C" JNIEXPORT jlong JNICALL Java_com_autotunemobile_app_CreativeRender_nativeCreativeOpen(JNIEnv*,jclass,jint rate,jint mode,jfloat amount,jint quality,jfloat speed,jfloat width){
 if(rate<8000||rate>192000||mode<1||mode>creative::MAX_MODE)return 0;try{return reinterpret_cast<jlong>(new State(rate,mode,amount,quality,speed,width));}catch(...){return 0;}
}
extern "C" JNIEXPORT jboolean JNICALL Java_com_autotunemobile_app_CreativeRender_nativeCreativeBlock(JNIEnv* env,jclass,jlong handle,jfloatArray samples,jint frames){
 if(!handle||!samples||frames<=0||frames>2048||env->GetArrayLength(samples)<frames*2)return JNI_FALSE;auto* s=reinterpret_cast<State*>(handle);std::array<float,4096> buf{};env->GetFloatArrayRegion(samples,0,frames*2,buf.data());if(env->ExceptionCheck())return JNI_FALSE;
 for(int i=0;i<frames;i++){auto y=s->rack.tick({buf[2*i],buf[2*i+1]},s->mode,s->amount,s->quality,s->speed,s->width);buf[2*i]=y.l;buf[2*i+1]=y.r;}
 env->SetFloatArrayRegion(samples,0,frames*2,buf.data());return env->ExceptionCheck()?JNI_FALSE:JNI_TRUE;
}
extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_CreativeRender_nativeCreativeClose(JNIEnv*,jclass,jlong handle){delete reinterpret_cast<State*>(handle);}
