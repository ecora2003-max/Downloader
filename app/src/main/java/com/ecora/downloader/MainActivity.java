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
    }
    private FrameLayout content, fullscreen, webContainer;
    private LinearLayout browserPanel, mediaPanel, playerPanel, downloadsPanel, results, tabsRow, toolsPanel;
    private EditText address;
    private TextView mediaSummary, playerTitle, playerStatus;
    private Button browserTab, mediaTab, playerTab, downloadsTab, back, forward, reloadButton, protectionButton, internalButton, overlayButton, blockedLabel, foldButton;
    private String overlayScript = "";
    private boolean toolsExpanded = true;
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
    private MediaController controls;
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
        loadBookmarks();loadExceptions();
        try (java.io.InputStream input = getAssets().open("overlay_blocker.js");
             java.io.ByteArrayOutputStream data = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096]; int n;
            while ((n = input.read(buffer)) != -1) data.write(buffer,0,n);
            overlayScript = data.toString("UTF-8");
        } catch (java.io.IOException e) { android.util.Log.e("Downloader","Overlay-Script fehlt",e); }
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        FrameLayout all = new FrameLayout(this);
        all.addView(root,new FrameLayout.LayoutParams(-1,-1)); setContentView(all);
        fullscreen = new FrameLayout(this); fullscreen.setBackgroundColor(Color.BLACK);
        fullscreen.setVisibility(View.GONE); all.addView(fullscreen,new FrameLayout.LayoutParams(-1,-1));

        LinearLayout tabBar=horizontal();tabBar.setPadding(dp(8),dp(6),dp(8),dp(4));tabBar.setGravity(Gravity.CENTER_VERTICAL);
        HorizontalScrollView tabScroll=new HorizontalScrollView(this);tabScroll.setHorizontalScrollBarEnabled(false);
        tabsRow=horizontal();tabScroll.addView(tabsRow,new HorizontalScrollView.LayoutParams(-2,-1));
        tabBar.addView(tabScroll,new LinearLayout.LayoutParams(0,dp(40),1));
        Button newTab=button("+",false);newTab.setContentDescription("Neuer Tab");
        newTab.setOnClickListener(v->openTab(null));tabBar.addView(newTab,new LinearLayout.LayoutParams(dp(44),dp(40)));
        root.addView(tabBar);
        LinearLayout bar = horizontal(); bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(8),dp(2),dp(8),dp(7));
        back = button("‹",false); forward = button("›",false);
        back.setContentDescription("Zurück"); forward.setContentDescription("Vorwärts");
        back.setOnClickListener(v->stepHistory(-1));
        forward.setOnClickListener(v->stepHistory(1));
        bar.addView(back,new LinearLayout.LayoutParams(dp(34),dp(46)));
        bar.addView(forward,new LinearLayout.LayoutParams(dp(34),dp(46)));
        reloadButton=button("↻",false);reloadButton.setTextSize(21);
        reloadButton.setContentDescription("Webseite neu laden");
        reloadButton.setOnClickListener(v->reloadCurrentPage());
        LinearLayout.LayoutParams reloadParams=new LinearLayout.LayoutParams(dp(38),dp(46));
        reloadParams.setMargins(dp(3),0,0,0);bar.addView(reloadButton,reloadParams);
        address = new EditText(this); address.setTextColor(TEXT); address.setHintTextColor(MUTED);
        address.setTextSize(14); address.setSingleLine(true); address.setSelectAllOnFocus(true);
        address.setHint("https://…"); address.setInputType(17); address.setImeOptions(2);
        address.setPadding(dp(10),0,dp(10),0); address.setBackground(shape(CARD,BORDER,10));
        LinearLayout.LayoutParams addrParams = new LinearLayout.LayoutParams(0,dp(46),1);
        addrParams.setMargins(dp(5),0,dp(6),0); bar.addView(address,addrParams);
        address.setOnEditorActionListener((t,a,e)->{navigate();return true;});
        Button go = button("Los",true); go.setOnClickListener(v->navigate());
        bar.addView(go,new LinearLayout.LayoutParams(dp(46),dp(46)));
        bookmarkButton=button("☆",false);bookmarkButton.setTextSize(23);
        bookmarkButton.setOnClickListener(v->toggleBookmark());
        bookmarkButton.setOnLongClickListener(v->{showBookmarks();return true;});
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(dp(40),dp(46));bp.setMargins(dp(4),0,0,0);
        bar.addView(bookmarkButton,bp);root.addView(bar);
        LinearLayout foldRow=horizontal();foldRow.setGravity(Gravity.CENTER_VERTICAL);foldRow.setPadding(dp(12),0,dp(12),dp(5));
        foldButton=button("Werkzeuge ▲",false);foldButton.setOnClickListener(v->{
            toolsExpanded=!toolsExpanded;toolsPanel.setVisibility(toolsExpanded?View.VISIBLE:View.GONE);
            if(!toolsExpanded)show("browser");
            refreshControls();
        });
        foldRow.addView(foldButton,new LinearLayout.LayoutParams(0,dp(36),1));
        bookmarkListButton=button("Lesezeichen",false);bookmarkListButton.setOnClickListener(v->showBookmarks());
        LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(dp(108),dp(36));blp.setMargins(dp(5),0,0,0);
        foldRow.addView(bookmarkListButton,blp);root.addView(foldRow);
        toolsPanel=vertical();root.addView(toolsPanel);
        LinearLayout nav = horizontal(); nav.setPadding(dp(12),0,dp(12),dp(8));
        browserTab=button("Browser",true); mediaTab=button("Medien 0",false); playerTab=button("Player",false); downloadsTab=button("Downloads",false);
        for(Button b:new Button[]{browserTab,mediaTab,playerTab,downloadsTab}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,dp(44),1);
            p.setMargins(dp(2),0,dp(2),0); nav.addView(b,p);
        }
        browserTab.setOnClickListener(v->show("browser"));
        mediaTab.setOnClickListener(v->{scan();show("media");});
        playerTab.setOnClickListener(v->show("player"));
        downloadsTab.setOnClickListener(v->openDownloads());
        toolsPanel.addView(nav);
        buildProtection();
        content=new FrameLayout(this);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        buildBrowser(); buildMedia(); buildPlayer(); buildDownloads(); openTab(null);
        handler.postDelayed(poll,1000);
    }

    private void buildProtection() {
        LinearLayout info=vertical();info.setPadding(dp(12),dp(2),dp(12),dp(8));info.setBackgroundColor(CARD);
        LinearLayout protectRow=horizontal();
        protectionButton=button("Seitenschutz: AN",true);
        protectionButton.setOnClickListener(v->{
            if(activeTab==null)return;
            activeTab.guard.setEnabled(!activeTab.guard.enabled(),activeTab.page);
            activeTab.recovering=false;refreshControls();
        });
        protectRow.addView(protectionButton,new LinearLayout.LayoutParams(0,dp(42),1));
        blockedLabel=button("0 Versuche ›",false);
        blockedLabel.setOnClickListener(v->{if(activeTab!=null)showLog(activeTab);});
        LinearLayout.LayoutParams labelParams=new LinearLayout.LayoutParams(dp(118),dp(42));labelParams.setMargins(dp(6),0,0,0);
        protectRow.addView(blockedLabel,labelParams);info.addView(protectRow);
        internalButton=button("Interne Seitenwechsel: AN",true);
        internalButton.setOnClickListener(v->{
            if(activeTab==null)return;
            activeTab.guard.setInternalAllowed(!activeTab.guard.internalAllowed(),activeTab.page);
            activeTab.recovering=false;refreshControls();
        });
        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(-1,dp(38));ip.setMargins(0,dp(6),0,0);
        info.addView(internalButton,ip);
        overlayButton=button("Werbe-Overlays: AN",true);
        overlayButton.setOnClickListener(v->{
            if(activeTab==null||overlayScript.isEmpty())return;
            activeTab.overlayProtection=!activeTab.overlayProtection;
            if(!activeTab.overlayProtection)activeTab.hiddenOverlays=0;
            refreshOverlayButton(activeTab);scanOverlays(activeTab);
        });
        LinearLayout.LayoutParams op=new LinearLayout.LayoutParams(-1,dp(38));op.setMargins(0,dp(6),0,0);
        info.addView(overlayButton,op);toolsPanel.addView(info);
    }

    private void buildBrowser() {
        browserPanel=vertical();content.addView(browserPanel,new FrameLayout.LayoutParams(-1,-1));
        webContainer=new FrameLayout(this);browserPanel.addView(webContainer,new LinearLayout.LayoutParams(-1,0,1));
    }

    private BrowserTab createTab(boolean protectedMode){
        if(tabs.size()>=MAX_TABS)return null;
        BrowserTab tab=new BrowserTab();
        tab.guard.setEnabled(protectedMode,"");
        tab.view=createWeb(tab);tabs.add(tab);
        webContainer.addView(tab.view,new FrameLayout.LayoutParams(-1,-1));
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
        if(customView!=null)exitFullscreen();
        if(activeTab!=null&&activeTab!=tab){
            activeTab.view.onPause();activeTab.view.setVisibility(View.GONE);
        }
        activeTab=tab;web=tab.view;web.setVisibility(View.VISIBLE);if(!paused)web.onResume();
        address.setText(tab.page);address.clearFocus();
        show("browser");refreshTabs();refreshControls();updateResults();scan();
    }

    private void closeTab(BrowserTab tab){
        if(tab.closed)return;
        if(activeTab==tab&&customView!=null)exitFullscreen();
        int index=tabs.indexOf(tab);tabs.remove(tab);tab.closed=true;
        boolean wasActive=activeTab==tab;
        if(wasActive){activeTab=null;web=null;}
        webContainer.removeView(tab.view);tab.view.stopLoading();tab.view.destroy();
        if(wasActive){
            if(tabs.isEmpty())openTab(null);
            else selectTab(tabs.get(Math.min(index,tabs.size()-1)));
        }else refreshTabs();
    }

    private void refreshTabs(){
        if(tabsRow==null||closed)return;
        tabsRow.removeAllViews();
        for(BrowserTab tab:tabs){
            LinearLayout cell=horizontal();cell.setBackground(shape(tab==activeTab?ACCENT:CARD,BORDER,9));
            String title=tab.title;
            if(title.isEmpty()&&!tab.page.isEmpty())title=Uri.parse(tab.page).getHost();
            if(title==null||title.isEmpty())title="Neuer Tab";
            Button select=button(title,tab==activeTab);select.setSingleLine();select.setEllipsize(android.text.TextUtils.TruncateAt.END);
            select.setOnClickListener(v->selectTab(tab));
            cell.addView(select,new LinearLayout.LayoutParams(dp(112),dp(38)));
            Button close=button("×",tab==activeTab);close.setContentDescription("Tab schließen");close.setOnClickListener(v->closeTab(tab));
            cell.addView(close,new LinearLayout.LayoutParams(dp(32),dp(38)));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-2,-2);cp.setMargins(0,0,dp(5),0);tabsRow.addView(cell,cp);
        }
    }

    private void refreshControls(){
        if(activeTab==null)return;
        BrowserTab tab=activeTab;
        protectionButton.setText(tab.guard.enabled()?"Seitenschutz: AN":"Seitenschutz: AUS");styleButton(protectionButton,tab.guard.enabled());
        internalButton.setText(tab.guard.internalAllowed()?"Interne Seitenwechsel: AN":"Interne Seitenwechsel: AUS");
        styleButton(internalButton,tab.guard.internalAllowed());internalButton.setEnabled(tab.guard.enabled());internalButton.setAlpha(tab.guard.enabled()?1f:.5f);
        refreshOverlayButton(tab);
        blockedLabel.setText(tab.log.count()+" Versuche ›");
        foldButton.setText(toolsExpanded?"Werkzeuge ▲":"Werkzeuge ▼   •   "+tab.log.count()+" Versuche  •  "+tab.items.size()+" Medien");
        back.setEnabled(web.canGoBack());forward.setEnabled(web.canGoForward());
        reloadButton.setEnabled(MediaClassifier.https(tab.page));reloadButton.setAlpha(reloadButton.isEnabled()?1f:.45f);
        refreshBookmarkButton();
    }

    private WebView createWeb(final BrowserTab tab) {
        WebView view=new WebView(this);view.setBackgroundColor(BG);
        WebSettings s=view.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(true);s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(true);s.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(view,false);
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
                customView=v;customCallback=c;fullscreen.addView(v,new FrameLayout.LayoutParams(-1,-1));fullscreen.setVisibility(View.VISIBLE);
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
                tab.guard.started(url);tab.generation++;tab.page=url;tab.title="";tab.items.clear();tab.hiddenOverlays=0;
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
                if(tab==activeTab)refreshControls();refreshTabs();
            }
            @Override public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError err){
                if(r.isForMainFrame()&&tab==activeTab)toast("Seite konnte nicht geladen werden.");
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
    private void refreshLog(BrowserTab tab){if(loggedTab==tab&&logAdapter!=null)logAdapter.notifyDataSetChanged();}
    private void showLog(BrowserTab tab){
        loggedTab=tab;
        LinearLayout body=vertical();body.setPadding(dp(14),0,dp(14),dp(8));
        ListView list=new ListView(this);list.setDividerHeight(dp(1));
        TextView empty=text("Keine Navigationsversuche",14,MUTED,false);empty.setGravity(Gravity.CENTER);body.addView(empty,new LinearLayout.LayoutParams(-1,-2));
        list.setEmptyView(empty);
        logAdapter=new BaseAdapter(){
            private List<BlockedLog.Entry> entries=tab.log.snapshot();
            @Override public void notifyDataSetChanged(){entries=tab.log.snapshot();super.notifyDataSetChanged();}
            @Override public boolean areAllItemsEnabled(){return false;}
            public int getCount(){return entries.size();}
            public Object getItem(int p){return entries.get(p);}
            public long getItemId(int p){return p;}
            @Override public boolean isEnabled(int p){return entries.get(p).openable();}
            public View getView(int p,View old,ViewGroup parent){
                BlockedLog.Entry e=entries.get(p);
                LinearLayout row=vertical();row.setPadding(dp(7),dp(12),dp(7),dp(12));
                String time=new SimpleDateFormat("HH:mm:ss",Locale.GERMANY).format(new Date(e.time));
                boolean exempt=exceptions.contains(e.url);
                String label=exempt?"ENTBLOCKT":e.allowed?"ERLAUBT":"BLOCKIERT";
                int color=(exempt||e.allowed)?ACCENT:Color.rgb(255,166,124);
                row.addView(text(label+"  •  "+e.reason+"  •  "+time,12,color,true));
                if(exempt&&!e.allowed)row.addView(text("Dieser Versuch wurde zuvor blockiert",11,MUTED,false));
                row.addView(text(e.url==null?"Zieladresse nicht verfügbar":e.url,13,TEXT,false));
                if(e.openable())row.addView(text("Optionen ›",12,ACCENT,false));
                return row;
            }
        };
        list.setAdapter(logAdapter);body.addView(list,new LinearLayout.LayoutParams(-1,dp(Math.min(420,Math.max(120,getResources().getConfiguration().screenHeightDp-200)))));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Navigationsprotokoll").setView(body)
            .setPositiveButton("Schließen",null).setNeutralButton("Leeren",null).setNegativeButton("Freigaben",null).create();
        list.setOnItemClickListener((parent,row,pos,id)->{
            BlockedLog.Entry e=(BlockedLog.Entry)logAdapter.getItem(pos);
            if(!e.openable())return;String url=e.url;
            boolean exempt=exceptions.contains(url);
            new AlertDialog.Builder(this).setTitle(SiteExceptions.key(url))
                .setItems(new String[]{"In neuem Tab öffnen",exempt?"Website wieder blockieren":"Website entblocken","Link kopieren"},(d,which)->{
                    if(which==0){
                        new AlertDialog.Builder(this).setTitle("In neuem Tab öffnen?")
                            .setMessage(url)
                            .setNegativeButton("Abbrechen",null).setPositiveButton("Öffnen",(confirm,w)->{
                                if(tabs.size()>=MAX_TABS){toast("Maximal "+MAX_TABS+" Tabs.");return;}
                                dialog.dismiss();openTab(url);
                            }).show();
                    }else if(which==1)confirmException(url);
                    else copyText(url);
                }).show();
        });
        dialog.setOnDismissListener(d->{loggedTab=null;logAdapter=null;});dialog.show();
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v->{tab.log.clear();refreshControls();refreshLog(tab);});
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->showExceptions());
    }

    private void buildMedia(){
        mediaPanel=vertical(); mediaPanel.setPadding(dp(14),dp(12),dp(14),dp(8));
        content.addView(mediaPanel,new FrameLayout.LayoutParams(-1,-1));
        mediaSummary=text("Noch keine Quellen erkannt",19,TEXT,true);mediaPanel.addView(mediaSummary);
        Button rescan=button("Neu prüfen",true);rescan.setOnClickListener(v->scan());
        mediaPanel.addView(rescan,new LinearLayout.LayoutParams(-1,dp(45)));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        results=vertical();results.setPadding(0,dp(9),0,dp(15));
        scroll.addView(results);mediaPanel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        updateResults();
    }

    private void buildPlayer(){
        playerPanel=vertical();playerPanel.setPadding(dp(12),dp(12),dp(12),dp(12));content.addView(playerPanel,new FrameLayout.LayoutParams(-1,-1));
        playerTitle=text("Integrierter Player",19,TEXT,true);playerPanel.addView(playerTitle);
        playerStatus=text("Kein Video ausgewählt.",12,MUTED,false);playerStatus.setPadding(0,dp(8),0,dp(12));playerPanel.addView(playerStatus);
        FrameLayout stage=new FrameLayout(this);stage.setBackgroundColor(Color.BLACK);
        video=new VideoView(this);stage.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        playerPanel.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        controls=new MediaController(this);controls.setAnchorView(video);video.setMediaController(controls);
        video.setOnPreparedListener(mp->{playerStatus.setText("Bereit • Tippe für Wiedergabesteuerung");if(!paused&&"player".equals(selectedTab))video.start();});
        video.setOnCompletionListener(mp->playerStatus.setText("Wiedergabe beendet"));
        video.setOnErrorListener((mp,what,extra)->{
            playerStatus.setText("Quelle nicht direkt abspielbar: Format, Sitzung oder serverseitige Zugriffsbeschränkung möglich.");return true;
        });
        Button stop=button("Wiedergabe stoppen",false);stop.setOnClickListener(v->{video.stopPlayback();playerStatus.setText("Wiedergabe gestoppt");});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.setMargins(0,dp(10),0,0);playerPanel.addView(stop,p);
        externalPlayerButton=button("Mit anderer App öffnen",false);
        externalPlayerButton.setVisibility(View.GONE);
        externalPlayerButton.setOnClickListener(v->{if(localPlayerDownloadId>=0)openDownloadedExternal(localPlayerDownloadId);});
        LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,dp(42));ep.setMargins(0,dp(5),0,0);playerPanel.addView(externalPlayerButton,ep);
    }

    private void navigate(){
        String url=address.getText().toString().trim();
        if(!url.contains("://"))url="https://"+url;
        if(!MediaClassifier.https(url)){toast("Bitte eine gültige HTTPS-Adresse eingeben.");return;}
        navigateTo(url);
    }
    private void navigateTo(String url){
        if(activeTab==null||!MediaClassifier.https(url))return;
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
    private void refreshOverlayButton(BrowserTab tab){
        if(tab!=activeTab||overlayButton==null)return;
        overlayButton.setEnabled(!overlayScript.isEmpty());
        overlayButton.setText("Werbe-Overlays: "+(tab.overlayProtection?"AN":"AUS")+
            (tab.overlayProtection?"  ·  "+tab.hiddenOverlays+" ausgeblendet":""));
        styleButton(overlayButton,tab.overlayProtection);
    }
    private void scanOverlays(BrowserTab tab){
        if(closed||tab.closed||overlayScript.isEmpty()||!MediaClassifier.https(tab.page))return;
        final int g=tab.generation, request=++tab.overlayRequest;
        final boolean enabled=tab.overlayProtection;
        tab.view.evaluateJavascript(overlayScript+"("+enabled+")",value->{
            if(closed||tab.closed||g!=tab.generation||request!=tab.overlayRequest||enabled!=tab.overlayProtection)return;
            try {
                int count=Math.max(0,Integer.parseInt(value));
                if(count!=tab.hiddenOverlays){tab.hiddenOverlays=count;refreshOverlayButton(tab);}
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
        LinkedHashMap<String,Item> items=tab.items;
        // Keep candidates separate and do not persist media URLs or forward credentials.
        Item old=items.get(url);
        if(old==null){if(items.size()>=300)return false;items.put(url,new Item(url,kind,source,playing));return true;}
        if(old.kind==MediaClassifier.Kind.EMBED&&kind!=MediaClassifier.Kind.EMBED){old.kind=kind;old.source=source;old.playing=playing;return true;}
        if(playing&&!old.playing){old.playing=true;old.source=source;return true;}
        if(!"Netzwerkanfrage".equals(source)&&"Netzwerkanfrage".equals(old.source)){old.source=source;return true;}
        return false;
    }
    private void updateResults(){
        LinkedHashMap<String,Item> items=activeTab==null?new LinkedHashMap<>():activeTab.items;
        if(mediaTab!=null) mediaTab.setText("Medien "+items.size());
        if(activeTab!=null)refreshControls();
        if(results==null)return;
        results.removeAllViews();
        int candidates=0,playing=0;
        for(Item i:items.values()){if(i.kind.candidate())candidates++;if(i.playing)playing++;}
        if(items.isEmpty()){
            mediaSummary.setText("Noch keine Quellen erkannt");
            TextView empty=text("Öffne eine Webseite im Browser und spiele ein Video ab. Die Liste aktualisiert sich automatisch.",14,MUTED,false);
            empty.setPadding(dp(10),dp(22),dp(10),dp(10));results.addView(empty);return;
        }
        mediaSummary.setText(items.size()+" Medienhinweise  •  "+candidates+" Kandidaten"+(playing>0?"  •  "+playing+" aktiv":""));
        ArrayList<Item> ordered=new ArrayList<>(items.values());
        ordered.sort((a,b)->{
            int active=Boolean.compare(b.playing,a.playing);
            return active!=0?active:Boolean.compare(b.kind.candidate(),a.kind.candidate());
        });
        for(Item i:ordered){
            LinearLayout card=vertical();card.setPadding(dp(13),dp(12),dp(13),dp(12));card.setBackground(shape(CARD,i.kind.candidate()?ACCENT:BORDER,13));
            TextView type=text(i.kind.label+(i.kind.candidate()?"  •  KANDIDAT":"")+(i.playing?"  •  WIRD ABGESPIELT":""),11,i.kind.candidate()||i.playing?ACCENT:MUTED,true);card.addView(type);
            card.addView(text(i.source,12,MUTED,false));
            TextView url=text(i.kind==MediaClassifier.Kind.BLOB?"Browserinterner Medienpuffer":i.url,13,TEXT,false);url.setTextIsSelectable(true);
            url.setPadding(0,dp(7),0,dp(8));card.addView(url);
            Button open=button("In neuem Tab öffnen",true);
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
        bookmarkButton.setText(saved?"★":"☆");styleButton(bookmarkButton,saved);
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
        LinearLayout body=vertical();body.setPadding(dp(12),0,dp(12),dp(8));
        EditText query=new EditText(this);query.setSingleLine(true);query.setHint("Lesezeichen suchen");query.setTextSize(14);body.addView(query);
        ListView list=new ListView(this);list.setDividerHeight(dp(1));
        TextView empty=text("Keine Lesezeichen",14,MUTED,false);empty.setGravity(Gravity.CENTER);body.addView(empty);
        body.addView(list,new LinearLayout.LayoutParams(-1,dp(Math.min(420,Math.max(140,getResources().getConfiguration().screenHeightDp-250)))));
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
                Bookmarks.Entry e=filtered.get(p);LinearLayout row=vertical();row.setPadding(dp(5),dp(12),dp(5),dp(12));
                row.addView(text(e.title,15,TEXT,true));row.addView(text(e.url,12,MUTED,false));return row;
            }
        }
        BookmarkAdapter adapter=new BookmarkAdapter();list.setAdapter(adapter);adapter.refresh();
        query.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){adapter.refresh();}
            public void afterTextChanged(android.text.Editable s){}
        });
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Lesezeichen").setView(body).setPositiveButton("Schließen",null).create();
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
        dialog.show();dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }

    private void confirmDownload(String url,String disposition,String mime,long length){
        if(closed||paused||isFinishing()||pendingDownload!=null||(downloadDialog!=null&&downloadDialog.isShowing()))return;
        if(!DownloadPolicy.allowed(url,mime)){
            toast(DownloadPolicy.isManifest(url,mime)?"Stream-Playlist: kein direkter Dateidownload.":"Download-Adresse nicht unterstützt.");
            return;
        }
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
        if(closed||!DownloadPolicy.allowed(spec.url,spec.mime))return;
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
        downloadsPanel=vertical();downloadsPanel.setPadding(dp(12),dp(10),dp(12),dp(8));
        content.addView(downloadsPanel,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout heading=horizontal();heading.setGravity(Gravity.CENTER_VERTICAL);
        downloadsSummary=text("Downloads",19,TEXT,true);
        heading.addView(downloadsSummary,new LinearLayout.LayoutParams(0,-2,1));
        Button refresh=button("↻",false);refresh.setContentDescription("Downloads aktualisieren");
        refresh.setOnClickListener(v->refreshDownloads());heading.addView(refresh,new LinearLayout.LayoutParams(dp(44),dp(40)));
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
                LinearLayout card=vertical();card.setPadding(dp(13),dp(12),dp(13),dp(12));card.setBackground(shape(CARD,BORDER,12));
                outer.addView(card,new LinearLayout.LayoutParams(-1,-2));
                TextView title=text(row.name==null||row.name.isEmpty()?"Datei":row.name,15,TEXT,true);card.addView(title);
                LinearLayout line=horizontal();line.setGravity(Gravity.CENTER_VERTICAL);line.setPadding(0,dp(6),0,dp(5));
                String state=downloadStatus(row);
                TextView stateView=text(state,12,row.complete()?ACCENT:row.status==DownloadManager.STATUS_FAILED?Color.rgb(255,166,124):MUTED,true);
                line.addView(stateView,new LinearLayout.LayoutParams(0,-2,1));
                int percent=DownloadProgress.percent(row.done,row.total,row.complete());
                String sizes=formatBytes(Math.max(0,row.done))+(row.total>=0?" / "+formatBytes(row.total):"");
                line.addView(text((percent>=0?percent+" % · ":"")+sizes,12,MUTED,false));
                card.addView(line);
                if(row.active()||row.complete()){
                    ProgressBar progress=new ProgressBar(MainActivity.this,null,android.R.attr.progressBarStyleHorizontal);
                    progress.setProgressTintList(ColorStateList.valueOf(ACCENT));
                    progress.setIndeterminateTintList(ColorStateList.valueOf(ACCENT));
                    progress.setIndeterminate(percent<0);
                    if(percent>=0){progress.setMax(100);progress.setProgress(percent);}
                    card.addView(progress,new LinearLayout.LayoutParams(-1,dp(8)));
                }
                if(row.complete()||row.active()){
                    Button action=button(row.complete()?"Öffnen":"Abbrechen",row.complete());
                    action.setOnClickListener(v->{if(row.complete())openDownloaded(row.id);else confirmCancelDownload(row);});
                    LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(40));p.setMargins(0,dp(9),0,0);card.addView(action,p);
                }
                return outer;
            }
        };
        downloadsList.setAdapter(downloadAdapter);
        downloadsList.setOnItemClickListener((parent,row,p,id)->{if(p>=0&&p<downloadRows.size()&&downloadRows.get(p).complete())openDownloaded(id);});
        downloadsPanel.addView(downloadsList,new LinearLayout.LayoutParams(-1,0,1));
        downloadsPanel.setVisibility(View.GONE);
    }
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
            loaded.sort((a,b)->Long.compare(b.id,a.id));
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
                show("player");video.stopPlayback();playerTitle.setText("Heruntergeladenes Video");playerStatus.setText("Datei wird geladen …");
                localPlayerDownloadId=id;externalPlayerButton.setVisibility(View.VISIBLE);video.setVideoURI(uri);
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
        selectedTab=tab;
        if(!"player".equals(tab)&&video!=null&&video.isPlaying())video.pause();
        browserPanel.setVisibility("browser".equals(tab)?View.VISIBLE:View.GONE);
        mediaPanel.setVisibility("media".equals(tab)?View.VISIBLE:View.GONE);
        playerPanel.setVisibility("player".equals(tab)?View.VISIBLE:View.GONE);
        downloadsPanel.setVisibility("downloads".equals(tab)?View.VISIBLE:View.GONE);
        styleButton(browserTab,"browser".equals(tab));styleButton(mediaTab,"media".equals(tab));styleButton(playerTab,"player".equals(tab));styleButton(downloadsTab,"downloads".equals(tab));
        handler.removeCallbacks(downloadPoll);
        if("downloads".equals(tab)&&!paused)downloadPoll.run();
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
    @Override protected void onPause(){paused=true;handler.removeCallbacks(downloadPoll);if(web!=null)web.onPause();if(video!=null&&video.isPlaying())video.pause();super.onPause();}
    @Override protected void onResume(){super.onResume();paused=false;if(web!=null)web.onResume();handler.removeCallbacks(downloadPoll);if("downloads".equals(selectedTab))downloadPoll.run();}
    @Override public void onBackPressed(){
        if(customView!=null){exitFullscreen();return;}
        if(!"browser".equals(selectedTab)){show("browser");return;}
        if(web!=null&&web.canGoBack()){stepHistory(-1);return;}
        if(tabs.size()>1&&activeTab!=null){closeTab(activeTab);return;}
        super.onBackPressed();
    }
    @Override protected void onDestroy(){
        closed=true;handler.removeCallbacksAndMessages(null);downloadReader.shutdownNow();
        pendingDownload=null;if(downloadDialog!=null)downloadDialog.dismiss();
        if(video!=null)video.stopPlayback();
        for(WebView probe:new ArrayList<>(popupProbes))disposeProbe(probe);
        for(BrowserTab tab:new ArrayList<>(tabs)){tab.closed=true;webContainer.removeView(tab.view);tab.view.stopLoading();tab.view.destroy();}
        tabs.clear();super.onDestroy();
    }
}
