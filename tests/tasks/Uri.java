package android.net;
public class Uri {
    public String data;
    public static Uri parse(String s){Uri u=new Uri();u.data=s;return u;}
    public static String encode(String s){return java.net.URLEncoder.encode(s,java.nio.charset.StandardCharsets.UTF_8);}
    public static String encode(String s,String chars){return encode(s).replace("%40","@");}
}
