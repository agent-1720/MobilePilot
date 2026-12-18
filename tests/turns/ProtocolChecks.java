package com.mobilepilot.agent;
import org.json.*;
import static com.mobilepilot.agent.UniversalActions.obj;
import java.io.IOException;

public class ProtocolChecks {
    static int count;
    static void expect(boolean ok,String label){if(!ok)throw new AssertionError(label);count++;}
    static JSONObject choice(String data,String finish){
        return obj("choices",new JSONArray().put(obj("delta",obj("content",data),"finish_reason",finish)));
    }
    public static void main(String[] args)throws Exception{
        JSONObject req=VisionProtocol.payload(true,"ignored","rules","goal","ABC");
        expect(req.optString("model").equals("qwen/qwen3-vl-8b-instruct"),"Qwen model");
        JSONArray messages=req.optJSONArray("messages");
        JSONArray content=messages.optJSONObject(1).optJSONArray("content");
        expect(content.optJSONObject(1).optJSONObject("image_url").optString("url").equals("data:image/jpeg;base64,ABC"),"Qwen receives screen image");
        expect(content.optJSONObject(0).optString("text").equals("goal"),"Qwen receives task");
        JSONObject gemini=VisionProtocol.payload(false,"gemini-3.8-flash","rules","user","def");
        expect(gemini.optJSONArray("contents").optJSONObject(0).optJSONArray("parts").optJSONObject(1).optJSONObject("inlineData").optString("data").equals("def"),"Gemini receives screen");
        expect(gemini.optJSONObject("generationConfig").optJSONObject("thinkingConfig").optString("thinkingLevel").equals("LOW"),"Low reasoning effort");
        VisionProtocol q=new VisionProtocol(true);
        expect(!q.accept(choice("press #",null)),"Incomplete packet");
        try{q.command();throw new AssertionError("Executed truncated output");}catch(IOException good){count++;}
        expect(q.accept(choice("25","stop"))&&q.command().equals("press #25"),"Qwen action");
        VisionProtocol g=new VisionProtocol(false);
        JSONArray parts=new JSONArray().put(obj("thought",true,"text","ignore")).put(obj("text","press #9"));
        g.accept(obj("candidates",new JSONArray().put(obj("finishReason","STOP","content",obj("parts",parts)))));
        expect(g.command().equals("press #9"),"Ignore thought parts");
        VisionProtocol unsafe=new VisionProtocol(true);
        unsafe.accept(choice("press #1\npress #2","stop"));
        try{unsafe.command();throw new AssertionError("Executed stacked actions");}catch(IOException good){count++;}
        try{new VisionProtocol(true).accept(choice("press #3","length"));throw new AssertionError("length");}catch(IOException good){count++;}
        try{new VisionProtocol(true).accept(obj("error","quota"));throw new AssertionError("error");}catch(IOException good){count++;}
        System.out.println(count+" model protocol checks passed");
    }
}
