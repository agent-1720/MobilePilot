package com.mobilepilot.agent;

import android.graphics.*;
import android.media.Image;
import android.media.ImageReader;
import android.hardware.HardwareBuffer;
import android.os.SystemClock;

/** Worker-owned GPU resize. Read back only the reduced image. Any driver failure
 * disables GPU for the session. Never access the original window outside Android's screenshot API. */
final class HardwareScaler implements AutoCloseable {
    private boolean failed;
    boolean usedGpu;
    Bitmap resize(Bitmap input,int width,int height,boolean gpu){
        usedGpu=false;
        if(gpu&&!failed){
            try{
                Bitmap out=render(input,width,height);
                usedGpu=true;return out;
            }catch(RuntimeException|LinkageError ex){failed=true;close();}
        }
        if(!gpu&&renderer!=null)close();
        Bitmap cpu=input.copy(Bitmap.Config.ARGB_8888,false);
        if(cpu==null)throw new IllegalStateException("Screenshot copy unavailable");
        try{
            return Bitmap.createScaledBitmap(cpu,width,height,true);
        }finally{
            if(cpu.getWidth()!=width||cpu.getHeight()!=height)cpu.recycle();
        }
    }
    private ImageReader reader;
    private HardwareRenderer renderer;
    private RenderNode node;
    private int width,height;
    private Bitmap render(Bitmap input,int w,int h){
        if(reader==null||width!=w||height!=h){
            close();width=w;height=h;
            reader=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2,HardwareBuffer.USAGE_CPU_READ_OFTEN);
            renderer=new HardwareRenderer();
            renderer.setSurface(reader.getSurface());
            node=new RenderNode("MobilePilot resize");
            node.setPosition(0,0,w,h);
            renderer.setContentRoot(node);
        }
        try{
            Image stale;while((stale=reader.acquireLatestImage())!=null)stale.close();
            RecordingCanvas c=node.beginRecording(w,h);
            try{
                Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
                c.drawBitmap(input,null,new Rect(0,0,w,h),paint);
            }finally{node.endRecording();}
            int status=renderer.createRenderRequest().syncAndDraw();
            if(status!=HardwareRenderer.SYNC_OK)throw new IllegalStateException("Render deferred");
            long end=SystemClock.elapsedRealtime()+55;
            Image image;
            do{
                image=reader.acquireLatestImage();
                if(image!=null)break;
                SystemClock.sleep(2);
            }while(SystemClock.elapsedRealtime()<end);
            if(image==null)throw new IllegalStateException("No GPU output");
            try(Image result=image){
                Image.Plane plane=result.getPlanes()[0];
                if(plane.getPixelStride()!=4||plane.getRowStride()%4!=0)throw new IllegalStateException("Unsupported stride");
                int rowWidth=plane.getRowStride()/4;
                java.nio.ByteBuffer pixels=plane.getBuffer();
                Bitmap out=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                if(rowWidth==w&&pixels.remaining()>=w*h*4){
                    out.copyPixelsFromBuffer(pixels);
                    return out;
                }
                int[] row=new int[w];
                // RGBA bytes, including row padding. Explicitly convert to Android ARGB.
                for(int y=0;y<h;y++){
                    int at=y*rowWidth*4;
                    for(int x=0;x<w;x++){
                        int i=at+x*4;
                        row[x]=((pixels.get(i+3)&255)<<24)|((pixels.get(i)&255)<<16)|((pixels.get(i+1)&255)<<8)|(pixels.get(i+2)&255);
                    }
                    out.setPixels(row,0,w,0,y,w,1);
                }
                return out;
            }
        }catch(RuntimeException|LinkageError e){close();throw e;}
    }
    @Override public void close(){
        if(renderer!=null){renderer.destroy();renderer=null;}
        if(reader!=null){reader.close();reader=null;}
        node=null;
    }
}
