// Separate JNI library, loaded only when the user requests separation.
#include <jni.h>
#include <dlfcn.h>
#include <cmath>
#include <memory>
#include <vector>
#include <stdexcept>
#include <algorithm>
#include "vendor/sherpa/c-api.h"
namespace {
template<class T>T sym(void* h,const char* name){auto p=dlsym(h,name);if(!p)throw std::runtime_error(name);return reinterpret_cast<T>(p);}
struct Engine{
 void* lib=nullptr;
 const SherpaOnnxOfflineSourceSeparation* ss=nullptr;
 decltype(&SherpaOnnxDestroyOfflineSourceSeparation) destroy=nullptr;
 decltype(&SherpaOnnxOfflineSourceSeparationProcess) process=nullptr;
 decltype(&SherpaOnnxDestroySourceSeparationOutput) freeOutput=nullptr;
 ~Engine(){if(ss&&destroy)destroy(ss);if(lib)dlclose(lib);}
};
void error(JNIEnv* env,const char* message){if(!env->ExceptionCheck())env->ThrowNew(env->FindClass("java/io/IOException"),message);}
}
extern "C" JNIEXPORT jlong JNICALL Java_com_autotunemobile_app_LocalCover_nativeOpen(JNIEnv* env,jclass,jstring path){
 if(!path)return 0;const char* model=env->GetStringUTFChars(path,nullptr);if(!model)return 0;
 std::unique_ptr<Engine> e;try{e=std::make_unique<Engine>();e->lib=dlopen("libsherpa-onnx-c-api.so",RTLD_NOW|RTLD_LOCAL);if(!e->lib)throw std::runtime_error(dlerror());
 auto create=sym<decltype(&SherpaOnnxCreateOfflineSourceSeparation)>(e->lib,"SherpaOnnxCreateOfflineSourceSeparation");
 e->destroy=sym<decltype(e->destroy)>(e->lib,"SherpaOnnxDestroyOfflineSourceSeparation");
 e->process=sym<decltype(e->process)>(e->lib,"SherpaOnnxOfflineSourceSeparationProcess");
 e->freeOutput=sym<decltype(e->freeOutput)>(e->lib,"SherpaOnnxDestroySourceSeparationOutput");
 auto rate=sym<decltype(&SherpaOnnxOfflineSourceSeparationGetOutputSampleRate)>(e->lib,"SherpaOnnxOfflineSourceSeparationGetOutputSampleRate");
 auto stems=sym<decltype(&SherpaOnnxOfflineSourceSeparationGetNumberOfStems)>(e->lib,"SherpaOnnxOfflineSourceSeparationGetNumberOfStems");
 SherpaOnnxOfflineSourceSeparationConfig c{};c.model.spleeter.vocals="";c.model.spleeter.accompaniment="";c.model.uvr.model=model;c.model.provider="cpu";c.model.num_threads=4;
 e->ss=create(&c);if(!e->ss||rate(e->ss)!=44100||stems(e->ss)!=2)throw std::runtime_error("Modele UVR incompatible");
 env->ReleaseStringUTFChars(path,model);return reinterpret_cast<jlong>(e.release());
 }catch(const std::exception& ex){error(env,ex.what());}catch(...){error(env,"Initialisation UVR impossible");}env->ReleaseStringUTFChars(path,model);return 0;
}
extern "C" JNIEXPORT jfloatArray JNICALL Java_com_autotunemobile_app_LocalCover_nativeBlock(JNIEnv* env,jclass,jlong handle,jfloatArray input){
 if(!handle||!input)return nullptr;auto* e=reinterpret_cast<Engine*>(handle);int size=env->GetArrayLength(input);if(size<2||size%2||size>44100*16*2){error(env,"Bloc UVR invalide");return nullptr;}
 try{int n=size/2;std::vector<float> inter(size),l(n),r(n);env->GetFloatArrayRegion(input,0,size,inter.data());if(env->ExceptionCheck())return nullptr;for(int i=0;i<n;i++){l[i]=inter[2*i];r[i]=inter[2*i+1];}
 const float* channels[]={l.data(),r.data()};
 auto output=e->process(e->ss,channels,2,n,44100);
 if(!output)throw std::runtime_error("Separation UVR echouee");
 std::unique_ptr<const SherpaOnnxSourceSeparationOutput,decltype(e->freeOutput)> guard(output,e->freeOutput);
 if(output->num_stems!=2||output->sample_rate!=44100||!output->stems)throw std::runtime_error("Sortie UVR invalide");
 // Sherpa UVR output 0 = vocals, 1 = input minus vocals.
 const auto& stem=output->stems[1];if(stem.n!=n||stem.num_channels!=2||!stem.samples||!stem.samples[0]||!stem.samples[1])throw std::runtime_error("Longueur UVR non synchronisee");
 for(int i=0;i<n;i++){for(int c=0;c<2;c++){float v=stem.samples[c][i];if(!std::isfinite(v))throw std::runtime_error("Echantillon UVR invalide");inter[2*i+c]=v;}}
 jfloatArray result=env->NewFloatArray(size);if(result)env->SetFloatArrayRegion(result,0,size,inter.data());return result;
 }catch(const std::exception& ex){error(env,ex.what());}catch(...){error(env,"Inference UVR impossible");}return nullptr;
}
extern "C" JNIEXPORT void JNICALL Java_com_autotunemobile_app_LocalCover_nativeClose(JNIEnv*,jclass,jlong handle){delete reinterpret_cast<Engine*>(handle);}
