package com.mobilepilot.agent;

import android.accessibilityservice.AccessibilityService;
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
 static boolean matches(AccessibilityNodeInfo n,String pattern){return text(n).matches(pattern)||desc(n).matches(pattern);}
 void collect(AccessibilityNodeInfo n,List<AccessibilityNodeInfo> list,int depth,int[] budget){if(n==null||depth>35||--budget[0]<0)return;if(valid(n))list.add(n);for(int i=0;i<n.getChildCount()&&budget[0]>0;i++)collect(n.getChild(i),list,depth+1,budget);}
 List<AccessibilityNodeInfo> nodes(AccessibilityNodeInfo root){List<AccessibilityNodeInfo> out=new ArrayList<>();collect(root,out,0,new int[]{1800});return out;}
 Rect rect(AccessibilityNodeInfo n){Rect r=new Rect();n.getBoundsInScreen(r);return r;}
 AccessibilityNodeInfo clickable(AccessibilityNodeInfo n){for(int i=0;i<4&&valid(n);i++,n=n.getParent()){if(a.forbiddenLabel(UniversalActions.label(n)+" "+id(n)))return null;if(n.isClickable())return n;}return null;}
 void add(Map<String,AccessibilityNodeInfo> m,AccessibilityNodeInfo n){AccessibilityNodeInfo p=clickable(n);if(p!=null)m.put(UniversalActions.signature(p),p);}
 boolean finish(String message){v.planner.finish(message);return true;}
 boolean click(AccessibilityNodeInfo root,AccessibilityNodeInfo n,String message){AccessibilityNodeInfo current=a.root();if(current==null||current.getWindowId()!=root.getWindowId()||!INSTAGRAM.equals(a.pkg(current)))return false;
 String signature=UniversalActions.signature(n);List<AccessibilityNodeInfo> matched=new ArrayList<>();for(AccessibilityNodeInfo item:nodes(current))if(UniversalActions.signature(item).equals(signature))matched.add(item);
 if(matched.size()!=1)return false;boolean ok=a.click(matched.get(0));if(ok){finish(message);return true;}return false;}
 String nav(String q){if(q.matches("(go to|open|show|take me to) (my |the )?(account|profile|profile page)"))return "profile";if(q.matches("(go to|open|show|take me to) (my |the )?(reels|reels tab)"))return "reels";if(q.matches("(go to|open|show|take me to) (my |the )?(search|explore|search tab)"))return "search";if(q.matches("(go to|open|show|take me to) (my |the )?(chats|chat|messages|inbox|dms|dm)"))return "chats";if(q.matches("(go to|open|show) (the )?(feed|home feed)"))return "feed";return "";}
 String navIds(String nav){switch(nav){case "profile":return "profile_tab|profile_tab_icon|profile_tab_avatar|tab_avatar";case "reels":return "clips_tab|reels_tab|clips_tab_icon";case "search":return "search_tab|search_tab_icon|explore_tab|action_bar_search_button";case "chats":return "action_bar_inbox_button|direct_inbox_button|direct_tab|direct_tab_icon|direct_tab_button|direct_tab_container|inbox_tab|messenger_tab|messages_tab";case "feed":return "feed_tab|home_tab|feed_tab_icon";default:return "(?!)";}}
 String navLabels(String nav){switch(nav){case "profile":return "(your |my )?profile( tab| button)?";case "reels":return "reels( tab| button)?";case "search":return "(search|search and explore|explore)( tab| button)?";case "chats":return "(messages|direct|direct messages|inbox|messenger|chats|dm|dms)( tab| button)?";case "feed":return "(home|feed)( tab| button)?";default:return "(?!)";}}
 AccessibilityNodeInfo navTarget(List<AccessibilityNodeInfo> nodes,Rect window,String target){Map<String,AccessibilityNodeInfo> exact=new LinkedHashMap<>(),labels=new LinkedHashMap<>();for(AccessibilityNodeInfo n:nodes){Rect b=rect(n);if(b.isEmpty()||!window.contains(b.centerX(),b.centerY()))continue;boolean edge=b.centerY()<window.top+window.height()*.19||b.centerY()>window.top+window.height()*.84;if(!edge)continue;if(id(n).matches(navIds(target)))add(exact,n);else if(matches(n,navLabels(target)))add(labels,n);}Map<String,AccessibilityNodeInfo> choice=exact.isEmpty()?labels:exact;return choice.size()==1?choice.values().iterator().next():null;}
 boolean reel(List<AccessibilityNodeInfo> nodes){for(AccessibilityNodeInfo n:nodes)if(id(n).matches(".*(clips_viewer|clips_video|reel_viewer|reels_viewer|clips_media|clips_player|reel_player).*"))return true;return false;}
 boolean likeRequest(String q){return q.matches("(please )?(like|give a like to) (this|the|current|this current) (reel|post|photo|video)( please)?|like this");}
 boolean like(AccessibilityNodeInfo root,List<AccessibilityNodeInfo> nodes,String q){if(q.contains("reel")&&!reel(nodes)){return finish("Reel not identified. Open the reel first.");}
 Map<String,AccessibilityNodeInfo> likes=new LinkedHashMap<>(),liked=new LinkedHashMap<>();Rect window=a.bounds(root);if(window==null)return finish("Screen unavailable");
 for(AccessibilityNodeInfo n:nodes){Rect b=rect(n);if(b.isEmpty()||!window.contains(b.centerX(),b.centerY()))continue;String rid=id(n);if(rid.contains("comment")||rid.contains("reply")||rid.contains("story"))continue;
 boolean button=rid.matches("(?:.*_)?(?:like_button|button_like|like_icon|like_toggle)(?:_.*)?")||matches(n,"(like|unlike|liked)( button)?");
 if(!button)continue;if(matches(n,"(unlike|liked|remove like)( button)?")||n.isSelected()||(n.isCheckable()&&n.isChecked()))add(liked,n);else if(matches(n,"like( button)?"))add(likes,n);}
 if(likes.isEmpty()&&liked.size()==1)return finish("Already liked");
 if(likes.size()!=1||!liked.isEmpty())return finish("Cannot identify one current Like button");
 AccessibilityNodeInfo target=likes.values().iterator().next();if(!click(root,target,"Like requested"))return finish("Like control unavailable");return true;
 }
 boolean ownProfile(List<AccessibilityNodeInfo> nodes){for(AccessibilityNodeInfo n:nodes)if(matches(n,"edit profile( button)?")||id(n).matches(".*(edit_profile_button|profile_header_edit_profile).*"))return true;return false;}
 boolean photoRequest(String q){return q.matches("(open|show|tap|select) (my |the )?(first|1st) (photo|picture|image|post)( in (my|the) profile)?");}
 boolean photo(AccessibilityNodeInfo root,List<AccessibilityNodeInfo> nodes,String q){if(!ownProfile(nodes))return false;Map<String,AccessibilityNodeInfo> cells=new LinkedHashMap<>();boolean photoOnly=!q.contains("post");Rect window=a.bounds(root);if(window==null)return false;
 for(AccessibilityNodeInfo n:nodes){String d=desc(n),rid=id(n);boolean described=d.matches("(photo|picture|image|post|carousel|video|reel)( by| from| of| posted| with| on|,| ).*")||d.matches("photo|picture|image|post|carousel|video|reel");boolean grid=rid.matches(".*(profile_grid|media_grid|media_set_row_content_identifier|row_profile_grid|grid_item|grid_thumbnail).*");if(!described&&!grid)continue;if(photoOnly&&(!d.matches("(photo|picture|image|carousel)( .*|$)")||d.contains("reel")||d.startsWith("video")))continue;AccessibilityNodeInfo p=clickable(n);if(p==null)continue;Rect b=rect(p);if(b.width()<window.width()*.14||b.width()>window.width()*.46||b.height()<window.width()*.12||b.height()>window.width()*.55||b.top<window.top||b.bottom>window.bottom)continue;cells.put(UniversalActions.signature(p),p);}
 if(cells.isEmpty())return false;List<AccessibilityNodeInfo> list=new ArrayList<>(cells.values());list.sort((x,y)->{Rect bx=rect(x),by=rect(y);int diff=bx.top-by.top;return Math.abs(diff)<window.width()*.08?Integer.compare(bx.left,by.left):Integer.compare(bx.top,by.top);});return click(root,list.get(0),"First visible "+(photoOnly?"photo":"post")+" requested");}
 boolean readOnlyNode(AccessibilityNodeInfo n){String rid=id(n);return matches(n,"(open |view |see |show )?(comments|replies|followers|posts|reels|tagged|search|explore|profile|home|notifications|messages|inbox|back)( tab| button)?")||rid.matches("(?:.*_)?(?:comment_button|comments_button|view_comments|like_count|likes_count|profile_tab|clips_tab|search_tab|feed_tab|followers_count|following_count|profile_grid_tab)(?:_.*)?");}
 boolean exactTap(AccessibilityNodeInfo root,List<AccessibilityNodeInfo> nodes,String q){String target=q.replaceFirst("^(tap|press|click) (on )?(the )?","").replaceFirst(" button$","");Map<String,AccessibilityNodeInfo> found=new LinkedHashMap<>();for(AccessibilityNodeInfo n:nodes)if(readOnlyNode(n)&&(target.equals(text(n))||target.equals(desc(n))||desc(n).equals(target+" button")||desc(n).equals(target+" tab")))add(found,n);if(found.size()!=1)return false;return click(root,found.values().iterator().next(),"Opened "+target);}
 boolean tryCommand(String q){AccessibilityNodeInfo root=a.root();if(root==null||!INSTAGRAM.equals(a.pkg(root)))return false;List<AccessibilityNodeInfo> nodes=nodes(root);Rect b=a.bounds(root);if(b==null)return false;
 String nav=nav(q);if(!nav.isEmpty()){AccessibilityNodeInfo n=navTarget(nodes,b,nav);return n!=null&&click(root,n,"Opening "+nav);}
 if(likeRequest(q))return like(root,nodes,q);
 if(q.matches("(go to|open|show|view) (the )?likes")){Map<String,AccessibilityNodeInfo> m=new LinkedHashMap<>();for(AccessibilityNodeInfo n:nodes)if(id(n).matches(".*(like_count|likes_count|likers_count|view_likes).*")||matches(n,"(view|see|show) (all )?likes"))add(m,n);if(m.size()==1&&click(root,m.values().iterator().next(),"Opening likes list"))return true;return finish("Say show my liked posts, or show likes on this post");}
 if(photoRequest(q))return photo(root,nodes,q);
 if(q.matches("(tap|press|click)( (on )?(here|this|there))?")){AccessibilityNodeInfo focused=root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);if(valid(focused)&&readOnlyNode(focused)){AccessibilityNodeInfo n=clickable(focused);if(n!=null&&click(root,n,"Tapped focused control"))return true;}return finish("Say the button name, e.g. tap comments");}
 if(q.matches("(tap|press|click) .+"))return exactTap(root,nodes,q);
 return false;}
 // Only bypass review on clearly identified, low-risk navigation or a requested profile photo.
 boolean canAutoTap(AccessibilityNodeInfo n,UniversalActions.Frame f,String goal){if(!INSTAGRAM.equals(f.pkg)||goal==null||goal.isEmpty()||!valid(n))return false;String q=norm(goal);if(a.forbiddenLabel(UniversalActions.label(n)+" "+id(n)))return false;
 if(readOnlyNode(n)&&!matches(n,"(follow|following|unfollow|save|saved|like|unlike|liked)( button)?")&&q.matches(".*\\b(open|go|show|view|tap|press|click|search|find|read|look|take)\\b.*"))return true;
 
 return false;}
}
