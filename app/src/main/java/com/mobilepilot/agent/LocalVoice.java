package com.mobilepilot.agent;

import android.content.Intent;
import android.os.Bundle;
import android.speech.*;
import java.util.ArrayList;

/** Main-thread, on-device recognition only. Never request the default network recognizer. */
final class LocalVoice {
    private final UniversalLiveService v;
    private SpeechRecognizer engine;
    private int epoch,failures;
    private String language="en-IN";
    private final Runnable listen=this::listen;
    LocalVoice(UniversalLiveService service){v=service;}
    void close(){
        epoch++;
        v.h.removeCallbacks(listen);
        SpeechRecognizer old=engine;engine=null;
        if(old!=null){try{old.cancel();}catch(Exception ignored){}try{old.destroy();}catch(Exception ignored){}}
    }
    void restart(){
        close();failures=0;
        if(v.local&&!v.muted)v.h.postDelayed(listen,180);
    }
    private void unavailable(String reason){
        close();v.muted=true;v.mute.setText("Mic on");v.showResult(reason+" · use Type or retry Mic on");
    }
    private void listen(){
        if(!v.running||!v.local||v.muted||v.editing())return;
        if(!v.active()){unavailable("Session locked or device control unavailable");return;}
        try{
            if(engine==null){
                if(!SpeechRecognizer.isOnDeviceRecognitionAvailable(v)){unavailable("Offline speech unavailable");return;}
                engine=SpeechRecognizer.createOnDeviceSpeechRecognizer(v);
            }
            final int token=++epoch;
            engine.setRecognitionListener(new RecognitionListener(){
                boolean valid(){return token==epoch&&v.active()&&!v.muted&&!v.editing();}
                void next(int delay){epoch++;v.h.postDelayed(listen,delay);}
                public void onReadyForSpeech(Bundle b){}
                public void onBeginningOfSpeech(){
                    if(valid())v.session.interrupt("Listening on device…");
                }
                public void onRmsChanged(float rms){}
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){}
                public void onEvent(int e,Bundle b){}
                public void onPartialResults(Bundle b){}
                public void onResults(Bundle b){
                    if(!valid())return;
                    ArrayList<String> lines=b==null?null:b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    failures=0;next(180);
                    if(lines!=null&&!lines.isEmpty()&&lines.get(0)!=null){
                        String text=lines.get(0).trim();
                        if(text.length()>500)v.say("Command too long");
                        else if(!text.isEmpty())v.session.typed(text);
                    }
                }
                public void onError(int code){
                    if(token!=epoch)return;
                    if(!valid()){close();return;}
                    if(code==6||code==7){failures=0;next(350);return;}
                    if((code==12||code==13)&&language.equals("en-IN")){language="en-US";next(250);return;}
                    if(code==12||code==13){unavailable("Install an English offline speech pack");return;}
                    if(code==8&&++failures<=2){next(1200*failures);return;}
                    unavailable("Offline speech error "+code);
                }
            });
            engine.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE,language)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,false));
        }catch(Exception e){unavailable("Offline recognition could not start");}
    }
}
