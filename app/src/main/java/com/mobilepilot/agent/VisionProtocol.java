package com.mobilepilot.agent;
import org.json.*;
import java.io.IOException;
import static com.mobilepilot.agent.UniversalActions.obj;

/** Provider-specific wire format only. Action validation stays on the phone. */
final class VisionProtocol {
    static final String OLLAMA="http://127.0.0.1:11434/api/chat";
    static final String LOCAL_MODEL="qwen3-vl:2b";
    static final String GROQ="https://api.groq.com/openai/v1/chat/completions";
    static final String GROQ_MODEL="qwen/qwen3.8-27b";
    static final String QWEN="qwen/qwen3-vl-8b-instruct";
    static final String OPENROUTER="https://openrouter.ai/api/v1/chat/completions";
    static JSONObject payload(boolean qwen,String model,String system,String text,String jpeg){
        if(LOCAL_MODEL.equals(model)){
            JSONObject user=jpeg==null?obj("role","user","content",text):
                obj("role","user","content",text,"images",new JSONArray().put(jpeg));
            return obj("model",model,"stream",false,"keep_alive","2m",
                "options",obj("num_ctx",4096,"num_predict",220,"temperature",0.1),
                "messages",new JSONArray().put(obj("role","system","content",system)).put(user));
        }
        if(qwen){
            JSONArray parts=new JSONArray().put(obj("type","text","text",text));
            if(jpeg!=null)parts.put(obj("type","image_url","image_url",obj("url","data:image/jpeg;base64,"+jpeg)));
            if(GROQ_MODEL.equals(model))return obj("model",model,"stream",true,"reasoning_effort","none",
                "temperature",0.1,"max_completion_tokens",400,"messages",new JSONArray()
                    .put(obj("role","system","content",system)).put(obj("role","user","content",parts)));
            return obj("model",QWEN,"stream",true,"temperature",0.1,"max_tokens",460,
                "messages",new JSONArray().put(obj("role","system","content",system))
                    .put(obj("role","user","content",parts)));
        }
        JSONArray parts=new JSONArray().put(obj("text",text));
        if(jpeg!=null)parts.put(obj("inlineData",obj("mimeType","image/jpeg","data",jpeg)));
        JSONObject config=model.equals("gemini-3.8-flash")
            ?obj("maxOutputTokens",1024,"temperature",0.1,"thinkingConfig",obj("thinkingLevel","LOW"))
            :obj("maxOutputTokens",512,"temperature",0.1);
        return obj("systemInstruction",obj("parts",new JSONArray().put(obj("text",system))),
            "contents",new JSONArray().put(obj("role","user","parts",parts)),"generationConfig",config);
    }

    private final boolean qwen;
    private final StringBuilder response=new StringBuilder();
    private boolean done;
    VisionProtocol(boolean qwen){this.qwen=qwen;}
    boolean accept(JSONObject event)throws IOException{
        if(event.has("error"))throw new IOException("Model stream error");
        JSONArray options=event.optJSONArray(qwen?"choices":"candidates");
        JSONObject first=options==null?null:options.optJSONObject(0);
        if(first==null)return false;
        if(first.has("error"))throw new IOException("Model generation error");
        if(qwen){
            JSONObject delta=first.optJSONObject("delta");
            if(delta!=null&&!delta.isNull("content"))response.append(delta.optString("content"));
        }else{
            JSONObject content=first.optJSONObject("content");
            JSONArray parts=content==null?null:content.optJSONArray("parts");
            if(parts!=null)for(int i=0;i<parts.length();i++){
                JSONObject part=parts.optJSONObject(i);
                if(part!=null&&!part.optBoolean("thought"))response.append(part.optString("text"));
            }
        }
        if(response.length()>2200)throw new IOException("Oversized command");
        String reason=qwen?"finish_reason":"finishReason";
        if(!first.isNull(reason)&&!first.optString(reason).isEmpty()){
            if(!"stop".equalsIgnoreCase(first.optString(reason)))throw new IOException("Incomplete response");
            done=true;
        }
        return done;
    }
    static String localCommand(JSONObject event)throws IOException{
        JSONObject msg=event.optJSONObject("message");
        if(event.has("error")||!event.optBoolean("done")||msg==null||!"stop".equals(event.optString("done_reason")))
            throw new IOException("Incomplete Ollama result");
        VisionProtocol wire=new VisionProtocol(true);
        wire.response.append(msg.optString("content"));wire.done=true;
        return wire.command();
    }
    static String diagnostic(String raw){
        String x=raw.toLowerCase(java.util.Locale.ROOT);
        if(x.contains("memory")||x.contains("alloc")||x.contains("oom"))return "Memory allocation failed · close other apps and restart Ollama";
        if(x.contains("executable")||x.contains("fork/exec"))return "Runner launch failed · check Termux installation and PATH";
        if(x.contains("image")||x.contains("vision")||x.contains("projector"))return "Vision processing failed · check model and Ollama version";
        if(x.contains("context")||x.contains("too long"))return "Context limit · shorten request";
        if(x.contains("runner")||x.contains("signal")||x.contains("killed"))return "Model runner stopped · inspect ollama serve output";
        return "Server error · inspect ollama serve output";
    }
    static boolean retryLocal(int code,boolean hasImage,boolean reduced){
        return code==500&&hasImage&&!reduced;
    }
    String command()throws IOException{
        if(!done)throw new IOException("Response interrupted");
        String line=response.toString().trim().replaceFirst("^"+(char)96+"{3}(?:text|plaintext)?\\s*","")
            .replaceFirst("\\s*"+(char)96+"{3}$","").trim();
        if(line.isEmpty()||line.contains("\n")||line.contains("\r"))throw new IOException("Expected one command");
        return line;
    }
}
