package android.content;
import android.net.Uri;
public class Intent {
    public static String ACTION_SENDTO="sendto";
    public static int FLAG_ACTIVITY_NEW_TASK=1;
    public String target;
    public Uri data;
    public Intent(String action,Uri uri){data=uri;}
    public Intent setPackage(String pkg){target=pkg;return this;}
    public Intent addFlags(int flags){return this;}
}
