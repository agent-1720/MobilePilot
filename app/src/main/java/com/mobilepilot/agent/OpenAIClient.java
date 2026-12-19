package com.mobilepilot.agent;

import java.io.IOException;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import org.json.JSONObject;

/** No project key is accepted. Only a same-origin HTTPS gateway can receive the phone token. */
final class OpenAIClient {
    static String origin(String url) {
        HttpUrl parsed=HttpUrl.parse(url.trim());
        if(parsed==null||!parsed.isHttps()||!parsed.username().isEmpty()||!parsed.password().isEmpty()
            ||parsed.query()!=null||parsed.fragment()!=null||!"/".equals(parsed.encodedPath())
            ||url.contains("@")||parsed.host().equals("api.openai.com"))return "";
        String s=parsed.toString();
        return s.substring(0,s.length()-1);
    }
    static boolean token(String value){
        return value!=null&&value.matches("(?!sk-)[A-Za-z0-9_-]{32,128}");
    }
    static OkHttpClient http(){
        return new OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
            .retryOnConnectionFailure(false).connectTimeout(8,TimeUnit.SECONDS)
            .readTimeout(25,TimeUnit.SECONDS).callTimeout(27,TimeUnit.SECONDS).build();
    }
    interface Listener {void response(JSONObject result,String error,int retry);}
    private final OkHttpClient http;
    private final String url,credential;
    private final android.os.Handler handler;
    OpenAIClient(OkHttpClient http,android.os.Handler handler,String origin,String token){
        this.http=http;this.handler=handler;this.url=origin(origin);credential=token;
        if(url.isEmpty()||!token(token))throw new IllegalArgumentException();
    }
    static String message(int code,String error){
        switch(error){
            case "configuration":return "Set both private variables on the gateway and redeploy";
            case "pairing":return "Phone token does not match the gateway";
            case "server_key":return "Check the OpenAI key on your server";
            case "model_access":return "Check model access for your OpenAI project";
            case "model_request":return "OpenAI rejected the request format or model";
            case "incomplete":return "No complete decision returned";
            case "timeout":return "Gateway timed out";
            case "input":return "Invalid task or session data";
        }
        if(code==429)return "Rate limit or API quota reached";
        if(code==404)return "Check the HTTPS site address and deployment";
        return "Gateway HTTP "+code;
    }
    Call post(String operation,JSONObject body,Listener callback){
        Request req=new Request.Builder().url(url+"/api/pilot/"+operation)
            .header("Authorization","Bearer "+credential)
            .post(RequestBody.create(body.toString(), MediaType.get("application/json"))).build();
        Call c=http.newCall(req);
        c.enqueue(new Callback(){
            void deliver(Call call,JSONObject result,String error,int retry){
                handler.post(()->{if(!call.isCanceled())callback.response(result,error,retry);});
            }
            public void onFailure(Call call,IOException e){deliver(call,null,"Cannot reach the HTTPS gateway",0);}
            public void onResponse(Call call,Response response){
                try(Response r=response){
                    int code=r.code(),retry=0;
                    if(code==429){
                        try{retry=Math.max(1,Math.min(86400,Integer.parseInt(r.header("Retry-After","60"))));}
                        catch(Exception e){retry=60;}
                    }
                    JSONObject value=null;
                    try{value=new JSONObject(r.peekBody(80000).string());}catch(Exception ignored){}
                    if(!r.isSuccessful())deliver(call,null,message(code,value==null?"":value.optString("error")),retry);
                    else if(value==null)deliver(call,null,"Expected a MobilePilot gateway response",0);
                    else deliver(call,value,"",0);
                }catch(Exception e){deliver(call,null,"Unreadable gateway response",0);}
            }
        });
        return c;
    }
}
