#include "../app/src/main/cpp/take_recorder.hpp"
#include <cassert>
#include <filesystem>
#include <fstream>
#include <vector>
int main(){
 auto dir=std::filesystem::temp_directory_path()/"autotune_rec_test";std::filesystem::remove_all(dir);std::filesystem::create_directories(dir);
 studio::Recorder r;assert(r.start(dir.string(),48000));
 studio::Frame b[128];for(auto& x:b)x={.25f,.125f,-.125f};
 for(int k=0;k<100;k++)r.push(b,128);
 auto result=r.stop();assert(result.find("12800 frames")!=std::string::npos);assert(result.find("0 perdues")!=std::string::npos);
 for(auto n:{"raw.wav","wet.wav"}){auto p=dir/n;std::ifstream in(p,std::ios::binary);std::vector<unsigned char> d((std::istreambuf_iterator<char>(in)),{});assert(d.size()==44+12800*(n[0]=='r'?3:6));assert(d[0]=='R'&&d[8]=='W'&&d[34]==24);assert(d[22]==(n[0]=='r'?1:2));}
 // Fast synthetic two-minute capture through the real native writer.
 auto longDir=dir/"long";std::filesystem::create_directories(longDir);
 assert(r.start(longDir.string(),48000));
 studio::Frame block[960];for(auto& x:block)x={.25f,.125f,-.125f};
 for(int k=0;k<6000;k++){while(r.queued()>32000)std::this_thread::sleep_for(std::chrono::milliseconds(1));assert(!r.failed());r.push(block,960);}
 auto longResult=r.stop();assert(longResult.find("5760000 frames")!=std::string::npos);assert(longResult.find("0 perdues")!=std::string::npos);assert(std::filesystem::file_size(longDir/"raw.wav")==44+5760000*3);assert(std::filesystem::file_size(longDir/"wet.wav")==44+5760000*6);
 // Checkpoint makes an odd-length mono file readable before final close.
 studio::Wav24 w;auto check=dir/"checkpoint.wav";assert(w.open(check.string(),48000,1));unsigned char a[3]={1,2,3};assert(w.write(a,3));assert(w.checkpoint());assert(std::filesystem::file_size(check)==48);assert(w.write(a,3));assert(w.close());assert(std::filesystem::file_size(check)==50);
 studio::Wav24 protect;assert(!protect.open(check.string(),48000,1));assert(std::filesystem::file_size(check)==50);
 std::filesystem::remove_all(dir);
}
