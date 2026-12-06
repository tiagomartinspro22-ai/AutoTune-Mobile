#include "pcm_host.h"
#include <jni.h>
#include <array>
#include <cstdint>
static void* ptr(jlong v){return reinterpret_cast<void*>(static_cast<intptr_t>(v));}
extern "C" JNIEXPORT jlong JNICALL Java_com_autotunemobile_app_PcmProcessor_create(JNIEnv*,jclass,jint rate){return static_cast<jlong>(reinterpret_cast<intptr_t>(at_create(rate)));}
extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_PcmProcessor_destroy(JNIEnv*,jclass,jlong v){at_destroy(ptr(v));}
extern "C" JNIEXPORT jint JNICALL Java_com_autotunemobile_app_PcmProcessor_latency(JNIEnv*,jclass,jlong v){return at_latency(ptr(v));}
extern "C" JNIEXPORT jint JNICALL Java_com_autotunemobile_app_PcmProcessor_processBlock(JNIEnv* env,jclass,jlong v,jfloatArray input,jfloatArray output,jint n,jfloatArray config,jfloatArray telemetry){
 if(!input||!output||!config||!telemetry||n<=0||n>8192||env->GetArrayLength(input)<n||env->GetArrayLength(output)<2*n||env->GetArrayLength(config)!=16||env->GetArrayLength(telemetry)<5)return -1;
 std::array<float,8192> mono{};std::array<float,16384> stereo{};float a[16]{};
 env->GetFloatArrayRegion(input,0,n,mono.data());env->GetFloatArrayRegion(config,0,16,a);
 ATParams p{1,int(a[0]!=0),int(a[1]),int(a[2]),int(a[3]!=0),a[4],a[5],a[6],a[7],a[8],a[9],a[10],a[11],a[12],a[13],a[14],a[15]};
 ATTelemetry t{};int r=at_process(ptr(v),mono.data(),stereo.data(),n,&p,&t);
 if(r==0){env->SetFloatArrayRegion(output,0,2*n,stereo.data());float b[]={t.hz,t.target_midi,t.cents_error,t.confidence,t.output_midi};env->SetFloatArrayRegion(telemetry,0,5,b);}
 return r;
}
