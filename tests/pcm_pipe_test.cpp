#include "../app/src/main/cpp/pcm_pipe.hpp"
#include <cassert>
#include <cstdio>
int main(){studio::PcmPipe p;int16_t b[4];p.push(.5f,.5f);p.push(-1.f,-1.f);p.push(1.f,-1.f);assert(p.read(b,4)==3);assert(b[0]==16384&&b[1]==-32767&&b[2]==0);assert(p.read(b,4)==0);for(int i=0;i<33000;i++)p.push(.1f,.1f);assert(p.dropped()==232);puts("PCM mono conversion, FIFO and overrun test passed");}
