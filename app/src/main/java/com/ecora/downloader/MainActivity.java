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
    private static final int BG = Color.rgb(16,22,29), CARD = Color.rgb(28,38,48),
            ACCENT = Color.rgb(107,226,208), TEXT = Color.rgb(236,246,250),
            MUTED = Color.rgb(154,172,184), BORDER = Color.rgb(58,76,89);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private static final int MAX_TABS = 12, MAX_PROBES = 3;
    private final ArrayList<BrowserTab> tabs = new ArrayList<>();
    private final HashSet<WebView> popupProbes = new HashSet<>();
    private BrowserTab activeTab;
    private final Bookmarks bookmarks=new Bookmarks();
    private final SiteExceptions exceptions=new SiteExceptions();
    private static final NetworkBlocker NETWORK=BlocklistUpdater.POLICY;
    private Button blocklistButton,blocklistUpdateButton;
    private TextView blocklistStatus;
    private AlertDialog blocklistDialog;
    private Switch networkSwitch;
    private Button networkLogButton;
    private Button bookmarkButton,bookmarkListButton;
    private final class BrowserTab {
        WebView view;
        final NavigationGuard guard = new NavigationGuard();
        final BlockedLog log = new BlockedLog();
        final LinkedHashMap<String, Item> items = new LinkedHashMap<>();
        String page = "", title = "";
        boolean recovering, closed;
        boolean overlayProtection = true;
        int hiddenOverlays, overlayRequest;
        BrowserTab popupSource;
        BlockedLog.Entry popupEntry;
        String lastReportedUrl="";
        volatile int generation;
        android.graphics.Bitmap preview;
    }
    private FrameLayout appRoot, content, fullscreen, webContainer;
    private LinearLayout floatingTools, tabOverview, tabGrid;
    private TextView tabOverviewCount;
    private ProgressBar reloadIndicator;
    private BrowserTab slideOrigin, slideTarget;
    private ValueAnimator tabSlideAnimator;
    private float slideDx;
    private Dialog protectionDialog;
    private Switch protectionSwitch, internalSwitch, overlaySwitch;
    private boolean bindingProtection;
    private TextView protectionCount;
    private LinearLayout browserPanel, mediaPanel, playerPanel, downloadsPanel, results, toolsPanel;
    private EditText address;
    private TextView mediaSummary, playerTitle, playerStatus;
    private Button browserTab, mediaTab, playerTab, downloadsTab, back, forward, tabCountButton, blockedLabel, mediaCounter, foldButton;
    private String overlayScript = "";
    private boolean toolsExpanded = false;
    private TextView downloadsSummary;
    private ListView downloadsList;
    private final ArrayList<DownloadRow> downloadRows=new ArrayList<>();
    private BaseAdapter downloadAdapter;
    private final ExecutorService downloadReader=Executors.newSingleThreadExecutor();
    private boolean queryingDownloads;
    private final Runnable downloadPoll=new Runnable(){
        @Override public void run(){
            if(closed||paused||!"downloads".equals(selectedTab))return;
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
    private static final int STORAGE_PERMISSION_REQUEST=73;
    private static final class DownloadSpec {
        final String url,name,mime;
        final long size;
        DownloadSpec(String url,String name,String mime,long size){this.url=url;this.name=name;this.mime=mime;this.size=size;}
    }
    private BaseAdapter logAdapter;
    private BrowserTab loggedTab;
    private WebView web;
    private VideoView video;
    private Button playerPlay,playerFullscreenButton;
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
            if(!paused&&(protectionDialog!=null||blocklistDialog!=null))refreshNetworkControls();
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
        loadBookmarks();loadExceptions();loadNetworkSettings();installNetworkWorkerFilter();
        try (java.io.InputStream input = getAssets().open("overlay_blocker.js");
             java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096]; int n;
            while ((n = input.read(buffer)) != -1) data.write(buffer,0,n);
            overlayScript = data.toString("UTF-8");
        } catch (java.io.IOException e) { android.util.Log.e("Downloader","Overlay-Script fehlt",e); }
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        appRoot = new FrameLayout(this);
        LinearLayout root=vertical();root.setBackgroundColor(BG);root.setFocusableInTouchMode(true);
        appRoot.addView(root,new FrameLayout.LayoutParams(-1,-1));setContentView(appRoot);
        fullscreen=new FrameLayout(this);fullscreen.setBackgroundColor(Color.BLACK);
        fullscreen.setVisibility(View.GONE);

        SwipeToolbar bar=new SwipeToolbar();
        bar.setGravity(Gravity.CENTER_VERTICAL);bar.setPadding(dp(4),dp(2),dp(4),dp(2));
        bar.setBackgroundColor(BG);
        back=iconButton("back","Zurück",23);forward=iconButton("forward","Vorwärts",23);
        back.setOnClickListener(v->stepHistory(-1));forward.setOnClickListener(v->stepHistory(1));
        bar.addView(back,new LinearLayout.LayoutParams(dp(40),dp(48)));
        bar.addView(forward,new LinearLayout.LayoutParams(dp(40),dp(48)));
        address=new EditText(this);address.setTextColor(TEXT);address.setHintTextColor(MUTED);
        address.setTextSize(14);address.setSingleLine(true);address.setSelectAllOnFocus(true);
        address.setHint("https://…");address.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        address.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
        address.setPadding(dp(12),0,dp(12),0);address.setBackground(shape(CARD,0,24));
        LinearLayout.LayoutParams addrParams=new LinearLayout.LayoutParams(0,dp(40),1);
        addrParams.setMargins(dp(2),0,dp(2),0);bar.addView(address,addrParams);
        address.setOnEditorActionListener((t,a,e)->{
            if(a==android.view.inputmethod.EditorInfo.IME_ACTION_GO||a==android.view.inputmethod.EditorInfo.IME_ACTION_DONE||
                (e!=null&&e.getKeyCode()==android.view.KeyEvent.KEYCODE_ENTER&&e.getAction()==android.view.KeyEvent.ACTION_DOWN)){navigate();return true;}
            return false;
        });
        bookmarkButton=iconButton("bookmark","Lesezeichen",23);
        bookmarkButton.setOnClickListener(v->toggleBookmark());bookmarkButton.setOnLongClickListener(v->{showBookmarks();return true;});
        bar.addView(bookmarkButton,new LinearLayout.LayoutParams(dp(42),dp(48)));
        tabCountButton=button("1",false);tabCountButton.setTextSize(15);tabCountButton.setPadding(0,0,0,0);
        tabCountButton.setBackground(new android.graphics.drawable.InsetDrawable(shape(BG,TEXT,7),dp(8),dp(9),dp(8),dp(9)));
        tabCountButton.setOnClickListener(v->showTabOverview());bar.addView(tabCountButton,new LinearLayout.LayoutParams(dp(45),dp(48)));
        root.addView(bar,new LinearLayout.LayoutParams(-1,dp(52)));topToolbar=bar;

        content=new FrameLayout(this);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        buildBrowser();buildFloatingTools();buildMedia();buildPlayer();buildDownloads();
        floatingTools.bringToFront();
        buildTabOverview();
        appRoot.addView(fullscreen,new FrameLayout.LayoutParams(-1,-1));
        root.requestFocus();openTab(null);
        handler.postDelayed(poll,1000);
    }

    private final class IconOnlyButton extends Button {
        private UiIcon icon;
        IconOnlyButton(){super(MainActivity.this);setAllCaps(false);setMinWidth(0);setMinimumWidth(0);setMinHeight(0);setMinimumHeight(0);}
        void putIcon(UiIcon value){icon=value;invalidate();}
        @Override protected void onDraw(android.graphics.Canvas canvas){
            super.onDraw(canvas);if(icon==null)return;
            int size=icon.getIntrinsicWidth(),left=(getWidth()-size)/2,top=(getHeight()-size)/2;
            icon.setBounds(left,top,left+size,top+size);icon.draw(canvas);
        }
    }
    private Button iconButton(String icon,String description,int size){
        Button b=new IconOnlyButton();b.setContentDescription(description);b.setPadding(0,0,0,0);
        b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x226BE2D0),null,shape(CARD,0,18)));
        setIcon(b,icon,TEXT,size,false);return b;
    }
    private void setIcon(Button b,String icon,int color,int size,boolean above){
        UiIcon d=new UiIcon(icon,color,dp(size));
        if(b instanceof IconOnlyButton){((IconOnlyButton)b).putIcon(d);return;}
        if(above)b.setCompoundDrawables(null,d,null,null);
        else b.setCompoundDrawables(d,null,null,null);
        b.setCompoundDrawablePadding(dp(3));b.setGravity(Gravity.CENTER);
    }
    private void setToolDestination(Button b,String icon,boolean active){
        b.setTextColor(active?ACCENT:TEXT);b.setBackground(shape(active?0x1836CBB7:Color.TRANSPARENT,0,10));
        setIcon(b,icon,active?ACCENT:TEXT,24,true);
    }
    private void buildFloatingTools(){
        floatingTools=vertical();floatingTools.setGravity(Gravity.RIGHT);floatingTools.setClipChildren(false);
        FrameLayout.LayoutParams fp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.RIGHT);fp.setMargins(0,0,dp(3),0);
        content.addView(floatingTools,fp);
        LinearLayout pill=horizontal();pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setBackground(new android.graphics.drawable.InsetDrawable(shape(0xDD10161D,0,24),0,dp(3),0,dp(9)));
        foldButton=iconButton("down","Navigation ausklappen",15);
        foldButton.setOnClickListener(v->setToolsExpanded(!toolsExpanded));
        pill.addView(foldButton,new LinearLayout.LayoutParams(dp(34),dp(40)));
        blockedLabel=button("0",false);blockedLabel.setTextSize(11);blockedLabel.setPadding(dp(3),0,dp(3),0);blockedLabel.setBackgroundColor(Color.TRANSPARENT);
        setIcon(blockedLabel,"shield",ACCENT,14,false);blockedLabel.setOnClickListener(v->{if(activeTab!=null){setToolsExpanded(false);showLog(activeTab);}});
        pill.addView(blockedLabel,new LinearLayout.LayoutParams(dp(54),dp(40)));
        mediaCounter=button("0",false);mediaCounter.setTextSize(11);mediaCounter.setPadding(dp(3),0,dp(3),0);mediaCounter.setBackgroundColor(Color.TRANSPARENT);
        setIcon(mediaCounter,"film",TEXT,14,false);mediaCounter.setOnClickListener(v->{scan();show("media");});
        pill.addView(mediaCounter,new LinearLayout.LayoutParams(dp(45),dp(40)));
        floatingTools.addView(pill,new LinearLayout.LayoutParams(-2,dp(40)));
        toolsPanel=vertical();toolsPanel.setPadding(dp(5),dp(6),dp(5),dp(5));toolsPanel.setBackground(shape(0xF51C2630,BORDER,14));
        browserTab=button("Browser",false);mediaTab=button("Medien",false);playerTab=button("Player",false);downloadsTab=button("Downloads",false);
        Button[] buttons={browserTab,mediaTab,playerTab,downloadsTab};
        String[] icons={"globe","film","play","download"};
        for(int r=0;r<2;r++){
            LinearLayout row=horizontal();
            for(int c=0;c<2;c++){int i=r*2+c;Button b=buttons[i];b.setTextSize(12);b.setPadding(0,dp(8),0,dp(5));
                setToolDestination(b,icons[i],i==0);row.addView(b,new LinearLayout.LayoutParams(0,dp(65),1));}
            toolsPanel.addView(row);
        }
        browserTab.setOnClickListener(v->show("browser"));
        mediaTab.setOnClickListener(v->{scan();show("media");});
        playerTab.setOnClickListener(v->show("player"));
        downloadsTab.setOnClickListener(v->openDownloads());
        bookmarkListButton=button("Lesezeichen",false);bookmarkListButton.setTextSize(12);
        bookmarkListButton.setOnClickListener(v->{setToolsExpanded(false);showBookmarks();});
        toolsPanel.addView(bookmarkListButton,new LinearLayout.LayoutParams(-1,dp(36)));
        LinearLayout.LayoutParams menuParams=new LinearLayout.LayoutParams(dp(202),-2);menuParams.gravity=Gravity.RIGHT;
        floatingTools.addView(toolsPanel,menuParams);setToolsExpanded(false);
    }
    private void setToolsExpanded(boolean enabled){
        toolsExpanded=enabled;if(toolsPanel==null)return;
        toolsPanel.setVisibility(enabled?View.VISIBLE:View.GONE);
        setIcon(foldButton,enabled?"up":"down",TEXT,15,false);
        foldButton.setContentDescription(enabled?"Navigation einklappen":"Navigation ausklappen");
    }
    private void buildBrowser(){
        browserPanel=vertical();content.addView(browserPanel,new FrameLayout.LayoutParams(-1,-1));
        webContainer=new PullRefreshContainer();browserPanel.addView(webContainer,new LinearLayout.LayoutParams(-1,-1));
        reloadIndicator=new ProgressBar(this);reloadIndicator.setIndeterminateTintList(ColorStateList.valueOf(ACCENT));
        reloadIndicator.setBackground(shape(CARD,0,24));reloadIndicator.setPadding(dp(8),dp(8),dp(8),dp(8));
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(dp(42),dp(42),Gravity.TOP|Gravity.CENTER_HORIZONTAL);p.topMargin=dp(5);
        webContainer.addView(reloadIndicator,p);reloadIndicator.setVisibility(View.GONE);
    }

    private void buildTabOverview(){
        tabOverview=vertical();tabOverview.setBackgroundColor(BG);tabOverview.setClickable(true);tabOverview.setPadding(dp(14),dp(10),dp(14),dp(10));
        LinearLayout header=horizontal();header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(text("Tabs",24,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
        Button add=button("+ Neuer Tab",true);add.setOnClickListener(v->{if(tabs.size()>=MAX_TABS){toast("Maximal "+MAX_TABS+" Tabs.");return;}hideTabOverview();openTab(null);address.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(address,InputMethodManager.SHOW_IMPLICIT);});
        header.addView(add,new LinearLayout.LayoutParams(-2,dp(42)));
        Button close=iconButton("close","Tab-Übersicht schließen",23);close.setOnClickListener(v->hideTabOverview());
        header.addView(close,new LinearLayout.LayoutParams(dp(46),dp(48)));
        tabOverview.addView(header);
        tabOverviewCount=text("",13,MUTED,false);tabOverviewCount.setPadding(0,dp(6),0,dp(12));tabOverview.addView(tabOverviewCount);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        tabGrid=vertical();scroll.addView(tabGrid,new ScrollView.LayoutParams(-1,-2));tabOverview.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        appRoot.addView(tabOverview,new FrameLayout.LayoutParams(-1,-1));tabOverview.setVisibility(View.GONE);
    }
    private boolean overviewVisible(){return tabOverview!=null&&tabOverview.getVisibility()==View.VISIBLE;}
    private void showTabOverview(){
        if(activeTab==null||closed)return;
        cancelWebContext();cancelTabSlide();setToolsExpanded(false);
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);address.clearFocus();
        capturePreview(activeTab);tabOverview.setVisibility(View.VISIBLE);tabOverview.bringToFront();refreshTabs();
    }
    private void hideTabOverview(){if(tabOverview!=null)tabOverview.setVisibility(View.GONE);}
    private void capturePreview(BrowserTab tab){
        if(tab==null||tab.closed||tab.view==null||tab.page.isEmpty()||tab.view.getVisibility()!=View.VISIBLE||browserPanel.getVisibility()!=View.VISIBLE)return;
        int w=tab.view.getWidth(),h=tab.view.getHeight();if(w<=0||h<=0)return;
        try{
            float scale=Math.min(1f,Math.min(260f/w,420f/h));
            android.graphics.Bitmap bitmap=android.graphics.Bitmap.createBitmap(Math.max(1,Math.round(w*scale)),Math.max(1,Math.round(h*scale)),android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas=new android.graphics.Canvas(bitmap);canvas.scale(scale,scale);tab.view.draw(canvas);tab.preview=bitmap;
        }catch(RuntimeException|OutOfMemoryError ignored){}
    }
    private String tabTitle(BrowserTab tab){
        String title=tab.title;if(title==null||title.trim().isEmpty())title=Uri.parse(tab.page).getHost();
        return title==null||title.trim().isEmpty()?"Neuer Tab":title;
    }
    private View tabCard(BrowserTab tab){
        boolean selected=tab==activeTab;
        LinearLayout card=vertical();card.setPadding(dp(9),dp(6),dp(9),dp(9));card.setBackground(shape(CARD,selected?ACCENT:BORDER,13));
        LinearLayout titleRow=horizontal();titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title=text(tabTitle(tab),14,TEXT,true);title.setSingleLine();title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titleRow.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button close=iconButton("close","Tab schließen: "+tabTitle(tab),16);close.setOnClickListener(v->closeTab(tab));
        titleRow.addView(close,new LinearLayout.LayoutParams(dp(36),dp(38)));card.addView(titleRow);
        String host=Uri.parse(tab.page).getHost();TextView site=text(host==null?"":host,11,MUTED,false);
        site.setSingleLine();site.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(site);
        ImageView picture=new ImageView(this);picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        picture.setBackground(shape(BG,0,8));picture.setClipToOutline(true);
        if(tab.preview!=null)picture.setImageBitmap(tab.preview);
        else {picture.setImageDrawable(new UiIcon("globe",MUTED,dp(35)));picture.setScaleType(ImageView.ScaleType.CENTER);}
        LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(145));pp.topMargin=dp(8);card.addView(picture,pp);
        TextView status=text(selected?"Aktiv":" ",11,ACCENT,true);status.setPadding(0,dp(5),0,0);card.addView(status);
        card.setContentDescription(tabTitle(tab)+(selected?", aktiver Tab":""));card.setOnClickListener(v->{hideTabOverview();selectTab(tab);});
        return card;
    }
    private void refreshTabs(){
        if(closed||tabCountButton==null)return;
        tabCountButton.setText(String.valueOf(tabs.size()));tabCountButton.setContentDescription(tabs.size()+" offene Tabs, Tab-Übersicht");
        if(!overviewVisible())return;
        tabOverviewCount.setText(tabs.size()+(tabs.size()==1?" offener Tab":" offene Tabs"));
        tabGrid.removeAllViews();
        int columns=getResources().getConfiguration().screenWidthDp>=600?3:2;
        for(int n=0;n<tabs.size();n+=columns){
            LinearLayout row=horizontal();row.setPadding(0,0,0,dp(10));
            for(int i=0;i<columns;i++){
                LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(4),0,dp(4),0);
                row.addView(n+i<tabs.size()?tabCard(tabs.get(n+i)):new View(this),p);
            }
            tabGrid.addView(row);
        }
    }

    /** Intercept only horizontal motion on browser chrome, never on a focused address editor. */
    private final class SwipeToolbar extends LinearLayout {
        float startX,startY;boolean eligible,dragging;
        final int slop=ViewConfiguration.get(MainActivity.this).getScaledTouchSlop();
        SwipeToolbar(){super(MainActivity.this);setOrientation(HORIZONTAL);}
        @Override public boolean onInterceptTouchEvent(MotionEvent e){
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    cancelTabSlide();startX=e.getX();startY=e.getY();dragging=false;
                    eligible=!paused&&activeTab!=null&&tabs.size()>1&&"browser".equals(selectedTab)&&!overviewVisible()&&!address.hasFocus()&&customView==null;
                    break;
                case MotionEvent.ACTION_MOVE:
                    if(eligible&&GesturePolicy.horizontal(e.getX()-startX,e.getY()-startY,Math.max(slop,dp(12)))){
                        dragging=true;updateTabSlide(e.getX()-startX);return true;
                    }
                    if(Math.abs(e.getY()-startY)>slop*2)eligible=false;
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_UP:eligible=false;break;
            }
            return super.onInterceptTouchEvent(e);
        }
        @Override public void requestDisallowInterceptTouchEvent(boolean disallow){
            // Let the parent's direction lock see the drag when editing has not started.
            if(disallow&&eligible&&!dragging)return;
            super.requestDisallowInterceptTouchEvent(disallow);
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            if(!dragging)return super.onTouchEvent(e);
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_MOVE: updateTabSlide(e.getX()-startX);break;
                case MotionEvent.ACTION_UP:
                    finishTabSlide(e.getX()-startX);dragging=false;eligible=false;break;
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
                        e.getY()<=dp(136)&&"browser".equals(selectedTab)&&!toolsExpanded&&!overviewVisible()&&slideOrigin==null;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx=e.getX()-x,dy=e.getY()-y;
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
        tab.view=createWeb(tab);tabs.add(tab);
        webContainer.addView(tab.view,0,new FrameLayout.LayoutParams(-1,-1));
        return tab;
    }
    private void openTab(String url) {
        BrowserTab tab=createTab(true);
        if(tab==null){toast("Maximal "+MAX_TABS+" Tabs.");return;}
        selectTab(tab);
        if(url!=null&&MediaClassifier.https(url)){tab.guard.authorize(url);tab.page=url;address.setText(url);tab.view.loadUrl(url);}
        else if(tabs.size()>1)address.requestFocus();
    }

    private void selectTab(BrowserTab tab) {
        if(tab.closed)return;
        cancelWebContext();cancelTabSlide();hideTabOverview();hideReloadIndicator();
        if(activeTab!=null&&!activeTab.closed)activeTab.view.setTranslationY(0);
        if(protectionDialog!=null)protectionDialog.dismiss();
        if(customView!=null)exitFullscreen();
        if(activeTab!=null&&activeTab!=tab){
            capturePreview(activeTab);activeTab.view.onPause();activeTab.view.setVisibility(View.GONE);
        }
        activeTab=tab;web=tab.view;web.setVisibility(View.VISIBLE);if(!paused)web.onResume();
        address.setText(tab.page);address.clearFocus();
        show("browser");refreshTabs();refreshControls();updateResults();scan();
    }

    private void closeTab(BrowserTab tab){
        if(tab.closed)return;
        if(activeTab==tab&&customView!=null)exitFullscreen();
        boolean reopen=overviewVisible();if(activeTab==tab)cancelWebContext();cancelTabSlide();
        int index=tabs.indexOf(tab);tabs.remove(tab);tab.closed=true;tab.preview=null;
        boolean wasActive=activeTab==tab;
        if(wasActive){activeTab=null;web=null;}
        webContainer.removeView(tab.view);tab.view.stopLoading();tab.view.destroy();
        if(wasActive){
            if(tabs.isEmpty())openTab(null);
            else selectTab(tabs.get(Math.min(index,tabs.size()-1)));
        }else refreshTabs();
        if(reopen&&!overviewVisible())showTabOverview();
    }

    private void refreshControls(){
        if(activeTab==null)return;
        BrowserTab tab=activeTab;
        blockedLabel.setText(String.valueOf(tab.log.count()));
        blockedLabel.setContentDescription("Schutzcenter, "+tab.log.count()+" Navigationsversuche");
        setIcon(blockedLabel,tab.guard.enabled()?"shield":"shield-off",tab.guard.enabled()?ACCENT:MUTED,14,false);
        mediaCounter.setText(String.valueOf(tab.items.size()));
        mediaCounter.setContentDescription(tab.items.size()+" Medien, Medien öffnen");
        setIcon(mediaCounter,"film",TEXT,14,false);
        back.setEnabled(web.canGoBack());forward.setEnabled(web.canGoForward());
        back.setAlpha(back.isEnabled()?1f:.38f);forward.setAlpha(forward.isEnabled()?1f:.38f);
        refreshProtectionSwitches(tab);refreshBookmarkButton();
    }

    private void cancelWebContext(){
        webContextSerial++;
        if(webContextDialog!=null){AlertDialog d=webContextDialog;webContextDialog=null;d.dismiss();}
    }
    private boolean contextCurrent(BrowserTab tab,int generation,int serial,String page){
        return !closed&&!paused&&!isFinishing()&&!tab.closed&&tab==activeTab
            &&tab.generation==generation&&webContextSerial==serial&&java.util.Objects.equals(page,tab.page)
            &&"browser".equals(selectedTab)&&!overviewVisible()&&customView==null&&slideOrigin==null;
    }
    private boolean handleWebLongPress(BrowserTab tab,WebView view){
        if(closed||paused||tab.closed||tab!=activeTab||!"browser".equals(selectedTab)||overviewVisible()||customView!=null)return false;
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
    private WebView createWeb(final BrowserTab tab) {
        WebView view=new WebView(this);view.setBackgroundColor(BG);
        WebSettings s=view.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(true);s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(true);s.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(view,false);
        view.setOnTouchListener((v,event)->{if(event.getActionMasked()==MotionEvent.ACTION_DOWN)webContextSerial++;return false;});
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
                return capturePopup(tab,entry,result);
            }
            @Override public void onCloseWindow(WebView w){
                if(!closed&&!tab.closed)handler.post(()->{if(!closed&&!tab.closed)closeTab(tab);});
            }
            @Override public void onReceivedTitle(WebView w,String title){
                if(tab.closed)return;
                tab.title=title==null?"":title;refreshTabs();
            }
            @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
            @Override public void onGeolocationPermissionsShowPrompt(String o,GeolocationPermissions.Callback c){c.invoke(o,false,false);}
            @Override public void onShowCustomView(View v,CustomViewCallback c){
                if(tab!=activeTab||customView!=null){c.onCustomViewHidden();return;}
                customView=v;customCallback=c;fullscreen.addView(v,new FrameLayout.LayoutParams(-1,-1));fullscreen.setVisibility(View.VISIBLE);fullscreen.bringToFront();
            }
            @Override public void onHideCustomView(){if(tab==activeTab)exitFullscreen();}
        });
        view.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){
                String url=req.getUrl().toString();
                if(!req.isForMainFrame())return !MediaClassifier.https(url);
                if(tab.guard.allowsPopup()&&"about:blank".equals(url))return false;
                identifyOpenedPopup(tab,url);
                if(!tab.guard.allowMainFrame(url,req.isRedirect())){
                    if(exceptions.contains(url)){
                        recordNavigation(tab,url,"Weiterleitung",true);
                        tab.lastReportedUrl=url;tab.guard.authorize(url);return false;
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
                if(tab.closed)return;
                if(tab.guard.allowsPopup()&&"about:blank".equals(url))return;
                identifyOpenedPopup(tab,url);
                if(!tab.guard.allowMainFrame(url,false)&&exceptions.contains(url)){
                    if(!url.equals(tab.lastReportedUrl))recordNavigation(tab,url,"Weiterleitung",true);
                    tab.lastReportedUrl=url;tab.guard.authorize(url);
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
                tab.guard.started(url);tab.generation++;tab.page=url;tab.title="";tab.items.clear();tab.hiddenOverlays=0;tab.preview=null;
                if(tab==activeTab){if(!address.hasFocus())address.setText(url);updateResults();refreshControls();}
                refreshTabs();
            }
            @Override public void doUpdateVisitedHistory(WebView w,String url,boolean reload){
                if(tab.closed||!MediaClassifier.https(url)||!tab.guard.allowMainFrame(url,false))return;
                tab.page=url;
                if(tab==activeTab){if(!address.hasFocus())address.setText(url);refreshControls();}
            }
            @Override public void onPageCommitVisible(WebView w,String url){
                if(!tab.closed && tab.guard.allowMainFrame(url,false))scanOverlays(tab);
            }
            @Override public void onPageFinished(WebView w,String url){
                if(tab.closed)return;
                if(MediaClassifier.https(url)&&tab.guard.allowMainFrame(url,false)){
                    tab.guard.finished(url);tab.recovering=false;tab.page=url;
                    if(tab!=activeTab)scanOverlays(tab);
                    if(tab==activeTab){if(!address.hasFocus())address.setText(url);scan();}
                }
                if(tab==activeTab){hideReloadIndicator();refreshControls();}refreshTabs();
            }
            @Override public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError err){
                if(r.isForMainFrame()&&tab==activeTab){hideReloadIndicator();toast("Seite konnte nicht geladen werden.");}
            }
        });
        return view;
    }

    // A popup is never shown. Probe only the URL reported by WebView; deny all network,
    // scripts, storage and file access, and dispose the probe promptly.
    private boolean capturePopup(BrowserTab tab,BlockedLog.Entry entry,android.os.Message result){
        if(closed||popupProbes.size()>=MAX_PROBES||result==null||!(result.obj instanceof WebView.WebViewTransport))return false;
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
                        if(exceptions.contains(url)&&tab==activeTab&&!paused&&tabs.size()<MAX_TABS){
                            entry.allowed=true;
                            openTab(url);
                        }
                        refreshLog(tab);
                    }
                });
            }
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){if(req.isForMainFrame())capture(req.getUrl().toString());return true;}
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap favicon){if(popupProbes.contains(probe)){capture(url);w.stopLoading();}}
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
        String body=main?"<!doctype html><html lang='de'><meta charset='utf-8'><meta name='viewport' content='width=device-width, initial-scale=1'><title>Netzwerkblocker</title><body style='background:#10161d;color:#ecf6fa;font:16px sans-serif;padding:24px'><h2>Durch Netzwerkblocker blockiert</h2><p>Freigaben findest du im Schutzcenter unter Netzwerkprotokoll.</p></body></html>":"";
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
        if(networkLogButton!=null)networkLogButton.setText("Netzwerkprotokoll · "+NETWORK.total()+" blockiert  ›");
        long when=BlocklistUpdater.updatedAt();
        String date=when>0?new SimpleDateFormat("dd.MM.yy HH:mm",Locale.GERMANY).format(new Date(when)):"App-Stand";
        boolean running=BlocklistUpdater.running(),failed=BlocklistUpdater.failed();
        if(blocklistButton!=null)blocklistButton.setText("Blocklisten · "+(running?"Aktualisiere…":date)+"  ›");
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
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle("Netzwerkprotokoll · "+NETWORK.total())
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
    private void loadExceptions(){
        for(String key:getSharedPreferences("site_exceptions",MODE_PRIVATE).getStringSet("hosts",new HashSet<String>()))
            exceptions.restore(key);
    }
    private void saveExceptions(){
        getSharedPreferences("site_exceptions",MODE_PRIVATE).edit().putStringSet("hosts",new HashSet<>(exceptions.snapshot())).apply();
        if(loggedTab!=null)refreshLog(loggedTab);
    }
    private void confirmException(String url){
        String key=SiteExceptions.key(url);
        if(key==null)return;
        if(exceptions.contains(url)){
            exceptions.revoke(url);saveExceptions();toast("Website wieder blockiert");return;
        }
        new AlertDialog.Builder(this).setTitle("Website entblocken?")
            .setMessage(key+"\n\nAlle HTTPS-Adressen dieser Website werden künftig als Ausnahme zugelassen, auch bei aktivem Seitenschutz.")
            .setNegativeButton("Abbrechen",null).setPositiveButton("Entblocken",(d,w)->{
                exceptions.allow(url);saveExceptions();toast("Website entblockt");
            }).show();
    }
    private void showExceptions(){
        ArrayList<String> keys=new ArrayList<>(exceptions.snapshot());
        if(keys.isEmpty()){toast("Keine entblockten Websites");return;}
        new AlertDialog.Builder(this).setTitle("Entblockte Websites")
            .setItems(keys.toArray(new String[0]),(d,index)->{
                String url="https://"+keys.get(index);
                new AlertDialog.Builder(this).setTitle("Freigabe entfernen?")
                    .setMessage(keys.get(index)).setNegativeButton("Abbrechen",null)
                    .setPositiveButton("Blockieren",(confirm,w)->{
                        exceptions.revoke(url);saveExceptions();toast("Website wieder blockiert");
                    }).show();
            }).setNegativeButton("Schließen",null).show();
    }
    private void refreshLog(BrowserTab tab){
        if(loggedTab==tab&&logAdapter!=null){if(protectionCount!=null)protectionCount.setText(tab.log.count()+" Versuche");logAdapter.notifyDataSetChanged();}
    }
    private Switch protectionToggle(String title){
        Switch s=new Switch(this);s.setText(title);s.setTextSize(14);s.setTextColor(TEXT);
        s.setPadding(dp(2),0,dp(4),0);s.setShowText(false);
        int[][] states={{android.R.attr.state_checked},{}};s.setThumbTintList(new ColorStateList(states,new int[]{ACCENT,MUTED}));
        s.setTrackTintList(new ColorStateList(states,new int[]{0xAA6BE2D0,0xFF45525D}));
        return s;
    }
    private void refreshProtectionSwitches(BrowserTab tab){
        if(loggedTab!=tab||protectionSwitch==null)return;
        bindingProtection=true;
        protectionSwitch.setChecked(tab.guard.enabled());
        internalSwitch.setChecked(tab.guard.internalAllowed());internalSwitch.setEnabled(tab.guard.enabled());internalSwitch.setAlpha(tab.guard.enabled()?1f:.45f);
        overlaySwitch.setChecked(tab.overlayProtection);overlaySwitch.setEnabled(!overlayScript.isEmpty());
        overlaySwitch.setText("Werbe-Overlays"+(tab.overlayProtection?" · "+tab.hiddenOverlays+" ausgeblendet":""));
        if(networkSwitch!=null)networkSwitch.setChecked(NETWORK.enabled());
        refreshNetworkControls();
        bindingProtection=false;
    }
    private void showLog(BrowserTab tab){
        if(protectionDialog!=null)protectionDialog.dismiss();
        loggedTab=tab;
        final Dialog dialog=new Dialog(this);protectionDialog=dialog;
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout body=vertical();body.setPadding(dp(16),dp(8),dp(16),dp(12));body.setBackground(shape(CARD,BORDER,22));
        LinearLayout heading=horizontal();heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text("Schutzcenter",22,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
        Button dismiss=iconButton("close","Schutzcenter schließen",22);dismiss.setOnClickListener(v->dialog.dismiss());
        heading.addView(dismiss,new LinearLayout.LayoutParams(dp(42),dp(44)));body.addView(heading);
        protectionSwitch=protectionToggle("Seitenschutz");
        internalSwitch=protectionToggle("Interne Seitenwechsel");
        overlaySwitch=protectionToggle("Werbe-Overlays");
        networkSwitch=protectionToggle("Netzwerkblocker (appweit)");
        for(Switch s:new Switch[]{protectionSwitch,internalSwitch,overlaySwitch,networkSwitch})body.addView(s,new LinearLayout.LayoutParams(-1,dp(43)));
        networkLogButton=button("",false);networkLogButton.setTextSize(12);networkLogButton.setTextColor(ACCENT);
        networkLogButton.setOnClickListener(v->showNetworkLog());body.addView(networkLogButton,new LinearLayout.LayoutParams(-1,dp(38)));
        blocklistButton=button("",false);blocklistButton.setTextSize(12);blocklistButton.setTextColor(ACCENT);
        blocklistButton.setOnClickListener(v->showBlocklistSettings());body.addView(blocklistButton,new LinearLayout.LayoutParams(-1,dp(38)));
        networkSwitch.setOnCheckedChangeListener((v,enabled)->{
            if(bindingProtection)return;NETWORK.setEnabled(enabled);saveNetworkSettings();toast("Seite bei Bedarf neu laden");
        });
        protectionSwitch.setOnCheckedChangeListener((v,enabled)->{
            if(bindingProtection||tab.closed)return;tab.guard.setEnabled(enabled,tab.page);tab.recovering=false;refreshControls();
        });
        internalSwitch.setOnCheckedChangeListener((v,enabled)->{
            if(bindingProtection||tab.closed)return;tab.guard.setInternalAllowed(enabled,tab.page);tab.recovering=false;refreshControls();
        });
        overlaySwitch.setOnCheckedChangeListener((v,enabled)->{
            if(bindingProtection||tab.closed)return;tab.overlayProtection=enabled;
            if(!enabled)tab.hiddenOverlays=0;refreshProtectionSwitches(tab);scanOverlays(tab);
        });
        refreshProtectionSwitches(tab);
        View divider=new View(this);divider.setBackgroundColor(BORDER);
        LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(-1,dp(1));line.setMargins(0,dp(8),0,dp(10));body.addView(divider,line);
        LinearLayout logHeading=horizontal();logHeading.setGravity(Gravity.CENTER_VERTICAL);
        logHeading.addView(text("Navigationsprotokoll",16,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
        protectionCount=text(tab.log.count()+" Versuche",12,MUTED,false);logHeading.addView(protectionCount);body.addView(logHeading);
        final int[] filter={0};LinearLayout filters=horizontal();filters.setPadding(0,dp(8),0,dp(6));
        Button[] filterButtons={button("Alle",true),button("Blockiert",false),button("Erlaubt",false)};
        for(int i=0;i<filterButtons.length;i++){
            final int f=i;Button btn=filterButtons[i];btn.setTextSize(12);btn.setOnClickListener(v->{
                filter[0]=f;for(int j=0;j<filterButtons.length;j++)styleButton(filterButtons[j],j==f);refreshLog(tab);
            });
            LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(0,dp(36),1);fp.setMargins(dp(2),0,dp(2),0);filters.addView(btn,fp);
        }
        body.addView(filters);
        FrameLayout listArea=new FrameLayout(this);ListView list=new ListView(this);list.setDividerHeight(dp(1));
        TextView empty=text("Keine Navigationsversuche",13,MUTED,false);empty.setGravity(Gravity.CENTER);
        listArea.addView(list,new FrameLayout.LayoutParams(-1,-1));listArea.addView(empty,new FrameLayout.LayoutParams(-1,-1));list.setEmptyView(empty);
        logAdapter=new BaseAdapter(){
            private List<BlockedLog.Entry> entries=filtered();
            private List<BlockedLog.Entry> filtered(){
                List<BlockedLog.Entry> out=new ArrayList<>();
                for(BlockedLog.Entry entry:tab.log.snapshot()){
                    boolean allowed=entry.allowed||exceptions.contains(entry.url);
                    if(filter[0]==0||filter[0]==1&&!allowed||filter[0]==2&&allowed)out.add(entry);
                }return out;
            }
            @Override public void notifyDataSetChanged(){entries=filtered();super.notifyDataSetChanged();}
            @Override public boolean areAllItemsEnabled(){return false;}
            public int getCount(){return entries.size();}
            public Object getItem(int p){return entries.get(p);}
            public long getItemId(int p){return p;}
            @Override public boolean isEnabled(int p){return entries.get(p).openable();}
            public View getView(int p,View old,ViewGroup parent){
                BlockedLog.Entry e=entries.get(p);LinearLayout row=vertical();row.setPadding(dp(5),dp(10),dp(5),dp(10));
                String time=new SimpleDateFormat("HH:mm:ss",Locale.GERMANY).format(new Date(e.time));
                boolean exempt=exceptions.contains(e.url);
                String label=exempt?"Entblockt":e.allowed?"Erlaubt":"Blockiert";
                int color=(exempt||e.allowed)?ACCENT:0xFFF2B66D;
                LinearLayout meta=horizontal();meta.setGravity(Gravity.CENTER_VERTICAL);
                TextView reason=text(e.reason+" · "+time,12,MUTED,false);meta.addView(reason,new LinearLayout.LayoutParams(0,-2,1));
                TextView badge=text(label,11,color,true);badge.setPadding(dp(7),dp(3),dp(7),dp(3));badge.setBackground(shape(0xFF2A3742,0,9));meta.addView(badge);row.addView(meta);
                row.addView(text(e.url==null?"Zieladresse nicht verfügbar":e.url,13,TEXT,false));
                if(exempt&&!e.allowed)row.addView(text("Zuvor blockiert",11,MUTED,false));
                return row;
            }
        };
        list.setAdapter(logAdapter);body.addView(listArea,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout actions=horizontal();actions.setPadding(0,dp(7),0,0);
        Button exceptionsButton=button("Freigaben",false);exceptionsButton.setTextColor(ACCENT);exceptionsButton.setOnClickListener(v->showExceptions());
        actions.addView(exceptionsButton,new LinearLayout.LayoutParams(0,dp(42),1));
        Button clear=button("Leeren",false);clear.setOnClickListener(v->{tab.log.clear();refreshControls();refreshLog(tab);});
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(90),dp(42));cp.setMargins(dp(7),0,0,0);actions.addView(clear,cp);
        body.addView(actions);
        int availableHeight=appRoot.getHeight()>0?appRoot.getHeight():getResources().getDisplayMetrics().heightPixels;
        boolean compactSheet=availableHeight<dp(620);
        if(compactSheet){
            listArea.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(185)));
            ScrollView sheetScroll=new ScrollView(this);sheetScroll.setFillViewport(true);
            sheetScroll.addView(body,new ScrollView.LayoutParams(-1,-2));dialog.setContentView(sheetScroll);
        }else dialog.setContentView(body);
        list.setOnItemClickListener((parent,row,pos,id)->{
            if(logAdapter==null)return;BlockedLog.Entry e=(BlockedLog.Entry)logAdapter.getItem(pos);
            if(!e.openable())return;String url=e.url;boolean exempt=exceptions.contains(url);
            new AlertDialog.Builder(this).setTitle(SiteExceptions.key(url))
                .setItems(new String[]{"In neuem Tab öffnen",exempt?"Website wieder blockieren":"Website entblocken","Link kopieren"},(d,which)->{
                    if(which==0)new AlertDialog.Builder(this).setTitle("In neuem Tab öffnen?").setMessage(url)
                        .setNegativeButton("Abbrechen",null).setPositiveButton("Öffnen",(confirm,w)->{
                            if(tabs.size()>=MAX_TABS){toast("Maximal "+MAX_TABS+" Tabs.");return;}
                            dialog.dismiss();openTab(url);
                        }).show();
                    else if(which==1)confirmException(url);else copyText(url);
                }).show();
        });
        dialog.setOnDismissListener(d->{if(protectionDialog==dialog){protectionDialog=null;loggedTab=null;logAdapter=null;protectionSwitch=null;internalSwitch=null;overlaySwitch=null;networkSwitch=null;networkLogButton=null;blocklistButton=null;protectionCount=null;if(blocklistDialog!=null)blocklistDialog.dismiss();}});
        dialog.show();
        android.view.Window w=dialog.getWindow();if(w!=null){
            w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.BOTTOM);
            int available=appRoot.getHeight();if(available<=0)available=getResources().getDisplayMetrics().heightPixels;
            w.setLayout(-1,Math.min(dp(680),(int)(available*(compactSheet?.98f:.88f))));
        }
    }

    private void buildMedia(){
        mediaPanel=vertical(); mediaPanel.setPadding(dp(14),dp(42),dp(14),dp(8));
        content.addView(mediaPanel,new FrameLayout.LayoutParams(-1,-1));
        mediaPanel.addView(text("Medien",24,TEXT,true));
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
        playerPanel=vertical();playerPanel.setPadding(dp(12),dp(42),dp(12),dp(12));content.addView(playerPanel,new FrameLayout.LayoutParams(-1,-1));
        playerTitle=text("Player",24,TEXT,true);playerPanel.addView(playerTitle);
        playerStatus=text("Kein Video ausgewählt",13,MUTED,false);playerStatus.setPadding(0,dp(5),0,dp(12));playerPanel.addView(playerStatus);
        FrameLayout stage=new FrameLayout(this);stage.setBackgroundColor(Color.BLACK);
        video=new VideoView(this);stage.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        playerPanel.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        video.setOnPreparedListener(mp->{playerReady=true;playerStatus.setText("Lokale Datei");if(!paused&&"player".equals(selectedTab))video.start();updatePlayerControls();});
        video.setOnCompletionListener(mp->{playerStatus.setText("Wiedergabe beendet");updatePlayerControls();});
        video.setOnErrorListener((mp,what,extra)->{playerReady=false;playerStatus.setText("Datei nicht direkt abspielbar");updatePlayerControls();return true;});
        LinearLayout actions=horizontal();actions.setGravity(Gravity.CENTER);actions.setPadding(0,dp(8),0,dp(4));
        Button before=button("−10 s",false);before.setOnClickListener(v->seekRelative(-10000));actions.addView(before,new LinearLayout.LayoutParams(dp(64),dp(48)));
        playerPlay=iconButton("play","Abspielen",28);playerPlay.setBackground(shape(ACCENT,0,28));setIcon(playerPlay,"play",BG,26,false);
        playerPlay.setOnClickListener(v->{if(!playerReady)return;if(video.isPlaying())video.pause();else video.start();updatePlayerControls();});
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
        LinearLayout footer=horizontal();footer.setGravity(Gravity.CENTER_VERTICAL);
        Button stop=button("Stoppen",false);stop.setOnClickListener(v->{if(playerReady){video.pause();video.seekTo(0);playerStatus.setText("Wiedergabe gestoppt");updatePlayerControls();}});footer.addView(stop,new LinearLayout.LayoutParams(0,dp(40),1));
        playerFullscreenButton=iconButton("fullscreen","Vollbild",22);playerFullscreenButton.setOnClickListener(v->{if(playerReady)setPlayerFullscreen(!playerFullscreen);});footer.addView(playerFullscreenButton,new LinearLayout.LayoutParams(dp(48),dp(44)));
        playerPanel.addView(footer);
        externalPlayerButton=button("Mit anderer App öffnen",false);
        externalPlayerButton.setVisibility(View.GONE);externalPlayerButton.setOnClickListener(v->{if(localPlayerDownloadId>=0)openDownloadedExternal(localPlayerDownloadId);});
        LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,dp(42));ep.setMargins(0,dp(5),0,0);playerPanel.addView(externalPlayerButton,ep);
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
        boolean playing=playerReady&&video.isPlaying();
        setIcon(playerPlay,playing?"pause":"play",BG,26,false);playerPlay.setContentDescription(playing?"Pause":"Abspielen");
        playerPlay.setEnabled(playerReady);playerPlay.setAlpha(playerReady?1f:.45f);
        int duration=playerReady?Math.max(0,video.getDuration()):0,position=playerReady?Math.max(0,video.getCurrentPosition()):0;
        playerSeek.setEnabled(duration>0);playerDuration.setText(formatTime(duration));
        if(!seekingPlayer){playerElapsed.setText(formatTime(position));playerSeek.setProgress(duration>0?(int)(position*1000L/duration):0);}
        playerFullscreenButton.setEnabled(playerReady);
    }
    private void setPlayerFullscreen(boolean enabled){
        if(playerFullscreen==enabled)return;playerFullscreen=enabled;
        floatingTools.setVisibility(enabled?View.GONE:View.VISIBLE);
        playerTitle.setVisibility(enabled?View.GONE:View.VISIBLE);playerStatus.setVisibility(enabled?View.GONE:View.VISIBLE);
        playerPanel.setPadding(enabled?0:dp(12),enabled?0:dp(42),enabled?0:dp(12),enabled?0:dp(12));
        externalPlayerButton.setVisibility(!enabled&&localPlayerDownloadId>=0?View.VISIBLE:View.GONE);
        setIcon(playerFullscreenButton,enabled?"minimize":"fullscreen",TEXT,22,false);
        playerFullscreenButton.setContentDescription(enabled?"Vollbild beenden":"Vollbild");
        if(Build.VERSION.SDK_INT>=30){
            android.view.WindowInsetsController insets=getWindow().getInsetsController();
            if(insets!=null){
                insets.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                if(enabled)insets.hide(android.view.WindowInsets.Type.systemBars());
                else insets.show(android.view.WindowInsets.Type.systemBars());
            }
        }else getWindow().getDecorView().setSystemUiVisibility(enabled?
            View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY:0);
    }

    private void navigate(){
        String url=address.getText().toString().trim();
        if(!url.contains("://"))url="https://"+url;
        if(!MediaClassifier.https(url)){toast("Bitte eine gültige HTTPS-Adresse eingeben.");return;}
        navigateTo(url);
    }
    private void navigateTo(String url){
        if(activeTab==null||!MediaClassifier.https(url))return;
        cancelWebContext();
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);
        address.clearFocus();address.setText(url);show("browser");activeTab.recovering=false;activeTab.guard.authorize(url);web.loadUrl(url);
    }
    private void reloadCurrentPage(){
        BrowserTab tab=activeTab;
        if(tab==null||tab.closed||!MediaClassifier.https(tab.page))return;
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);
        address.clearFocus();address.setText(tab.page);show("browser");
        tab.recovering=false;tab.lastReportedUrl="";
        tab.guard.authorize(tab.page);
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
        activeTab.recovering=false;activeTab.guard.authorize(url);show("browser");web.goBackOrForward(offset);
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
            LinearLayout card=vertical();card.setPadding(dp(13),dp(12),dp(13),dp(12));card.setBackground(shape(CARD,BORDER,13));
            LinearLayout meta=horizontal();meta.setGravity(Gravity.CENTER_VERTICAL);
            TextView type=text(mediaFormat(i),12,TEXT,true);type.setBackground(shape(0xFF35434F,0,8));type.setPadding(dp(9),dp(5),dp(9),dp(5));meta.addView(type);
            meta.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            boolean candidate=i.kind.candidate();String state=i.playing?"Aktiv":candidate?"Kandidat":i.kind==MediaClassifier.Kind.EMBED?"Einbettung":"Nur im Browser";
            TextView badge=text(state,11,i.playing?BG:candidate?BG:TEXT,true);
            badge.setPadding(dp(9),dp(5),dp(9),dp(5));badge.setBackground(shape(i.playing?ACCENT:candidate?0xFFF2B66D:0xFF35434F,0,12));meta.addView(badge);card.addView(meta);
            card.addView(text(i.source,12,MUTED,false));
            TextView url=text(i.kind==MediaClassifier.Kind.BLOB?"Browserinterner Medienpuffer":i.url,13,TEXT,false);url.setTextIsSelectable(true);
            url.setPadding(0,dp(7),0,dp(8));card.addView(url);
            Button open=button("In neuem Tab öffnen",false);open.setTextColor(ACCENT);open.setBackground(shape(0xFF293640,0,10));
            boolean canOpen=MediaClassifier.https(i.url)&&i.kind!=MediaClassifier.Kind.BLOB;
            open.setEnabled(canOpen);open.setAlpha(canOpen?1f:.5f);
            open.setOnClickListener(v->openTab(i.url));
            card.addView(open,new LinearLayout.LayoutParams(-1,dp(42)));
            if(!canOpen&&i.kind==MediaClassifier.Kind.BLOB)
                card.addView(text("Nur im ursprünglichen Browser-Tab verfügbar.",11,MUTED,false));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,0,0,dp(9));results.addView(card,lp);
        }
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
        bookmarkButton.setContentDescription(saved?"Lesezeichen bearbeiten":"Lesezeichen hinzufügen");
        if(bookmarkListButton!=null)bookmarkListButton.setText("Lesezeichen "+bookmarks.size());
    }
    private void toggleBookmark(){
        if(activeTab==null||!MediaClassifier.https(activeTab.page)){showBookmarks();return;}
        String url=activeTab.page;
        Bookmarks.Entry saved=bookmarks.get(url);
        editBookmark(url,saved==null?activeTab.title:saved.title,saved!=null,null);
    }
    private void editBookmark(String url,String title,boolean existing,Runnable after){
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
    private void showBookmarks(){
        if(closed)return;
        final Dialog dialog=new Dialog(this);dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout body=vertical();body.setPadding(dp(14),dp(12),dp(14),dp(8));body.setBackgroundColor(BG);
        LinearLayout header=horizontal();header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(text("Lesezeichen",24,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
        Button close=iconButton("close","Lesezeichen schließen",23);close.setOnClickListener(v->dialog.dismiss());header.addView(close,new LinearLayout.LayoutParams(dp(44),dp(48)));body.addView(header);
        EditText query=new EditText(this);query.setSingleLine(true);query.setHint("Lesezeichen suchen");query.setTextSize(14);query.setPadding(dp(12),0,dp(12),0);query.setBackground(shape(CARD,BORDER,12));body.addView(query,new LinearLayout.LayoutParams(-1,dp(45)));
        ListView list=new ListView(this);list.setDividerHeight(dp(1));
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
                Button options=button("⋮",false);options.setTextSize(20);options.setContentDescription("Lesezeichenoptionen");options.setOnClickListener(v->new AlertDialog.Builder(MainActivity.this).setTitle(e.title)
                    .setItems(new String[]{"In neuem Tab öffnen","Bearbeiten / entfernen"},(d,which)->{if(which==0){if(tabs.size()>=MAX_TABS){toast("Maximal "+MAX_TABS+" Tabs.");return;}dialog.dismiss();openTab(e.url);}else editBookmark(e.url,e.title,true,this::refresh);}).show());
                row.addView(options,new LinearLayout.LayoutParams(dp(36),dp(42)));row.setOnClickListener(v->{dialog.dismiss();navigateTo(e.url);});return row;
            }
        }
        BookmarkAdapter adapter=new BookmarkAdapter();list.setAdapter(adapter);adapter.refresh();
        query.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){adapter.refresh();}
            public void afterTextChanged(android.text.Editable s){}
        });
        dialog.setContentView(body);
        list.setOnItemClickListener((parent,row,p,id)->{
            Bookmarks.Entry e=(Bookmarks.Entry)adapter.getItem(p);
            dialog.dismiss();navigateTo(e.url);
        });
        list.setOnItemLongClickListener((parent,row,p,id)->{
            Bookmarks.Entry e=(Bookmarks.Entry)adapter.getItem(p);
            new AlertDialog.Builder(this).setTitle(e.title).setItems(new String[]{"In neuem Tab öffnen","Bearbeiten / entfernen"},(d,which)->{
                if(which==0){
                    if(tabs.size()>=MAX_TABS){toast("Maximal "+MAX_TABS+" Tabs.");return;}
                    dialog.dismiss();openTab(e.url);
                }else editBookmark(e.url,e.title,true,adapter::refresh);
            }).show();return true;
        });
        dialog.show();dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);dialog.getWindow().setLayout(-1,-1);dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN|WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private void confirmDownload(String url,String disposition,String mime,long length){
        if(closed||paused||isFinishing()||pendingDownload!=null||(downloadDialog!=null&&downloadDialog.isShowing()))return;
        if(!DownloadPolicy.allowed(url,mime)){
            toast(DownloadPolicy.isManifest(url,mime)?"Stream-Playlist: kein direkter Dateidownload.":"Download-Adresse nicht unterstützt.");
            return;
        }
        if(!networkAllowsDownload(url))return;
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
                .setDescription("Downloader")
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,file)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            // Do not copy WebView cookies, session headers, referer or other authorization.
            if(spec.mime!=null&&!spec.mime.isEmpty())request.setMimeType(spec.mime);
            manager.enqueue(request);
            if("downloads".equals(selectedTab))refreshDownloads();
            toast("Download gestartet");
        }catch(RuntimeException e){toast("Download konnte nicht gestartet werden.");}
    }

    private void buildDownloads(){
        downloadsPanel=vertical();downloadsPanel.setPadding(dp(12),dp(42),dp(12),dp(8));
        content.addView(downloadsPanel,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout heading=horizontal();heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.addView(text("Downloads",24,TEXT,true),new LinearLayout.LayoutParams(0,-2,1));
        downloadsSummary=text("0 Downloads",13,MUTED,false);

        Button refresh=button("↻",false);refresh.setContentDescription("Downloads aktualisieren");
        refresh.setOnClickListener(v->refreshDownloads());heading.addView(refresh,new LinearLayout.LayoutParams(dp(44),dp(40)));
        downloadsPanel.addView(heading);downloadsPanel.addView(downloadsSummary);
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
                LinearLayout card=vertical();card.setPadding(dp(12),dp(10),dp(10),dp(10));card.setBackground(shape(CARD,BORDER,12));outer.addView(card);
                LinearLayout line=horizontal();line.setGravity(Gravity.CENTER_VERTICAL);
                ImageView file=new ImageView(MainActivity.this);file.setImageDrawable(new UiIcon("file",TEXT,dp(24)));file.setScaleType(ImageView.ScaleType.CENTER);
                line.addView(file,new LinearLayout.LayoutParams(dp(34),dp(46)));
                LinearLayout details=vertical();TextView title=text(row.name==null||row.name.isEmpty()?"Datei":row.name,15,TEXT,true);title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);details.addView(title);
                int percent=DownloadProgress.percent(row.done,row.total,row.complete());
                String sizes=formatBytes(Math.max(0,row.done))+(row.total>=0&&!row.complete()?" / "+formatBytes(row.total):"");
                details.addView(text(row.complete()?sizes:downloadStatus(row)+" · "+sizes,12,MUTED,false));line.addView(details,new LinearLayout.LayoutParams(0,-2,1));
                if(row.active()){
                    if(percent>=0)line.addView(text(percent+" %",13,TEXT,true));
                    Button cancel=iconButton("close","Download abbrechen",18);cancel.setOnClickListener(v->confirmCancelDownload(row));line.addView(cancel,new LinearLayout.LayoutParams(dp(38),dp(44)));
                }else if(row.complete()){
                    Button open=button("Öffnen",false);open.setTextColor(ACCENT);open.setBackground(shape(CARD,ACCENT,9));open.setOnClickListener(v->openDownloaded(row.id));
                    line.addView(open,new LinearLayout.LayoutParams(dp(80),dp(38)));
                }
                card.addView(line);
                if(row.active()){
                    ProgressBar progress=new ProgressBar(MainActivity.this,null,android.R.attr.progressBarStyleHorizontal);
                    progress.setProgressTintList(ColorStateList.valueOf(ACCENT));progress.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF384652));progress.setIndeterminateTintList(ColorStateList.valueOf(ACCENT));
                    progress.setIndeterminate(percent<0);if(percent>=0){progress.setMax(100);progress.setProgress(percent);}
                    LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(-1,dp(10));pp.setMargins(dp(34),dp(5),dp(5),0);card.addView(progress,pp);
                }
                return outer;
            }
        };
        downloadsList.setAdapter(downloadAdapter);
        downloadsList.setOnItemClickListener((parent,row,p,id)->{if(p>=0&&p<downloadRows.size()&&downloadRows.get(p).complete())openDownloaded(id);});
        downloadsPanel.addView(downloadsList,new LinearLayout.LayoutParams(-1,0,1));
        downloadsPanel.setVisibility(View.GONE);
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
                if(changed){downloadRows.clear();downloadRows.addAll(loaded);downloadAdapter.notifyDataSetChanged();}
                int running=0;for(DownloadRow row:loaded)if(row.active())running++;
                downloadsSummary.setText(loaded.isEmpty()?"Keine Downloads":loaded.size()+" Downloads"+(running>0?" · "+running+" aktiv":""));
            });
        });
    }
    private void confirmCancelDownload(DownloadRow row){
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
    private void openDownloaded(long id){
        try{
            DownloadManager manager=(DownloadManager)getSystemService(DOWNLOAD_SERVICE);
            Uri uri=manager.getUriForDownloadedFile(id);
            if(uri==null||!"content".equals(uri.getScheme())){toast("Datei nicht verfügbar.");refreshDownloads();return;}
            String mime=manager.getMimeTypeForDownloadedFile(id);
            if(mime!=null&&mime.startsWith("video/")){
                if(web!=null)web.evaluateJavascript("(function(){document.querySelectorAll('video').forEach(v=>v.pause());})()",null);
                show("player");playerReady=false;video.stopPlayback();String fileName="Heruntergeladenes Video";for(DownloadRow row:downloadRows)if(row.id==id&&row.name!=null)fileName=row.name;playerTitle.setText(fileName);playerStatus.setText("Datei wird geladen …");
                localPlayerDownloadId=id;externalPlayerButton.setVisibility(playerFullscreen?View.GONE:View.VISIBLE);video.setVideoURI(uri);updatePlayerControls();
            }else openDownloadedExternal(id);
        }catch(RuntimeException e){toast("Datei kann nicht geöffnet werden.");refreshDownloads();}
    }
    private void openDownloadedExternal(long id){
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
    private void openDownloads(){show("downloads");}

    private void show(String tab){
        if(!"player".equals(tab)&&playerFullscreen)setPlayerFullscreen(false);
        if(!"browser".equals(tab))cancelWebContext();
        selectedTab=tab;setToolsExpanded(false);hideTabOverview();
        topToolbar.setVisibility("browser".equals(tab)?View.VISIBLE:View.GONE);
        if(!"player".equals(tab)&&video!=null&&video.isPlaying())video.pause();
        browserPanel.setVisibility("browser".equals(tab)?View.VISIBLE:View.GONE);
        mediaPanel.setVisibility("media".equals(tab)?View.VISIBLE:View.GONE);
        playerPanel.setVisibility("player".equals(tab)?View.VISIBLE:View.GONE);
        downloadsPanel.setVisibility("downloads".equals(tab)?View.VISIBLE:View.GONE);
        setToolDestination(browserTab,"globe","browser".equals(tab));setToolDestination(mediaTab,"film","media".equals(tab));setToolDestination(playerTab,"play","player".equals(tab));setToolDestination(downloadsTab,"download","downloads".equals(tab));
        floatingTools.bringToFront();
        handler.removeCallbacks(downloadPoll);handler.removeCallbacks(playerPoll);
        if("downloads".equals(tab)&&!paused)downloadPoll.run();
        if("player".equals(tab)&&!paused)playerPoll.run();
    }
    private void exitFullscreen(){
        if(customView==null)return;fullscreen.removeView(customView);fullscreen.setVisibility(View.GONE);
        customView=null;if(customCallback!=null)customCallback.onCustomViewHidden();customCallback=null;
    }
    private void copyText(String raw){((ClipboardManager)getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Medienquelle",raw));toast("Kopiert");}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
    private int dp(float v){return (int)(v*getResources().getDisplayMetrics().density+0.5f);}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);return l;}
    private TextView text(String s,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);return t;
    }
    private GradientDrawable shape(int fill,int stroke,int radius){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(dp(radius));if(stroke!=0)g.setStroke(dp(1),stroke);return g;
    }
    private Button button(String text,boolean active){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(13);
        b.setMinHeight(0);b.setMinimumHeight(0);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setPadding(dp(7),0,dp(7),0);styleButton(b,active);return b;
    }
    private void styleButton(Button b,boolean active){b.setTextColor(active?BG:TEXT);b.setBackground(shape(active?ACCENT:CARD,active?0:BORDER,10));}
    @Override public void onConfigurationChanged(android.content.res.Configuration configuration){super.onConfigurationChanged(configuration);cancelTabSlide();refreshTabs();}
    @Override protected void onPause(){paused=true;cancelWebContext();cancelTabSlide();hideReloadIndicator();handler.removeCallbacks(downloadPoll);handler.removeCallbacks(playerPoll);if(web!=null)web.onPause();if(video!=null&&video.isPlaying())video.pause();super.onPause();}
    @Override protected void onResume(){super.onResume();paused=false;BlocklistUpdateJob.schedule(this,true);refreshNetworkControls();if(web!=null)web.onResume();handler.removeCallbacks(downloadPoll);if("downloads".equals(selectedTab))downloadPoll.run();handler.removeCallbacks(playerPoll);if("player".equals(selectedTab))playerPoll.run();}
    @Override public void onBackPressed(){
        if(customView!=null){exitFullscreen();return;}
        if(playerFullscreen){setPlayerFullscreen(false);return;}
        if(overviewVisible()){hideTabOverview();return;}
        if(toolsExpanded){setToolsExpanded(false);return;}
        if(!"browser".equals(selectedTab)){show("browser");return;}
        if(web!=null&&web.canGoBack()){stepHistory(-1);return;}
        if(tabs.size()>1&&activeTab!=null){closeTab(activeTab);return;}
        super.onBackPressed();
    }
    @Override protected void onDestroy(){
        closed=true;cancelWebContext();cancelTabSlide();if(protectionDialog!=null)protectionDialog.dismiss();handler.removeCallbacksAndMessages(null);downloadReader.shutdownNow();
        pendingDownload=null;if(downloadDialog!=null)downloadDialog.dismiss();
        if(video!=null)video.stopPlayback();
        for(WebView probe:new ArrayList<>(popupProbes))disposeProbe(probe);
        for(BrowserTab tab:new ArrayList<>(tabs)){tab.closed=true;tab.preview=null;webContainer.removeView(tab.view);tab.view.stopLoading();tab.view.destroy();}
        tabs.clear();super.onDestroy();
    }
}
