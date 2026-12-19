package com.mobilepilot.agent;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;

/** Low-rate, downsampled image from an already authorized task frame. No camera access. */
final class LiveImage {
    private static int clamp(int v){return Math.max(0,Math.min(255,v));}
    static void convert(UniversalLiveService v,UniversalActions.Frame frame,int epoch){
        Bitmap decoded=null;
        try{
            byte[] data=Base64.decode(frame.jpeg,Base64.NO_WRAP);
            BitmapFactory.Options options=new BitmapFactory.Options();options.inSampleSize=2;
            decoded=BitmapFactory.decodeByteArray(data,0,data.length,options);
            if(decoded==null)return;
            int w=decoded.getWidth()&~1,h=decoded.getHeight()&~1;
            if(w<2||h<2)return;
            int[] line=new int[w];byte[] result=new byte[w*h*3/2];
            int uv=w*h;
            for(int y=0;y<h;y++){
                decoded.getPixels(line,0,w,0,y,w,1);
                for(int x=0;x<w;x++){
                    int pixel=line[x],r=(pixel>>16)&255,g=(pixel>>8)&255,b=pixel&255;
                    result[y*w+x]=(byte)clamp(((66*r+129*g+25*b+128)>>8)+16);
                    if(((x|y)&1)==0){
                        result[uv++]=(byte)clamp(((112*r-94*g-18*b+128)>>8)+128);
                        result[uv++]=(byte)clamp(((-38*r-74*g+112*b+128)>>8)+128);
                    }
                }
            }
            v.h.post(()->{
                UniversalActions a=v.actions;
                if(v.live==null||a.epoch!=epoch||a.latest!=frame||!v.live.wantsFrame())return;
                android.view.accessibility.AccessibilityNodeInfo root=a.root();
                if(root!=null&&root.getWindowId()==frame.window&&frame.pkg.equals(a.pkg(root))
                    &&frame.bounds.equals(a.bounds(root)))v.live.image(result,w,h);
            });
        }catch(RuntimeException ignored){}finally{if(decoded!=null)decoded.recycle();}
    }
}
