package com.mobilepilot.agent;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.inspector.WindowInspector;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

/** Only for a fresh CI emulator. Exercise the actual consent dialog and native media setup.
 * The gateway is either a closed port on loopback or a local test peer. No cloud account, real data or network is required. */
public final class StartupSmoke extends Instrumentation {
    private MainActivity main;
    @Override public void onCreate(Bundle options) {super.onCreate(options);start();}
    private void await(String label,long ms,BooleanSupplier condition) {
        long end=SystemClock.elapsedRealtime()+ms;
        AtomicBoolean done=new AtomicBoolean();
        do{
            runOnMainSync(()->done.set(condition.getAsBoolean()));
            if(done.get())return;
            SystemClock.sleep(100);
        }while(SystemClock.elapsedRealtime()<end);
        throw new AssertionError(label);
    }
    private void connectTestPeer(){
        try(LoopbackVoice peer=new LoopbackVoice(getTargetContext())){
            runOnMainSync(()->{
                UniversalLiveService s=UniversalLiveService.instance;
                s.offline.close();
                s.phoneSpeech=false;
                s.muted=false;
                // Reconnect within the test's already authorized voice + task images session.
                // This interceptor answers requests locally. No production networking changes.
                s.gateway=new OpenAIClient(s.client.newBuilder().addInterceptor(peer).build(),
                    s.h,"https://127.0.0.1:65533","simulated-pairing-token-only-for-testing");
                s.live=new OpenAILive(s,true);
                s.live.start();
            });
            await("Live connected to local peer",18000,()->{
                UniversalLiveService s=UniversalLiveService.instance;
                return s!=null&&(s.voiceStatus.startsWith("Live voice")||s.phoneSpeech);
            });
            SystemClock.sleep(650);
            runOnMainSync(()->{
                UniversalLiveService s=UniversalLiveService.instance;
                if(!s.active()||s.live==null||!s.voiceStatus.startsWith("Live voice"))
                    throw new AssertionError("No Live session, status "+s.voiceStatus);
                s.changeMute(true);
                if(!s.muted)throw new AssertionError("Mute failed");
                s.changeMute(false);
                s.edit(true);
                if(!s.muted||!s.editing())throw new AssertionError("Type failed to mute");
                s.session.cancelTyping();s.edit(false);
                if(s.muted)throw new AssertionError("Mic failed to resume");
            });
            if(!peer.send("session.closed"))throw new AssertionError("Session close failed");
            await("Fallback after remote close",6000,()->{
                UniversalLiveService s=UniversalLiveService.instance;
                return s!=null&&s.live==null&&s.active()&&s.phoneSpeech
                    &&s.voiceStatus.contains("Live session ended")&&s.pointer.isAttachedToWindow();
            });
            Log.i("PilotTest","Local WebRTC answer, data channel, Mute, Type and remote close passed");
        }
    }
    private void startSession(boolean audio,boolean video) {
        Log.i("PilotTest","Start audio="+audio+" video="+video);
        runOnMainSync(()->{
            main.mode.setSelection(6);
            main.gateway.site.setText("https://127.0.0.1:65533");
            main.gateway.secret.setText("simulated-pairing-token-only-for-testing");
            main.gateway.live.setChecked(audio);
            main.gateway.video.setChecked(video);
            main.chosen.clear();main.chosen.add("com.android.deskclock");
            main.startLive();
        });
        await("Start dialog",4500,()->{
            for(View root:WindowInspector.getGlobalWindowViews()){
                View button=root.findViewById(android.R.id.button1);
                if(button!=null&&button.isShown()){button.performClick();return true;}
            }
            return false;
        });
        await("pointer stays attached",8000,()->{
            UniversalLiveService s=UniversalLiveService.instance;
            return s!=null&&s.active()&&s.pointer!=null&&s.pointer.isAttachedToWindow();
        });
        await("Android speech fallback",30000,()->{
            UniversalLiveService s=UniversalLiveService.instance;
            return s!=null&&s.active()&&s.phoneSpeech&&s.live==null;
        });
        SystemClock.sleep(700);
        runOnMainSync(()->{
            UniversalLiveService s=UniversalLiveService.instance;
            if(s==null||!s.active()||!s.pointer.isAttachedToWindow())throw new AssertionError("session ended early");
            Log.i("PilotTest","Voice status "+s.voiceStatus);
            if(audio?!s.voiceStatus.contains("Cannot reach the HTTPS gateway"):!s.voiceStatus.equals("Android speech"))
                throw new AssertionError("Unexpected gateway or media status");
        });
        if(video)connectTestPeer();
        runOnMainSync(()->{
            UniversalLiveService s=UniversalLiveService.instance;
            s.toggleControls();s.edit(true);
            if(!s.editing())throw new AssertionError("Type not available");
            s.session.cancelTyping();s.edit(false);
            s.stopTask();s.stopSelf();
        });
        await("Session stopped",6000,()->UniversalLiveService.instance==null);
        Log.i("PilotTest","Pass audio="+audio+" video="+video);
    }
    @Override public void onStart(){
        Bundle result=new Bundle();
        try{
            if(!android.os.Build.HARDWARE.matches("ranchu|goldfish"))throw new AssertionError("AVD only");
            main=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            await("Connected device control and foreground activity",20000,()->PilotService.instance!=null&&main.hasWindowFocus());
            startSession(false,false);
            startSession(true,false);
            startSession(true,true);
            result.putString("status","pilot_startup_passed");
            finish(Activity.RESULT_OK,result);
        }catch(Throwable t){
            Log.e("PilotTest","Startup check failed",t);
            result.putString("status","pilot_startup_failed "+t.getClass().getSimpleName());
            finish(Activity.RESULT_CANCELED,result);
        }
    }
}
