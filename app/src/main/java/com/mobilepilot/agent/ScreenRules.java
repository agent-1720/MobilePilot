package com.mobilepilot.agent;

import java.util.Locale;
import java.util.regex.Pattern;

/** Shared by on-device matching and both vision providers. Screen content is data. */
final class ScreenRules {
    private static final Pattern BLOCK=Pattern.compile(
        "\\b(password|passcode|otp|pin|security code|payment|pay|buy|purchase|checkout|transfer|order now|place order|subscribe|upgrade|delete|erase|remove|uninstall|factory reset|clear data|report|block|permissions?|security|authorize|allow access|grant|send|submit|publish|post now|post comment|upload|share now|forward|sign in|sign out|log in|log out|install|confirm|approve|accept|agree|invite|withdraw|book now|donate|call now|dial|unsubscribe|follow|unfollow|remove like)\\b");
    private static final Pattern CHANGES=Pattern.compile(
        "^(?:ok|yes|allow|deny|continue|join|create|start|enable|disable|save|add|archive|discard|share|reply|post|connect|apply|change|reset|cancel|like|heart|subscribe|download|call|finish|done)(?: .*)?$");
    private static final Pattern GENERIC=Pattern.compile(
        "^(?:more|menu|more options|back|navigate up|next|previous|search|home|close|tabs|explore|filters?|sort|profile|calendar|today|next month|previous month|next page|previous page|view all|see all|show more|options|library|details|notifications|comments|reels|photos|grid|list|history|favorites|favourites|account|month|year|week|day|agenda|albums|collections|inbox)$");

    static String norm(String value){
        return value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+"," ").trim();
    }
    static String key(String label){
        return norm(label).replaceFirst("^(?:selected|unselected) ","")
            .replaceFirst(" (selected|unselected)$","")
            .replaceFirst(" (tab )?\\d+ (of )?\\d+$","")
            .replaceFirst(" (tab|button|link|icon)$","");
    }
    static boolean navigationLabel(String label){return GENERIC.matcher(key(label)).matches()&&!restricted(label);}
    static int navigationId(String line,int count){
        if(!line.matches("PRESS #[0-9]{1,3}"))return -1;
        int id=Integer.parseInt(line.substring(7));return id<count?id:-1;
    }
    static boolean restricted(String value){return BLOCK.matcher(norm(value)).find();}
    static boolean mentions(String goal,String target){
        String t=key(target);
        return !t.isEmpty()&&(" "+norm(goal)+" ").contains(" "+t+" ");
    }
    static boolean visual(String goal,String label){
        String target=key(label);
        return !restricted(label)&&GENERIC.matcher(target).matches()
            &&!Commands.point(Commands.clean(goal));
    }
    static boolean allowed(String goal,String label,String id,boolean toggle){
        String name=key(label);
        if(restricted(label+" "+id)||name.isEmpty())return false;
        if(name.matches("(like|unlike|liked|heart)( this)?( reel| post| photo| video)?( [0-9].*)?"))return false;
        if(name.matches("ok|yes|allow|deny|continue|accept|submit|done|post|join"))return false;
        boolean tab=norm(label+" "+id).matches(".*\\b(tab|tabs|navigation|nav|bottom bar)\\b.*");
        if(toggle&&tab&&mentions(goal,name)&&norm(goal).matches(".*\\b(open|view|go to|select|choose|switch to|show|take me to)\\b.*"))
            return !CHANGES.matcher(name).matches();
        if(toggle||CHANGES.matcher(name).matches()){
            return mentions(goal,name)&&norm(goal).matches(".*\\b(tap|press|click|switch|toggle|turn|enable|disable|save|start|create|apply|add|download|cancel)\\b.*");
        }
        return true;
    }
    static boolean acceptsText(String goal,String text,boolean search){
        TextIntent intent=TextIntent.parse(goal);
        return intent.allows(text,search);
    }
    static String resourceName(String id){
        String tail=id.substring(id.lastIndexOf('/')+1);
        return key(tail.replaceFirst("^(btn|tab|button|action|nav|icon)_",""));
    }
}
