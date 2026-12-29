package com.ecora.downloader;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.content.res.ColorStateList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import android.os.Build;
import android.os.Environment;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.animation.ValueAnimator;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.app.Dialog;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.webkit.*;
import android.widget.*;
import org.json.*;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Date;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.io.ByteArrayInputStream;
import android.view.ViewGroup;

public class MainActivity extends Activity {
    private int BG,CARD,ACCENT,TEXT,MUTED,BORDER,ON_ACCENT,WARN_TEXT;
    private boolean dark, pageDark;
    private VrSession vr;
    private MediaCastController mediaCast;
    private BrowserBlobCast blobCast;
    private BrowserTab blobCastTab;
    private String blobCastUrl;
    private static final int VR_SETUP_REQUEST=804;
    private static final String HOME_URL="https://www.google.com/";
    private boolean startVrAfterSetup;
    private void openVrSetup(View source){
        rememberVideoPosition();
        Intent intent=new Intent(this,VrSetupActivity.class).putExtra("dark",dark);
        if(source!=null&&animateChrome()&&ValueAnimator.areAnimatorsEnabled()&&source.isShown()){
            android.app.ActivityOptions options=android.app.ActivityOptions.makeScaleUpAnimation(source,0,0,source.getWidth(),source.getHeight());
            startActivityForResult(intent,VR_SETUP_REQUEST,options.toBundle());
        }else startActivityForResult(intent,VR_SETUP_REQUEST);
    }
    private int vrResumePosition=-1;
    private boolean vrResumePlaying;
    private void rememberVideoPosition(){
        if(video!=null&&playerReady&&"player".equals(selectedTab)){
            vrResumePosition=Math.max(0,video.getCurrentPosition());vrResumePlaying=video.wantsPlayback();
        }
    }
    private boolean restoreVideoPosition(){
        if(vrResumePosition<0||video==null||!playerReady||paused||!"player".equals(selectedTab))return false;
        int position=vrResumePosition;boolean play=vrResumePlaying;vrResumePosition=-1;
        video.seekTo(position);if(play)video.start();else video.pause();
        return true;
    }
    private void startVr(){
        if(vr!=null||closed||paused)return;
        if(downloadDialog!=null&&downloadDialog.isShowing())return;
        VrSession candidate=new VrSession(this,appRoot,new VrSession.Host(){
            public void vrReady(){safeLeft=safeTop=safeRight=safeBottom=keyboardBottom=animatedKeyboardBottom=0;applyEdgeLayout();appRoot.requestFocus();updateSystemBars();restoreVideoPosition();updatePlayerControls();}
            public void vrExit(String reason){stopVr(true);if(reason!=null)toast(reason);}
            public void vrBack(){browserBack(false);}
            public boolean vrScroll(int direction){return scrollVrPanel(direction);}
            public void vrPrepareKeyboard(){
                if(!browsing()||overviewVisible()||notchOpen()){show("browser");address.requestFocus();}
                else if(!address.hasFocus()&&(web==null||!web.hasFocus()))address.requestFocus();
            }
            public void vrType(String key){typeInVr(key);}
        });
        if(!candidate.supported()){restoreVideoPosition();toast("Diese Brille benötigt ein Smartphone mit Rotationssensor.");return;}
        closeNotchPopup();chromeMotion.unfold(notchBubble,false,null,false);cancelWebContext();cancelTabSlide();hideTabOverview();setToolsExpanded(false);
        if(customView!=null)exitFullscreen();
        if(address.hasFocus()){((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);address.clearFocus();}
        if(vrResumePosition<0)rememberVideoPosition();clearGlassBackdrops();handler.removeCallbacks(glassRefresh);
        for(View panel:new View[]{browserPanel,playerPanel})chromeMotion.resetReveal(panel);
        vr=candidate;setToolsExpanded(false);hideTabOverview();address.setShowSoftInputOnFocus(false);chromeCollapsed=false;
        safeLeft=safeTop=safeRight=safeBottom=keyboardBottom=animatedKeyboardBottom=0;
        lastImmersive=null;candidate.start();
        if(vr!=null)updateSystemBars();
    }
    /** Scroll the active target directly; never re-enter shell touch dispatch for a browser page. */
    private boolean scrollVrPanel(int direction){
        if(vr==null||direction==0)return false;
        if(toolPage!=null){
            if(bookmarkList!=null)scrollProtectionList(bookmarkList,direction);
            else {View target=findVrScrollView(toolContent);if(target instanceof ScrollView){ScrollView scroll=(ScrollView)target;scroll.smoothScrollBy(0,VrScrollPolicy.step(direction,scroll.getHeight()));}}
            return true;
        }
        if(toolsExpanded&&floatingTools!=null){
            View target=findVrScrollView(floatingTools);
            if(target instanceof ScrollView){ScrollView scroll=(ScrollView)target;scroll.smoothScrollBy(0,VrScrollPolicy.step(direction,scroll.getHeight()));}
            return true;
        }
        if(overviewVisible()&&tabGrid!=null&&tabGrid.getParent() instanceof ScrollView){
            ScrollView scroll=(ScrollView)tabGrid.getParent();scroll.smoothScrollBy(0,VrScrollPolicy.step(direction,scroll.getHeight()));return true;
        }
        if(protectionOpen){
            if(grantedOpen){
                scrollProtectionList(grantedList,direction);
            }else if(protectionHome!=null){
                if(direction<0&&protectionHome.getScrollY()>0)
                    protectionHome.smoothScrollBy(0,VrScrollPolicy.step(direction,protectionHome.getHeight()));
                else if(!scrollProtectionList(protectionList,direction))
                    protectionHome.smoothScrollBy(0,VrScrollPolicy.step(direction,protectionHome.getHeight()));
            }
            return true;
        }
        if(downloadsVisible()&&downloadsList!=null){
            // Scroll the AbsListView itself, not a synthetic drag over a potentially disabled row.
            int step=VrScrollPolicy.step(direction,downloadsList.getHeight());
            if(step!=0&&downloadsList.getChildCount()>0&&downloadsList.canScrollVertically(direction))downloadsList.scrollListBy(step);
            return true;
        }
        if(libraryOpen&&"media".equals(libraryMode)&&results!=null&&results.getParent() instanceof ScrollView){
            ScrollView scroll=(ScrollView)results.getParent();scroll.smoothScrollBy(0,VrScrollPolicy.step(direction,scroll.getHeight()));return true;
        }
        if(browsing()){
            if(activeTab!=null&&web!=null&&!immersive()&&web.isShown())scrollVrWeb(activeTab,direction);
            return true;
        }
        // Other app panels have no scrollable content.
        return true;
    }
    private boolean scrollProtectionList(ListView list,int direction){
        if(list==null||!list.isShown()||list.getChildCount()==0||!list.canScrollVertically(direction))return false;
        android.graphics.Rect visible=new android.graphics.Rect();
        if(!list.getGlobalVisibleRect(visible)||visible.height()<dp(35))return false;
        int step=VrScrollPolicy.step(direction,list.getHeight());
        if(step==0)return false;
        list.scrollListBy(step);return true;
    }
    private long vrWebScrollSerial;
    private ValueAnimator vrWebScrollAnimator;
    private boolean vrScrollCurrent(VrSession session,BrowserTab tab,int generation,long serial){
        return !closed&&!paused&&vr==session&&session.isReady()&&browsing()&&!overviewVisible()
            &&!toolsExpanded&&!notchOpen()&&!immersive()&&activeTab==tab&&!tab.closed&&tab.generation==generation
            &&serial==vrWebScrollSerial&&tab.view.isShown();
    }
    private void cancelVrWebScroll(){
        ++vrWebScrollSerial;
        if(vrWebScrollAnimator!=null){
            ValueAnimator previous=vrWebScrollAnimator;vrWebScrollAnimator=null;previous.cancel();
        }
    }
    private void scrollVrWeb(BrowserTab tab,int direction){
        cancelVrWebScroll();
        final VrSession session=vr;
        final int generation=tab.generation;
        final long serial=vrWebScrollSerial;
        final WebView view=tab.view;
        final int step=VrScrollPolicy.step(direction,view.getHeight());
        if(step==0||!vrScrollCurrent(session,tab,generation,serial))return;
        final int before=view.getScrollY();
        final Runnable fallback=()->{
            if(vrScrollCurrent(session,tab,generation,serial))
                view.evaluateJavascript(VrScrollPolicy.webFallback(direction),null);
        };
        if(!view.canScrollVertically(Integer.signum(direction))){fallback.run();return;}
        // A reparented WebView can report its scroll offset a little later.
        // Don't issue a second step unless the first really did not move.
        final Runnable fallbackIfUnmoved=()->handler.postDelayed(()->{
            if(vrScrollCurrent(session,tab,generation,serial)&&view.getScrollY()==before)fallback.run();
        },100);
        if(!ValueAnimator.areAnimatorsEnabled()){
            view.scrollBy(0,step);
            if(view.getScrollY()==before)fallbackIfUnmoved.run();
            return;
        }
        // pageUp/pageDown move almost an entire viewport. Animate only one fifth,
        // with no fling, and fall back to the same small DOM step for nested scrollers.
        ValueAnimator animator=ValueAnimator.ofInt(0,step);vrWebScrollAnimator=animator;
        animator.setDuration(VrScrollPolicy.ANIMATION_MS);
        animator.setInterpolator(new android.view.animation.DecelerateInterpolator());
        final int[] applied={0};
        animator.addUpdateListener(a->{
            if(!vrScrollCurrent(session,tab,generation,serial)){a.cancel();return;}
            int offset=(Integer)a.getAnimatedValue(),delta=offset-applied[0];applied[0]=offset;
            if(delta!=0&&view.canScrollVertically(Integer.signum(delta)))view.scrollBy(0,delta);
        });
        animator.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator animation){
                if(vrWebScrollAnimator==animation)vrWebScrollAnimator=null;
                if(vrScrollCurrent(session,tab,generation,serial)&&view.getScrollY()==before)fallbackIfUnmoved.run();
            }
        });
        animator.start();
    }
    private static View findVrScrollView(View v){
        if(v==null||v.getVisibility()!=View.VISIBLE)return null;
        if(v instanceof ScrollView)return v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View target=findVrScrollView(g.getChildAt(i));if(target!=null)return target;}}
        return null;
    }
    private void stopVr(boolean restore){
        VrSession session=vr;if(session==null)return;
        cancelVrWebScroll();rememberVideoPosition();vr=null;session.stop();address.setShowSoftInputOnFocus(true);
        safeLeft=safeTop=safeRight=safeBottom=keyboardBottom=animatedKeyboardBottom=0;lastImmersive=null;
        if(restore&&!closed){setContentView(appRoot);applyEdgeLayout();appRoot.requestApplyInsets();updateSystemBars();appRoot.requestFocus();restoreVideoPosition();updatePlayerControls();}
    }
    private void nativeDialogMode(){if(vr!=null&&!vr.canShowNativeDialogs())require2d();}
    private void require2d(){
        if(vr!=null){stopVr(true);toast("Dieser Dialog wird in der regulären 2D-Oberfläche angezeigt.");}
    }
    private void showAddressKeyboard(){
        if(vr!=null){vr.showKeyboard(true);return;}
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(address,InputMethodManager.SHOW_IMPLICIT);
    }
    private void typeInVr(String key){
        if(vr==null||!vr.isReady())return;
        if(!browsing()||notchOpen()){show("browser");address.requestFocus();}
        if(address.hasFocus()||web==null||!web.hasFocus()){
            if(!address.hasFocus())address.requestFocus();
            if("ENTER".equals(key)){navigate();return;}
            android.text.Editable edit=address.getText();
            int a=Math.max(0,address.getSelectionStart()),b=Math.max(0,address.getSelectionEnd());
            int lo=Math.min(a,b),hi=Math.max(a,b);
            if("BACKSPACE".equals(key)){if(lo==hi&&lo>0)lo--;edit.delete(lo,hi);}
            else edit.replace(lo,hi,key);
            return;
        }
        // Best-effort text entry through the current WebView's normal InputConnection. Never
        // inject JavaScript into arbitrary fields or bypass site navigation protections.
        try{
            android.view.inputmethod.InputConnection ic=web.onCreateInputConnection(new android.view.inputmethod.EditorInfo());
            if("ENTER".equals(key)){
                if(ic==null||!ic.performEditorAction(android.view.inputmethod.EditorInfo.IME_ACTION_GO)){
                    web.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,android.view.KeyEvent.KEYCODE_ENTER));
                    web.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP,android.view.KeyEvent.KEYCODE_ENTER));
                }
                if(vr!=null)vr.showKeyboard(false);
            }else if("BACKSPACE".equals(key)){
                if(ic==null||!ic.deleteSurroundingText(1,0)){
                    web.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN,android.view.KeyEvent.KEYCODE_DEL));
                    web.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP,android.view.KeyEvent.KEYCODE_DEL));
                }
            }else if(ic==null||!ic.commitText(key,1)){
                android.view.KeyEvent[] events=android.view.KeyCharacterMap.load(android.view.KeyCharacterMap.VIRTUAL_KEYBOARD).getEvents(key.toCharArray());
                if(events!=null)for(android.view.KeyEvent e:events)web.dispatchKeyEvent(e);
            }
        }catch(RuntimeException ignored){toast("Textfeld unterstützt diese Eingabe nicht.");}
    }
    private TvRemotePointer tvPointer;
    private boolean tvPointerEnabled(){
        if(paused||closed||vr!=null||!hasWindowFocus()||keyboardBottom>safeBottom)return false;
        if(Build.VERSION.SDK_INT>=30&&appRoot!=null){android.view.WindowInsets insets=appRoot.getRootWindowInsets();if(insets!=null&&insets.isVisible(android.view.WindowInsets.Type.ime()))return false;}
        return true;
    }
    @Override public boolean dispatchKeyEvent(android.view.KeyEvent event){
        if(vr!=null&&vr.handleKey(event))return true;
        if(tvPointer!=null&&tvPointer.handle(event))return true;
        return super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        if(tvPointer!=null&&!tvPointer.isDispatching()&&event.getActionMasked()==MotionEvent.ACTION_DOWN)tvPointer.suspend();
        return super.dispatchTouchEvent(event);
    }
    private void tvScroll(int dx,int dy,float ticks,float x,float y){
        View target=null;
        if(customView!=null)target=customView;
        else if(toolPage!=null)target=bookmarkList!=null&&bookmarkList.isShown()?bookmarkList:findVrScrollView(toolContent);
        else if(toolsExpanded)target=findVrScrollView(floatingTools);
        else if(overviewVisible()&&tabGrid!=null&&tabGrid.getParent() instanceof ScrollView)target=(View)tabGrid.getParent();
        else if(protectionOpen){
            if(grantedOpen)target=grantedList;
            else if(protectionList!=null&&protectionList.isShown()&&protectionList.canScrollVertically(dy))target=protectionList;
            else target=protectionHome;
        }else if(downloadsVisible())target=downloadsList;
        else if(libraryOpen&&results!=null&&results.getParent() instanceof ScrollView)target=(View)results.getParent();
        else if(browsing()&&web!=null&&web.isShown())target=web;
        if(target==null||!target.isShown())return;
        int[] rootPosition=new int[2],targetPosition=new int[2];appRoot.getLocationOnScreen(rootPosition);target.getLocationOnScreen(targetPosition);
        float tx=Math.max(0,Math.min(target.getWidth()-1,x+rootPosition[0]-targetPosition[0]));
        float ty=Math.max(0,Math.min(target.getHeight()-1,y+rootPosition[1]-targetPosition[1]));
        MotionEvent wheel=TvRemotePointer.mouseEvent(android.os.SystemClock.uptimeMillis(),MotionEvent.ACTION_SCROLL,tx,ty,dx*ticks,-dy*ticks);
        boolean handled;try{handled=target.dispatchGenericMotionEvent(wheel);}finally{wheel.recycle();}
        if(!handled){int step=Math.max(1,Math.round(dp(28)*ticks));
            if(target instanceof AbsListView){if(dy!=0)((AbsListView)target).scrollListBy(dy*step);}
            else if((dy!=0&&target.canScrollVertically(dy))||(dx!=0&&target.canScrollHorizontally(dx)))target.scrollBy(dx*step,dy*step);
        }
    }
    private int safeLeft,safeTop,safeRight,safeBottom,keyboardBottom,cutoutSafeTop;
    private int animatedKeyboardBottom;
    private Object imeChromeAnimation;
    private android.graphics.Rect topCameraCutout;
    private View statusCameraGap;
    private int statusVisualBottomInset,statusBandHeight;
    private BrowserStatusOverlay browserStatus;
    private StatusGradientView statusGradient;
    private final BrowserChromeMotion chromeMotion=new BrowserChromeMotion();
    private Button collapsedChrome;
    private boolean chromeCollapsed;
    private Boolean lastImmersive;
    private boolean nativeStatusVisible;
    private Object nativeStatusAnimation;
    private final Runnable hideNativeStatus=()->{
        if(this.closed||this.paused||vr!=null||immersive()||!hasWindowFocus()||!nativeStatusVisible)return;
        if(Build.VERSION.SDK_INT>=30){
            android.view.WindowInsetsController controller=getWindow().getInsetsController();
            if(controller!=null)controller.hide(android.view.WindowInsets.Type.statusBars());
        }else{
            lastImmersive=null;updateSystemBars();
        }
    };
    private GlassDrawable menuLowerGlass;
    private LinearLayout menuLower;
    private Button vrMode,desktopModeButton,toolDismiss;
    private LinearLayout toolBubble,toolContent;
    private TextView toolTitle;
    private View toolScrim;
    private GlassDrawable toolGlass;
    private String toolPage;
    private android.graphics.PointF toolOrigin;
    private ListView bookmarkList;
    private VrSetupPanel vrSetupPanel;
    private int scrollDelta;
    private void initEdgeToEdge(){
        android.view.Window window=getWindow();
        window.setStatusBarColor(Color.TRANSPARENT);
        window.setNavigationBarColor(Color.TRANSPARENT);
        if(Build.VERSION.SDK_INT>=28){
            WindowManager.LayoutParams attrs=window.getAttributes();
            attrs.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            window.setAttributes(attrs);
            window.setNavigationBarDividerColor(Color.TRANSPARENT);
        }
        if(Build.VERSION.SDK_INT>=29){window.setStatusBarContrastEnforced(false);window.setNavigationBarContrastEnforced(false);}
        if(Build.VERSION.SDK_INT>=30)window.setDecorFitsSystemWindows(false);
        else window.getDecorView().setSystemUiVisibility(layoutFlags());
    }
    private int layoutFlags(){
        return View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
    }
    private boolean immersive(){return playerFullscreen||customView!=null;}
    private boolean browsing(){return "browser".equals(selectedTab);}
    private int pageBackground(){return activeTab!=null&&activeTab.pageBackground!=0?activeTab.pageBackground:(pageDark?0xff202124:Color.WHITE);}
    private void updateSystemBars(){
        boolean full=immersive()||vr!=null;
        boolean light=!full&&(browsing()&&!overviewVisible()?LiquidPalette.isLight(pageBackground()):!dark);
        if(Build.VERSION.SDK_INT>=30){
            android.view.WindowInsetsController c=getWindow().getInsetsController();
            if(c!=null){
                int mask=android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                c.setSystemBarsAppearance(light?mask:0,mask);
                // In 2D use an observable system reveal instead of transient bars, whose
                // visibility is deliberately not reported in normal window insets.
                c.setSystemBarsBehavior(full?android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    :android.view.WindowInsetsController.BEHAVIOR_SHOW_BARS_BY_SWIPE);
                if(lastImmersive==null||lastImmersive!=full){
                    handler.removeCallbacks(hideNativeStatus);
                    // Own the top status area, while leaving Android's bottom navigation intact.
                    c.hide(android.view.WindowInsets.Type.statusBars());
                    if(full)c.hide(android.view.WindowInsets.Type.navigationBars());
                    else c.show(android.view.WindowInsets.Type.navigationBars());
                    lastImmersive=full;
                }
            }
        }else{
            // Non-sticky immersive on old Android reports genuine status-bar reveals.
            boolean change=lastImmersive==null||lastImmersive!=full;
            int current=getWindow().getDecorView().getSystemUiVisibility();
            int flags=layoutFlags()|(full?View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY:View.SYSTEM_UI_FLAG_IMMERSIVE);
            if(change||full||(current&View.SYSTEM_UI_FLAG_FULLSCREEN)!=0)flags|=View.SYSTEM_UI_FLAG_FULLSCREEN;
            if(full)flags|=View.SYSTEM_UI_FLAG_HIDE_NAVIGATION;
            else if(light)flags|=View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR|View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if(change)handler.removeCallbacks(hideNativeStatus);
            lastImmersive=full;getWindow().getDecorView().setSystemUiVisibility(flags);
        }
    }
    private void nativeStatusChanged(boolean visible){
        if(closed||nativeStatusVisible==visible)return;
        nativeStatusVisible=visible;
        handler.removeCallbacks(hideNativeStatus);
        // Keep the native bar long enough for a second swipe into notifications.
        // Do not dismiss anything while the notification shade or a dialog has focus.
        if(visible&&vr==null&&!immersive()&&!paused&&hasWindowFocus())handler.postDelayed(hideNativeStatus,2600);
        applyStatusVisibility();
    }
    private void installInsets(){
        if(Build.VERSION.SDK_INT>=30){
            appRoot.setWindowInsetsAnimationCallback(new android.view.WindowInsetsAnimation.Callback(
                    android.view.WindowInsetsAnimation.Callback.DISPATCH_MODE_CONTINUE_ON_SUBTREE){
                @Override public void onPrepare(android.view.WindowInsetsAnimation animation){
                    if((animation.getTypeMask()&android.view.WindowInsets.Type.ime())!=0)imeChromeAnimation=animation;
                    if((animation.getTypeMask()&android.view.WindowInsets.Type.statusBars())!=0){
                        nativeStatusAnimation=animation;applyStatusVisibility();
                    }
                }
                @Override public android.view.WindowInsets onProgress(android.view.WindowInsets insets,
                        java.util.List<android.view.WindowInsetsAnimation> running){
                    // On the way out, start bringing back the app bar near the end of the
                    // native transition, rather than showing two sets of icons at once.
                    for(android.view.WindowInsetsAnimation a:running)
                        if(a==nativeStatusAnimation&&!nativeStatusVisible&&a.getInterpolatedFraction()>=.82f){
                            nativeStatusAnimation=null;applyStatusVisibility();break;
                        }
                    if(imeChromeAnimation!=null){
                        animatedKeyboardBottom=insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
                        updateToolbarPlacement();
                    }
                    return insets;
                }
                @Override public void onEnd(android.view.WindowInsetsAnimation animation){
                    if(imeChromeAnimation==animation){
                        imeChromeAnimation=null;animatedKeyboardBottom=keyboardBottom;updateToolbarPlacement();
                    }
                    if(nativeStatusAnimation==animation){nativeStatusAnimation=null;applyStatusVisibility();}
                }
            });
        }
        if(Build.VERSION.SDK_INT<30)getWindow().getDecorView().setOnSystemUiVisibilityChangeListener(
            flags->nativeStatusChanged((flags&View.SYSTEM_UI_FLAG_FULLSCREEN)==0));

        appRoot.setOnApplyWindowInsetsListener((v,insets)->{
            if(vr!=null){safeLeft=safeTop=safeRight=safeBottom=keyboardBottom=animatedKeyboardBottom=0;applyEdgeLayout();return insets;}
            if(Build.VERSION.SDK_INT>=30){
                nativeStatusChanged(insets.isVisible(android.view.WindowInsets.Type.statusBars()));
                android.graphics.Insets safe=insets.getInsetsIgnoringVisibility(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout());
                safeLeft=safe.left;safeTop=safe.top;safeRight=safe.right;safeBottom=safe.bottom;
                keyboardBottom=insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
            }else{
                safeLeft=insets.getStableInsetLeft();safeTop=insets.getStableInsetTop();safeRight=insets.getStableInsetRight();safeBottom=insets.getStableInsetBottom();
                if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){
                    android.view.DisplayCutout cut=insets.getDisplayCutout();
                    safeLeft=Math.max(safeLeft,cut.getSafeInsetLeft());safeTop=Math.max(safeTop,cut.getSafeInsetTop());
                    safeRight=Math.max(safeRight,cut.getSafeInsetRight());safeBottom=Math.max(safeBottom,cut.getSafeInsetBottom());
                }
                keyboardBottom=insets.getSystemWindowInsetBottom()>safeBottom+dp(80)?insets.getSystemWindowInsetBottom():0;
            }
            topCameraCutout=null;cutoutSafeTop=0;
            if(Build.VERSION.SDK_INT>=28&&insets.getDisplayCutout()!=null){
                cutoutSafeTop=insets.getDisplayCutout().getSafeInsetTop();
                for(android.graphics.Rect bounds:insets.getDisplayCutout().getBoundingRects()){
                    if(bounds.top>=0&&bounds.top<safeTop&&bounds.bottom<=safeTop+dp(4)&&bounds.width()>0){
                        topCameraCutout=new android.graphics.Rect(bounds);break;
                    }
                }
            }
            if(imeChromeAnimation==null)animatedKeyboardBottom=keyboardBottom;
            if(keyboardBottom>safeBottom){
                if(address!=null&&address.hasFocus())chromeCollapsed=false;
                clearGlassBackdrops();
            }
            applyEdgeLayout();
            return insets;
        });
        appRoot.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol||b-t!=ob-ot)layoutStatusIsland();
        });
        appRoot.requestApplyInsets();
    }
    private void margins(View v,int l,int t,int r,int b){
        if(v==null)return;FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)v.getLayoutParams();
        if(lp.leftMargin!=l||lp.topMargin!=t||lp.rightMargin!=r||lp.bottomMargin!=b){
            lp.setMargins(l,t,r,b);v.setLayoutParams(lp);
        }
    }
    private void updateToolbarPlacement(){
        if(topToolbar==null)return;
        final boolean browser=browsing(),full=immersive();
        boolean editing=browser&&address!=null&&address.hasFocus();
        int bottom=BrowserChromePolicy.toolbarBottom(safeBottom,animatedKeyboardBottom,editing);
        margins(topToolbar,safeLeft+dp(8),0,safeRight+dp(8),bottom+dp(8));
        margins(collapsedChrome,safeLeft+dp(8),0,safeRight+dp(8),safeBottom+dp(8));
        // A website's IME covers the browser controls rather than lifting them.
        // Explicitly hide when covered as a fallback for legacy adjustResize layouts.
        boolean covered=browser&&BrowserChromePolicy.toolbarCovered(safeBottom,Math.max(keyboardBottom,animatedKeyboardBottom),editing);
        boolean animate=animateChrome()&&!(covered&&Build.VERSION.SDK_INT<30);
        chromeMotion.visible(topToolbar,!covered&&!full&&!overviewVisible()&&!(browser&&chromeCollapsed),dp(9),animate);
        chromeMotion.visible(collapsedChrome,!covered&&!full&&!overviewVisible()&&browser&&chromeCollapsed,dp(6),animate);
    }
    private void applyEdgeLayout(){
        if(content==null||topToolbar==null)return;
        updateToolbarPlacement();
        if(browserPanel!=null)browserPanel.setBackgroundColor(pageBackground());
        if(floatingStatus!=null)layoutStatusIsland();
        applyStatusVisibility();
        requestGlassRefresh();
    }
    private boolean animateChrome(){
        return vr==null&&!immersive()&&!paused&&appRoot!=null&&appRoot.isLaidOut();
    }
    private boolean hideStatusForVideo(){
        return BrowserChromePolicy.hideStatusForVideo(immersive(),
            "player".equals(selectedTab)&&playerReady&&video!=null&&video.isPlaying());
    }
    private boolean inlineVideoPlaying(){
        if(browsing()&&activeTab!=null){
            for(Item item:activeTab.items.values())if(item.playing)return true;
        }
        return false;
    }
    private void applyStatusVisibility(){
        boolean statusHidden=hideStatusForVideo(),animate=animateChrome()&&!statusHidden;
        if(immersive()&&notchOpen())closeNotchPopup();
        if(immersive()&&toolsExpanded)setToolsExpanded(false);
        // Cross-fade only the app's icons; keep the background and content geometry stable.
        boolean nativeOverlay=nativeStatusVisible||nativeStatusAnimation!=null;
        boolean showCustom=BrowserChromePolicy.customStatusVisible(vr!=null,statusHidden,nativeOverlay);
        chromeMotion.visible(browserStatus,showCustom,0,animate);
        chromeMotion.visible(statusGradient,BrowserChromePolicy.showStatusGradient(vr!=null,statusHidden,browsing(),overviewVisible()),0,animate);
        boolean showCounters=BrowserChromePolicy.showCounters(statusHidden,browsing(),overviewVisible(),chromeCollapsed,inlineVideoPlaying())
            &&(vr!=null||!nativeOverlay);
        chromeMotion.visible(floatingStatus,showCounters,0,animate);
        if(blockedLabel!=null){blockedLabel.setClickable(showCounters);blockedLabel.setLongClickable(showCounters);}
        if(mediaCounter!=null)mediaCounter.setClickable(showCounters);
        applyStatusInsets(statusHidden);
    }
    private void applyStatusInsets(boolean statusHidden){
        // A real reserved area: the WebView is laid out below the status shortcuts,
        // and the browser panel's opaque page color fills the strip without a seam.
        boolean full=immersive();
        int top=BrowserChromePolicy.reservedTop(vr!=null,full,statusHidden,
            statusHidden||topCameraCutout==null?safeTop:cutoutSafeTop,statusBandHeight);
        int bottom=Math.max(safeBottom,keyboardBottom);
        if(browserPanel!=null)browserPanel.setPadding(safeLeft,top,safeRight,keyboardBottom);
        if(notchBubble!=null)layoutNotchBubble(top,bottom);
        if(playerPanel!=null)margins(playerPanel,full?0:safeLeft,top,full?0:safeRight,full?0:bottom+dp(66));
        if(floatingTools!=null){layoutToolsMenu(top,bottom);layoutToolPopup(top,bottom);}
        if(statusGradient!=null){
            int fade=dp(18);
            statusGradient.configure(pageBackground(),top,fade);
            FrameLayout.LayoutParams gp=(FrameLayout.LayoutParams)statusGradient.getLayoutParams();
            int gradientHeight=top+fade;
            if(gp.height!=gradientHeight){gp.height=gradientHeight;statusGradient.setLayoutParams(gp);}
        }
        if(tabOverview!=null)tabOverview.setPadding(safeLeft+dp(14),top+dp(10),safeRight+dp(14),bottom+dp(12));
    }
    private void collapseChrome(boolean collapse){
        if(chromeCollapsed==collapse)return;chromeCollapsed=collapse;scrollDelta=0;applyEdgeLayout();
    }
    private void onPageScroll(BrowserTab tab,int y,int oldY){
        if(tab!=activeTab||!browsing()||overviewVisible()||immersive())return;
        int dy=y-oldY;
        if(dy!=0){clearGlassBackdrops();requestGlassRefresh();}
        if(toolsExpanded||notchOpen()||address.hasFocus()||keyboardBottom>safeBottom)return;
        // Reversible compact mode makes the page area under the floating bar reachable.
        if(y<=dp(8)){scrollDelta=0;collapseChrome(false);return;}
        if(dy==0)return;
        if(Integer.signum(dy)!=Integer.signum(scrollDelta))scrollDelta=0;
        scrollDelta+=dy;
        if(scrollDelta>dp(26))collapseChrome(true);
        else if(scrollDelta<-dp(24))collapseChrome(false);
    }
    private GlassDrawable chromeGlass, historyGlass, actionsGlass;
    private LinearLayout historyTile, addressTile, actionsTile;
    private LinearLayout playerDock,mediaLibrary;
    private FrameLayout notchBubble;
    private View notchSurface;
    private FrameLayout protectionPage;
    private Button notchDismiss,grantedButton;
    private ListView protectionList,grantedList;
    private ScrollView protectionHome;
    private LinearLayout protectionBody,protectionSettings,grantedOverlay;
    private ProtectionFoldCard blockedCard,siteCard;
    private LinearLayout blockedHeader,blockedDetails,siteHeader,siteDetails;
    private Button blockedDisclosure,siteDisclosure,activateSiteButton;
    private FrameLayout blockedFooterAction,siteFooterAction;
    private Api31ViewBlur blockedFocusBlur,siteFocusBlur,protectionSurfaceBlur,protectionSettingsBlur,protectionDismissBlur;
    private float blockedFocusDim,siteFocusDim;
    private boolean protectionFocusBlurUnavailable;
    private BaseAdapter siteAdapter;
    private boolean siteLogExpanded=BrowserChromePolicy.INITIAL_PROTECTION_DISCLOSURE==1;
    private boolean blockedLogExpanded=BrowserChromePolicy.INITIAL_PROTECTION_DISCLOSURE==0;
    private ValueAnimator blockedFoldAnimator;
    private View grantedScrim;
    private BaseAdapter grantedAdapter;
    private boolean grantedOpen,grantedBlurUnavailable;
    private ValueAnimator grantedAnimator;
    private float grantedProgress;
    private android.graphics.PointF grantedOrigin;
    private Api31ViewBlur grantedBlur;
    private FrameLayout libraryPages;
    private View notchScrim;
    private FocusSegment librarySelector;
    private final ArrayList<Button> libraryButtons=new ArrayList<>();
    private GlassDrawable notchGlass;
    private boolean libraryOpen,protectionOpen,notchLeft,returnToLibrary;
    private String libraryMode="media";
    private android.graphics.PointF notchOrigin;
    private ValueAnimator overlayOpacityAnimator;
    private float chromeDim,notchDim,chromeTarget=-1,notchTarget=-1;
    private Api31ViewBlur webBlur;
    private boolean webBlurUnavailable;
    private LinearLayout floatingStatus;
    private void initPalette(){
        pageDark=(getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
            ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
        // Native system appearance, with restrained neutral glass instead of an ice-blue theme.
        dark=pageDark;
        BG=dark?0xff141416:0xfff4f4f6;
        CARD=dark?0xff242427:0xffe9e9ec;
        TEXT=dark?0xfff5f5f7:0xff19191c;
        MUTED=dark?0xffb6b6bc:0xff626268;
        BORDER=dark?0xff414146:0xffc9c9ce;
        ACCENT=dark?0xff91bfff:0xff175cac;
        ON_ACCENT=dark?0xff142033:Color.WHITE;
        WARN_TEXT=dark?0xffffce94:0xff744100;
    }
    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final int MAX_TABS = TabSession.MAX_TABS, MAX_PROBES = 3;
    private final ArrayList<BrowserTab> tabs = new ArrayList<>();
    private final HashSet<WebView> popupProbes = new HashSet<>();
    private BrowserTab activeTab;
    private String savedTabSession="";
    private final Bookmarks bookmarks=new Bookmarks();
    private final SiteExceptions exceptions=new SiteExceptions();
    private final WebsiteProtection websiteProtection=new WebsiteProtection();
    private static final NetworkBlocker NETWORK=BlocklistUpdater.POLICY;
    private Button blocklistUpdateButton;
    private TextView blocklistStatus;
    private AlertDialog blocklistDialog;
    private Switch networkSwitch;
    private TextView navigationLogTitle;
    private Button bookmarkButton;
    private final class BrowserTab {
        WebView view;
        final NavigationGuard guard = new NavigationGuard();
        final BlockedLog log = new BlockedLog();
        final LinkedHashMap<String, Item> items = new LinkedHashMap<>();
        String page = "", title = "";
        boolean recovering, closed, restorePending;
        boolean overlayProtection = true;
        boolean desktopMode;
        String mobileUserAgent;
        int hiddenOverlays, overlayRequest;
        BrowserTab popupSource;
        BlockedLog.Entry popupEntry;
        String lastReportedUrl="";
        volatile int generation;
        android.graphics.Bitmap preview;
        int themeHint,pageBackground;
    }
    private FrameLayout appRoot, content, fullscreen, webContainer;
    private LinearLayout floatingTools, tabOverview, tabGrid;
    private TextView tabOverviewCount;
    private FrameLayout tabHeader;
    private LinearLayout tabHeaderLabels;
    private View tabGridGap;
    private ProgressBar reloadIndicator;
    private BrowserTab slideOrigin, slideTarget;
    private ValueAnimator tabSlideAnimator;
    private float slideDx;
    private Switch protectionSwitch, internalSwitch, overlaySwitch;
    private boolean bindingProtection;
    private LinearLayout browserPanel, mediaPanel, playerPanel, downloadsPanel, results, toolsPanel;
    private EditText address;
    private TextView mediaSummary, playerTitle, playerStatus;
    private Button back, forward, tabCountButton, blockedLabel, mediaCounter, foldButton;
    private String overlayScript = "";
    private boolean toolsExpanded = false;
    private TextView downloadsSummary;
    private ListView downloadsList;
    private final ArrayList<DownloadRow> downloadRows=new ArrayList<>();
    private BaseAdapter downloadAdapter;
    private final ExecutorService downloadReader=Executors.newSingleThreadExecutor();
    private final ExecutorService thumbnailReader=Executors.newSingleThreadExecutor();
    private final android.util.LruCache<Long,android.graphics.Bitmap> thumbnails=new android.util.LruCache<>(24);
    private final android.util.LruCache<Long,Boolean> missingThumbnails=new android.util.LruCache<>(48);
    private final HashSet<Long> pendingThumbnails=new HashSet<>();
    private final Runnable refreshThumbnailRows=()->{
        refreshThumbnailList();
    };

    private boolean queryingDownloads;
    private final Runnable downloadPoll=new Runnable(){
        @Override public void run(){
            if(closed||paused||!downloadsVisible())return;
            refreshDownloads();
            handler.postDelayed(this,1000);
        }
    };
    private static final class DownloadRow {
        final long id,done,total,modified;
        final int status,reason;
        final String name,mime;
        DownloadRow(long id,String name,String mime,int status,int reason,long done,long total,long modified){
            this.id=id;this.name=name;this.mime=mime;this.status=status;this.reason=reason;this.done=done;this.total=total;this.modified=modified;
        }
        boolean complete(){return status==DownloadManager.STATUS_SUCCESSFUL;}
        boolean active(){return status==DownloadManager.STATUS_PENDING||status==DownloadManager.STATUS_RUNNING||status==DownloadManager.STATUS_PAUSED;}
        boolean same(DownloadRow other){
            return id==other.id&&status==other.status&&reason==other.reason&&done==other.done&&total==other.total&&modified==other.modified
                &&java.util.Objects.equals(name,other.name)&&java.util.Objects.equals(mime,other.mime);
        }
    }
    private AlertDialog downloadDialog;
    private AlertDialog webContextDialog;
    private int webContextSerial;
    private DownloadSpec pendingDownload;
    private static final int STORAGE_PERMISSION_REQUEST=73, LOCAL_VIDEO_REQUEST=74;
    private static final class DownloadSpec {
        final String url,name,mime;
        final long size;
        DownloadSpec(String url,String name,String mime,long size){this.url=url;this.name=name;this.mime=mime;this.size=size;}
    }
    private BaseAdapter logAdapter;
    private BrowserTab loggedTab;
    private WebView web;
    private LocalVideoView video;
    private LinearLayout playerHeading,playerActions,playerFooter;
    private boolean compactPlayer,compactPlayerDock;
    private Button playerStop;
    private Button playerPlay,playerFullscreenButton,localPickerButton;
    private SeekBar playerSeek;
    private TextView playerElapsed,playerDuration;
    private boolean playerReady,seekingPlayer,playerFullscreen;
    private View topToolbar;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private String selectedTab = "browser";
    private long localPlayerDownloadId=-1;
    private Button externalPlayerButton;
    private boolean paused, closed;
    private final Runnable poll = new Runnable() {
        public void run() {
            if (closed) return;
            if (!paused && activeTab != null && !activeTab.page.isEmpty()) scan();
            if(!paused&&(protectionOpen||blocklistDialog!=null))refreshNetworkControls();
            handler.postDelayed(this, 1700);
        }
    };
    private static final class Item {
        final String url;
        MediaClassifier.Kind kind;
        String source;
        boolean playing;
        Item(String url, MediaClassifier.Kind kind, String source, boolean playing) {
            this.url = url; this.kind = kind; this.source = source; this.playing = playing;
        }
    }
    private final String detector =
        "(function(){const out=[],seen=new Set();function visit(d,depth){" +
        "if(depth>3)return;function add(raw,tag,playing){try{if(!raw)return;" +
        "const u=new URL(raw,d.baseURI).href;const k=tag+'|'+u;if(seen.has(k))return;seen.add(k);" +
        "out.push({url:u,tag:tag,playing:!!playing});}catch(e){}}" +
        "for(const v of d.querySelectorAll('video')){const playing=!v.paused&&!v.ended&&v.readyState>=2;" +
        "add(v.currentSrc||v.src,'video',playing);for(const s of v.querySelectorAll('source[src]'))add(s.src,'video',false);}" +
        "for(const a of d.querySelectorAll('a[href]')){try{if(/\\.(mp4|webm|mov|m4v|ogv|3gp|mkv|m3u8|mpd)$/i.test(new URL(a.href).pathname))add(a.href,'link',false);}catch(e){}}" +
        "for(const f of d.querySelectorAll('iframe[src]')){add(f.src,'iframe',false);try{if(f.contentDocument)visit(f.contentDocument,depth+1);}catch(e){}}" +
        "}visit(document,0);return JSON.stringify(out.slice(0,300));})()";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        initPalette();
        loadBookmarks();loadExceptions();loadWebsiteProtection();loadNetworkSettings();installNetworkWorkerFilter();
        try (java.io.InputStream input = getAssets().open("overlay_blocker.js");
             java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096]; int n;
            while ((n = input.read(buffer)) != -1) data.write(buffer,0,n);
            overlayScript = data.toString("UTF-8");
        } catch (java.io.IOException e) { android.util.Log.e("Downloader","Overlay-Script fehlt",e); }
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        initEdgeToEdge();
        appRoot = new FrameLayout(this);
        appRoot.setBackground(panelBackground());appRoot.setFocusableInTouchMode(true);
        setContentView(appRoot);
        fullscreen=new FrameLayout(this);fullscreen.setBackgroundColor(Color.BLACK);fullscreen.setElevation(dp(32));
        fullscreen.setVisibility(View.GONE);

        SwipeToolbar bar=new SwipeToolbar();
        // One gesture surface, three independent floating controls. The gaps stay transparent.
        bar.setGravity(Gravity.CENTER_VERTICAL);bar.setClipChildren(false);bar.setClipToPadding(false);
        bar.setPadding(0,dp(1),0,dp(1));bar.setElevation(dp(4));
        int chromeTint=LiquidPalette.materialTint(CARD,CARD,BG,dark,false);
        historyGlass=glass(chromeTint,28,true,false);
        chromeGlass=glass(chromeTint,28,true,false);
        actionsGlass=glass(chromeTint,28,true,false);
        historyTile=horizontal();historyTile.setGravity(Gravity.CENTER);historyTile.setBackground(historyGlass);
        addressTile=horizontal();addressTile.setGravity(Gravity.CENTER_VERTICAL);addressTile.setBackground(chromeGlass);
        actionsTile=horizontal();actionsTile.setGravity(Gravity.CENTER);actionsTile.setBackground(actionsGlass);
        LinearLayout.LayoutParams historyParams=new LinearLayout.LayoutParams(-2,-1);
        historyParams.rightMargin=dp(6);bar.addView(historyTile,historyParams);
        bar.addView(addressTile,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout.LayoutParams actionsParams=new LinearLayout.LayoutParams(-2,-1);
        actionsParams.leftMargin=dp(6);bar.addView(actionsTile,actionsParams);
        back=iconButton("back","Zurück",23);forward=iconButton("forward","Vorwärts",23);
        back.setOnClickListener(v->stepHistory(-1));forward.setOnClickListener(v->stepHistory(1));
        historyTile.addView(back,new LinearLayout.LayoutParams(dp(44),-1));
        historyTile.addView(forward,new LinearLayout.LayoutParams(dp(44),-1));
        address=new EditText(this);address.setTextColor(TEXT);address.setHintTextColor(MUTED);
        address.setTextSize(14);address.setSingleLine(true);address.setSelectAllOnFocus(true);
        address.setHint("https://…");address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
        address.setPadding(dp(12),0,dp(12),0);
        address.setBackground(shape(Color.TRANSPARENT,0,21));
        address.setContentDescription("HTTPS-Adresse");
        address.setOnFocusChangeListener((v,focused)->{address.setBackground(shape(focused?LiquidPalette.withAlpha(TEXT,dark?18:14):Color.TRANSPARENT,0,21));if(focused){collapseChrome(false);if(toolsExpanded)setToolsExpanded(false);closeNotchPopup();if(vr!=null&&vr.isReady())vr.showKeyboard(true);}updateToolbarPlacement();});
        LinearLayout.LayoutParams addrParams=new LinearLayout.LayoutParams(0,dp(40),1);
        addrParams.height=-1;addressTile.addView(address,addrParams);
        address.setOnEditorActionListener((t,a,e)->{
            if(a==android.view.inputmethod.EditorInfo.IME_ACTION_GO||a==android.view.inputmethod.EditorInfo.IME_ACTION_DONE||
                (e!=null&&e.getKeyCode()==android.view.KeyEvent.KEYCODE_ENTER&&e.getAction()==android.view.KeyEvent.ACTION_DOWN)){navigate();return true;}
            return false;
        });
        tabCountButton=iconButton("tabs","Tab-Übersicht",23);
        tabCountButton.setOnClickListener(v->showTabOverview(v));actionsTile.addView(tabCountButton,new LinearLayout.LayoutParams(dp(44),-1));
        // Playback has its own exit and VR controls, not a separate section navigator.
        playerDock=horizontal();playerDock.setGravity(Gravity.CENTER);
        Button playerClose=iconButton("close","Player schließen",23);
        playerClose.setBackground(glass(glassTint(168),24,true,false));
        playerClose.setOnClickListener(v->closePlayer());
        Button playerVr=iconButton("vr","VR-Modus",23);
        playerVr.setBackground(glass(glassTint(168),24,true,false));
        playerVr.setOnClickListener(v->toggleVr(v));
        playerDock.addView(playerClose,new LinearLayout.LayoutParams(dp(64),-1));
        LinearLayout.LayoutParams vrPill=new LinearLayout.LayoutParams(dp(64),-1);vrPill.leftMargin=dp(6);
        playerDock.addView(playerVr,vrPill);
        playerDock.setVisibility(View.GONE);bar.addView(playerDock,2,new LinearLayout.LayoutParams(0,-1,1));
        foldButton=iconButton("more","Werkzeuge ausklappen",22);
        foldButton.setOnClickListener(v->setToolsExpanded(!toolsExpanded));
        actionsTile.addView(foldButton,new LinearLayout.LayoutParams(dp(44),-1));
        topToolbar=bar;

        content=new FrameLayout(this);
        content.setClipChildren(true);appRoot.addView(content,new FrameLayout.LayoutParams(-1,-1));
        FrameLayout.LayoutParams chrome=new FrameLayout.LayoutParams(-1,dp(54),Gravity.BOTTOM);
        appRoot.addView(bar,chrome);
        collapsedChrome=iconButton("up","Browserleiste einblenden",20);
        collapsedChrome.setBackground(glass(glassTint(192),22,true,false));collapsedChrome.setElevation(dp(3));
        collapsedChrome.setOnClickListener(v->collapseChrome(false));
        appRoot.addView(collapsedChrome,new FrameLayout.LayoutParams(dp(54),dp(40),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        collapsedChrome.setVisibility(View.GONE);
        foldButton.setOnLongClickListener(v->{if(browsing()){setToolsExpanded(false);collapseChrome(true);return true;}return false;});
        buildBrowser();buildFloatingTools();buildNotchPopup();buildToolPopup();buildMedia();buildPlayer();buildDownloads();
        floatingStatus.bringToFront();floatingTools.bringToFront();
        buildTabOverview();
        browserStatus=new BrowserStatusOverlay(this);browserStatus.setElevation(dp(24));
        appRoot.addView(browserStatus,new FrameLayout.LayoutParams(-1,dp(48),Gravity.TOP));
        appRoot.addView(fullscreen,new FrameLayout.LayoutParams(-1,-1));
        appRoot.requestFocus();restoreTabs();installInsets();updateSystemBars();
        if(TvRemotePointer.isTelevision(this))tvPointer=new TvRemotePointer(this,appRoot,new TvRemotePointer.Host(){
            public boolean enabled(){return tvPointerEnabled();}
            public void scroll(int dx,int dy,float ticks,float x,float y){tvScroll(dx,dy,ticks,x,y);}
        });
        handler.postDelayed(poll,1000);
    }

    private final class IconOnlyButton extends Button {
        private UiIcon icon;
        private float iconRotation;
        void setIconRotation(float degrees){if(iconRotation!=degrees){iconRotation=degrees;invalidate();}}
        float iconRotation(){return iconRotation;}
        IconOnlyButton(){super(MainActivity.this);setAllCaps(false);setMinWidth(0);setMinimumWidth(0);setMinHeight(0);setMinimumHeight(0);}
        void putIcon(UiIcon value){icon=value;invalidate();}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            super.onDraw(canvas);if(icon==null)return;
            int size=icon.getIntrinsicWidth(),left=(getWidth()-size)/2,top=(getHeight()-size)/2;
            if(isSelected()&&!(getParent() instanceof FocusSegment)){
                android.graphics.Paint halo=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                float cx=getWidth()*.5f,cy=getHeight()*.5f,r=dp(21);
                halo.setShader(new android.graphics.RadialGradient(cx,cy,r,LiquidPalette.withAlpha(ACCENT,27),LiquidPalette.withAlpha(ACCENT,0),android.graphics.Shader.TileMode.CLAMP));
                canvas.drawCircle(cx,cy,r,halo);
            }
            icon.setBounds(left,top,left+size,top+size);
            canvas.save();canvas.rotate(iconRotation,left+size*.5f,top+size*.5f);
            icon.draw(canvas);canvas.restore();
        }
    }
    private Button iconButton(String icon,String description,int size){
        Button b=new IconOnlyButton();b.setContentDescription(description);b.setPadding(0,0,0,0);
        b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(LiquidPalette.withAlpha(ACCENT,42)),null,shape(Color.WHITE,0,22)));
        setIcon(b,icon,TEXT,size,false);BrowserChromeMotion.press(b);return b;
    }
    private void setIcon(Button b,String icon,int color,int size,boolean above){
        UiIcon d=new UiIcon(icon,color,dp(size));
        if(b instanceof IconOnlyButton){((IconOnlyButton)b).putIcon(d);return;}
        if(above)b.setCompoundDrawables(null,d,null,null);
        else b.setCompoundDrawables(d,null,null,null);
        b.setCompoundDrawablePadding(dp(3));b.setGravity(Gravity.CENTER);
    }
    private int statusButtonWidth(Button b){
        return Math.max(dp(46),(int)Math.ceil(b.getPaint().measureText(b.getText().toString()))+dp(32));
    }
    private void layoutStatusIsland(){
        if(floatingStatus==null||statusCameraGap==null||blockedLabel==null||mediaCounter==null)return;
        int width=appRoot.getWidth();
        if(width<=0)width=dp(getResources().getConfiguration().screenWidthDp);
        int side=Math.max(statusButtonWidth(blockedLabel),statusButtonWidth(mediaCounter));
        android.graphics.Rect camera=topCameraCutout;
        int row=dp(44),gapWidth=0,left,top,height=row,padBottom=0;
        if(vr!=null){
            side=Math.min(side,width/2);left=(width-2*side)/2;top=dp(5);
            statusBandHeight=0;
        }else{
            BrowserChromePolicy.StatusLayout layout=BrowserChromePolicy.statusLayout(width,safeLeft,safeRight,camera==null?safeTop:Math.max(cutoutSafeTop,camera.bottom),
                camera==null?0:camera.left,camera==null?0:camera.right,camera==null?0:camera.centerY(),
                side,browserStatus==null?dp(44):browserStatus.clockWidth(),
                browserStatus==null?dp(102):browserStatus.rightWidth(),getResources().getDisplayMetrics().density);
            side=layout.side;left=layout.counterLeft;gapWidth=layout.gap;
            top=Math.max(0,layout.counterCenter-row/2);
            height=BrowserChromePolicy.cameraHeight(row,layout.counterCenter,top);
            padBottom=BrowserChromePolicy.cameraBottomPadding(height,layout.counterCenter,top);
            if(browserStatus!=null)browserStatus.position(safeLeft,safeRight,layout.edge,layout.statusCenter);
            // Reserve only the visible icon row and physical cutout, not the taller invisible hit area.
            statusBandHeight=layout.band;
        }
        int outerWidth=2*side+gapWidth;
        FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)floatingStatus.getLayoutParams();
        if(p.width!=outerWidth||p.height!=height||p.gravity!=(Gravity.TOP|Gravity.LEFT)||p.leftMargin!=left||p.topMargin!=top){
            p.width=outerWidth;p.height=height;p.gravity=Gravity.TOP|Gravity.LEFT;
            p.setMargins(left,top,0,0);floatingStatus.setLayoutParams(p);
        }
        // Only the icons and counters are visible; no permanent surrounding glass.
        if(statusVisualBottomInset!=padBottom){
            statusVisualBottomInset=padBottom;
            for(Button button:new Button[]{blockedLabel,mediaCounter})setStatusRipple(button,padBottom);
        }
        for(Button button:new Button[]{blockedLabel,mediaCounter}){
            LinearLayout.LayoutParams bp=(LinearLayout.LayoutParams)button.getLayoutParams();
            if(bp.width!=side){bp.width=side;button.setLayoutParams(bp);}
            if(button.getPaddingBottom()!=padBottom)button.setPadding(dp(7),0,dp(7),padBottom);
        }
        LinearLayout.LayoutParams gp=(LinearLayout.LayoutParams)statusCameraGap.getLayoutParams();
        if(gp.width!=gapWidth){gp.width=gapWidth;statusCameraGap.setLayoutParams(gp);}
        applyStatusInsets(hideStatusForVideo());
    }
    private Button statusButton(){
        Button b=button("0",false);b.setTextSize(11);b.setSingleLine(true);
        b.setMinimumWidth(dp(46));setStatusRipple(b,0);return b;
    }
    private void setStatusRipple(Button b,int bottomInset){
        android.graphics.drawable.RippleDrawable ripple=new android.graphics.drawable.RippleDrawable(
            ColorStateList.valueOf(LiquidPalette.withAlpha(ACCENT,36)),null,shape(Color.WHITE,0,17));
        b.setBackground(new android.graphics.drawable.InsetDrawable(ripple,0,0,0,bottomInset));
        b.setPadding(dp(7),0,dp(7),bottomInset);
    }
    private void buildFloatingTools(){
        // The status gradient is drawn over the top of the actual webpage, never over its shortcuts.
        statusGradient=new StatusGradientView(this);statusGradient.setElevation(dp(1));
        content.addView(statusGradient,new FrameLayout.LayoutParams(-1,dp(64),Gravity.TOP));
        statusGradient.setVisibility(View.GONE);
        // The status shortcuts share the reserved 2D status area with clock and battery.
        floatingStatus=horizontal();floatingStatus.setGravity(Gravity.CENTER);floatingStatus.setElevation(dp(2));
        floatingStatus.setPadding(0,0,0,0);
        FrameLayout.LayoutParams status=new FrameLayout.LayoutParams(-2,dp(34),Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        status.setMargins(dp(8),dp(6),dp(8),0);content.addView(floatingStatus,status);
        blockedLabel=statusButton();
        setIcon(blockedLabel,"shield",ACCENT,14,false);blockedLabel.setOnClickListener(v->{if(protectionOpen)closeNotchPopup();else if(activeTab!=null)showLog(activeTab);});
        blockedLabel.setOnLongClickListener(v->{toggleSiteProtection();return true;});
        floatingStatus.addView(blockedLabel,new LinearLayout.LayoutParams(-2,-1));
        statusCameraGap=new View(this);statusCameraGap.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        floatingStatus.addView(statusCameraGap,new LinearLayout.LayoutParams(0,-1));
        mediaCounter=statusButton();
        setIcon(mediaCounter,"film",TEXT,14,false);mediaCounter.setOnClickListener(v->{if(libraryOpen)closeNotchPopup();else openLibrary(libraryMode);});
        floatingStatus.addView(mediaCounter,new LinearLayout.LayoutParams(-2,-1));

        floatingTools=vertical();floatingTools.setGravity(Gravity.RIGHT);floatingTools.setClipChildren(false);floatingTools.setElevation(dp(6));
        floatingTools.setClipToPadding(false);
        FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(dp(196),-2,Gravity.BOTTOM|Gravity.RIGHT);
        content.addView(floatingTools,fp);
        toolsPanel=vertical();toolsPanel.setClipChildren(false);toolsPanel.setClipToPadding(false);
        int tint=LiquidPalette.materialTint(CARD,CARD,BG,dark,true);
        menuLowerGlass=glass(tint,28,true,false);
        menuLower=horizontal();menuLower.setGravity(Gravity.CENTER);menuLower.setBackground(menuLowerGlass);menuLower.setPadding(dp(5),0,dp(5),dp(10));
        toolsPanel.addView(menuLower,new LinearLayout.LayoutParams(-1,dp(64)));
        menuLower.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            // The right edges of the bubble and the bottom toolbar coincide.
            float x=BrowserChromePolicy.pointerTip(r-l-dp(22),0,r-l);
            menuLowerGlass.setPointer(x,dp(10));
        });
        vrMode=iconButton("vr","VR-Modus",23);
        vrMode.setOnClickListener(v->openToolPopup("vr",v));
        bookmarkButton=iconButton("bookmark","Lesezeichen",23);
        desktopModeButton=button("Desktop",false);desktopModeButton.setTextSize(10);
        desktopModeButton.setPadding(0,0,0,0);desktopModeButton.setBackgroundColor(Color.TRANSPARENT);
        desktopModeButton.setOnClickListener(v->toggleDesktopMode());
        refreshDesktopButton();
        for(Button button:new Button[]{vrMode,bookmarkButton,desktopModeButton})
            menuLower.addView(button,new LinearLayout.LayoutParams(0,-1,1));
        bookmarkButton.setOnClickListener(v->openToolPopup("bookmarks",v));
        bookmarkButton.setOnLongClickListener(v->{openToolPopup("bookmarks",v);return true;});
        menuLower.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->updateToolPointer());
        ScrollView menuScroll=new ScrollView(this);menuScroll.setFillViewport(false);menuScroll.setVerticalScrollBarEnabled(false);
        menuScroll.setClipToPadding(false);menuScroll.addView(toolsPanel,new ScrollView.LayoutParams(-1,-2));
        floatingTools.addView(menuScroll,new LinearLayout.LayoutParams(-1,-2));
        floatingTools.setVisibility(View.GONE);
        setToolsExpanded(false);
    }
    private void layoutToolsMenu(int top,int bottom){
        int available=(appRoot.getWidth()>0?appRoot.getWidth():getResources().getDisplayMetrics().widthPixels)-safeLeft-safeRight;
        FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)floatingTools.getLayoutParams();
        int width=BrowserChromePolicy.menuWidth(available,dp(196),dp(8));
        if(lp.width!=width){lp.width=width;floatingTools.setLayoutParams(lp);}
        // Lower tip sits immediately above the toolbar, with the same right margin.
        margins(floatingTools,safeLeft+dp(8),top+dp(4),safeRight+dp(8),bottom+dp(64));
    }
    private void toggleSiteProtection(){
        BrowserTab tab=activeTab;
        if(tab==null||tab.closed)return;
        if(tab.guard.websiteProtected()){toast("Websitespezifischer Seitenschutz ist aktiv");return;}
        boolean enabled=!tab.guard.enabled();
        tab.guard.setEnabled(enabled,tab.page);tab.recovering=false;saveTabSession(false);
        refreshControls();
        toast(enabled?"Seitenschutz aktiviert":"Seitenschutz deaktiviert");
    }
    private void setToolsExpanded(boolean enabled){
        if(toolsPanel==null)return;
        if(!enabled)closeToolPopup(false);
        toolsExpanded=enabled;
        if(enabled)closeNotchPopup();
        refreshOverlayOpacity();
        setIcon(foldButton,enabled?"close":"more",TEXT,22,false);
        foldButton.setContentDescription(enabled?"Werkzeuge einklappen":"Werkzeuge ausklappen");
        android.graphics.PointF from=BrowserChromeMotion.origin(foldButton);
        if(!enabled){
            if(menuLowerGlass!=null)menuLowerGlass.setBackdrop(null);
            chromeMotion.unfold(floatingTools,false,from,animateChrome());return;
        }
        collapseChrome(false);refreshBookmarkButton();refreshDesktopButton();floatingTools.bringToFront();
        chromeMotion.unfold(floatingTools,true,from,animateChrome());requestGlassRefresh();
    }
    private void refreshChromeTint(){
        if(chromeGlass==null)return;
        int hint=!browsing()||activeTab==null||activeTab.themeHint==0?CARD:activeTab.themeHint;
        int behind=browsing()?pageBackground():BG;
        int tint=LiquidPalette.materialTint(CARD,hint,behind,dark,false);
        for(GlassDrawable tile:new GlassDrawable[]{historyGlass,chromeGlass,actionsGlass}){
            if(tile!=null)tile.updateTint(tint);
        }
        int menuTint=LiquidPalette.materialTint(CARD,hint,behind,dark,true);
        if(notchGlass!=null)notchGlass.updateTint(LiquidPalette.withAlpha(menuTint,BrowserChromePolicy.NOTCH_SURFACE_ALPHA));
        if(toolGlass!=null)toolGlass.updateTint(LiquidPalette.withAlpha(menuTint,BrowserChromePolicy.NOTCH_SURFACE_ALPHA));
        if(menuLowerGlass!=null)menuLowerGlass.updateTint(menuTint);
        if(collapsedChrome!=null&&collapsedChrome.getBackground() instanceof GlassDrawable)
            ((GlassDrawable)collapsedChrome.getBackground()).updateTint(tint);
        if(browserPanel!=null)browserPanel.setBackgroundColor(pageBackground());
        int statusInk=LiquidPalette.isLight(browsing()&&!overviewVisible()?pageBackground():BG)?Color.BLACK:Color.WHITE;
        if(browserStatus!=null)browserStatus.setInk(statusInk);
        if(blockedLabel!=null&&mediaCounter!=null){
            blockedLabel.setTextColor(statusInk);mediaCounter.setTextColor(statusInk);
            blockedLabel.setShadowLayer(dp(1),0,0,statusInk==Color.WHITE?0x70000000:0x70ffffff);
            mediaCounter.setShadowLayer(dp(1),0,0,statusInk==Color.WHITE?0x70000000:0x70ffffff);
            if(activeTab!=null)setIcon(blockedLabel,activeTab.guard.enabled()?"shield":"shield-off",
                    activeTab.guard.enabled()?(statusInk==Color.WHITE?0xff91bfff:0xff175cac):statusInk,14,false);
            setIcon(mediaCounter,"film",statusInk,14,false);
        }
        applyStatusVisibility();updateSystemBars();
    }
    private void clearGlassBackdrops(){
        for(GlassDrawable tile:new GlassDrawable[]{historyGlass,chromeGlass,actionsGlass}){
            if(tile!=null)tile.setBackdrop(null);
        }
        if(notchGlass!=null)notchGlass.setBackdrop(null);
        if(menuLowerGlass!=null)menuLowerGlass.setBackdrop(null);
    }
    private void requestGlassRefresh(){
        if(closed)return;
        handler.removeCallbacks(glassRefresh);
        if(vr==null&&!paused&&browsing()&&!immersive()&&!overviewVisible())handler.postDelayed(glassRefresh,230);
    }
    private final Runnable glassRefresh=()->{
        if(vr!=null||closed||paused||!browsing()||immersive()||overviewVisible()||activeTab==null||keyboardBottom>safeBottom)return;
        sampleBackdrop(topToolbar,chromeGlass);
        if(toolsExpanded)sampleBackdrop(menuLower,menuLowerGlass);
    };
    private void sampleToolbarBackdrop(){
        android.graphics.Bitmap sample=captureBackdrop(topToolbar);
        for(View tile:new View[]{historyTile,addressTile,actionsTile}){
            if(tile==null||!(tile.getBackground() instanceof GlassDrawable))continue;
            GlassDrawable glass=(GlassDrawable)tile.getBackground();
            if(sample==null||!tile.isShown()){glass.setBackdrop(null);continue;}
            try{
                float sx=(float)sample.getWidth()/topToolbar.getWidth(),sy=(float)sample.getHeight()/topToolbar.getHeight();
                int l=Math.max(0,Math.min(sample.getWidth()-1,Math.round(tile.getLeft()*sx)));
                int t=Math.max(0,Math.min(sample.getHeight()-1,Math.round(tile.getTop()*sy)));
                int r=Math.max(l+1,Math.min(sample.getWidth(),Math.round(tile.getRight()*sx)));
                int b=Math.max(t+1,Math.min(sample.getHeight(),Math.round(tile.getBottom()*sy)));
                glass.setBackdrop(android.graphics.Bitmap.createBitmap(sample,l,t,r-l,b-t));
            }catch(RuntimeException|OutOfMemoryError failure){glass.setBackdrop(null);}
        }
    }
    private void sampleBackdrop(View target,GlassDrawable glass){
        // Three bottom tiles share the captured toolbar sample, not each other's material.
        if(target==topToolbar){
            sampleToolbarBackdrop();
            return;
        }
        if(glass!=null)glass.setBackdrop(captureBackdrop(target));
    }
    private android.graphics.Bitmap captureBackdrop(View target){return captureBackdrop(target,0);}
    private android.graphics.Bitmap captureBackdrop(View target,int bottomInset){
        if(target==null||!target.isShown()||web==null||!web.isShown())return null;
        int w=target.getWidth(),h=target.getHeight()-bottomInset;if(w<2||h<2||web.getWidth()==0)return null;
        int[] from=new int[2],to=new int[2];web.getLocationInWindow(from);target.getLocationInWindow(to);
        try{
            // Only the small rectangle behind the actual control is sampled after settling.
            // A software WebView may not supply a usable frame: the gradient is always the fallback.
            float scale=Math.min(1f,Math.min(108f/w,72f/h));
            android.graphics.Bitmap sample=android.graphics.Bitmap.createBitmap(Math.max(2,Math.round(w*scale)),Math.max(2,Math.round(h*scale)),android.graphics.Bitmap.Config.ARGB_8888);
            sample.eraseColor(pageBackground());android.graphics.Canvas canvas=new android.graphics.Canvas(sample);
            canvas.scale(scale,scale);canvas.translate(from[0]-to[0],from[1]-to[1]);web.draw(canvas);
            return sample;
        }catch(RuntimeException|OutOfMemoryError failure){return null;}
    }
    private void readPageTint(BrowserTab tab){
        if(tab!=activeTab||tab.closed||!MediaClassifier.https(tab.page))return;
        final int generation=tab.generation;final String page=tab.page;
        tab.view.evaluateJavascript("(function(){try{const m=document.querySelector('meta[name=theme-color]');const b=getComputedStyle(document.body||document.documentElement).backgroundColor;const h=getComputedStyle(document.documentElement).backgroundColor;return JSON.stringify([String((m&&m.content)||b).slice(0,80),String(b).slice(0,80),String(h).slice(0,80)]);}catch(e){return '';}})()",value->{
            if(closed||tab.closed||tab!=activeTab||tab.generation!=generation||!page.equals(tab.page))return;
            try{Object raw=new JSONTokener(value==null?"null":value).nextValue();
                if(!(raw instanceof String))return;
                JSONArray colors=new JSONArray((String)raw);
                tab.themeHint=LiquidPalette.themeHint(colors.optString(0),CARD);
                tab.pageBackground=LiquidPalette.themeHint(colors.optString(1),LiquidPalette.themeHint(colors.optString(2),pageDark?0xff202124:Color.WHITE));
                refreshChromeTint();requestGlassRefresh();
            }catch(JSONException ignored){}
        });
    }
    private void buildBrowser(){
        browserPanel=vertical();content.addView(browserPanel,new FrameLayout.LayoutParams(-1,-1));
        webContainer=new PullRefreshContainer();browserPanel.addView(webContainer,new LinearLayout.LayoutParams(-1,-1));
        reloadIndicator=new ProgressBar(this);reloadIndicator.setIndeterminateTintList(ColorStateList.valueOf(ACCENT));
        reloadIndicator.setBackground(glass(glassTint(240),24,false,false));reloadIndicator.setPadding(dp(8),dp(8),dp(8),dp(8));
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(dp(42),dp(42),Gravity.TOP|Gravity.CENTER_HORIZONTAL);p.topMargin=dp(5);
        webContainer.addView(reloadIndicator,p);reloadIndicator.setVisibility(View.GONE);
    }

    private void buildTabOverview(){
        tabOverview=vertical();tabOverview.setBackground(new LiquidBackdrop(dark,true));tabOverview.setElevation(dp(20));tabOverview.setClickable(true);tabOverview.setPadding(dp(14),dp(10),dp(14),dp(10));
        LinearLayout header=horizontal();header.setGravity(Gravity.CENTER_VERTICAL);
        ImageView headerIcon=new ImageView(this);headerIcon.setImageDrawable(new UiIcon("tabs",TEXT,dp(21)));headerIcon.setScaleType(ImageView.ScaleType.CENTER);
        headerIcon.setBackground(glass(glassTint(110),20,true,false));
        LinearLayout.LayoutParams headerIconParams=new LinearLayout.LayoutParams(dp(40),dp(40));headerIconParams.rightMargin=dp(10);header.addView(headerIcon,headerIconParams);
        TextView heading=text("Tabs",23,TEXT,false);header.addView(heading,new LinearLayout.LayoutParams(-2,-2));
        tabOverviewCount=text("",13,MUTED,false);tabOverviewCount.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams countParams=new LinearLayout.LayoutParams(dp(36),dp(30));countParams.leftMargin=dp(9);header.addView(tabOverviewCount,countParams);
        Button add=iconButton("plus","Neuer Tab",30);add.setBackground(glass(glassTint(155),32,true,false));add.setElevation(dp(2));add.setOnClickListener(v->{if(tabs.size()>=MAX_TABS){toast("Maximal "+MAX_TABS+" Tabs.");return;}
            android.graphics.PointF from=BrowserChromeMotion.origin(v);hideTabOverview();openTab(null);chromeMotion.reveal(browserPanel,from,animateChrome());});
        Button close=iconButton("close","Tab-Übersicht schließen",23);close.setBackground(new android.graphics.drawable.InsetDrawable(glass(glassTint(120),20,true,false),dp(3),dp(4),dp(3),dp(4)));close.setOnClickListener(v->hideTabOverview());
        // The X remains at its old anchor. The heading overlaps its row vertically
        // but is separated horizontally, so the shift is modest rather than a full extra row.
        tabHeader=new FrameLayout(this);tabHeaderLabels=header;
        FrameLayout.LayoutParams labelsParams=new FrameLayout.LayoutParams(-1,dp(40),Gravity.TOP|Gravity.LEFT);
        labelsParams.rightMargin=dp(46);tabHeader.addView(header,labelsParams);
        tabHeader.addView(close,new FrameLayout.LayoutParams(dp(46),dp(48),Gravity.TOP|Gravity.RIGHT));
        tabOverview.addView(tabHeader,new LinearLayout.LayoutParams(-1,dp(72)));
        tabGridGap=new View(this);tabOverview.addView(tabGridGap,new LinearLayout.LayoutParams(-1,dp(28)));
        layoutTabOverviewHeader();
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        tabGrid=vertical();scroll.addView(tabGrid,new ScrollView.LayoutParams(-1,-2));tabOverview.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout tabActions=horizontal();tabActions.setGravity(Gravity.CENTER);
        tabActions.addView(add,new LinearLayout.LayoutParams(dp(62),dp(62)));
        LinearLayout.LayoutParams tabActionParams=new LinearLayout.LayoutParams(-1,dp(74));tabActionParams.topMargin=dp(5);tabOverview.addView(tabActions,tabActionParams);
        appRoot.addView(tabOverview,new FrameLayout.LayoutParams(-1,-1));tabOverview.setVisibility(View.GONE);
    }
    private void layoutTabOverviewHeader(){
        int screenHeight=getResources().getConfiguration().screenHeightDp;
        int offset=dp(BrowserChromePolicy.tabOverviewHeadingOffsetDp(screenHeight));
        FrameLayout.LayoutParams labelParams=(FrameLayout.LayoutParams)tabHeaderLabels.getLayoutParams();
        if(labelParams.topMargin!=offset){labelParams.topMargin=offset;tabHeaderLabels.setLayoutParams(labelParams);}
        int headerHeight=BrowserChromePolicy.tabOverviewHeaderHeight(dp(48),offset,dp(40));
        ViewGroup.LayoutParams headerParams=tabHeader.getLayoutParams();
        if(headerParams.height!=headerHeight){headerParams.height=headerHeight;tabHeader.setLayoutParams(headerParams);}
        int spacing=dp(BrowserChromePolicy.tabOverviewGridGapDp(screenHeight));
        ViewGroup.LayoutParams gapParams=tabGridGap.getLayoutParams();
        if(gapParams.height!=spacing){gapParams.height=spacing;tabGridGap.setLayoutParams(gapParams);}
    }
    private boolean overviewOpen;
    private android.graphics.PointF overviewOrigin;
    private boolean overviewVisible(){return overviewOpen;}
    private void showTabOverview(){showTabOverview(tabCountButton);}
    private void showTabOverview(View source){
        if(activeTab==null||closed)return;
        android.graphics.PointF from=BrowserChromeMotion.origin(source);
        if(from!=null)overviewOrigin=from;
        closeNotchPopup();cancelWebContext();cancelTabSlide();setToolsExpanded(false);
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);address.clearFocus();
        capturePreview(activeTab);overviewOpen=true;tabOverview.bringToFront();refreshTabs();
        chromeMotion.unfold(tabOverview,true,from,animateChrome());applyEdgeLayout();refreshChromeTint();
    }
    private void hideTabOverview(){
        if(tabOverview!=null){overviewOpen=false;chromeMotion.unfold(tabOverview,false,overviewOrigin,animateChrome());applyEdgeLayout();refreshChromeTint();}
    }
    private void capturePreview(BrowserTab tab){
        if(tab==null||tab.closed||tab.restorePending||tab.view==null||tab.page.isEmpty()||tab.view.getVisibility()!=View.VISIBLE||browserPanel.getVisibility()!=View.VISIBLE)return;
        int w=tab.view.getWidth(),h=tab.view.getHeight();if(w<=0||h<=0)return;
        try{
            float scale=Math.min(1f,260f/w);
            // Capture the top of the viewport rather than cropping out its main heading.
            int previewHeight=Math.min(h,Math.round(w*1.32f));
            android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(previewHeight*scale)),android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas=new android.graphics.Canvas(bitmap);canvas.scale(scale,scale);tab.view.draw(canvas);tab.preview=bitmap;
        }catch(RuntimeException|OutOfMemoryError ignored){}
    }
    private String tabTitle(BrowserTab tab){
        String title=tab.title;if(title==null||title.trim().isEmpty())title=Uri.parse(tab.page).getHost();
        return title==null||title.trim().isEmpty()?"Neuer Tab":title;
    }
    private int tabTitleRowHeight(){
        float fontPx=android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,14,getResources().getDisplayMetrics());
        return Math.max(dp(24),Math.round(fontPx*1.35f)+dp(4));
    }
    private View tabCard(BrowserTab tab){
        boolean selected=tab==activeTab;
        FrameLayout card=new FrameLayout(this);
        card.setElevation(dp(selected?2:1));
        card.setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View view,android.graphics.Outline outline){
                outline.setRoundRect(0,0,view.getWidth(),view.getHeight(),dp(23));outline.setAlpha(.28f);
            }
        });
        // An independent material/content layer dims the complete tab, but not its X.
        LinearLayout cardBody=vertical();
        int cardColor=dark?LiquidPalette.mix(CARD,Color.WHITE,.085f):LiquidPalette.mix(CARD,Color.WHITE,.50f);
        cardBody.setBackground(glass(LiquidPalette.withAlpha(cardColor,205),23,true,selected));
        cardBody.setPadding(dp(8),dp(2),dp(8),dp(8));
        cardBody.setClipToOutline(true);
        cardBody.setAlpha(BrowserChromePolicy.TAB_CARD_OPACITY);
        card.addView(cardBody,new FrameLayout.LayoutParams(-1,-1));
        int topRow=BrowserChromePolicy.tabCardTopRowHeight(dp(44),tabTitleRowHeight());
        // The close bubble is a sibling of the faded layer, aligned to the title.
        // Its 44dp target and established glass material remain unchanged.
        Button close=iconButton("close","Tab schließen: "+tabTitle(tab),17);
        close.setBackground(new android.graphics.drawable.InsetDrawable(glass(glassTint(152),16,true,false),dp(6)));
        close.setOnClickListener(v->{
            if(!animateChrome()||!ValueAnimator.areAnimatorsEnabled()){closeTab(tab);return;}
            close.setEnabled(false);card.setClickable(false);
            card.animate().alpha(0f).setDuration(100).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            handler.postDelayed(()->{if(!closed&&!tab.closed&&tabs.contains(tab))closeTab(tab);},100);
        });
        TextView title=text(tabTitle(tab),14,TEXT,false);
        title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        title.setIncludeFontPadding(false);title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        title.setPadding(dp(4),0,dp(44)+dp(3),0);title.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        cardBody.addView(title,new LinearLayout.LayoutParams(-1,topRow));
        // Separate inset preview tile, with its own rounded outline and clipping.
        int pageColor=tab.pageBackground!=0?tab.pageBackground:(pageDark?0xff202124:Color.WHITE);
        FrameLayout preview=new FrameLayout(this);
        preview.setBackground(shape(pageColor,0,15));preview.setClipToOutline(true);
        preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        ImageView picture=new ImageView(this);
        picture.setScaleType(tab.preview!=null&&tab.preview.getHeight()<tab.preview.getWidth()*.8f?ImageView.ScaleType.FIT_CENTER:ImageView.ScaleType.CENTER_CROP);
        if(tab.preview!=null)picture.setImageBitmap(tab.preview);
        else{
            picture.setImageDrawable(new UiIcon("globe",LiquidPalette.isLight(pageColor)?0x80545a64:0x80c6cbd5,dp(28)));
            picture.setScaleType(ImageView.ScaleType.CENTER);
        }
        preview.addView(picture,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout.LayoutParams previewParams=new LinearLayout.LayoutParams(-1,0,1);previewParams.topMargin=dp(BrowserChromePolicy.TAB_PREVIEW_GAP_DP);
        cardBody.addView(preview,previewParams);
        if(selected)cardBody.setForeground(shape(Color.TRANSPARENT,LiquidPalette.withAlpha(ACCENT,150),23));
        FrameLayout.LayoutParams closeParams=new FrameLayout.LayoutParams(dp(44),dp(44),Gravity.TOP|Gravity.RIGHT);
        closeParams.topMargin=dp(2)+(topRow-dp(44))/2;closeParams.rightMargin=dp(8);
        card.addView(close,closeParams);
        card.setContentDescription(tabTitle(tab)+(selected?", aktiver Tab":""));card.setOnClickListener(v->{hideTabOverview();selectTab(tab);});
        BrowserChromeMotion.press(card);
        return card;
    }
    private void refreshTabs(){
        if(closed||tabCountButton==null)return;
        tabCountButton.setContentDescription(tabs.size()+" offene Tabs, Tab-Übersicht");
        if(!overviewVisible())return;
        tabOverviewCount.setText(String.valueOf(tabs.size()));tabOverviewCount.setContentDescription(tabs.size()+" offene Tabs");
        layoutTabOverviewHeader();
        tabGrid.removeAllViews();
        int columns=getResources().getConfiguration().screenWidthDp>=600?3:2;
        int rootWidth=appRoot.getWidth()>0?appRoot.getWidth():getResources().getDisplayMetrics().widthPixels;
        int tileWidth=Math.max(dp(90),(rootWidth-safeLeft-safeRight-dp(28))/columns-dp(8));
        int tileHeight=BrowserChromePolicy.tabCardHeight(tileWidth,dp(8)*2,dp(2)+dp(8)+BrowserChromePolicy.tabCardTopRowHeight(dp(44),tabTitleRowHeight())+dp(BrowserChromePolicy.TAB_PREVIEW_GAP_DP),dp(280));
        for(int n=0;n<tabs.size();n+=columns){
            LinearLayout row=horizontal();row.setPadding(0,0,0,dp(10));
            for(int i=0;i<columns;i++){
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,tileHeight,1);p.setMargins(dp(4),0,dp(4),0);
                row.addView(n+i<tabs.size()?tabCard(tabs.get(n+i)):new View(this),p);
            }
            tabGrid.addView(row);
        }
    }

    /** Horizontal drags on the URL pill switch existing web tabs only. */
    private final class SwipeToolbar extends LinearLayout {
        float startX,startY;boolean eligible,dragging;
        final int slop=ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
        SwipeToolbar(){super(MainActivity.this);setOrientation(HORIZONTAL);}
        private boolean horizontally(MotionEvent e){
            return GesturePolicy.horizontal(e.getX()-startX,e.getY()-startY,Math.max(slop,dp(12)));
        }
        private void beginDrag(MotionEvent e){
            dragging=true;
            updateTabSlide(e.getX()-startX);
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e){
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    cancelTabSlide();startX=e.getX();startY=e.getY();dragging=false;
                    eligible=!paused&&!closed&&vr==null&&!immersive()&&!overviewVisible()
                        &&activeTab!=null&&BrowserChromePolicy.allowWebTabSwipe(browsing(),address.hasFocus(),notchOpen()||toolsExpanded,tabs.size(),
                            startX>=addressTile.getLeft()&&startX<addressTile.getRight());
                    break;
                case MotionEvent.ACTION_MOVE:
                    if(eligible&&horizontally(e)){beginDrag(e);return true;}
                    if(Math.abs(e.getY()-startY)>slop*2)eligible=false;
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_UP:eligible=false;break;
            }
            return super.onInterceptTouchEvent(e);
        }
        @Override public void requestDisallowInterceptTouchEvent(boolean disallow){
            if(disallow&&eligible&&!dragging)return;
            super.requestDisallowInterceptTouchEvent(disallow);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            // Gaps between all pills are part of the same gesture surface.
            if(!dragging&&eligible){
                if(e.getActionMasked()==MotionEvent.ACTION_DOWN)return true;
                if(e.getActionMasked()==MotionEvent.ACTION_MOVE){
                    if(horizontally(e))beginDrag(e);
                    else {if(Math.abs(e.getY()-startY)>slop*2)eligible=false;return true;}
                }else if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL
                        ||e.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN){eligible=false;return true;}
            }
            if(!dragging)return super.onTouchEvent(e);
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_MOVE:
                    updateTabSlide(e.getX()-startX);
                    break;
                case MotionEvent.ACTION_UP:
                    finishTabSlide(e.getX()-startX);
                    dragging=false;eligible=false;break;
                case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_CANCEL:
                    cancelTabSlide();dragging=false;eligible=false;break;
            }
            return true;
        }
    }
    private void updateTabSlide(float dx){
        if(activeTab==null||!"browser".equals(selectedTab)||overviewVisible()||webContainer.getWidth()==0)return;
        if(slideOrigin==null){slideOrigin=activeTab;hideReloadIndicator();setToolsExpanded(false);}
        if(slideOrigin!=activeTab){cancelTabSlide();return;}
        int width=webContainer.getWidth();
        dx=Math.max(-width,Math.min(width,dx));
        int index=GesturePolicy.adjacent(tabs.indexOf(activeTab),tabs.size(),dx);
        BrowserTab neighbor=index<0?null:tabs.get(index);
        if(slideTarget!=neighbor){
            if(slideTarget!=null){slideTarget.view.setTranslationX(0);slideTarget.view.setVisibility(View.GONE);}
            slideTarget=neighbor;
            if(neighbor!=null)neighbor.view.setVisibility(View.VISIBLE);
        }
        slideDx=dx;
        slideOrigin.view.setTranslationX(neighbor==null?dx*.17f:dx);
        if(neighbor!=null)neighbor.view.setTranslationX(dx+(dx<0?width:-width));
    }
    private void finishTabSlide(float dx){
        if(slideOrigin==null)return;
        updateTabSlide(dx);if(slideOrigin==null)return;
        final BrowserTab target=slideTarget;
        final int width=webContainer.getWidth();
        boolean commit=target!=null&&GesturePolicy.commitSwipe(slideDx,width,dp(90));
        final BrowserTab destination=commit?target:null;
        float end=commit?(slideDx<0?-width:width):0;
        ValueAnimator animation=ValueAnimator.ofFloat(slideDx,end);tabSlideAnimator=animation;
        animation.setDuration(150);
        animation.addUpdateListener(a->{if(tabSlideAnimator!=animation||slideOrigin==null)return;
            float x=(Float)a.getAnimatedValue();
            slideOrigin.view.setTranslationX(slideTarget==null?x*.17f:x);
            if(slideTarget!=null)slideTarget.view.setTranslationX(x+(slideDx<0?width:-width));
        });
        animation.addListener(new AnimatorListenerAdapter(){@Override public void onAnimationEnd(Animator a){
            if(tabSlideAnimator!=animation)return;
            tabSlideAnimator=null;cancelTabSlide();
            if(destination!=null&&!destination.closed&&tabs.contains(destination))selectTab(destination);
        }});
        animation.start();
    }
    private void cancelTabSlide(){
        ValueAnimator anim=tabSlideAnimator;tabSlideAnimator=null;if(anim!=null)anim.cancel();
        if(slideOrigin!=null&&!slideOrigin.closed)slideOrigin.view.setTranslationX(0);
        if(slideTarget!=null&&!slideTarget.closed){
            slideTarget.view.setTranslationX(0);
            if(slideTarget!=activeTab)slideTarget.view.setVisibility(View.GONE);
        }
        slideOrigin=null;slideTarget=null;slideDx=0;
    }
    /** Pull down from the top of the document. Ordinary scrolling and pinch gestures stay with WebView. */
    private final class PullRefreshContainer extends FrameLayout {
        float x,y,dist;boolean eligible,dragging;
        BrowserTab origin;
        final int slop=ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
        PullRefreshContainer(){super(MainActivity.this);setClipChildren(true);}
        @Override public boolean onInterceptTouchEvent(MotionEvent e){
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    x=e.getX();y=e.getY();dist=0;dragging=false;origin=activeTab;
                    eligible=!paused&&origin!=null&&MediaClassifier.https(origin.page)&&!origin.view.canScrollVertically(-1)&&
                        e.getY()<=dp(136)&&"browser".equals(selectedTab)&&!toolsExpanded&&!notchOpen()&&!overviewVisible()&&slideOrigin==null;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx=e.getX()-x,dy=e.getY()-y;
                    if(e.getPointerCount()>1){eligible=false;break;}
                    if(eligible&&origin==activeTab&&!origin.view.canScrollVertically(-1)&&GesturePolicy.refresh(dx,dy,Math.max(slop*2,dp(18)),true)){
                        dragging=true;applyPull(dy);return true;
                    }
                    if(dy< -slop||Math.abs(dx)>Math.max(dp(14),Math.abs(dy)))eligible=false;
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_UP:case MotionEvent.ACTION_CANCEL:eligible=false;break;
            }
            return super.onInterceptTouchEvent(e);
        }
        @Override public void requestDisallowInterceptTouchEvent(boolean disallow){
            if(disallow&&eligible&&!dragging)return;
            super.requestDisallowInterceptTouchEvent(disallow);
        }
        private void applyPull(float dy){
            if(origin!=activeTab||origin==null||origin.closed)return;
            dist=Math.max(0,dy);origin.view.setTranslationY(Math.min(dp(68),dist*.52f));
            reloadIndicator.setVisibility(View.VISIBLE);reloadIndicator.setAlpha(Math.min(1f,dist/dp(66f)));reloadIndicator.bringToFront();
        }
        private void endPull(boolean commit){
            if(origin!=null&&!origin.closed)origin.view.setTranslationY(0);
            dragging=false;eligible=false;
            if(commit&&origin==activeTab&&origin!=null&&MediaClassifier.https(origin.page)){showReloadIndicator();reloadCurrentPage();}
            else hideReloadIndicator();
            origin=null;dist=0;
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(!dragging)return super.onTouchEvent(e);
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_MOVE:applyPull(e.getY()-y);break;
                case MotionEvent.ACTION_UP:applyPull(e.getY()-y);endPull(dist>=dp(78));break;
                case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_CANCEL:endPull(false);break;
            }
            return true;
        }
    }
    private int reloadToken;
    private void showReloadIndicator(){
        if(reloadIndicator==null)return;int token=++reloadToken;
        reloadIndicator.setAlpha(1f);reloadIndicator.setVisibility(View.VISIBLE);reloadIndicator.bringToFront();
        handler.postDelayed(()->{if(token==reloadToken)hideReloadIndicator();},12000);
    }
    private void hideReloadIndicator(){
        reloadToken++;if(reloadIndicator!=null)reloadIndicator.setVisibility(View.GONE);
    }

    private BrowserTab createTab(boolean protectedMode){
        if(tabs.size()>=MAX_TABS)return null;
        BrowserTab tab=new BrowserTab();
        tab.guard.setEnabled(protectedMode,"");
        tab.view=createWeb(tab);tab.view.setVisibility(View.GONE);tabs.add(tab);
        webContainer.addView(tab.view,0,new FrameLayout.LayoutParams(-1,-1));
        return tab;
    }
    private void restoreTabs(){
        String raw=getSharedPreferences("browser_tabs",MODE_PRIVATE).getString("session","");
        TabSession session=TabSession.decode(raw);
        savedTabSession=raw;
        for(TabSession.Entry entry:session.entries){
            BrowserTab tab=createTab(entry.protectedMode);
            if(tab==null)break;
            tab.page=entry.url;tab.title=entry.title;tab.overlayProtection=entry.overlayProtection;
            tab.desktopMode=entry.desktopMode;applyDisplaySettings(tab,tab.view);
            tab.guard.setInternalBlocked(entry.internalBlocked,entry.url);
            authorizeNavigation(tab,entry.url);
            // Background pages do not generate requests or run scripts until selected.
            tab.restorePending=true;
        }
        if(tabs.isEmpty())openTab(null);
        else selectTab(tabs.get(Math.min(session.active,tabs.size()-1)));
    }
    private void saveTabSession(boolean immediate){
        if(closed||tabs.isEmpty())return;
        ArrayList<TabSession.Entry> state=new ArrayList<>();
        int selected=0;
        for(BrowserTab tab:tabs){
            if(tab.closed)continue;
            if(tab==activeTab)selected=state.size();
            boolean valid=MediaClassifier.https(tab.page);
            state.add(new TabSession.Entry(valid?tab.page:HOME_URL,valid?tab.title:"",
                !valid||tab.guard.userEnabled(),valid&&tab.guard.internalBlocked(),!valid||tab.overlayProtection,tab.desktopMode));
        }
        String encoded=new TabSession(state,selected).encode();
        if(!immediate&&encoded.equals(savedTabSession))return;
        android.content.SharedPreferences.Editor edit=getSharedPreferences("browser_tabs",MODE_PRIVATE).edit().putString("session",encoded);
        // Structural changes and lifecycle checkpoints are durable before returning.
        if(immediate){
            if(edit.commit())savedTabSession=encoded;
        }else{edit.apply();savedTabSession=encoded;}
    }
    private void openTab(String url) {
        BrowserTab tab=createTab(true);
        if(tab==null){toast("Maximal "+MAX_TABS+" Tabs.");return;}
        String target=url!=null&&MediaClassifier.https(url)?url:HOME_URL;
        authorizeNavigation(tab,target);tab.page=target;
        selectTab(tab);tab.view.loadUrl(target);
    }

    private void selectTab(BrowserTab tab) {
        if(tab.closed)return;
        closeNotchPopup();cancelWebContext();cancelTabSlide();hideTabOverview();hideReloadIndicator();
        if(activeTab!=null&&!activeTab.closed)activeTab.view.setTranslationY(0);
        if(customView!=null)exitFullscreen();
        if(activeTab!=null&&activeTab!=tab){
            capturePreview(activeTab);activeTab.view.onPause();activeTab.view.setVisibility(View.GONE);
        }
        clearGlassBackdrops();activeTab=tab;web=tab.view;web.setVisibility(View.VISIBLE);if(!paused)web.onResume();
        address.setText(tab.page);address.clearFocus();
        if(tab.restorePending){
            tab.restorePending=false;authorizeNavigation(tab,tab.page);tab.view.loadUrl(tab.page);
        }
        saveTabSession(true);
        show("browser");refreshTabs();refreshControls();updateResults();scan();
    }

    private void closeTab(BrowserTab tab){
        if(tab.closed)return;
        if(blobCastTab==tab)stopBlobCast();
        if(activeTab==tab&&customView!=null)exitFullscreen();
        boolean reopen=overviewVisible();if(activeTab==tab)cancelWebContext();cancelTabSlide();
        int index=tabs.indexOf(tab);tabs.remove(tab);tab.closed=true;tab.preview=null;
        boolean wasActive=activeTab==tab;
        if(wasActive){activeTab=null;web=null;}
        webContainer.removeView(tab.view);tab.view.stopLoading();tab.view.destroy();
        if(wasActive){
            if(tabs.isEmpty())openTab(null);
            else selectTab(tabs.get(Math.min(index,tabs.size()-1)));
        }else{saveTabSession(true);refreshTabs();}
        if(reopen&&!overviewVisible())showTabOverview();
    }

    private void refreshControls(){
        if(activeTab==null)return;
        BrowserTab tab=activeTab;
        blockedLabel.setText(String.valueOf(tab.log.blockedCount()));
        blockedLabel.setContentDescription("Schutzcenter, "+tab.log.blockedCount()+" blockierte Seitenwechsel; lange drücken: Seitenschutz "+(tab.guard.enabled()?"deaktivieren":"aktivieren"));
        if(Build.VERSION.SDK_INT>=30)blockedLabel.setStateDescription(tab.guard.enabled()?"Seitenschutz an":"Seitenschutz aus");
        setIcon(blockedLabel,tab.guard.enabled()?"shield":"shield-off",tab.guard.enabled()?ACCENT:MUTED,14,false);
        mediaCounter.setText(String.valueOf(tab.items.size()));
        layoutStatusIsland();
        mediaCounter.setContentDescription(tab.items.size()+" Medien, Medien und Downloads öffnen");
        setIcon(mediaCounter,"film",TEXT,14,false);
        back.setEnabled(web.canGoBack());forward.setEnabled(web.canGoForward());
        back.setAlpha(back.isEnabled()?1f:.38f);forward.setAlpha(forward.isEnabled()?1f:.38f);
        refreshProtectionSwitches(tab);refreshBookmarkButton();refreshDesktopButton();refreshChromeTint();
    }

    private void cancelWebContext(){
        webContextSerial++;
        if(webContextDialog!=null){AlertDialog d=webContextDialog;webContextDialog=null;d.dismiss();}
    }
    private boolean contextCurrent(BrowserTab tab,int generation,int serial,String page){
        return !closed&&!paused&&!isFinishing()&&!tab.closed&&tab==activeTab
            &&tab.generation==generation&&webContextSerial==serial&&java.util.Objects.equals(page,tab.page)
            &&"browser".equals(selectedTab)&&!notchOpen()&&!overviewVisible()&&customView==null&&slideOrigin==null;
    }
    private boolean handleWebLongPress(BrowserTab tab,WebView view){
        if(closed||paused||tab.closed||tab!=activeTab||!"browser".equals(selectedTab)||notchOpen()||overviewVisible()||customView!=null)return false;
        WebView.HitTestResult hit=view.getHitTestResult();
        if(hit==null)return false;
        int type=hit.getType();String extra=hit.getExtra();
        final int generation=tab.generation,serial=++webContextSerial;final String page=tab.page;
        if(type==WebView.HitTestResult.SRC_ANCHOR_TYPE||type==WebView.HitTestResult.ANCHOR_TYPE){
            if(WebContextMenu.target(extra)==null)return false;
            showWebContext(tab,generation,serial,page,extra,null);return true;
        }
        if(type==WebView.HitTestResult.IMAGE_TYPE){
            if(WebContextMenu.target(extra)==null)return false;
            showWebContext(tab,generation,serial,page,null,extra);return true;
        }
        if(type==WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE||type==WebView.HitTestResult.IMAGE_ANCHOR_TYPE){
            // In an image link, the anchor and image are distinct URLs. Do not guess from the extra field.
            Handler result=new Handler(Looper.getMainLooper(),message->{
                if(!contextCurrent(tab,generation,serial,page))return true;
                Bundle data=message.getData();
                String link=data.getString("url"),image=data.getString("src");
                if(WebContextMenu.target(image)!=null){
                    showWebContext(tab,generation,serial,page,link,image);
                }else{
                    // A WebView may report only the link; ask for the last touched image separately.
                    Handler imageResult=new Handler(Looper.getMainLooper(),reply->{
                        if(contextCurrent(tab,generation,serial,page))
                            showWebContext(tab,generation,serial,page,link,reply.getData().getString("url"));
                        return true;
                    });
                    view.requestImageRef(imageResult.obtainMessage());
                }
                return true;
            });
            view.requestFocusNodeHref(result.obtainMessage());return true;
        }
        // Ordinary text, editable fields and unsupported hit targets stay with the native WebView.
        return false;
    }
    private void showWebContext(BrowserTab tab,int generation,int serial,String page,String link,String image){
        if(!contextCurrent(tab,generation,serial,page))return;
        List<WebContextMenu.Option> options=WebContextMenu.options(link,image);
        if(options.isEmpty()){toast("Keine unterstützte HTTPS-Adresse");return;}
        String safeLink=WebContextMenu.target(link),safeImage=WebContextMenu.target(image);
        String title=safeLink==null||safeLink.equals(safeImage)?"Bild":safeImage==null?"Link":"Link und Bild";
        String linkHost=safeLink==null?null:Uri.parse(safeLink).getHost();
        String imageHost=safeImage==null?null:Uri.parse(safeImage).getHost();
        String hosts=linkHost==null?imageHost:imageHost==null||linkHost.equals(imageHost)?linkHost:linkHost+" · "+imageHost;
        if(hosts!=null&&!hosts.isEmpty())title+=" · "+hosts;
        String[] labels=new String[options.size()];for(int i=0;i<labels.length;i++)labels[i]=options.get(i).label;
        if(webContextDialog!=null)webContextDialog.dismiss();
        AlertDialog menu=new AlertDialog.Builder(this).setTitle(title).setItems(labels,(d,which)->{
            if(!contextCurrent(tab,generation,serial,page))return;
            WebContextMenu.Option option=options.get(which);d.dismiss();
            if(!MediaClassifier.https(option.url))return;
            switch(option.action){
                case OPEN:navigateTo(option.url);break;
                case NEW_TAB:openTab(option.url);break;
                case COPY:copyText(option.url);break;
                case SHARE:
                    Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,option.url);
                    try{startActivity(Intent.createChooser(send,"Adresse teilen"));}catch(RuntimeException e){toast("Teilen nicht verfügbar.");}
                    break;
                case DOWNLOAD:confirmDownload(option.url,null,option.mime,-1);break;
            }
        }).setNegativeButton("Abbrechen",null).create();
        menu.setOnDismissListener(d->{if(webContextDialog==menu)webContextDialog=null;});
        webContextDialog=menu;menu.show();
    }
    private void refreshDesktopButton(){
        if(desktopModeButton==null)return;
        boolean desktop=activeTab!=null&&activeTab.desktopMode;
        desktopModeButton.setEnabled(activeTab!=null);
        desktopModeButton.setSelected(desktop);
        desktopModeButton.setTextColor(desktop?ACCENT:TEXT);
        setIcon(desktopModeButton,"desktop",desktop?ACCENT:TEXT,23,true);
        desktopModeButton.setContentDescription(desktop?"Desktop-Modus deaktivieren":"Desktop-Modus aktivieren");
        if(Build.VERSION.SDK_INT>=30)desktopModeButton.setStateDescription(desktop?"Aktiv":"Inaktiv");
    }
    private void toggleDesktopMode(){
        BrowserTab tab=activeTab;
        if(tab==null||tab.closed||!browsing())return;
        tab.desktopMode=!tab.desktopMode;
        applyDisplaySettings(tab,tab.view);
        saveTabSession(true);refreshDesktopButton();setToolsExpanded(false);
        toast(tab.desktopMode?"Desktop-Modus aktiv":"Mobile Ansicht aktiv");
        if(MediaClassifier.https(tab.page))reloadCurrentPage();
    }
    private void applyDisplaySettings(BrowserTab tab,WebView view){
        WebSettings settings=view.getSettings();
        if(tab.mobileUserAgent==null)tab.mobileUserAgent=settings.getUserAgentString();
        settings.setUserAgentString(tab.desktopMode?BrowserDisplayPolicy.desktopUserAgent(tab.mobileUserAgent):tab.mobileUserAgent);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(tab.desktopMode);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        view.setInitialScale(0);
    }
    private void enablePageZoom(BrowserTab tab,WebView view){
        if(!closed&&!tab.closed&&!tab.restorePending)
            view.evaluateJavascript(BrowserDisplayPolicy.viewportScript(tab.desktopMode),null);
    }
    private WebView createWeb(final BrowserTab tab) {
        // Keep the WebView color-scheme consistent with system appearance.
        android.content.Context pageContext=new android.view.ContextThemeWrapper(this,pageDark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        WebView view=new WebView(pageContext);view.setBackgroundColor(pageDark?0xff202124:Color.WHITE);
        view.setOnScrollChangeListener((v,x,y,oldX,oldY)->onPageScroll(tab,y,oldY));
        WebSettings s=view.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        applyDisplaySettings(tab,view);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(true);s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(true);s.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(view,false);
        view.setOnTouchListener((v,event)->{
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN)webContextSerial++;
            if(event.getPointerCount()>1){webContextSerial++;v.getParent().requestDisallowInterceptTouchEvent(true);}
            return false;
        });
        view.setOnLongClickListener(v->handleWebLongPress(tab,view));
        view.setDownloadListener((url,agent,disposition,mime,length)->handler.post(()->{
            if(!closed&&!paused&&!tab.closed&&tab==activeTab)confirmDownload(url,disposition,mime,length);
        }));
        view.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onCreateWindow(WebView w,boolean dialog,boolean gesture,android.os.Message result){
                if(tab.closed||closed)return false;
                if(tab.guard.allowsPopup()){
                    if(tab!=activeTab||paused){recordBlocked(tab,null,"Pop-up im Hintergrund");return false;}
                    if(result==null||!(result.obj instanceof WebView.WebViewTransport))return false;
                    BrowserTab child=createTab(false);
                    if(child==null){recordBlocked(tab,null,"Tab-Limit");toast("Maximal "+MAX_TABS+" Tabs.");return false;}
                    child.popupSource=tab;child.popupEntry=recordNavigation(tab,null,"Pop-up",true);
                    selectTab(child);
                    ((WebView.WebViewTransport)result.obj).setWebView(child.view);
                    result.sendToTarget();
                    return true;
                }
                BlockedLog.Entry entry=recordBlocked(tab,null,"Pop-up");
                return capturePopup(tab,entry,result,gesture);
            }
            @Override public void onCloseWindow(WebView w){
                if(!closed&&!tab.closed)handler.post(()->{if(!closed&&!tab.closed)closeTab(tab);});
            }
            @Override public void onReceivedTitle(WebView w,String title){
                if(tab.closed||tab.restorePending)return;
                tab.title=title==null?"":title;saveTabSession(false);refreshTabs();
            }
            @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
            @Override public boolean onJsAlert(WebView v,String url,String message,JsResult result){if(vr!=null&&tab!=activeTab){result.cancel();return true;}nativeDialogMode();return false;}
            @Override public boolean onJsConfirm(WebView v,String url,String message,JsResult result){if(vr!=null&&tab!=activeTab){result.cancel();return true;}nativeDialogMode();return false;}
            @Override public boolean onJsPrompt(WebView v,String url,String message,String initial,JsPromptResult result){if(vr!=null&&tab!=activeTab){result.cancel();return true;}nativeDialogMode();return false;}
            @Override public void onGeolocationPermissionsShowPrompt(String o,GeolocationPermissions.Callback c){c.invoke(o,false,false);}
            @Override public void onShowCustomView(View v,CustomViewCallback c){
                if(tab!=activeTab||customView!=null){c.onCustomViewHidden();return;}
                closeNotchPopup();customView=v;customCallback=c;fullscreen.addView(v,new FrameLayout.LayoutParams(-1,-1));fullscreen.setVisibility(View.VISIBLE);fullscreen.bringToFront();
                setToolsExpanded(false);clearGlassBackdrops();applyEdgeLayout();updateSystemBars();
            }
            @Override public void onHideCustomView(){if(tab==activeTab)exitFullscreen();}
        });
        view.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){
                String url=req.getUrl().toString();
                if(!req.isForMainFrame())return !MediaClassifier.https(url);
                if(tab.restorePending)return true;
                if(tab.guard.allowsPopup()&&"about:blank".equals(url))return false;
                identifyOpenedPopup(tab,url);
                if(!tab.guard.allowMainFrame(url,req.isRedirect())){
                    if(exceptions.contains(url)){
                        recordNavigation(tab,url,"Weiterleitung",true);
                        tab.lastReportedUrl=url;authorizeNavigation(tab,url);return false;
                    }
                    recordBlocked(tab,url,"Weiterleitung");return true;
                }
                if(!tab.guard.documentMatches(url)){
                    recordNavigation(tab,url,req.isRedirect()?"Weiterleitung":"Seitenwechsel",true);
                    tab.lastReportedUrl=url;
                }
                return false;
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest req){
                WebResourceResponse blocked=interceptNetwork(req);
                if(blocked!=null)return blocked;
                String url=req.getUrl().toString();
                MediaClassifier.Kind kind=MediaClassifier.networkKind(url);
                final int g=tab.generation;
                if(kind!=null)handler.post(()->{
                    if(!closed&&!tab.closed&&g==tab.generation&&!tab.page.isEmpty()){
                        if(upsert(tab,url,kind,"Netzwerkanfrage",false)&&tab==activeTab)updateResults();
                    }
                });
                return null;
            }
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap favicon){
                if(tab.closed||tab.restorePending)return;
                if(tab.guard.allowsPopup()&&"about:blank".equals(url))return;
                identifyOpenedPopup(tab,url);
                if(!tab.guard.allowMainFrame(url,false)&&exceptions.contains(url)){
                    if(!url.equals(tab.lastReportedUrl))recordNavigation(tab,url,"Weiterleitung",true);
                    tab.lastReportedUrl=url;authorizeNavigation(tab,url);
                }
                boolean reported=url.equals(tab.lastReportedUrl);
                tab.lastReportedUrl="";
                if(!tab.guard.allowMainFrame(url,false)){
                    recordBlocked(tab,url,"Weiterleitung");w.stopLoading();
                    String restore=tab.guard.anchor();
                    if(!tab.recovering&&tab.guard.enabled()&&MediaClassifier.https(restore)){
                        tab.recovering=true;
                        handler.post(()->{if(!closed&&!tab.closed&&tab.recovering&&tab.guard.enabled()&&restore.equals(tab.guard.anchor()))w.loadUrl(restore);});
                    }
                    return;
                }
                if(!reported&&!tab.guard.documentMatches(url)&&!url.equals(tab.page))
                    recordNavigation(tab,url,"Seitenwechsel",true);
                if(tab==activeTab)cancelWebContext();
                if(blobCastTab==tab)stopBlobCast();
                tab.guard.started(url);tab.guard.setWebsiteProtection(websiteProtection.applies(url));tab.generation++;if(!url.equals(tab.page))tab.title="";tab.page=url;tab.items.clear();tab.hiddenOverlays=0;tab.preview=null;tab.themeHint=0;tab.pageBackground=0;saveTabSession(false);
                if(tab==activeTab){clearGlassBackdrops();collapseChrome(false);if(!address.hasFocus())address.setText(url);updateResults();refreshControls();}
                refreshTabs();
            }
            @Override public void doUpdateVisitedHistory(WebView w,String url,boolean reload){
                if(tab.closed||tab.restorePending||!MediaClassifier.https(url)||!tab.guard.allowMainFrame(url,false))return;
                tab.guard.visited(url);tab.guard.setWebsiteProtection(websiteProtection.applies(url));tab.page=url;saveTabSession(false);
                if(tab==activeTab){if(!address.hasFocus())address.setText(url);refreshControls();}
            }
            @Override public void onPageCommitVisible(WebView w,String url){
                if(!tab.closed&&!tab.restorePending&&tab.guard.allowMainFrame(url,false)){enablePageZoom(tab,w);scanOverlays(tab);}
            }
            @Override public void onPageFinished(WebView w,String url){
                if(tab.closed||tab.restorePending)return;
                if(MediaClassifier.https(url)&&tab.guard.allowMainFrame(url,false)){
                    enablePageZoom(tab,w);
                    tab.guard.finished(url);tab.guard.setWebsiteProtection(websiteProtection.applies(url));tab.recovering=false;tab.page=url;saveTabSession(false);
                    if(tab!=activeTab)scanOverlays(tab);
                    if(tab==activeTab){if(!address.hasFocus())address.setText(url);scan();readPageTint(tab);}
                }
                if(tab==activeTab){hideReloadIndicator();refreshControls();}refreshTabs();
            }
            @Override public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError err){
                if(r.isForMainFrame()&&tab==activeTab){hideReloadIndicator();toast("Seite konnte nicht geladen werden.");}
            }
        });
        return view;
    }

    // Never display or load the popup itself. Resolve only its reported URL in a
    // networkless probe. A real internal link can be followed in the original tab
    // if the protection setting allows it; explicit site exceptions still work.
    private boolean capturePopup(BrowserTab tab,BlockedLog.Entry entry,android.os.Message result,boolean userGesture){
        if(closed||popupProbes.size()>=MAX_PROBES||result==null||!(result.obj instanceof WebView.WebViewTransport))return false;
        final String source=tab.page;
        final int sourceGeneration=tab.generation;
        WebView probe=new WebView(this);
        WebSettings settings=probe.getSettings();
        settings.setJavaScriptEnabled(false);settings.setBlockNetworkLoads(true);settings.setDomStorageEnabled(false);
        settings.setAllowFileAccess(false);settings.setAllowContentAccess(false);settings.setCacheMode(WebSettings.LOAD_NO_CACHE);
        settings.setSupportMultipleWindows(false);settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);settings.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(probe,false);
        probe.setVisibility(View.GONE);popupProbes.add(probe);
        webContainer.addView(probe,new FrameLayout.LayoutParams(1,1));
        probe.setWebChromeClient(new WebChromeClient(){
            @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
            @Override public boolean onCreateWindow(WebView w,boolean d,boolean g,android.os.Message m){return false;}
        });
        probe.setWebViewClient(new WebViewClient(){
            private void capture(String url){
                if(MediaClassifier.https(url))handler.post(()->{
                    if(!closed&&!tab.closed&&popupProbes.contains(probe)){
                        tab.log.identify(entry,url);
                        disposeProbe(probe);
                        // A delayed probe must not navigate after a tab/page switch.
                        boolean current=tab==activeTab&&!paused&&browsing()&&!immersive()
                            &&tab.generation==sourceGeneration&&source.equals(tab.page);
                        if(current&&tab.guard.allowCapturedInternal(source,url,userGesture)){
                            tab.log.markAllowed(entry);
                            refreshControls();refreshLog(tab);
                            navigateTo(url);
                        }else if(current&&exceptions.contains(url)&&tabs.size()<MAX_TABS){
                            tab.log.markAllowed(entry);
                            refreshControls();refreshLog(tab);
                            openTab(url);
                        }else refreshLog(tab);
                    }
                });
            }
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){
                String url=req.getUrl().toString();
                // A blank placeholder can be assigned a URL by the originating page.
                if(req.isForMainFrame()&&"about:blank".equals(url))return false;
                if(req.isForMainFrame())capture(url);return true;
            }
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap favicon){
                if(popupProbes.contains(probe)&&MediaClassifier.https(url)){capture(url);w.stopLoading();}
            }
            @Override public void onReceivedError(WebView w,WebResourceRequest req,WebResourceError error){
                // Some WebView versions report a locally blocked initial request only here.
                if(req.isForMainFrame())capture(req.getUrl().toString());
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest req){
                if(req.isForMainFrame())capture(req.getUrl().toString());
                return new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0]));
            }
        });
        ((WebView.WebViewTransport)result.obj).setWebView(probe);result.sendToTarget();
        handler.postDelayed(()->disposeProbe(probe),1800);
        return true;
    }

    private void disposeProbe(WebView probe){
        if(!popupProbes.remove(probe))return;
        webContainer.removeView(probe);
        probe.stopLoading();probe.destroy();
    }

    private void identifyOpenedPopup(BrowserTab tab,String url){
        if(tab.popupSource==null||tab.popupEntry==null||!MediaClassifier.https(url))return;
        tab.popupSource.log.identify(tab.popupEntry,url);
        refreshLog(tab.popupSource);tab.popupSource=null;tab.popupEntry=null;
    }
    private BlockedLog.Entry recordBlocked(BrowserTab tab,String url,String reason){
        return recordNavigation(tab,url,reason,false);
    }
    private BlockedLog.Entry recordNavigation(BrowserTab tab,String url,String reason,boolean allowed){
        BlockedLog.Entry entry=tab.log.add(url,reason,allowed);
        if(tab==activeTab)refreshControls();refreshLog(tab);
        return entry;
    }
    private void loadNetworkSettings(){BlocklistUpdater.initialize(getApplicationContext());}
    private static void installNetworkWorkerFilter(){
        try{
            ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient(){
                @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest req){return interceptNetwork(req);}
            });
        }catch(RuntimeException e){android.util.Log.e("Downloader","Service-Worker-Filter nicht verfügbar",e);}
    }
    private static WebResourceResponse interceptNetwork(WebResourceRequest req){
        Uri url=req.getUrl();
        NetworkBlocker.Match blocked=NETWORK.match(url.getScheme(),url.getHost(),url.getPath());
        if(blocked==null)return null;
        NETWORK.record(blocked);
        boolean main=req.isForMainFrame();
        String body=main?"<!doctype html><html lang='de'><meta charset='utf-8'><meta name='viewport' content='width=device-width, initial-scale=1'><title>Netzwerkblocker</title><body style='background:#10161d;color:#ecf6fa;font:16px sans-serif;padding:24px'><h2>Durch Netzwerkblocker blockiert</h2><p>Halte im Schutzcenter „Werbe- &amp; Trackingschutz“ gedrückt, um Freigaben zu verwalten.</p></body></html>":"";
        java.util.Map<String,String> headers=new java.util.HashMap<>();
        headers.put("Cache-Control","no-store");headers.put("Content-Security-Policy","default-src 'none'; style-src 'unsafe-inline'");
        headers.put("X-Content-Type-Options","nosniff");
        return new WebResourceResponse(main?"text/html":"text/plain","UTF-8",403,"Blocked",headers,
            new ByteArrayInputStream(body.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
    }
    private void saveNetworkSettings(){
        getSharedPreferences("network_protection",MODE_PRIVATE).edit().putBoolean("enabled",NETWORK.enabled())
            .putStringSet("allowed_hosts",new HashSet<>(NETWORK.allowedHosts())).apply();
        refreshNetworkControls();
    }
    private void refreshNetworkControls(){
        long when=BlocklistUpdater.updatedAt();
        String date=when>0?new SimpleDateFormat("dd.MM.yy HH:mm",Locale.GERMANY).format(new Date(when)):"App-Stand";
        boolean running=BlocklistUpdater.running(),failed=BlocklistUpdater.failed();
        if(blocklistStatus!=null){
            String status=NETWORK.hostCount()+" Hosts · "+NETWORK.suffixCount()+" Domainregeln\nLetzte Aktualisierung: "+date;
            if(running)status+="\nAktualisierung läuft …";
            else if(failed)status+="\nLetzter Versuch fehlgeschlagen. Bisherige Liste bleibt aktiv.";
            blocklistStatus.setText(status);
        }
        if(blocklistUpdateButton!=null){blocklistUpdateButton.setEnabled(!running);blocklistUpdateButton.setText(running?"Aktualisierung läuft …":"Jetzt aktualisieren");}
    }
    private void showBlocklistSettings(){
        if(blocklistDialog!=null&&blocklistDialog.isShowing())return;
        LinearLayout box=vertical();box.setPadding(dp(22),dp(6),dp(22),dp(12));
        blocklistStatus=text("",14,TEXT,false);box.addView(blocklistStatus,new LinearLayout.LayoutParams(-1,-2));
        Switch auto=protectionToggle("Automatisch aktualisieren");
        auto.setChecked(BlocklistUpdater.automatic(this));
        box.addView(auto,new LinearLayout.LayoutParams(-1,dp(48)));
        auto.setOnCheckedChangeListener((v,enabled)->{
            BlocklistUpdater.setAutomatic(this,enabled);BlocklistUpdateJob.schedule(this,enabled);
            refreshNetworkControls();
        });
        TextView sources=text("Steven Black · AdAway · ca. alle 24 Stunden",12,MUTED,false);
        box.addView(sources,new LinearLayout.LayoutParams(-1,-2));
        blocklistUpdateButton=button("Jetzt aktualisieren",true);
        LinearLayout.LayoutParams action=new LinearLayout.LayoutParams(-1,dp(44));action.topMargin=dp(14);
        box.addView(blocklistUpdateButton,action);
        blocklistUpdateButton.setOnClickListener(v->{
            blocklistUpdateButton.setEnabled(false);blocklistUpdateButton.setText("Aktualisierung läuft …");
            BlocklistUpdater.refreshManually(getApplicationContext());
        });
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Blocklisten").setView(box).setNegativeButton("Schließen",null).create();
        blocklistDialog=dialog;
        dialog.setOnDismissListener(d->{if(blocklistDialog==dialog){blocklistDialog=null;blocklistStatus=null;blocklistUpdateButton=null;}});
        refreshNetworkControls();dialog.show();
    }
    private boolean networkAllowsDownload(String url){
        NetworkBlocker.Match m=NETWORK.matchUrl(url);
        if(m==null)return true;
        NETWORK.record(m);refreshNetworkControls();toast("Download durch Netzwerkblocker blockiert");return false;
    }
    private void showNetworkLog(){
        List<NetworkBlocker.Entry> entries=NETWORK.entries();
        String[] labels=new String[entries.size()];
        for(int i=0;i<labels.length;i++){
            NetworkBlocker.Entry e=entries.get(i);
            labels[i]=e.host+"\n"+e.count+" blockiert · "+e.reason+(NETWORK.isAllowed(e.host)?" · Freigegeben":"");
        }
        AlertDialog.Builder builder=new AlertDialog.Builder(this)
            .setNeutralButton("Freigaben",(d,w)->showNetworkExceptions())
            .setNegativeButton("Schließen",null).setPositiveButton("Leeren",(d,w)->{NETWORK.clear();refreshNetworkControls();showNetworkLog();});
        if(entries.isEmpty())builder.setMessage("Keine blockierten Netzwerkanfragen. "+NETWORK.hostCount()+" Hostregeln geladen.");
        else builder.setItems(labels,(d,i)->confirmNetworkException(entries.get(i).host,this::showNetworkLog));
        builder.show();
    }
    private void showNetworkExceptions(){
        ArrayList<String> hosts=new ArrayList<>(NETWORK.allowedHosts());java.util.Collections.sort(hosts);
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle("Netzwerk-Freigaben")
            .setNegativeButton("Zurück",(d,w)->showNetworkLog());
        if(hosts.isEmpty())builder.setMessage("Keine freigegebenen Hosts");
        else builder.setItems(hosts.toArray(new String[0]),(d,i)->confirmNetworkException(hosts.get(i),this::showNetworkExceptions));
        builder.show();
    }
    private void confirmNetworkException(String host,Runnable backToList){
        boolean allowed=NETWORK.isAllowed(host);
        new AlertDialog.Builder(this).setTitle(allowed?"Host wieder blockieren?":"Host freigeben?")
            .setMessage(host+(allowed?"\n\nDie Blockierregeln gelten wieder.":"\n\nAlle Anfragen an genau diesen Host werden vom Netzwerkblocker ausgenommen, auch in anderen Tabs."))
            .setNegativeButton("Abbrechen",(d,w)->backToList.run())
            .setPositiveButton(allowed?"Blockieren":"Freigeben",(d,w)->{
                if(allowed)NETWORK.revoke(host);else NETWORK.allow(host);
                saveNetworkSettings();toast("Seite bei Bedarf neu laden");backToList.run();
            }).show();
    }
    private void authorizeNavigation(BrowserTab tab,String url){
        tab.guard.setWebsiteProtection(websiteProtection.applies(url));
        tab.guard.authorize(url);
    }
    private void loadWebsiteProtection(){
        android.content.SharedPreferences p=getSharedPreferences("website_protection",MODE_PRIVATE);
        // Migrate the old common switch to an independent setting for every saved host.
        java.util.Set<String> hosts=p.getStringSet("hosts",new HashSet<String>());
        java.util.Set<String> active=p.getStringSet("active_hosts",null);
        boolean legacyEnabled=p.getBoolean("enabled",true);
        for(String host:hosts)websiteProtection.restore(host,active==null?legacyEnabled:active.contains(host));
    }
    private void saveWebsiteProtection(){saveWebsiteProtection(true);}
    private void saveWebsiteProtection(boolean refreshList){
        getSharedPreferences("website_protection",MODE_PRIVATE).edit()
            .remove("enabled")
            .putStringSet("hosts",new HashSet<>(websiteProtection.snapshot()))
            .putStringSet("active_hosts",new HashSet<>(websiteProtection.activeSnapshot())).apply();
        for(BrowserTab tab:tabs)if(!tab.closed)
            tab.guard.setWebsiteProtection(websiteProtection.applies(tab.guard.anchor()));
        if(refreshList&&siteAdapter!=null)siteAdapter.notifyDataSetChanged();
        refreshControls();
    }
    private void loadExceptions(){
        for(String key:getSharedPreferences("site_exceptions",MODE_PRIVATE).getStringSet("hosts",new HashSet<String>()))
            exceptions.restore(key);
    }
    private void saveExceptions(){
        getSharedPreferences("site_exceptions",MODE_PRIVATE).edit().putStringSet("hosts",new HashSet<>(exceptions.snapshot())).apply();
        if(loggedTab!=null)refreshLog(loggedTab);
        if(grantedAdapter!=null)grantedAdapter.notifyDataSetChanged();
    }
    private void confirmException(String url){
        String key=SiteExceptions.key(url);
        if(key==null)return;
        if(exceptions.contains(url)){
            exceptions.revoke(url);saveExceptions();toast("Website wieder blockiert");return;
        }
        new AlertDialog.Builder(this).setTitle("Website freigeben?")
            .setMessage(key+"\n\nAlle HTTPS-Adressen dieser Website werden künftig als Ausnahme zugelassen, auch bei aktivem Seitenschutz.")
            .setNegativeButton("Abbrechen",null).setPositiveButton("Freigeben",(d,w)->{
                exceptions.allow(url);saveExceptions();toast("Website entblockt");
            }).show();
    }
    private void refreshLog(BrowserTab tab){
        if(loggedTab!=tab||tab==null)return;
        if(navigationLogTitle!=null)navigationLogTitle.setText("Blockierte Seitenwechsel • "+tab.log.blockedCount());
        if(logAdapter!=null)logAdapter.notifyDataSetChanged();
    }
    private Switch protectionToggle(String title){
        Switch s=new Switch(this);s.setText(title);s.setTextSize(14);s.setTextColor(TEXT);
        s.setPadding(dp(2),0,dp(4),0);s.setShowText(false);
        int[][] states={{android.R.attr.state_checked},{}};s.setThumbTintList(new ColorStateList(states,new int[]{ACCENT,MUTED}));
        s.setTrackTintList(new ColorStateList(states,new int[]{LiquidPalette.withAlpha(ACCENT,142),BORDER}));
        return s;
    }
    private void refreshProtectionSwitches(BrowserTab tab){
        if(loggedTab!=tab||protectionSwitch==null)return;
        bindingProtection=true;
        protectionSwitch.setChecked(tab.guard.enabled());
        protectionSwitch.setEnabled(!tab.guard.websiteProtected());
        protectionSwitch.setAlpha(tab.guard.websiteProtected()?.65f:1f);
        if(activateSiteButton!=null){
            boolean active=websiteProtection.applies(tab.page);
            String label=active?"Für diese Website aktiviert":"Für diese Website aktivieren";
            if(!label.contentEquals(activateSiteButton.getText()))activateSiteButton.setText(label);
            activateSiteButton.setEnabled(!active&&SiteExceptions.key(tab.page)!=null);
            activateSiteButton.setAlpha(activateSiteButton.isEnabled()?1f:.65f);
        }
        internalSwitch.setChecked(tab.guard.internalBlocked());internalSwitch.setEnabled(tab.guard.enabled());internalSwitch.setAlpha(tab.guard.enabled()?1f:.45f);
        overlaySwitch.setChecked(tab.overlayProtection);overlaySwitch.setEnabled(!overlayScript.isEmpty());
        overlaySwitch.setText("Adblocker (Ausblenden)"+(tab.overlayProtection&&tab.hiddenOverlays>0?" • "+tab.hiddenOverlays:""));
        if(networkSwitch!=null)networkSwitch.setChecked(NETWORK.enabled());
        refreshNetworkControls();
        if(navigationLogTitle!=null){
            String label="Blockierte Seitenwechsel • "+tab.log.blockedCount();
            if(!label.contentEquals(navigationLogTitle.getText()))navigationLogTitle.setText(label);
        }
        bindingProtection=false;
    }
    private void showLog(BrowserTab tab){
        if(closed||tab==null||tab.closed||!browsing()||immersive()||notchBubble==null)return;
        if(protectionOpen&&loggedTab==tab)return;
        boolean alreadyOpen=notchOpen();
        if(libraryOpen){libraryOpen=false;handler.removeCallbacks(downloadPoll);}
        if(protectionOpen)releaseProtection();
        protectionOpen=true;loggedTab=tab;
        protectionPage.removeAllViews();grantedOpen=false;
        protectionBody=new LinearLayout(this){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                // ScrollView supplies an unrestricted height on its first pass; the
                // weighted list needs a definite height to keep the controls below it.
                ViewGroup.LayoutParams params=getLayoutParams();
                int desired=params!=null&&params.height>0?params.height:dp(420);
                super.onMeasure(widthSpec,View.MeasureSpec.makeMeasureSpec(desired,View.MeasureSpec.EXACTLY));
            }
        };
        protectionBody.setOrientation(LinearLayout.VERTICAL);
        protectionBody.setPadding(dp(2),dp(4),dp(2),dp(4));
        LinearLayout body=protectionBody;
        protectionHome=new ScrollView(this);protectionHome.setFillViewport(true);
        protectionHome.setVerticalScrollBarEnabled(false);
        protectionHome.addView(body,new ScrollView.LayoutParams(-1,dp(420)));
        protectionPage.addView(protectionHome,new FrameLayout.LayoutParams(-1,-1));
        blockedCard=new ProtectionFoldCard(this,dp(4),dp(38)+dp(3));blockedCard.setPadding(dp(10),dp(8),dp(10),dp(8));
        blockedCard.setBackground(glass(glassTint(92),24,true,false));
        blockedCard.setClipChildren(true);blockedCard.setClipToPadding(true);
        body.addView(blockedCard,new LinearLayout.LayoutParams(-1,dp(56)));
        LinearLayout logHeader=blockedHeader=horizontal();logHeader.setGravity(Gravity.CENTER_VERTICAL);logHeader.setMinimumHeight(dp(40));
        navigationLogTitle=text("Blockierte Seitenwechsel • "+tab.log.blockedCount(),14,TEXT,true);
        logHeader.addView(navigationLogTitle,new LinearLayout.LayoutParams(0,-2,1));
        Button clear=button("Leeren",false);clear.setTextSize(12);clear.setTextColor(MUTED);clear.setPadding(0,0,0,0);
        // Plain text action, no persistent glass background.
        clear.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(LiquidPalette.withAlpha(TEXT,30)),null,shape(Color.WHITE,0,16)));
        clear.setOnClickListener(v->{if(!blockedLogExpanded||blockedFoldAnimator!=null||grantedOpen)return;tab.log.clear();refreshControls();refreshLog(tab);});
        LinearLayout logActions=horizontal();logActions.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);logActions.setMinimumHeight(dp(40));
        blockedFooterAction=new FrameLayout(this);
        blockedFooterAction.addView(clear,new FrameLayout.LayoutParams(-1,-1));
        logActions.addView(blockedFooterAction,new LinearLayout.LayoutParams(dp(52),dp(40)));
        blockedDisclosure=iconButton("down","Blockierte Seitenwechsel umschalten",19);
        blockedDisclosure.setBackground(glass(glassTint(90),18,true,false));
        blockedDisclosure.setOnClickListener(v->toggleBlockedLog());
        LinearLayout.LayoutParams toggleParams=new LinearLayout.LayoutParams(dp(38),dp(36));toggleParams.leftMargin=dp(3);
        logActions.addView(blockedDisclosure,toggleParams);
        updateBlockedDisclosure();
        setDisclosureAngle(blockedDisclosure,blockedLogExpanded?180f:0f);
        final TextView logTitle=navigationLogTitle;
        View.OnLayoutChangeListener alignHeading=(v,l,t,r,b,ol,ot,or,ob)->{
            if(logTitle.getBaseline()<0)return;
            android.graphics.Rect glyph=new android.graphics.Rect();
            logTitle.getPaint().getTextBounds("B",0,1,glyph);
            float centerY=logHeader.getTop()+logTitle.getTop()+logTitle.getBaseline()+glyph.exactCenterY();
            float centerX=logHeader.getLeft()+logTitle.getLeft()+glyph.exactCenterX();
            int inset=BrowserChromePolicy.diagonalHeadingInset(centerY,centerX);
            if(logTitle.getPaddingLeft()!=inset)logTitle.setPadding(inset,0,0,0);
            if(blockedFoldAnimator==null)layoutProtectionLayers();
        };
        logHeader.addOnLayoutChangeListener(alignHeading);logTitle.addOnLayoutChangeListener(alignHeading);
        ListView list=protectionList=new ListView(this);
        list.setDivider(new android.graphics.drawable.ColorDrawable(LiquidPalette.withAlpha(BORDER,130)));
        list.setDividerHeight(dp(1));list.setNestedScrollingEnabled(true);
        list.setPadding(0,dp(5),0,dp(5));list.setClipToPadding(false);
        logAdapter=new BaseAdapter(){
            private List<BlockedLog.Entry> entries=blockedEntries();
            private List<BlockedLog.Entry> blockedEntries(){
                List<BlockedLog.Entry> out=new ArrayList<>();
                // BlockedLog snapshots already run newest to oldest.
                for(BlockedLog.Entry e:tab.log.snapshot())if(!e.allowed())out.add(e);
                return out;
            }
            @Override public void notifyDataSetChanged(){entries=blockedEntries();super.notifyDataSetChanged();}
            @Override public boolean areAllItemsEnabled(){return false;}
            public int getCount(){return Math.max(1,entries.size());}
            public Object getItem(int p){return entries.isEmpty()?null:entries.get(p);}
            public long getItemId(int p){return p;}
            @Override public boolean isEnabled(int p){return !entries.isEmpty()&&entries.get(p).openable();}
            public View getView(int p,View old,ViewGroup parent){
                if(entries.isEmpty()){
                    TextView empty=text("Keine blockierten Seitenwechsel",13,MUTED,false);
                    empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(18),0,dp(18));return empty;
                }
                BlockedLog.Entry e=entries.get(p);
                LinearLayout row=horizontal();row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(2),dp(8),0,dp(8));
                LinearLayout info=vertical();
                TextView url=text(e.url==null?"Zieladresse nicht verfügbar":e.url,13,TEXT,false);
                url.setMaxLines(3);url.setEllipsize(android.text.TextUtils.TruncateAt.END);
                info.addView(url);
                TextView meta=text(e.reason+" · "+new SimpleDateFormat("HH:mm:ss",Locale.GERMANY).format(new Date(e.time)),11,MUTED,false);
                meta.setMaxLines(1);meta.setEllipsize(android.text.TextUtils.TruncateAt.END);info.addView(meta);
                row.addView(info,new LinearLayout.LayoutParams(0,-2,1));
                boolean exempt=exceptions.contains(e.url);
                Button change=button(exempt?"Blocken":"Freigeben",false);
                change.setTextColor(exempt?WARN_TEXT:ACCENT);change.setTextSize(12);
                change.setFocusable(false);change.setEnabled(e.openable());
                change.setAlpha(e.openable()?1f:.35f);
                change.setContentDescription((exempt?"Blocken: ":"Freigeben: ")+(e.url==null?"Unbekannte Zieladresse":e.url));
                change.setOnClickListener(v->{if(protectionOpen&&loggedTab==tab&&e.openable()){
                    if(!exceptions.contains(e.url))nativeDialogMode();
                    confirmException(e.url);
                }});
                LinearLayout.LayoutParams action=new LinearLayout.LayoutParams(dp(79),dp(36));action.leftMargin=dp(6);
                row.addView(change,action);
                return row;
            }
        };
        list.setAdapter(logAdapter);
        list.setOnItemClickListener((parent,row,pos,id)->{
            Object item=parent.getItemAtPosition(pos);
            if(item instanceof BlockedLog.Entry)showBlockedLinkActions((BlockedLog.Entry)item,tab);
        });
        blockedDetails=vertical();blockedDetails.setClipChildren(true);blockedDetails.setClipToPadding(true);
        blockedCard.setSections(logHeader,blockedDetails,logActions);
        blockedDetails.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        grantedButton=button("Freigegeben",false);
        grantedButton.setOnClickListener(v->openGrantedOverlay(v));
        blockedDetails.addView(grantedButton,new LinearLayout.LayoutParams(-1,dp(40)));
        blockedDetails.setVisibility(blockedLogExpanded?View.VISIBLE:View.GONE);
        blockedDetails.setImportantForAccessibility(blockedLogExpanded?View.IMPORTANT_FOR_ACCESSIBILITY_AUTO:View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        buildWebsiteProtectionCard(body);
        // Group the settings as an independently faded layer, without changing their layout.
        protectionSettings=vertical();
        body.addView(protectionSettings,new LinearLayout.LayoutParams(-1,-2));
        View divider=new View(this);divider.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,dp(1));line.setMargins(0,dp(12),0,dp(6));protectionSettings.addView(divider,line);
        protectionSwitch=protectionToggle("Seitenschutz");
        internalSwitch=protectionToggle("Interne Seitenwechsel blockieren");
        overlaySwitch=protectionToggle("Adblocker (Ausblenden)");
        networkSwitch=protectionToggle("Werbe- & Trackingschutz");
        networkSwitch.setOnLongClickListener(v->{
            nativeDialogMode();
            new AlertDialog.Builder(this).setTitle("Werbe- & Trackingschutz")
                .setItems(new String[]{"Netzwerkprotokoll","Blocklisten"},(d,i)->{if(i==0)showNetworkLog();else showBlocklistSettings();})
                .setNegativeButton("Schließen",null).show();
            return true;
        });
        for(Switch sw:new Switch[]{protectionSwitch,internalSwitch,overlaySwitch,networkSwitch})protectionSettings.addView(sw,new LinearLayout.LayoutParams(-1,dp(45)));
        networkSwitch.setOnCheckedChangeListener((v,enabled)->{
            if(bindingProtection)return;NETWORK.setEnabled(enabled);saveNetworkSettings();toast("Seite bei Bedarf neu laden");
        });
        protectionSwitch.setOnCheckedChangeListener((v,enabled)->{
            if(bindingProtection||tab.closed||tab.guard.websiteProtected())return;tab.guard.setEnabled(enabled,tab.page);tab.recovering=false;saveTabSession(false);refreshControls();
        });
        internalSwitch.setOnCheckedChangeListener((v,enabled)->{
            if(bindingProtection||tab.closed)return;tab.guard.setInternalBlocked(enabled,tab.page);tab.recovering=false;saveTabSession(false);refreshControls();
        });
        overlaySwitch.setOnCheckedChangeListener((v,enabled)->{
            if(bindingProtection||tab.closed)return;tab.overlayProtection=enabled;saveTabSession(false);
            if(!enabled)tab.hiddenOverlays=0;refreshProtectionSwitches(tab);scanOverlays(tab);
        });
        refreshProtectionSwitches(tab);
        finishProtectionActions();
        applyProtectionFocus(siteLogExpanded?1f:0f,blockedLogExpanded?1f:0f);
        buildGrantedOverlay();
        layoutProtectionLayers();
        openNotchPopup(true,alreadyOpen);
    }
    private void showBlockedLinkActions(BlockedLog.Entry e,BrowserTab tab){
        if(!e.openable()||!protectionOpen||loggedTab!=tab||grantedOpen)return;
        nativeDialogMode();
        String url=e.url;
        new AlertDialog.Builder(this).setTitle(url)
            .setItems(new String[]{"In neuem Tab öffnen","Link kopieren"},(d,which)->{
                if(which==0)new AlertDialog.Builder(this).setTitle("In neuem Tab öffnen?").setMessage(url)
                    .setNegativeButton("Abbrechen",null).setPositiveButton("Öffnen",(confirm,w)->{
                        if(tabs.size()>=MAX_TABS){toast("Maximal "+MAX_TABS+" Tabs.");return;}
                        closeNotchPopup();openTab(url);
                    }).show();
                else copyText(url);
            }).show();
    }
    private void buildGrantedOverlay(){
        grantedScrim=new View(this);
        grantedScrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        grantedScrim.setOnClickListener(v->closeGrantedOverlay(true));
        protectionPage.addView(grantedScrim,new FrameLayout.LayoutParams(-1,-1));
        grantedScrim.setVisibility(View.GONE);
        grantedOverlay=vertical();grantedOverlay.setClickable(true);grantedOverlay.setElevation(dp(3));
        grantedOverlay.setPadding(dp(12),dp(10),dp(12),dp(10));
        grantedOverlay.setBackground(glass(glassTint(202),26,true,false));
        FrameLayout.LayoutParams panel=new FrameLayout.LayoutParams(-1,dp(340),Gravity.CENTER);
        panel.leftMargin=dp(8);panel.rightMargin=dp(8);
        protectionPage.addView(grantedOverlay,panel);
        LinearLayout header=horizontal();header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(text("Freigegeben",16,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
        Button x=iconButton("close","Freigegebene Websites schließen",20);
        x.setBackground(glass(glassTint(90),19,true,false));x.setOnClickListener(v->closeGrantedOverlay(true));
        header.addView(x,new LinearLayout.LayoutParams(dp(44),dp(36)));
        grantedOverlay.addView(header,new LinearLayout.LayoutParams(-1,dp(40)));
        grantedList=new ListView(this);
        grantedList.setDivider(new android.graphics.drawable.ColorDrawable(LiquidPalette.withAlpha(BORDER,130)));
        grantedList.setDividerHeight(dp(1));grantedList.setPadding(0,dp(4),0,0);
        grantedAdapter=new BaseAdapter(){
            private ArrayList<String> hosts=freedHosts();
            private ArrayList<String> freedHosts(){
                ArrayList<String> all=new ArrayList<>(exceptions.snapshot());
                java.util.Collections.sort(all);return all;
            }
            @Override public void notifyDataSetChanged(){hosts=freedHosts();super.notifyDataSetChanged();}
            public int getCount(){return Math.max(1,hosts.size());}
            public Object getItem(int p){return hosts.isEmpty()?null:hosts.get(p);}
            public long getItemId(int p){return p;}
            @Override public boolean areAllItemsEnabled(){return false;}
            @Override public boolean isEnabled(int p){return !hosts.isEmpty();}
            public View getView(int p,View old,ViewGroup parent){
                if(hosts.isEmpty()){
                    TextView empty=text("Keine freigegebenen Websites",13,MUTED,false);
                    empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(18),0,dp(18));return empty;
                }
                String host=hosts.get(p);
                LinearLayout row=horizontal();row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(0,dp(7),0,dp(7));
                TextView name=text(host,14,TEXT,false);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
                Button block=button("Blocken",false);block.setTextSize(12);block.setTextColor(WARN_TEXT);
                block.setFocusable(false);block.setContentDescription("Blocken: "+host);
                block.setOnClickListener(v->{if(grantedOpen&&exceptions.revoke("https://"+host)){
                    saveExceptions();toast("Website wieder blockiert");
                }});
                LinearLayout.LayoutParams action=new LinearLayout.LayoutParams(dp(79),dp(36));action.leftMargin=dp(6);row.addView(block,action);
                return row;
            }
        };
        grantedList.setAdapter(grantedAdapter);
        grantedOverlay.addView(grantedList,new LinearLayout.LayoutParams(-1,0,1));
        grantedOverlay.setVisibility(View.GONE);
    }
    private void buildWebsiteProtectionCard(LinearLayout body){
        siteCard=new ProtectionFoldCard(this,dp(4),dp(38)+dp(3));siteCard.setPadding(dp(10),dp(8),dp(10),dp(8));
        siteCard.setBackground(glass(glassTint(92),24,true,false));
        siteCard.setClipChildren(true);siteCard.setClipToPadding(true);
        LinearLayout.LayoutParams cardParams=new LinearLayout.LayoutParams(-1,dp(56));cardParams.topMargin=dp(6);
        body.addView(siteCard,cardParams);
        siteHeader=horizontal();siteHeader.setGravity(Gravity.CENTER_VERTICAL);siteHeader.setMinimumHeight(dp(40));
        TextView heading=text("Websitespezifischer Seitenschutz",14,TEXT,true);
        siteHeader.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout siteActions=horizontal();siteActions.setMinimumHeight(dp(40));siteActions.setGravity(Gravity.CENTER_VERTICAL|Gravity.RIGHT);
        siteDisclosure=iconButton("down","Websitespezifischen Seitenschutz umschalten",19);
        siteDisclosure.setBackground(glass(glassTint(90),18,true,false));
        LinearLayout.LayoutParams toggleParams=new LinearLayout.LayoutParams(dp(38),dp(36));toggleParams.leftMargin=dp(3);
        siteActions.addView(siteDisclosure,toggleParams);
        siteDisclosure.setOnClickListener(v->toggleProtectionCard(false));
        View.OnLayoutChangeListener alignHeading=(v,l,t,r,b,ol,ot,or,ob)->{
            if(heading.getBaseline()<0)return;
            android.graphics.Rect glyph=new android.graphics.Rect();
            heading.getPaint().getTextBounds("W",0,1,glyph);
            float cy=siteHeader.getTop()+heading.getTop()+heading.getBaseline()+glyph.exactCenterY();
            int inset=BrowserChromePolicy.diagonalHeadingInset(cy,siteHeader.getLeft()+heading.getLeft()+glyph.exactCenterX());
            if(heading.getPaddingLeft()!=inset)heading.setPadding(inset,0,0,0);
            if(blockedFoldAnimator==null)layoutProtectionLayers();
        };
        siteHeader.addOnLayoutChangeListener(alignHeading);heading.addOnLayoutChangeListener(alignHeading);
        siteDetails=vertical();siteDetails.setClipChildren(true);siteDetails.setClipToPadding(true);
        siteCard.setSections(siteHeader,siteDetails,siteActions);
        ListView sites=new ListView(this);sites.setDivider(new android.graphics.drawable.ColorDrawable(LiquidPalette.withAlpha(BORDER,130)));
        sites.setDividerHeight(dp(1));sites.setNestedScrollingEnabled(true);
        sites.setPadding(0,dp(5),0,dp(5));sites.setClipToPadding(false);
        siteAdapter=new BaseAdapter(){
            private List<String> hosts=websiteProtection.snapshot();
            @Override public void notifyDataSetChanged(){hosts=websiteProtection.snapshot();super.notifyDataSetChanged();}
            public int getCount(){return Math.max(1,hosts.size());}
            public Object getItem(int p){return hosts.isEmpty()?null:hosts.get(p);}
            public long getItemId(int p){return p;}
            @Override public boolean areAllItemsEnabled(){return false;}
            @Override public boolean isEnabled(int p){return !hosts.isEmpty();}
            public View getView(int p,View old,ViewGroup parent){
                if(hosts.isEmpty()){
                    TextView empty=text("Keine Websites gespeichert",13,MUTED,false);
                    empty.setGravity(Gravity.CENTER);empty.setPadding(0,dp(18),0,dp(18));return empty;
                }
                String host=hosts.get(p);
                LinearLayout row=horizontal();row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(2),dp(7),0,dp(7));
                TextView name=text(host,14,TEXT,false);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
                row.addView(name,new LinearLayout.LayoutParams(0,-2,1));
                Button remove=button("Entfernen",false);remove.setTextColor(WARN_TEXT);remove.setTextSize(12);remove.setFocusable(false);
                remove.setContentDescription("Entfernen: "+host);
                remove.setOnClickListener(v->{if(protectionOpen&&websiteProtection.remove(host))saveWebsiteProtection();});
                LinearLayout.LayoutParams action=new LinearLayout.LayoutParams(dp(78),dp(36));action.leftMargin=dp(4);row.addView(remove,action);
                Switch sw=protectionToggle("");sw.setFocusable(false);
                sw.setChecked(websiteProtection.applies("https://"+host));
                sw.setContentDescription("Seitenschutz für "+host);
                sw.setOnCheckedChangeListener((v,enabled)->{
                    if(!protectionOpen||grantedOpen||!websiteProtection.contains("https://"+host))return;
                    if(websiteProtection.setEnabled(host,enabled))saveWebsiteProtection(false);
                });
                LinearLayout.LayoutParams switchParams=new LinearLayout.LayoutParams(-2,dp(40));switchParams.leftMargin=dp(6);
                row.addView(sw,switchParams);
                return row;
            }
        };
        sites.setAdapter(siteAdapter);
        siteDetails.addView(sites,new LinearLayout.LayoutParams(-1,0,1));
        activateSiteButton=button("Für diese Website aktivieren",false);
        activateSiteButton.setTextSize(13);activateSiteButton.setSingleLine(false);activateSiteButton.setMaxLines(2);
        activateSiteButton.setOnClickListener(v->{
            BrowserTab tab=loggedTab;
            if(!protectionOpen||grantedOpen||!siteLogExpanded||blockedFoldAnimator!=null||tab==null||tab.closed||SiteExceptions.key(tab.page)==null)return;
            if(websiteProtection.add(tab.page))saveWebsiteProtection();
        });
        siteFooterAction=new FrameLayout(this);
        siteFooterAction.addView(activateSiteButton,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout.LayoutParams activateParams=new LinearLayout.LayoutParams(0,dp(36),1);
        siteActions.addView(siteFooterAction,0,activateParams);
        updateSiteDisclosure();setDisclosureAngle(siteDisclosure,siteLogExpanded?180f:0f);
        finishCardDetails(siteDetails,siteLogExpanded);
    }
    private void updateSiteDisclosure(){
        if(siteDisclosure==null)return;
        siteDisclosure.setContentDescription(siteLogExpanded?"Websitespezifischen Seitenschutz einklappen":"Websitespezifischen Seitenschutz ausklappen");
        if(Build.VERSION.SDK_INT>=30)siteDisclosure.setStateDescription(siteLogExpanded?"Ausgeklappt":"Eingeklappt");
    }
    private void updateBlockedDisclosure(){
        if(blockedDisclosure==null)return;
        blockedDisclosure.setContentDescription(blockedLogExpanded?"Blockierte Seitenwechsel einklappen":"Blockierte Seitenwechsel ausklappen");
        if(Build.VERSION.SDK_INT>=30)blockedDisclosure.setStateDescription(blockedLogExpanded?"Ausgeklappt":"Eingeklappt");
    }
    private void setDisclosureAngle(Button button,float degrees){
        if(button instanceof IconOnlyButton)((IconOnlyButton)button).setIconRotation(degrees);
    }
    private float disclosureAngle(Button button){
        return button instanceof IconOnlyButton?((IconOnlyButton)button).iconRotation():0f;
    }
    private void finishDisclosureAngles(){
        setDisclosureAngle(blockedDisclosure,blockedLogExpanded?180f:0f);
        setDisclosureAngle(siteDisclosure,siteLogExpanded?180f:0f);
    }
    private int cardHeaderHeight(ViewGroup card,LinearLayout header){
        if(card==null||header==null)return dp(56);
        return Math.max(dp(40),header.getMeasuredHeight())+card.getPaddingTop()+card.getPaddingBottom();
    }
    private int protectionOtherHeight(){
        // The fixed rows below the cards retain their exact dimensions. Include
        // both the body padding and the gap between the two disclosure cards.
        return dp(4)*2+dp(6)+dp(1)+dp(12)+dp(6)+4*dp(45);
    }
    private int[] protectionTargets(){
        return BrowserChromePolicy.protectionCardHeights(protectionPage.getHeight(),protectionOtherHeight(),
            cardHeaderHeight(blockedCard,blockedHeader),cardHeaderHeight(siteCard,siteHeader),
            // Reserve an additional bottom action row and breathing room for each open list.
            dp(40)+dp(72)+dp(40)+dp(4),dp(84)+dp(40)+dp(4),blockedLogExpanded,siteLogExpanded);
    }
    private void setProtectionHeights(int a,int b,int total){
        if(blockedCard==null||siteCard==null||protectionBody==null)return;
        for(View v:new View[]{blockedCard,siteCard,protectionBody}){
            int h=v==blockedCard?a:v==siteCard?b:total;
            ViewGroup.LayoutParams lp=v.getLayoutParams();
            if(lp.height!=h){lp.height=h;v.setLayoutParams(lp);}
        }
    }
    private void finishCardDetails(View details,boolean expanded){
        if(details==null)return;
        details.setVisibility(expanded?View.VISIBLE:View.GONE);details.setAlpha(1f);
        details.setImportantForAccessibility(expanded?View.IMPORTANT_FOR_ACCESSIBILITY_AUTO:View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }
    private void setProtectionActionAlpha(View action,float alpha){
        if(action==null)return;
        action.setAlpha(alpha);action.setVisibility(alpha>0f?View.VISIBLE:View.INVISIBLE);
        action.setImportantForAccessibility(alpha>0f?View.IMPORTANT_FOR_ACCESSIBILITY_AUTO:View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }
    private void finishProtectionActions(){
        setProtectionActionAlpha(blockedFooterAction,blockedLogExpanded?1f:0f);
        setProtectionActionAlpha(siteFooterAction,siteLogExpanded?1f:0f);
    }
    private void refreshProtectionDismissOpacity(){
        if(notchDismiss!=null)notchDismiss.setAlpha(BrowserChromePolicy.grantedBackdropAlpha(grantedProgress)
            *BrowserChromePolicy.protectionInactiveAlpha(BrowserChromePolicy.protectionFocusProgress(blockedFocusDim,siteFocusDim)));
    }
    private void applyFocusBlur(View view,Api31ViewBlur blur,float progress,float density){
        if(view!=null)blur.apply(view,view.isHardwareAccelerated()?BrowserChromePolicy.protectionBlurStep(progress):0,density);
    }
    private void applyProtectionFocus(float dimA,float dimB){
        blockedFocusDim=dimA;siteFocusDim=dimB;
        float focus=BrowserChromePolicy.protectionFocusProgress(dimA,dimB);
        if(notchSurface!=null)notchSurface.setAlpha(BrowserChromePolicy.protectionSurfaceAlpha(focus));
        if(protectionSettings!=null)protectionSettings.setAlpha(BrowserChromePolicy.protectionInactiveAlpha(focus));
        refreshProtectionDismissOpacity();
        if(blockedCard==null||siteCard==null)return;
        blockedCard.setAlpha(BrowserChromePolicy.protectionInactiveAlpha(dimA));
        siteCard.setAlpha(BrowserChromePolicy.protectionInactiveAlpha(dimB));
        // The active glass retains its approximate opacity despite the faded outer material.
        ((GlassDrawable)blockedCard.getBackground()).updateTint(glassTint(BrowserChromePolicy.protectionFocusedMaterialAlpha(focus,dimA)));
        ((GlassDrawable)siteCard.getBackground()).updateTint(glassTint(BrowserChromePolicy.protectionFocusedMaterialAlpha(focus,dimB)));
        if(Build.VERSION.SDK_INT<31||protectionFocusBlurUnavailable)return;
        // The shell, inactive card, settings and close icon are independent layers.
        // Do not blur their shared parent: that would also blur the focused card.
        try{
            if(blockedFocusBlur==null)blockedFocusBlur=new Api31ViewBlur();
            if(siteFocusBlur==null)siteFocusBlur=new Api31ViewBlur();
            if(protectionSurfaceBlur==null)protectionSurfaceBlur=new Api31ViewBlur();
            if(protectionSettingsBlur==null)protectionSettingsBlur=new Api31ViewBlur();
            if(protectionDismissBlur==null)protectionDismissBlur=new Api31ViewBlur();
            float density=getResources().getDisplayMetrics().density;
            applyFocusBlur(blockedCard,blockedFocusBlur,dimA,density);
            applyFocusBlur(siteCard,siteFocusBlur,dimB,density);
            applyFocusBlur(notchSurface,protectionSurfaceBlur,focus,density);
            applyFocusBlur(protectionSettings,protectionSettingsBlur,focus,density);
            applyFocusBlur(notchDismiss,protectionDismissBlur,focus,density);
        }catch(RuntimeException|LinkageError failure){
            protectionFocusBlurUnavailable=true;
            for(View layer:new View[]{blockedCard,siteCard,notchSurface,protectionSettings,notchDismiss})
                if(layer!=null)try{Api31ViewBlur.clear(layer);}catch(RuntimeException|LinkageError ignored){}
        }
    }
    private void cancelBlockedFold(){
        if(blockedFoldAnimator!=null){
            ValueAnimator previous=blockedFoldAnimator;blockedFoldAnimator=null;previous.cancel();
        }
    }
    private void toggleBlockedLog(){toggleProtectionCard(true);}
    private void toggleProtectionCard(boolean blocked){
        if(!protectionOpen||grantedOpen||blockedCard==null||siteCard==null)return;
        cancelBlockedFold();
        int current=blockedLogExpanded?0:siteLogExpanded?1:-1;
        int selected=BrowserChromePolicy.toggleProtectionDisclosure(current,blocked?0:1);
        blockedLogExpanded=selected==0;siteLogExpanded=selected==1;
        updateBlockedDisclosure();updateSiteDisclosure();
        final float dimStartA=blockedFocusDim,dimStartB=siteFocusDim;
        final float dimEndA=siteLogExpanded?1f:0f,dimEndB=blockedLogExpanded?1f:0f;
        final float actionStartA=blockedFooterAction.getAlpha(),actionStartB=siteFooterAction.getAlpha();
        final int safeA=cardHeaderHeight(blockedCard,blockedHeader)+dp(40)+dp(4);
        final int safeB=cardHeaderHeight(siteCard,siteHeader)+dp(40)+dp(4);
        final int fadeDistance=dp(24);
        int a=blockedCard.getHeight(),b=siteCard.getHeight(),total=protectionBody.getHeight();
        int[] target=protectionTargets();
        if(!blockedCard.isLaidOut()||paused||!ValueAnimator.areAnimatorsEnabled()||a<=0||b<=0){
            finishDisclosureAngles();
            finishCardDetails(blockedDetails,blockedLogExpanded);finishCardDetails(siteDetails,siteLogExpanded);
            finishProtectionActions();applyProtectionFocus(dimEndA,dimEndB);
            layoutProtectionLayers();return;
        }
        for(View details:new View[]{blockedDetails,siteDetails}){
            if(details.getVisibility()!=View.VISIBLE){details.setAlpha(0f);details.setVisibility(View.VISIBLE);}
            details.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
        final float alphaA=blockedDetails.getAlpha(),alphaB=siteDetails.getAlpha();
        final float endA=blockedLogExpanded?1f:0f,endB=siteLogExpanded?1f:0f;
        final float angleA=disclosureAngle(blockedDisclosure),angleB=disclosureAngle(siteDisclosure);
        ValueAnimator animator=ValueAnimator.ofFloat(0f,1f);blockedFoldAnimator=animator;
        animator.setDuration(180);animator.setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f));
        animator.addUpdateListener(v->{
            if(blockedFoldAnimator!=v||blockedCard==null||siteCard==null)return;
            float p=(Float)v.getAnimatedValue();
            int heightA=BrowserChromePolicy.foldHeight(a,target[0],p);
            int heightB=BrowserChromePolicy.foldHeight(b,target[1],p);
            setProtectionHeights(heightA,heightB,BrowserChromePolicy.foldHeight(total,target[2],p));
            blockedDetails.setAlpha(alphaA+(endA-alphaA)*p);siteDetails.setAlpha(alphaB+(endB-alphaB)*p);
            setDisclosureAngle(blockedDisclosure,BrowserChromePolicy.disclosureRotation(angleA,blockedLogExpanded,p));
            setDisclosureAngle(siteDisclosure,BrowserChromePolicy.disclosureRotation(angleB,siteLogExpanded,p));
            setProtectionActionAlpha(blockedFooterAction,
                BrowserChromePolicy.protectionActionAlpha(actionStartA,blockedLogExpanded,p,heightA,safeA,fadeDistance));
            setProtectionActionAlpha(siteFooterAction,
                BrowserChromePolicy.protectionActionAlpha(actionStartB,siteLogExpanded,p,heightB,safeB,fadeDistance));
            applyProtectionFocus(dimStartA+(dimEndA-dimStartA)*p,dimStartB+(dimEndB-dimStartB)*p);
        });
        animator.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator animation){
                if(blockedFoldAnimator!=animation)return;
                blockedFoldAnimator=null;finishDisclosureAngles();
                finishCardDetails(blockedDetails,blockedLogExpanded);finishCardDetails(siteDetails,siteLogExpanded);
                layoutProtectionLayers();
                finishProtectionActions();applyProtectionFocus(dimEndA,dimEndB);
            }
        });
        animator.start();
    }
    private void layoutProtectionLayers(){
        if(!protectionOpen||protectionPage==null||protectionBody==null||siteCard==null)return;
        int height=protectionPage.getHeight();
        if(height<=0)return;
        if(blockedFoldAnimator==null){
            int[] target=protectionTargets();setProtectionHeights(target[0],target[1],target[2]);
            applyProtectionFocus(siteLogExpanded?1f:0f,blockedLogExpanded?1f:0f);
        }
        if(grantedOverlay!=null){
            ViewGroup.LayoutParams modal=grantedOverlay.getLayoutParams();
            int h=BrowserChromePolicy.grantedOverlayHeight(height,dp(390),dp(8));
            if(modal.height!=h){modal.height=h;grantedOverlay.setLayoutParams(modal);}
        }
    }
    private void openGrantedOverlay(View source){
        if(!protectionOpen||grantedOpen||grantedOverlay==null)return;
        grantedOpen=true;grantedOrigin=BrowserChromeMotion.origin(source);
        if(grantedAdapter!=null)grantedAdapter.notifyDataSetChanged();
        grantedScrim.setVisibility(View.VISIBLE);
        protectionHome.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        grantedOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        layoutProtectionLayers();
        chromeMotion.unfold(grantedOverlay,true,grantedOrigin,animateChrome());
        animateGrantedBackdrop(1f,true);
    }
    private void closeGrantedOverlay(boolean animate){
        if(!grantedOpen&&animate)return;
        grantedOpen=false;
        if(grantedScrim!=null)grantedScrim.setVisibility(View.GONE);
        if(protectionHome!=null)protectionHome.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if(grantedOverlay!=null){
            grantedOverlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            android.graphics.PointF origin=BrowserChromeMotion.origin(grantedButton);
            chromeMotion.unfold(grantedOverlay,false,origin!=null?origin:grantedOrigin,animate&&animateChrome());
        }
        animateGrantedBackdrop(0f,animate);
    }
    private void animateGrantedBackdrop(float target,boolean animate){
        if(grantedAnimator!=null){grantedAnimator.cancel();grantedAnimator=null;}
        if(!animate||!animateChrome()||!ValueAnimator.areAnimatorsEnabled()||grantedProgress==target){
            applyGrantedBackdrop(target);return;
        }
        grantedAnimator=ValueAnimator.ofFloat(grantedProgress,target);grantedAnimator.setDuration(175);
        grantedAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());
        grantedAnimator.addUpdateListener(a->applyGrantedBackdrop((Float)a.getAnimatedValue()));grantedAnimator.start();
    }
    private void applyGrantedBackdrop(float progress){
        grantedProgress=progress;
        float opacity=BrowserChromePolicy.grantedBackdropAlpha(progress);
        refreshProtectionDismissOpacity();
        if(protectionHome==null)return;
        protectionHome.setAlpha(opacity);
        if(Build.VERSION.SDK_INT<31||grantedBlurUnavailable)return;
        int step=protectionHome.isHardwareAccelerated()?BrowserChromePolicy.browserBlurStep(progress):0;
        if(step==0&&grantedBlur==null)return;
        try{
            if(grantedBlur==null)grantedBlur=new Api31ViewBlur();
            grantedBlur.apply(protectionHome,step,getResources().getDisplayMetrics().density);
        }catch(RuntimeException|LinkageError failure){
            grantedBlurUnavailable=true;
            try{Api31ViewBlur.clear(protectionHome);}catch(RuntimeException|LinkageError ignored){}
        }
    }
    private void releaseProtection(){
        cancelBlockedFold();applyProtectionFocus(0f,0f);closeGrantedOverlay(false);
        protectionOpen=false;loggedTab=null;logAdapter=null;protectionSwitch=null;
        internalSwitch=null;overlaySwitch=null;networkSwitch=null;navigationLogTitle=null;
        protectionList=null;protectionHome=null;protectionBody=null;protectionSettings=null;
        blockedCard=null;blockedHeader=null;blockedDetails=null;blockedDisclosure=null;
        siteCard=null;siteHeader=null;siteDetails=null;siteDisclosure=null;siteAdapter=null;activateSiteButton=null;
        blockedFooterAction=null;siteFooterAction=null;blockedFocusBlur=null;siteFocusBlur=null;protectionSurfaceBlur=null;protectionSettingsBlur=null;protectionDismissBlur=null;
        grantedButton=null;grantedOverlay=null;grantedScrim=null;grantedList=null;grantedAdapter=null;grantedOrigin=null;grantedBlur=null;
        if(blocklistDialog!=null)blocklistDialog.dismiss();
    }

    private void toggleVr(View source){
        if(vr!=null){setToolsExpanded(false);stopVr(true);}
        else{openVrSetup(source);setToolsExpanded(false);}
    }
    private boolean notchOpen(){return libraryOpen||protectionOpen;}
    private void buildToolPopup(){
        toolScrim=new View(this);toolScrim.setElevation(dp(1.5f));toolScrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        toolScrim.setOnClickListener(v->closeToolPopup(true));content.addView(toolScrim,new FrameLayout.LayoutParams(-1,-1));toolScrim.setVisibility(View.GONE);
        toolBubble=vertical();toolBubble.setClickable(true);toolBubble.setElevation(dp(7));toolBubble.setPadding(dp(12),dp(10),dp(12),dp(16));
        toolGlass=glass(glassTint(BrowserChromePolicy.NOTCH_SURFACE_ALPHA),28,true,false);toolBubble.setBackground(toolGlass);
        content.addView(toolBubble,new FrameLayout.LayoutParams(-1,-1,Gravity.TOP|Gravity.LEFT));
        LinearLayout header=horizontal();header.setGravity(Gravity.CENTER_VERTICAL);
        toolTitle=text("",16,TEXT,true);header.addView(toolTitle,new LinearLayout.LayoutParams(0,-2,1));
        toolDismiss=iconButton("close","Ansicht schließen",20);toolDismiss.setBackground(glass(glassTint(90),19,true,false));
        toolDismiss.setOnClickListener(v->closeToolPopup(true));header.addView(toolDismiss,new LinearLayout.LayoutParams(dp(44),dp(36)));
        toolBubble.addView(header,new LinearLayout.LayoutParams(-1,dp(38)));
        toolContent=vertical();toolBubble.addView(toolContent,new LinearLayout.LayoutParams(-1,0,1));
        toolBubble.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->updateToolPointer());
        toolBubble.setVisibility(View.GONE);
    }
    private void layoutToolPopup(int top,int bottom){
        if(toolBubble==null)return;
        // Anchored just above the still-open 64dp tool menu. Leave its pointer intact.
        int low=bottom+dp(64+64+2);
        margins(toolBubble,safeLeft+dp(8),top+dp(4),safeRight+dp(8),low);
        margins(toolScrim,0,top,0,low);
        updateToolPointer();
    }
    private void updateToolPointer(){
        if(toolPage==null||toolGlass==null||menuLower==null||floatingTools==null)return;
        Button anchor="vr".equals(toolPage)?vrMode:bookmarkButton;
        if(anchor==null||anchor.getWidth()==0)return;
        int menuWidth=((FrameLayout.LayoutParams)floatingTools.getLayoutParams()).width;
        int rootWidth=appRoot.getWidth()>0?appRoot.getWidth():getResources().getDisplayMetrics().widthPixels;
        int right=safeRight+dp(8),left=safeLeft+dp(8);
        int menuLeft=rootWidth-right-menuWidth;
        toolGlass.setPointer(BrowserChromePolicy.toolPointer(menuLeft,anchor.getLeft(),anchor.getWidth(),left,rootWidth-left-right),dp(10));
    }
    private void openToolPopup(String page,View source){
        if(closed||!toolsExpanded||!browsing()||immersive()||toolBubble==null)return;
        if(page.equals(toolPage)){closeToolPopup(true);return;}
        boolean alreadyOpen=toolPage!=null;
        if(vrSetupPanel!=null){vrSetupPanel.dispose();vrSetupPanel=null;}
        bookmarkList=null;toolContent.removeAllViews();toolPage=page;
        toolOrigin=BrowserChromeMotion.origin(source);
        toolTitle.setText("vr".equals(page)?"VR-Einrichtung":"Lesezeichen");
        toolDismiss.setContentDescription(toolTitle.getText()+" schließen");
        if("bookmarks".equals(page))buildBookmarkPanel();
        else if(vr!=null){
            Button exit=button("VR beenden",true);exit.setOnClickListener(v->{closeToolPopup(false);setToolsExpanded(false);stopVr(true);});
            toolContent.addView(exit,new LinearLayout.LayoutParams(-1,dp(50)));
        }else{
            vrSetupPanel=new VrSetupPanel(this,dark,true,()->closeToolPopup(true),()->{
                closeToolPopup(false);setToolsExpanded(false);startVr();
            });
            toolContent.addView(vrSetupPanel,new LinearLayout.LayoutParams(-1,-1));
        }
        cancelTabSlide();cancelWebContext();address.clearFocus();
        if(vr==null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);
        else if(vr.isReady())vr.showKeyboard(false);
        appRoot.requestFocus();
        toolScrim.setVisibility(View.VISIBLE);
        toolBubble.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        browserPanel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if(alreadyOpen)chromeMotion.reveal(toolBubble,toolOrigin,animateChrome());
        else chromeMotion.unfold(toolBubble,true,toolOrigin,animateChrome());
        applyEdgeLayout();refreshOverlayOpacity();
    }
    private void closeToolPopup(boolean animate){
        if(toolPage==null)return;
        Button anchor="vr".equals(toolPage)?vrMode:bookmarkButton;
        toolPage=null;
        if(vrSetupPanel!=null){vrSetupPanel.dispose();vrSetupPanel=null;}
        bookmarkList=null;
        if(toolContent.hasFocus()&&vr==null){
            ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(toolContent.getWindowToken(),0);
            toolContent.clearFocus();appRoot.requestFocus();
        }
        toolScrim.setVisibility(View.GONE);
        toolBubble.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        if(!notchOpen())browserPanel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        android.graphics.PointF from=BrowserChromeMotion.origin(anchor);
        chromeMotion.unfold(toolBubble,false,from!=null?from:toolOrigin,animate&&animateChrome());
        handler.postDelayed(()->{if(toolPage==null)toolContent.removeAllViews();},180);
        refreshOverlayOpacity();
    }

    private void buildNotchPopup(){
        notchScrim=new View(this);notchScrim.setElevation(dp(1.5f));
        notchScrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        notchScrim.setOnClickListener(v->closeNotchPopup());
        content.addView(notchScrim,new FrameLayout.LayoutParams(-1,-1));notchScrim.setVisibility(View.GONE);
        notchBubble=new FrameLayout(this);notchBubble.setClickable(true);notchBubble.setElevation(dp(5));
        notchGlass=glass(glassTint(BrowserChromePolicy.NOTCH_SURFACE_ALPHA),28,true,false);
        // Independent glass layer; the outer frame still moves as a single bubble.
        notchSurface=new View(this);notchSurface.setBackground(notchGlass);
        notchSurface.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        notchBubble.addView(notchSurface,new FrameLayout.LayoutParams(-1,-1));
        notchBubble.setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View v,android.graphics.Outline outline){notchGlass.getOutline(outline);}
        });
        LinearLayout notchContent=vertical();notchContent.setPadding(dp(12),dp(16),dp(12),dp(10));
        notchBubble.addView(notchContent,new FrameLayout.LayoutParams(-1,-1));
        content.addView(notchBubble,new FrameLayout.LayoutParams(-1,-1,Gravity.TOP|Gravity.LEFT));
        LinearLayout header=horizontal();header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
        notchDismiss=iconButton("close","Ansicht schließen",20);
        notchDismiss.setBackground(glass(glassTint(90),19,true,false));notchDismiss.setOnClickListener(v->{if(grantedOpen)closeGrantedOverlay(true);else closeNotchPopup();});
        header.addView(notchDismiss,new LinearLayout.LayoutParams(dp(44),dp(36)));
        notchContent.addView(header,new LinearLayout.LayoutParams(-1,dp(38)));
        FrameLayout popupPages=new FrameLayout(this);
        notchContent.addView(popupPages,new LinearLayout.LayoutParams(-1,0,1));
        mediaLibrary=vertical();popupPages.addView(mediaLibrary,new FrameLayout.LayoutParams(-1,-1));
        librarySelector=librarySegment();mediaLibrary.addView(librarySelector);
        libraryPages=new FrameLayout(this);
        mediaLibrary.addView(libraryPages,new LinearLayout.LayoutParams(-1,0,1));
        protectionPage=new FrameLayout(this);popupPages.addView(protectionPage,new FrameLayout.LayoutParams(-1,-1));
        protectionPage.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(r-l!=or-ol||b-t!=ob-ot)layoutProtectionLayers();});
        protectionPage.setVisibility(View.GONE);
        notchBubble.setVisibility(View.GONE);
    }
    private void layoutNotchBubble(int top,int bottom){
        FrameLayout.LayoutParams island=(FrameLayout.LayoutParams)floatingStatus.getLayoutParams();
        Button anchor=notchLeft?blockedLabel:mediaCounter;
        int side=((LinearLayout.LayoutParams)anchor.getLayoutParams()).width;
        int width=appRoot.getWidth()>0?appRoot.getWidth():getResources().getDisplayMetrics().widthPixels;
        int left=safeLeft+dp(8),right=safeRight+dp(8);
        int upper=BrowserChromePolicy.libraryTop(top,island.topMargin,island.height,dp(2));
        margins(notchBubble,left,upper,right,bottom+dp(66));
        margins(notchScrim,0,upper,0,bottom+dp(62));
        notchGlass.setTopPointer(BrowserChromePolicy.notchPointer(island.leftMargin,island.width,side,left,width-left-right,notchLeft),dp(10));
        notchBubble.invalidateOutline();
    }
    private boolean downloadsVisible(){return libraryOpen&&"downloads".equals(libraryMode);}
    private void openLibrary(String mode){
        if(closed||!browsing()||immersive()||notchBubble==null)return;
        if(!libraryOpen){
            boolean alreadyOpen=notchOpen();
            if(protectionOpen){releaseProtection();protectionPage.removeAllViews();}
            libraryOpen=true;
            openNotchPopup(false,alreadyOpen);
        }
        selectLibraryMode(mode,true);
    }
    private void openNotchPopup(boolean left,boolean alreadyOpen){
        notchLeft=left;
        notchOrigin=BrowserChromeMotion.origin(left?blockedLabel:mediaCounter);
        notchDismiss.setContentDescription(left?"Schutzcenter schließen":"Medien und Downloads schließen");
        mediaLibrary.setVisibility(left?View.GONE:View.VISIBLE);
        protectionPage.setVisibility(left?View.VISIBLE:View.GONE);
        setToolsExpanded(false);hideTabOverview();cancelTabSlide();cancelWebContext();
        address.clearFocus();
        if(vr==null)((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);
        else if(vr.isReady())vr.showKeyboard(false);
        chromeCollapsed=false;scrollDelta=0;
        notchScrim.setVisibility(View.VISIBLE);
        notchBubble.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        browserPanel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        chromeMotion.unfold(notchBubble,true,notchOrigin,animateChrome());
        // Changing sides directly keeps the same outer glass and the rest of the chrome faded.
        View page=left?protectionPage:mediaLibrary;
        page.animate().cancel();page.setAlpha(1f);
        if(alreadyOpen&&animateChrome()&&ValueAnimator.areAnimatorsEnabled()){
            page.setAlpha(.72f);page.animate().alpha(1f).setDuration(145).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
        applyEdgeLayout();refreshOverlayOpacity();
    }
    private void closeNotchPopup(){
        if(!notchOpen())return;
        boolean left=notchLeft;
        libraryOpen=false;
        if(protectionOpen)releaseProtection();
        handler.removeCallbacks(downloadPoll);
        notchScrim.setVisibility(View.GONE);
        notchBubble.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        browserPanel.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        android.graphics.PointF currentOrigin=BrowserChromeMotion.origin(left?blockedLabel:mediaCounter);
        chromeMotion.unfold(notchBubble,false,currentOrigin!=null?currentOrigin:notchOrigin,animateChrome());
        // Keep the content during the close animation, then release its old tab references.
        if(left)handler.postDelayed(()->{if(!protectionOpen&&protectionPage!=null)protectionPage.removeAllViews();},180);
        refreshOverlayOpacity();requestGlassRefresh();
    }
    private void selectLibraryMode(String mode,boolean animate){
        boolean downloads="downloads".equals(mode);
        libraryMode=downloads?"downloads":"media";
        boolean changed=(downloadsPanel.getVisibility()==View.VISIBLE)!=downloads;
        downloadsPanel.setVisibility(downloads?View.VISIBLE:View.GONE);
        mediaPanel.setVisibility(downloads?View.GONE:View.VISIBLE);
        librarySelector.select(downloads?0:1,animate&&animateChrome());
        for(int i=0;i<libraryButtons.size();i++){
            Button b=libraryButtons.get(i);boolean active=i==(downloads?0:1);
            b.setSelected(active);b.setTextColor(active?ACCENT:TEXT);
            setIcon(b,i==0?"download":"film",active?ACCENT:TEXT,18,false);
        }
        if(changed&&animate&&animateChrome()){
            View page=downloads?downloadsPanel:mediaPanel;
            page.animate().cancel();page.setAlpha(.88f);
            page.animate().alpha(1f).setDuration(145).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }
        handler.removeCallbacks(downloadPoll);
        if(downloads&&!paused)downloadPoll.run();else if(!downloads)scan();
    }
    private void refreshOverlayOpacity(){
        float c=toolsExpanded||notchOpen()?1f:0f;
        float lib=notchOpen()||toolPage!=null?1f:0f;
        if(animateChrome()&&chromeTarget==c&&notchTarget==lib)return;
        chromeTarget=c;notchTarget=lib;
        if(overlayOpacityAnimator!=null){overlayOpacityAnimator.cancel();overlayOpacityAnimator=null;}
        if(!animateChrome()||!ValueAnimator.areAnimatorsEnabled()||
                (chromeDim==c&&notchDim==lib)){applyOverlayOpacity(c,lib);return;}
        final float from=chromeDim,fromNotch=notchDim;
        overlayOpacityAnimator=ValueAnimator.ofFloat(0,1);
        overlayOpacityAnimator.setDuration(175);
        overlayOpacityAnimator.setInterpolator(new android.view.animation.DecelerateInterpolator());
        overlayOpacityAnimator.addUpdateListener(a->{
            float f=(Float)a.getAnimatedValue();
            applyOverlayOpacity(from+(c-from)*f,fromNotch+(lib-fromNotch)*f);
        });
        overlayOpacityAnimator.start();
    }
    private void applyOverlayOpacity(float chrome,float library){
        chromeDim=chrome;notchDim=library;
        int alpha=BrowserChromePolicy.dimChromeAlpha(chrome);
        for(GlassDrawable tile:new GlassDrawable[]{historyGlass,chromeGlass,actionsGlass})
            if(tile!=null)tile.setAlpha(alpha);
        if(collapsedChrome!=null&&collapsedChrome.getBackground() instanceof GlassDrawable)
            ((GlassDrawable)collapsedChrome.getBackground()).setAlpha(alpha);
        // Fade complete tiles rather than just the material: URL text, counters,
        // icons and contours recede together without changing their hit targets.
        // Apply this to the children, not the toolbar/status parent, so the
        // independent scroll/native-status visibility animations cannot reset it.
        float tileOpacity=BrowserChromePolicy.browserTileAlpha(library);
        for(View tile:new View[]{historyTile,addressTile,actionsTile})
            if(tile!=null)tile.setAlpha(tileOpacity);
        if(menuLower!=null)menuLower.setAlpha(tileOpacity);
        float notchOpacity=BrowserChromePolicy.inactiveControlAlpha(library);
        for(View shortcut:new View[]{blockedLabel,mediaCounter})
            if(shortcut!=null)shortcut.setAlpha(notchOpacity);
        // Only the actual webpage fades towards its reserved page background;
        // the status gradient, clock, battery and active bubble remain separate.
        if(webContainer!=null){
            webContainer.setAlpha(BrowserChromePolicy.browserContentAlpha(library));
            applyWebBlur(library);
        }
    }
    private void applyWebBlur(float progress){
        // The same animated progress drives opacity and blur. Older Android
        // versions or software surfaces keep the established opacity-only fallback.
        if(Build.VERSION.SDK_INT<31||webBlurUnavailable||webContainer==null)return;
        int step=webContainer.isHardwareAccelerated()?BrowserChromePolicy.browserBlurStep(progress):0;
        if(step==0&&webBlur==null)return;
        try{
            if(webBlur==null)webBlur=new Api31ViewBlur();
            webBlur.apply(webContainer,step,getResources().getDisplayMetrics().density);
        }catch(RuntimeException|LinkageError failure){
            webBlurUnavailable=true;
            try{Api31ViewBlur.clear(webContainer);}catch(RuntimeException|LinkageError ignored){}
            android.util.Log.w("Browsa","Webseiten-Unschärfe nicht verfügbar; Transparenz bleibt aktiv",failure);
        }
    }
    /** RenderEffect is isolated so Android 8–11 never load the newer graphics API. */
    private static final class Api31ViewBlur {
        private final android.graphics.RenderEffect[] effects=
            new android.graphics.RenderEffect[BrowserChromePolicy.BROWSER_BLUR_STEPS+1];
        private int applied=-1;
        private float density=-1;
        void apply(View view,int step,float currentDensity){
            if(density!=currentDensity){
                java.util.Arrays.fill(effects,null);density=currentDensity;applied=-1;
            }
            if(applied==step)return;
            if(step>0&&effects[step]==null){
                float radius=BrowserChromePolicy.browserBlurRadius(step,density);
                effects[step]=android.graphics.RenderEffect.createBlurEffect(radius,radius,android.graphics.Shader.TileMode.CLAMP);
            }
            // Step zero removes the render effect entirely, not a zero-radius filter.
            view.setRenderEffect(effects[step]);
            applied=step;
        }
        static void clear(View view){view.setRenderEffect(null);}
    }
    private void buildMedia(){
        mediaPanel=vertical();mediaPanel.setPadding(dp(2),0,dp(2),0);
        libraryPages.addView(mediaPanel,new FrameLayout.LayoutParams(-1,-1));
        mediaSummary=text("0 Treffer",13,MUTED,false);mediaPanel.addView(mediaSummary);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        results=vertical();results.setPadding(0,dp(9),0,dp(15));
        scroll.addView(results);mediaPanel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        updateResults();
    }

    private final Runnable playerPoll=new Runnable(){
        public void run(){
            if(closed||paused||!"player".equals(selectedTab))return;
            updatePlayerControls();handler.postDelayed(this,350);
        }
    };
    private void buildPlayer(){
        playerPanel=vertical();playerPanel.setPadding(dp(12),dp(18),dp(12),dp(12));content.addView(playerPanel,new FrameLayout.LayoutParams(-1,-1));
        playerHeading=horizontal();playerHeading.setGravity(Gravity.CENTER_VERTICAL);
        playerTitle=text("Player",22,TEXT,true);playerTitle.setSingleLine(true);playerTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        playerHeading.addView(playerTitle,new LinearLayout.LayoutParams(0,-2,1));
        localPickerButton=button("Videodatei öffnen",false);localPickerButton.setOnClickListener(v->pickLocalVideo());
        playerHeading.addView(localPickerButton,new LinearLayout.LayoutParams(dp(136),dp(40)));
        playerPanel.addView(playerHeading);
        playerStatus=text("Kein Video ausgewählt",13,MUTED,false);playerStatus.setPadding(0,dp(5),0,dp(12));playerPanel.addView(playerStatus);
        FrameLayout stage=new FrameLayout(this);stage.setBackgroundColor(Color.BLACK);
        video=new LocalVideoView(this);stage.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        playerPanel.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        video.setOnPreparedListener(mp->{playerReady=true;playerStatus.setText("Lokale Datei");if(!restoreVideoPosition()&&!paused&&"player".equals(selectedTab))video.start();updatePlayerControls();});
        video.setOnCompletionListener(mp->{playerStatus.setText("Wiedergabe beendet");updatePlayerControls();});
        video.setOnErrorListener((mp,what,extra)->{playerReady=false;vrResumePosition=-1;if(playerFullscreen)setPlayerFullscreen(false);playerStatus.setText(what==LocalVideoView.ERROR_NO_SURFACE?"Videofläche nicht verfügbar":what==LocalVideoView.ERROR_LOAD_TIMEOUT?"Laden dauert zu lange – Datei erneut öffnen":"Datei nicht direkt abspielbar");updatePlayerControls();return true;});
        LinearLayout actions=playerActions=horizontal();actions.setGravity(Gravity.CENTER);actions.setPadding(0,dp(8),0,dp(4));
        Button before=button("−10 s",false);before.setOnClickListener(v->seekRelative(-10000));actions.addView(before,new LinearLayout.LayoutParams(dp(64),dp(48)));
        playerPlay=iconButton("play","Abspielen",28);playerPlay.setBackground(shape(ACCENT,0,28));setIcon(playerPlay,"play",ON_ACCENT,26,false);
        playerPlay.setOnClickListener(v->{if(!playerReady)return;if(video.wantsPlayback())video.pause();else video.start();updatePlayerControls();});
        LinearLayout.LayoutParams playParams=new LinearLayout.LayoutParams(dp(56),dp(56));playParams.setMargins(dp(16),0,dp(16),0);actions.addView(playerPlay,playParams);
        Button after=button("+10 s",false);after.setOnClickListener(v->seekRelative(10000));actions.addView(after,new LinearLayout.LayoutParams(dp(64),dp(48)));playerPanel.addView(actions);
        LinearLayout timeline=horizontal();timeline.setGravity(Gravity.CENTER_VERTICAL);
        playerElapsed=text("0:00",12,TEXT,false);timeline.addView(playerElapsed,new LinearLayout.LayoutParams(dp(45),-2));
        playerSeek=new SeekBar(this);playerSeek.setMax(1000);playerSeek.setProgressTintList(ColorStateList.valueOf(ACCENT));playerSeek.setThumbTintList(ColorStateList.valueOf(ACCENT));timeline.addView(playerSeek,new LinearLayout.LayoutParams(0,dp(42),1));
        playerDuration=text("0:00",12,TEXT,false);playerDuration.setGravity(Gravity.RIGHT);timeline.addView(playerDuration,new LinearLayout.LayoutParams(dp(45),-2));playerPanel.addView(timeline);
        playerSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar bar){seekingPlayer=true;}
            public void onProgressChanged(SeekBar bar,int value,boolean fromUser){if(fromUser&&playerReady)playerElapsed.setText(formatTime((int)(Math.max(0,video.getDuration())*value/1000L)));}
            public void onStopTrackingTouch(SeekBar bar){if(playerReady&&video.getDuration()>0)video.seekTo((int)(video.getDuration()*bar.getProgress()/1000L));seekingPlayer=false;updatePlayerControls();}
        });
        LinearLayout footer=playerFooter=horizontal();footer.setGravity(Gravity.CENTER_VERTICAL);
        Button stop=playerStop=button("Stoppen",false);stop.setOnClickListener(v->{if(playerReady){video.pause();video.seekTo(0);playerStatus.setText("Wiedergabe gestoppt");updatePlayerControls();}});footer.addView(stop,new LinearLayout.LayoutParams(0,dp(40),1));
        playerFullscreenButton=iconButton("fullscreen","Vollbild",22);playerFullscreenButton.setOnClickListener(v->{if(playerReady)setPlayerFullscreen(!playerFullscreen);});footer.addView(playerFullscreenButton,new LinearLayout.LayoutParams(dp(48),dp(44)));
        playerPanel.addView(footer);
        externalPlayerButton=button("Mit anderer App öffnen",false);
        externalPlayerButton.setVisibility(View.GONE);externalPlayerButton.setOnClickListener(v->{if(localPlayerDownloadId>=0)openDownloadedExternal(localPlayerDownloadId);});
        LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,dp(42));ep.setMargins(0,dp(5),0,0);playerPanel.addView(externalPlayerButton,ep);
        playerPanel.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot||r-l!=or-ol)applyLocalVideoLayout();});
        updatePlayerControls();
    }
    private String formatTime(int millis){
        int sec=Math.max(0,millis/1000);return sec>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",sec/3600,(sec/60)%60,sec%60):String.format(Locale.ROOT,"%d:%02d",sec/60,sec%60);
    }
    private void seekRelative(int delta){
        if(playerReady&&video.getDuration()>0){video.seekTo(Math.max(0,Math.min(video.getDuration(),video.getCurrentPosition()+delta)));updatePlayerControls();}
    }
    private void updatePlayerControls(){
        if(playerPlay==null)return;
        boolean playing=playerReady&&video.wantsPlayback();
        setIcon(playerPlay,playing?"pause":"play",ON_ACCENT,26,false);playerPlay.setContentDescription(playing?"Pause":"Abspielen");
        playerPlay.setEnabled(playerReady);playerPlay.setAlpha(playerReady?1f:.45f);
        int duration=playerReady?Math.max(0,video.getDuration()):0,position=playerReady?Math.max(0,video.getCurrentPosition()):0;
        playerSeek.setEnabled(duration>0);playerDuration.setText(formatTime(duration));
        if(!seekingPlayer){playerElapsed.setText(formatTime(position));playerSeek.setProgress(duration>0?(int)(position*1000L/duration):0);}
        playerFullscreenButton.setEnabled(playerReady);applyLocalVideoLayout();applyStatusVisibility();
    }
    private void setPlayerChildSize(View child,int width,int height){
        ViewGroup.LayoutParams lp=child.getLayoutParams();
        if(lp==null)return;
        int w=width<0?lp.width:dp(width),h=dp(height);
        if(lp.width!=w||lp.height!=h){lp.width=w;lp.height=h;child.setLayoutParams(lp);}
    }
    private void applyLocalVideoLayout(){
        if(playerHeading==null||externalPlayerButton==null)return;
        int height=playerPanel.getHeight();
        boolean compact=vr!=null||(height>0&&height<dp(380));
        // The texture must retain a positive measured height on the smaller VR display.
        if(compact!=compactPlayer){
            compactPlayer=compact;
            for(int i=0;i<3;i++)setPlayerChildSize(playerActions.getChildAt(i),i==1?(compact?38:56):64,i==1?(compact?38:56):(compact?34:48));
            setPlayerChildSize(playerSeek,-1,compact?29:42);
            setPlayerChildSize(playerStop,-1,compact?32:40);
            setPlayerChildSize(playerFullscreenButton,48,compact?32:44);
            playerActions.setPadding(0,dp(compact?2:8),0,dp(compact?2:4));
            playerStatus.setPadding(0,dp(compact?2:5),0,dp(compact?3:12));
            setPlayerChildSize(localPickerButton,136,compact?32:40);
        }
        boolean singleDock=compact&&playerPanel.getWidth()>=dp(330);
        if(singleDock!=compactPlayerDock){
            compactPlayerDock=singleDock;
            ViewGroup parent=(ViewGroup)playerStop.getParent();parent.removeView(playerStop);parent.removeView(playerFullscreenButton);
            if(singleDock){
                playerActions.addView(playerStop,new LinearLayout.LayoutParams(dp(66),dp(34)));
                playerActions.addView(playerFullscreenButton,new LinearLayout.LayoutParams(dp(40),dp(34)));
                playerFooter.setVisibility(View.GONE);
            }else{
                playerFooter.addView(playerStop,new LinearLayout.LayoutParams(0,dp(compact?32:40),1));
                playerFooter.addView(playerFullscreenButton,new LinearLayout.LayoutParams(dp(48),dp(compact?32:44)));
                playerFooter.setVisibility(View.VISIBLE);
            }
        }
        int x=playerFullscreen?0:dp(compact?8:12),top=playerFullscreen?0:dp(compact?2:18),bottom=playerFullscreen?0:dp(compact?0:12);
        if(playerPanel.getPaddingLeft()!=x||playerPanel.getPaddingTop()!=top||playerPanel.getPaddingBottom()!=bottom)
            playerPanel.setPadding(x,top,x,bottom);
        playerHeading.setVisibility(playerFullscreen||(compact&&height>0&&height<dp(190)&&video.hasSource()&&playerReady)?View.GONE:View.VISIBLE);
        playerStatus.setVisibility(playerFullscreen||(compact&&playerReady)?View.GONE:View.VISIBLE);
        // External players cannot render in this virtual display; retain the fallback in 2D.
        externalPlayerButton.setVisibility(!playerFullscreen&&vr==null&&localPlayerDownloadId>=0&&(!compact||!playerReady)?View.VISIBLE:View.GONE);
    }
    private void setPlayerFullscreen(boolean enabled){
        if(playerFullscreen==enabled)return;closeNotchPopup();playerFullscreen=enabled;
        setToolsExpanded(false);
        applyLocalVideoLayout();
        setIcon(playerFullscreenButton,enabled?"minimize":"fullscreen",TEXT,22,false);
        playerFullscreenButton.setContentDescription(enabled?"Vollbild beenden":"Vollbild");
        applyEdgeLayout();updateSystemBars();
    }

    private void navigate(){
        String url=address.getText().toString().trim();
        if(!url.contains("://"))url="https://"+url;
        if(!MediaClassifier.https(url)){toast("Bitte eine gültige HTTPS-Adresse eingeben.");return;}
        navigateTo(url);
    }
    private void navigateTo(String url){
        if(activeTab==null||!MediaClassifier.https(url))return;
        if(vr!=null)vr.showKeyboard(false);
        cancelWebContext();
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);
        address.clearFocus();address.setText(url);show("browser");activeTab.recovering=false;authorizeNavigation(activeTab,url);web.loadUrl(url);
    }
    private void reloadCurrentPage(){
        if(vr!=null)vr.showKeyboard(false);
        BrowserTab tab=activeTab;
        if(tab==null||tab.closed||!MediaClassifier.https(tab.page))return;
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);
        address.clearFocus();address.setText(tab.page);show("browser");
        tab.recovering=false;tab.lastReportedUrl="";
        authorizeNavigation(tab,tab.page);
        // Keep the actual WebView, history, per-tab settings and navigation log.
        // Reload rather than loading the address currently typed into the address field.
        tab.view.reload();
    }
    private void stepHistory(int offset){
        if(web==null)return;
        WebBackForwardList list=web.copyBackForwardList();
        int index=list.getCurrentIndex()+offset;
        if(index<0||index>=list.getSize())return;
        String url=list.getItemAtIndex(index).getUrl();
        if(!MediaClassifier.https(url))return;
        activeTab.recovering=false;authorizeNavigation(activeTab,url);show("browser");web.goBackOrForward(offset);
    }
    private void scanOverlays(BrowserTab tab){
        if(closed||tab.closed||overlayScript.isEmpty()||!MediaClassifier.https(tab.page))return;
        final int g=tab.generation, request=++tab.overlayRequest;
        final boolean enabled=tab.overlayProtection;
        tab.view.evaluateJavascript(overlayScript+"("+enabled+")",value->{
            if(closed||tab.closed||g!=tab.generation||request!=tab.overlayRequest||enabled!=tab.overlayProtection)return;
            try {
                int count=Math.max(0,Integer.parseInt(value));
                if(count!=tab.hiddenOverlays){tab.hiddenOverlays=count;refreshProtectionSwitches(tab);}
            } catch (NumberFormatException ignored) {}
        });
    }
    private void scan(){
        BrowserTab tab=activeTab;
        if(tab==null||closed||tab.page.isEmpty())return;
        scanOverlays(tab);
        int g=tab.generation;
        tab.view.evaluateJavascript(detector,value->{
            if(closed||tab.closed||g!=tab.generation||value==null||"null".equals(value)) return;
            try {
                Object decoded=new JSONTokener(value).nextValue();
                if(!(decoded instanceof String))return;
                JSONArray list=new JSONArray((String)decoded);
                boolean changed=false;
                HashSet<String> active=new HashSet<>();
                for(int n=0;n<list.length();n++){
                    JSONObject o=list.getJSONObject(n);
                    String url=o.getString("url"),tag=o.getString("tag");
                    MediaClassifier.Kind kind=MediaClassifier.domKind(url,tag);
                    if(kind==null)continue;
                    if(o.optBoolean("playing")) active.add(url);
                    changed |= upsert(tab,url,kind,"video".equals(tag)?"HTML-Video":"iframe".equals(tag)?"Eingebettetes Dokument":"HTML-Link",o.optBoolean("playing"));
                }
                for(Item i:tab.items.values()) { boolean now=active.contains(i.url); if(i.playing!=now){i.playing=now;changed=true;} }
                if(changed&&tab==activeTab)updateResults();
            }catch(JSONException ignored){}
        });
    }
    private boolean upsert(BrowserTab tab,String url,MediaClassifier.Kind kind,String source,boolean playing){
        if(NETWORK.matchUrl(url)!=null)return false;
        LinkedHashMap<String,Item> items=tab.items;
        // Keep candidates separate and do not persist media URLs or forward credentials.
        Item old=items.get(url);
        if(old==null){if(items.size()>=300)return false;items.put(url,new Item(url,kind,source,playing));return true;}
        if(old.kind==MediaClassifier.Kind.EMBED&&kind!=MediaClassifier.Kind.EMBED){old.kind=kind;old.source=source;old.playing=playing;return true;}
        if(playing&&!old.playing){old.playing=true;old.source=source;return true;}
        if(!"Netzwerkanfrage".equals(source)&&"Netzwerkanfrage".equals(old.source)){old.source=source;return true;}
        return false;
    }
    private String mediaFormat(Item item){
        if(item.kind==MediaClassifier.Kind.EMBED)return "IFRAME";
        if(item.kind==MediaClassifier.Kind.BLOB)return "BLOB";
        if(item.kind==MediaClassifier.Kind.VIDEO){
            String path=Uri.parse(item.url).getPath();
            if(path!=null){int dot=path.lastIndexOf('.');if(dot>=0){
                String ext=path.substring(dot+1).toUpperCase(Locale.ROOT);
                if(ext.matches("MP4|WEBM|MOV|M4V|OGV|3GP|MKV"))return ext;
            }}
        }
        return item.kind.label;
    }
    private void updateResults(){
        LinkedHashMap<String,Item> items=activeTab==null?new LinkedHashMap<>():activeTab.items;
        
        if(activeTab!=null)refreshControls();
        if(results==null)return;
        results.removeAllViews();
        int candidates=0,playing=0;
        for(Item i:items.values()){if(i.kind.candidate())candidates++;if(i.playing)playing++;}
        if(items.isEmpty()){
            mediaSummary.setText("0 Treffer");
            TextView empty=text("Noch keine Medien erkannt.",14,MUTED,false);
            empty.setPadding(dp(10),dp(22),dp(10),dp(10));results.addView(empty);return;
        }
        mediaSummary.setText(items.size()+" Treffer  ·  "+candidates+" Kandidaten"+(playing>0?"  ·  "+playing+" aktiv":""));
        ArrayList<Item> ordered=new ArrayList<>(items.values());
        ordered.sort((a,b)->{
            int active=Boolean.compare(b.playing,a.playing);
            return active!=0?active:Boolean.compare(b.kind.candidate(),a.kind.candidate());
        });
        for(Item i:ordered){
            LinearLayout card=vertical();card.setPadding(dp(13),dp(12),dp(13),dp(12));card.setBackground(glass(glassTint(92),18,true,false));
            LinearLayout meta=horizontal();meta.setGravity(Gravity.CENTER_VERTICAL);
            TextView type=text(mediaFormat(i),12,TEXT,true);type.setBackground(shape(LiquidPalette.mix(CARD,BORDER,.32f),0,10));type.setPadding(dp(9),dp(5),dp(9),dp(5));meta.addView(type);
            meta.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            boolean candidate=i.kind.candidate();String state=i.playing?"Aktiv":candidate?"Kandidat":i.kind==MediaClassifier.Kind.EMBED?"Einbettung":"Nur im Browser";
            TextView badge=text(state,11,i.playing?ON_ACCENT:candidate?0xff533200:TEXT,true);
            badge.setPadding(dp(9),dp(5),dp(9),dp(5));badge.setBackground(shape(i.playing?ACCENT:candidate?0xffffdca6:LiquidPalette.mix(CARD,BORDER,.32f),0,12));meta.addView(badge);card.addView(meta);
            card.addView(text(i.source,12,MUTED,false));
            TextView url=text(i.kind==MediaClassifier.Kind.BLOB?"Browserinterner Medienpuffer":i.url,13,TEXT,false);url.setTextIsSelectable(true);
            url.setPadding(0,dp(7),0,dp(8));card.addView(url);
            Button open=button("In neuem Tab öffnen",false);open.setTextColor(ACCENT);open.setBackground(glass(glassTint(230),13,false,false));
            boolean canOpen=MediaClassifier.https(i.url)&&i.kind!=MediaClassifier.Kind.BLOB;
            open.setEnabled(canOpen);open.setAlpha(canOpen?1f:.5f);
            open.setOnClickListener(v->openTab(i.url));
            LinearLayout actions=horizontal();
            actions.addView(open,new LinearLayout.LayoutParams(0,dp(42),1));
            Button cast=button("Cast",false);cast.setTextColor(ACCENT);
            cast.setBackground(glass(glassTint(230),13,false,false));setIcon(cast,"cast",ACCENT,18,false);
            cast.setContentDescription("Medien auf Google Cast übertragen");
            cast.setOnClickListener(v->castItem(i));
            LinearLayout.LayoutParams castParams=new LinearLayout.LayoutParams(dp(88),dp(42));
            castParams.leftMargin=dp(8);actions.addView(cast,castParams);card.addView(actions);
            if(!canOpen&&i.kind==MediaClassifier.Kind.BLOB)
                card.addView(text("Nur im ursprünglichen Browser-Tab verfügbar.",11,MUTED,false));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,0,0,dp(9));results.addView(card,lp);
        }
    }
    private void castItem(Item item){
        nativeDialogMode();
        String mime=CastMediaPolicy.contentType(item.url,item.kind);
        if(mime==null){
            if(item.kind==MediaClassifier.Kind.EMBED&&MediaClassifier.https(item.url)){
                new AlertDialog.Builder(this).setTitle("Video in Einbettung finden")
                    .setMessage("Diese Einbettung ist eine Webseite, kein direkter Videostream. Öffne sie, damit Browsa die enthaltenen Medien erkennen kann.")
                    .setNegativeButton("Abbrechen",null).setPositiveButton("Tab öffnen",(d,w)->openTab(item.url)).show();
            }else if(item.kind==MediaClassifier.Kind.BLOB)chooseBlobStream(item);
            else toast("Dieser Treffer hat keine direkt übertragbare Video-URL. Wähle einen erkannten Stream.");
            return;
        }
        stopBlobCast();
        castController().cast(item.url,mime);
    }
    private MediaCastController castController(){
        if(mediaCast==null)mediaCast=new MediaCastController(this,this::toast,url->{if(url.equals(blobCastUrl))stopBlobCast();},this::stopBlobCast);
        return mediaCast;
    }
    private void stopBlobCast(){
        BrowserBlobCast job=blobCast;blobCast=null;blobCastTab=null;blobCastUrl=null;
        if(job!=null)job.close();
    }
    private void startBlobCast(BrowserTab tab,Item item,boolean live){
        if(closed||tab.closed||activeTab!=tab)return;
        stopBlobCast();blobCastTab=tab;
        blobCast=new BrowserBlobCast(this,tab.view,item.url,new BrowserBlobCast.Host(){
            public void ready(BrowserBlobCast job,String url,String mime,boolean live){
                if(blobCast!=job)return;blobCastUrl=url;castController().cast(url,mime,live);
            }
            public void fallback(BrowserBlobCast job,String reason){
                if(blobCast!=job)return;stopBlobCast();if(tab.closed||activeTab!=tab)return;
                nativeDialogMode();
                new AlertDialog.Builder(MainActivity.this).setTitle("Video live übertragen")
                    .setMessage(reason+"\n\nBrowsa kann versuchen, nur das laufende Video mit Ton über das WLAN zu übertragen. Kein vollständiger Bildschirm. Das funktioniert nur bei unterstützten, ungeschützten Videos; währenddessen muss der Tab geöffnet bleiben.")
                    .setNegativeButton("Abbrechen",null).setPositiveButton("Video live erfassen",(d,w)->startBlobCast(tab,item,true)).show();
            }
            public void failed(BrowserBlobCast job,String reason){
                if(blobCast!=job)return;stopBlobCast();toast(reason);
            }
        });
        toast(live?"Videoaufnahme wird gestartet …":"Browser-Medienpuffer wird geprüft …");
        blobCast.start(live);
    }
    private void chooseBlobStream(Item item){
        BrowserTab tab=activeTab;
        if(tab==null||tab.closed)return;
        ArrayList<Item> candidates=new ArrayList<>();
        for(Item candidate:tab.items.values())
            if(CastMediaPolicy.contentType(candidate.url,candidate.kind)!=null)candidates.add(candidate);
        if(candidates.isEmpty()){
            if(blobCast!=null){
                new AlertDialog.Builder(this).setTitle("Lokale Cast-Übertragung")
                    .setMessage("Eine lokale Videoübertragung ist bereits aktiv oder wird vorbereitet.")
                    .setNegativeButton("Weiter",null).setPositiveButton("Beenden",(d,w)->stopBlobCast()).show();
                return;
            }
            startBlobCast(tab,item,false);return;
        }
        candidates.sort((a,b)->Boolean.compare(b.playing,a.playing));
        String[] labels=new String[candidates.size()];
        for(int i=0;i<candidates.size();i++){
            Item candidate=candidates.get(i);
            labels[i]=mediaFormat(candidate)+(candidate.playing?" · Aktiv":"")+"\n"+candidate.url;
        }
        new AlertDialog.Builder(this).setTitle("Erkannte Streams im Tab")
            .setItems(labels,(d,which)->{
                if(activeTab==tab&&!tab.closed)castItem(candidates.get(which));
            }).setNegativeButton("Abbrechen",null).show();
    }
    private void loadBookmarks(){
        String raw=getSharedPreferences("bookmarks",MODE_PRIVATE).getString("entries","[]");
        try{
            JSONArray array=new JSONArray(raw);
            for(int i=0;i<array.length();i++){
                JSONObject item=array.optJSONObject(i);
                if(item!=null)bookmarks.put(item.optString("url"),item.optString("title"));
            }
        }catch(JSONException ignored){}
    }
    private void saveBookmarks(){
        JSONArray array=new JSONArray();
        for(Bookmarks.Entry e:bookmarks.snapshot()){
            JSONObject obj=new JSONObject();
            try{obj.put("url",e.url);obj.put("title",e.title);array.put(obj);}catch(JSONException ignored){}
        }
        getSharedPreferences("bookmarks",MODE_PRIVATE).edit().putString("entries",array.toString()).apply();
        refreshBookmarkButton();
    }
    private void refreshBookmarkButton(){
        if(bookmarkButton==null)return;
        boolean valid=activeTab!=null&&MediaClassifier.https(activeTab.page);
        boolean saved=valid&&bookmarks.contains(activeTab.page);
        setIcon(bookmarkButton,saved?"bookmark-filled":"bookmark",saved?ACCENT:TEXT,23,false);
        bookmarkButton.setSelected(saved);
        bookmarkButton.setContentDescription("Lesezeichen ("+bookmarks.size()+")"+(saved?"; aktuelle Seite gespeichert":""));
    }
    private void editBookmark(String url,String title,boolean existing,Runnable after){
        nativeDialogMode();
        LinearLayout body=vertical();body.setPadding(dp(18),dp(6),dp(18),dp(4));
        EditText editor=new EditText(this);editor.setSingleLine(true);
        editor.setText(title==null||title.trim().isEmpty()?url:title);
        editor.setSelectAllOnFocus(true);body.addView(editor,new LinearLayout.LayoutParams(-1,-2));
        TextView location=text(url,12,MUTED,false);location.setPadding(0,dp(6),0,dp(4));body.addView(location);
        AlertDialog.Builder builder=new AlertDialog.Builder(this)
            .setTitle(existing?"Lesezeichen bearbeiten":"Lesezeichen hinzufügen").setView(body)
            .setNegativeButton("Abbrechen",null).setPositiveButton("Speichern",null);
        if(existing)builder.setNeutralButton("Entfernen",(d,w)->{
            bookmarks.remove(url);saveBookmarks();if(after!=null)after.run();
        });
        AlertDialog dialog=builder.create();dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!bookmarks.put(url,editor.getText().toString())){toast("Lesezeichen konnte nicht gespeichert werden.");return;}
            saveBookmarks();dialog.dismiss();if(after!=null)after.run();
        });
    }
    private void updateCurrentBookmarkAction(Button current){
        boolean valid=activeTab!=null&&MediaClassifier.https(activeTab.page);
        current.setEnabled(valid);
        current.setText(valid&&bookmarks.contains(activeTab.page)?"Aktuelles Lesezeichen bearbeiten":"Aktuelle Seite speichern");
    }
    private void buildBookmarkPanel(){
        LinearLayout body=toolContent;
        Button current=button("Aktuelle Seite speichern",false);
        updateCurrentBookmarkAction(current);
        body.addView(current,new LinearLayout.LayoutParams(-1,dp(42)));
        EditText query=new EditText(this);query.setSingleLine(true);query.setHint("Lesezeichen suchen");query.setTextSize(14);query.setPadding(dp(12),0,dp(12),0);query.setBackground(shape(CARD,BORDER,12));body.addView(query,new LinearLayout.LayoutParams(-1,dp(45)));
        ListView list=bookmarkList=new ListView(this);list.setDividerHeight(dp(1));
        TextView empty=text("Keine Lesezeichen",14,MUTED,false);empty.setGravity(Gravity.CENTER);body.addView(empty);
        body.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        list.setEmptyView(empty);
        class BookmarkAdapter extends BaseAdapter{
            private final ArrayList<Bookmarks.Entry> filtered=new ArrayList<>();
            void refresh(){
                filtered.clear();String q=query.getText().toString().toLowerCase(Locale.ROOT);
                for(Bookmarks.Entry e:bookmarks.snapshot())if(e.title.toLowerCase(Locale.ROOT).contains(q)||e.url.toLowerCase(Locale.ROOT).contains(q))filtered.add(e);
                notifyDataSetChanged();
            }
            public int getCount(){return filtered.size();}
            public Object getItem(int p){return filtered.get(p);}
            public long getItemId(int p){return p;}
            public View getView(int p,View recycled,ViewGroup parent){
                Bookmarks.Entry e=filtered.get(p);LinearLayout row=horizontal();row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(3),dp(12),dp(3),dp(12));
                ImageView glyph=new ImageView(MainActivity.this);glyph.setImageDrawable(new UiIcon("bookmark",MUTED,dp(24)));glyph.setScaleType(ImageView.ScaleType.CENTER);glyph.setBackground(shape(CARD,0,9));row.addView(glyph,new LinearLayout.LayoutParams(dp(42),dp(42)));
                LinearLayout details=vertical();details.setPadding(dp(12),0,dp(4),0);details.addView(text(e.title,15,TEXT,true));details.addView(text(e.url,12,MUTED,false));row.addView(details,new LinearLayout.LayoutParams(0,-2,1));
                Button options=button("⋮",false);options.setTextSize(20);options.setFocusable(false);options.setContentDescription("Lesezeichenoptionen");options.setOnClickListener(v->{nativeDialogMode();new AlertDialog.Builder(MainActivity.this).setTitle(e.title)
                    .setItems(new String[]{"In neuem Tab öffnen","Bearbeiten / entfernen"},(d,which)->{if(which==0){if(tabs.size()>=MAX_TABS){toast("Maximal "+MAX_TABS+" Tabs.");return;}closeToolPopup(false);setToolsExpanded(false);openTab(e.url);}else editBookmark(e.url,e.title,true,()->{refresh();updateCurrentBookmarkAction(current);});}).show();});
                row.addView(options,new LinearLayout.LayoutParams(dp(36),dp(42)));row.setOnClickListener(v->{closeToolPopup(false);setToolsExpanded(false);navigateTo(e.url);});return row;
            }
        }
        BookmarkAdapter adapter=new BookmarkAdapter();list.setAdapter(adapter);adapter.refresh();
        current.setOnClickListener(v->{
            if(activeTab==null||!MediaClassifier.https(activeTab.page))return;
            String url=activeTab.page;Bookmarks.Entry saved=bookmarks.get(url);
            editBookmark(url,saved==null?activeTab.title:saved.title,saved!=null,()->{adapter.refresh();updateCurrentBookmarkAction(current);});
        });
        query.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){adapter.refresh();}
            public void afterTextChanged(android.text.Editable s){}
        });
        list.setOnItemClickListener((parent,row,p,id)->{
            Bookmarks.Entry e=(Bookmarks.Entry)adapter.getItem(p);
            closeToolPopup(false);setToolsExpanded(false);navigateTo(e.url);
        });
        list.setOnItemLongClickListener((parent,row,p,id)->{
            Bookmarks.Entry e=(Bookmarks.Entry)adapter.getItem(p);
            nativeDialogMode();new AlertDialog.Builder(this).setTitle(e.title).setItems(new String[]{"In neuem Tab öffnen","Bearbeiten / entfernen"},(d,which)->{
                if(which==0){
                    if(tabs.size()>=MAX_TABS){toast("Maximal "+MAX_TABS+" Tabs.");return;}
                    closeToolPopup(false);setToolsExpanded(false);openTab(e.url);
                }else editBookmark(e.url,e.title,true,()->{adapter.refresh();updateCurrentBookmarkAction(current);});
            }).show();return true;
        });
    }

    private void confirmDownload(String url,String disposition,String mime,long length){
        if(closed||paused||isFinishing()||pendingDownload!=null||(downloadDialog!=null&&downloadDialog.isShowing()))return;
        if(!DownloadPolicy.allowed(url,mime)){
            toast(DownloadPolicy.isManifest(url,mime)?"Stream-Playlist: kein direkter Dateidownload.":"Download-Adresse nicht unterstützt.");
            return;
        }
        if(!networkAllowsDownload(url))return;
        nativeDialogMode();
        String rawName=URLUtil.guessFileName(url,disposition,mime);
        DownloadSpec request=new DownloadSpec(url,DownloadPolicy.safeFilename(rawName),mime,length);
        String host=Uri.parse(url).getHost();
        String size=request.size>=0?android.text.format.Formatter.formatFileSize(this,request.size):"Unbekannt";
        downloadDialog=new AlertDialog.Builder(this).setTitle("Datei herunterladen?")
            .setMessage("Datei: "+request.name+"\nQuelle: "+host+"\nGröße: "+size+"\n\n"+url+"\n\nNur herunterladen, wenn du der Quelle vertraust.")
            .setNegativeButton("Abbrechen",null)
            .setPositiveButton("Herunterladen",(d,w)->authorizeDownload(request)).create();
        downloadDialog.setOnDismissListener(d->downloadDialog=null);
        downloadDialog.show();
    }

    private void authorizeDownload(DownloadSpec request){
        if(Build.VERSION.SDK_INT<29&&checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){
            pendingDownload=request;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE},STORAGE_PERMISSION_REQUEST);
            return;
        }
        enqueueDownload(request);
    }

    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        if(code!=STORAGE_PERMISSION_REQUEST)return;
        DownloadSpec request=pendingDownload;pendingDownload=null;
        if(request==null||closed)return;
        if(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED)enqueueDownload(request);
        else toast("Download abgebrochen.");
    }

    private void enqueueDownload(DownloadSpec spec){
        if(closed||!DownloadPolicy.allowed(spec.url,spec.mime)||!networkAllowsDownload(spec.url))return;
        try{
            DownloadManager manager=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
            if(manager==null){toast("Downloadmanager nicht verfügbar.");return;}
            String file=DownloadPolicy.uniqueFilename(spec.name,System.currentTimeMillis());
            DownloadManager.Request request=new DownloadManager.Request(Uri.parse(spec.url))
                .setTitle(spec.name)
                .setDescription("Browsa")
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,file)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            // Do not copy WebView cookies, session headers, referer or other authorization.
            if(spec.mime!=null&&!spec.mime.isEmpty())request.setMimeType(spec.mime);
            manager.enqueue(request);
            if(downloadsVisible())refreshDownloads();
            toast("Download gestartet");
        }catch(RuntimeException e){toast("Download konnte nicht gestartet werden.");}
    }

    private void buildDownloads(){
        downloadsPanel=vertical();downloadsPanel.setPadding(dp(2),0,dp(2),0);
        libraryPages.addView(downloadsPanel,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout heading=horizontal();heading.setGravity(Gravity.CENTER_VERTICAL);
        downloadsSummary=text("0 Downloads",13,MUTED,false);
        heading.addView(downloadsSummary,new LinearLayout.LayoutParams(0,-2,1));
        Button local=iconButton("file","Lokale Videodatei öffnen",20);
        local.setOnClickListener(v->pickLocalVideo());
        heading.addView(local,new LinearLayout.LayoutParams(dp(38),dp(34)));
        Button refresh=iconButton("refresh","Downloads aktualisieren",20);
        refresh.setOnClickListener(v->refreshDownloads());
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(dp(38),dp(34));rp.leftMargin=dp(5);heading.addView(refresh,rp);
        downloadsPanel.addView(heading);
        downloadsList=new ListView(this);downloadsList.setDivider(null);downloadsList.setDividerHeight(0);
        downloadsList.setPadding(0,dp(6),0,dp(8));downloadsList.setClipToPadding(false);
        downloadAdapter=new BaseAdapter(){
            @Override public int getCount(){return downloadRows.size();}
            @Override public Object getItem(int position){return downloadRows.get(position);}
            @Override public long getItemId(int position){return downloadRows.get(position).id;}
            @Override public boolean hasStableIds(){return true;}
            @Override public boolean areAllItemsEnabled(){return false;}
            @Override public boolean isEnabled(int position){return downloadRows.get(position).complete();}
            @Override public View getView(int position,View convert,ViewGroup parent){
                DownloadRow row=downloadRows.get(position);
                LinearLayout outer=vertical();outer.setPadding(0,0,0,dp(8));
                if(position==0||downloadGroup(downloadRows.get(position-1))!=downloadGroup(row)){
                    TextView group=text(row.active()?"Laufend":row.complete()?"Abgeschlossen":"Weitere",16,TEXT,true);group.setPadding(dp(2),dp(13),0,dp(9));outer.addView(group);
                }
                LinearLayout card=vertical();card.setPadding(dp(12),dp(10),dp(10),dp(10));card.setBackground(glass(glassTint(92),18,true,false));outer.addView(card);
                LinearLayout line=horizontal();line.setGravity(Gravity.CENTER_VERTICAL);
                ImageView file=new ImageView(MainActivity.this);file.setImageDrawable(new UiIcon(row.mime!=null&&row.mime.startsWith("video/")?"film":"file",MUTED,dp(25)));file.setScaleType(ImageView.ScaleType.CENTER);
                file.setBackground(shape(LiquidPalette.mix(CARD,BORDER,.25f),0,10));file.setClipToOutline(true);
                LinearLayout.LayoutParams fileParams=new LinearLayout.LayoutParams(dp(64),dp(48));fileParams.setMargins(0,0,dp(10),0);line.addView(file,fileParams);
                requestDownloadThumbnail(row,file);
                LinearLayout details=vertical();TextView title=text(row.name==null||row.name.isEmpty()?"Datei":row.name,15,TEXT,true);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);details.addView(title);
                int percent=DownloadProgress.percent(row.done,row.total,row.complete());
                String sizes=formatBytes(Math.max(0,row.done))+(row.total>=0&&!row.complete()?" / "+formatBytes(row.total):"");
                details.addView(text(row.complete()?sizes:downloadStatus(row)+" · "+sizes,12,MUTED,false));line.addView(details,new LinearLayout.LayoutParams(0,-2,1));
                if(row.active()){
                    if(percent>=0)line.addView(text(percent+" %",13,TEXT,true));
                    Button cancel=iconButton("close","Download abbrechen",18);cancel.setOnClickListener(v->confirmCancelDownload(row));line.addView(cancel,new LinearLayout.LayoutParams(dp(38),dp(44)));
                }else if(row.complete()){
                    Button open=button("Öffnen",false);open.setTextColor(ACCENT);open.setBackground(glass(glassTint(234),14,false,true));open.setOnClickListener(v->openDownloaded(row.id));
                    line.addView(open,new LinearLayout.LayoutParams(dp(80),dp(38)));
                }
                card.addView(line);
                if(row.active()){
                    ProgressBar progress=new ProgressBar(MainActivity.this,null,android.R.attr.progressBarStyleHorizontal);
                    progress.setProgressTintList(ColorStateList.valueOf(ACCENT));progress.setProgressBackgroundTintList(ColorStateList.valueOf(BORDER));progress.setIndeterminateTintList(ColorStateList.valueOf(ACCENT));
                    progress.setIndeterminate(percent<0);if(percent>=0){progress.setMax(100);progress.setProgress(percent);}
                    LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(10));pp.setMargins(dp(74),dp(5),dp(5),0);card.addView(progress,pp);
                }
                return outer;
            }
        };
        downloadsList.setAdapter(downloadAdapter);
        downloadsList.setOnItemClickListener((parent,row,p,id)->{if(p>=0&&p<downloadRows.size()&&downloadRows.get(p).complete())openDownloaded(id);});
        downloadsPanel.addView(downloadsList,new LinearLayout.LayoutParams(-1,0,1));
        downloadsPanel.setVisibility(View.GONE);
    }
    private static final class DownloadViewport {
        final long id;final int index,offset;
        DownloadViewport(long id,int index,int offset){this.id=id;this.index=index;this.offset=offset;}
    }
    private DownloadViewport downloadViewport(){
        if(vr==null||downloadsList==null||!downloadsVisible()||downloadsList.getChildCount()==0)return null;
        int index=downloadsList.getFirstVisiblePosition();
        if(index<0||index>=downloadRows.size())return null;
        return new DownloadViewport(downloadRows.get(index).id,index,downloadsList.getChildAt(0).getTop()-downloadsList.getPaddingTop());
    }
    private void notifyDownloadRows(DownloadViewport anchor){
        downloadAdapter.notifyDataSetChanged();
        if(anchor==null||downloadsList==null||downloadRows.isEmpty())return;
        long[] ids=new long[downloadRows.size()];for(int i=0;i<ids.length;i++)ids[i]=downloadRows.get(i).id;
        int index=VrScrollPolicy.anchor(anchor.id,anchor.index,ids);
        // ListView can skip disabled (running) rows when not in touch mode. Leave its
        // native stable-ID synchronisation intact for these rows instead of jumping.
        if(index>=0&&(downloadsList.isInTouchMode()||downloadRows.get(index).complete()))
            downloadsList.setSelectionFromTop(index,anchor.offset);
    }
    private void refreshThumbnailList(){
        if(!closed&&downloadAdapter!=null&&downloadsVisible())notifyDownloadRows(downloadViewport());
    }
    private void requestDownloadThumbnail(DownloadRow row,ImageView target){
        if(Build.VERSION.SDK_INT<29||!row.complete()||row.mime==null||(!row.mime.startsWith("video/")&&!row.mime.startsWith("image/")))return;
        android.graphics.Bitmap cached=thumbnails.get(row.id);
        if(cached!=null){target.setImageBitmap(cached);target.setScaleType(ImageView.ScaleType.CENTER_CROP);return;}
        if(closed||missingThumbnails.get(row.id)!=null||pendingThumbnails.size()>=12||!pendingThumbnails.add(row.id))return;
        thumbnailReader.execute(()->{
            android.graphics.Bitmap thumb=null;
            try{
                DownloadManager manager=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
                Uri uri=manager==null?null:manager.getUriForDownloadedFile(row.id);
                if(uri!=null&&"content".equals(uri.getScheme()))
                    thumb=getContentResolver().loadThumbnail(uri,new android.util.Size(160,100),null);
            }catch(java.io.IOException|RuntimeException|OutOfMemoryError ignored){}
            final android.graphics.Bitmap result=thumb;
            handler.post(()->{
                pendingThumbnails.remove(row.id);if(closed)return;
                if(result!=null)thumbnails.put(row.id,result);else missingThumbnails.put(row.id,true);
                handler.removeCallbacks(refreshThumbnailRows);handler.postDelayed(refreshThumbnailRows,100);
            });
        });
    }
    private int downloadGroup(DownloadRow row){return row.active()?0:row.complete()?1:2;}
    private String formatBytes(long bytes){return android.text.format.Formatter.formatFileSize(this,Math.max(0,bytes));}
    private String downloadStatus(DownloadRow row){
        switch(row.status){
            case DownloadManager.STATUS_SUCCESSFUL:return "Abgeschlossen";
            case DownloadManager.STATUS_RUNNING:return "Wird geladen";
            case DownloadManager.STATUS_PENDING:return "Warteschlange";
            case DownloadManager.STATUS_PAUSED:
                if(row.reason==DownloadManager.PAUSED_WAITING_FOR_NETWORK)return "Wartet auf Netzwerk";
                if(row.reason==DownloadManager.PAUSED_QUEUED_FOR_WIFI)return "Wartet auf WLAN";
                if(row.reason==DownloadManager.PAUSED_WAITING_TO_RETRY)return "Neuer Versuch ausstehend";
                return "Pausiert";
            case DownloadManager.STATUS_FAILED:
                if(row.reason>=400&&row.reason<=599)return "Fehlgeschlagen · HTTP "+row.reason;
                if(row.reason==DownloadManager.ERROR_INSUFFICIENT_SPACE)return "Speicher voll";
                if(row.reason==DownloadManager.ERROR_FILE_ERROR)return "Dateifehler";
                if(row.reason==DownloadManager.ERROR_CANNOT_RESUME)return "Fortsetzen nicht möglich";
                return "Fehlgeschlagen";
            default:return "Unbekannt";
        }
    }
    private void refreshDownloads(){
        if(closed||queryingDownloads)return;
        queryingDownloads=true;
        downloadReader.execute(()->{
            ArrayList<DownloadRow> loaded=new ArrayList<>();
            boolean ok=false;
            try{
                DownloadManager manager=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
                if(manager!=null)try(Cursor cursor=manager.query(new DownloadManager.Query())){
                    if(cursor!=null){
                        while(cursor.moveToNext()){
                            loaded.add(new DownloadRow(
                                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)),
                                cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)),
                                cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE)),
                                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                                cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)),
                                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)),
                                cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP))));
                        }
                        ok=true;
                    }
                }
            }catch(RuntimeException ignored){}
            loaded.sort((a,b)->{int g=Integer.compare(downloadGroup(a),downloadGroup(b));return g!=0?g:Long.compare(b.id,a.id);});
            boolean success=ok;
            handler.post(()->{
                queryingDownloads=false;
                if(closed)return;
                if(!success){downloadsSummary.setText("Downloads · Abruf fehlgeschlagen");return;}
                boolean changed=loaded.size()!=downloadRows.size();
                if(!changed)for(int i=0;i<loaded.size();i++)if(!loaded.get(i).same(downloadRows.get(i))){changed=true;break;}
                if(changed){DownloadViewport anchor=downloadViewport();downloadRows.clear();downloadRows.addAll(loaded);notifyDownloadRows(anchor);}
                int running=0;for(DownloadRow row:loaded)if(row.active())running++;
                downloadsSummary.setText(loaded.isEmpty()?"Keine Downloads":loaded.size()+" Downloads"+(running>0?" · "+running+" aktiv":""));
            });
        });
    }
    private void confirmCancelDownload(DownloadRow row){
        nativeDialogMode();
        new AlertDialog.Builder(this).setTitle("Download abbrechen?")
            .setMessage(row.name+"\nDer Download und die zugehörige Datei werden entfernt.")
            .setNegativeButton("Zurück",null)
            .setPositiveButton("Abbrechen",(d,w)->{
                try{
                    DownloadManager manager=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
                    // Recheck status to avoid removing downloads already marked complete.
                    try(Cursor cursor=manager.query(new DownloadManager.Query().setFilterById(row.id))){
                        if(cursor==null||!cursor.moveToFirst()){refreshDownloads();return;}
                        int state=cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                        if(state==DownloadManager.STATUS_SUCCESSFUL){toast("Download bereits abgeschlossen.");refreshDownloads();return;}
                    }
                    manager.remove(row.id);refreshDownloads();
                }catch(RuntimeException e){toast("Download konnte nicht abgebrochen werden.");}
            }).show();
    }
    private void pickLocalVideo(){
        // Android's trusted file chooser remains 2D. It grants only the selected content URI.
        require2d();
        try{
            Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*");
            pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivityForResult(pick,LOCAL_VIDEO_REQUEST);
        }catch(RuntimeException failure){toast("Dateiauswahl nicht verfügbar.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==VR_SETUP_REQUEST){startVrAfterSetup=result==RESULT_OK;return;}
        if(vrSetupPanel!=null&&vrSetupPanel.handleResult(request,result,data))return;
        if(request!=LOCAL_VIDEO_REQUEST||result!=RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();if(!"content".equals(uri.getScheme())){toast("Videodatei nicht unterstützt.");return;}
        try{
            String mime=getContentResolver().getType(uri);
            if(mime!=null&&!mime.startsWith("video/")){toast("Bitte eine Videodatei auswählen.");return;}
            String name="Lokales Video";
            try(Cursor cursor=getContentResolver().query(uri,new String[]{android.provider.OpenableColumns.DISPLAY_NAME},null,null,null)){
                if(cursor!=null&&cursor.moveToFirst()&&!cursor.isNull(0))name=cursor.getString(0);
            }catch(RuntimeException ignored){}
            if(web!=null)web.evaluateJavascript("(function(){document.querySelectorAll('video').forEach(v=>v.pause());})()",null);
            show("player");vrResumePosition=-1;localPlayerDownloadId=-1;playerReady=false;video.stopPlayback();
            playerTitle.setText(name);playerStatus.setText("Datei wird geladen …");externalPlayerButton.setVisibility(View.GONE);
            video.setVideoURI(uri);updatePlayerControls();
        }catch(RuntimeException failure){toast("Videodatei kann nicht geöffnet werden.");}
    }
    private void openDownloaded(long id){
        try{
            DownloadManager manager=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
            Uri uri=manager.getUriForDownloadedFile(id);
            if(uri==null||!"content".equals(uri.getScheme())){toast("Datei nicht verfügbar.");refreshDownloads();return;}
            String mime=manager.getMimeTypeForDownloadedFile(id);
            if(mime!=null&&mime.startsWith("video/")){
                if(web!=null)web.evaluateJavascript("(function(){document.querySelectorAll('video').forEach(v=>v.pause());})()",null);
                show("player");vrResumePosition=-1;playerReady=false;video.stopPlayback();String fileName="Heruntergeladenes Video";for(DownloadRow row:downloadRows)if(row.id==id&&row.name!=null)fileName=row.name;playerTitle.setText(fileName);playerStatus.setText("Datei wird geladen …");
                localPlayerDownloadId=id;externalPlayerButton.setVisibility(playerFullscreen?View.GONE:View.VISIBLE);video.setVideoURI(uri);updatePlayerControls();
            }else openDownloadedExternal(id);
        }catch(RuntimeException e){toast("Datei kann nicht geöffnet werden.");refreshDownloads();}
    }
    private void openDownloadedExternal(long id){
        require2d();
        try{
            DownloadManager manager=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
            Uri uri=manager.getUriForDownloadedFile(id);
            if(uri==null||!"content".equals(uri.getScheme())){toast("Datei nicht verfügbar.");return;}
            String mime=manager.getMimeTypeForDownloadedFile(id);
            Intent intent=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,mime==null||mime.isEmpty()?"*/*":mime);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            intent.setClipData(ClipData.newRawUri("Download",uri));
            startActivity(Intent.createChooser(intent,"Datei öffnen"));
        }catch(RuntimeException e){toast("Keine geeignete App zum Öffnen verfügbar.");}
    }
    private void show(String tab){
        boolean nextPlayer="player".equals(tab);
        boolean destinationChanged=!tab.equals(selectedTab);
        if(nextPlayer&&destinationChanged)returnToLibrary=libraryOpen;
        closeNotchPopup();cancelTabSlide();
        if(!nextPlayer&&playerFullscreen)setPlayerFullscreen(false);
        if(nextPlayer)cancelWebContext();
        clearGlassBackdrops();selectedTab=nextPlayer?"player":"browser";setToolsExpanded(false);hideTabOverview();chromeCollapsed=false;scrollDelta=0;
        for(View v:new View[]{historyTile,addressTile,actionsTile})v.setVisibility(nextPlayer?View.GONE:View.VISIBLE);
        playerDock.setVisibility(nextPlayer?View.VISIBLE:View.GONE);
        if(nextPlayer&&address.hasFocus()){((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);address.clearFocus();}
        if(!nextPlayer&&video!=null){video.pause();vrResumePosition=-1;}
        browserPanel.setVisibility(nextPlayer?View.GONE:View.VISIBLE);
        playerPanel.setVisibility(nextPlayer?View.VISIBLE:View.GONE);
        if(destinationChanged){chromeMotion.resetReveal(browserPanel);chromeMotion.resetReveal(playerPanel);}
        applyEdgeLayout();refreshChromeTint();
        handler.removeCallbacks(downloadPoll);handler.removeCallbacks(playerPoll);
        if(nextPlayer&&!paused)playerPoll.run();
    }
    private void closePlayer(){
        boolean restore=returnToLibrary;returnToLibrary=false;
        show("browser");
        if(restore)openLibrary(libraryMode);
    }
    private void exitFullscreen(){
        if(customView==null)return;fullscreen.removeView(customView);fullscreen.setVisibility(View.GONE);
        customView=null;if(customCallback!=null)customCallback.onCustomViewHidden();customCallback=null;applyEdgeLayout();updateSystemBars();
    }
    private void copyText(String raw){((ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Medienquelle",raw));toast("Kopiert");}
    private void toast(String s){if(vr!=null&&vr.isReady()){vr.message(s);return;}Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    private TextView text(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private int glassTint(int alpha){return LiquidPalette.withAlpha(CARD,alpha);}
    private GlassDrawable glass(int tint,int radius,boolean advanced,boolean selected){
        return new GlassDrawable(tint,dp(radius),getResources().getDisplayMetrics().density,dark,advanced,selected);
    }
    private android.graphics.drawable.Drawable panelBackground(){return new LiquidBackdrop(dark);}
    private FocusSegment librarySegment(){
        FocusSegment row=new FocusSegment(this,glass(glassTint(214),20,false,true));
        row.setPadding(dp(4),dp(4),dp(4),dp(4));
        row.setBackground(glass(glassTint(57),24,true,false));
        for(String mode:new String[]{"downloads","media"}){
            boolean chosen="media".equals(mode);
            Button b=button("downloads".equals(mode)?"Downloads":"Medien",false);
            b.setTextColor(chosen?ACCENT:TEXT);b.setSelected(chosen);
            b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(LiquidPalette.withAlpha(ACCENT,32)),null,shape(Color.WHITE,0,20)));
            setIcon(b,"downloads".equals(mode)?"download":"film",chosen?ACCENT:TEXT,18,false);
            b.setOnClickListener(v->selectLibraryMode(mode,true));
            libraryButtons.add(b);row.addView(b,new LinearLayout.LayoutParams(0,-1,1));
        }
        row.select(1,false);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.setMargins(0,dp(4),0,dp(10));row.setLayoutParams(lp);
        return row;
    }
    private GradientDrawable shape(int fill,int stroke,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));if(stroke!=0)g.setStroke(dp(1),stroke);return g;
    }
    private Button button(String text,boolean active){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(13);
        b.setMinHeight(0);b.setMinimumHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setPadding(dp(7),0,dp(7),0);styleButton(b,active);BrowserChromeMotion.press(b);return b;
    }
    private void styleButton(Button b,boolean active){
        b.setTextColor(active?ACCENT:TEXT);
        b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(LiquidPalette.withAlpha(ACCENT,36)),
            active?glass(glassTint(185),17,true,true):glass(glassTint(140),16,false,false),shape(Color.WHITE,0,15)));
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused){nativeStatusAnimation=null;lastImmersive=null;updateSystemBars();if(appRoot!=null)appRoot.requestApplyInsets();}

        else {handler.removeCallbacks(hideNativeStatus);if(tvPointer!=null)tvPointer.suspend();}
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration configuration){super.onConfigurationChanged(configuration);cancelTabSlide();refreshTabs();appRoot.requestApplyInsets();updateSystemBars();}
    @Override protected void onPause(){saveTabSession(true);paused=true;if(tvPointer!=null)tvPointer.suspend();nativeStatusAnimation=null;imeChromeAnimation=null;animatedKeyboardBottom=keyboardBottom;handler.removeCallbacks(hideNativeStatus);if(vr!=null)stopVr(true);
        if(floatingTools!=null&&(vrSetupPanel==null||!vrSetupPanel.externalPending()))setToolsExpanded(false);
        for(View panel:new View[]{browserPanel,playerPanel})chromeMotion.resetReveal(panel);clearGlassBackdrops();handler.removeCallbacks(glassRefresh);cancelWebContext();cancelTabSlide();hideReloadIndicator();handler.removeCallbacks(downloadPoll);handler.removeCallbacks(playerPoll);if(web!=null)web.onPause();if(video!=null)video.pause();super.onPause();}
    @Override protected void onResume(){super.onResume();paused=false;lastImmersive=null;updateSystemBars();requestGlassRefresh();BlocklistUpdateJob.schedule(this,true);refreshNetworkControls();if(web!=null)web.onResume();handler.removeCallbacks(downloadPoll);if(downloadsVisible())downloadPoll.run();handler.removeCallbacks(playerPoll);if("player".equals(selectedTab))playerPoll.run();if(startVrAfterSetup){startVrAfterSetup=false;handler.post(this::startVr);}else restoreVideoPosition();}
    @Override public void onBackPressed(){
        if(toolPage!=null){closeToolPopup(true);return;}
        if(vr!=null){stopVr(true);return;}
        browserBack(true);
    }
    private void browserBack(boolean leaveApp){
        if(customView!=null){exitFullscreen();return;}
        if(playerFullscreen){setPlayerFullscreen(false);return;}
        if(overviewVisible()){hideTabOverview();return;}
        if(toolPage!=null){closeToolPopup(true);return;}
        if(toolsExpanded){setToolsExpanded(false);return;}
        if(protectionOpen&&grantedOpen){closeGrantedOverlay(true);return;}
        if(notchOpen()){closeNotchPopup();return;}
        if(!browsing()){closePlayer();return;}
        if(web!=null&&web.canGoBack()){stepHistory(-1);return;}
        if(tabs.size()>1&&activeTab!=null){closeTab(activeTab);return;}
        if(leaveApp)super.onBackPressed();
    }
    @Override protected void onDestroy(){
        closed=true;if(tvPointer!=null)tvPointer.suspend();stopBlobCast();if(mediaCast!=null)mediaCast.destroy();if(vrSetupPanel!=null)vrSetupPanel.dispose();if(overlayOpacityAnimator!=null)overlayOpacityAnimator.cancel();if(vr!=null)stopVr(false);cancelWebContext();cancelTabSlide();if(protectionOpen)releaseProtection();if(blocklistDialog!=null)blocklistDialog.dismiss();handler.removeCallbacksAndMessages(null);downloadReader.shutdownNow();thumbnailReader.shutdownNow();thumbnails.evictAll();missingThumbnails.evictAll();pendingThumbnails.clear();
        pendingDownload=null;if(downloadDialog!=null)downloadDialog.dismiss();
        if(video!=null)video.stopPlayback();
        for(WebView probe:new ArrayList<>(popupProbes))disposeProbe(probe);
        for(BrowserTab tab:new ArrayList<>(tabs)){tab.closed=true;tab.preview=null;webContainer.removeView(tab.view);tab.view.stopLoading();tab.view.destroy();}
        tabs.clear();super.onDestroy();
    }
}
