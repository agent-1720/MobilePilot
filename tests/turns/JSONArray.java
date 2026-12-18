package org.json;
import java.util.*;
public class JSONArray {
    final List<JSONObject> items=new ArrayList<>();
    public JSONArray put(JSONObject value){items.add(value);return this;}
    public int length(){return items.size();}
    public JSONObject optJSONObject(int i){return items.get(i);}
}
