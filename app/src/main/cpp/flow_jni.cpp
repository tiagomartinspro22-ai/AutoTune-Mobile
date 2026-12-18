#include <jni.h>
#include <dlfcn.h>
#include <memory>
#include <string>
#include <stdexcept>
#include <vector>
#include "vendor/sherpa/c-api.h"

namespace {
template<class T>T loadSymbol(void* lib,const char* name){
 auto p=dlsym(lib,name);
 if(!p)throw std::runtime_error(name);
 return reinterpret_cast<T>(p);
}
struct Voice {
 void* lib=nullptr;
 const SherpaOnnxOfflineTts* model=nullptr;
 decltype(&SherpaOnnxDestroyOfflineTts) close=nullptr;
 decltype(&SherpaOnnxOfflineTtsGenerateWithConfig) generate=nullptr;
 decltype(&SherpaOnnxDestroyOfflineTtsGeneratedAudio) release=nullptr;
 ~Voice(){
  if(model&&close)close(model);
  if(lib)dlclose(lib);
 }
};
void fail(JNIEnv* env,const char* msg){
 if(!env->ExceptionCheck())env->ThrowNew(env->FindClass("java/io/IOException"),msg);
}
}
extern "C" JNIEXPORT jlong JNICALL Java_com_autotunemobile_app_FlowVoice_openModel(JNIEnv* env,jclass,jstring dir){
 const char* path=env->GetStringUTFChars(dir,nullptr);
 if(!path)return 0;
 try{
  auto e=std::make_unique<Voice>();
  std::string model=std::string(path)+"/voice.onnx",tokens=std::string(path)+"/tokens.txt";
  e->lib=dlopen("libsherpa-onnx-c-api.so",RTLD_NOW|RTLD_LOCAL);
  if(!e->lib)throw std::runtime_error("Moteur vocal indisponible");
  auto make=loadSymbol<decltype(&SherpaOnnxCreateOfflineTts)>(e->lib,"SherpaOnnxCreateOfflineTts");
  e->close=loadSymbol<decltype(e->close)>(e->lib,"SherpaOnnxDestroyOfflineTts");
  e->generate=loadSymbol<decltype(e->generate)>(e->lib,"SherpaOnnxOfflineTtsGenerateWithConfig");
  e->release=loadSymbol<decltype(e->release)>(e->lib,"SherpaOnnxDestroyOfflineTtsGeneratedAudio");
  auto rate=loadSymbol<decltype(&SherpaOnnxOfflineTtsSampleRate)>(e->lib,"SherpaOnnxOfflineTtsSampleRate");
  SherpaOnnxOfflineTtsConfig cfg{};
  cfg.model.vits.model=model.c_str();
  cfg.model.vits.tokens=tokens.c_str();
  cfg.model.vits.noise_scale=0.57f;
  cfg.model.vits.noise_scale_w=0.34f;
  cfg.model.vits.length_scale=1.f;
  cfg.model.num_threads=3;cfg.model.provider="cpu";
  cfg.max_num_sentences=1;cfg.silence_scale=.15f;
  e->model=make(&cfg);
  if(!e->model||rate(e->model)!=22050)throw std::runtime_error("Modele vocal incompatible");
  env->ReleaseStringUTFChars(dir,path);
  return reinterpret_cast<jlong>(e.release());
 }catch(const std::exception& ex){fail(env,ex.what());}catch(...){fail(env,"Initialisation de la voix impossible");}
 env->ReleaseStringUTFChars(dir,path);
 return 0;
}
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_autotunemobile_app_FlowVoice_infer(JNIEnv* env,jclass,jlong handle,jintArray phones,jfloat speed){
 if(!handle||!phones)return nullptr;
 try{
  Voice* e=reinterpret_cast<Voice*>(handle);
  int32_t n=env->GetArrayLength(phones);
  if(n<1||n>1024)throw std::runtime_error("Phrase vide ou trop longue");
  std::vector<int32_t> codes(n);
  env->GetIntArrayRegion(phones,0,n,codes.data());
  if(env->ExceptionCheck())return nullptr;
  SherpaOnnxGenerationConfig opts{};
  opts.speed=speed;opts.silence_scale=.12f;
  opts.phoneme_codepoints=codes.data();opts.phoneme_codepoints_lens=&n;
  opts.phoneme_codepoints_num_sentences=1;
  auto audio=e->generate(e->model,"",&opts,nullptr,nullptr);
  if(!audio)throw std::runtime_error("Synthese vocale impossible");
  std::unique_ptr<const SherpaOnnxGeneratedAudio,decltype(e->release)> owner(audio,e->release);
  if(audio->sample_rate!=22050||!audio->samples||audio->n<100||audio->n>22050*45)
   throw std::runtime_error("Duree de la phrase invalide");
  jfloatArray out=env->NewFloatArray(audio->n);
  if(out)env->SetFloatArrayRegion(out,0,audio->n,audio->samples);
  return out;
 }catch(const std::exception& ex){fail(env,ex.what());}catch(...){fail(env,"Erreur de synthese");}
 return nullptr;
}
extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_FlowVoice_freeModel(JNIEnv*,jclass,jlong handle){
 delete reinterpret_cast<Voice*>(handle);
}
