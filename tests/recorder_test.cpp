#include "../app/src/main/cpp/take_recorder.hpp"
#include <cassert>
#include <filesystem>
#include <fstream>
#include <vector>
int main(){
 auto dir=std::filesystem::temp_directory_path()/"autotune_rec_test";std::filesystem::create_directories(dir);
 studio::Recorder r;assert(r.start(dir.string(),48000));
 studio::Frame b[128];for(auto& x:b)x={.25f,.125f,-.125f};
 for(int k=0;k<100;k++)r.push(b,128);
 auto result=r.stop();assert(result.find("12800 frames")!=std::string::npos);assert(result.find("0 perdues")!=std::string::npos);
 for(auto n:{"raw.wav","wet.wav"}){auto p=dir/n;std::ifstream in(p,std::ios::binary);std::vector<unsigned char> d((std::istreambuf_iterator<char>(in)),{});assert(d.size()==44+12800*(n[0]=='r'?3:6));assert(d[0]=='R'&&d[8]=='W'&&d[34]==24);assert(d[22]==(n[0]=='r'?1:2));}
 std::filesystem::remove_all(dir);
}
