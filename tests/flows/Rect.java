package android.graphics;
public class Rect {
    public int left,top,right,bottom;
    public Rect(){}
    public Rect(int l,int t,int r,int b){left=l;top=t;right=r;bottom=b;}
    public int centerX(){return (left+right)/2;}
    public int centerY(){return (top+bottom)/2;}
    public int width(){return right-left;}
    public int height(){return bottom-top;}
    public boolean isEmpty(){return width()<=0||height()<=0;}
    public boolean contains(int x,int y){return x>=left&&x<right&&y>=top&&y<bottom;}
    public static boolean intersects(Rect a,Rect b){return a.left<b.right&&a.right>b.left&&a.top<b.bottom&&a.bottom>b.top;}
}
