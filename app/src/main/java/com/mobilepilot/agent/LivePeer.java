package com.mobilepilot.agent;

import android.os.Handler;
import android.os.Looper;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import org.json.JSONObject;
import org.webrtc.*;
import org.webrtc.audio.JavaAudioDeviceModule;
import static com.mobilepilot.agent.LiveMediaProtocol.*;

/** Native objects and callbacks stay in :live_media. All peer mutations run on its main looper. */
final class LivePeer implements PeerConnection.Observer, DataChannel.Observer {
    private final LiveMediaService host;
    private final Handler h=new Handler(Looper.getMainLooper());
    private static boolean initialized;
    private PeerConnectionFactory factory;
    private JavaAudioDeviceModule device;
    private PeerConnection pc;
    private AudioSource source;
    private AudioTrack audio;
    private VideoSource frames;
    private VideoTrack track;
    private DataChannel events;
    private boolean offered,recording,closed;
    private final Runnable stalled=()->error("Live audio disconnected");
    LivePeer(LiveMediaService host){this.host=host;}
    private void post(Runnable r){host.post(this,r);}
    private void error(String why){post(()->host.failure(why));}

    void start(boolean video){
        if(!initialized){
            PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions
                .builder(host.getApplicationContext()).setEnableInternalTracer(false).createInitializationOptions());
            initialized=true;
        }
        device=JavaAudioDeviceModule.builder(host.getApplicationContext())
            .setAudioRecordErrorCallback(new JavaAudioDeviceModule.AudioRecordErrorCallback(){
                public void onWebRtcAudioRecordInitError(String ignored){error("Live microphone unavailable");}
                public void onWebRtcAudioRecordStartError(JavaAudioDeviceModule.AudioRecordStartErrorCode code,String ignored){
                    error("Live microphone could not start");
                }
                public void onWebRtcAudioRecordError(String ignored){error("Live recording interrupted");}
            }).createAudioDeviceModule();
        // Silence the local audio device and track until Live accepts the session.
        device.setMicrophoneMute(true);
        device.setSpeakerMute(true);
        PeerConnectionFactory.Builder builder=PeerConnectionFactory.builder().setAudioDeviceModule(device);
        // Creating a Unified Plan offer queries codec capabilities in both directions.
        // No video source or track is created without image sharing consent.
        builder.setVideoEncoderFactory(new SoftwareVideoEncoderFactory())
            .setVideoDecoderFactory(new SoftwareVideoDecoderFactory());
        factory=builder.createPeerConnectionFactory();
        PeerConnection.RTCConfiguration config=new PeerConnection.RTCConfiguration(Collections.emptyList());
        config.sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN;
        pc=factory.createPeerConnection(config,this);
        if(pc==null)throw new IllegalStateException();
        source=factory.createAudioSource(new MediaConstraints());
        audio=factory.createAudioTrack("pilot-mic",source);
        audio.setEnabled(false);
        pc.addTrack(audio,Collections.singletonList("pilot"));
        if(video){
            frames=factory.createVideoSource(true);
            frames.getCapturerObserver().onCapturerStarted(true);
            track=factory.createVideoTrack("pilot-task",frames);
            pc.addTransceiver(track,new RtpTransceiver.RtpTransceiverInit(RtpTransceiver.RtpTransceiverDirection.SEND_ONLY));
        }
        events=pc.createDataChannel("oai-events",new DataChannel.Init());
        events.registerObserver(this);
        pc.createOffer(new SDP(true),new MediaConstraints());
    }
    private final class SDP implements SdpObserver {
        final boolean local;
        SDP(boolean local){this.local=local;}
        public void onCreateSuccess(SessionDescription s){post(()->pc.setLocalDescription(new SDP(true),s));}
        public void onSetSuccess(){if(local)post(()->{if(pc.iceGatheringState()==PeerConnection.IceGatheringState.COMPLETE)offer();});}
        public void onCreateFailure(String reason){error("Could not create voice session");}
        public void onSetFailure(String reason){error("Voice connection rejected");}
    }
    private void offer(){
        if(offered)return;
        SessionDescription desc=pc.getLocalDescription();
        if(desc==null)return;
        if(desc.description.length()>MAX_SDP){host.failure("Live offer too large");return;}
        offered=true;
        host.respond(OFFER,desc.description);
    }
    void answer(String sdp){
        if(!offered||!sdp.startsWith("v=0")||sdp.length()>MAX_SDP){host.failure("Invalid Live answer");return;}
        pc.setRemoteDescription(new SDP(false),new SessionDescription(SessionDescription.Type.ANSWER,sdp));
    }
    void microphone(boolean on){
        if(recording==on)return;
        recording=on;
        if(!on)device.setMicrophoneMute(true);
        audio.setEnabled(on);
        if(on)device.setMicrophoneMute(false);
    }
    void image(byte[] yuv,int w,int height){
        if(!recording||frames==null||yuv==null||!validImage(w,height,yuv.length))return;
        VideoFrame f=new VideoFrame(new NV21Buffer(yuv,w,height,null),0,System.nanoTime());
        try{frames.getCapturerObserver().onFrameCaptured(f);}finally{f.release();}
    }
    void send(String raw){
        if(events!=null&&events.state()==DataChannel.State.OPEN)
            events.send(new DataChannel.Buffer(ByteBuffer.wrap(raw.getBytes(StandardCharsets.UTF_8)),false));
    }
    public void onIceGatheringChange(PeerConnection.IceGatheringState s){
        if(s==PeerConnection.IceGatheringState.COMPLETE)post(this::offer);
    }
    public void onIceConnectionChange(PeerConnection.IceConnectionState s){post(()->{
        if(s==PeerConnection.IceConnectionState.FAILED){host.failure("Live network failed");return;}
        h.removeCallbacks(stalled);
        if(s==PeerConnection.IceConnectionState.DISCONNECTED)h.postDelayed(stalled,4500);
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
    public void onStateChange(){post(()->{if(events.state()==DataChannel.State.CLOSED)host.failure("Live channel closed");});}
    public void onMessage(DataChannel.Buffer b){
        if(b.binary||b.data.remaining()>65536)return;
        String raw=StandardCharsets.UTF_8.decode(b.data).toString();
        try{if(incoming(new JSONObject(raw).optString("type")))post(()->host.respond(INPUT,raw));}
        catch(org.json.JSONException ignored){}
    }
    private static void safely(Runnable release){
        try{release.run();}catch(RuntimeException|LinkageError ignored){}
    }
    void close(){
        if(closed)return;
        closed=true;h.removeCallbacks(stalled);
        if(audio!=null)safely(()->audio.setEnabled(false));
        if(device!=null)safely(()->device.setMicrophoneMute(true));
        if(events!=null){
            safely(events::unregisterObserver);
            safely(events::dispose);
        }
        if(frames!=null)safely(()->frames.getCapturerObserver().onCapturerStopped());
        if(pc!=null)safely(pc::dispose);
        if(audio!=null)safely(audio::dispose);
        if(source!=null)safely(source::dispose);
        if(track!=null)safely(track::dispose);
        if(frames!=null)safely(frames::dispose);
        if(factory!=null)safely(factory::dispose);
        if(device!=null)safely(device::release);
    }
}
