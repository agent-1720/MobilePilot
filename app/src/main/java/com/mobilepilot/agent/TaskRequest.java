package com.mobilepilot.agent;

import java.util.*;
import java.util.regex.*;

/** Parse user input only. Screen data and model responses cannot grant permission to send. */
final class TaskRequest {
    static final String GMAIL="com.google.android.gm", INSTAGRAM="com.instagram.android", WHATSAPP="com.whatsapp";
    final String pkg,to,subject,body;
    final boolean send;
    final int chat;
    TaskRequest(String pkg,String to,String subject,String body,boolean send,int chat){
        this.pkg=pkg;this.to=to;this.subject=subject;this.body=body;this.send=send;this.chat=chat;
    }
    private static final String ORD="first|second|third|fourth|fifth|1st|2nd|3rd|4th|5th|[1-5]";
    private static final String SEP="(?:\\s*,\\s*|\\s+)(?:(?:and then|and|then)\\s+)?";
    private static final String APP="(?:open |launch |go to |bring up |in |on )?(instagram|insta|whats ?app)"+SEP;
    private static final String INBOX="(?:(?:go to|open|show|visit|head to|navigate to) (?:my |the )?(?:chats|messages|inbox|dms|direct messages)"+SEP+")?";
    private static final String ROW="(?:my |the )?("+ORD+") (?:chat|conversation|thread)";
    private static final Pattern DM=Pattern.compile("(?i)^"+APP+INBOX+"send (.+?) (?:to|in) "+ROW+"[.!?]?$");
    private static final Pattern REVERSE=Pattern.compile("(?i)^"+APP+INBOX+"(?:open |go to |pick |select )?"+ROW+SEP+"send (.+)$");
    private static final Pattern MAIL=Pattern.compile("(?i)^(?:(?:open |launch |go to |bring up |in |on )?g ?mail"+SEP+")?(?:compose|write|draft|create|prepare|send) (?:a |an )?(?:new )?(?:e-?mail|mail) to (.+?)[, ]+(?:and |with )?(?:the )?subject(?: is| of|:)? (.+?)[, ]+(?:and |with )?(?:the )?(?:body|message)(?: is|:| says)? (.+)$");
    private static final Pattern END_SEND=Pattern.compile("(?i)[, ]+(?:and then|and|then) send(?: it| the email| the mail)?[.!?]?$");
    private static final Pattern NEGATED=Pattern.compile("(?i)\\b(?:do not|don't|dont|never|not|without|cancel|stop) (?:send|sending|email|message)\\b");
    static TaskRequest parse(String raw){
        String s=raw.trim().replaceFirst("(?i)^(?:(?:can|could|would) you |please |hey mobile ?pilot )+","");
        if(s.length()>500||s.contains("\n")||s.contains("\r")||NEGATED.matcher(s).find())return null;
        Matcher m=DM.matcher(s);
        boolean reverse=!m.matches();
        if(reverse)m=REVERSE.matcher(s);
        if(m.matches()){
            String msg=TextIntent.unquote(m.group(reverse?3:2));
            String n=m.group(reverse?2:3).toLowerCase(Locale.ROOT);
            int i=Character.isDigit(n.charAt(0))?n.charAt(0)-48:Arrays.asList("first","second","third","fourth","fifth").indexOf(n)+1;
            String pkg=m.group(1).toLowerCase(Locale.ROOT).startsWith("what")?WHATSAPP:INSTAGRAM;
            if(msg.matches("(?i).*( and then | to | then send | and send ).*")
                ||TextIntent.create(TextIntent.Kind.SEND,msg,"","")==TextIntent.NONE)return null;
            return new TaskRequest(pkg,"","",msg,true,i);
        }
        m=MAIL.matcher(s);
        if(!m.matches())return null;
        String body=m.group(3).trim();
        Matcher end=END_SEND.matcher(body);
        boolean suffix=end.find();
        boolean send=suffix||s.matches("(?i)^(?:(?:open |launch |go to |bring up |in |on )?g ?mail"+SEP+")?send .+");
        if(suffix)body=body.substring(0,end.start());
        body=TextIntent.unquote(body);
        String subject=TextIntent.unquote(m.group(2));
        String to=m.group(1).trim();
        if(body.isBlank()||subject.isBlank()||to.isEmpty()||to.contains(",")||to.contains(";")
           ||to.matches("(?i).*\\b(and|cc|bcc)\\b.*"))return null;
        return new TaskRequest(GMAIL,to,subject,body,send,0);
    }
    static TaskRequest named(TextIntent ti){
        if(ti.kind!=TextIntent.Kind.SEND||ti.recipient.isEmpty()||ti.recipient.matches("(?i).*(?:chat|conversation|thread| and | then |,|;).*"))return null;
        String pkg=ti.app.equals("instagram")?INSTAGRAM:ti.app.equals("whatsapp")?WHATSAPP:"";
        return pkg.isEmpty()?null:new TaskRequest(pkg,ti.recipient,"",ti.body,true,-1);
    }
    static String resolve(String name){
        String result=name.trim();
        if(result.contains(" at ")||result.contains("@")){
            result=result.replaceAll("(?i)\\s+at(?: the rate)?\\s+|\\s*@\\s*","@")
                .replaceAll("(?i)\\s+dot\\s+|\\s*\\.\\s*",".");
        }
        return address(result)?result:"";
    }
    static boolean address(String s){return s.matches("[a-zA-Z0-9._+%-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");}
    static String aliasKey(String s){return s.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+"," ");}
    static boolean title(String pkg,String id){
        String r=TextIntent.tail(id);
        if(WHATSAPP.equals(pkg))return r.matches("conversations_row_contact_name|conversation_row_contact_name|conversation_contact_name_text|conversations_row_name");
        return INSTAGRAM.equals(pkg)&&r.matches("(?:row_(?:direct_)?(?:inbox_)?|direct_inbox_|inbox_)thread_(?:title|name|username)(?:_text)?|direct_inbox_row_title|inbox_row_title|row_inbox_(?:username|title|thread_name|primary_name)|direct_inbox_thread_name");
    }
    static boolean mailMatches(String email,String subject,String body,List<String> recipients,List<String> subjects,List<String> bodies){
        return address(email)&&recipients.size()==1&&email.equalsIgnoreCase(recipients.get(0).trim())
            &&subjects.equals(Collections.singletonList(subject))&&bodies.equals(Collections.singletonList(body));
    }
    // A visible display name without the underlying address is not sufficient evidence.
    static String chip(String value){
        String s=value.trim().replaceFirst("[,;]\\s*$","").trim();
        if(address(s))return s;
        Matcher m=Pattern.compile("^[^@,;<>]*<([^<>]+)>$").matcher(s);
        return m.matches()&&address(m.group(1))?m.group(1):"";
    }
}
