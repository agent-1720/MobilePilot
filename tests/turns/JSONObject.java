package org.json;
import java.util.*;
public class JSONObject {
    private final Map<String,Object> fields=new HashMap<>();
    public JSONObject put(String name,Object value){fields.put(name,value);return this;}
    public Object opt(String k){return fields.get(k);}
    public int optInt(String k,int fallback){return fields.get(k) instanceof Integer?(int)fields.get(k):fallback;}
    public static String quote(String value){return "\""+value+"\"";}
    public boolean isNull(String k){return fields.get(k)==null;}
    public boolean has(String name){return fields.containsKey(name);}
    public JSONObject optJSONObject(String name){return (JSONObject)fields.get(name);}
    public JSONArray optJSONArray(String name){return (JSONArray)fields.get(name);}
    public String optString(String name){return String.valueOf(fields.getOrDefault(name,""));}
    public boolean optBoolean(String name){return Boolean.TRUE.equals(fields.get(name));}
}
