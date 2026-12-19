package com.mobilepilot.agent;
import android.speech.*;
import android.os.Bundle;
class UniversalLiveService {
 boolean running=true,phoneSpeech=true,muted;
 UniversalLiveService h=this, mute=this,session=this;
 Runnable job;int calls;
 boolean active(){return running;}
 boolean editing(){return false;}
 void typed(String t){calls++;}
 void setText(String t){} void showResult(String t){} void say(String t){} void interrupt(String t){}
 void removeCallbacks(Runnable r){if(job==r)job=null;}
 void postDelayed(Runnable r,int ms){job=r;}
 void run(){Runnable r=job;job=null;r.run();}
}
public class LocalChecks{
 static int count;
 static void check(boolean ok){if(!ok)throw new AssertionError();count++;}
 public static void main(String[] args){
  UniversalLiveService v=new UniversalLiveService();LocalVoice voice=new LocalVoice(v);
  voice.restart();v.run();RecognitionListener old=SpeechRecognizer.listener;
  old.onPartialResults(new Bundle());check(v.calls==0);
  old.onResults(new Bundle());old.onResults(new Bundle());check(v.calls==1);
  v.run();old=SpeechRecognizer.listener;voice.close();old.onResults(new Bundle());check(v.calls==1&&v.job==null);
  voice.restart();v.run();SpeechRecognizer.listener.onError(13);v.run();check("en-US".equals(android.content.Intent.lang));
  SpeechRecognizer.listener.onError(13);check(v.muted&&v.job==null);
  v.muted=false;SpeechRecognizer.available=false;voice.restart();v.run();check(v.muted&&v.job==null);
  System.out.println(count+" simulated offline speech checks passed");
 }
}
