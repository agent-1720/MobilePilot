package com.mobilepilot.agent;

import java.util.*;
import static com.mobilepilot.agent.ScreenFlow.*;
import static com.mobilepilot.agent.ScreenFlow.Kind.*;

public final class EngineChecks {
    static int count;
    static void expect(boolean ok,String scenario){
        if(!ok)throw new AssertionError(scenario);
        count++;
    }
    static Item button(int id,String text){return new Item(id,text,"",true,false,false);}
    static Screen screen(long stamp,Item... controls){
        return new Screen("sample.app",stamp,Arrays.asList(controls));
    }
    public static void main(String[] args){
        expect(ScreenRules.navigationId("PRESS #12",13)==12,"valid node");
        expect(ScreenRules.navigationId("PRESS #12",12)==-1,"outside frame");
        expect(ScreenRules.navigationId("PRESS #1\nPRESS #2",3)==-1,"multiple actions");
        expect(ScreenRules.navigationLabel("Profile tab"),"navigation");
        expect(!ScreenRules.navigationLabel("Send"),"no generated sends");
        expect(!ScreenRules.navigationLabel("Pay now"),"no payment");
        ScreenFlow f=new ScreenFlow("open clock and go to timer then tap start");
        expect(f.compound()&&f.appName().equals("clock"),"Exact application launch");
        expect(f.next(null,"sample.app",0).kind==LAUNCH,"Launch without needing current UI");
        expect(f.next(null,"",80).kind==WAIT,"Cold start");
        Screen home=screen(1,button(5,"World clock"),button(11,"Timer, tab 2 of 4"));
        Next timer=f.next(home,"",340);expect(timer.kind==TAP&&timer.id==11,"Unfamiliar tab");
        expect(f.next(home,"",500).kind==WAIT,"No tap on stale screen");
        Screen detail=screen(2,button(22,"Cancel"),button(31,"Start button"));
        Next start=f.next(detail,"",700);expect(start.id==31&&start.kind==TAP,"Re-read target after navigation");
        expect(f.next(screen(3,button(7,"Pause")),"",925).kind==FINISH,"Observe after final action");
        ScreenFlow rejected=new ScreenFlow("tap start");
        rejected.next(detail,"",10);
        expect(rejected.next(detail,"",1800).kind==STOP,"Never retry a side effect on an unchanged screen");

        ScreenFlow cafe=new ScreenFlow("open menus then select seasonal then open ginger tea");
        expect(cafe.next(screen(1,button(0,"Menus")),"",0).kind==TAP,"Unknown app with visible button");
        expect(cafe.next(screen(2,button(5,"Seasonal")),"",180).id==5,"Dynamic screen label");
        expect(cafe.next(screen(3,button(9,"Ginger tea")),"",360).id==9,"No restaurant-specific instruction file");
        expect(cafe.next(screen(4,button(8,"Ingredients")),"",575).kind==FINISH,"New page");
        ScreenFlow handoff=new ScreenFlow("open calendar and explain next week");
        handoff.next(null,"sample.app",0);
        Next plan=handoff.next(screen(1,button(4,"Agenda")),"",300);
        expect(plan.kind==PLAN&&plan.text.equals("explain next week"),"Partial handoff preserves remainder");
        ScreenFlow missing=new ScreenFlow("open books then tap poetry");
        missing.next(null,"sample.app",0);
        expect(missing.next(home,"",200).kind==WAIT,"Delay while loading content");
        expect(missing.next(home,"",910).kind==PLAN,"Seek model guidance for hidden item");
        ScreenFlow noApp=new ScreenFlow("open books then tap poetry");
        noApp.next(null,"sample.app",10);
        expect(noApp.next(null,"",5300).kind==STOP,"Bounded wait");
        ScreenFlow wrong=new ScreenFlow("tap timer then open menu");
        wrong.next(home,"",0);
        expect(wrong.next(new Screen("another.app",2,List.of(button(7,"Menu"))),"",260).kind==STOP,"Accidental app switch");
        expect(new ScreenFlow("tap one").next(screen(3,button(0,"One"),button(1,"One")),"",0).kind==STOP,"Duplicate control");
        expect(new ScreenFlow("tap delete").next(screen(1,button(0,"Delete")),"",0).kind==STOP,"Restricted button");
        expect(new ScreenFlow("tap timer").next(screen(1,new Item(2,"Timer","pay_now",true,false,false)),"",0).kind==STOP,"Unsafe resource");
        expect(new ScreenFlow("tap events").next(screen(1,new Item(2,"","app:id/btn_events",true,false,false)),"",0).kind==TAP,"Icon ID");
        expect(new ScreenFlow("tap हिन्दी").next(screen(1,button(3,"हिन्दी")),"",0).id==3,"Non-English label");
        expect(new ScreenFlow("tap hidden").next(screen(1,new Item(3,"Hidden","",false,false,false)),"",0).kind==PLAN,"Disabled node");
        expect(new ScreenFlow("open timer").next(screen(1,new Item(2,"Timer","",true,true,false)),"",0).kind==FINISH,"Selected tab");
        expect(!ScreenRules.allowed("show the schedule","Start","",false),"No implicit start");
        expect(!ScreenRules.allowed("open feed","Like","",false),"Like shortcut owns heart");
        expect(!ScreenRules.allowed("open the page","Notifications","",true),"Toggle needs explicit target");
        expect(ScreenRules.visual("open menu","Menu"),"Visual navigation icon");
        expect(!ScreenRules.visual("tap buy","Buy"),"No visual purchase");
        expect(!ScreenRules.visual("circle profile","Profile"),"No tap while guiding");
        expect(ScreenRules.acceptsText("type Blue Sky","Blue Sky",false),"Requested draft");
        expect(!ScreenRules.acceptsText("type Blue Sky","other text",false),"No screen-injected text");
        expect(ScreenRules.acceptsText("find mangoes","mangoes",true),"Requested search");
        expect(!ScreenRules.acceptsText("show apples","apples",false),"No implicit typing in non-search field");
        Item parent=button(0,"Timer");
        Item child=new Item(1,"Timer","",true,false,false,0);
        Item distinct=new Item(2,"Timer","",true,false,false,2);
        expect(new ScreenFlow("tap timer").next(screen(1,parent,child),"",0).kind==TAP,"Parent and text are a single target");
        expect(new ScreenFlow("tap timer").next(screen(1,parent,child,distinct),"",0).kind==STOP,"Different controls still ambiguous");
        expect(ScreenRules.allowed("go to timer","Timer, tab 2 of 4","clock:id/nav_timer",true),"Checkable navigation tab");
        expect(!ScreenRules.allowed("go to timer","Timer","clock:id/switch",true),"Do not change a setting to navigate");
        expect(!ScreenRules.allowed("open timer","Timer","clock:id/allow_access",true),"Restricted parent");
        TextIntent search=TextIntent.parse("Search for MobilePilot on YouTube");
        expect(search.kind==TextIntent.Kind.SEARCH&&search.body.equals("MobilePilot")&&search.matchesApp("com.google.android.youtube"),"Search exact query and app");
        expect(!search.allows("MobilePilot",false),"Search cannot fill unrelated fields");
        expect(search.allows("mobilepilot",true),"Search capitalization tolerance; dispatch original query");
        TextIntent send=TextIntent.parse("Open WhatsApp and send message to Raju saying Hello there!");
        expect(send.kind==TextIntent.Kind.SEND&&send.recipient.equals("Raju")&&send.body.equals("Hello there!"),"Named send parsed");
        expect(send.matchesApp("com.whatsapp")&&!send.matchesApp("com.instagram.android"),"Explicit send app bound");
        expect(send.allows("Raju",true)&&!send.allows("Hello there!",true),"Search named recipient, not message");
        expect(send.allows("Hello there!",false)&&!send.allows("Raju",false),"Exact message only");
        expect(TextIntent.parse("send Hello in this chat").recipient.isEmpty(),"Current conversation");
        expect(TextIntent.parse("type Hello").kind==TextIntent.Kind.DRAFT,"Draft only");
        expect(TextIntent.parse("do not send hello").kind==TextIntent.Kind.NONE,"Negated request");
        expect(TextIntent.parse("send a photo to Raju").kind==TextIntent.Kind.NONE,"No attachments");
        expect(TextIntent.parse("send money to Raju").kind==TextIntent.Kind.NONE,"No payments");
        expect(TextIntent.parse("send Hello then send Bye").kind==TextIntent.Kind.NONE,"No compound sends");
        expect(TextIntent.sendButton("Send message","")&&!TextIntent.sendButton("Send money","send"),"Only message button label");
        expect(TextIntent.composer("com.whatsapp","com.whatsapp:id/entry","Message"),"WhatsApp editor");
        expect(!TextIntent.composer("com.android.chrome","input","Message"),"No arbitrary app send");
        expect(!ScreenRules.allowed("send hello","Send","",false),"Generic taps still cannot send");
        expect(TextIntent.parse("type తెలుగు").allows("తెలుగు",false),"Unicode payload preserved");
        TextIntent blinkit=TextIntent.parse("Open Blinkit and search for dairymilk.");
        expect(blinkit.kind==TextIntent.Kind.SEARCH&&blinkit.app.equals("blinkit")&&blinkit.body.equals("dairymilk"),"Arbitrary app compound query");
        expect(blinkit.allows("Dairy Milk",true)&&!blinkit.allows("Dairy Milk chocolate",true),"Equivalent query only");
        expect(!blinkit.allows("dairymilk",false),"Never put query in unrelated edit field");
        TextIntent store=TextIntent.parse("Launch Big Basket app then search for apples");
        expect(store.kind==TextIntent.Kind.SEARCH&&store.app.equals("big basket")&&store.body.equals("apples"),"Multiword app");
        expect(TextIntent.parse("open Notepad and type Hello!").body.equals("Hello!"),"Generic app draft preserves punctuation");
        expect(TextIntent.parse("open Blinkit and buy milk").kind==TextIntent.Kind.NONE,"No purchasing intent");
        expect(SearchPolicy.field("","Search for products","",false),"Search hint");
        expect(SearchPolicy.field("","","com.example:id/search_input",false),"Search resource");
        expect(SearchPolicy.field("","","",true),"Advertised IME search");
        expect(!SearchPolicy.field("Address","","",false),"No address as search");
        expect(SearchPolicy.control("Search for milk","")>0,"Search placeholder");
        expect(SearchPolicy.control("Search results","")==0,"Results not a search control");
        expect(SearchPolicy.control("Search payment","")==0,"Sensitive control");
        CloudBudget cloud=new CloudBudget();
        cloud.requested(1000);expect(cloud.spacing(1500)==700,"Provider pacing");
        cloud.limited(2000,"120");expect(cloud.cooldown(3000)==119000,"Respect retry-after");
        expect(cloud.cooldown(122000)==0,"Cooldown expires");
        cloud.limited(130000,"");expect(cloud.cooldown(130000)==60000,"Default cooldown");
        TextIntent suffix=TextIntent.parse("Search for Dairy Milk on Blinkit",List.of("Blinkit","WhatsApp"));
        expect(suffix.kind==TextIntent.Kind.SEARCH&&suffix.app.equals("blinkit")&&suffix.body.equals("Dairy Milk"),"Dynamic installed app suffix");
        expect(TextIntent.parse("Open Blinkit, search for milk").body.equals("milk"),"Speech punctuation");
        expect(TextIntent.parse("Open Blinkit search for milk").body.equals("milk"),"No conjunction needed");
        System.out.println(count+" general control checks passed");
    }
}
