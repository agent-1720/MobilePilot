package com.mobilepilot.agent;

import android.os.SystemClock;
import android.media.*;
import okhttp3.*;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.json.JSONObject;

/** Only the current speech segment may dispatch a turn. */
final class GroqVoice {
    final UniversalLiveService v;
    final CloudBudget budget=new CloudBudget();
    volatile int epoch;
    private Call pending;
    int requests,limits;
    GroqVoice(UniversalLiveService service){v=service;}
    void cancel(){
        epoch++;
        if(pending!=null)pending.cancel();
        pending=null;
    }
    boolean valid(int token){return token==epoch&&v.active()&&!v.muted&&!v.editing();}
    void listen(){
        AudioRecord record=null;
        try{
            int min=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            record=new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(6400,min));
            if(!v.running)return;
            v.mic=record;record.startRecording();
            if(record.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException();
            v.connected=true;
            v.h.post(()->{if(v.active()){v.say("Listening · Groq");v.actions.startFrames();}});
            SpeechClip clip=new SpeechClip();byte[] frame=new byte[1600];int last=epoch;
            while(v.active()){
                if(v.muted){
                    record.stop();clip.reset();
                    while(v.active()&&v.muted)Thread.sleep(60);
                    if(!v.active())break;
                    record.startRecording();continue;
                }
                int token=epoch;
                int n=record.read(frame,0,frame.length);
                if(n<0)throw new IOException();
                if(last!=epoch||token!=epoch||v.muted){clip.reset();last=epoch;continue;}
                if(n!=frame.length)continue;
                boolean prior=clip.speaking();
                byte[] data=clip.accept(frame);
                if(!prior&&clip.speaking())v.h.post(()->{
                    if(valid(token)){
                        if(pending!=null)pending.cancel();
                        pending=null;
                        v.session.interrupt("Listening…");
                    }
                });
                if(data!=null)v.h.post(()->{if(valid(token))transcribe(data,token);});
            }
        }catch(Exception e){if(v.running)v.fail("Groq microphone unavailable");}
        finally{
            if(record!=null){try{record.stop();}catch(Exception ignored){}record.release();}
            v.mic=null;v.connected=false;
            v.h.post(()->{if(v.running)v.stopSelf();});
        }
    }
    void transcribe(byte[] wav,int token){
        if(wav.length==0){v.say("Command too long · speak for under 20 seconds");return;}
        long now=SystemClock.elapsedRealtime();
        if(budget.cooldown(now)>0){v.say("Voice cooldown · use Type");return;}
        v.say("Groq · transcribing");requests++;
        RequestBody form=new MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("model","whisper-large-v3-turbo")
            .addFormDataPart("response_format","json")
            .addFormDataPart("file","command.wav",RequestBody.create(wav,MediaType.get("audio/wav"))).build();
        Request req=new Request.Builder().url("https://api.groq.com/openai/v1/audio/transcriptions")
            .header("Authorization","Bearer "+v.planner.key).post(form).build();
        pending=v.client.newBuilder().callTimeout(15,TimeUnit.SECONDS).build().newCall(req);
        pending.enqueue(new Callback(){
            public void onFailure(Call c,IOException e){complete(c,0,"","");}
            public void onResponse(Call c,Response res){
                try(Response r=res){
                    String body=r.isSuccessful()?new JSONObject(r.body().string()).optString("text").trim():"";
                    complete(c,r.code(),r.header("Retry-After",""),body);
                }catch(Exception e){complete(c,0,"","");}
            }
            void complete(Call c,int code,String retry,String text){
                v.h.post(()->{
                    if(!valid(token)||pending!=c)return;
                    pending=null;
                    if(code==429){limits++;budget.limited(SystemClock.elapsedRealtime(),retry);v.say("Groq voice limit · use Type");return;}
                    if(code!=200){v.say(code==401?"Check Groq API key":"Groq speech error "+code+" · use Type");return;}
                    if(text.isEmpty()||text.length()>500){v.say("Repeat a short command");return;}
                    v.session.typed(text);
                });
            }
        });
    }
}
