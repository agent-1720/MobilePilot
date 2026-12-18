package android.view.accessibility;
import android.graphics.Rect;
import java.util.*;
public class AccessibilityNodeInfo {
    public String desc,id;
    public boolean selected,checked,clickable=true;
    public Rect bounds;
    public List<AccessibilityNodeInfo> children=new ArrayList<>();
    public Runnable action=()->{};
    public int clicks;
    public AccessibilityNodeInfo(String label,String resource,int x,int y,int size){
        desc=label;id=resource;bounds=new Rect(x,y,x+size,y+size);
    }
    public String getPackageName(){return "com.instagram.android";}
    public String getContentDescription(){return desc;}
    public String getText(){return "";}
    public boolean isEnabled(){return true;}
    public boolean isVisibleToUser(){return true;}
    public boolean isEditable(){return false;}
    public boolean isPassword(){return false;}
    public int getWindowId(){return 1;}
    public AccessibilityNodeInfo getParent(){return null;}
    public int getChildCount(){return children.size();}
    public AccessibilityNodeInfo getChild(int i){return children.get(i);}
    public void getBoundsInScreen(Rect r){r.left=bounds.left;r.top=bounds.top;r.right=bounds.right;r.bottom=bounds.bottom;}
    public boolean isClickable(){return clickable;}
    public boolean isSelected(){return selected;}
    public boolean isChecked(){return checked;}
    public boolean isCheckable(){return checked;}
}
