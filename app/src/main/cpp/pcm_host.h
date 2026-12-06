#pragma once
#include <stdint.h>
#ifdef __cplusplus
extern "C" {
#endif
/* Public C ABI, independent of any recorder or Android microphone. Version 1.
 * Create/destroy outside realtime callback; one processing thread per instance.
 * Parameters passed by value through the pointed struct, immutable for each call.
 * Input mono, output interleaved stereo, distinct buffers, 1..8192 frames.
 */
typedef struct ATParams {
 uint32_t version;
 int32_t enabled,key,scale,classic;
 float amount,retune_ms,humanize,flex,vibrato;
 float comp,space,echo,tone,bpm,duck,warmth;
} ATParams;
typedef struct ATTelemetry {float hz,target_midi,cents_error,confidence,output_midi;} ATTelemetry;
uint32_t at_api_version(void);
void* at_create(uint32_t sample_rate);
void at_destroy(void* instance);
uint32_t at_latency(const void* instance);
int32_t at_process(void* instance,const float* input,float* stereo,uint32_t frames,const ATParams* params,ATTelemetry* telemetry);
#ifdef __cplusplus
}
#endif
