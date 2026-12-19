package com.mobilepilot.agent;

import java.util.Locale;
import java.util.regex.*;

// Pure speech and screen rules, shared by both audio modes and keyboard input.
final class Commands {
    static String clean(String s) {
        return s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]+"," ").trim()
                .replaceFirst("^(?:(?:hey )?mobile ?pilot |please |(?:can|could|would) you |now |then )+","")
                .replaceFirst(" (please|for me)$","").trim();
    }

    static String navigationRequest(String raw){
        String q=clean(raw.replaceAll("(?i)[,;] *+(?=open |show |tap |go to |take me |select |read |view )"," then "));
        return q.replaceFirst("^(?:i want to |i d like to |i need you to |let s |could you please )+","")
            .replaceAll("(^| (?:and|then) )(?:bring up|pull up|head to|navigate to|go into|take me into|jump to|bring me to|let me see|i want to see|check out) ","$1open ")
            .replaceAll("(^| (?:and|then) )(?:click on|hit|pick) ","$1tap ")
            .replaceAll(" (?:and after that|after that|followed by|next up) "," then ")
            .replaceAll(" (?:my |the )?(?:account page|profile page)(?= (?:and|then) |$)"," profile")
            .replaceAll(" (?:pic|pics|photograph)(?= (?:and|then) |$)"," photo")
            .replaceFirst("^(?:show me|open|go to) my instagram (?:profile|account)(?= |$)","open instagram then open my profile")
            .replaceFirst("^open (?:insta|instagram app)(?= (?:and|then) |$)","open instagram");
    }
    static boolean stop(String q) {
        return q.matches("stop( scrolling| scroll| now| it| task| the task)?|cancel( action| task| that)?|pause|never mind|nevermind");
    }
    static boolean home(String q) {
        return q.matches("go (to )?home( screen)?|home screen|(close|exit|leave|minimize) (this |the |current )?(app|application)|close instagram");
    }
    static String launchPrefix(String q) {
        Matcher m=Pattern.compile("^(?:open|launch) (?:the )?(.+?)(?: app)? (?:and|then)(?: .*)?$").matcher(q);
        return m.matches()?m.group(1).replace("calandar","calendar"):"";
    }
    static boolean here(String q) {
        return q.matches("(tap|press|click)( (on )?(here|this|there|it|that|that one))?|open (it|that|this one)");
    }
    static boolean like(String q) {
        return q.matches("(like|give a like to|heart) (this|the|current|this current)( (reel|post|photo|video|one))?|like it|tap (the )?like( button)?");
    }
    static boolean listLikes(String q) {
        return q.matches("(go to|open|view|show|see)( me)? (the )?likes( on (this|the) (post|reel|photo))?|show (me )?who liked (it|this|this post|this reel)");
    }
    static boolean reelRequest(String q) {
        return q.contains("reel") || q.startsWith("go to ");
    }
    static final Pattern PHOTO = Pattern.compile(
            "(?:open|show|tap|select|view)(?: me)? (?:on )?(?:(?:my|the) )?(first|1st|second|2nd|third|3rd|fourth|4th|fifth|5th|sixth|6th) (photo|picture|image|post)(?: (?:in|on|from) (?:my|the) (?:profile|account|grid))?");
    static int photo(String q) {
        Matcher m=PHOTO.matcher(q);
        if(!m.matches()) return 0;
        String[] ordinals={"first","second","third","fourth","fifth","sixth"};
        for(int i=0;i<ordinals.length;i++)
            if(m.group(1).equals(ordinals[i])||m.group(1).startsWith(String.valueOf(i+1)))return i+1;
        return 0;
    }
    static String navigation(String q) {
        String to=q.replaceFirst("^(go to|open|show( me)?|take me to|switch to|tap( on)?|visit|go back to) (my |the |your )?","");
        if(to.equals(q) && !q.matches("my (profile|account)|reels"))return "";
        if(to.matches("(my )?(instagram )?(account|profile)( page| tab)?"))return "profile";
        if(to.matches("reels( tab)?"))return "reels";
        if(to.matches("(search|explore)( tab)?"))return "search";
        if(to.matches("chats?|messages|inbox|dms?|direct messages"))return "chats";
        if(to.matches("(home )?feed"))return "feed";
        return "";
    }
    static String profileSequence(String q) {
        String[] parts=q.split(" (?:and then|and|then) ",2);
        return parts.length==2 && navigation(parts[0]).equals("profile") && photo(parts[1])>0 ? parts[1]:"";
    }
    static String afterLaunch(String q) {
        String tail=q.replaceFirst("^(?:open|launch|go to) instagram (?:and then |and |then )?","");
        return !q.equals(tail)&&(!navigation(tail).isEmpty()||photo(tail)>0||!profileSequence(tail).isEmpty()) ? tail:"";
    }
    static boolean comment(String label) {
        return label.matches("(?:open |show |view (?:all )?|see )?(?:[0-9]+ )?comments?(?: button| [0-9]+(?: [km])?)?");
    }
    static boolean negativeHeart(String label) {
        return label.matches("(unlike|liked|remove like|remove from liked posts|double tap to unlike)( .*)?");
    }
    static boolean positiveHeart(String label) {
        return label.matches("(like|double tap to like)( this)?( reel| post| photo| video)?( button)?( [0-9]+( [0-9]+)?( [km])?( likes?)?)?( double tap to like)?");
    }
    static boolean mediaDescription(String d,boolean photoOnly) {
        String s=d.replaceFirst("^pinned (post )?","");
        if(s.matches(".*\\b(profile picture|profile photo|avatar|highlight|story|stories)\\b.*"))return false;
        return s.matches((photoOnly?"(photo|picture|image|carousel)":"(photo|picture|image|post|carousel|video|reel)")+"( .*|$)");
    }
    static String target(String q) {
        return q.replaceFirst("^(?:tap|press|click|point to|point at|draw an arrow to|highlight|circle|where is|show me where) (?:on )?(?:the )?","")
                .replaceFirst(" (button|tab)$","");
    }
    static boolean point(String q) {
        return q.matches("(point to|point at|draw an arrow to|highlight|circle|where is|show me where) .+");
    }
    static boolean navigationLabel(String label) {
        return label.matches("(open |view |see |show )?(comments?|replies|followers|posts|reels|tagged|search|explore|profile|your profile|home|notifications|messages|inbox|back|navigate up|next month|previous month|today|day|week|month|year|schedule|agenda|calendar|next page|previous page)( tab| button)?") || comment(label);
    }

    // Input may be partial words, a cumulative hypothesis, or final transcript segments.
    static String merge(String old,String chunk,boolean segments) {
        if(old.isEmpty()||chunk.startsWith(old))return chunk;
        if(chunk.trim().isEmpty())return old+(chunk.isEmpty()?"":" ");
        if(old.trim().equalsIgnoreCase(chunk.trim()))return old;
        return old+((segments&&!old.endsWith(" ")&&!chunk.startsWith(" "))?" ":"")+chunk;
    }
}
