package com.mobilepilot.agent;

import java.util.*;
import org.json.*;
import static com.mobilepilot.agent.UniversalActions.*;

// Replay real OpenAIPlanner code with synthetic device and network boundaries.
// The fake provider can deliver a late callback even when the caller has cancelled.
final class UniversalLiveService {
    final Set<String> scope=Set.of("allowed.app");
    String preferences="";
    boolean running=true;
    final UniversalLiveService h=this,gateway=this;
    String route;
    JSONObject request;
    interface Listener {void response(JSONObject result,String error,int retry);}
    Listener callback;
    Runnable delayed;
    Object post(String op,JSONObject body,Listener next){
        route=op;request=body;callback=next;return next;
    }
    void reply(JSONObject body){Listener l=callback;callback=null;l.response(body,"",0);}
    void answer(String action,String text){reply(obj("action",action,"text",text,"node",0,"x",-1,"y",-1));}
    void say(String text){}
    void postDelayed(Runnable job,long ms){delayed=job;}
}
final class UniversalActions {
    static JSONObject obj(Object... args){
        JSONObject o=new JSONObject();
        for(int i=0;i<args.length;i+=2)o.put((String)args[i],args[i+1]);
        return o;
    }
    static class Frame {
        final int id,window=1;
        String pkg="allowed.app",jpeg="synthetic";
        final List<Integer> nodes=List.of(0,1);
        Frame(int id){this.id=id;}
        long stamp(){return id;}
    }
    Frame observed,latest=new Frame(1);
    boolean sent;
    Object root(){return latest;}
    Object apps(){return List.of("allowed.app");}
    Frame checked(JSONObject args){return latest!=null&&observed==latest?latest:null;}
    Frame localScreen(){return latest;}
    JSONObject screen(){observed=latest;return obj("ok",observed!=null);}
    void refresh(){}
}
final class FreefallPlanner {
    UniversalLiveService v=new UniversalLiveService();
    UniversalActions a=new UniversalActions();
    CloudBudget budget=new CloudBudget();
    TextIntent textIntent=TextIntent.NONE;
    Object call;
    int generation,turn,remoteRequests,rateLimits,failures,schedules;
    long textWaitUntil;
    boolean busy,waitingAction,verifying,searchEntered;
    String goal="Open the timer and show the settings",history="",boundTextPackage="",summary="",previousGoal="",previousResult="",lastDispatch="",result="";
    List<String> actions=new ArrayList<>();
    boolean active(){return result.isEmpty()&&v.running;}
    void finish(String message){result=message;generation++;}
    void record(String text){history+=" "+text;}
    void schedule(long delay){schedules++;}
    JSONObject compact(Frame f){return obj("id",f.id);}
    void apply(String line,Frame f){actions.add(line);lastDispatch=line;}
    final OpenAIPlanner cloud=new OpenAIPlanner(this);
    void plan(){cloud.start(false,0);}
}
public class PlannerChecks {
    static int checks;
    static void check(boolean value){if(!value)throw new AssertionError("step "+(checks+1));checks++;}
    public static void main(String[] args){
        FreefallPlanner p=new FreefallPlanner();
        p.plan();p.plan();
        check(p.remoteRequests==1&&!p.v.request.optBoolean("deep"));
        p.v.answer("swipe","up");
        p.a.latest=new Frame(2);p.plan();p.v.answer("press","");
        check(p.actions.equals(List.of("swipe up","press #0")));
        p.a.latest=new Frame(3);p.plan();p.v.answer("done","Settings visible");
        check(p.result.isEmpty()&&p.v.delayed!=null);
        p.a.latest=new Frame(4);p.v.delayed.run();
        check(p.v.route.equals("verify")&&p.v.request.optString("proposed").equals("Settings visible"));
        p.v.reply(obj("complete",false));
        check(p.schedules==1&&p.result.isEmpty());
        p.plan();check(p.v.request.optBoolean("deep"));p.v.answer("done","Verified setting");
        p.a.latest=new Frame(5);p.v.delayed.run();p.v.reply(obj("complete",true));
        check(p.result.equals("Verified setting"));
        p=new FreefallPlanner();p.plan();p.generation++;p.v.answer("press","");
        check(p.actions.isEmpty()&&p.result.isEmpty());
        p=new FreefallPlanner();p.plan();p.a.latest=new Frame(8);p.v.answer("press","");
        check(p.actions.isEmpty()&&p.schedules==1);
        p=new FreefallPlanner();p.plan();p.v.answer("press","");p.plan();
        check(p.v.request.optBoolean("deep"));
        p.v.answer("press","");check(p.actions.size()==1&&!p.result.isEmpty());
        p=new FreefallPlanner();p.plan();p.v.callback.response(null,"Rate limited",30);
        check(p.rateLimits==1&&p.budget.cooldown(8000)==30000&&p.schedules==0);
        p=new FreefallPlanner();p.goal="Can you locate Dairy Milk in Blinkit";p.plan();p.v.answer("search","dairy milk");
        check(p.textIntent.body.equals("Dairy Milk")&&p.boundTextPackage.equals("allowed.app"));
        p.searchEntered=true;p.plan();p.v.answer("type","Dairy Milk");
        check(p.actions.isEmpty()&&!p.result.isEmpty());
        p=new FreefallPlanner();p.plan();p.v.answer("open","unselected.app");
        check(p.actions.isEmpty()&&!p.result.isEmpty());
        p=new FreefallPlanner();p.plan();p.v.answer("type","arbitrary text");
        check(p.actions.isEmpty()&&!p.result.isEmpty());
        p=new FreefallPlanner();p.plan();p.v.answer("reason","Complex controls");
        p.plan();check(p.v.request.optBoolean("deep"));
        p.v.callback.response(null,"Check model access",0);
        p.plan();check(!p.v.request.optBoolean("deep")&&p.actions.isEmpty());
        System.out.println(checks+" simulated cloud workflow checks passed");
    }
}
