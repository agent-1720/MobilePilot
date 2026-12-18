package com.mobilepilot.agent;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

final class DirectControls {
 final UniversalLiveService v;
 final UniversalActions a;
 static final String INSTAGRAM="com.instagram.android";
 DirectControls(UniversalLiveService v){this.v=v;this.a=v.actions;}
 static String norm(String s){return UniversalActions.norm(s);}
 static String id(AccessibilityNodeInfo n){String s=UniversalActions.resource(n);return s.substring(s.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);}
 static String text(AccessibilityNodeInfo n){return norm(UniversalActions.str(n.getText()));}
 static String desc(AccessibilityNodeInfo n){return norm(UniversalActions.str(n.getContentDescription()));}
 static boolean valid(AccessibilityNodeInfo n){return n!=null&&n.isVisibleToUser()&&n.isEnabled()&&!n.isPassword()&&INSTAGRAM.equals(UniversalActions.str(n.getPackageName()));}
 static boolean matches(AccessibilityNodeInfo n,String pattern){return text(n).matches(pattern)||desc(n).replaceFirst(" (?:selected|unselected)$","").replaceFirst(" (?:tab )?[1-9] (?:of )?[1-9]$","").matches(pattern);}
 void collect(AccessibilityNodeInfo n,List<AccessibilityNodeInfo> list,int depth,int[] budget){if(n==null||depth>35||--budget[0]<0)return;if(valid(n))list.add(n);for(int i=0;i<n.getChildCount()&&budget[0]>0;i++)collect(n.getChild(i),list,depth+1,budget);}
 List<AccessibilityNodeInfo> nodes(AccessibilityNodeInfo root){List<AccessibilityNodeInfo> out=new ArrayList<>();collect(root,out,0,new int[]{1800});return out;}
 Rect rect(AccessibilityNodeInfo n){Rect r=new Rect();n.getBoundsInScreen(r);return r;}
 AccessibilityNodeInfo clickable(AccessibilityNodeInfo n){for(int i=0;i<4&&valid(n);i++,n=n.getParent()){if(a.forbiddenLabel(UniversalActions.label(n)+" "+id(n)))return null;if(n.isClickable())return n;}return null;}
 void add(Map<String,AccessibilityNodeInfo> m,AccessibilityNodeInfo n){AccessibilityNodeInfo p=clickable(n);if(p!=null)m.put(UniversalActions.signature(p),p);}
 boolean finish(String message){v.planner.finish(message);return true;}
 boolean click(AccessibilityNodeInfo root,AccessibilityNodeInfo n,String message){AccessibilityNodeInfo current=a.root();if(current==null||current.getWindowId()!=root.getWindowId()||!INSTAGRAM.equals(a.pkg(current)))return false;
 String signature=UniversalActions.signature(n);List<AccessibilityNodeInfo> matched=new ArrayList<>();for(AccessibilityNodeInfo item:nodes(current))if(UniversalActions.signature(item).equals(signature))matched.add(item);
 if(matched.size()!=1)return false;boolean ok=a.click(matched.get(0));if(ok){finish(message);return true;}return false;}
 String navIds(String nav){switch(nav){case "profile":return "profile_tab|profile_tab_icon|profile_tab_avatar|tab_avatar";case "reels":return "clips_tab|reels_tab|clips_tab_icon";case "search":return "search_tab|search_tab_icon|explore_tab|action_bar_search_button";case "chats":return "action_bar_inbox_button|direct_inbox_button|direct_tab|direct_tab_icon|direct_tab_button|direct_tab_container|inbox_tab|messenger_tab|messages_tab";case "feed":return "feed_tab|home_tab|feed_tab_icon";default:return "(?!)";}}
 String navLabels(String nav){switch(nav){case "profile":return "(your |my )?profile( tab| button)?";case "reels":return "reels( tab| button)?";case "search":return "(search|search and explore|explore)( tab| button)?";case "chats":return "(messages|direct|direct messages|inbox|messenger|chats|dm|dms)( tab| button)?";case "feed":return "(home|feed)( tab| button)?";default:return "(?!)";}}
 AccessibilityNodeInfo navTarget(List<AccessibilityNodeInfo> nodes,Rect window,String target){Map<String,AccessibilityNodeInfo> exact=new LinkedHashMap<>(),labels=new LinkedHashMap<>();for(AccessibilityNodeInfo n:nodes){Rect b=rect(n);if(b.isEmpty()||!window.contains(b.centerX(),b.centerY()))continue;boolean edge=b.centerY()<window.top+window.height()*.19||b.centerY()>window.top+window.height()*.84;if(!edge||("profile".equals(target)&&b.centerY()<window.centerY()))continue;if(id(n).matches(navIds(target)))add(exact,n);else if(matches(n,navLabels(target)))add(labels,n);}Map<String,AccessibilityNodeInfo> choice=exact.isEmpty()?labels:exact;return choice.size()==1?choice.values().iterator().next():null;}
 boolean reel(List<AccessibilityNodeInfo> nodes) {
    for(AccessibilityNodeInfo n:nodes) {
        if(id(n).matches(".*(clips_viewer|clips_video|reels?_viewer|clips_media|clips_player|reels?_player|clips_like_button).*")
           ||id(n).matches("clips_tab|reels_tab")&&n.isSelected()
           ||matches(n,"reels( tab)?( selected)?")&&n.isSelected()
           ||desc(n).matches("(like|unlike) (this )?reel( button)?")) return true;
    }
    return false;
 }

 boolean likeRequest(String q){return Commands.like(q);}
 static final class Heart {
    AccessibilityNodeInfo target;
    boolean selected;
 }
 Heart heart(List<AccessibilityNodeInfo> list,Rect screen) {
    Map<String,Heart> candidates=new LinkedHashMap<>();
    for(AccessibilityNodeInfo n:list){
        String d=desc(n),t=text(n);
        if(id(n).matches(".*(comments?_sheet|comments?_thread|comment_composer|comment_text_input|comment_list|replies_list).*")
            ||n.isEditable()&&d.contains("comment"))return null;
        boolean off=Commands.positiveHeart(d)||Commands.positiveHeart(t);
        boolean on=Commands.negativeHeart(d)||Commands.negativeHeart(t);
        if(!off&&!on)continue;
        AccessibilityNodeInfo p=clickable(n);
        if(p==null||!screen.contains(rect(p).centerX(),rect(p).centerY()))continue;
        boolean other=false;
        AccessibilityNodeInfo parent=n;
        for(int i=0;i<5&&parent!=null;i++,parent=parent.getParent()) {
            if(id(parent).matches(".*(comment|reply|story|likers|like_count|likes_count).*"))other=true;
        }
        if(other||rect(p).width()>screen.width()*.55)continue;
        String sig=UniversalActions.signature(p);
        Heart h=candidates.get(sig);
        if(h==null){h=new Heart();h.target=p;candidates.put(sig,h);}
        h.selected|=on||n.isSelected()||n.isChecked()||p.isSelected()||p.isChecked()
                ||Commands.negativeHeart(desc(p))||Commands.negativeHeart(text(p));
    }
    return candidates.size()==1?candidates.values().iterator().next():null;
 }
 boolean sameInstagram(AccessibilityNodeInfo root,int win){
    return root!=null&&root.getWindowId()==win&&INSTAGRAM.equals(a.pkg(root))&&a.bounds(root)!=null;
 }
 boolean like(AccessibilityNodeInfo root,List<AccessibilityNodeInfo> list,String q){
    boolean needsReel=Commands.reelRequest(q);
    if(needsReel&&!reel(list))return finish("Open the reel first. Say Show likes for the list.");
    Heart h=heart(list,a.bounds(root));
    if(h==null)return finish("I can’t identify one Like button. Open the post on its own.");
    if(h.selected)return finish("Already liked");
    int win=root.getWindowId();
    AccessibilityNodeInfo fresh=a.root();
    if(!sameInstagram(fresh,win))return finish("Screen changed");
    List<AccessibilityNodeInfo> now=nodes(fresh);
    Heart next=heart(now,a.bounds(fresh));
    if(next==null||needsReel&&!reel(now)||!h.target.equals(next.target)
            ||!UniversalActions.signature(h.target).equals(UniversalActions.signature(next.target)))return finish("Reel or button changed");
    if(next.selected)return finish("Already liked");
    if(!a.click(next.target))return finish("Like unavailable");
    v.say("Checking Like…");
    verifyLike(v.planner.generation,win,rect(next.target),0);
    return true;
 }
 void verifyLike(int token,int win,Rect at,int attempt){
    later(token,260,()->{
        AccessibilityNodeInfo r=a.root();
        if(sameInstagram(r,win)){
            Heart h=heart(nodes(r),a.bounds(r));
            if(h!=null&&h.selected&&Rect.intersects(at,rect(h.target))){finish("Liked");return;}
        }
        if(attempt<4)verifyLike(token,win,at,attempt+1);
        else finish("Tapped Like once. Couldn’t verify it.");
    });
 }
 void later(int token,int ms,Runnable action){
    v.h.postDelayed(()->{if(token==v.planner.generation&&v.planner.active())action.run();},ms);
 }
 boolean ownProfile(List<AccessibilityNodeInfo> list) {
    for(AccessibilityNodeInfo n:list)if(matches(n,"(edit profile|share profile|professional dashboard)( button)?")
        ||id(n).matches(".*(edit_profile_button|profile_header_edit_profile).*"))return true;
    return false;
 }
 boolean selectedProfile(List<AccessibilityNodeInfo> list,Rect b){
    AccessibilityNodeInfo tab=navTarget(list,b,"profile");
    return tab!=null&&tab.isSelected();
 }
 boolean gridNode(AccessibilityNodeInfo n){
    return id(n).matches(".*(profile_grid|media_grid|media_set_row_content_identifier|row_profile_grid|grid_item|grid_thumbnail).*");
 }
 boolean gridShape(Rect b,Rect w) {
    return b.width()>=w.width()*.14&&b.width()<=w.width()*.46&&b.height()>=w.width()*.12
            &&b.height()<=w.width()*.64&&w.contains(b.centerX(),b.centerY());
 }
 List<AccessibilityNodeInfo> grid(List<AccessibilityNodeInfo> list,Rect w,boolean photoOnly){
    Map<String,AccessibilityNodeInfo> cells=new LinkedHashMap<>();
    int minY=w.top;
    for(AccessibilityNodeInfo n:list){
        if(matches(n,"(edit profile|share profile|posts tab)( button)?")||id(n).equals("profile_grid_tab"))
            minY=Math.max(minY,rect(n).bottom);
    }
    for(AccessibilityNodeInfo n:list){
        String label=desc(n).isEmpty()?text(n):desc(n);
        if(!Commands.mediaDescription(label,photoOnly)&&!(gridNode(n)&&!photoOnly&&label.isEmpty()))continue;
        AccessibilityNodeInfo p=clickable(n);
        if(p==null||rect(p).top<minY||!gridShape(rect(p),w))continue;
        if(id(n).matches(".*(avatar|profile_pic|highlight|story).*"))continue;
        cells.put(UniversalActions.signature(p),p);
    }
    List<AccessibilityNodeInfo> sorted=new ArrayList<>(cells.values());
    sorted.sort(Comparator.comparingInt(n->rect(n).top));
    // Group a slightly uneven row by its first top edge, then sort within each row.
    for(int i=0;i<sorted.size();){
        int j=i+1,top=rect(sorted.get(i)).top;
        while(j<sorted.size()&&rect(sorted.get(j)).top-top<w.width()*.07)j++;
        sorted.subList(i,j).sort(Comparator.comparingInt(n->rect(n).left));
        i=j;
    }
    return sorted;
 }
 boolean profile(String photo) {
    int token=v.planner.generation;
    v.say(photo.isEmpty()?"Finding your profile…":"Finding your profile grid…");
    findProfile(token,photo,0,false,false);
    return true;
 }
 void findProfile(int token,String photo,int attempt,boolean tapped,boolean advanced) {
    if(attempt>15){fallback("Profile or requested grid item not identified. Use visual evidence.");return;}
    AccessibilityNodeInfo root=a.root();
    Rect w=a.bounds(root);
    if(w==null||!INSTAGRAM.equals(a.pkg(root))){finish("Instagram is no longer active");return;}
    List<AccessibilityNodeInfo> list=nodes(root);
    boolean own=ownProfile(list);
    AccessibilityNodeInfo tab=navTarget(list,w,"profile");
    boolean selected=tab!=null&&tab.isSelected();
    if(!own&&!advanced){
        if(!tapped&&tab!=null) {
            if(!a.click(tab)){fallback("Profile tab unavailable.");return;}
            later(token,350,()->findProfile(token,photo,attempt+1,true,false));return;
        }
        if(tapped&&selected&&attempt==5&&!photo.isEmpty()){
            if(!a.swipe("down")){finish("Couldn’t reach top of profile");return;}
        }
        later(token,285,()->findProfile(token,photo,attempt+1,tapped,false));return;
    }
    if(photo.isEmpty()){finish("Your profile");return;}
    if(!own&&(!advanced||!selected)){finish("Couldn’t verify your profile");return;}
    int index=Commands.photo(photo)-1;
    boolean photoOnly=!photo.endsWith("post")&&!photo.contains(" post ");
    List<AccessibilityNodeInfo> cells=grid(list,w,photoOnly);
    if(index>=0&&index<cells.size()){
        AccessibilityNodeInfo target=cells.get(index);
        AccessibilityNodeInfo fresh=a.root();
        if(!sameInstagram(fresh,root.getWindowId())){finish("Profile changed");return;}
        List<AccessibilityNodeInfo> current=nodes(fresh);
        List<AccessibilityNodeInfo> check=grid(current,w,photoOnly);
        if((!ownProfile(current)&&!(advanced&&selectedProfile(current,w)))||index>=check.size()
                ||!UniversalActions.signature(check.get(index)).equals(UniversalActions.signature(target))
                ||!a.click(check.get(index))){finish("Grid changed. Try again.");return;}
        v.say("Opening "+(photoOnly?"photo":"post")+" "+(index+1));
        verifyOpened(token,root.getWindowId(),0);return;
    }
    if(!advanced&&attempt>=4&&selected&&grid(list,w,false).isEmpty()){
        // Reveal only a small part of the grid so we cannot skip the first row.
        int x=w.centerX(),y=w.top+w.height()*7/10;
        if(a.gesture(x,y,x,y-w.height()/5,560)){
            later(token,670,()->findProfile(token,photo,attempt+1,true,true));return;
        }
    }
    later(token,290,()->findProfile(token,photo,attempt+1,tapped,advanced));
 }
 void verifyOpened(int token,int win,int attempt){
    later(token,320,()->{
        AccessibilityNodeInfo root=a.root();
        if(sameInstagram(root,win)){
            List<AccessibilityNodeInfo> list=nodes(root);
            if(!ownProfile(list))for(AccessibilityNodeInfo n:list){
                if(Commands.comment(desc(n))||Commands.positiveHeart(desc(n))||Commands.negativeHeart(desc(n))
                    ||id(n).matches(".*(media_viewer|feed_photo|carousel_media).*")){finish("Post opened");return;}
            }
        }
        if(attempt<4)verifyOpened(token,win,attempt+1);else finish("Tapped the grid item. Couldn’t verify it opened.");
    });
 }
 void fallback(String reason){
    v.planner.history+="\n"+reason;
    v.planner.schedule(0);
 }
 boolean readOnlyNode(AccessibilityNodeInfo n) {
    return Commands.navigationLabel(desc(n))||Commands.navigationLabel(text(n))
        ||id(n).matches("(?:.*_)?(?:comment_button|comments_button|view_comments|like_count|likes_count|profile_tab|clips_tab|search_tab|feed_tab|followers_count|following_count|profile_grid_tab)(?:_.*)?");
 }
 boolean exactTap(AccessibilityNodeInfo root,List<AccessibilityNodeInfo> list,String q){
    String target=Commands.target(q);
    Map<String,AccessibilityNodeInfo> found=new LinkedHashMap<>();
    for(AccessibilityNodeInfo n:list)if(readOnlyNode(n)&&(target.equals(text(n))||target.equals(desc(n))
        ||desc(n).equals(target+" button")||desc(n).equals(target+" tab")
        ||Commands.comment(target)&&(Commands.comment(desc(n))||Commands.comment(text(n))||id(n).matches(".*comments?_button.*"))))add(found,n);
    return found.size()==1&&click(root,found.values().iterator().next(),"Tapped "+target);
 }
 void waitForLaunch(int token,String tail,int attempt){
    later(token,300,()->{
        AccessibilityNodeInfo r=a.root();
        if(r!=null&&INSTAGRAM.equals(a.pkg(r))&&a.bounds(r)!=null&&nodes(r).size()>3){
            if(!tryCommand(tail))fallback("Instagram opened. Continue the remaining steps.");
        } else if(attempt<20)waitForLaunch(token,tail,attempt+1);
        else finish("Instagram didn’t become available");
    });
 }
 boolean tryCommand(String q){
    if(a.guide(q))return true;
    String tail=Commands.afterLaunch(q);
    if(!tail.isEmpty()&&v.scope.contains(INSTAGRAM)){
        if(!INSTAGRAM.equals(a.pkg(a.root()))){
            if(!v.session.openedRecently(INSTAGRAM)&&!a.launch(INSTAGRAM))return finish("Can’t launch Instagram");
            waitForLaunch(v.planner.generation,tail,0);return true;
        }
        q=tail;
    }
    AccessibilityNodeInfo root=a.root();Rect b=a.bounds(root);
    if(b==null||!INSTAGRAM.equals(a.pkg(root)))return false;
    List<AccessibilityNodeInfo> list=nodes(root);
    String nav=Commands.navigation(q);
    String sequence=Commands.profileSequence(q);
    if(!sequence.isEmpty()||Commands.photo(q)>0)return profile(sequence.isEmpty()?q:sequence);
    if(nav.equals("profile"))return profile("");
    if(!nav.isEmpty()){
        AccessibilityNodeInfo n=navTarget(list,b,nav);
        return n!=null&&click(root,n,"Opening "+nav);
    }
    if(likeRequest(q))return like(root,list,q);
    if(Commands.listLikes(q)){
        Map<String,AccessibilityNodeInfo> m=new LinkedHashMap<>();
        for(AccessibilityNodeInfo n:list)if(id(n).matches(".*(like_count|likes_count|likers_count|view_likes).*")
            ||matches(n,"(view|see|show) (all )?likes"))add(m,n);
        return m.size()==1&&click(root,m.values().iterator().next(),"Opening likes list");
    }
    if(q.matches("(tap|press|click) .+"))return exactTap(root,list,q);
    return false;
 }
 boolean canAutoTap(AccessibilityNodeInfo n,UniversalActions.Frame f,String goal){
    if(goal==null||goal.isEmpty()||!f.pkg.equals(a.pkg(n))||!n.isEnabled()||!n.isVisibleToUser()||n.isEditable()||n.isCheckable())return false;
    if(a.forbiddenLabel(UniversalActions.label(n)+" "+id(n)))return false;
    String q=Commands.clean(goal);
    if(Commands.point(q))return false;
    if(matches(n,"(follow|following|unfollow|save|saved|like|unlike|liked)( button)?"))return false;
    return (Commands.navigationLabel(desc(n))||Commands.navigationLabel(text(n))||valid(n)&&readOnlyNode(n))
        &&(Commands.here(q)||q.matches(".*\\b(open|go|show|view|tap|press|click|search|find|read|look|take|explain|next|previous)\\b.*"));
 }
}
