package android.view.accessibility;
public class AccessibilityNodeInfo {
    public static int ACTION_CLICK=16;
    public int clicks;
    public String pkg,id,text;
    public boolean isClickable(){return true;}
    public boolean isEnabled(){return true;}
    public boolean isVisibleToUser(){return true;}
    public boolean performAction(int action){clicks++;return true;}
}
