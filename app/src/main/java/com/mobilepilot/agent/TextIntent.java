package com.mobilepilot.agent;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Explicit user text, independent of any model-proposed payload. */
final class TextIntent {
    enum Kind { NONE, SEARCH, DRAFT, SEND }
    final Kind kind;
    final String body, recipient, app;
    private TextIntent(Kind k,String b,String r,String a){kind=k;body=b;recipient=r;app=a;}
    static final TextIntent NONE=new TextIntent(Kind.NONE,"","","");
    static String unquote(String s){
        s=s.trim();
        if(s.length()>=2&&((s.startsWith("\"")&&s.endsWith("\""))||(s.startsWith("“")&&s.endsWith("”"))||(s.startsWith("'")&&s.endsWith("'"))))return s.substring(1,s.length()-1);
        return s;
    }
    static TextIntent parse(String raw){return parse(raw,java.util.Collections.emptyList());}
    static TextIntent parse(String raw,java.util.Collection<String> authorizedNames){
        String q=raw.trim().replaceFirst("(?i)^(?:(?:hey )?mobile ?pilot[ ,]+|please\\s+|(?:can|could|would) you\\s+)+","");
        q=q.replaceFirst("(?i)^(?:pull up|bring up|head to|navigate to|go into) ","open ")
            .replaceFirst("(?i)^(?:look for|search up|find me|show me results for) ","search for ");
        String app="";
        // Resolve app suffixes against actual selected app display names. Longest
        // wins, so "Play Store" takes precedence over a shorter overlapping name.
        String longest="";
        for(String name:authorizedNames){
            if(name==null||name.isBlank())continue;
            Matcher actual=Pattern.compile("(?i)\\s+(?:on|in)\\s+"+Pattern.quote(name.trim())+"(?: app)?[.!?]?$").matcher(q);
            if(actual.find()&&name.length()>longest.length())longest=name;
        }
        if(!longest.isEmpty()){
            Matcher actual=Pattern.compile("(?i)\\s+(?:on|in)\\s+"+Pattern.quote(longest.trim())+"(?: app)?[.!?]?$").matcher(q);
            if(actual.find()){app=Commands.clean(longest);q=q.substring(0,actual.start());}
        }
        Matcher tail=Pattern.compile("(?i)\\s+(?:on|in)\\s+(Blink ?it|WhatsApp|Instagram|Telegram|Signal|YouTube|Chrome|Google|Gmail|Maps|Play Store|Facebook)(?: app)?\\.?$").matcher(q);
        if(tail.find()){String named=Commands.clean(tail.group(1));if(!app.isEmpty()&&!app.equals(named))return NONE;app=named;q=q.substring(0,tail.start());}
        Matcher lead=Pattern.compile("(?i)^(?:open|launch|go to) (?:the )?(.+?)(?: app)?(?:\\s*,\\s*|\\s+(?:and then|and|then)\\s+|\\s+)(?=(?:search|look up|look for|find|type|enter|write|fill in|input|insert|draft|send|message|text)\\b)").matcher(q);
        if(lead.find()){String named=Commands.clean(lead.group(1));if(!app.isEmpty()&&!app.equals(named))return NONE;app=named;q=q.substring(lead.end());}
        Matcher m=Pattern.compile("(?is)^(?:send (?:a )?message to|message|text) (.+?) (?:saying|with text|that says|:) (.+)$").matcher(q);
        if(m.matches())return create(Kind.SEND,m.group(2),m.group(1),app);
        m=Pattern.compile("(?is)^send (?:a message saying |message saying |(?:a )?message |(?:a )?text )?(.+?) to (.+)$").matcher(q);
        if(m.matches())return create(Kind.SEND,m.group(1),m.group(2),app);
        m=Pattern.compile("(?is)^send (?:message saying |message |text )?(.+?)(?: in this chat| to this chat)?$").matcher(q);
        if(m.matches())return create(Kind.SEND,m.group(1),"",app);
        m=Pattern.compile("(?is)^(?:search(?: for| up)?|look up|look for|find(?: me)?) (.+)$").matcher(q);
        if(m.matches())return create(Kind.SEARCH,m.group(1),"",app);
        m=Pattern.compile("(?is)^(?:type|enter|write|fill in|input|insert|draft) (.+)$").matcher(q);
        if(m.matches())return create(Kind.DRAFT,m.group(1),"",app);
        return NONE;
    }
    static TextIntent create(Kind k,String b,String r,String a){
        boolean quoted=b.startsWith("\"")&&b.endsWith("\"")||b.startsWith("“")&&b.endsWith("”");
        b=unquote(b);r=unquote(r);
        if(k==Kind.SEARCH&&!quoted)b=b.replaceFirst("[.!?]+$","").trim();
        if(k==Kind.SEND&&!quoted&&b.matches("(?is).*(?: and then | then send | then delete | then pay ).*"))return NONE;
        if(b.isBlank()||b.length()>300||r.length()>100)return NONE;
        // Avoid interpreting non-text send requests as a literal message.
        if(k==Kind.SEND&&b.matches("(?i)(?:it|this|that|the message|message|a message|the photo|a photo|the file|a file|the video|a video|money|payment|location|voice note|an image)\\.?"))return NONE;
        return new TextIntent(k,b,r,a);
    }
    boolean matchesApp(String pkg){
        return app.isEmpty()||(app.equals("blinkit")||app.equals("blink it"))&&pkg.equals("com.grofers.customer")||app.equals("whatsapp")&&(pkg.equals("com.whatsapp")||pkg.equals("com.whatsapp.w4b"))
            ||app.equals("instagram")&&pkg.equals("com.instagram.android")
            ||app.equals("telegram")&&pkg.equals("org.telegram.messenger")
            ||app.equals("signal")&&pkg.equals("org.thoughtcrime.securesms")
            ||app.equals("youtube")&&pkg.equals("com.google.android.youtube")
            ||app.equals("chrome")&&pkg.equals("com.android.chrome")
            ||app.equals("google")&&pkg.equals("com.google.android.googlequicksearchbox")
            ||app.equals("gmail")&&pkg.equals("com.google.android.gm")
            ||app.equals("maps")&&pkg.equals("com.google.android.apps.maps")
            ||app.equals("play store")&&pkg.equals("com.android.vending")
            ||app.equals("facebook")&&pkg.equals("com.facebook.katana");
    }
    // Speech recognition and the model may disagree about capitalization/spaces.
    // Only search queries permit equivalent spelling; execution uses the user's own query.
    static String searchKey(String s){return ScreenRules.norm(s).replace(" ","");}
    boolean allows(String value,boolean search){
        if(kind==Kind.NONE||value.isEmpty())return false;
        if(search)return kind==Kind.SEARCH&&searchKey(body).equals(searchKey(value))&&!searchKey(body).isEmpty()||kind==Kind.SEND&&!recipient.isEmpty()&&recipient.equals(value)
            ||kind==Kind.DRAFT&&body.equals(value);
        return kind!=Kind.SEARCH&&body.equals(value);
    }
    static boolean chatTask(String raw){return parse(raw).kind!=Kind.NONE;}
    static boolean chatResource(String value){
        String id=tail(value);
        return id.matches(".*(?:direct_thread|message_composer|message_input|conversation_contact_name|inbox_thread|row_thread_composer).*")
            ||id.equals("entry")||id.equals("compose_edit_text");
    }
    static String tail(String id){return id.substring(id.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);}
    static boolean composer(String pkg,String id,String hint){
        String r=tail(id),h=ScreenRules.norm(hint);
        if(pkg.equals("com.whatsapp")||pkg.equals("com.whatsapp.w4b"))return r.equals("entry")||r.equals("message_input");
        if(pkg.equals("com.instagram.android"))return r.matches("(row_thread_composer_edittext|direct_thread_composer_edittext|message_composer|message_input|composer_edit_text)")||h.matches("message|write a message|send a message|message here|type a message");
        return false;
    }
    static boolean sendButton(String label,String id){
        String l=ScreenRules.key(label),r=tail(id);
        return l.matches("send|send message")||l.isEmpty()&&r.matches("send|send_button|row_thread_composer_button_send|direct_thread_composer_send_button");
    }
    static boolean header(String id){return tail(id).matches("conversation_contact_name|conversation_contact_name_text|action_bar_title|thread_title|direct_thread_title|row_thread_header_title|direct_thread_title_text|direct_thread_header_title|action_bar_title_text|toolbar_title");}
}
