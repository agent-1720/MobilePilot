package com.mobilepilot.agent;

/** The media process gets SDP and only opt-in, downsampled task frames. No gateway credential. */
final class LiveMediaProtocol {
    static final int START=1, ANSWER=2, MIC=3, IMAGE=4, EVENT=5, STOP=6;
    static final int OFFER=7, INPUT=8, FAILED=9, FRAME_DONE=10;
    static final int MAX_SDP=65536, MAX_IMAGE=512*1024;
    static boolean validImage(int w,int h,int bytes){
        return w>0&&h>0&&(w&1)==0&&(h&1)==0&&w<=2048&&h<=2048&&
            bytes<=MAX_IMAGE&&bytes==w*h*3/2;
    }
    static boolean incoming(String type){
        return "session.input_transcript.delta".equals(type)||"session.delegation.created".equals(type)
            ||"session.started".equals(type)||"session.closed".equals(type)||"session.error".equals(type)
            ||"error".equals(type);
    }
    private LiveMediaProtocol(){}
}
