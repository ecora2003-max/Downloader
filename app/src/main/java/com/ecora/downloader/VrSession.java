package com.ecora.downloader;

import android.app.Activity;
import android.app.Presentation;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.ColorDrawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.AudioManager;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One private app-owned virtual display, streamed to an external GLES texture and drawn once
 * per eye. No screen recording, MediaProjection, second browser, or network service.
 */
final class VrSession implements SensorEventListener {
    interface Host {
        void vrReady();
        void vrExit(String message);
        void vrBack();
        boolean vrScroll(int direction);
        void vrPrepareKeyboard();
        void vrType(String key);
    }
    private final Activity activity;
    private final View appRoot;
    private final Host host;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final SensorManager sensors;
    private final Sensor rotationSensor;
    private final VrPreferences preferences;
    private volatile VrOptics calibration;
    private volatile boolean showGrid;
    private volatile boolean cinema;
    private int dwellMillis;
    private Button cinemaRestore;
    private VrPopupBridge popupBridge;
    private volatile float floatingBoundary;
    private final java.util.ArrayList<Button> dockButtons=new java.util.ArrayList<>();
    private Button hoveredDock;
    private final int oldOrientation;
    private final boolean oldKeepAwake;
    private VrSurface glView;
    private Renderer renderer;
    private VirtualDisplay virtualDisplay;
    private Presentation presentation;
    private LinearLayout shell,keyboard,controls;
    private FrameLayout contentHost;
    private ScrollView settings;
    private TextView dwellButton,notice;
    private Button distortionButton;
    private final int phoneDensityDpi;
    private int densityDpi;
    private volatile VrMath.Viewport displayViewport;
    private final LinkedHashMap<String,TextView> values=new LinkedHashMap<>();
    private final java.util.ArrayList<Button> letterKeys=new java.util.ArrayList<>();
    private boolean shifted,stopped,ready,dragBusy;
    private volatile long pressAt=0;
    private long lastClick=0,stableSince=0;
    private volatile long pointerAt=SystemClock.uptimeMillis();
    private boolean wakeOnly;
    private boolean dwellLatched;
    private VrMath.Hit stableHit,hit;
    private float[] reference,latest;
    private int lastRotation=-1;
    private volatile float[] pose=VrMath.IDENTITY.clone();
    private volatile VrMath.Config config;
    private volatile VrScreenGeometry.Spec screen;
    private Button[] shapeButtons;
    private volatile float dwellProgress;
    private final Runnable startupTimeout=()->fail("VR-Anzeige konnte nicht gestartet werden.");
    private boolean firstFrame;
    VrSession(Activity activity,View appRoot,Host host){
        this.activity=activity;this.appRoot=appRoot;this.host=host;
        sensors=(SensorManager)activity.getSystemService(Context.SENSOR_SERVICE);
        Sensor game=sensors==null?null:sensors.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR);
        rotationSensor=game!=null?game:sensors==null?null:sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        preferences=new VrPreferences(activity);config=preferences.load();screen=preferences.screen();calibration=preferences.optics();showGrid=preferences.grid();cinema=preferences.cinema();dwellMillis=preferences.dwellMs();
        phoneDensityDpi=activity.getResources().getDisplayMetrics().densityDpi;
        densityDpi=VrMath.fallbackViewport(phoneDensityDpi).densityDpi;
        oldOrientation=activity.getRequestedOrientation();
        oldKeepAwake=(activity.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)!=0;
    }
    boolean supported(){
        android.app.ActivityManager a=(android.app.ActivityManager)activity.getSystemService(Context.ACTIVITY_SERVICE);
        return rotationSensor!=null&&a!=null&&a.getDeviceConfigurationInfo().reqGlEsVersion>=0x20000;
    }
    boolean isReady(){return ready&&!stopped;}
    void start(){
        if(!supported()){fail("Kein Rotationssensor für VR verfügbar.");return;}
        try{
            activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            activity.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            glView=new VrSurface(activity);renderer=new Renderer();
            glView.setEGLContextClientVersion(2);glView.setPreserveEGLContextOnPause(true);
            glView.setRenderer(renderer);glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);
            glView.setFocusableInTouchMode(true);activity.setContentView(glView);glView.requestFocus();
            if(!sensors.registerListener(this,rotationSensor,SensorManager.SENSOR_DELAY_GAME,main)){
                fail("Headtracking konnte nicht gestartet werden.");return;
            }
            main.postDelayed(startupTimeout,7000);
        }catch(RuntimeException failure){fail("VR konnte nicht gestartet werden.");}
    }
    private void fail(String reason){if(!stopped)host.vrExit(reason);}
    private void displayReady(Surface surface,SurfaceTexture buffer,VrMath.Viewport requested){
        if(stopped){return;}
        try{
            if(virtualDisplay!=null){
                firstFrame=false;main.removeCallbacks(startupTimeout);main.postDelayed(startupTimeout,7000);
                VrMath.Viewport active=displayViewport;
                if(active!=null)buffer.setDefaultBufferSize(active.width,active.height);
                virtualDisplay.setSurface(surface);return;
            }
            DisplayManager manager=(DisplayManager)activity.getSystemService(Context.DISPLAY_SERVICE);
            if(manager==null)throw new IllegalStateException("DisplayManager");
            VrMath.Viewport chosen=requested;
            try{virtualDisplay=createDisplay(manager,chosen,surface);}
            catch(RuntimeException allocationFailure){if(chosen.width<=VrMath.MIN_RENDER_WIDTH)throw allocationFailure;}
            if(virtualDisplay==null&&chosen.width>VrMath.MIN_RENDER_WIDTH){
                // Keep older devices usable if the larger private display is rejected.
                chosen=VrMath.fallbackViewport(phoneDensityDpi);
                buffer.setDefaultBufferSize(chosen.width,chosen.height);
                virtualDisplay=createDisplay(manager,chosen,surface);
            }
            if(virtualDisplay==null||virtualDisplay.getDisplay()==null)throw new IllegalStateException("virtual display");
            displayViewport=chosen;densityDpi=chosen.densityDpi;
            presentation=new Presentation(activity,virtualDisplay.getDisplay(),android.R.style.Theme_Material_NoActionBar_Fullscreen){
                @Override public boolean dispatchKeyEvent(KeyEvent event){
                    if(handleKey(event))return true;
                    if(event.getKeyCode()==KeyEvent.KEYCODE_BACK){
                        if(event.getAction()==KeyEvent.ACTION_UP&&!stopped){if(!popupActive())host.vrExit(null);else back();}
                        return true;
                    }
                    return super.dispatchKeyEvent(event);
                }
            };
            Window window=presentation.getWindow();
            if(window!=null){
                window.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
                window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN|WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM|WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
                window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            }
            buildPanel(presentation.getContext());
            presentation.setContentView(shell);presentation.setOnDismissListener(d->{if(!stopped)fail("VR-Anzeige geschlossen.");});
            presentation.show();
            if(window!=null)window.setLayout(-1,-1);
            ready=true;
            if(VrPopupBridge.supported()){
                popupBridge=new VrPopupBridge(activity,contentHost,window.getDecorView(),virtualDisplay.getDisplay().getDisplayId(),main,
                    ()->{closeSettings();if(cinema)setCinema(false);resetDwell();},()->{showKeyboard(false);resetDwell();},
                    ()->fail("Auswahlfenster konnte nicht sicher in VR angezeigt werden."));
                popupBridge.start();
            }
            host.vrReady();recenter();message("Tippen = auswählen / Blickpunkt wecken · lang halten = zentrieren · Setup für Leinwand und Optik");
        }catch(RuntimeException|LinkageError failure){fail("Virtuelle Anzeige ist auf diesem Gerät nicht verfügbar.");}
    }
    private VirtualDisplay createDisplay(DisplayManager manager,VrMath.Viewport size,Surface surface){
        return manager.createVirtualDisplay("Browsa VR - private",size.width,size.height,size.densityDpi,surface,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY|DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION,
            new VirtualDisplay.Callback(){@Override public void onStopped(){if(!stopped)fail("VR-Anzeige wurde beendet.");}},main);
    }
    private int dp(float value){return Math.round(value*densityDpi/160f);}
    private void detach(View view){if(view.getParent() instanceof ViewGroup)((ViewGroup)view.getParent()).removeView(view);}
    private LinearLayout row(Context c){LinearLayout r=new LinearLayout(c);r.setOrientation(LinearLayout.HORIZONTAL);r.setGravity(Gravity.CENTER_VERTICAL);return r;}
    private LinearLayout column(Context c){LinearLayout r=new LinearLayout(c);r.setOrientation(LinearLayout.VERTICAL);return r;}
    private Button key(Context c,String label,Runnable action){
        Button b=new Button(c);b.setText(label);b.setAllCaps(false);b.setTextSize(12);b.setTextColor(0xfff3f5f8);
        b.setMinHeight(0);b.setMinimumHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(3),0,dp(3),0);
        b.setFocusable(false);b.setBackground(new GlassDrawable(0xb9283039,dp(13),densityDpi/160f,true,true,false));
        b.setOnClickListener(v->action.run());return b;
    }
    private TextView label(Context c,String text,int size){
        TextView v=new TextView(c);v.setText(text);v.setTextSize(size);v.setTextColor(0xffedf1f6);v.setGravity(Gravity.CENTER);return v;
    }
    private void addKey(LinearLayout row,Button b,float weight,int height){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(height),weight);p.setMargins(dp(2),dp(2),dp(2),dp(2));row.addView(b,p);
    }
    private Button dockKey(Context c,String label,Runnable action){
        Button b=key(c,label,action);b.setTextSize(13);
        android.graphics.drawable.StateListDrawable material=new android.graphics.drawable.StateListDrawable();
        material.addState(new int[]{android.R.attr.state_selected},new GlassDrawable(0xe84c6073,dp(22),densityDpi/160f,true,true,true));
        material.addState(new int[0],new GlassDrawable(0xc73a4656,dp(22),densityDpi/160f,true,true,false));
        b.setBackground(material);dockButtons.add(b);return b;
    }
    private void updateFloatingBoundary(){
        if(shell!=null&&shell.getHeight()>0&&contentHost!=null)floatingBoundary=1f-contentHost.getBottom()/(float)shell.getHeight();
    }
    private void updateDockFocus(VrMath.Hit h){
        Button target=null;
        if(h!=null&&shell!=null&&controls!=null&&controls.getVisibility()==View.VISIBLE){
            float x=h.u*shell.getWidth()-controls.getLeft(),y=h.v*shell.getHeight()-controls.getTop();
            for(Button b:dockButtons)if(x>=b.getLeft()&&x<b.getRight()&&y>=b.getTop()&&y<b.getBottom()){target=b;break;}
        }
        if(target!=hoveredDock){if(hoveredDock!=null)hoveredDock.setSelected(false);hoveredDock=target;if(target!=null)target.setSelected(true);}
    }
    private boolean popupActive(){return popupBridge!=null&&popupBridge.active();}
    boolean canShowNativeDialogs(){return VrPopupBridge.supported();}
    private void back(){if(popupBridge!=null&&popupBridge.back())return;if(settings!=null){closeSettings();return;}if(keyboardVisible()){showKeyboard(false);return;}host.vrBack();}
    private void typeKey(String key){if(popupBridge!=null&&popupBridge.type(key)){if("ENTER".equals(key))showKeyboard(false);return;}host.vrType(key);}
    private void buildPanel(Context c){
        shell=column(c);shell.setBackgroundColor(Color.BLACK);
        contentHost=new FrameLayout(c);shell.addView(contentHost,new LinearLayout.LayoutParams(-1,0,1));
        detach(appRoot);contentHost.addView(appRoot,new FrameLayout.LayoutParams(-1,-1));
        keyboard=column(c);keyboard.setBackgroundColor(Color.BLACK);keyboard.setPadding(dp(6),dp(2),dp(6),dp(2));
        LinearLayout.LayoutParams keyboardLp=new LinearLayout.LayoutParams(-1,-2);keyboardLp.setMargins(dp(18),dp(10),dp(18),0);
        shell.addView(keyboard,keyboardLp);keyboard.setVisibility(View.GONE);
        buildKeyboard(c);
        controls=row(c);controls.setPadding(dp(3),dp(2),dp(3),dp(2));controls.setBackgroundColor(Color.BLACK);
        addKey(controls,dockKey(c,"Zurück",this::back),1,40);
        addKey(controls,dockKey(c,"↑",()->scroll(-1)),.58f,40);
        addKey(controls,dockKey(c,"↓",()->scroll(1)),.58f,40);
        addKey(controls,dockKey(c,"Tastatur",()->{if(settings!=null)closeSettings();boolean open=!keyboardVisible();if(open&&(popupBridge==null||!popupBridge.prepareKeyboard()))host.vrPrepareKeyboard();showKeyboard(open);}),1.2f,40);
        addKey(controls,dockKey(c,"Setup",()->{if(!popupActive())toggleSettings();}),.95f,40);
        addKey(controls,dockKey(c,"Kino",()->{if(!popupActive())setCinema(true);}),.85f,40);
        addKey(controls,dockKey(c,"Reset",this::recenter),.88f,40);
        addKey(controls,dockKey(c,"2D ×",()->host.vrExit(null)),.85f,40);
        LinearLayout.LayoutParams dockLp=new LinearLayout.LayoutParams(-1,-2);
        dockLp.setMargins(dp(23),dp(13),dp(23),dp(9));shell.addView(controls,dockLp);
        shell.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->updateFloatingBoundary());
        contentHost.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->updateFloatingBoundary());
        cinemaRestore=key(c,"⌃  Steuerung",()->setCinema(false));
        cinemaRestore.setTextSize(11);
        FrameLayout.LayoutParams reveal=new FrameLayout.LayoutParams(dp(112),dp(32),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        reveal.bottomMargin=dp(5);cinemaRestore.setElevation(dp(28));contentHost.addView(cinemaRestore,reveal);
        setCinema(cinema);
    }
    private void setCinema(boolean enabled){
        cinema=enabled;if(enabled){closeSettings();showKeyboard(false);}
        if(controls!=null)controls.setVisibility(enabled?View.GONE:View.VISIBLE);
        if(cinemaRestore!=null)cinemaRestore.setVisibility(enabled?View.VISIBLE:View.GONE);
        resetDwell();
    }
    private void buildKeyboard(Context c){
        letterKeys.clear();
        String[] rows={"1234567890","qwertzuiop","asdfghjkl","yxcvbnm"};
        for(int i=0;i<rows.length;i++){
            LinearLayout r=row(c);String line=rows[i];
            if(i==3)addKey(r,key(c,"⇧",()->{shifted=!shifted;updateLetters();}),1.25f,31);
            for(int n=0;n<line.length();n++){
                String symbol=String.valueOf(line.charAt(n));
                Button b=key(c,symbol,()->{typeKey(shifted?symbol.toUpperCase(Locale.ROOT):symbol);if(shifted){shifted=false;updateLetters();}});
                if(Character.isLetter(symbol.charAt(0)))letterKeys.add(b);
                b.setTag(symbol);addKey(r,b,1,31);
            }
            if(i==3)addKey(r,key(c,"⌫",()->typeKey("BACKSPACE")),1.3f,31);
            keyboard.addView(r);
        }
        LinearLayout r=row(c);
        for(String symbol:new String[]{"https://",".","/","-","_",":","@","?","&","=","#"})addKey(r,key(c,symbol,()->typeKey(symbol)),symbol.length()>1?2f:1f,31);
        addKey(r,key(c,"Leer",()->typeKey(" ")),1.6f,31);addKey(r,key(c,"Go",()->typeKey("ENTER")),1.4f,31);
        keyboard.addView(r);
    }
    private void updateLetters(){for(Button b:letterKeys){String s=(String)b.getTag();b.setText(shifted?s.toUpperCase(Locale.ROOT):s);}}
    boolean keyboardVisible(){return keyboard!=null&&keyboard.getVisibility()==View.VISIBLE;}
    void showKeyboard(boolean visible){if(keyboard!=null){if(visible&&settings!=null)closeSettings();if(visible&&cinema)setCinema(false);keyboard.setVisibility(visible?View.VISIBLE:View.GONE);resetDwell();}}
    void message(String text){
        if(!isReady()||contentHost==null)return;
        if(notice!=null)contentHost.removeView(notice);
        TextView current=label(presentation.getContext(),text,14);notice=current;
        current.setPadding(dp(12),dp(8),dp(12),dp(8));current.setElevation(dp(22));
        current.setBackground(new GlassDrawable(0xef242831,dp(18),densityDpi/160f,true,true,false));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);lp.topMargin=dp(16);
        contentHost.addView(current,lp);
        main.postDelayed(()->{if(notice==current){contentHost.removeView(current);notice=null;}},3000);
    }
    private void closeSettings(){if(settings!=null){contentHost.removeView(settings);settings=null;values.clear();shapeButtons=null;dwellButton=null;distortionButton=null;resetDwell();}}
    private void toggleSettings(){
        if(settings!=null){closeSettings();return;}showKeyboard(false);
        Context c=presentation.getContext();
        settings=new ScrollView(c);settings.setFillViewport(true);settings.setBackgroundColor(0xf7191e27);settings.setElevation(dp(16));
        LinearLayout body=column(c);body.setPadding(dp(12),dp(5),dp(12),dp(5));
        LinearLayout top=row(c);TextView heading=label(c,"VR · Einrichtung",16);top.addView(heading,new LinearLayout.LayoutParams(0,dp(34),1));
        addKey(top,key(c,"Schließen",this::closeSettings),.5f,32);body.addView(top);
        LinearLayout shapes=row(c);shapeButtons=new Button[VrScreenGeometry.Mode.values().length];
        for(VrScreenGeometry.Mode mode:VrScreenGeometry.Mode.values()){
            Button button=key(c,mode.label,()->{setScreen(screen.withMode(mode));});
            shapeButtons[mode.ordinal()]=button;addKey(shapes,button,1,34);
        }
        body.addView(shapes);
        body.addView(setting(c,"curve","Krümmung"));
        String[][] pairs={{"size","Leinwand","distance","Abstand"},{"x","Seitwärts","y","Höhe"},{"ipd","Linsenabstand","fov","Sichtfeld"},{"screenToLens","Display–Linse","verticalDistance","Vertikaler Abstand"},{"k1","K1","k2","K2"},{"k3","K3","alignment","Ausrichtung"},{"warp","Feinjustierung","volume","Lautstärke"}};
        for(String[] pair:pairs){
            LinearLayout r=row(c);
            for(int i=0;i<4;i+=2)r.addView(setting(c,pair[i],pair[i+1]),new LinearLayout.LayoutParams(0,-2,1));
            body.addView(r);
        }
        LinearLayout actions=row(c);
        Button dwell=key(c,"",()->{config=config.adjust("dwell",1);save();refreshSettings();resetDwell();});dwellButton=dwell;
        addKey(actions,dwell,1.3f,34);
        addKey(actions,key(c,"Zentrieren",this::recenter),1,34);
        addKey(actions,key(c,"Standard",()->{config=preferences.reset();screen=preferences.screen();calibration=preferences.optics();showGrid=true;dwellMillis=preferences.dwellMs();recenter();refreshSettings();}),1,34);
        body.addView(actions);
        LinearLayout opticalActions=row(c);
        distortionButton=key(c,"",()->{calibration=calibration.enabled(!calibration.enabled);preferences.saveOptics(calibration);refreshSettings();resetDwell();});
        addKey(opticalActions,distortionButton,1.4f,34);
        addKey(opticalActions,key(c,"Meine Brille",()->{config=preferences.importManual(VrManualProfile.personal(),config);calibration=preferences.optics();updateGaze();refreshSettings();resetDwell();}),1,34);
        body.addView(opticalActions);
        LinearLayout extra=row(c);
        addKey(extra,key(c,"Blickzeit −",()->{dwellMillis=Math.max(700,dwellMillis-200);preferences.dwellMs(dwellMillis);resetDwell();message(String.format(Locale.GERMANY,"Blickzeit %.1f s",dwellMillis/1000f));}),1,32);
        addKey(extra,key(c,"Blickzeit +",()->{dwellMillis=Math.min(3500,dwellMillis+200);preferences.dwellMs(dwellMillis);resetDwell();message(String.format(Locale.GERMANY,"Blickzeit %.1f s",dwellMillis/1000f));}),1,32);
        addKey(extra,key(c,"Gitter an/aus",()->{showGrid=!showGrid;preferences.grid(showGrid);}),1,32);body.addView(extra);
        body.addView(label(c,"Tippen = auswählen · lang halten = zentrieren · Android-Zurück = VR beenden",11),new LinearLayout.LayoutParams(-1,dp(30)));
        settings.addView(body,new ScrollView.LayoutParams(-1,-2));contentHost.addView(settings,new FrameLayout.LayoutParams(-1,-1));
        refreshSettings();resetDwell();
    }
    private LinearLayout setting(Context c,String name,String title){
        LinearLayout r=row(c);LinearLayout col=column(c);col.addView(label(c,title,11));
        TextView value=label(c,"",12);values.put(name,value);col.addView(value);
        addKey(r,key(c,"−",()->adjust(name,-1)),.38f,34);
        r.addView(col,new LinearLayout.LayoutParams(0,-2,1));
        addKey(r,key(c,"+",()->adjust(name,1)),.38f,34);return r;
    }
    private void adjust(String name,int dir){
        if("curve".equals(name)){
            if(screen.mode!=VrScreenGeometry.Mode.FLAT)setScreen(screen.withDegrees(screen.degrees+dir*5));
            return;
        }
        if("volume".equals(name)){
            AudioManager a=(AudioManager)activity.getSystemService(Context.AUDIO_SERVICE);
            if(a!=null)a.adjustStreamVolume(AudioManager.STREAM_MUSIC,dir>0?AudioManager.ADJUST_RAISE:AudioManager.ADJUST_LOWER,0);
        }else{
            VrOptics updated=calibration.adjust(name,dir);
            if(updated!=calibration){calibration=updated;preferences.saveOptics(updated);}
            else{config=config.adjust(name,dir);save();}
            updateGaze();
        }
        refreshSettings();resetDwell();
    }
    private void setScreen(VrScreenGeometry.Spec s){
        screen=s;preferences.saveScreen(s);resetDwell();updateGaze();refreshSettings();
    }
    private void refreshSettings(){
        VrMath.Config c=config;
        put("curve",screen.mode==VrScreenGeometry.Mode.FLAT?"Flach":screen.effectiveDegrees(c)+"°"+(screen.effectiveDegrees(c)<screen.degrees?" (begrenzt)":""));
        if(shapeButtons!=null)for(VrScreenGeometry.Mode mode:VrScreenGeometry.Mode.values())
            shapeButtons[mode.ordinal()].setTextColor(mode==screen.mode?0xff9bc7ff:0xfff3f5f7);
        put("size",String.format(Locale.GERMANY,"%.2f m",c.width));put("distance",String.format(Locale.GERMANY,"%.2f m",c.distance));
        put("x",String.format(Locale.GERMANY,"%+.0f cm",c.x*100));put("y",String.format(Locale.GERMANY,"%+.0f cm",c.y*100));
        put("ipd",String.format(Locale.GERMANY,"%.0f mm",c.ipd*1000));put("fov",String.format(Locale.GERMANY,"%.0f°",c.fov));
        put("warp",String.format(Locale.GERMANY,"%+.2f",c.warp));
        VrOptics o=calibration;
        put("screenToLens",Math.round(o.distance*1000)+" mm");put("verticalDistance",Math.round(o.tray*1000)+" mm");
        for(int i=0;i<3;i++)put("k"+(i+1),String.format(Locale.GERMANY,"%.3f",o.coefficient(i)));
        put("alignment",o.alignmentName());
        if(distortionButton!=null)distortionButton.setText(o.enabled?"Verzerrung: an":"Verzerrung: aus");
        AudioManager a=(AudioManager)activity.getSystemService(Context.AUDIO_SERVICE);
        if(a!=null)put("volume",a.getStreamVolume(AudioManager.STREAM_MUSIC)+" / "+a.getStreamMaxVolume(AudioManager.STREAM_MUSIC));
        if(dwellButton!=null)dwellButton.setText(c.dwell?"Blickhalten: an":"Blickhalten: aus");
    }
    private void put(String name,String text){TextView v=values.get(name);if(v!=null)v.setText(text);}
    private void save(){preferences.save(config);}
    void recenter(){pointerAt=SystemClock.uptimeMillis();reference=latest==null?null:latest.clone();pose=VrMath.IDENTITY.clone();resetDwell();updateGaze();}
    private void resetDwell(){stableHit=null;stableSince=0;dwellLatched=false;dwellProgress=0;}
    private void updateGaze(){
        hit=VrScreenGeometry.gaze(pose,config,screen);
        updateDockFocus(VrPointerPolicy.interactive(SystemClock.uptimeMillis(),pointerAt,pressAt!=0)?hit:null);
    }
    @Override public void onSensorChanged(SensorEvent e){
        if(stopped)return;float[] rotation=new float[9],screen=new float[9];SensorManager.getRotationMatrixFromVector(rotation,e.values);
        int r=activity.getWindowManager().getDefaultDisplay().getRotation();
        int x=SensorManager.AXIS_X,y=SensorManager.AXIS_Y;
        if(r==Surface.ROTATION_90){x=SensorManager.AXIS_Y;y=SensorManager.AXIS_MINUS_X;}
        else if(r==Surface.ROTATION_180){x=SensorManager.AXIS_MINUS_X;y=SensorManager.AXIS_MINUS_Y;}
        else if(r==Surface.ROTATION_270){x=SensorManager.AXIS_MINUS_Y;y=SensorManager.AXIS_X;}
        if(!SensorManager.remapCoordinateSystem(rotation,x,y,screen))return;
        latest=screen;
        if(reference==null||r!=lastRotation){reference=screen.clone();lastRotation=r;resetDwell();}
        pose=VrMath.relative(reference,screen);updateGaze();
        if(!VrPointerPolicy.interactive(SystemClock.uptimeMillis(),pointerAt,pressAt!=0)){resetDwell();return;}
        if(!config.dwell||!isReady()||!firstFrame||dragBusy||pressAt!=0){dwellProgress=0;return;}
        long now=SystemClock.uptimeMillis();
        if(hit==null){resetDwell();return;}
        if(!VrMath.near(stableHit,hit,.025f)){stableHit=hit;stableSince=now;dwellLatched=false;dwellProgress=0;return;}
        if(!dwellLatched){
            dwellProgress=Math.min(1f,(now-stableSince)/(float)dwellMillis);
            if(dwellProgress>=1f&&now-lastClick>900){dwellLatched=true;click(hit);}
        }
    }
    @Override public void onAccuracyChanged(Sensor s,int accuracy){}
    private void triggerDown(){
        if(pressAt!=0)return;
        long now=SystemClock.uptimeMillis();
        wakeOnly=!VrPointerPolicy.interactive(now,pointerAt,false);
        pressAt=now;pointerAt=now;resetDwell();updateGaze();
    }
    private void triggerUp(){
        if(pressAt==0)return;
        long now=SystemClock.uptimeMillis(),duration=now-pressAt;
        pointerAt=now;pressAt=0;boolean wake=wakeOnly;wakeOnly=false;
        if(duration>=750){recenter();return;}
        updateGaze();
        if(!wake&&isReady()&&firstFrame){click(hit);dwellLatched=true;}
        else resetDwell();
    }
    boolean handleKey(KeyEvent e){
        int code=e.getKeyCode();
        if(code==KeyEvent.KEYCODE_BACK&&popupActive()){if(e.getAction()==KeyEvent.ACTION_UP)back();return true;}
        if(code==KeyEvent.KEYCODE_DPAD_UP||code==KeyEvent.KEYCODE_DPAD_DOWN||code==KeyEvent.KEYCODE_PAGE_UP||code==KeyEvent.KEYCODE_PAGE_DOWN){
            if(e.getAction()==KeyEvent.ACTION_DOWN&&isReady()){pointerAt=SystemClock.uptimeMillis();scroll(code==KeyEvent.KEYCODE_DPAD_UP||code==KeyEvent.KEYCODE_PAGE_UP?-1:1);}
            return true;
        }
        if(code==KeyEvent.KEYCODE_BUTTON_B){if(e.getAction()==KeyEvent.ACTION_UP){if(cinema)setCinema(false);else back();}return true;}
        if(code!=KeyEvent.KEYCODE_DPAD_CENTER&&code!=KeyEvent.KEYCODE_ENTER&&code!=KeyEvent.KEYCODE_BUTTON_A&&code!=KeyEvent.KEYCODE_SPACE&&code!=KeyEvent.KEYCODE_VOLUME_UP)return false;
        if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0)triggerDown();
        if(e.getAction()==KeyEvent.ACTION_UP)triggerUp();return true;
    }
    private void click(VrMath.Hit h){
        if(stopped||!ready||!firstFrame||latest==null||h==null||shell==null||dragBusy||shell.getWidth()==0||shell.getHeight()==0)return;
        long now=SystemClock.uptimeMillis();if(now-lastClick<180)return;lastClick=now;
        float x=Math.min(shell.getWidth()-1,h.u*shell.getWidth()),y=Math.min(shell.getHeight()-1,h.v*shell.getHeight());
        motion(now,now,MotionEvent.ACTION_DOWN,x,y);if(!stopped)motion(now,now+1,MotionEvent.ACTION_UP,x,y);if(popupBridge!=null)popupBridge.refresh();
    }
    private void motion(long down,long time,int action,float x,float y){
        if(stopped||shell==null)return;
        MotionEvent e=MotionEvent.obtain(down,time,action,x,y,0);e.setSource(InputDevice.SOURCE_TOUCHSCREEN);
        try{shell.dispatchTouchEvent(e);}finally{e.recycle();}
    }
    private void scroll(int direction){
        // Dock clicks run inside shell.dispatchTouchEvent(ACTION_UP). A nested
        // ACTION_DOWN there can lose its touch target when the outer event finishes.
        // Run scroll commands on the next UI turn instead.
        if(direction!=0)main.post(()->scrollNow(direction));
    }
    private void scrollNow(int direction){
        if(!isReady())return;
        if(popupBridge!=null&&popupBridge.scroll(direction)){resetDwell();return;}
        if(settings!=null){settings.smoothScrollBy(0,VrScrollPolicy.step(direction,settings.getHeight()));return;}
        if(host.vrScroll(direction)){resetDwell();return;}
        if(dragBusy||contentHost==null||contentHost.getHeight()<dp(60))return;
        dragBusy=true;long down=SystemClock.uptimeMillis();float x=contentHost.getWidth()*.52f;
        float mid=contentHost.getHeight()*.5f,half=VrScrollPolicy.step(direction,contentHost.getHeight())*.5f;
        float start=mid+half,end=mid-half;
        motion(down,down,MotionEvent.ACTION_DOWN,x,start);
        for(int i=1;i<=7;i++){final int step=i;main.postDelayed(()->{if(!stopped)motion(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_MOVE,x,start+(end-start)*step/7f);},i*23L);}
        main.postDelayed(()->{if(!stopped)motion(down,SystemClock.uptimeMillis(),MotionEvent.ACTION_UP,x,end);dragBusy=false;resetDwell();},265);
    }
    void stop(){
        if(stopped)return;stopped=true;ready=false;
        if(popupBridge!=null){popupBridge.stop();popupBridge=null;}
        main.removeCallbacksAndMessages(null);if(sensors!=null)sensors.unregisterListener(this);
        detach(appRoot);if(presentation!=null){presentation.setOnDismissListener(null);try{presentation.dismiss();}catch(RuntimeException ignored){}presentation=null;}
        if(virtualDisplay!=null){try{virtualDisplay.setSurface(null);virtualDisplay.release();}catch(RuntimeException ignored){}virtualDisplay=null;}
        if(glView!=null){if(renderer!=null)glView.queueEvent(renderer::release);try{glView.onPause();}catch(RuntimeException ignored){}}
        if(!oldKeepAwake)activity.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        activity.setRequestedOrientation(oldOrientation);
    }
    private final class VrSurface extends GLSurfaceView {
        VrSurface(Context c){super(c);}
        @Override public boolean onTouchEvent(MotionEvent e){switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:triggerDown();return true;
            case MotionEvent.ACTION_UP:triggerUp();return true;
            case MotionEvent.ACTION_CANCEL:pointerAt=SystemClock.uptimeMillis();pressAt=0;wakeOnly=false;resetDwell();return true;
            default:return true;}}
    }
    private final class Renderer implements GLSurfaceView.Renderer {
        private int texture,program,flat,vertexCount,screenWidth,screenHeight;
        private SurfaceTexture stream;
        private Surface surface;
        private final AtomicBoolean frame=new AtomicBoolean();
        private final float[] texMatrix=new float[16],view=new float[16],projection=new float[16],model=new float[16],pv=new float[16];
        private FloatBuffer mesh,point,grid;
        private final float[] cursorPoint=new float[3];
        private VrMath.Config meshConfig;
        private VrScreenGeometry.Spec meshScreen;
        private boolean hasImage;
        private final float[] distortion=new float[4];
        private float physicalW=.15f,physicalH=.068f;
        private VrMath.Config cachedConfig;
        private VrOptics frameOptics,cachedOptics;
        private final VrOptics.Eye[] eyes=new VrOptics.Eye[2];
        private VrOptics.Eye frameEye;
        private static final String DEFORM="uniform float warp;uniform float calibrated;uniform vec4 optic;uniform vec4 coeff;uniform vec4 screenOpt;uniform vec4 extraCoeff;uniform vec2 inverseBound;"
            +"float radial(float r){float r2=r*r;float p=extraCoeff.w;p=extraCoeff.z+r2*p;p=extraCoeff.y+r2*p;p=extraCoeff.x+r2*p;p=coeff.w+r2*p;p=coeff.z+r2*p;p=coeff.y+r2*p;p=coeff.x+r2*p;return r*(1.+r2*p);}"
            +"vec2 bend(vec2 q){if(calibrated<.5)return q*(1.+warp*min(dot(q,q),4.));vec2 t=q*optic.xy+optic.zw;float r=length(t);if(r<.00001)return screenOpt.zw;"
            +"float lo=0.;float hi=inverseBound.x;float end=radial(hi);float rr;if(r>=end){rr=hi+(r-end)/max(.05,inverseBound.y);}else{for(int i=0;i<16;i++){float m=(lo+hi)*.5;if(radial(m)<r)lo=m;else hi=m;}rr=(lo+hi)*.5;}"
            +"vec2 p=(t*(rr/r))/screenOpt.xy;return p*(1.+warp*min(dot(p,p),4.))+screenOpt.zw;}";
        @Override public void onSurfaceCreated(javax.microedition.khronos.opengles.GL10 unused,javax.microedition.khronos.egl.EGLConfig cfg){
            try{
                release();
                program=link(
                    "attribute vec3 pos;attribute vec2 uv;uniform mat4 mvp;uniform mat4 texMat;varying mediump vec2 tc;varying mediump float panelV;"+DEFORM+"void main(){vec4 p=mvp*vec4(pos,1.);if(p.w>0.001){p.xy=bend(p.xy/p.w)*p.w;}gl_Position=p;tc=(texMat*vec4(uv,0.,1.)).xy;panelV=uv.y;}",
                    "#extension GL_OES_EGL_image_external : require\nprecision mediump float;uniform samplerExternalOES image;uniform float floatingBoundary;varying mediump vec2 tc;varying mediump float panelV;void main(){vec4 c=texture2D(image,tc);if(panelV<floatingBoundary){float m=max(c.r,max(c.g,c.b));float a=smoothstep(.008,.09,m)*mix(.72,1.,smoothstep(.22,.70,m));if(a<.008)discard;gl_FragColor=vec4(c.rgb,a);}else gl_FragColor=vec4(c.rgb,1.);}");
                flat=link(
                    "attribute vec3 pos;uniform mat4 mvp;uniform float size;"+DEFORM+"void main(){vec4 p=mvp*vec4(pos,1.);if(p.w>0.001){p.xy=bend(p.xy/p.w)*p.w;}gl_Position=p;gl_PointSize=size;}",
                    "precision mediump float;uniform vec4 color;uniform float point;void main(){if(point>0.5){float r=length(gl_PointCoord-vec2(.5));if(r>.49||r<.19)discard;}gl_FragColor=color;}");
                int[] t=new int[1];GLES20.glGenTextures(1,t,0);texture=t[0];GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,texture);
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_MIN_FILTER,GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_MAG_FILTER,GLES20.GL_LINEAR);
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_WRAP_S,GLES20.GL_CLAMP_TO_EDGE);
                GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,GLES20.GL_TEXTURE_WRAP_T,GLES20.GL_CLAMP_TO_EDGE);
                int[] maxTexture=new int[1];GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE,maxTexture,0);
                final VrMath.Viewport existing=displayViewport;
                final VrMath.Viewport layout=existing!=null?existing:VrMath.viewport(phoneDensityDpi,maxTexture[0]);
                stream=new SurfaceTexture(texture);stream.setDefaultBufferSize(layout.width,layout.height);stream.setOnFrameAvailableListener(s->frame.set(true));
                surface=new Surface(stream);final Surface destination=surface;final SurfaceTexture destinationBuffer=stream;
                Matrix.setIdentityM(texMatrix,0);mesh=null;meshConfig=null;meshScreen=null;point=buffer(new float[3]);grid=grid();
                GLES20.glClearColor(.026f,.033f,.047f,1f);GLES20.glDisable(GLES20.GL_DEPTH_TEST);GLES20.glEnable(GLES20.GL_SCISSOR_TEST);
                main.post(()->displayReady(destination,destinationBuffer,layout));
            }catch(RuntimeException|LinkageError failure){main.post(()->fail("OpenGL-VR ist auf diesem Gerät nicht verfügbar."));}
        }
        @Override public void onSurfaceChanged(javax.microedition.khronos.opengles.GL10 gl,int w,int h){screenWidth=w;screenHeight=h;
            android.util.DisplayMetrics dm=new android.util.DisplayMetrics();activity.getWindowManager().getDefaultDisplay().getRealMetrics(dm);
            physicalW=VrMath.clamp(w/Math.max(100f,dm.xdpi)*.0254f,.10f,.22f,.15f);
            physicalH=VrMath.clamp(h/Math.max(100f,dm.ydpi)*.0254f,.045f,.11f,.068f);
            cachedConfig=null;
        }
        @Override public void onDrawFrame(javax.microedition.khronos.opengles.GL10 ignored){
            if(program==0||screenWidth<2||screenHeight<1)return;
            if(frame.getAndSet(false)&&stream!=null)try{
                stream.updateTexImage();stream.getTransformMatrix(texMatrix);
                if(!hasImage){hasImage=true;main.post(()->{if(!stopped){firstFrame=true;main.removeCallbacks(startupTimeout);}});}
            }catch(RuntimeException failure){main.post(()->fail("VR-Bild konnte nicht übertragen werden."));return;}
            VrMath.Config c=config;VrScreenGeometry.Spec shape=screen;float[] r=pose;
            float opacity=VrPointerPolicy.alpha(SystemClock.uptimeMillis(),pointerAt,pressAt!=0);
            VrMath.Hit cursor=opacity>0?VrScreenGeometry.gaze(r,c,shape):null;
            if(mesh==null||shape!=meshScreen||meshConfig==null||meshConfig.width!=c.width||meshConfig.distance!=c.distance||meshConfig.x!=c.x||meshConfig.y!=c.y){
                int nx=shape.mode==VrScreenGeometry.Mode.FLAT?28:48,ny=shape.mode==VrScreenGeometry.Mode.FLAT?18:30;
                float[] vertices=VrScreenGeometry.mesh(c,shape,nx,ny);
                if(mesh!=null&&mesh.capacity()==vertices.length){mesh.clear();mesh.put(vertices);mesh.position(0);}
                else mesh=buffer(vertices);
                vertexCount=vertices.length/5;meshConfig=c;meshScreen=shape;
            }
            frameOptics=calibration;
            if(cachedConfig!=c||cachedOptics!=frameOptics){
                cachedConfig=c;cachedOptics=frameOptics;
                for(int eye=0;eye<2;eye++)eyes[eye]=frameOptics.calibrated&&frameOptics.enabled?frameOptics.eye(c,eye,physicalW,physicalH):null;
            }
            for(int eye=0;eye<2;eye++){
                frameEye=eyes[eye];
                int x=eye==0?0:screenWidth/2,w=eye==0?screenWidth/2:screenWidth-screenWidth/2;
                GLES20.glViewport(x,0,w,screenHeight);GLES20.glScissor(x,0,w,screenHeight);GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
                VrMath.view(r,(eye==0?-1:1)*c.ipd/2f,view);project(c,eye,w);
                Matrix.multiplyMM(pv,0,projection,0,view,0);
                if(showGrid&&!cinema)drawGrid(c);
                if(hasImage)drawScreen(c);
                if(opacity>0)drawPointer(c,shape,cursor,opacity);
            }
        }
        private void project(VrMath.Config c,int eye,int w){
            VrOptics.Eye e=frameEye;
            if(e==null){Matrix.perspectiveM(projection,0,c.fov,w/(float)screenHeight,.05f,25f);return;}
            Matrix.frustumM(projection,0,-e.left*.05f,e.right*.05f,-e.bottom*.05f,e.top*.05f,.05f,25f);
        }
        private void lens(int program,VrMath.Config c,boolean enabled){
            boolean correct=enabled&&frameOptics.enabled;
            boolean calibrated=correct&&frameEye!=null;
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program,"warp"),correct?c.warp:0);
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program,"calibrated"),calibrated?1:0);
            if(calibrated){
                VrOptics.Eye e=frameEye;
                for(int i=0;i<4;i++)distortion[i]=frameOptics.coefficient(i);
                GLES20.glUniform4f(GLES20.glGetUniformLocation(program,"optic"),e.opticX,e.opticY,e.opticCenterX,e.opticCenterY);
                GLES20.glUniform4fv(GLES20.glGetUniformLocation(program,"coeff"),1,distortion,0);
                GLES20.glUniform4f(GLES20.glGetUniformLocation(program,"screenOpt"),e.tanX,e.tanY,e.centerX,e.centerY);
                GLES20.glUniform2f(GLES20.glGetUniformLocation(program,"inverseBound"),e.limit,e.slope);
                for(int i=0;i<4;i++)distortion[i]=frameOptics.coefficient(i+4);
                GLES20.glUniform4fv(GLES20.glGetUniformLocation(program,"extraCoeff"),1,distortion,0);
            }
        }
        private void drawScreen(VrMath.Config c){
            GLES20.glUseProgram(program);int p=GLES20.glGetAttribLocation(program,"pos"),u=GLES20.glGetAttribLocation(program,"uv");
            mesh.position(0);GLES20.glVertexAttribPointer(p,3,GLES20.GL_FLOAT,false,20,mesh);GLES20.glEnableVertexAttribArray(p);
            mesh.position(3);GLES20.glVertexAttribPointer(u,2,GLES20.GL_FLOAT,false,20,mesh);GLES20.glEnableVertexAttribArray(u);
            matrix(program,"mvp",pv);matrix(program,"texMat",texMatrix);lens(program,c,true);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES,texture);
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program,"image"),0);
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program,"floatingBoundary"),floatingBoundary);
            GLES20.glEnable(GLES20.GL_BLEND);GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES,0,vertexCount);GLES20.glDisable(GLES20.GL_BLEND);
            GLES20.glDisableVertexAttribArray(p);GLES20.glDisableVertexAttribArray(u);
        }
        private void drawGrid(VrMath.Config c){
            GLES20.glUseProgram(flat);int location=GLES20.glGetAttribLocation(flat,"pos");
            grid.position(0);GLES20.glVertexAttribPointer(location,3,GLES20.GL_FLOAT,false,0,grid);GLES20.glEnableVertexAttribArray(location);
            matrix(flat,"mvp",pv);lens(flat,c,true);
            GLES20.glUniform1f(GLES20.glGetUniformLocation(flat,"point"),0);GLES20.glUniform1f(GLES20.glGetUniformLocation(flat,"size"),1);
            GLES20.glUniform4f(GLES20.glGetUniformLocation(flat,"color"),.073f,.096f,.132f,1);GLES20.glDrawArrays(GLES20.GL_LINES,0,grid.capacity()/3);GLES20.glDisableVertexAttribArray(location);
        }
        private void drawPointer(VrMath.Config c,VrScreenGeometry.Spec shape,VrMath.Hit cursor,float opacity){
            GLES20.glUseProgram(flat);int p=GLES20.glGetAttribLocation(flat,"pos");
            if(cursor==null)java.util.Arrays.fill(cursorPoint,0);
            else VrScreenGeometry.point(c,shape,cursor.u,cursor.v,cursorPoint,0);
            point.position(0);point.put(cursorPoint);point.position(0);
            GLES20.glEnable(GLES20.GL_BLEND);GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA,GLES20.GL_ONE_MINUS_SRC_ALPHA);
            GLES20.glVertexAttribPointer(p,3,GLES20.GL_FLOAT,false,0,point);GLES20.glEnableVertexAttribArray(p);
            if(cursor==null){Matrix.setIdentityM(model,0);if(frameEye!=null)Matrix.translateM(model,0,frameEye.centerX,frameEye.centerY,0);matrix(flat,"mvp",model);}else matrix(flat,"mvp",pv);
            lens(flat,c,cursor!=null);
            GLES20.glUniform1f(GLES20.glGetUniformLocation(flat,"point"),1);
            GLES20.glUniform1f(GLES20.glGetUniformLocation(flat,"size"),Math.max(12,screenHeight*.015f));
            GLES20.glUniform4f(GLES20.glGetUniformLocation(flat,"color"),.035f,.055f,.07f,opacity);GLES20.glDrawArrays(GLES20.GL_POINTS,0,1);
            GLES20.glUniform1f(GLES20.glGetUniformLocation(flat,"size"),Math.max(8,screenHeight*.010f));
            GLES20.glUniform4f(GLES20.glGetUniformLocation(flat,"color"),1f-dwellProgress*.5f,1,1,opacity);GLES20.glDrawArrays(GLES20.GL_POINTS,0,1);
            GLES20.glDisableVertexAttribArray(p);GLES20.glDisable(GLES20.GL_BLEND);
        }
        private void matrix(int pr,String key,float[] m){GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(pr,key),1,false,m,0);}
        private FloatBuffer grid(){
            java.util.ArrayList<Float> list=new java.util.ArrayList<>();
            for(int i=-7;i<=7;i++)line(list,i,-1.7f,-1,i,-1.7f,-14);
            for(int z=-2;z>=-14;z--)line(list,-7,-1.7f,z,7,-1.7f,z);
            float[] a=new float[list.size()];for(int i=0;i<a.length;i++)a[i]=list.get(i);return buffer(a);
        }
        private void line(java.util.List<Float> l,float... f){
            // Subdivide world lines so the same radial correction applies between
            // endpoints as well as to the browser, video and cursor meshes.
            int n=Math.max(1,(int)Math.ceil(Math.hypot(f[3]-f[0],f[5]-f[2])*2));
            for(int i=0;i<n;i++)for(int j=0;j<2;j++)for(int k=0;k<3;k++)l.add(f[k]+(f[k+3]-f[k])*(i+j)/n);
        }
        private FloatBuffer buffer(float[] a){FloatBuffer b=ByteBuffer.allocateDirect(a.length*4).order(ByteOrder.nativeOrder()).asFloatBuffer();b.put(a);b.position(0);return b;}
        private int compile(int kind,String code){int s=GLES20.glCreateShader(kind);GLES20.glShaderSource(s,code);GLES20.glCompileShader(s);int[] ok=new int[1];GLES20.glGetShaderiv(s,GLES20.GL_COMPILE_STATUS,ok,0);if(ok[0]==0){String log=GLES20.glGetShaderInfoLog(s);GLES20.glDeleteShader(s);throw new IllegalStateException(log);}return s;}
        private int link(String v,String f){int vs=compile(GLES20.GL_VERTEX_SHADER,v),fs=compile(GLES20.GL_FRAGMENT_SHADER,f),p=GLES20.glCreateProgram();GLES20.glAttachShader(p,vs);GLES20.glAttachShader(p,fs);GLES20.glLinkProgram(p);GLES20.glDeleteShader(vs);GLES20.glDeleteShader(fs);int[] ok=new int[1];GLES20.glGetProgramiv(p,GLES20.GL_LINK_STATUS,ok,0);if(ok[0]==0){GLES20.glDeleteProgram(p);throw new IllegalStateException("VR shader link");}return p;}
        void release(){
            hasImage=false;frame.set(false);
            if(surface!=null){surface.release();surface=null;}if(stream!=null){stream.release();stream=null;}
            if(texture!=0){int[] t={texture};GLES20.glDeleteTextures(1,t,0);texture=0;}
            if(program!=0){GLES20.glDeleteProgram(program);program=0;}if(flat!=0){GLES20.glDeleteProgram(flat);flat=0;}
        }
    }
}
