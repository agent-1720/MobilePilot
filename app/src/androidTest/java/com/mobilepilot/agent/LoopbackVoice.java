package com.mobilepilot.agent;

import android.content.Context;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import okio.Buffer;
import org.json.JSONObject;
import org.webrtc.*;

/** Test-only WebRTC answerer on the same emulator. No STUN, TURN, cloud key or real gateway. */
final class LoopbackVoice implements PeerConnection.Observer, Interceptor, AutoCloseable {
    private final PeerConnectionFactory factory;
    private final PeerConnection pc;
    private final CountDownLatch gathered=new CountDownLatch(1);
    private volatile DataChannel channel;
    private volatile boolean announced;
    LoopbackVoice(Context context){
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(context)
                .setEnableInternalTracer(false).createInitializationOptions());
        factory=PeerConnectionFactory.builder().setVideoEncoderFactory(new SoftwareVideoEncoderFactory())
                .setVideoDecoderFactory(new SoftwareVideoDecoderFactory()).createPeerConnectionFactory();
        pc=factory.createPeerConnection(new PeerConnection.RTCConfiguration(Collections.emptyList()),this);
        if(pc==null)throw new AssertionError("No loopback peer");
    }
    private static final class Result implements SdpObserver {
        final CountDownLatch done=new CountDownLatch(1);
        SessionDescription description;
        boolean failed;
        public void onCreateSuccess(SessionDescription d){description=d;done.countDown();}
        public void onSetSuccess(){done.countDown();}
        public void onCreateFailure(String ignored){failed=true;done.countDown();}
        public void onSetFailure(String ignored){failed=true;done.countDown();}
        SessionDescription complete() throws Exception{
            if(!done.await(5,TimeUnit.SECONDS)||failed)throw new IOException("Loopback SDP failed");
            return description;
        }
    }
    // Runs only on OkHttp's worker. Never call chain.proceed().
    @Override public Response intercept(Chain chain) throws IOException {
        try{
            Request r=chain.request();
            if(!"/api/pilot/live".equals(r.url().encodedPath()))throw new IOException("Unexpected operation");
            Buffer b=new Buffer();r.body().writeTo(b);
            String offer=new JSONObject(b.readUtf8()).getString("sdp");
            if(!offer.contains("m=audio")||!offer.contains("m=video"))throw new IOException("Missing tracks");
            Result remote=new Result(),create=new Result(),local=new Result();
            pc.setRemoteDescription(remote,new SessionDescription(SessionDescription.Type.OFFER,offer));
            remote.complete();
            pc.createAnswer(create,new MediaConstraints());
            pc.setLocalDescription(local,create.complete());
            local.complete();
            if(!gathered.await(5,TimeUnit.SECONDS))throw new IOException("Loopback ICE failed");
            String json=new JSONObject().put("sdp",pc.getLocalDescription().description).toString();
            return new Response.Builder().request(r).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(ResponseBody.create(json,MediaType.get("application/json"))).build();
        }catch(Exception e){throw new IOException("Emulated Live connection failed",e);}
    }
    public void onIceGatheringChange(PeerConnection.IceGatheringState s){
        if(s==PeerConnection.IceGatheringState.COMPLETE)gathered.countDown();
    }
    public void onDataChannel(DataChannel d){
        channel=d;
        d.registerObserver(new DataChannel.Observer(){
            public void onStateChange(){announce();}
            public void onBufferedAmountChange(long previous){}
            public void onMessage(DataChannel.Buffer b){}
        });
        announce();
    }
    private void announce(){
        if(!announced&&channel.state()==DataChannel.State.OPEN)announced=send("session.started");
    }
    boolean send(String type){
        byte[] data=("{\"type\":\""+type+"\"}").getBytes(StandardCharsets.UTF_8);
        return channel.send(new DataChannel.Buffer(ByteBuffer.wrap(data),false));
    }
    public void onIceConnectionChange(PeerConnection.IceConnectionState s){}
    public void onSignalingChange(PeerConnection.SignalingState s){}
    public void onIceConnectionReceivingChange(boolean yes){}
    public void onIceCandidate(IceCandidate c){}
    public void onIceCandidatesRemoved(IceCandidate[] cs){}
    public void onAddStream(MediaStream m){}
    public void onRemoveStream(MediaStream m){}
    public void onAddTrack(RtpReceiver r,MediaStream[] streams){}
    public void onRenegotiationNeeded(){}
    public void close(){
        if(channel!=null){channel.unregisterObserver();channel.dispose();}
        pc.dispose();factory.dispose();
    }
}
