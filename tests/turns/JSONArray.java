package org.json;
import java.util.*;
public class JSONArray {
    final List<Object> items=new ArrayList<>();
    public JSONArray put(Object value){items.add(value);return this;}
    public int length(){return items.size();}
    public JSONObject optJSONObject(int i){return (JSONObject)items.get(i);}
}
