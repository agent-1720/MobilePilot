package com.mobilepilot.agent;

import android.os.SystemClock;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.JSONObject;
import org.webrtc.*;
import okhttp3.Call;

/** WebRTC microphone and optional task-only frames. Never execute assistant speech or remote tool calls. */
final class OpenAILive implements PeerConnection.Observer,DataChannel.Observer {
    private final UniversalLiveService v;
    private final boolean video;
    private PeerConnectionFactory factory;
    private PeerConnection pc;
    private AudioSource mic;
    private AudioTrack audio;
    private VideoSource frames;
    private VideoTrack track;
    private DataChannel events;
    private Call exchange;
    private boolean closed,ready,offered;
    private long started;
    private String activeId="";
    private final LiveUtterance turn=new LiveUtterance();
    private final Runnable timeout=()->fallback("Live connection timed out");
    private final Runnable commit=this::commit;
    private final Runnable stalled=()->fallback("Live audio disconnected");
    OpenAILive(UniversalLiveService v,boolean video){this.v=v;this.video=video;}

    void start(){
        try{
            PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(v.getApplicationContext())
                .setEnableInternalTracer(false).createInitializationOptions());
            PeerConnectionFactory.Builder builder=PeerConnectionFactory.builder();
            if(video)builder.setVideoEncoderFactory(new SoftwareVideoEncoderFactory());
            factory=builder.createPeerConnectionFactory();
            PeerConnection.RTCConfiguration config=new PeerConnection.RTCConfiguration(Collections.emptyList());
            config.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
            pc=factory.createPeerConnection(config,this);
            if(pc==null)throw new IllegalStateException();
            pc.setAudioPlayout(false);pc.setAudioRecording(false);
            mic=factory.createAudioSource(new MediaConstraints());
            audio=factory.createAudioTrack("pilot-mic",mic);audio.setEnabled(false);
            pc.addTrack(audio,Collections.singletonList("pilot"));
            if(video){
                frames=factory.createVideoSource(true);frames.getCapturerObserver().onCapturerStarted(true);
                track=factory.createVideoTrack("pilot-task",frames);
                pc.addTransceiver(track,new RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_ONLY));
            }
            events=pc.createDataChannel("oai-events",new DataChannel.Init());events.registerObserver(this);
            pc.createOffer(new SDP(true),new MediaConstraints());
            v.h.postDelayed(timeout,22000);
        }catch(RuntimeException|LinkageError e){fallback("Live audio setup unavailable");}
    }
    private void post(Runnable job){v.h.post(()->{
        if(closed||!v.running||v.live!=this)return;
        if(!v.active()){v.stopSelf();return;}
        try{job.run();}catch(RuntimeException|LinkageError e){fallback("Live audio interrupted");}
    });}
    private final class SDP implements SdpObserver {
        final boolean local;
        SDP(boolean local){this.local=local;}
        public void onCreateSuccess(SessionDescription s){post(()->pc.setLocalDescription(new SDP(true),s));}
        public void onSetSuccess(){if(local)post(()->{if(pc.iceGatheringState()==PeerConnection.IceGatheringState.COMPLETE)offer();});}
        public void onCreateFailure(String reason){post(()->fallback("Could not create voice session"));}
        public void onSetFailure(String reason){post(()->fallback("Voice connection rejected"));}
    }
    private void offer(){
        if(offered||pc.getLocalDescription()==null)return;
        offered=true;
        exchange=v.gateway.post("live",UniversalActions.obj("sdp",pc.getLocalDescription().description),(result,error,retry)->{
            if(closed||!v.active())return;
            if(result==null){fallback(error);return;}
            String answer=result.optString("sdp");
            if(!answer.startsWith("v=0")){fallback("Missing Live answer");return;}
            pc.setRemoteDescription(new SDP(false),new SessionDescription(SessionDescription.Type.ANSWER,answer));
        });
    }
    public void onIceGatheringChange(PeerConnection.IceGatheringState s){
        if(s==PeerConnection.IceGatheringState.COMPLETE)post(this::offer);
    }
    public void onIceConnectionChange(PeerConnection.IceConnectionState s){post(()->{
        if(s==PeerConnection.IceConnectionState.FAILED){fallback("Live network failed");return;}
        v.h.removeCallbacks(stalled);
        if(s==PeerConnection.IceConnectionState.DISCONNECTED)v.h.postDelayed(stalled,4500);
    });}
    public void onSignalingChange(PeerConnection.SignalingState s){}
    public void onIceConnectionReceivingChange(boolean yes){}
    public void onIceCandidate(IceCandidate c){}
    public void onIceCandidatesRemoved(IceCandidate[] cs){}
    public void onAddStream(MediaStream m){}
    public void onRemoveStream(MediaStream m){}
    public void onAddTrack(RtpReceiver r,MediaStream[] streams){}
    public void onDataChannel(DataChannel d){}
    public void onRenegotiationNeeded(){}
    public void onBufferedAmountChange(long previous){}
    public void onStateChange(){post(()->{if(events.state()==DataChannel.State.CLOSED)fallback("Live channel closed");});}
    public void onMessage(DataChannel.Buffer b){
        if(b.binary||b.data.remaining()>65536)return;
        String raw=StandardCharsets.UTF_8.decode(b.data).toString();
        try{JSONObject e=new JSONObject(raw);post(()->receive(e));}catch(Exception ignored){}
    }
    private void receive(JSONObject e){
        String type=e.optString("type");
        if(type.equals("session.started")){
            if(ready)return;
            ready=true;started=SystemClock.elapsedRealtime();v.h.removeCallbacks(timeout);
            syncMic();v.say(v.muted?"Live · muted":"Live · listening");return;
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
        if(events!=null&&events.state()==DataChannel.State.OPEN)
            events.send(new DataChannel.Buffer(ByteBuffer.wrap(o.toString().getBytes(StandardCharsets.UTF_8)),false));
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
        if(!ready||closed)return;
        boolean on=v.active()&&!v.muted&&!v.editing();
        audio.setEnabled(on);pc.setAudioRecording(on);
    }
    boolean wantsFrame(){return ready&&!closed&&video&&!v.muted&&v.active()&&!v.editing()&&v.planner.active()&&v.planner.communication==null;}
    void image(byte[] yuv,int width,int height){
        if(!wantsFrame())return;
        VideoFrame f=new VideoFrame(new NV21Buffer(yuv,width,height,null),0,System.nanoTime());
        try{frames.getCapturerObserver().onFrameCaptured(f);}finally{f.release();}
    }
    void fallback(String reason){
        if(closed)return;
        close();v.live=null;v.phoneSpeech=true;
        if(!v.running||!v.active())return;
        v.showResult(reason+" · switching to Android speech. Type is available.");
        if(!v.muted&&!v.editing())v.offline.restart();
    }
    void close(){
        if(closed)return;closed=true;reset();
        v.h.removeCallbacks(timeout);v.h.removeCallbacks(stalled);
        if(exchange!=null)exchange.cancel();
        try{
            if(audio!=null)audio.setEnabled(false);
            if(pc!=null)pc.setAudioRecording(false);
            if(ready)send(UniversalActions.obj("type","session.close"));
        }catch(RuntimeException ignored){}
        // Release recording immediately. Do not wait for remote usage accounting on user stop.
        if(events!=null){events.unregisterObserver();events.dispose();}
        if(pc!=null){pc.close();pc.dispose();}
        if(audio!=null)audio.dispose();
        if(mic!=null)mic.dispose();
        if(track!=null)track.dispose();
        if(frames!=null){frames.getCapturerObserver().onCapturerStopped();frames.dispose();}
        if(factory!=null)factory.dispose();
    }
}
