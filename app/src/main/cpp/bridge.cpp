#include <jni.h>
#include <whisper.h>
#include <string>
#include <vector>
extern "C" JNIEXPORT jlong JNICALL Java_com_mobilepilot_agent_LiveVoiceService_loadModel(JNIEnv* e,jobject,jstring path){
const char* p=e->GetStringUTFChars(path,nullptr); auto cfg=whisper_context_default_params();cfg.use_gpu=false;auto* ctx=whisper_init_from_file_with_params(p,cfg);e->ReleaseStringUTFChars(path,p);return reinterpret_cast<jlong>(ctx);}
extern "C" JNIEXPORT jstring JNICALL Java_com_mobilepilot_agent_LiveVoiceService_decode(JNIEnv* e,jobject,jlong ptr,jshortArray audio){
auto* ctx=reinterpret_cast<whisper_context*>(ptr);if(!ctx)return nullptr;int n=e->GetArrayLength(audio);std::vector<jshort> pcm(n);e->GetShortArrayRegion(audio,0,n,pcm.data());std::vector<float> samples(n);for(int i=0;i<n;i++)samples[i]=pcm[i]/32768.f;
auto p=whisper_full_default_params(WHISPER_SAMPLING_GREEDY);p.n_threads=4;p.language="en";p.translate=false;p.no_context=true;p.no_timestamps=true;p.print_progress=false;p.print_realtime=false;p.print_timestamps=false;p.temperature_inc=0;p.initial_prompt="Open WhatsApp. Open Instagram. Open YouTube. Open Calculator. Go to the second chat. Stop listening.";p.audio_ctx=256;
if(whisper_full(ctx,p,samples.data(),n)!=0)return nullptr;std::string s;for(int i=0;i<whisper_full_n_segments(ctx);i++)s+=whisper_full_get_segment_text(ctx,i);return e->NewStringUTF(s.c_str());}
extern "C" JNIEXPORT void JNICALL Java_com_mobilepilot_agent_LiveVoiceService_freeModel(JNIEnv*,jobject,jlong ptr){if(ptr)whisper_free(reinterpret_cast<whisper_context*>(ptr));}
