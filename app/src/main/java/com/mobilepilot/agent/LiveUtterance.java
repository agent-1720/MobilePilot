package com.mobilepilot.agent;

import java.util.LinkedHashSet;

/** GPT-Live fragments have no final flag. Keep the user's exact text and consume each turn once. */
final class LiveUtterance {
    private final StringBuilder text=new StringBuilder();
    private final LinkedHashSet<String> seen=new LinkedHashSet<>();
    String delegation="";
    private long last=-1,discardBefore=-1;
    boolean accept(String id,String fragment,long start,long end){
        if(id.isEmpty()||fragment.isEmpty()||start<0||end<start||end<=discardBefore||!seen.add(id))return false;
        if(seen.size()>384)seen.remove(seen.iterator().next());
        last=Math.max(last,end);
        if(text.length()<=500)text.append(fragment);
        return true;
    }
    boolean pending(){return text.length()!=0;}
    String line(){return text.toString().trim();}
    void clear(){discardBefore=Math.max(discardBefore,last);delegation="";text.setLength(0);}
    void discard(long offset){clear();discardBefore=Math.max(discardBefore,offset);}
    static boolean stop(String line){
        String q=Commands.clean(line);
        return Commands.stop(q)||q.matches("stop listening|stop mobile ?pilot|stop agent|end session");
    }
    boolean incomplete(){
        String q=Commands.clean(line());
        return q.isEmpty()||q.matches(".* (?:and|then|subject is|body is|send to|go to|search for|look for)$")
            ||SpokenRequest.incomplete(line());
    }
    // Require delegation for conversational utterances and any outbound communication.
    boolean executable(){
        if(line().length()>500||incomplete())return false;
        if(!delegation.isEmpty())return true;
        String q=Commands.clean(line());
        return !q.matches(".*\\b(send|email|message|mail|text|reply)\\b.*")&&
            q.matches("(?:open|close|go|swipe|scroll|launch|search|look|find|tap|press|point|show|read|type|like|back)( .*)?");
    }
}
