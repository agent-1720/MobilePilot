package com.mobilepilot.agent;

import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;
import static com.mobilepilot.agent.UniversalActions.*;

/** One explicit communication task. No sending through an arbitrary model-selected control. */
final class CommunicationTask {
    final FreefallPlanner p;
    final UniversalActions a;
    final TaskRequest task;
    final int token;
    final ChatRows rows=new ChatRows();
    long until,verifiedAt;
    String address="",recipient="",reason="";
    int composeWindow=-1;
    boolean openedInbox,openedChat,enteredApp,writing;
    CommunicationTask(FreefallPlanner p,TaskRequest task){
        this.p=p;this.a=p.a;this.task=task;this.token=p.generation;
    }
    boolean live(){return token==p.generation&&p.active()&&p.communication==this&&!p.v.editing();}
    void start(){
        if(!live())return;
        if(!p.v.scope.contains(task.pkg)||PilotService.blocked(task.pkg)){
            p.finish("Choose "+(task.chat==0?"Gmail":task.pkg.equals(TaskRequest.INSTAGRAM)?"Instagram":"WhatsApp")+" in MobilePilot before starting");return;
        }
        if(task.chat==0){compose();return;}
        // The temporary request permits selected chat inspection only. No generic text
        // planning runs until a row is bound to its matching conversation header.
        p.textIntent=TextIntent.create(TextIntent.Kind.SEND,task.body,task.to,appName());
        if(p.textIntent==TextIntent.NONE){p.finish("Unsupported message");return;}
        if(!p.v.session.openedRecently(task.pkg)&&!a.launch(task.pkg)){
            p.finish("Could not launch "+appName());return;
        }
        stage("Looking for chats","Could not identify the inbox or conversation titles",8500);
    }
    String appName(){return task.pkg.equals(TaskRequest.INSTAGRAM)?"instagram":"whatsapp";}
    void stage(String status,String failure,int ms){
        reason=failure;until=SystemClock.elapsedRealtime()+ms;p.v.say(status);await();
    }
    void await(){
        if(!live())return;
        if(SystemClock.elapsedRealtime()>=until){p.finish(reason);return;}
        a.waitForUi(()->{
            if(!live())return;
            a.clearUiWait();
            if(SystemClock.elapsedRealtime()>=until){p.finish(reason);return;}
            Frame f=a.localScreen();
            if(f==null||!task.pkg.equals(f.pkg)){
                if(enteredApp&&f!=null)p.finish("App changed · stopped");
                else await();
                return;
            }
            enteredApp=true;
            if(task.chat==0)inspectMail(f);else inspectChat(f);
        },280);
    }
    void compose(){
        String name=task.to;
        address=TaskRequest.resolve(name);
        if(address.isEmpty())address=p.v.getSharedPreferences("mailNames",0).getString(TaskRequest.aliasKey(name),"");
        if(!TaskRequest.address(address)){
            p.finish("No exact address for "+clean(name,60)+". Use Set Gmail recipient name or say the full address.");return;
        }
        try{
            // Pin the explicit recipient, subject and body to the Gmail package.
            Uri mail=Uri.parse("mailto:"+Uri.encode(address,"@")+"?subject="+Uri.encode(task.subject)+"&body="+Uri.encode(task.body));
            Intent i=new Intent(Intent.ACTION_SENDTO,mail).setPackage(TaskRequest.GMAIL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            PilotService.instance.startActivity(i);
            stage("Checking Gmail draft","Gmail draft could not be verified · no send attempted",6500);
        }catch(Exception e){p.finish("Could not start Gmail compose");}
    }
    static final class Draft {
        final List<String> recipients=new ArrayList<>(), subjects=new ArrayList<>(), bodies=new ArrayList<>();
        int button=-1;
        boolean extra;
        boolean matches(String address,TaskRequest t){
            return !extra&&TaskRequest.mailMatches(address,t.subject,t.body,recipients,subjects,bodies);
        }
    }
    Draft inspect(Frame f){
        Draft d=new Draft();
        for(Node n:f.nodes){
            String id=TextIntent.tail(n.json.optString("resource"));
            String label=n.json.optString("label"),hint=ScreenRules.key(n.json.optString("hint"));
            boolean edit=n.json.optBoolean("editable");
            String value=edit?n.json.optString("text"):label;
            if(id.matches(".*attachment.*(?:preview|tile|chip|container|name).*|attachment|attachment_view|attachment_item"))d.extra=true;
            if(id.matches("cc|bcc|cc_field|bcc_field")||hint.equals("cc")||hint.equals("bcc")){
                if(!value.trim().isEmpty()&&!value.matches("(?i)b?cc:?"))d.extra=true;
            }else if(id.matches("to|to_field|recipient_to|to_recipients")||edit&&hint.equals("to")){
                if(!value.trim().isEmpty())d.recipients.add(TaskRequest.chip(value));
            }else if(id.matches("subject|subject_field")||edit&&hint.equals("subject"))d.subjects.add(value);
            else if(id.matches("body|body_field|email_body|compose_body")||edit&&hint.matches("compose email|body|message body"))
                d.bodies.add(value);
            if(n.owner==n.index&&id.matches("send|send_button|action_send")&&ScreenRules.key(label).matches("send|send email|send message")){
                if(d.button!=-1)d.extra=true;
                d.button=n.index;
            }
        }
        return d;
    }
    void inspectMail(Frame f){
        Draft d=inspect(f);
        if(!d.matches(address,task)){
            verifiedAt=0;
            reason="Review Gmail draft · couldn't verify "+(d.extra?"attachments or extra recipients":d.recipients.size()!=1||!address.equalsIgnoreCase(d.recipients.get(0))?"the exact To address":"subject and body")+". No send attempted.";
            await();return;
        }
        if(!task.send){p.finish("Gmail draft verified · not sent");return;}
        if(d.button<0){reason="Draft ready · Send control not verified";await();return;}
        long now=SystemClock.elapsedRealtime();
        if(verifiedAt==0){verifiedAt=now;composeWindow=f.window;await();return;}
        if(composeWindow!=f.window){p.finish("Draft window changed · stopped");return;}
        if(now-verifiedAt<400){await();return;}
        Frame fresh=a.localScreen();
        if(fresh==null||!task.pkg.equals(fresh.pkg)||fresh.window!=f.window||fresh.stamp()!=f.stamp()
            ||!inspect(fresh).matches(address,task)){p.finish("Draft changed · stopped");return;}
        AccessibilityNodeInfo target=a.node(fresh,d.button);
        if(!live()||a.sent||target==null||!target.isClickable()||!target.isEnabled()||!target.isVisibleToUser()
            ||!task.pkg.equals(a.pkg(target))||!f.bounds.contains(fresh.nodes.get(d.button).box.centerX(),fresh.nodes.get(d.button).box.centerY())){
            p.finish("Gmail send unavailable");return;
        }
        a.sent=true;a.lastPhoneAction=SystemClock.uptimeMillis();
        boolean sent=target.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        p.finish(sent?"Gmail Send tapped · delivery unverified":"Gmail send uncertain · check Sent");
    }
    void inspectChat(Frame f){
        if(!openedChat&&task.chat<0&&a.recipientVisible(f,p.textIntent)){
            for(Node n:f.nodes)if(n.json.optBoolean("editable")&&a.composer(a.node(f,n.index))){
                openedChat=true;p.boundTextPackage=task.pkg;break;
            }
        }
        if(openedChat){
            if(!a.recipientVisible(f,p.textIntent)){
                if(writing){p.finish("Chat changed · stopped before Send");return;}
                await();return;
            }
            for(Node n:f.nodes){
                if(!n.json.optBoolean("editable"))continue;
                AccessibilityNodeInfo current=a.node(f,n.index);
                if(!a.composer(current))continue;
                String value=a.entered(current);
                if(!value.isEmpty()&&!value.equals(task.body)){p.finish("Existing draft preserved · no send attempted");return;}
                if(writing&&!value.equals(task.body)){p.finish("Message changed · stopped");return;}
                if(!writing&&!value.isEmpty()){p.finish("There is already a draft in this chat");return;}
                if(!writing){
                    a.observed=f;
                    p.dispatch("type_text",obj("frame_id",f.id,"node_id",n.index,"text",task.body));
                    return;
                }
                int sendId=-1;
                for(Node button:f.nodes){
                    if(button.owner!=button.index||!TextIntent.sendButton(button.json.optString("label"),button.json.optString("resource")))continue;
                    if(sendId!=-1){p.finish("Multiple Send controls · check draft");return;}
                    sendId=button.index;
                }
                if(sendId!=-1){
                    a.observed=f;
                    p.dispatch("tap_node",obj("frame_id",f.id,"node_id",sendId));return;
                }
            }
            await();return;
        }
        List<ChatRows.Row> candidates=new ArrayList<>();
        for(Node item:f.nodes){
            String id=item.json.optString("resource");
            if(!TaskRequest.title(task.pkg,id))continue;
            if(!item.actionable||item.box.top<f.bounds.top||item.box.bottom>f.bounds.bottom){
                p.finish("Can't reliably count visible chats");return;
            }
            candidates.add(new ChatRows.Row(item.owner,item.index,item.box.centerY(),item.json.optString("label")));
        }
        if(!candidates.isEmpty()||rows.snapshotExists()){
            ChatRows.Row chosen=rows.stable(candidates,task.chat,task.to,f.window,SystemClock.elapsedRealtime());
            if(rows.ambiguous){p.finish("Chat order changed or name is ambiguous · stopped");return;}
            if(chosen==null){reason=task.chat>0?"Can't verify chat "+task.chat+" in the visible inbox":"No unique matching contact in visible chats";await();return;}
            Frame fresh=a.localScreen();
            if(fresh==null||fresh.window!=f.window||!task.pkg.equals(fresh.pkg)||fresh.stamp()!=f.stamp()){
                p.finish("Inbox changed · stopped");return;
            }
            recipient=chosen.name;
            p.boundTextPackage=task.pkg;
            p.textIntent=TextIntent.create(TextIntent.Kind.SEND,task.body,recipient,appName());
            if(p.textIntent==TextIntent.NONE||!p.textIntent.recipient.equals(recipient)
                ||!a.activate(fresh,chosen.id,"open chat")){
                p.finish("Chat row unavailable · stopped");return;
            }
            openedChat=true;stage("Verifying conversation","Could not verify chat title and message field",5500);return;
        }
        if(!openedInbox){
            int owner=-1,id=-1;
            for(Node n:f.nodes){
                if(!n.actionable||n.toggle)continue;
                String key=ScreenRules.key(n.json.optString("label"));
                String res=TextIntent.tail(n.json.optString("resource"));
                if(!res.matches("action_bar_inbox_button|direct_inbox_button|direct_tab|direct_tab_icon|direct_tab_button|direct_tab_container|inbox_tab|messenger_tab|messages_tab")
                    &&!key.matches("(?:direct messages|messages|inbox|chats|messenger|dms)(?: [0-9]+ (?:unread )?(?:messages|notifications|items))?"))continue;
                if(owner>=0&&owner!=n.owner){p.finish("More than one inbox button");return;}
                owner=n.owner;id=n.index;
            }
            if(id>=0){
                if(!a.activate(f,id,"open messages")){p.finish("Could not open inbox");return;}
                openedInbox=true;stage("Reading visible chats","Conversation titles unavailable · no message sent",5500);return;
            }
        }
        await();
    }
    void result(boolean ok,String status){
        if(!live())return;
        if(a.sent){p.finish(ok?"Message Send tapped · delivery unverified":"Send uncertain · check chat");return;}
        if(!ok||!p.lastDispatch.equals("type_text")){p.finish(status);return;}
        writing=true;stage("Checking message before sending","No verified Send button · check draft",4000);
    }
}
