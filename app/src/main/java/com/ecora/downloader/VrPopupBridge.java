package com.ecora.downloader;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import android.text.Editable;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.AbsListView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * Android WebView opens select/date/context popups as independent native app windows,
 * even when its View has been moved to the private VR display. Keep the real widget
 * attached, render its own View tree locally on the canvas, and relay gaze events.
 * No WebView JavaScript bridge, screen recording, system-window access or new permissions.
 */
final class VrPopupBridge {
    private final Activity activity;
    private final FrameLayout canvas;
    private final View presentationRoot;
    private final int displayId,physicalId;
    private final Handler main;
    private final Runnable onShow,onHide,onFailure;
    private final IdentityHashMap<View,WindowState> windows=new IdentityHashMap<>();
    private final Overlay overlay;
    private View current;
    private boolean stopped,failed;
    private Bitmap image;
    private VrPopupGeometry geometry;
    private int failures;
    private final Runnable tick=new Runnable(){public void run(){if(stopped)return;refresh();if(!stopped)main.postDelayed(this,current==null?45:40);}};
    private static final class WindowState {
        final WindowManager.LayoutParams original=new WindowManager.LayoutParams();
        final IdentityHashMap<EditText,Boolean> editors=new IdentityHashMap<>();
        WindowState(WindowManager.LayoutParams p){original.copyFrom(p);}
    }
    static boolean supported(){return Build.VERSION.SDK_INT>=29;}
    VrPopupBridge(Activity a,FrameLayout canvas,View presentationRoot,int displayId,Handler main,Runnable onShow,Runnable onHide,Runnable onFailure){
        this.activity=a;this.canvas=canvas;this.presentationRoot=presentationRoot;this.displayId=displayId;this.main=main;
        this.onShow=onShow;this.onHide=onHide;this.onFailure=onFailure;
        this.physicalId=a.getWindowManager().getDefaultDisplay().getDisplayId();
        overlay=new Overlay(canvas.getContext());overlay.setVisibility(View.GONE);overlay.setElevation(32*canvas.getResources().getDisplayMetrics().density);
        canvas.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
    }
    void start(){if(supported())main.post(tick);}
    boolean active(){return current!=null;}
    private static boolean eligible(int type){
        return type==WindowManager.LayoutParams.TYPE_APPLICATION
            ||type==WindowManager.LayoutParams.TYPE_APPLICATION_PANEL
            ||type==WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL
            ||type==WindowManager.LayoutParams.TYPE_APPLICATION_ATTACHED_DIALOG;
    }
    private static final class Api29 {
        static List<View> roots(){return android.view.inspector.WindowInspector.getGlobalWindowViews();}
    }
    void refresh(){
        if(stopped||failed||!supported())return;
        try {
            ArrayList<View> alive=new ArrayList<>();View top=null;
            for(View root:Api29.roots()){
                if(root==activity.getWindow().getDecorView()||root==presentationRoot||!root.isAttachedToWindow()||root.getDisplay()==null||root.getVisibility()!=View.VISIBLE||!(root.getLayoutParams() instanceof WindowManager.LayoutParams))continue;
                int id=root.getDisplay().getDisplayId();
                if(id!=physicalId&&id!=displayId)continue;
                WindowManager.LayoutParams p=(WindowManager.LayoutParams)root.getLayoutParams();
                if(!eligible(p.type))continue;
                if((p.flags&WindowManager.LayoutParams.FLAG_SECURE)!=0){fail();return;}
                alive.add(root);top=root;
                WindowState state=windows.get(root);
                if(state==null){state=new WindowState(p);windows.put(root,state);}
                suppressEditors(root,state);
                hide(root,p);
            }
            for(View old:new ArrayList<>(windows.keySet()))if(!alive.contains(old)){
                WindowState state=windows.remove(old);restore(old,state);
            }
            if(top!=current){
                overlay.cancelGesture();current=top;failures=0;geometry=null;
                overlay.setVisibility(top==null?View.GONE:View.VISIBLE);
                if(top!=null){overlay.bringToFront();onShow.run();}
                else{recycleImage();onHide.run();}
            }
            if(current==null)return;
            int sw=current.getWidth(),sh=current.getHeight(),cw=canvas.getWidth(),ch=canvas.getHeight();
            if(sw<=0||sh<=0||cw<=0||ch<=0)return;
            geometry=VrPopupGeometry.fit(sw,sh,cw,ch);
            if(geometry==null)return;
            int bw=Math.max(1,Math.min(1440,Math.round(geometry.width))),bh=Math.max(1,Math.min(900,Math.round(geometry.height)));
            if(image==null||image.getWidth()!=bw||image.getHeight()!=bh){recycleImage();image=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);}
            image.eraseColor(Color.TRANSPARENT);Canvas c=new Canvas(image);c.scale(bw/(float)sw,bh/(float)sh);
            current.draw(c);overlay.invalidate();failures=0;
        }catch(RuntimeException|LinkageError|OutOfMemoryError e){if(++failures>=3)fail();}
    }
    private void hide(View root,WindowManager.LayoutParams p){
        int flags=(p.flags|WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)&~WindowManager.LayoutParams.FLAG_DIM_BEHIND;
        if(p.alpha==0f&&p.flags==flags&&p.dimAmount==0f)return;
        WindowManager.LayoutParams hidden=new WindowManager.LayoutParams();hidden.copyFrom(p);
        hidden.alpha=0;hidden.dimAmount=0;hidden.flags=flags;
        manager(root).updateViewLayout(root,hidden);
    }
    private WindowManager manager(View root){
        Object wm=root.getContext().getSystemService(android.content.Context.WINDOW_SERVICE);
        return wm instanceof WindowManager?(WindowManager)wm:activity.getWindowManager();
    }
    private void suppressEditors(View v,WindowState state){
        if(v instanceof EditText){EditText edit=(EditText)v;if(!state.editors.containsKey(edit)){state.editors.put(edit,edit.getShowSoftInputOnFocus());edit.setShowSoftInputOnFocus(false);}}
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++)suppressEditors(group.getChildAt(i),state);}
    }
    private void restore(View root,WindowState state){
        if(state==null)return;
        for(EditText edit:state.editors.keySet())edit.setShowSoftInputOnFocus(state.editors.get(edit));
        if(root.isAttachedToWindow()&&root.getLayoutParams() instanceof WindowManager.LayoutParams){
            try{
                WindowManager.LayoutParams p=new WindowManager.LayoutParams();p.copyFrom((WindowManager.LayoutParams)root.getLayoutParams());
                int mask=WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE|WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_DIM_BEHIND;
                p.flags=(p.flags&~mask)|(state.original.flags&mask);p.alpha=state.original.alpha;p.dimAmount=state.original.dimAmount;
                manager(root).updateViewLayout(root,p);
            }catch(RuntimeException ignored){}
        }
    }
    private void fail(){if(failed||stopped)return;failed=true;stop();onFailure.run();}
    boolean back(){
        View target=current;if(target==null)return false;
        long now=SystemClock.uptimeMillis();
        target.dispatchKeyEvent(new KeyEvent(now,now,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_BACK,0));
        target.dispatchKeyEvent(new KeyEvent(now,now+1,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_BACK,0));
        refresh();return true;
    }
    boolean scroll(int direction){
        if(current==null)return false;
        View scrollable=findScrollable(current,direction);
        int delta=scrollable==null?0:VrScrollPolicy.step(direction,scrollable.getHeight());
        if(scrollable instanceof AbsListView)((AbsListView)scrollable).smoothScrollBy(delta,VrScrollPolicy.ANIMATION_MS);
        else if(scrollable instanceof ScrollView)((ScrollView)scrollable).smoothScrollBy(0,delta);
        else if(scrollable!=null)scrollable.scrollBy(0,delta);
        refresh();return true;
    }
    private static View findScrollable(View v,int direction){
        if(v.getVisibility()!=View.VISIBLE)return null;
        if((v instanceof AbsListView||v instanceof ScrollView)&&v.canScrollVertically(direction))return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View match=findScrollable(g.getChildAt(i),direction);if(match!=null)return match;}}
        return v.canScrollVertically(direction)?v:null;
    }
    boolean prepareKeyboard(){if(current==null)return false;EditText edit=findEditor(current);if(edit!=null)edit.requestFocus();return true;}
    boolean type(String key){
        if(current==null)return false;EditText edit=findEditor(current);if(edit==null)return true;
        if("ENTER".equals(key)){edit.clearFocus();return true;}
        Editable value=edit.getText();int a=Math.max(0,edit.getSelectionStart()),b=Math.max(0,edit.getSelectionEnd());
        int lo=Math.min(value.length(),Math.min(a,b)),hi=Math.min(value.length(),Math.max(a,b));
        if("BACKSPACE".equals(key)){if(lo==hi&&lo>0)lo--;value.delete(lo,hi);}else value.replace(lo,hi,key);
        refresh();return true;
    }
    private static EditText findEditor(View v){
        View focus=v.findFocus();if(focus instanceof EditText&&focus.isEnabled())return (EditText)focus;
        if(v instanceof EditText&&v.isEnabled())return (EditText)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){EditText edit=findEditor(g.getChildAt(i));if(edit!=null)return edit;}}
        return null;
    }
    private void recycleImage(){image=null;}
    void stop(){
        if(stopped)return;stopped=true;main.removeCallbacks(tick);overlay.cancelGesture();
        for(View root:new ArrayList<>(windows.keySet())){
            // A native window on the secondary display must be closed before the display disappears.
            if(root.isAttachedToWindow()&&root.getDisplay()!=null&&root.getDisplay().getDisplayId()==displayId){
                try{long t=SystemClock.uptimeMillis();root.dispatchKeyEvent(new KeyEvent(t,t,KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_BACK,0));root.dispatchKeyEvent(new KeyEvent(t,t+1,KeyEvent.ACTION_UP,KeyEvent.KEYCODE_BACK,0));}catch(RuntimeException ignored){}
            }
            restore(root,windows.get(root));
        }
        windows.clear();current=null;geometry=null;canvas.removeView(overlay);recycleImage();
    }
    private final class Overlay extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final RectF rect=new RectF();
        private View touchTarget;
        private VrPopupGeometry touchGeometry;
        Overlay(android.content.Context c){super(c);setFocusable(false);setClickable(true);setBackgroundColor(0x78000000);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);if(image==null||geometry==null)return;rect.set(geometry.left,geometry.top,geometry.left+geometry.width,geometry.top+geometry.height);c.drawBitmap(image,null,rect,paint);}
        @Override public boolean onTouchEvent(MotionEvent e){
            int action=e.getActionMasked();
            if(action==MotionEvent.ACTION_DOWN){touchTarget=null;touchGeometry=null;if(current!=null&&geometry!=null&&geometry.contains(e.getX(),e.getY())){touchTarget=current;touchGeometry=geometry;}}
            View target=touchTarget;VrPopupGeometry map=touchGeometry;
            if(target!=null&&target==current&&map!=null){
                MotionEvent local=MotionEvent.obtain(e);android.graphics.Matrix m=new android.graphics.Matrix();
                m.setTranslate(-map.left,-map.top);m.postScale(1/map.scale,1/map.scale);local.transform(m);local.setSource(InputDevice.SOURCE_TOUCHSCREEN);
                try{target.dispatchTouchEvent(local);}finally{local.recycle();}
            }
            if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){touchTarget=null;touchGeometry=null;main.post(VrPopupBridge.this::refresh);}
            return true;
        }
        void cancelGesture(){if(touchTarget!=null){long t=SystemClock.uptimeMillis();MotionEvent e=MotionEvent.obtain(t,t,MotionEvent.ACTION_CANCEL,0,0,0);try{touchTarget.dispatchTouchEvent(e);}catch(RuntimeException ignored){}finally{e.recycle();}}touchTarget=null;touchGeometry=null;}
    }
}
