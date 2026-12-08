#include <jni.h>
#include "spectrum_lab.hpp"
#include <memory>
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_autotunemobile_app_SpectrumLab_nativeAnalyze(JNIEnv* env,jclass,jfloatArray samples,jint channels,jint rate,jint windows){
 if(!samples||windows<1||windows>192||channels<1||channels>2||env->GetArrayLength(samples)!=windows*spectrumlab::N*channels)return nullptr;
 try{auto analyzer=std::make_unique<spectrumlab::Analyzer>();std::array<float,spectrumlab::N*2> block{};std::array<float,spectrumlab::BANDS> result{};
  jfloatArray output=env->NewFloatArray(windows*spectrumlab::BANDS);if(!output)return nullptr;
  for(int i=0;i<windows;i++){env->GetFloatArrayRegion(samples,i*spectrumlab::N*channels,spectrumlab::N*channels,block.data());if(env->ExceptionCheck())return nullptr;analyzer->analyze(block.data(),channels,rate,result.data());env->SetFloatArrayRegion(output,i*spectrumlab::BANDS,spectrumlab::BANDS,result.data());if(env->ExceptionCheck())return nullptr;}return output;
 }catch(...){return nullptr;}
}
