#include <jni.h>
#include <stdexcept>
#include "spectral_voice.hpp"
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_autotunemobile_app_CreativeRender_nativeShift(JNIEnv* env,jclass,jfloatArray samples,jint rate,jfloat semi,jint quality){
 try{if(!samples||rate<8000||rate>192000||std::abs(semi)>24)return nullptr;int n=env->GetArrayLength(samples);if(n<=0||n>rate*120)return nullptr;std::vector<float> input(n);env->GetFloatArrayRegion(samples,0,n,input.data());if(env->ExceptionCheck())return nullptr;auto out=spectral::transpose(input,rate,semi,quality);jfloatArray result=env->NewFloatArray(n);if(result)env->SetFloatArrayRegion(result,0,n,out.data());return result;}catch(...){return nullptr;}
}

extern "C" JNIEXPORT jfloatArray JNICALL Java_com_autotunemobile_app_CreativeRender_nativeTimbre(JNIEnv* env,jclass,jfloatArray samples,jint rate,jfloat semi,jfloat formant,jboolean preserve,jint quality){
 try{if(!samples||rate<8000||rate>192000)return nullptr;int n=env->GetArrayLength(samples);if(n<=0||n>6000000||n>rate*120)return nullptr;std::vector<float> input(n);env->GetFloatArrayRegion(samples,0,n,input.data());if(env->ExceptionCheck())return nullptr;auto out=spectral::shape(input,rate,semi,formant,preserve==JNI_TRUE,quality);jfloatArray result=env->NewFloatArray(n);if(result)env->SetFloatArrayRegion(result,0,n,out.data());return result;}catch(...){return nullptr;}
}
