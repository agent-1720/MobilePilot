package com.mobilepilot.agent;

import java.util.*;
import java.util.regex.*;

/** Planner proposals are suggestions. Enforce the limits again on the phone. */
final class CloudPolicy {
    static final Set<String> ACTIONS=Set.of("open","press","point","tap","longpress","swipe","back","home","type","search","wait","done","blocked","reason");
    static boolean permits(String action,String text,int node,int x,int y,int nodes,boolean image,String raw,Set<String> scope){
        if(!ACTIONS.contains(action)||text==null||text.length()>700||text.indexOf('\0')>=0)return false;
        if(action.equals("blocked")||action.equals("reason"))return !text.isBlank();
        if(action.equals("wait"))return true;
        if(action.equals("open"))return scope.contains(text)&&text.matches("[A-Za-z0-9_.]+");
        if(nodes<0)return false;
        switch(action){
            case "press":case "point":case "type":return node>=0&&node<nodes;
            case "tap":case "longpress":return image&&x>=15&&x<=985&&y>=15&&y<=985&&ScreenRules.visual(raw,text);
            case "home":return Commands.home(Commands.clean(raw));
            case "swipe":return text.matches("up|down|left|right");
            case "done":return !text.isBlank();
            case "back":return true;
            case "search":return !literalSearch(raw,text).isEmpty();
            default:return false;
        }
    }
    static String literalSearch(String raw,String query){
        // The model may identify a phrase, never supply new text. Return the original spelling.
        if(query.isBlank()||query.length()>160||query.contains("\n")||query.contains("\r"))return "";
        String q=Commands.clean(raw);
        if(!q.matches(".*\\b(search|look up|look for|find|locate|results for|price of|check for|show me)\\b.*")
           ||q.matches(".*\\b(never|do not|don t|dont|without|cancel|send|message|password|otp|pin|pay|payment)\\b.*"))return "";
        Matcher m=Pattern.compile("(?iu)(?<![\\p{L}\\p{N}])"+Pattern.quote(query)+"(?![\\p{L}\\p{N}])").matcher(raw);
        if(!m.find())return "";
        String exact=m.group();
        return m.find()?"":exact;
    }
    static String firstSearch(String raw){
        // Do not submit follow-up instructions as part of a product or contact name.
        Matcher m=Pattern.compile("(?i)^(.+?)\\s*,?\\s+(?:and then|then|and|after that)\\s+(?:read|show|list|open|view|tell|compare|explain|sort|select|tap|go|find|check|look|scroll|choose|report|see|play|give|navigate|send|buy|order|add)\\b.*").matcher(raw);
        return m.matches()&&!m.group(1).matches(".*[\"“”].*")?m.group(1).replaceFirst(",$",""):raw;
    }
    static boolean complex(String raw){
        return Commands.clean(raw).matches(".*\\b(compare|analyze|analyse|summarize|summarise|cheapest|difference between|explain why)\\b.*");
    }
}
