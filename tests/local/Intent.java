package android.content; public class Intent {public static String lang;public Intent(String s){} public Intent putExtra(String k,Object v){if(k.equals("lang"))lang=v.toString();return this;}}
