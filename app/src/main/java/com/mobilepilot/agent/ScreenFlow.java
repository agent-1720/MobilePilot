package com.mobilepilot.agent;

import java.util.*;
import java.util.regex.*;

/**
 * Deterministic execution of explicit sequences on unfamiliar screens.
 * There are no package names or per-application coordinates in this class.
 */
final class ScreenFlow {
    static final class Item {
        final int id,owner; final String label,resource;
        final boolean enabled,selected,toggle;
        Item(int id,String label,String resource,boolean enabled,boolean selected,boolean toggle){
            this(id,label,resource,enabled,selected,toggle,id);
        }
        Item(int id,String label,String resource,boolean enabled,boolean selected,boolean toggle,int owner){
            this.owner=owner;this.id=id;this.label=label;this.resource=resource;
            this.enabled=enabled;this.selected=selected;this.toggle=toggle;
        }
    }
    static final class Screen {
        final String pkg;
        final long revision;
        final List<Item> items;
        Screen(String pkg,long revision,List<Item> items){
            this.pkg=pkg;this.revision=revision;this.items=items;
        }
    }
    enum Kind { LAUNCH,TAP,SCROLL,WAIT,PLAN,STOP,FINISH }
    static final class Next {
        final Kind kind;final int id;final String text;
        Next(Kind kind,int id,String text){this.kind=kind;this.id=id;this.text=text;}
    }
    private static final Pattern VERB=Pattern.compile("^(scroll to|scroll down to|open|launch|tap|press|click|select|choose|show me|show|go to|take me to|switch to|view) (?:on )?(?:the )?(.+)$");
    private static final Pattern SPLIT=Pattern.compile(" (?:and then|then|and) (?=open |tap |press |go to |click |launch |view |select |choose |show |switch |take me |look |search |find |explain |read |type |enter |scroll |tell |play |like |summarize )");
    static String semantic(String label){
        String k=ScreenRules.key(label);
        if(k.matches("(my |your )?(profile|account)"))return "profile";
        if(k.matches("(my |your )?(inbox|chats|messages|direct messages|dms)"))return "messages";
        if(k.matches("preferences|settings|settings and privacy|settings and activity"))return "settings";
        if(k.matches("alerts|notifications"))return "notifications";
        if(k.matches("search and explore|search|find"))return "search";
        return "";
    }
    private final String[] parts;
    private int index;
    private long waitSince=-1;
    private String packageExpected="",previousPackage="";
    private long previousRevision;
    private boolean awaitingTap,scrolling;
    private final Set<Long> pages=new HashSet<>();
    private String lastTarget="";

    ScreenFlow(String goal){parts=SPLIT.split(goal,10);}
    private Next result(Kind k,String s){return new Next(k,-1,s);}
    boolean consumeNavigation(String label){
        String t=target(),k=ScreenRules.key(label),concept=semantic(t);
        if(t.isEmpty()||!(t.equals(k)||!concept.isEmpty()&&concept.equals(semantic(k))))return false;
        index++;return true;
    }
    boolean compound(){return parts.length>1;}
    String step(){return index<parts.length?parts[index]:"";}
    String remaining(){return String.join(" then ",Arrays.copyOfRange(parts,index,parts.length));}
    String target(){
        Matcher m=VERB.matcher(step());
        if(!m.matches())return "";
        return ScreenRules.key(m.group(2));
    }
    String appName(){
        if(!step().matches("(open|launch|go to|switch to) .+"))return "";
        return target().replaceFirst(" app$","").replace("calandar","calendar");
    }
    private Next waitFor(long now,String message){
        if(waitSince<0)waitSince=now;
        return result(Kind.WAIT,message);
    }
    private long elapsed(long now){return waitSince<0?0:now-waitSince;}
    Next next(Screen screen,String app,long now){
        if(!packageExpected.isEmpty()){
            if(screen==null||!screen.pkg.equals(packageExpected)){
                if(elapsed(now)>5000)return result(Kind.STOP,"App did not open or screen access is restricted");
                return waitFor(now,"Opening app");
            }
            previousPackage=packageExpected;packageExpected="";waitSince=-1;
        }
        if(scrolling){
            if(screen==null||!screen.pkg.equals(previousPackage))return result(Kind.STOP,"List unavailable");
            if(screen.revision==previousRevision){
                if(elapsed(now)<1250)return waitFor(now,"Waiting for list");
                return result(Kind.STOP,"List did not move");
            }
            if(elapsed(now)<350)return waitFor(now,"Waiting for list");
            scrolling=false;
        }
        if(awaitingTap){
            if(screen!=null&&!screen.pkg.equals(previousPackage))return result(Kind.STOP,"App changed during the task");
            if(screen==null||screen.revision==previousRevision){
                if(elapsed(now)<1550)return waitFor(now,"Checking "+lastTarget);
                return result(Kind.STOP,"Tapped "+lastTarget+" once. No visible change.");
            }
            awaitingTap=false;waitSince=-1;
        }
        if(index==parts.length)return result(Kind.FINISH,"Screen updated · "+lastTarget);
        String target=target();
        if(target.isEmpty()||Commands.point(step())||Commands.here(step())||Commands.like(step()))
            return result(Kind.PLAN,remaining());
        if(!app.isEmpty()){
            index++;lastTarget=target;packageExpected=app;waitSince=now;
            return result(Kind.LAUNCH,app);
        }
        if(screen==null)return result(index==0?Kind.PLAN:Kind.STOP,index==0?remaining():"Screen unavailable");
        if(!previousPackage.isEmpty()&&!previousPackage.equals(screen.pkg))return result(Kind.STOP,"App changed during the task");
        String concept=semantic(target);int high=0,count=0;
        Item best=null;
        for(Item item:screen.items){
            if(!item.enabled&&!step().startsWith("scroll "))continue;
            String key=ScreenRules.key(item.label);
            int score=target.equals(key)?4:
                key.equals("open "+target)||key.equals("view "+target)?2:
                key.isEmpty()&&ScreenRules.resourceName(item.resource).equals(target)?2:
                !concept.isEmpty()&&concept.equals(semantic(key))?1:0;
            if(score>high){high=score;count=1;best=item;}
            else if(score==high&&score>0&&best!=null&&best.owner!=item.owner)count++;
        }
        if(count>1)return result(Kind.STOP,"More than one visible "+target+". Stopped.");
        if(best==null){
            if(step().startsWith("scroll ")){
                if(pages.size()>=4||!pages.add(screen.revision))return result(Kind.STOP,"Could not find "+target);
                previousRevision=screen.revision;previousPackage=screen.pkg;scrolling=true;waitSince=now;
                return result(Kind.SCROLL,target);
            }
            if(index>0&&elapsed(now)<550)return waitFor(now,"Finding "+target);
            return result(Kind.PLAN,remaining());
        }
        if(step().startsWith("scroll ")){
            pages.clear();index++;lastTarget=target;previousPackage=screen.pkg;waitSince=now;
            return result(index==parts.length?Kind.FINISH:Kind.WAIT,"Found "+target);
        }
        if(!ScreenRules.allowed(step(),best.label.isEmpty()?target:best.label,best.resource,best.toggle))
            return result(Kind.STOP,"Restricted or unclear action · "+target);
        index++;waitSince=now;lastTarget=target;
        if(best.selected&&parts[index-1].matches("(go to|switch to|open|show|view) .+")){
            return result(index==parts.length?Kind.FINISH:Kind.WAIT,"Already on "+target);
        }
        previousPackage=screen.pkg;previousRevision=screen.revision;awaitingTap=true;
        return new Next(Kind.TAP,best.id,target);
    }
}
