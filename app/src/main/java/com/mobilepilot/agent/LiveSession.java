package com.mobilepilot.agent;

import android.os.SystemClock;
import org.json.*;
import java.util.*;

/** Serializes speech, keyboard and model events on the service looper. */
final class LiveSession {
    private final UniversalLiveService v;
    private final UniversalActions a;
    private final FreefallPlanner p;
    final TurnGate gate=new TurnGate();
    private String phrase="";
    private JSONArray early;
    private JSONObject pending;
    private boolean acted;
    private int misses;
    private long lastVoice,launchTime;
    private String launched="";
    boolean openedRecently(String name){
        return !name.isEmpty()&&launched.equals(name)&&SystemClock.elapsedRealtime()-launchTime<3000;
    }
    private void prelaunch(String text){
        if(!launched.isEmpty())return;
        String prefix=Commands.launchPrefix(Commands.clean(text));
        String app=a.uniqueApp(prefix);
        if(!app.isEmpty()&&a.launch(app)){
            launched=app;launchTime=SystemClock.elapsedRealtime();
        }
    }
    private final Runnable flush=()->commit(false);
    private final Runnable expire=()->rejectEarly("No current voice instruction");
    LiveSession(UniversalLiveService service){
        v=service;a=v.actions;p=v.planner;
    }
    void interrupt(String status){
        gate.reset();
        v.h.removeCallbacks(flush);
        phrase="";
        p.cancel();a.unpoint();
        rejectEarly("Cancelled");
        if(pending!=null)reject(new JSONArray().put(pending),"Cancelled");
        pending=null;
        v.say(status);
    }
    void cancelTyping(){
        gate.reset();phrase="";v.h.removeCallbacks(flush);
    }
    void startTyping(){
        startTurn();v.h.removeCallbacks(flush);phrase="";rejectEarly("Typing");
    }
    private void startTurn(){
        if(gate.owner()==TurnGate.Owner.HEARING)return;
        boolean steering=p.active()&&gate.owner()!=TurnGate.Owner.IDLE;
        if(steering){
            p.previousGoal=UniversalActions.clean(p.goal,140);
            p.previousResult="Interrupted by the user. Recheck the current screen.";
        }
        if(pending!=null)reject(new JSONArray().put(pending),"User interrupted");
        pending=null;
        p.cancel();
        gate.hearing();acted=false;misses=0;launched="";
    }
    void speechStart(){if(v.active()&&!v.muted)startTurn();}
    void typed(String text){
        if(!v.active()||text.trim().isEmpty())return;
        startTurn();phrase=text.trim();
        commit(true);
    }
    void receive(JSONObject event){
        if(!v.active())return;
        if(event.has("goAway")){v.fail("Session ending. Restart to continue.");return;}
        JSONObject sc=event.optJSONObject("serverContent");
        if(event.has("toolCallCancellation")||(sc!=null&&sc.optBoolean("interrupted"))){
            if(gate.owner()==TurnGate.Owner.LIVE){
                pending=null;
                interrupt("Listening…");
            }else rejectEarly("Interrupted");
        }
        if(sc!=null&&!v.muted){
            JSONObject partial=sc.optJSONObject("interimInputTranscription");
            if(partial!=null){
                String t=partial.optString("text").trim();
                if(!t.isEmpty()){
                    if(stop(t))return;
                    startTurn();
                    v.say("Listening · "+UniversalActions.clean(t,72));
                }
            }
            JSONObject input=sc.optJSONObject("inputTranscription");
            if(input!=null){
                String chunk=input.optString("text");
                if(!chunk.trim().isEmpty()||!phrase.isEmpty()){
                    startTurn();
                    phrase=Commands.merge(phrase,chunk,v.freefallMode);
                    if(phrase.length()>500){interrupt("Command too long");return;}
                    if(stop(phrase))return;
                    prelaunch(phrase);
                    lastVoice=SystemClock.elapsedRealtime();
                    v.say("Heard · "+UniversalActions.clean(phrase,88));
                    v.h.removeCallbacks(flush);
                    v.h.postDelayed(flush,input.optBoolean("finished")?60:380);
                }
            }
            if(sc.optBoolean("turnComplete")){
                if(!phrase.trim().isEmpty())commit(false);
                int token=gate.token();
                v.h.postDelayed(()->fallback(token),180);
            }
        }
        JSONObject call=event.optJSONObject("toolCall");
        if(call!=null&&!v.freefallMode){
            JSONArray list=call.optJSONArray("functionCalls");
            if(list==null||list.length()==0)return;
            if(v.muted){reject(list,"Microphone muted");return;}
            if(gate.owner()==TurnGate.Owner.LIVE){tools(list);return;}
            JSONObject fc=list.optJSONObject(0);
            boolean read=fc!=null&&list.length()==1&&Arrays.asList("get_screen","list_apps").contains(fc.optString("name"));
            if(gate.owner()==TurnGate.Owner.HEARING||read&&(gate.owner()==TurnGate.Owner.IDLE
                ||(!p.active()&&SystemClock.elapsedRealtime()-lastVoice>1800))){
                if(early!=null){reject(list,"Wait for user speech");return;}
                early=list;
                v.h.removeCallbacks(expire);
                v.h.postDelayed(expire,1900);
            }else reject(list,"Device is handling this request. End your turn.");
        }
    }
    private boolean stop(String text){
        String q=Commands.clean(text);
        if(q.matches("stop listening|stop mobile ?pilot|stop agent|end session")){
            interrupt("Ending session");v.stopSelf();return true;
        }
        if(!Commands.stop(q))return false;
        interrupt("Stopped · listening");return true;
    }
    private void commit(boolean typed){
        v.h.removeCallbacks(flush);
        String q=phrase.trim();phrase="";
        if(q.isEmpty()||!v.active()||gate.owner()!=TurnGate.Owner.HEARING||stop(q))return;
        prelaunch(q);
        boolean direct=p.begin(q);
        if(!direct&&!launched.isEmpty())p.record("Launch already requested for "+launched+". Verify the foreground app.");
        boolean stream=!typed&&!v.freefallMode;
        gate.claim(direct,stream);
        if(direct||!stream){
            rejectEarly("Handled on the phone. No more actions for this request.");
            if(!direct)p.schedule(0);
            return;
        }
        v.say("Gemini Live · "+UniversalActions.clean(q,80));
        watch(2300);
        JSONArray calls=early;early=null;
        if(calls!=null)tools(calls);
    }
    private int timeout;
    private void watch(int ms){
        int key=++timeout,token=gate.token();
        v.h.postDelayed(()->{if(key==timeout)fallback(token);},ms);
    }
    private void fallback(int token){
        if(!gate.live(token)||pending!=null||!v.active())return;
        if(gate.fallback(token)||gate.resume(token,a.changedSinceAction())){
            if(acted)p.record("The live model paused after a screen change. Inspect the new state and continue only unfinished steps.");
            a.observed=null;
            p.schedule(0);
        }else{
            gate.reset();
            p.finish("Action sent. Couldn’t verify completion.");
        }
    }
    private void tools(JSONArray list){
        JSONObject fc=list.optJSONObject(0);
        if(fc==null||list.length()!=1||pending!=null||!p.active()){
            reject(list,"One tool at a time during a current request");return;
        }
        String name=fc.optString("name");
        if(!Arrays.asList("task_done","list_apps","open_app","get_screen","wait_screen","stop_scroll").contains(name)
                &&a.observed==null){
            reject(list,"Read get_screen for the current user request first.");return;
        }
        if(name.equals("task_done")){
            JSONObject args=fc.optJSONObject("args");
            String status=args==null?"":args.optString("status").trim();
            send(new JSONArray().put(a.response(fc,a.status(true,"Task ended"))));
            gate.reset();
            if(status.isEmpty())p.finish("No result returned");
            else if(acted)p.verify(status);
            else if(a.screen().optBoolean("ok"))p.verify(status);
            else p.finish("No selected screen to check. "+UniversalActions.clean(status,120));
            return;
        }
        if(name.equals("start_scroll")&&!Commands.clean(p.goal).matches(".*\\b(scroll|scrolling)\\b.*")){
            reject(list,"Continuous scroll needs explicit instruction");return;
        }
        pending=fc;
        if(name.equals("get_screen")&&a.latest==null){
            a.refresh();
            int token=gate.token();
            v.h.postDelayed(()->{if(gate.live(token)&&pending==fc)a.calls(list);},270);
        }else a.calls(list);
    }
    void result(JSONArray data){
        JSONObject first=data.optJSONObject(0);
        if(first==null||pending==null||!first.optString("id").equals(pending.optString("id")))return;
        String name=pending.optString("name");
        pending=null;
        JSONObject result=first.optJSONObject("response");
        boolean ok=result!=null&&result.optBoolean("ok");
        String status=result==null?"":result.optString("status");
        send(data);
        if(ok&&name.equals("point_node")){
            gate.reset();p.finish("Highlighted · say Tap here");return;
        }
        if(ok&&name.equals("start_scroll")){
            gate.reset();p.goal="";v.say("Scrolling · say Stop");return;
        }
        if(!ok&&status.toLowerCase(Locale.ROOT).contains("restricted")){
            interrupt("Stopped · "+status);return;
        }
        if(!ok&&++misses>=3){fallback(gate.token());return;}
        if(ok&&!Arrays.asList("get_screen","list_apps","wait_screen").contains(name)){
            acted=true;gate.acted();misses=0;
            p.record(name+" · "+status);
            v.say("Checking the updated screen…");
        }
        watch(3100);
    }
    private void rejectEarly(String reason){
        v.h.removeCallbacks(expire);
        JSONArray list=early;early=null;
        if(list!=null)reject(list,reason);
    }
    private void reject(JSONArray list,String reason){
        JSONArray results=new JSONArray();
        for(int i=0;i<list.length();i++){
            JSONObject fc=list.optJSONObject(i);
            if(fc!=null)results.put(a.response(fc,a.status(false,reason)));
        }
        if(results.length()>0)send(results);
    }
    private void send(JSONArray data){
        if(v.active()&&!v.send(UniversalActions.obj("toolResponse",UniversalActions.obj("functionResponses",data))))
            v.fail("Action response failed");
    }
}
