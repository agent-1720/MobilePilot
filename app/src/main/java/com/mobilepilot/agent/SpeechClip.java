package com.mobilepilot.agent;

import java.nio.*;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;

/** 16 kHz mono PCM. Keep 200 ms of pre-roll and discard overlong utterances. */
final class SpeechClip {
    private final byte[] pre=new byte[6400];
    private final ByteArrayOutputStream clip=new ByteArrayOutputStream();
    private int voiced,quiet;
    private boolean overflow;
    private double floor=75;
    boolean speaking(){return clip.size()>0;}
    void reset(){
        clip.reset();voiced=quiet=0;overflow=false;Arrays.fill(pre,(byte)0);
    }
    byte[] accept(byte[] frame){
        long power=0;
        for(int i=0;i<frame.length;i+=2){
            int s=(frame[i]&255)|(frame[i+1]<<8);power+=(long)s*s;
        }
        double rms=Math.sqrt(power/(frame.length/2.0));
        boolean loud=rms>Math.max(240,3.3*floor);
        if(!speaking()){
            System.arraycopy(pre,frame.length,pre,0,pre.length-frame.length);
            System.arraycopy(frame,0,pre,pre.length-frame.length,frame.length);
            if(!loud){voiced=0;floor=.95*floor+.05*rms;return null;}
            if(++voiced==2)clip.write(pre,0,pre.length);
            return null;
        }
        if(loud){voiced++;quiet=0;}else quiet++;
        if(clip.size()>=32000*20)overflow=true;
        if(!overflow)clip.write(frame,0,frame.length);
        if(quiet<12)return null;
        byte[] result=overflow?new byte[0]:voiced>=3?wav(clip.toByteArray()):null;
        reset();return result;
    }
    static byte[] wav(byte[] pcm){
        ByteBuffer b=ByteBuffer.allocate(44+pcm.length).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x46464952).putInt(36+pcm.length).putInt(0x45564157).putInt(0x20746d66)
         .putInt(16).putShort((short)1).putShort((short)1).putInt(16000).putInt(32000)
         .putShort((short)2).putShort((short)16).putInt(0x61746164).putInt(pcm.length).put(pcm);
        return b.array();
    }
}
