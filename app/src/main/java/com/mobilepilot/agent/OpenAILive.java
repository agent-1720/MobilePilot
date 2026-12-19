package com.mobilepilot.agent;

import android.content.*;
import android.os.*;
import org.json.JSONObject;
import okhttp3.Call;
import static com.mobilepilot.agent.LiveMediaProtocol.*;

/** Owns the session, HTTPS exchange and speech turns. WebRTC runs in a separate bound process. */
final class OpenAILive implements ServiceConnection {
    private final UniversalLiveService v;
    private final boolean video;
    private final Messenger inbox=new Messenger(new Handler(Looper.getMainLooper(),this::onMedia));
    private Messenger remote;
    private Call exchange;
    private boolean closed,ready,requested,inFlight;
    private long started;
    private String activeId="";
    private final LiveUtterance turn=new LiveUtterance();
    private final Runnable timeout=()->fallback("Live connection timed out");
    private final Runnable commit=this::commit;
    OpenAILive(UniversalLiveService v,boolean video){this.v=v;this.video=video;}

    void start(){
        v.voiceStatus="Starting Live";
        v.h.postDelayed(timeout,22000);
        try{
            requested=true;
            if(!v.bindService(new Intent(v,LiveMediaService.class),this,Context.BIND_AUTO_CREATE))
                fallback("Live media unavailable");
        }catch(RuntimeException e){fallback("Could not start Live media");}
    }
    private boolean current(){return !closed&&v.running&&v.live==this;}
    @Override public void onServiceConnected(ComponentName name,IBinder binder){
        if(!current())return;
        if(!v.active()){v.stopSelf();return;}
        remote=new Messenger(binder);
        Bundle config=new Bundle();config.putBoolean("video",video);
        transmit(START,config);
    }
    @Override public void onNullBinding(ComponentName name){fallback("Live media unavailable");}
    @Override public void onBindingDied(ComponentName name){fallback("Live media stopped");}
    @Override public void onServiceDisconnected(ComponentName name){fallback("Live media disconnected");}

    private void transmit(int what,Bundle data){
        if(remote==null)return;
        Message m=Message.obtain(null,what);m.replyTo=inbox;
        if(data!=null)m.setData(data);
        try{remote.send(m);}
        catch(RemoteException|RuntimeException e){if(!closed)fallback("Live connection lost");}
    }
    private boolean onMedia(Message m){
        if(!current()||m.sendingUid!=android.os.Process.myUid())return true;
        if(!v.active()){v.stopSelf();return true;}
        String value=m.getData().getString("value","");
        try{
            switch(m.what){
                case OFFER:exchange(value);break;
                case INPUT:receive(new JSONObject(value));break;
                case FAILED:fallback(value);break;
                case FRAME_DONE:inFlight=false;break;
            }
        }catch(Exception e){fallback("Live connection interrupted");}
        return true;
    }
    private void exchange(String sdp){
        if(exchange!=null)return;
        if(!sdp.startsWith("v=0")||sdp.length()>MAX_SDP){fallback("Invalid Live offer");return;}
        v.voiceStatus="Connecting Live";
        v.liveOfferCreated=true;
        exchange=v.gateway.post("live",UniversalActions.obj("sdp",sdp),(result,error,retry)->{
            if(!current()||!v.active())return;
            if(result==null){fallback(error);return;}
            String answer=result.optString("sdp");
            if(!answer.startsWith("v=0")||answer.length()>MAX_SDP){fallback("Missing Live answer");return;}
            Bundle data=new Bundle();data.putString("sdp",answer);
            transmit(ANSWER,data);
        });
    }
    private void receive(JSONObject e){
        String type=e.optString("type");
        if(type.equals("session.started")){
            if(ready)return;
            ready=true;started=SystemClock.elapsedRealtime();v.h.removeCallbacks(timeout);
            v.voiceStatus=video?"Live voice + task images":"Live voice";syncMic();if(current())v.say(v.muted?"Live · muted":"Live · listening");return;
        }
        if(type.equals("error")||type.equals("session.error")||type.equals("session.closed")){
            fallback("Live session ended");return;
        }
        if(!ready||v.muted||v.editing())return;
        if(type.equals("session.delegation.created")){
            JSONObject d=e.optJSONObject("delegation");
            if(d==null||!"client".equals(d.optString("target")))return;
            if(turn.pending()){turn.delegation=d.optString("id");schedule();}
            else if(!activeId.isEmpty()&&v.planner.active())comment(d.optString("id"),"Device is working on this request.");
            else {
                String id=d.optString("id");turn.delegation=id;
                v.h.postDelayed(()->{if(!turn.pending()&&turn.delegation.equals(id))turn.clear();},1200);
            }
            return;
        }
        if(!type.equals("session.input_transcript.delta"))return;
        boolean first=!turn.pending();
        if(!turn.accept(e.optString("event_id"),e.optString("delta"),e.optLong("start_ms",-1),e.optLong("end_ms",-1)))return;
        if(first){activeId="";v.session.speechStart();}
        String line=turn.line();
        if(line.length()>500){reset();v.session.interrupt("Command too long");return;}
        if(LiveUtterance.stop(line)){reset();v.session.typed(line);return;}
        v.say("Heard · "+UniversalActions.clean(line,88));schedule();
    }
    private void schedule(){
        v.h.removeCallbacks(commit);
        v.h.postDelayed(commit,turn.incomplete()?4200:turn.delegation.isEmpty()?1600:750);
    }
    private void commit(){
        if(closed||!v.active()||v.muted||v.editing()||!turn.pending())return;
        if(!turn.executable()){
            turn.clear();v.session.interrupt("Listening");
            v.showResult("No complete device instruction · repeat or use Type");return;
        }
        String line=turn.line();activeId=turn.delegation;turn.clear();v.session.typed(line);
    }
    private void send(JSONObject o){
        Bundle b=new Bundle();b.putString("event",o.toString());transmit(EVENT,b);
    }
    private void comment(String id,String text){
        if(!id.isEmpty())send(UniversalActions.obj("type","session.commentary.append","delegation_id",id,"content",text));
    }
    void finished(){
        if(!closed&&ready&&!activeId.isEmpty())comment(activeId,"The device has ended this task. The local status is displayed on the phone. Do not repeat it.");
        activeId="";
    }
    void reset(){
        v.h.removeCallbacks(commit);activeId="";
        turn.discard(ready?SystemClock.elapsedRealtime()-started:-1);
    }
    void syncMic(){
        reset();
        if(!ready||!current())return;
        Bundle b=new Bundle();b.putBoolean("on",v.active()&&!v.muted&&!v.editing());
        transmit(MIC,b);
    }
    boolean wantsFrame(){
        return ready&&current()&&video&&!inFlight&&!v.muted&&v.active()&&!v.editing()
            &&v.planner.active()&&v.planner.communication==null;
    }
    void image(byte[] yuv,int width,int height){
        if(!wantsFrame()||!validImage(width,height,yuv.length))return;
        Bundle b=new Bundle();b.putByteArray("frame",yuv);b.putInt("width",width);b.putInt("height",height);
        inFlight=true;transmit(IMAGE,b);
    }
    void fallback(String reason){
        if(!current())return;
        boolean interrupted=turn.pending();
        close();v.live=null;v.phoneSpeech=true;
        if(!v.active())return;
        if(interrupted&&!v.editing())v.session.interrupt("Live input cancelled");
        v.voiceStatus="Android speech · "+reason;
        v.showResult(reason+" · switching to Android speech. Type is available.");
        if(!v.muted&&!v.editing())v.offline.restart();
    }
    void close(){
        if(closed)return;
        closed=true;reset();v.h.removeCallbacks(timeout);
        if(exchange!=null)exchange.cancel();
        if(remote!=null){
            if(ready){
                Bundle off=new Bundle();off.putBoolean("on",false);transmit(MIC,off);
                send(UniversalActions.obj("type","session.close"));
            }
            transmit(STOP,null);remote=null;
        }
        if(requested)try{v.unbindService(this);}catch(IllegalArgumentException ignored){}
        requested=false;
    }
}
