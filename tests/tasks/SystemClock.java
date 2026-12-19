package android.os;
public class SystemClock {
    public static long clock=4000;
    public static long elapsedRealtime(){return clock;}
    public static long uptimeMillis(){return clock;}
}
