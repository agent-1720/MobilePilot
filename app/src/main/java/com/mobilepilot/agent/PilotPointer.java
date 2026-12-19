package com.mobilepilot.agent;
import android.graphics.*;
import android.view.*;
import android.content.Context;
import android.os.SystemClock;

/** The small, draggable session control. The separate target indicator never consumes a tap. */
final class PilotPointer extends View {
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path arrow=new Path();
    private final UniversalLiveService service;
    private final boolean indicator;
    private final int slop;
    private WindowManager.LayoutParams pos;
    private float downX,downY;
    private int originX,originY;
    private boolean moving,held;
    private final Runnable hold=()->{if(!moving&&isAttachedToWindow()){held=true;performLongClick();}};

    PilotPointer(Context c,UniversalLiveService v,boolean target){
        super(c);service=v;indicator=target;slop=ViewConfiguration.get(c).getScaledTouchSlop();
        arrow.moveTo(10,7);arrow.lineTo(37,24);arrow.lineTo(26,26);arrow.lineTo(32,38);
        arrow.lineTo(25,41);arrow.lineTo(19,29);arrow.lineTo(11,36);arrow.close();
        ink.setStrokeJoin(Paint.Join.ROUND);
        if(!target){
            setContentDescription("MobilePilot controls. Hold to stop, drag to move.");
            setOnClickListener(view->v.toggleControls());
            setOnLongClickListener(view->{v.stopTask();return true;});
        }
    }
    void attach(){
        int size=service.dp(48);
        pos=new WindowManager.LayoutParams(size,size,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL|
            WindowManager.LayoutParams.FLAG_SECURE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT);
        pos.gravity=Gravity.TOP|Gravity.LEFT;
        pos.x=getResources().getDisplayMetrics().widthPixels-size-service.dp(8);
        pos.y=getResources().getDisplayMetrics().heightPixels/3;
        service.wm.addView(this,pos);
    }
    boolean low(){return pos!=null&&pos.y>getResources().getDisplayMetrics().heightPixels/2;}
    int tipX(){int[] xy=new int[2];getLocationOnScreen(xy);return xy[0]+service.dp(10);}
    int tipY(){int[] xy=new int[2];getLocationOnScreen(xy);return xy[1]+service.dp(7);}
    @Override protected void onDraw(Canvas c){
        c.scale(getWidth()/48f,getHeight()/48f);
        int accent=indicator?0xff82fdd1:service.muted?0xffffc879:
            service.planner.active()?0xff93c5ff:0xff74f4c5;
        ink.setStyle(Paint.Style.STROKE);
        ink.setStrokeWidth(5f);ink.setColor(0xff101a2a);c.drawPath(arrow,ink);
        ink.setStyle(Paint.Style.FILL);ink.setColor(accent);c.drawPath(arrow,ink);
        if(!indicator){
            ink.setColor(0xff121e2a);c.drawCircle(37,11,6,ink);
            ink.setColor(accent);c.drawCircle(37,11,3.5f,ink);
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(indicator||pos==null)return false;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                downX=e.getRawX();downY=e.getRawY();originX=pos.x;originY=pos.y;
                moving=held=false;
                postDelayed(hold,ViewConfiguration.getLongPressTimeout());return true;
            case MotionEvent.ACTION_MOVE:
                int dx=Math.round(e.getRawX()-downX),dy=Math.round(e.getRawY()-downY);
                if(!moving&&Math.hypot(dx,dy)>slop){
                    moving=true;removeCallbacks(hold);
                    if(!service.editing())service.hideControls();
                }
                if(moving&&!held){
                    pos.x=Math.max(0,Math.min(getResources().getDisplayMetrics().widthPixels-pos.width,originX+dx));
                    pos.y=Math.max(service.dp(26),Math.min(getResources().getDisplayMetrics().heightPixels-pos.height-service.dp(30),originY+dy));
                    service.wm.updateViewLayout(this,pos);
                }
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(hold);
                if(moving&&!held&&!service.editing())service.actions.rememberPointer(tipX(),tipY());
                if(!moving&&!held)performClick();
                return true;
            case MotionEvent.ACTION_CANCEL: removeCallbacks(hold);return true;
            default:return true;
        }
    }
    @Override protected void onDetachedFromWindow(){removeCallbacks(hold);super.onDetachedFromWindow();}
}
