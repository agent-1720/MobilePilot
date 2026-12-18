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
        JSONObject local=VisionProtocol.payload(true,VisionProtocol.LOCAL_MODEL,"rules","goal","jpeg");
        expect(local.optString("model").equals("qwen3-vl:2b"),"Local vision model");
        expect(VisionProtocol.OLLAMA.equals("http://127.0.0.1:11434/api/chat"),"Loopback only");
        expect(local.optJSONArray("messages").optJSONObject(1).optJSONArray("images")!=null,"Local image");
        expect(!VisionProtocol.payload(true,VisionProtocol.LOCAL_MODEL,"rules","goal",null).optJSONArray("messages").optJSONObject(1).has("images"),"No fallback image");
        expect(VisionProtocol.localCommand(obj("done",true,"done_reason","stop","message",obj("content","press #2"))).equals("press #2"),"Native command");
        try{VisionProtocol.localCommand(obj("done",true,"done_reason","length","message",obj("content","press #2")));throw new AssertionError();}catch(IOException e){count++;}
        expect(VisionProtocol.retryLocal(500,true,false)&&!VisionProtocol.retryLocal(500,true,true)&&!VisionProtocol.retryLocal(404,true,false)&&!VisionProtocol.retryLocal(500,false,false),"One inference retry");
        expect(VisionProtocol.diagnostic("requires more system memory").startsWith("Memory"),"Memory errors");
        expect(VisionProtocol.diagnostic("runner exited").startsWith("Model runner"),"Runner error");
        expect(VisionProtocol.diagnostic("bad image").startsWith("Vision"),"Image error");
        JSONObject groq=VisionProtocol.payload(true,VisionProtocol.GROQ_MODEL,"rules","goal","XYZ");
        expect(groq.optString("model").equals("qwen/qwen3.8-27b"),"Groq model");
        expect(groq.optString("reasoning_effort").equals("none"),"Instruct mode");
        expect(groq.optJSONArray("messages").optJSONObject(1).optJSONArray("content").optJSONObject(1).optJSONObject("image_url").optString("url").endsWith(",XYZ"),"Groq image");
        SpeechClip clip=new SpeechClip();
        byte[] loud=new byte[1600],quiet=new byte[1600];
        java.util.Arrays.fill(loud,(byte)6);
        for(int i=0;i<100;i++)clip.accept(quiet);
        expect(!clip.speaking(),"Silence stays local");
        clip.accept(loud);clip.accept(loud);clip.accept(loud);
        expect(clip.speaking(),"Detected speech");
        for(int i=0;i<11;i++)clip.accept(quiet);
        byte[] wave=clip.accept(quiet);
        expect(wave!=null&&!clip.speaking(),"Single clip after pause");
        java.nio.ByteBuffer b=java.nio.ByteBuffer.wrap(wave).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        expect(b.getInt(24)==16000&&b.getInt(40)==wave.length-44&&b.getInt(0)==0x46464952,"16 kHz WAV");
        for(int i=0;i<430;i++)clip.accept(loud);
        for(int i=0;i<11;i++)clip.accept(quiet);
        expect(clip.accept(quiet).length==0,"Discard long commands");
        clip.accept(loud);clip.accept(loud);clip.reset();
        expect(!clip.speaking(),"Cancel recording");
        System.out.println(count+" model protocol checks passed");
    }
}
