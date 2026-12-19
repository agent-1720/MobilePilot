package com.mobilepilot.agent;

import java.util.Locale;

/** Join only unfinished dictation. Never attach a later "send" to a finished draft. */
final class SpokenRequest {
    private String pending="";
    void clear(){pending="";}
    boolean waiting(){return !pending.isEmpty();}
    static boolean incomplete(String raw){
        String q=Commands.clean(raw);
        if(q.isEmpty()||Commands.stop(q))return false;
        if(q.matches(".*\\b(?:compose|write|draft|prepare|create) (?:a |an )?(?:new )?(?:mail|email|e mail)\\b.*")){
            return !q.matches(".*\\bsubject(?: is)? .+ (?:body|message)(?: is| says)? .+")||
                q.matches(".*\\b(?:and|body is|message is|subject is|the body|the subject)$");
        }
        if(q.matches(".*\\b(?:instagram|insta|whatsapp|whats app)\\b.*\\bsend .+ to (?:the )?(?:first|second|third|fourth|fifth|[1-5](?:st|nd|rd|th)?)"))return true;
        return q.matches("(?:open|launch|go to|search for|look for|look up|find|type|enter)|.*\\b(?:search for|look for|look up|and then|send to|and send|and the subject is|and the body is)$")
           ||q.matches("(?:open|launch|go to|bring up) .+ (?:and|then|send .+ to)$");
    }
    String accept(String line){
        String prefix=pending;clear();
        String q=Commands.clean(line);
        if(!prefix.isEmpty()&&!Commands.stop(q)&&!q.matches("(?:open|launch|stop|cancel|end session|never mind|start over)(?: .*)?")){
            if(!line.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT))){
                String next=line.replaceFirst("(?i)^then ","");
                line=prefix.replaceFirst("[.,:!?]+$","")+" "+next;
            }
        }
        if(line.length()>500)return line;
        if(incomplete(line)){pending=line;return "";}
        return line;
    }
}
