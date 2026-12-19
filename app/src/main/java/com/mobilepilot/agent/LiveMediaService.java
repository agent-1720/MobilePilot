package com.mobilepilot.agent;

import android.app.Service;
import android.content.Intent;
import android.os.*;
import static com.mobilepilot.agent.LiveMediaProtocol.*;

/** A bound, same-UID process. A native WebRTC abort must not take the pointer or planner with it. */
public final class LiveMediaService extends Service {
    private final Handler main=new Handler(Looper.getMainLooper(),this::receive);
    private final Messenger inbox=new Messenger(main);
    private Messenger client;
    private LivePeer peer;
    private final IBinder.DeathRecipient disconnected=()->main.post(this::shutdown);

    @Override public IBinder onBind(Intent intent){return inbox.getBinder();}
    @Override public boolean onUnbind(Intent intent){shutdown();return false;}
    @Override public void onDestroy(){shutdown();super.onDestroy();}

    private boolean receive(Message message){
        if(message.sendingUid!=android.os.Process.myUid()||message.replyTo==null)return true;
        Bundle b=message.getData();
        try {
            if(message.what==START){
                if(client!=null)shutdown();
                client=message.replyTo;
                client.getBinder().linkToDeath(disconnected,0);
                peer=new LivePeer(this);
                peer.start(b.getBoolean("video"));
                return true;
            }
            if(peer==null||!message.replyTo.equals(client))return true;
            switch(message.what){
                case ANSWER:peer.answer(b.getString("sdp",""));break;
                case MIC:peer.microphone(b.getBoolean("on"));break;
                case EVENT:peer.send(b.getString("event",""));break;
                case IMAGE:
                    peer.image(b.getByteArray("frame"),b.getInt("width"),b.getInt("height"));
                    respond(FRAME_DONE,"");break;
                case STOP:shutdown();break;
            }
        }catch(RemoteException|RuntimeException|LinkageError e){
            failure("Live media initialization failed");
        }
        return true;
    }
    void post(LivePeer source,Runnable task){
        main.post(()->{
            if(source!=peer||client==null)return;
            try{task.run();}catch(RuntimeException|LinkageError e){failure("Live media interrupted");}
        });
    }
    void respond(int op,String value){
        if(client==null)return;
        Message out=Message.obtain(null,op);
        out.getData().putString("value",value);
        try{client.send(out);}catch(RemoteException e){shutdown();}
    }
    void failure(String reason){
        respond(FAILED,reason);
        shutdown();
    }
    private void shutdown(){
        Messenger owner=client;client=null;
        if(owner!=null)try{owner.getBinder().unlinkToDeath(disconnected,0);}catch(RuntimeException ignored){}
        LivePeer old=peer;peer=null;
        if(old!=null)old.close();
    }
}
