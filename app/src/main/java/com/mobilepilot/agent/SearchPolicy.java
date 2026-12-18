package com.mobilepilot.agent;

/** Search semantics only; no app-specific paths or coordinate guesses. */
final class SearchPolicy {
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
