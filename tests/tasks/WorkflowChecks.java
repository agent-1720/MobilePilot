package com.mobilepilot.agent;

import android.content.Intent;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;
import org.json.JSONObject;
import static com.mobilepilot.agent.UniversalActions.*;

// Only Android and the executor boundary are simulated. Run the shipping workflow
// against a queue of accessibility snapshots. Never contact a real account.
class PilotService {
    static PilotService instance=new PilotService();
    static boolean blocked(String s){return false;}
    Intent launched;
    void startActivity(Intent intent){launched=intent;}
}
class UniversalLiveService {
    final UniversalLiveService session=this;
    final Set<String> scope=new HashSet<>(List.of(TaskRequest.GMAIL,TaskRequest.INSTAGRAM));
    boolean openedRecently(String pkg){return false;}
    String alias="";
    UniversalLiveService getSharedPreferences(String name,int mode){return this;}
    String getString(String key,String fallback){return key.equals("adsadimulam")?alias:fallback;}
    void say(String status){}
    boolean editing(){return false;}
}
class UniversalActions {
    static JSONObject obj(Object... a){JSONObject j=new JSONObject();for(int i=0;i<a.length;i+=2)j.put((String)a[i],a[i+1]);return j;}
    static String clean(String s,int limit){return s.substring(0,Math.min(s.length(),limit));}
    static class Frame {
        String pkg;
        Rect bounds=new Rect(0,0,1080,2200);
        int id=1,window=2;
        ArrayList<Node> nodes=new ArrayList<>();
        Frame(String p){pkg=p;}
        Frame add(String id,String label,boolean edit,int y){
            Node n=new Node();
            n.index=n.owner=nodes.size();n.box=new Rect(0,y,1000,y+80);
            n.json=obj("resource",id,"label",label,"editable",edit,"text",label);
            n.nativeNode.pkg=pkg;n.nativeNode.id=id;n.nativeNode.text=label;
            nodes.add(n);return this;
        }
        long stamp(){return id;}
    }
    static class Node {
        int owner,index;
        boolean actionable=true,toggle;
        JSONObject json;
        Rect box;
        AccessibilityNodeInfo nativeNode=new AccessibilityNodeInfo();
    }
    Runnable next;
    Frame f,observed;
    int tapped=-1;
    boolean sent;
    long lastPhoneAction;
    String header="";
    boolean launch(String pkg){return true;}
    void waitForUi(Runnable r,int delay){next=r;}
    void clearUiWait(){next=null;}
    void step(){
        if(next==null)throw new AssertionError("Missing scheduled observation");
        SystemClock.clock+=280;Runnable job=next;next=null;job.run();
    }
    void drain(){
        for(int i=0;next!=null&&i<50;i++)step();
        if(next!=null)throw new AssertionError("Unbounded workflow");
    }
    Frame localScreen(){return f;}
    AccessibilityNodeInfo node(Frame f,int i){return f.nodes.get(i).nativeNode;}
    String pkg(AccessibilityNodeInfo n){return n.pkg;}
    boolean recipientVisible(Frame frame,TextIntent ti){return !header.isEmpty()&&header.equals(ti.recipient);}
    boolean composer(AccessibilityNodeInfo n){return TextIntent.composer(n.pkg,n.id,"");}
    String entered(AccessibilityNodeInfo n){return n.text;}
    boolean activate(Frame f,int i,String description){tapped=i;return true;}
}
class FreefallPlanner {
    CommunicationTask communication;
    UniversalLiveService v=new UniversalLiveService();
    UniversalActions a=new UniversalActions();
    int generation=1,typed,sends;
    TextIntent textIntent;
    String lastDispatch="",boundTextPackage="",result="";
    boolean active(){return result.isEmpty();}
    void finish(String s){result=s;generation++;}
    void dispatch(String name,JSONObject args){
        lastDispatch=name;
        if(name.equals("type_text")){
            if(!args.optString("text").equals("hi"))throw new AssertionError("Wrong message");
            typed++;
        }else if(name.equals("tap_node")){
            sends++;a.sent=true;
        }else throw new AssertionError(name);
        communication.result(true,"OK");
    }
}
public class WorkflowChecks {
    static int count;
    static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);count++;}
    static String mail="Open Gmail and compose a new mail to adsadimulam and the subject is welcome and the body is your are onboarded thanks and send.";
    static String dm="Open instagram go to chats and send hi to 3rd chat";
    static FreefallPlanner plan(String command,String alias){
        PilotService.instance.launched=null;
        FreefallPlanner p=new FreefallPlanner();
        p.v.alias=alias;
        p.communication=new CommunicationTask(p,TaskRequest.parse(command));p.communication.start();return p;
    }
    static Frame draft(String to){
        return new Frame(TaskRequest.GMAIL).add("send","Send",false,40)
            .add("to",to,true,180).add("subject","welcome",true,280)
            .add("body","your are onboarded thanks",true,400);
    }
    static String email="alex@example.org";
    static Frame inbox(){
        return new Frame(TaskRequest.INSTAGRAM)
            .add("row_inbox_thread_title","Alex",false,200)
            .add("row_inbox_preview","Message preview",false,300)
            .add("row_inbox_thread_title","Chris",false,500)
            .add("row_inbox_thread_title","Sam",false,800);
    }
    static Frame conversation(String text){
        return new Frame(TaskRequest.INSTAGRAM)
            .add("row_thread_composer_edittext",text,true,1800)
            .add("row_thread_composer_button_send","Send",false,1810);
    }
    static FreefallPlanner chat(){
        FreefallPlanner p=plan(dm,"");
        p.a.f=new Frame(TaskRequest.INSTAGRAM).add("action_bar_inbox_button","Messages",false,50);
        p.a.step();check(p.a.tapped==0,"open inbox");
        p.a.f=inbox();p.a.step();p.a.step();p.a.step();
        check(p.a.tapped==3&&p.textIntent.recipient.equals("Sam"),"open third title by visual row");
        p.a.header="Sam";p.a.f=conversation("");return p;
    }
    public static void main(String[] args){
        FreefallPlanner p=plan(mail,"");
        check(PilotService.instance.launched==null&&p.result.contains("No exact address"),"unresolved name");
        p=plan(mail,email);
        Intent intent=PilotService.instance.launched;
        check(intent.target.equals(TaskRequest.GMAIL)&&intent.data.data.equals("mailto:alex@example.org?subject=welcome&body=your+are+onboarded+thanks"),"Gmail payload");
        p.a.f=draft(email);p.a.drain();
        check(p.a.sent&&p.a.node(p.a.f,0).clicks==1,"one explicit Send");
        p=plan(mail.replace(" and send.",""),email);p.a.f=draft(email);p.a.drain();
        check(!p.a.sent&&p.result.contains("draft verified"),"draft-only");
        p=plan(mail,email);p.a.f=draft("other@example.org");p.a.drain();
        check(!p.a.sent,"wrong recipient");
        p=plan(mail,email);p.a.f=draft(email).add("bcc","other@example.org",true,240);p.a.drain();
        check(!p.a.sent,"additional bcc");
        p=plan(mail,email);p.a.f=draft(email);p.a.step();p.generation++;p.a.drain();
        check(!p.a.sent,"cancel before send");
        p=chat();p.a.step();check(p.typed==1&&p.sends==0,"only enter text initially");
        p.a.f=conversation("hi");p.a.drain();
        check(p.sends==1&&p.typed==1,"single send");
        p=chat();p.a.header="Another person";p.a.drain();
        check(p.typed==0&&p.sends==0,"wrong conversation");
        p=chat();p.a.f=conversation("personal draft");p.a.drain();
        check(p.typed==0&&p.sends==0,"keep existing text");
        p=chat();p.a.step();p.a.f=conversation("hi");p.a.header="Wrong";p.a.drain();
        check(p.sends==0,"header changed before Send");
        p=plan(dm,"");p.a.f=inbox();p.a.step();
        p.a.f.nodes.get(3).json.put("label","New user");p.a.drain();
        check(p.a.tapped==-1&&p.typed==0&&p.sends==0,"reordered list");
        System.out.println(count+" simulated communication checks passed");
    }
}
