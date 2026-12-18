package com.mobilepilot.agent;
import org.json.*;
import java.util.*;
import static com.mobilepilot.agent.UniversalActions.obj;

class UniversalLiveService {
    boolean muted,freefallMode;
    UniversalLiveService h=this;
    UniversalActions actions=new UniversalActions();
    FreefallPlanner planner=new FreefallPlanner();
    final List<Runnable> queued=new ArrayList<>();
    boolean active(){return true;}
    void postDelayed(Runnable fn,int delay){queued.add(fn);}
    void removeCallbacks(Runnable fn){queued.removeIf(job->job==fn);}
    void drain(){int n=100;while(!queued.isEmpty()&&--n>0)queued.remove(0).run();if(n==0)throw new AssertionError("Runaway queue");}
    void say(String text){}
    void stopSelf(){}
    boolean send(JSONObject o){return true;}
    void fail(String s){throw new AssertionError(s);}
}
class UniversalActions {
    Object latest=new Object(),observed;
    boolean pointed,changed;
    boolean changedSinceAction(){return changed;}
    int launches,tools;
    void unpoint(){pointed=false;}
    static String clean(String s,int max){return s.substring(0,Math.min(max,s.length()));}
    String uniqueApp(String name){return "calendar".equals(name)?"app.calendar":"";}
    boolean launch(String name){launches++;return true;}
    JSONObject screen(){return obj("ok",true);}
    void refresh(){}
    void calls(JSONArray list){tools++;}
    static JSONObject obj(Object... fields){JSONObject o=new JSONObject();for(int i=0;i<fields.length;i+=2)o.put((String)fields[i],fields[i+1]);return o;}
    JSONObject response(JSONObject fc,JSONObject result){return obj("response",result,"id",fc.optString("id"));}
    JSONObject status(boolean ok,String text){return obj("ok",ok,"status",text);}
}
class FreefallPlanner {
    String previousGoal="",previousResult="",goal="",end="";
    int attempts,plans;
    void cancel(){goal="";}
    boolean active(){return !goal.isEmpty();}
    boolean begin(String q){attempts++;goal=q;return Commands.like(q)||Commands.here(q);}
    void record(String s){}
    void schedule(int delay){plans++;}
    void finish(String msg){goal="";end=msg;}
    void verify(String s){finish(s);}
}
public class SessionChecks {
    static int checks;
    static void check(boolean ok,String s){if(!ok)throw new AssertionError(s);checks++;}
    static JSONObject words(String s,boolean done){
        return obj("serverContent",obj("inputTranscription",obj("text",s),"turnComplete",done));
    }
    static JSONObject call(String name){
        return obj("toolCall",obj("functionCalls",new JSONArray().put(obj("id",name,"name",name))));
    }
    public static void main(String[] args){
        UniversalLiveService v=new UniversalLiveService();
        LiveSession session=new LiveSession(v);
        session.receive(call("open_app"));check(v.actions.tools==0,"No command");
        session.receive(words("like this",false));session.receive(call("get_screen"));
        session.receive(words(" reel",true));v.drain();
        check(v.actions.tools==0&&v.planner.attempts==1&&v.planner.plans==0,"Spoken like wins over live tool");
        session.receive(words("open calendar and",false));
        check(v.actions.launches==1,"Early calendar launch");
        session.receive(words(" explain this month",true));
        check(v.actions.launches==1,"Launch once");
        session.receive(call("get_screen"));
        check(v.actions.tools==1,"Live read after speech");
        session.interrupt("stop");
        session.receive(call("tap_node"));
        session.result(new JSONArray().put(obj("id","get_screen","response",obj("ok",true))));
        v.drain();check(v.actions.tools==1&&v.planner.plans==0,"Stopped late tool and stale planner");
        session.receive(words("describe this view",true));v.drain();
        check(v.planner.plans==1,"Silent live turn falls back once");
        session.receive(words("open next month",true));session.receive(call("open_app"));
        session.result(new JSONArray().put(obj("id","open_app","response",obj("ok",true))));
        v.drain();check(v.planner.plans==1&&v.planner.end.contains("verify"),"No repeat after live action");
        v.muted=true;v.actions.pointed=true;
        session.startTyping();session.typed("tap here");v.drain();
        check(v.actions.pointed&&v.planner.goal.equals("tap here"),"Typed tap preserves pointer before resolution");
        int before=v.planner.attempts;
        session.receive(words("like this reel",true));v.drain();
        check(v.planner.attempts==before,"Muted");
        v.muted=false;v.freefallMode=true;
        session.receive(words("open",false));session.receive(words("calendar",true));v.drain();
        check(v.planner.goal.equals("open calendar")&&v.planner.plans==2,"On-demand speech mode");
        session.receive(words("stop",true));v.drain();
        check(!v.planner.active(),"Spoken stop");
        v.freefallMode=false; v.actions.changed=true;
        session.receive(words("show the details",true));session.receive(call("open_app"));
        session.result(new JSONArray().put(obj("id","open_app","response",obj("ok",true))));
        v.drain();check(v.planner.plans==3,"Resume after the screen actually changed");
        session.receive(call("open_app"));v.drain();check(v.planner.plans==3,"Old live call cannot take ownership back");
        System.out.println(checks+" session checks passed");
    }
}
