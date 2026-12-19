package com.mobilepilot.agent;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

// Fixtures replace the phone, clock and network. DirectControls, TurnGate and Commands are production code.
class UniversalLiveService {
    final UniversalActions actions=new UniversalActions();
    final Planner planner=new Planner();
    final UniversalLiveService session=this;
    boolean openedRecently(String app){return false;}
    final Queue<Runnable> jobs=new ArrayDeque<>();
    final Set<String> scope=Set.of(DirectControls.INSTAGRAM);
    final UniversalLiveService h=this;
    void say(String s){}
    void postDelayed(Runnable job,int ms){jobs.add(job);}
    void run(){int n=50;while(!jobs.isEmpty()&&--n>0)jobs.remove().run();if(n==0)throw new AssertionError("Unbounded work");}
}
class Planner {
    int generation;
    String history="",result="";
    boolean active(){return true;}
    void finish(String s){result=s;generation++;}
    void schedule(int delay){result="planner";}
}
class UniversalActions {
    static class Frame{String pkg;}
    final Rect screen=new Rect(0,0,1080,2200);
    AccessibilityNodeInfo current;
    static String str(CharSequence s){return s==null?"":s.toString();}
    static String norm(String s){return s.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]"," ").trim().replaceAll("\\s+"," ");}
    String pkg(AccessibilityNodeInfo n){return n==null?"":n.getPackageName();}
    AccessibilityNodeInfo root(){return current;}
    Rect bounds(AccessibilityNodeInfo n){return n==null?null:screen;}
    boolean guide(String q){return false;}
    static String label(AccessibilityNodeInfo n){return n.desc;}
    static String resource(AccessibilityNodeInfo n){return n.id;}
    static String signature(AccessibilityNodeInfo n){return n.id+":"+n.desc+" "+n.bounds.left+" "+n.bounds.top;}
    boolean click(AccessibilityNodeInfo n){n.clicks++;n.action.run();return true;}
    boolean forbiddenLabel(String s){return false;}
    boolean swipe(String d){return false;}
    boolean gesture(int x,int y,int xx,int yy,int ms){return false;}
    boolean launch(String name){return false;}
}
public class FlowChecks {
    static int checks;
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);checks++;}
    static AccessibilityNodeInfo button(String name,String rid,int x,int y){return new AccessibilityNodeInfo(name,rid,x,y,80);}
    static AccessibilityNodeInfo screen(AccessibilityNodeInfo... nodes){
        AccessibilityNodeInfo root=button("","root",0,0);root.clickable=false;
        root.children.addAll(Arrays.asList(nodes));return root;
    }
    public static void main(String[] args){
        check(Commands.home(Commands.clean("Could you close this app, please?")),"Home");
        check(!Commands.like("go to likes")&&Commands.listLikes("go to likes"),"View likes is read only");
        check(!Commands.like("show likes")&&Commands.listLikes("show likes"),"Read likes");
        check(!Commands.like("unlike this reel")&&!Commands.like("don't like this reel"),"Negative");
        check(Commands.clean("Please, go to my account.").equals("go to my account"),"Normalize");
        check(Commands.here("tap here")&&Commands.here("open it"),"Focus");
        check(Commands.target("point to the comments button").equals("comments"),"Point");
        check(Commands.navigation("take me to my account").equals("profile"),"Profile");
        check(Commands.photo("open the second photo")==2,"Ordinal");
        check(Commands.merge("op","en",false).equals("open"),"Audio delta");
        check(Commands.merge("open","open profile",false).equals("open profile"),"Cumulative");
        check(Commands.merge("open","profile",true).equals("open profile"),"Segments");
        check(Commands.stop("stop scrolling")&&!Commands.stop("scroll until i say stop"),"Stop");
        check(Commands.launchPrefix("open calendar and explain the dates").equals("calendar"),"Live early launch");
        check(Commands.launchPrefix("open the calendar app and").equals("calendar"),"Complete launch prefix");
        check(Commands.launchPrefix("open calendar").isEmpty(),"Never prelaunch from partial app name");
        check(Commands.launchPrefix("do not open calendar and").isEmpty(),"No negated launch");
        check(Commands.afterLaunch("open instagram and go to account and open my first photo").equals("go to account and open my first photo"),"Compound launch");
        check(Commands.positiveHeart("like 12 3 k likes"),"Abbreviated like count");
        check(Commands.point("draw an arrow to search"),"Guide");
        TurnGate g=new TurnGate();
        g.hearing();g.claim(true,true);check(!g.live(g.token()),"No concurrent live action");
        g.hearing();g.claim(false,true);int t=g.token();
        check(g.fallback(t)&&!g.fallback(t),"Fallback once");
        g.hearing();g.claim(false,true);t=g.token();g.acted();
        check(!g.fallback(t),"No replay after an action");
        g.reset();check(!g.live(t),"Cancelled work");
        UniversalLiveService v=new UniversalLiveService();
        DirectControls d=new DirectControls(v);
        AccessibilityNodeInfo tab=button("Profile, tab 5 of 5","profile_tab",920,2080);
        AccessibilityNodeInfo edit=button("Edit profile","",25,600);
        AccessibilityNodeInfo video=new AccessibilityNodeInfo("Reel by user","grid_item",0,1000,350);
        AccessibilityNodeInfo left=new AccessibilityNodeInfo("Photo by user","grid_item",360,1008,350);
        AccessibilityNodeInfo right=new AccessibilityNodeInfo("Photo by user","grid_item",720,1000,350);
        AccessibilityNodeInfo avatar=new AccessibilityNodeInfo("Profile picture","avatar",0,60,200);
        AccessibilityNodeInfo heart=button("Like","clips_like_button",940,1010);
        AccessibilityNodeInfo player=screen(heart,tab);
        AccessibilityNodeInfo feed=screen(tab);
        AccessibilityNodeInfo profile=screen(edit,avatar,right,left,video,tab);
        tab.action=()->v.jobs.add(()->v.actions.current=profile);
        left.action=()->v.actions.current=player;
        v.actions.current=feed;
        check(d.tryCommand("go to account and open first photo"),"Compound command");
        v.run();check(tab.clicks==1&&left.clicks==1&&right.clicks==0&&avatar.clicks==0&&video.clicks==0,"Delayed grid in row order");
        check(v.planner.result.equals("Post opened"),"Check result");
        v.actions.current=profile;
        d.tryCommand("open first post");v.run();check(video.clicks==1,"First post includes video");
        v.actions.current=feed;d.tryCommand("go to account");v.run();
        check(v.planner.result.equals("Your profile"),"Account navigation");
        d.tryCommand("open first photo");v.run();check(left.clicks==2,"Separate follow up");
        heart.action=()->heart.desc="Unlike";
        d.tryCommand("go to likes");v.run();
        check(heart.clicks==0,"Viewing likes never changes heart");d.tryCommand("like this reel");v.run();
        check(heart.clicks==1&&v.planner.result.equals("Liked"),"Verify liked");
        d.tryCommand("like this reel");v.run();
        check(heart.clicks==1&&v.planner.result.equals("Already liked"),"Never undo");
        heart.desc="Like";heart.checked=true;d.tryCommand("like this reel");v.run();
        check(heart.clicks==1,"Checked heart");
        heart.checked=false;
        AccessibilityNodeInfo other=button("Like","clips_like_button",850,1500);
        v.actions.current=screen(other,heart);d.tryCommand("like this reel");v.run();
        check(heart.clicks==1&&other.clicks==0,"Ambiguous heart");
        v.actions.current=screen(button("","comment_list",50,700),heart);d.tryCommand("like this reel");v.run();
        check(heart.clicks==1,"Comments sheet");
        v.actions.current=player;heart.action=()->{};
        d.tryCommand("like this reel");v.run();check(heart.clicks==2&&v.planner.result.contains("Couldn’t verify"),"No repeat on missing evidence");
        v.actions.current=feed;d.tryCommand("open my first photo");v.planner.generation++;v.run();
        check(left.clicks==2,"Interrupt during profile loading");
        tab.action=()->v.actions.current=null;v.actions.current=feed;d.tryCommand("open my first photo");v.run();
        check(left.clicks==2,"User left app");
        AccessibilityNodeInfo comment=button("Comment","comment_button",960,1170);
        v.actions.current=screen(comment);
        d.tryCommand("tap comments");check(comment.clicks==1,"Comment singular");
        System.out.println(checks+" checks passed");
    }
}
