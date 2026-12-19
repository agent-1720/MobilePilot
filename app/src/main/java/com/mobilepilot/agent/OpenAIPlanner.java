package com.mobilepilot.agent;

import android.os.SystemClock;
import java.util.*;
import org.json.*;
import static com.mobilepilot.agent.UniversalActions.*;

/** One fresh action at a time. No network callback directly clicks a control. */
final class OpenAIPlanner {
    private final FreefallPlanner p;
    private final UniversalLiveService v;
    private final UniversalActions a;
    private boolean deep,deepUnavailable;
    private int declined,stale,escalations,checks;
    private long lastLatency,totalLatency;
    private int measured;
    private long lastStamp=Long.MIN_VALUE;
    private final Set<String> attempts=new HashSet<>();
    OpenAIPlanner(FreefallPlanner p){this.p=p;v=p.v;a=p.a;}
    void reset(){
        deep=false;declined=stale=0;lastStamp=Long.MIN_VALUE;attempts.clear();
    }
    String stats(){
        return "Astra "+escalations+" · checks "+checks+(measured==0?"":"\nGateway last "+lastLatency+" ms · mean "+totalLatency/measured+" ms");
    }
    void start(boolean judge,int attempt){
        if(!p.active()||p.busy||p.waitingAction)return;
        long now=SystemClock.elapsedRealtime();
        if(p.budget.cooldown(now)>0){p.finish("AI rate limit · try in "+((p.budget.cooldown(now)+999)/1000)+"s");return;}
        if(v.gateway==null){p.finish("Pair a gateway first");return;}
        Frame frame=a.screen().optBoolean("ok")?a.observed:null;
        // Verification must use a new observation after the proposed completion.
        if(judge&&frame!=null&&frame.id==proposedFrame)frame=null;
        if(frame==null&&attempt<9&&(judge||a.root()!=null||!p.history.isEmpty())){
            int token=p.generation;a.refresh();
            v.h.postDelayed(()->{if(token==p.generation)start(judge,attempt+1);},125);return;
        }
        if(frame==null){
            frame=a.localScreen();
            if(frame!=null){a.observed=frame;p.record("Using current Accessibility nodes only. No coordinate actions.");}
            else if(judge){p.finish("Could not verify the result · no authorized app screen");return;}
        }
        if(frame!=null&&!p.boundTextPackage.isEmpty()&&!frame.pkg.equals(p.boundTextPackage)){
            p.finish("App changed during text task · stopped");return;
        }
        if(!judge&&frame!=null&&frame.stamp()==lastStamp&&!p.lastDispatch.isEmpty()){
            deep=true;p.record("The same controls remain. Use a different route or explain the blocker.");
        }
        if(!judge)lastStamp=frame==null?Long.MIN_VALUE:frame.stamp();
        boolean strong=!judge&&!deepUnavailable&&(deep||p.failures>0||p.turn==0&&CloudPolicy.complex(p.goal));
        deep=false;
        if(judge)checks++;else p.turn++;
        if(strong)escalations++;
        TextIntent ti=p.textIntent;
        JSONObject context=obj("local_time",new Date().toString(),"preferences",v.preferences,
            "previous_goal",p.previousGoal,"previous_result",p.previousResult,
            "authorized_apps",a.apps(),"feedback",p.history,
            "screen",frame==null?obj("available",false):p.compact(frame),
            "text_intent",obj("kind",ti.kind.name(),"body",ti.body,"recipient",ti.recipient,"already_entered",p.searchEntered));
        JSONObject body=obj("goal",p.goal,"context",context.toString(),"deep",strong);
        if(frame!=null&&frame.jpeg!=null)put(body,"image",frame.jpeg);
        if(judge)put(body,"proposed",p.summary);
        final Frame snapshot=frame;
        final int generation=p.generation;
        p.busy=true;p.verifying=judge;p.remoteRequests++;
        v.say(judge?"Checking result":(strong?"Astra":"Terra")+" · step "+p.turn);
        p.call=v.gateway.post(judge?"verify":"step",body,(result,error,retry)->{
            if(generation!=p.generation||!v.running)return;
            p.busy=false;p.call=null;p.verifying=false;
            lastLatency=SystemClock.elapsedRealtime()-now;measured++;totalLatency+=lastLatency;
            if(!p.active())return;
            if(result==null){
                if(retry>0){p.rateLimits++;p.budget.limited(SystemClock.elapsedRealtime(),String.valueOf(retry));}
                if(strong&&error.contains("model access")){
                    deepUnavailable=true;p.record("Use the standard model. No action was executed.");p.schedule(0);return;
                }
                p.finish(error+(retry>0?" · wait "+retry+"s or check quota":""));return;
            }
            String action=result.optString("action");
            if(snapshot!=null&&(!current(snapshot,judge||action.equals("done")||action.equals("swipe")||action.equals("back")||action.equals("open")||action.equals("search")))){
                if(++stale>3){p.finish("Screen kept changing · stopped");return;}
                p.record("Stale screen. No action taken.");a.latest=null;p.schedule(100);return;
            }
            if(judge){
                if(Boolean.TRUE.equals(result.opt("complete"))){p.finish(p.summary);return;}
                if(++declined>=2){p.finish("Could not verify the full result");return;}
                p.record("The result check failed. Find the missing step without repeating prior actions.");
                deep=true;p.schedule(150);return;
            }
            handle(result,snapshot,strong);
        });
    }
    private int proposedFrame;
    private static void put(JSONObject o,String key,String text){
        try{o.put(key,text);}catch(JSONException e){throw new IllegalArgumentException(e);}
    }
    private boolean current(Frame f,boolean strict){
        if(a.observed!=f||a.checked(obj("frame_id",f.id))==null)return false;
        if(!strict)return true;
        Frame fresh=a.localScreen();
        return fresh!=null&&fresh.window==f.window&&fresh.pkg.equals(f.pkg)&&fresh.stamp()==f.stamp();
    }
    private void handle(JSONObject result,Frame f,boolean strong){
        String action=result.optString("action"),text=result.optString("text");
        int node=result.optInt("node",-1),x=result.optInt("x",-1),y=result.optInt("y",-1);
        if(!CloudPolicy.permits(action,text,node,x,y,f==null?-1:f.nodes.size(),f!=null&&f.jpeg!=null,p.goal,v.scope)){
            p.finish("No verified target for this step");return;
        }
        switch(action){
            case "blocked":p.finish("Stopped · "+text);return;
            case "reason":
                if(strong||deepUnavailable){p.finish("No supported next step");return;}
                deep=true;p.record("Reconsider the route using the current screen.");p.schedule(0);return;
            case "done":
                if(p.textIntent.kind==TextIntent.Kind.SEND&&!a.sent){p.finish("Message was not sent");return;}
                if(p.textIntent.kind==TextIntent.Kind.SEARCH&&!p.searchEntered){
                    p.record("Search query has not been entered. Locate its editor.");deep=true;p.schedule(0);return;
                }
                proposedFrame=f.id;p.summary=text;a.latest=null;a.refresh();start(true,0);return;
            case "search":
                if(p.textIntent!=TextIntent.NONE||p.searchEntered){p.finish("Search already requested · stopped before repeating");return;}
                p.textIntent=TextIntent.create(TextIntent.Kind.SEARCH,CloudPolicy.literalSearch(p.goal,text),"","");
                p.boundTextPackage=f.pkg;p.textWaitUntil=SystemClock.elapsedRealtime()+850;p.schedule(0);return;
            case "type":
                if(p.searchEntered||p.textIntent.kind==TextIntent.Kind.NONE){p.finish("No new text authorized");return;}
                break;
            case "open":
                if(!p.boundTextPackage.isEmpty()&&!p.boundTextPackage.equals(text)){p.finish("Text task is bound to another app");return;}
                break;
        }
        // Reject duplicate actions in the same observed state, even after an intervening wait.
        String line;
        switch(action){
            case "press":case "point":line=action+" #"+node;break;
            case "type":line="type #"+node+" "+JSONObject.quote(text);break;
            case "tap":case "longpress":line=action+" "+x+" "+y+" "+JSONObject.quote(text);break;
            case "open":case "swipe":line=action+" "+text;break;
            default:line=action;
        }
        if(!action.equals("wait")&&!attempts.add((f==null?0:f.stamp())+"|"+line)){
            if(strong||deepUnavailable){p.finish("Stopped before repeating a step with no progress");return;}
            deep=true;p.record("Already tried this step on the same screen. Choose another route.");p.schedule(0);return;
        }
        p.record("Proposed "+(action.equals("type")?"typing authorized text":line));
        p.apply(line,f);
    }
}
