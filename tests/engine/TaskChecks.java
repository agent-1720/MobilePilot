package com.mobilepilot.agent;

import java.util.*;
import static com.mobilepilot.agent.AgentDecision.Action.*;

public class TaskChecks {
    static int count;
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);count++;}
    static AgentDecision decide(String line,String request){return AgentDecision.parse(line,request,3,12);}
    static ChatRows.Row chat(int y,String name){return new ChatRows.Row(y,y+1,y,name);}
    public static void main(String[] args){
        TaskRequest mail=TaskRequest.parse("Open Gmail and compose a new mail to adsadimulam and the subject is welcome and the body is your are onboarded thanks and send.");
        check(mail!=null&&mail.pkg.equals(TaskRequest.GMAIL)&&mail.send,"Gmail explicit send");
        check(mail.to.equals("adsadimulam")&&mail.subject.equals("welcome"),"name + subject");
        check(mail.body.equals("your are onboarded thanks"),"literal body");
        check(TaskRequest.resolve("jay at example dot org").equals("jay@example.org"),"spoken address separators");
        check(TaskRequest.resolve("adsadimulam").isEmpty(),"no auto-completion of addresses");
        check(TaskRequest.parse("Send an email to Alex subject welcome and body Hello").send,"explicit send at start");
        check(!TaskRequest.title(TaskRequest.INSTAGRAM,"direct_thread_title"),"chat header is not inbox item");
        TaskRequest named=TaskRequest.named(TextIntent.parse("Send hi to Jay on Instagram"));
        check(named!=null&&named.to.equals("Jay")&&named.pkg.equals(TaskRequest.INSTAGRAM),"resolve named Instagram conversation");
        SpokenRequest voice=new SpokenRequest();
        check(voice.accept("Open Gmail and compose a new mail to adsadimulam").isEmpty(),"wait for subject");
        check(voice.accept("and the subject is welcome").isEmpty(),"wait for body");
        TaskRequest combined=TaskRequest.parse(voice.accept("and the body is your are onboarded thanks and send."));
        check(combined!=null&&combined.send&&combined.body.equals(mail.body),"joined mail request");
        check(!voice.accept("open instagram go to chats and send hi to 3rd chat").isEmpty(),"complete Instagram request");
        check(voice.accept("Open Blinkit and search for").isEmpty(),"wait for query");
        check(voice.accept("Dairy Milk").equals("Open Blinkit and search for Dairy Milk"),"join actual query");
        voice.accept("open gmail and compose a new mail");
        check(voice.accept("stop").equals("stop")&&!voice.waiting(),"cancel pending voice");
        voice.accept("open instagram and send hi to");
        check(voice.accept("Open clock").equals("Open clock"),"new request supersedes incomplete one");
        check(!TaskRequest.address(mail.to),"never invent domain");
        TaskRequest draft=TaskRequest.parse("Draft an email to alex@example.org with subject Next week and body Hello, Alex!");
        check(draft!=null&&!draft.send&&draft.body.equals("Hello, Alex!"),"draft stays draft");
        check(TaskRequest.parse("Draft a mail to alex and bob subject hello and body message and send")==null,"single recipient");
        check(TaskRequest.parse("Write an email to alex@example.org subject Reminder and body hi and do not send")==null,"negation");
        check(!TaskRequest.parse("Compose a mail to jay subject notice and body \"pack and send\"").send,"quoted text");
        String email="alex@example.org";
        check(TaskRequest.chip("Alex <alex@example.org>, ").equals(email),"single chip");
        check(TaskRequest.chip("Jamie, Alex <alex@example.org>").isEmpty(),"multiple chips");
        check(TaskRequest.mailMatches(email,"S","B",List.of(email),List.of("S"),List.of("B")),"all fields");
        check(!TaskRequest.mailMatches(email,"S","B",List.of("unrelated@example.org"),List.of("S"),List.of("B")),"wrong address");
        check(!TaskRequest.mailMatches(email,"S","B",List.of(email,email),List.of("S"),List.of("B")),"extra recipient");
        check(!TaskRequest.mailMatches(email,"S","B",List.of(email),List.of("S"),List.of("B signature")),"body differs");
        TaskRequest dm=TaskRequest.parse("Open instagram go to chats and send hi to 3rd chat");
        check(dm!=null&&dm.chat==3&&dm.body.equals("hi")&&dm.send&&dm.pkg.equals(TaskRequest.INSTAGRAM),"Instagram example");
        TaskRequest reverse=TaskRequest.parse("Could you open WhatsApp and open the second conversation then send Hello there!");
        check(reverse!=null&&reverse.body.equals("Hello there!")&&reverse.chat==2,"WhatsApp reverse sequence");
        check(TaskRequest.parse("Open Instagram and send money to third chat")==null,"no money");
        check(TaskRequest.parse("Open Instagram go to chats and do not send Hi to third chat")==null,"negation");
        check(TaskRequest.parse("Open Instagram send Hi to third chat and send Bye to second chat")==null,"multiple messages");
        check(TaskRequest.title(dm.pkg,"com.instagram.android:id/row_inbox_thread_title"),"conversation title");
        check(!TaskRequest.title(dm.pkg,"com.instagram.android:id/row_inbox_preview"),"skip snippets");
        ChatRows rows=new ChatRows();
        List<ChatRows.Row> raw=List.of(chat(700,"Kim"),chat(150,"Jess"),chat(300,"Raj"));
        check(rows.stable(raw,3,"",1,0)==null,"wait for stable list");
        check(rows.stable(raw,3,"",1,500).name.equals("Kim"),"visual order");
        check(rows.stable(List.of(chat(100,"Kim"),chat(200,"Jess"),chat(300,"Raj")),3,"",1,600)==null&&rows.ambiguous,"list reordered");
        ChatRows dup=new ChatRows();
        check(dup.stable(List.of(chat(100,"Kim"),chat(200,"Raj"),chat(300,"kim")),3,"",1,0)==null&&dup.ambiguous,"duplicate recipient");
        TextIntent search=TextIntent.parse("Open Blinkit and search for dairymilk");
        check(search.matchesApp("com.grofers.customer")&&search.body.equals("dairymilk"),"Blinkit exact example");
        check(TextIntent.parse("Search for dairy milk on Blink it").matchesApp("com.grofers.customer"),"ASR spacing");
        check(SearchPolicy.unrelatedEditor("Delivery address","",""),"no generic address entry");
        SearchPolicy.Request split=SearchPolicy.split("Open Blinkit and search for dairymilk and read the results");
        check(TextIntent.parse(split.raw).body.equals("dairymilk")&&split.next.equals("read the results"),"preserve intent after searching");
        check(SearchPolicy.split("Type milk then open files").next.isEmpty(),"do not split drafts");
        check(SearchPolicy.resultLabel("Cadbury Dairy Milk 45g","product_name","dairymilk"),"visible result");
        check(!SearchPolicy.resultLabel("Search for Dairy Milk","search_label","dairymilk"),"no placeholder as proof");
        check(decide("OPEN #1","take me into Clock").action==OPEN,"app model action");
        check(decide("OPEN #3","take me into Clock").action==INVALID,"outside scope");
        check(decide("PRESS #4","pull up help").id==4,"navigation action");
        check(decide("PRESS #12","open menu").action==INVALID,"outside observed controls");
        check(decide("SCROLL","what else is below?").action==SCROLL,"scroll");
        check(decide("SEARCH milk","Could you locate Milk for me").text.equals("Milk"),"grounded search");
        check(decide("SEARCH milk","find something else").action==INVALID,"never invent query");
        check(decide("PRESS #2\nPRESS #1","open menu").action==INVALID,"one model action");
        check(decide("SEND hi","send hi").action==INVALID,"no model sending");
        check(!AgentDecision.navigation("go to checkout","Pay","button_pay",false),"no arbitrary risky button");
        check(!AgentDecision.navigation("send the message","Send","send",false),"no send from navigation");
        ScreenFlow sc=new ScreenFlow("scroll to support then open support");
        ScreenFlow.Screen one=EngineChecks.screen(1,EngineChecks.button(1,"Info"));
        ScreenFlow.Screen two=EngineChecks.screen(2,EngineChecks.button(2,"Support"));
        check(sc.next(one,"",0).kind==ScreenFlow.Kind.SCROLL,"scroll into view");
        check(sc.next(one,"",100).kind==ScreenFlow.Kind.WAIT,"no repeated scroll");
        check(sc.next(two,"",600).kind==ScreenFlow.Kind.WAIT,"found visible item");
        check(sc.next(two,"",700).kind==ScreenFlow.Kind.TAP,"next requested tap");
        System.out.println(count+" task and model checks passed");
    }
}
