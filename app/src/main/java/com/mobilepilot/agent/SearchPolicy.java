package com.mobilepilot.agent;

/** Search semantics only; no app-specific paths or coordinate guesses. */
final class SearchPolicy {
    static boolean unrelatedEditor(String hint,String label,String id){
        return ScreenRules.norm(hint+" "+label+" "+TextIntent.tail(id)).matches(".*\\b(address|message|email|comment|reply|coupon|promo|phone|location|password|otp|payment|card|note|delivery)\\b.*");
    }
    static final class Request {
        final String raw,next;
        Request(String raw,String next){this.raw=raw;this.next=next;}
    }
    static Request split(String raw){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile(
            "(?i)^(.+?)\\s+(?:and then|and|then)\\s+((?:read|show)(?: me)? (?:the )?(?:results|screen)|(?:open|view|scroll to) .+?)[.!?]?$").matcher(raw);
        if(m.matches()&&TextIntent.parse(m.group(1)).kind==TextIntent.Kind.SEARCH
            &&!m.group(1).matches(".*[\"“”].*"))return new Request(m.group(1),Commands.clean(m.group(2)));
        return new Request(raw,"");
    }
    static boolean resultLabel(String text,String id,String query){
        String k=TextIntent.searchKey(text),q=TextIntent.searchKey(query);
        if(q.length()<2||!k.contains(q)||ScreenRules.restricted(text+" "+id))return false;
        String role=ScreenRules.norm(TextIntent.tail(id));
        return !role.matches(".*\\b(query|input|suggestion|recent|history|typeahead|edit)\\b.*")
            &&!ScreenRules.key(text).matches("(?:search|find|looking for|suggestions|recent searches)(?: .*)?")
            &&(k.length()>q.length()||role.matches(".*\\b(result|product|item|title)\\b.*"));
    }
    static boolean field(String label,String hint,String id,boolean imeSearch){
        String s=ScreenRules.norm(label+" "+hint),r=ScreenRules.norm(TextIntent.tail(id));
        return imeSearch||s.matches(".*\\b(search|find|look up)\\b.*")||r.matches(".*\\b(search|query|searchbox|searchbar|searchview)\\b.*")||r.matches(".*search(edit|text|input|field|box|bar).*");
    }
    static int control(String label,String id){
        if(ScreenRules.restricted(label+" "+id))return 0;
        String s=ScreenRules.key(label),r=ScreenRules.norm(TextIntent.tail(id));
        if(s.matches("search|open search|search here|search button|find|look up"))return 3;
        if(s.matches("search (for .+|in .+|products.*|items.*|anything.*|[a-z0-9].*)")&&!s.matches("search (results|history|suggestions|settings|filters|by .+).*"))return 2;
        if(r.matches("(?:btn |button |icon |tab |nav |action )?search(?: (?:bar|box|button|icon|tab|view|container|input|layout|text|field))*")||r.matches("search(bar|box|button|icon|view)"))return 1;
        return 0;
    }
}
