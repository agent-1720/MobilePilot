package com.mobilepilot.agent;

import java.util.ArrayList;
import android.os.SystemClock;
import org.json.JSONObject;

final class LocalNavigator {
    private final FreefallPlanner planner;
    private final UniversalLiveService v;
    private final UniversalActions a;
    private final ScreenFlow flow;
    private final int generation;
    private boolean owns;

    LocalNavigator(FreefallPlanner p,String text){
        planner=p;v=p.v;a=p.a;flow=new ScreenFlow(text);generation=p.generation;
    }
    boolean start(){
        if(flow.target().isEmpty()||flow.step().startsWith("launch ")&&!flow.compound())return false;
        advance();
        return owns;
    }
    private void again(int delay){
        a.waitForUi(()->{a.clearUiWait();if(generation==planner.generation&&planner.active())advance();},delay);
    }
    private ScreenFlow.Screen describe(UniversalActions.Frame f){
        if(f==null)return null;
        ArrayList<ScreenFlow.Item> items=new ArrayList<>();
        for(UniversalActions.Node n:f.nodes){
            JSONObject j=n.json;
            items.add(new ScreenFlow.Item(n.index,j.optString("label"),j.optString("resource"),
                n.actionable,j.optBoolean("selected"),n.toggle,n.owner));
        }
        return new ScreenFlow.Screen(f.pkg,f.stamp(),items);
    }
    private void advance(){
        UniversalActions.Frame f=a.localScreen();
        String requested=flow.appName();
        String app=requested.isEmpty()?"":a.uniqueApp(requested);
        String step=flow.step();
        ScreenFlow.Next next=flow.next(describe(f),app,SystemClock.elapsedRealtime());
        if(next.kind==ScreenFlow.Kind.PLAN){
            planner.pending=next.text;
            if(!owns)return;
            planner.record("Completed the earlier steps. Remaining request: "+next.text+". Continue from the current screen without replaying.");
            if(v.local&&!v.ollama&&NativeAgent.read(next.text)){planner.schedule(0);return;}
            if(!planner.direct.tryCommand(next.text)){
                if(generation==planner.generation)planner.schedule(0);
            }
            return;
        }
        owns=true;
        switch(next.kind){
            case FINISH:case STOP:planner.finish(next.text);return;
            case WAIT:again(115);return;
            case LAUNCH:
                if(!v.session.openedRecently(next.text)&&!a.launch(next.text)){
                    planner.finish("Couldn’t launch the selected app");return;
                }
                planner.record("Launched "+next.text);v.say("Opening · "+requested);
                again(150);return;
            case SCROLL:
                if(f==null||!a.advanceList(f)){planner.finish("No single scrollable list for "+next.text);return;}
                v.say("Looking for "+next.text);again(400);return;
            case TAP:
                if(f==null||!a.activate(f,next.id,step)){
                    planner.record("Target moved or is unavailable. Recheck "+step);
                    planner.schedule(0);return;
                }
                planner.record("Tapped "+next.text+" in "+f.pkg);
                v.say("Phone · "+next.text);again(v.actionDelay);return;
            default:return;
        }
    }
}
