package com.ecora.downloader;

import android.app.Activity;
import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

/** A local, non-touchable overlay and in-app pointer; no global mouse/accessibility service. */
final class TvRemotePointer {
    interface Host { boolean enabled(); void scroll(int dx,int dy,float ticks,float x,float y); }
    static boolean isTelevision(Context context) {
        UiModeManager mode=(UiModeManager)context.getSystemService(Context.UI_MODE_SERVICE);
        PackageManager pm=context.getPackageManager();
        return (mode!=null&&mode.getCurrentModeType()==Configuration.UI_MODE_TYPE_TELEVISION)
                ||pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
                ||pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION);
    }
    private final FrameLayout root;
    private final Host host;
    private final Cursor cursor;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final float density;
    private float x,y;
    private boolean positioned,clicked,hovering,dispatching;
    private long clickStart,moveStart;
    private int directionKey=0,clickKey=0;
    private final Runnable idle=()->{ if(directionKey==0&&!clicked)hide(); };
    private final Runnable repeat=new Runnable(){@Override public void run(){
        if(directionKey==0||!host.enabled()){suspend();return;}
        move(directionKey,SystemClock.uptimeMillis()-moveStart);
        handler.postDelayed(this,TvPointerPolicy.REPEAT_MS);
    }};
    TvRemotePointer(Activity activity,FrameLayout root,Host host){
        this.root=root;this.host=host;density=activity.getResources().getDisplayMetrics().density;
        cursor=new Cursor(activity);cursor.setElevation(10000*density);
        cursor.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cursor.setFocusable(false);cursor.setClickable(false);cursor.setVisibility(View.INVISIBLE);
        root.addView(cursor,new FrameLayout.LayoutParams(-1,-1));
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(positioned){clamp();cursor.invalidate();}});
    }
    boolean isDispatching(){return dispatching;}
    private float margin(float span){return Math.min(7*density,Math.max(0,(span-1)/2));}
    private float minX(){return margin(root.getWidth());}
    private float minY(){return margin(root.getHeight());}
    private float maxX(){return Math.max(minX(),root.getWidth()-1-minX());}
    private float maxY(){return Math.max(minY(),root.getHeight()-1-minY());}
    private void clamp(){x=TvPointerPolicy.clamp(x,minX(),maxX());y=TvPointerPolicy.clamp(y,minY(),maxY());}
    private boolean show(){
        if(root.getWidth()<2||root.getHeight()<2)return false;
        if(!positioned){x=root.getWidth()/2f;y=root.getHeight()/2f;positioned=true;}
        clamp();cursor.setVisibility(View.VISIBLE);cursor.invalidate();
        handler.removeCallbacks(idle);return true;
    }
    private void scheduleIdle(){handler.removeCallbacks(idle);handler.postDelayed(idle,TvPointerPolicy.IDLE_MS);}
    private boolean arrows(int key){return key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT||key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN;}
    private boolean select(int key){return key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_ENTER||key==KeyEvent.KEYCODE_NUMPAD_ENTER||key==KeyEvent.KEYCODE_BUTTON_A;}
    boolean handle(KeyEvent event){
        int key=event.getKeyCode(), action=event.getAction();
        if(!host.enabled()) {suspend();return false;}
        if(!arrows(key)&&!select(key)&&key!=KeyEvent.KEYCODE_PAGE_UP&&key!=KeyEvent.KEYCODE_PAGE_DOWN)return false;
        if(action!=KeyEvent.ACTION_DOWN&&action!=KeyEvent.ACTION_UP)return false;
        if(arrows(key)){
            if(action==KeyEvent.ACTION_DOWN){
                if(directionKey!=key){stopDirection();cancelClick();directionKey=key;moveStart=SystemClock.uptimeMillis();move(key,0);handler.postDelayed(repeat,TvPointerPolicy.FIRST_REPEAT_MS);}
            }else if(directionKey==key){stopDirection();scheduleIdle();}
            return true;
        }
        if(key==KeyEvent.KEYCODE_PAGE_UP||key==KeyEvent.KEYCODE_PAGE_DOWN){
            if(action==KeyEvent.ACTION_DOWN&&show())host.scroll(0,key==KeyEvent.KEYCODE_PAGE_UP?-1:1,3,x,y);
            scheduleIdle();return true;
        }
        if(action==KeyEvent.ACTION_DOWN){
            if(event.getRepeatCount()==0&&!clicked&&show()){
                stopDirection();clickKey=key;clickStart=SystemClock.uptimeMillis();clicked=true;touch(MotionEvent.ACTION_DOWN);
            }
        }else if(clicked&&clickKey==key){clicked=false;touch(MotionEvent.ACTION_UP);clickKey=0;scheduleIdle();}
        return true;
    }
    private void move(int key,long held){
        if(!show())return;
        int dx=key==KeyEvent.KEYCODE_DPAD_LEFT?-1:key==KeyEvent.KEYCODE_DPAD_RIGHT?1:0;
        int dy=key==KeyEvent.KEYCODE_DPAD_UP?-1:key==KeyEvent.KEYCODE_DPAD_DOWN?1:0;
        if((dx!=0&&TvPointerPolicy.outward(x,minX(),maxX(),dx))||(dy!=0&&TvPointerPolicy.outward(y,minY(),maxY(),dy))){
            host.scroll(dx,dy,TvPointerPolicy.edgeTicks(held),x,y);
        }else{
            float step=TvPointerPolicy.step(Math.min(root.getWidth(),root.getHeight()),held);
            x+=dx*step;y+=dy*step;clamp();hover(MotionEvent.ACTION_HOVER_MOVE);cursor.invalidate();
        }
    }
    private void stopDirection(){directionKey=0;handler.removeCallbacks(repeat);}
    private void cancelClick(){if(clicked){clicked=false;touch(MotionEvent.ACTION_CANCEL);}clickKey=0;}
    private void touch(int action){
        MotionEvent e=MotionEvent.obtain(clickStart,SystemClock.uptimeMillis(),action,x,y,0);
        e.setSource(InputDevice.SOURCE_TOUCHSCREEN);dispatching=true;
        try{root.dispatchTouchEvent(e);}finally{dispatching=false;e.recycle();}
    }
    private void hover(int action){
        if(action==MotionEvent.ACTION_HOVER_EXIT&&!hovering)return;
        long now=SystemClock.uptimeMillis();MotionEvent e=mouseEvent(now,action,x,y,0,0);
        try{root.dispatchGenericMotionEvent(e);hovering=action!=MotionEvent.ACTION_HOVER_EXIT;}finally{e.recycle();}
    }
    static MotionEvent mouseEvent(long now,int action,float x,float y,float horizontal,float vertical){
        MotionEvent.PointerProperties p=new MotionEvent.PointerProperties();p.id=0;p.toolType=MotionEvent.TOOL_TYPE_MOUSE;
        MotionEvent.PointerCoords c=new MotionEvent.PointerCoords();c.x=x;c.y=y;c.setAxisValue(MotionEvent.AXIS_HSCROLL,horizontal);c.setAxisValue(MotionEvent.AXIS_VSCROLL,vertical);
        return MotionEvent.obtain(now,now,action,1,new MotionEvent.PointerProperties[]{p},new MotionEvent.PointerCoords[]{c},0,0,1,1,0,0,InputDevice.SOURCE_MOUSE,0);
    }
    void hide(){handler.removeCallbacks(idle);hover(MotionEvent.ACTION_HOVER_EXIT);cursor.setVisibility(View.INVISIBLE);}
    void suspend(){stopDirection();cancelClick();hide();}
    private final class Cursor extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path=new Path();
        Cursor(Context context){super(context);}
        @Override protected void onDraw(Canvas canvas){
            if(!positioned)return;
            // High-contrast hotspot remains visible against both dark and bright content.
            float size=26*density, sx=x+size<getWidth()?1:-1, sy=y+size<getHeight()?1:-1;
            canvas.save();canvas.translate(x,y);canvas.scale(sx,sy);
            path.reset();path.moveTo(0,0);path.lineTo(size*.68f,size*.45f);path.lineTo(size*.38f,size*.48f);path.lineTo(size*.58f,size*.82f);path.lineTo(size*.40f,size*.92f);path.lineTo(size*.22f,size*.57f);path.lineTo(0,size*.75f);path.close();
            paint.setStyle(Paint.Style.FILL);paint.setColor(Color.WHITE);canvas.drawPath(path,paint);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStrokeWidth(1.7f*density);paint.setColor(0xff171717);canvas.drawPath(path,paint);canvas.restore();
        }
    }
}
