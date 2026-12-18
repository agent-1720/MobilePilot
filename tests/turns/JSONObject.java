package org.json;
import java.util.*;
public class JSONObject {
    private final Map<String,Object> fields=new HashMap<>();
    public JSONObject put(String name,Object value){fields.put(name,value);return this;}
    public boolean isNull(String k){return fields.get(k)==null;}
    public boolean has(String name){return fields.containsKey(name);}
    public JSONObject optJSONObject(String name){return (JSONObject)fields.get(name);}
    public JSONArray optJSONArray(String name){return (JSONArray)fields.get(name);}
    public String optString(String name){return String.valueOf(fields.getOrDefault(name,""));}
    public boolean optBoolean(String name){return Boolean.TRUE.equals(fields.get(name));}
}
