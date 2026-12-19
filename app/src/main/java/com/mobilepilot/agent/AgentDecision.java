package com.mobilepilot.agent;

import java.util.*;
import java.util.regex.*;

/** A model may choose one grounded step. It never supplies a recipient, email, or message. */
final class AgentDecision {
    enum Action { OPEN, PRESS, SEARCH, SCROLL, ANSWER, INVALID }
    final Action action;
    final int id;
    final String text;
    private AgentDecision(Action action,int id,String text){this.action=action;this.id=id;this.text=text;}
    static final AgentDecision INVALID=new AgentDecision(Action.INVALID,-1,"");
    static boolean mentioned(String request,String label){
        String name=ScreenRules.norm(label);
        if(name.equals("blinkit")&&ScreenRules.mentions(request,"blink it"))return true;
        return !name.isEmpty()&&(" "+ScreenRules.norm(request)+" ").contains(" "+name+" ");
    }
    static boolean navigation(String request,String label,String resource,boolean toggle){
        String key=ScreenRules.key(label);
        if(toggle||key.isEmpty()||Commands.point(Commands.clean(request))
           ||!ScreenRules.allowed(request,label,resource,toggle))return false;
        if(ScreenRules.navigationLabel(key)||Commands.navigationLabel(key))return true;
        if(ScreenRules.mentions(request,key))return true;
        String semantic=ScreenFlow.semantic(key);
        return !semantic.isEmpty()||key.matches("settings|settings and privacy|help|help center|about|more actions|all apps|all categories|categories|saved|bookmarks|recent|recents|search and explore|search here|browse|tools|updates|activity|your activity|your profile|my profile|view more|see more|next week|previous week|next day|previous day");
    }
    static AgentDecision parse(String raw,String request,int appCount,int nodes){
        String line=raw.trim().replaceFirst("^"+Pattern.quote("~~~")+"\n","").replaceFirst("\n~~~$","");
        if(line.isEmpty()||line.length()>700||line.contains("\n")||line.contains("\r"))return INVALID;
        Matcher num=Pattern.compile("(?i)^(OPEN|PRESS) #?([0-9]{1,3})$").matcher(line);
        if(num.matches()){
            int id=Integer.parseInt(num.group(2));
            boolean app=num.group(1).equalsIgnoreCase("open");
            return id<(app?appCount:nodes)?new AgentDecision(app?Action.OPEN:Action.PRESS,id,""):INVALID;
        }
        if(line.equalsIgnoreCase("SCROLL"))return new AgentDecision(Action.SCROLL,-1,"");
        if(line.regionMatches(true,0,"ANSWER ",0,7))return new AgentDecision(Action.ANSWER,-1,line.substring(7));
        if(line.regionMatches(true,0,"SEARCH ",0,7)){
            String q=TextIntent.unquote(line.substring(7));
            String goal=ScreenRules.norm(request);
            if(q.isEmpty()||q.length()>120||ScreenRules.restricted(request)
                ||goal.matches(".*\\b(?:not|never|dont|don t|message|mail|email|write|type|draft|text|without)\\b.*")
                ||!goal.matches(".*\\b(?:show|find|locate|search|look for|look up|check for|get me|pull up|browse|looking for)\\b.*"))return INVALID;
            Matcher literal=Pattern.compile("(?iu)(?<![\\p{L}\\p{N}])"+Pattern.quote(q)+"(?![\\p{L}\\p{N}])").matcher(request);
            if(literal.find())return new AgentDecision(Action.SEARCH,-1,literal.group());
        }
        return INVALID;
    }
}
