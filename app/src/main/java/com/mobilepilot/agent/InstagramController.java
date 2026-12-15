package com.mobilepilot.agent;

import android.app.KeyguardManager;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;
import java.util.regex.*;

final class InstagramController {
 static final String PKG="com.instagram.android";
 final LiveVoiceService voice;
 int generation=0;
 Runnable pending;
 InstagramController(LiveVoiceService voice){this.voice=voice;}
 void cancel(){generation++;pending=null;voice.showConfirm(false);}
 boolean active(){return voice.running&&voice.connected&&PKG.equals(voice.foreground())&&!voice.getSystemService(KeyguardManager.class).isDeviceLocked();}
 AccessibilityNodeInfo root(){PilotService p=PilotService.instance;if(!active()||p==null)return null;AccessibilityNodeInfo r=p.getRootInActiveWindow();return r!=null&&r.getPackageName()!=null&&PKG.contentEquals(r.getPackageName())&&voice.safeScreen(r,0,new int[]{900})?r:null;}
 static String norm(CharSequence s){return s==null?"":s.toString().toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}_@]+"," ").trim().replaceAll("\\s+"," ");}
 static String id(AccessibilityNodeInfo n){String s=n.getViewIdResourceName();return s==null?"":s.substring(s.lastIndexOf('/')+1);}
 static String text(AccessibilityNodeInfo n){return norm(n.getText());}
 static String desc(AccessibilityNodeInfo n){return norm(n.getContentDescription());}
 static boolean valid(AccessibilityNodeInfo n){return n!=null&&n.isVisibleToUser()&&n.isEnabled()&&n.getPackageName()!=null&&PKG.contentEquals(n.getPackageName())&&!n.isPassword();}
 void collect(AccessibilityNodeInfo n,List<AccessibilityNodeInfo> nodes,int depth){if(n==null||depth>35||nodes.size()>=600)return;if(valid(n))nodes.add(n);for(int i=0;i<n.getChildCount();i++)collect(n.getChild(i),nodes,depth+1);}
 List<AccessibilityNodeInfo> nodes(AccessibilityNodeInfo r){List<AccessibilityNodeInfo> out=new ArrayList<>();collect(r,out,0);return out;}
 AccessibilityNodeInfo clickParent(AccessibilityNodeInfo n){for(int i=0;i<5&&valid(n);i++,n=n.getParent())if(n.isClickable())return n;return null;}
 static String signature(AccessibilityNodeInfo n){Rect b=new Rect();n.getBoundsInScreen(b);return id(n)+"|"+text(n)+"|"+desc(n)+"|"+b.flattenToString();}
 static String name(AccessibilityNodeInfo n){String d=desc(n),t=text(n);return !d.isEmpty()?d:!t.isEmpty()?t:id(n);}
 void say(String t){voice.setState(t);}
 List<AccessibilityNodeInfo> match(AccessibilityNodeInfo r,Set<String> labels,Set<String> ids){List<AccessibilityNodeInfo> result=new ArrayList<>();Set<String> seen=new HashSet<>();for(AccessibilityNodeInfo n:nodes(r)){if(!labels.contains(text(n))&&!labels.contains(desc(n))&&!ids.contains(id(n)))continue;AccessibilityNodeInfo target=clickParent(n);if(target!=null&&seen.add(signature(target)))result.add(target);}return result;}
 Set<String> set(String... a){return new HashSet<>(Arrays.asList(a));}
 boolean navLabel(String value,Set<String> labels){if(value.isEmpty())return false;for(String label:labels){if(value.equals(label)||value.startsWith(label+" tab")||value.startsWith(label+" button")||value.matches(Pattern.quote(label)+" (?:[0-9]+ )?(?:new|unread)(?: messages| notifications)?"))return true;}return false;}
 Set<String> navLabels(String target){switch(target){
 case "chats":return set("messages","direct","direct messages","inbox","messenger","chats","instagram direct","direct inbox","dm","dms");
 case "reels":return set("reels","reels tab","clips");
 case "profile":return set("profile","your profile","profile tab");
 case "search":return set("search","search and explore","explore","search tab");
 case "feed":return set("home","home tab","feed");
 case "notifications":return set("notifications","activity","activity feed");
 case "create":return set("create","new post","create new post");
 default:return Collections.emptySet();}}
 Set<String> navIds(String target){switch(target){
 case "chats":return set("action_bar_inbox_button","direct_inbox_button","direct_tab","direct_tab_icon","direct_tab_button","direct_tab_container","inbox_tab","messenger_tab","messages_tab","direct_tab_image","direct_tab_image_view");
 case "reels":return set("clips_tab","reels_tab","clips_tab_icon");
 case "profile":return set("profile_tab","profile_tab_icon","profile_tab_avatar","tab_avatar");
 case "search":return set("search_tab","search_tab_icon","action_bar_search_button","explore_tab");
 case "feed":return set("feed_tab","home_tab","feed_tab_icon");
 case "notifications":return set("action_bar_activity_button","action_bar_heart_button","activity_tab","notification_tab");
 case "create":return set("creation_tab","action_bar_create_button","create_tab","creation_tab_icon");
 default:return Collections.emptySet();}}
 int navScore(AccessibilityNodeInfo n,String target,Rect screen){String key=id(n),d=desc(n),t=text(n);int score=0;if(navIds(target).contains(key))score=100;else if(key.matches("(?:.*_)?(?:direct|inbox|messenger|messages)_tab(?:_.*)?")&&target.equals("chats"))score=95;else if(navLabel(d,navLabels(target)))score=70;else if(navLabel(t,navLabels(target)))score=55;else return 0;
 Rect b=new Rect();n.getBoundsInScreen(b);if(b.width()<=0||b.height()<=0||!Rect.intersects(b,screen))return 0;
 boolean bottom=b.centerY()>screen.top+screen.height()*.86,top=b.centerY()<screen.top+screen.height()*.17;
 if(bottom)score+=30;else if(top)score+=15;else if(score<90)return 0;return score;}
 List<AccessibilityNodeInfo> tab(AccessibilityNodeInfo r,String target){Rect screen=new Rect();r.getBoundsInScreen(screen);Map<String,AccessibilityNodeInfo> best=new LinkedHashMap<>();Map<String,Integer> scores=new HashMap<>();for(AccessibilityNodeInfo n:nodes(r)){int score=navScore(n,target,screen);if(score==0)continue;AccessibilityNodeInfo x=clickParent(n);if(x==null)x=n;String sig=signature(x);if(!scores.containsKey(sig)||scores.get(sig)<score){best.put(sig,x);scores.put(sig,score);}}
 int highest=0;for(int s:scores.values())highest=Math.max(highest,s);List<AccessibilityNodeInfo> result=new ArrayList<>();for(String k:best.keySet())if(scores.get(k)==highest)result.add(best.get(k));return result;}
 boolean hit(AccessibilityNodeInfo n){if(!valid(n))return false;if(n.performAction(AccessibilityNodeInfo.ACTION_CLICK))return true;Rect b=new Rect();n.getBoundsInScreen(b);if(b.width()<8||b.height()<8)return false;return gesture(b.centerX(),b.centerY());}
 boolean gesture(float x,float y){if(!active())return false;PilotService p=PilotService.instance;AccessibilityNodeInfo r=root();if(p==null||r==null)return false;Rect b=new Rect();r.getBoundsInScreen(b);if(!b.contains((int)x,(int)y))return false;android.graphics.Path path=new android.graphics.Path();path.moveTo(x,y);return p.dispatchGesture(new android.accessibilityservice.GestureDescription.Builder().addStroke(new android.accessibilityservice.GestureDescription.StrokeDescription(path,0,65)).build(),null,null);}
 float verifiedChatY(AccessibilityNodeInfo r){
 // Only use the center-slot fallback on the five-tab layout with four independently identified anchors.
 Rect screen=new Rect();r.getBoundsInScreen(screen);String[] names={"feed","reels","search","profile"};float[] expected={.1f,.3f,.7f,.9f};float[] ys=new float[4];
 for(int i=0;i<names.length;i++){List<AccessibilityNodeInfo> m=tab(r,names[i]);if(m.size()!=1)return -1;Rect b=new Rect();m.get(0).getBoundsInScreen(b);float x=(b.centerX()-screen.left)/(float)screen.width(),y=(b.centerY()-screen.top)/(float)screen.height();if(Math.abs(x-expected[i])>.085f||y<.86f)return -1;ys[i]=b.centerY();}
 float y=(ys[0]+ys[1]+ys[2]+ys[3])/4f;for(float v:ys)if(Math.abs(v-y)>screen.height()*.035f)return -1;return y;}
 boolean bottomChats(AccessibilityNodeInfo r){float y=verifiedChatY(r);if(y<0)return false;Rect screen=new Rect();r.getBoundsInScreen(screen);
 // The current observed layout places Messages between Reels and Search. Ask before tapping an unlabeled slot.
 int token=++generation;int window=r.getWindowId();pending=()->{if(token!=generation||!active()){cancel();return;}AccessibilityNodeInfo current=root();if(current==null||current.getWindowId()!=window||Math.abs(verifiedChatY(current)-y)>12){cancel();say("Screen changed");return;}cancel();say(gesture(screen.centerX(),y)?"● Navigation requested":"Cannot open chats");};voice.showConfirm(true);say("Open middle navigation tab? Confirm");voice.h.postDelayed(()->{if(token==generation){cancel();say("Confirmation expired");}},15000);return true;}
 boolean go(String target){AccessibilityNodeInfo r=root();if(r==null){say("Instagram screen unavailable");return false;}List<AccessibilityNodeInfo> m=tab(r,target);if(m.size()!=1){if(voice.visual.request("Open Instagram "+target+" navigation tab",true))return true;if(target.equals("chats")&&m.isEmpty()&&bottomChats(r))return true;say(m.isEmpty()?"Cannot find "+target+" · say show controls":"More than one "+target+" control");return false;}boolean ok=hit(m.get(0));if(!ok&&voice.visual.request("Open Instagram "+target+" navigation tab",true))return true;say(ok?"● "+target:"Cannot open "+target);return ok;}
 boolean isSearch(AccessibilityNodeInfo n){return valid(n)&&n.isEditable()&&(id(n).contains("search")||desc(n).contains("search")||norm(n.getHintText()).contains("search"));}
 boolean putSearch(String query){AccessibilityNodeInfo r=root();if(r==null)return false;List<AccessibilityNodeInfo> m=new ArrayList<>();for(AccessibilityNodeInfo n:nodes(r))if(isSearch(n))m.add(n);if(m.size()!=1)return false;AccessibilityNodeInfo n=m.get(0);n.performAction(AccessibilityNodeInfo.ACTION_FOCUS);Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,query);return n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b);}
 void search(String query){int token=++generation;if(putSearch(query)){say("● Search: "+query);return;}if(!go("search"))return;searchRetry(query,token,0);}
 void searchRetry(String query,int token,int tries){voice.h.postDelayed(()->{if(token!=generation||!active())return;if(putSearch(query)){say("● Search: "+query);return;}AccessibilityNodeInfo r=root();if(r!=null&&tries==0){List<AccessibilityNodeInfo> a=match(r,set("search","search instagram"),set("action_bar_search_edit_text","search_edit_text","search_box"));if(a.size()==1)a.get(0).performAction(AccessibilityNodeInfo.ACTION_CLICK);}if(tries<5)searchRetry(query,token,tries+1);else say("Search field unavailable");},tries==0?350:450);}
 void propose(AccessibilityNodeInfo n,String description,int action,Bundle args){
 String sig=signature(n);int window=n.getWindowId();int token=++generation;
 pending=()->{if(token!=generation||!active()){cancel();return;}AccessibilityNodeInfo r=root();List<AccessibilityNodeInfo> m=new ArrayList<>();if(r!=null&&r.getWindowId()==window)for(AccessibilityNodeInfo x:nodes(r))if(signature(x).equals(sig))m.add(x);
 cancel();if(m.size()!=1){say("Screen changed. Repeat command.");return;}boolean ok=m.get(0).performAction(action,args);say(ok?"● Action performed":"Action unavailable");};
 voice.showConfirm(true);say(description+"? Tap Confirm");voice.h.postDelayed(()->{if(token==generation){cancel();say("Confirmation expired");}},15000);
 }
 void approve(){Runnable r=pending;if(r!=null)r.run();}
 boolean tap(String label){AccessibilityNodeInfo r=root();if(r==null){say("Instagram screen unavailable");return true;}List<AccessibilityNodeInfo> m=match(r,set(norm(label)),Collections.emptySet());if(m.size()!=1){say(m.isEmpty()?"Cannot find "+label:"Multiple matches. Be more specific.");return true;}propose(m.get(0),"Tap "+label,AccessibilityNodeInfo.ACTION_CLICK,null);return true;}
 void draft(String value,boolean append){AccessibilityNodeInfo r=root();if(r==null){say("Instagram screen unavailable");return;}List<AccessibilityNodeInfo> m=new ArrayList<>();for(AccessibilityNodeInfo n:nodes(r))if(n.isEditable()&&n.isFocused())m.add(n);if(m.size()!=1){say("Focus a text field first");return;}AccessibilityNodeInfo n=m.get(0);if(isSearch(n)){Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value);say(n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,b)?"● Search entered":"Cannot enter text");return;}String old=n.getText()==null?"":n.getText().toString();Bundle b=new Bundle();b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,append?old+value:value);propose(n,"Enter draft",AccessibilityNodeInfo.ACTION_SET_TEXT,b);}
 boolean selectRow(String ordinal,String kind){
 AccessibilityNodeInfo r=root();if(r==null){say("Screen unavailable");return true;}
 int index=Arrays.asList("first","second","third","fourth","fifth").indexOf(ordinal);if(index<0)index=Character.digit(ordinal.charAt(0),10)-1;
 List<AccessibilityNodeInfo> rows=new ArrayList<>();Set<String> seen=new HashSet<>();
 for(AccessibilityNodeInfo n:nodes(r)){String key=id(n);boolean candidate=kind.equals("chat")?(key.equals("direct_inbox_row")||key.equals("direct_thread_row")||key.equals("inbox_thread_row")||key.equals("thread_row")):(key.equals("row_search_user")||key.equals("search_result_row")||key.equals("row_search_result"));if(!candidate)continue;AccessibilityNodeInfo x=clickParent(n);if(x!=null&&seen.add(signature(x)))rows.add(x);}
 rows.sort(Comparator.comparingInt(x->{Rect b=new Rect();x.getBoundsInScreen(b);return b.top;}));
 if(index<0||index>=rows.size()){say("Cannot identify "+ordinal+" "+kind+". Try tap followed by its visible label.");return true;}
 if(kind.equals("chat"))propose(rows.get(index),"Open "+ordinal+" chat",AccessibilityNodeInfo.ACTION_CLICK,null);
 else say(rows.get(index).performAction(AccessibilityNodeInfo.ACTION_CLICK)?"● Result selected":"Cannot select result");
 return true;
 }
 void showControls(){AccessibilityNodeInfo r=root();if(r==null){say("Screen unavailable");return;}Rect screen=new Rect();r.getBoundsInScreen(screen);List<String> lines=new ArrayList<>();Set<String> seen=new HashSet<>();for(AccessibilityNodeInfo n:nodes(r)){Rect b=new Rect();n.getBoundsInScreen(b);if(b.isEmpty()||b.width()>screen.width()*.85||b.height()>screen.height()*.28)continue;if(b.centerY()<screen.top+screen.height()*.18||b.centerY()>screen.top+screen.height()*.85){String key=id(n);if(key.isEmpty()||!seen.add(key))continue;String d=desc(n);if(d.length()>50)d=d.substring(0,50);lines.add(key+(d.isEmpty()?"":" · "+d));if(lines.size()>=18)break;}}voice.showDiagnostics(lines);}
 boolean action(String raw,String q){
 if(!active())return false;
 if(q.equals("show controls")||q.equals("inspect screen")){showControls();return true;}
 Matcher row=Pattern.compile("^(?:go to|open|select|tap) (?:the )?(first|second|third|fourth|fifth|[1-5](?:st|nd|rd|th)?) (chat|result)$").matcher(q);if(row.matches())return selectRow(row.group(1),row.group(2));
 Matcher search=Pattern.compile("^(?:search for|search|find|look up)\\s+(.+)$",Pattern.CASE_INSENSITIVE).matcher(raw.trim().replaceFirst("(?i)^please\\s+","").replaceFirst("(?i)^can you\\s+",""));
 if(search.matches()){String value=search.group(1).trim().replaceFirst("[.!?]+$","");if(!value.isEmpty()){search(value);return true;}}
 Matcher type=Pattern.compile("^(type|write|enter|replace text with|append)\\s+(.+)$",Pattern.CASE_INSENSITIVE).matcher(raw.trim());
 if(type.matches()){draft(type.group(2),type.group(1).equalsIgnoreCase("append"));return true;}
 if(q.equals("create a new post")||q.equals("create post")){go("create");return true;}
 String nav=q.replaceFirst("^(go to|open|show|switch to|take me to) (my |the )?","");
 if(Arrays.asList("chats","chat","messages","message","direct messages","inbox","dms","dm","chat section","messages section").contains(nav)){go("chats");return true;}
 if(Arrays.asList("reels","profile","search","explore","feed","notifications","activity","create","new post").contains(nav)){go(nav.equals("explore")?"search":nav.equals("activity")?"notifications":nav.equals("new post")?"create":nav);return true;}
 if(q.matches("(next|previous) (reel|post|video)")){voice.startScroll(q.startsWith("next")?1:-1,false);return true;}
 String label=null;switch(q){case "like":case "like this":case "like this post":case "like this reel":label="like";break;case "unlike":case "unlike this":label="unlike";break;case "save":case "save this":case "save this post":case "save this reel":label="save";break;case "follow":case "follow this account":label="follow";break;case "unfollow":label="following";break;case "show comments":case "open comments":case "comments":{AccessibilityNodeInfo r=root();if(r==null){say("Screen unavailable");return true;}List<AccessibilityNodeInfo> m=match(r,set("comment","comments","view comments"),set("row_feed_button_comment"));if(m.size()==1)say(m.get(0).performAction(AccessibilityNodeInfo.ACTION_CLICK)?"● Comments":"Cannot open comments");else say("Cannot identify a unique comments control");return true;}case "send message":case "send":label="send";break;case "share":case "share this":label="share";break;}
 if(label!=null)return tap(label);
 if(q.matches("(tap|click|select|press) .+"))return tap(q.replaceFirst("^(tap|click|select|press) ","").replaceFirst("^the ",""));
 return false;
 }
}
