package com.mobilepilot.agent;
import java.util.*;
public final class CloudChecks {
    static int count;
    static void check(boolean ok){count++;if(!ok)throw new AssertionError("cloud check "+count);}
    static boolean allow(String action,String value,int id,int n,boolean image){
        return CloudPolicy.permits(action,value,id,500,500,n,image,"Show me my profile",Set.of("chosen.app"));
    }
    public static void main(String[] args){
        check(allow("open","chosen.app",-1,-1,false));
        check(!allow("open","other.app",-1,7,true));
        check(!allow("swipe","up",-1,-1,false));
        check(allow("swipe","up",-1,20,false));
        check(!allow("swipe","down then pay",-1,20,true));
        check(allow("press","",2,3,false));
        check(!allow("press","",3,3,true));
        check(!allow("tap","Search",-1,5,false));
        check(allow("tap","Search",-1,5,true));
        check(!allow("tap","Send",-1,5,true));
        check(!allow("tap","Place order",-1,5,true));
        check(!allow("home","",-1,5,true));
        check(!allow("send","Hi",1,3,true));
        check(!allow("done","all done",-1,-1,false));
        check(!CloudPolicy.permits("tap","profile",1,250,1001,2,true,"go to profile",Set.of()));
        String q="Open Blinkit and search for dairymilk and compare the prices";
        check(CloudPolicy.firstSearch(q).equals("Open Blinkit and search for dairymilk"));
        check(TextIntent.parse(CloudPolicy.firstSearch(q)).body.equals("dairymilk"));
        check(CloudPolicy.firstSearch("Find salt and pepper").equals("Find salt and pepper"));
        check(CloudPolicy.literalSearch("Can you locate Dairy Milk in Blinkit","dairy milk").equals("Dairy Milk"));
        check(CloudPolicy.literalSearch("Don't search for cheese","cheese").isEmpty());
        check(CloudPolicy.literalSearch("Find chocolate","choc").isEmpty());
        check(CloudPolicy.literalSearch("Find chocolate","milk").isEmpty());
        check(CloudPolicy.literalSearch("Send milk to John","milk").isEmpty());
        check(CloudPolicy.complex(q));
        LiveUtterance u=new LiveUtterance();
        check(u.accept("a","Open Instagram and",0,800));
        check(!u.executable()&&u.incomplete());
        check(!u.accept("a","Open Instagram and",0,800));
        check(u.accept("b"," go to chats and send hi to 3rd chat",800,2100));
        check(!u.executable());
        u.delegation="request-1";
        check(u.executable()&&TaskRequest.parse(u.line()).chat==3);
        u.clear();check(!u.pending()&&!u.executable());
        check(!u.accept("c","replay",900,2100));
        u.discard(4000);check(!u.accept("d","Hi",2100,3100));
        check(u.accept("e","Open Gmail and compose a new mail to adsadimulam and the subject is welcome",4400,5700));
        check(u.incomplete());
        check(u.accept("f"," and the body is your are onboarded thanks and send.",5700,7700));
        u.delegation="request-2";
        check(u.executable()&&TaskRequest.parse(u.line()).send);
        check(LiveUtterance.stop("Stop!")&&LiveUtterance.stop("End session"));
        check(!LiveUtterance.stop("Open Clock and stop the timer"));
        check(LiveMediaProtocol.validImage(384,848,488448));
        check(!LiveMediaProtocol.validImage(384,1024,589824));
        check(!LiveMediaProtocol.validImage(384,848,100));
        check(!LiveMediaProtocol.validImage(385,849,490297));
        check(!LiveMediaProtocol.validImage(Integer.MAX_VALUE,Integer.MAX_VALUE,64));
        check(LiveMediaProtocol.incoming("session.input_transcript.delta"));
        check(!LiveMediaProtocol.incoming("session.output_transcript.delta"));
        check(!LiveMediaProtocol.incoming("response.function_call_arguments.done"));
        System.out.println(count+" cloud policy and transcript checks passed");
    }
}
