package com.ecora.downloader;

import android.app.Activity;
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

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(16,22,29), CARD = Color.rgb(28,38,48),
            ACCENT = Color.rgb(107,226,208), TEXT = Color.rgb(236,246,250),
            MUTED = Color.rgb(154,172,184), BORDER = Color.rgb(58,76,89);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final LinkedHashMap<String, Item> items = new LinkedHashMap<>();
    private final NavigationGuard guard = new NavigationGuard();
    private FrameLayout content, fullscreen;
    private LinearLayout browserPanel, mediaPanel, playerPanel, results;
    private EditText address;
    private TextView status, mediaSummary, playerTitle, playerStatus;
    private Button browserTab, mediaTab, playerTab, back, forward, protectionButton;
    private TextView blockedLabel;
    private int blockedAttempts;
    private boolean recovering;
    private WebView web;
    private VideoView video;
    private MediaController controls;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;
    private String currentPage = "", selectedTab = "browser", playerUrl = "";
    private boolean paused, closed;
    private volatile int generation;
    private final Runnable poll = new Runnable() {
        public void run() {
            if (closed) return;
            if (!paused && !currentPage.isEmpty()) scan();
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
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        FrameLayout all = new FrameLayout(this);
        all.addView(root,new FrameLayout.LayoutParams(-1,-1)); setContentView(all);
        fullscreen = new FrameLayout(this); fullscreen.setBackgroundColor(Color.BLACK);
        fullscreen.setVisibility(View.GONE); all.addView(fullscreen,new FrameLayout.LayoutParams(-1,-1));

        LinearLayout header = vertical(); header.setPadding(dp(16),dp(14),dp(16),dp(10));
        TextView name = text("Downloader",22,TEXT,true); header.addView(name);
        header.addView(text("BROWSER  /  VIDEOERKENNUNG",11,ACCENT,true));
        root.addView(header);
        LinearLayout bar = horizontal(); bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12),dp(2),dp(12),dp(9));
        back = button("‹",false); forward = button("›",false);
        back.setContentDescription("Zurück"); forward.setContentDescription("Vorwärts");
        back.setOnClickListener(v->stepHistory(-1));
        forward.setOnClickListener(v->stepHistory(1));
        bar.addView(back,new LinearLayout.LayoutParams(dp(38),dp(46)));
        bar.addView(forward,new LinearLayout.LayoutParams(dp(38),dp(46)));
        address = new EditText(this); address.setTextColor(TEXT); address.setHintTextColor(MUTED);
        address.setTextSize(14); address.setSingleLine(true); address.setSelectAllOnFocus(true);
        address.setHint("https://…"); address.setInputType(17); address.setImeOptions(2);
        address.setPadding(dp(10),0,dp(10),0); address.setBackground(shape(CARD,BORDER,10));
        LinearLayout.LayoutParams addrParams = new LinearLayout.LayoutParams(0,dp(46),1);
        addrParams.setMargins(dp(5),0,dp(6),0); bar.addView(address,addrParams);
        address.setOnEditorActionListener((t,a,e)->{navigate();return true;});
        Button go = button("Los",true); go.setOnClickListener(v->navigate());
        bar.addView(go,new LinearLayout.LayoutParams(dp(60),dp(46))); root.addView(bar);
        status = text("Gib eine HTTPS-Webadresse ein.",12,MUTED,false);
        status.setPadding(dp(16),0,dp(16),dp(8)); root.addView(status);

        LinearLayout nav = horizontal(); nav.setPadding(dp(12),0,dp(12),dp(8));
        browserTab=button("Browser",true); mediaTab=button("Medien 0",false); playerTab=button("Player",false);
        for(Button b:new Button[]{browserTab,mediaTab,playerTab}) {
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,dp(44),1);
            p.setMargins(dp(2),0,dp(2),0); nav.addView(b,p);
        }
        browserTab.setOnClickListener(v->show("browser"));
        mediaTab.setOnClickListener(v->{scan();show("media");});
        playerTab.setOnClickListener(v->show("player"));
        root.addView(nav);
        content=new FrameLayout(this);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        buildBrowser(); buildMedia(); buildPlayer(); show("browser");
        handler.postDelayed(poll,1000);
    }

    private void buildBrowser() {
        browserPanel=vertical(); content.addView(browserPanel,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout info=vertical(); info.setPadding(dp(18),dp(10),dp(18),dp(10));
        info.setBackgroundColor(CARD);
        LinearLayout protectRow=horizontal();protectRow.setGravity(Gravity.CENTER_VERTICAL);
        protectionButton=button("Seitenschutz: AN",true);
        protectionButton.setContentDescription("Seitenschutz ein- oder ausschalten");
        protectionButton.setOnClickListener(v->{
            guard.setEnabled(!guard.enabled(),web.getUrl());
            recovering=false;
            protectionButton.setText(guard.enabled()?"Seitenschutz: AN":"Seitenschutz: AUS");
            styleButton(protectionButton,guard.enabled());
            toast(guard.enabled()?"Seitennavigation gesperrt":"Seitennavigation erlaubt; Pop-ups bleiben blockiert");
        });
        protectRow.addView(protectionButton,new LinearLayout.LayoutParams(0,dp(38),1));
        blockedLabel=text("0 blockiert",12,MUTED,false);
        blockedLabel.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams labelParams=new LinearLayout.LayoutParams(dp(108),dp(38));labelParams.setMargins(dp(8),0,0,0);
        protectRow.addView(blockedLabel,labelParams);info.addView(protectRow);
        TextView help=text("Pop-ups werden abgefangen. Schalte den Seitenschutz aus, wenn du innerhalb der Webseite navigieren möchtest.",12,MUTED,false);
        help.setPadding(0,dp(7),0,0);info.addView(help);
        browserPanel.addView(info);
        web=new WebView(this); web.setBackgroundColor(BG);
        WebSettings s=web.getSettings(); s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setMediaPlaybackRequiresUserGesture(true);s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setSupportMultipleWindows(true);s.setSafeBrowsingEnabled(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onCreateWindow(WebView w,boolean dialog,boolean gesture,android.os.Message result){
                // No second WebView or tab is created, so there is nothing to close.
                recordBlocked();
                return false;
            }
            @Override public void onPermissionRequest(PermissionRequest r){r.deny();}
            @Override public void onGeolocationPermissionsShowPrompt(String o,GeolocationPermissions.Callback c){c.invoke(o,false,false);}
            @Override public void onShowCustomView(View v,CustomViewCallback c){
                if(customView!=null){c.onCustomViewHidden();return;}
                customView=v;customCallback=c;fullscreen.addView(v,new FrameLayout.LayoutParams(-1,-1));
                fullscreen.setVisibility(View.VISIBLE);
            }
            @Override public void onHideCustomView(){exitFullscreen();}
        });
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest req){
                String url=req.getUrl().toString();
                if(!req.isForMainFrame()) return !MediaClassifier.https(url);
                if(!guard.allowMainFrame(url,req.isRedirect())){
                    recordBlocked();
                    return true;
                }
                return false;
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest req){
                String url=req.getUrl().toString();
                MediaClassifier.Kind kind=MediaClassifier.networkKind(url);
                final int g=generation;
                if(kind!=null) handler.post(()->{if(!closed&&g==generation&&!currentPage.isEmpty())add(url,kind,"Netzwerkanfrage",false);});
                return null;
            }
            @Override public void onPageStarted(WebView w,String url,android.graphics.Bitmap favicon){
                if(!guard.allowMainFrame(url,false)){
                    // Fallback for navigations not sent to shouldOverrideUrlLoading (e.g. some POSTs).
                    recordBlocked();w.stopLoading();
                    String restore=guard.anchor();
                    if(!recovering&&guard.enabled()&&MediaClassifier.https(restore)){
                        recovering=true;status.setText("Weiterleitung gestoppt · Seite wird wiederhergestellt");
                        handler.post(()->{if(!closed&&recovering&&guard.enabled()&&restore.equals(guard.anchor()))w.loadUrl(restore);});
                    }
                    return;
                }
                generation++;currentPage=url;items.clear();updateResults();
                address.setText(url);status.setText("Seite wird geladen …");
            }
            @Override public void onPageFinished(WebView w,String url){
                if(MediaClassifier.https(url)&&guard.allowMainFrame(url,false)){
                    guard.finished(url);recovering=false;
                    currentPage=url;address.setText(url);status.setText("Erkennung läuft • Medien-Tab zeigt Treffer");scan();
                }
                back.setEnabled(w.canGoBack());forward.setEnabled(w.canGoForward());
            }
            @Override public void onReceivedError(WebView w,WebResourceRequest r,WebResourceError err){
                if(r.isForMainFrame()) status.setText("Seite konnte nicht geladen werden.");
            }
        });
        browserPanel.addView(web,new LinearLayout.LayoutParams(-1,0,1));
    }

    private void buildMedia(){
        mediaPanel=vertical(); mediaPanel.setPadding(dp(14),dp(12),dp(14),dp(8));
        content.addView(mediaPanel,new FrameLayout.LayoutParams(-1,-1));
        mediaSummary=text("Noch keine Quellen erkannt",19,TEXT,true);mediaPanel.addView(mediaSummary);
        TextView note=text("Treffer aus HTML und Medienanfragen. Nicht jeder Treffer ist ein abspielbares Video.",12,MUTED,false);
        note.setPadding(0,dp(5),0,dp(9));mediaPanel.addView(note);
        LinearLayout actions=horizontal();Button rescan=button("Neu prüfen",true);rescan.setOnClickListener(v->scan());
        Button copy=button("Alle kopieren",false);copy.setOnClickListener(v->{
            StringBuilder b=new StringBuilder(); for(Item i:items.values()) if(i.kind!=MediaClassifier.Kind.BLOB) b.append(i.url).append('\n');
            if(b.length()>0)copyText(b.toString());else toast("Keine Quellen zum Kopieren.");
        });
        actions.addView(rescan,new LinearLayout.LayoutParams(0,dp(45),1));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(45),1);p.setMargins(dp(7),0,0,0);actions.addView(copy,p);
        mediaPanel.addView(actions);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        results=vertical();results.setPadding(0,dp(9),0,dp(15));
        scroll.addView(results);mediaPanel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        updateResults();
    }

    private void buildPlayer(){
        playerPanel=vertical();playerPanel.setPadding(dp(12),dp(12),dp(12),dp(12));content.addView(playerPanel,new FrameLayout.LayoutParams(-1,-1));
        playerTitle=text("Integrierter Player",19,TEXT,true);playerPanel.addView(playerTitle);
        playerStatus=text("Wähle unter Medien eine direkt abspielbare Quelle.",12,MUTED,false);playerStatus.setPadding(0,dp(8),0,dp(12));playerPanel.addView(playerStatus);
        FrameLayout stage=new FrameLayout(this);stage.setBackgroundColor(Color.BLACK);
        video=new VideoView(this);stage.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        playerPanel.addView(stage,new LinearLayout.LayoutParams(-1,0,1));
        controls=new MediaController(this);controls.setAnchorView(video);video.setMediaController(controls);
        video.setOnPreparedListener(mp->{playerStatus.setText("Bereit • Tippe für Wiedergabesteuerung");video.start();});
        video.setOnCompletionListener(mp->playerStatus.setText("Wiedergabe beendet"));
        video.setOnErrorListener((mp,what,extra)->{
            playerStatus.setText("Quelle nicht direkt abspielbar: Format, Sitzung oder serverseitige Zugriffsbeschränkung möglich.");return true;
        });
        Button stop=button("Wiedergabe stoppen",false);stop.setOnClickListener(v->{video.stopPlayback();playerStatus.setText("Wiedergabe gestoppt");});
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,dp(48));p.setMargins(0,dp(10),0,0);playerPanel.addView(stop,p);
    }

    private void navigate(){
        String url=address.getText().toString().trim();
        if(!url.contains("://"))url="https://"+url;
        if(!MediaClassifier.https(url)){toast("Bitte eine gültige HTTPS-Adresse eingeben.");return;}
        ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(address.getWindowToken(),0);
        address.clearFocus();show("browser");recovering=false;guard.authorize(url);web.loadUrl(url);
    }
    private void recordBlocked(){
        blockedAttempts++;
        if(blockedLabel!=null)blockedLabel.setText(blockedAttempts+" blockiert");
    }
    private void stepHistory(int offset){
        if(web==null)return;
        WebBackForwardList list=web.copyBackForwardList();
        int index=list.getCurrentIndex()+offset;
        if(index<0||index>=list.getSize())return;
        String url=list.getItemAtIndex(index).getUrl();
        if(!MediaClassifier.https(url))return;
        recovering=false;guard.authorize(url);show("browser");web.goBackOrForward(offset);
    }
    private void scan(){
        if(web==null||closed||currentPage.isEmpty())return;
        int g=generation;
        web.evaluateJavascript(detector,value->{
            if(closed||g!=generation||value==null||"null".equals(value)) return;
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
                    changed |= upsert(url,kind,"video".equals(tag)?"HTML-Video":"iframe".equals(tag)?"Eingebettetes Dokument":"HTML-Link",o.optBoolean("playing"));
                }
                for(Item i:items.values()) { boolean now=active.contains(i.url); if(i.playing!=now){i.playing=now;changed=true;} }
                if(changed)updateResults();
            }catch(JSONException ignored){}
        });
    }
    private void add(String url,MediaClassifier.Kind kind,String source,boolean playing){
        if(upsert(url,kind,source,playing))updateResults();
    }
    private boolean upsert(String url,MediaClassifier.Kind kind,String source,boolean playing){
        // Keep candidates separate and do not persist media URLs or forward credentials.
        Item old=items.get(url);
        if(old==null){if(items.size()>=300)return false;items.put(url,new Item(url,kind,source,playing));return true;}
        if(old.kind==MediaClassifier.Kind.EMBED&&kind!=MediaClassifier.Kind.EMBED){old.kind=kind;old.source=source;old.playing=playing;return true;}
        if(playing&&!old.playing){old.playing=true;old.source=source;return true;}
        if(!"Netzwerkanfrage".equals(source)&&"Netzwerkanfrage".equals(old.source)){old.source=source;return true;}
        return false;
    }
    private void updateResults(){
        if(mediaTab!=null) mediaTab.setText("Medien "+items.size());
        if(results==null)return;
        results.removeAllViews();
        int playable=0,playing=0;for(Item i:items.values()){if(i.kind.playable())playable++;if(i.playing)playing++;}
        if(items.isEmpty()){
            mediaSummary.setText("Noch keine Quellen erkannt");
            TextView empty=text("Öffne eine Webseite im Browser und spiele ein Video ab. Die Liste aktualisiert sich automatisch.",14,MUTED,false);
            empty.setPadding(dp(10),dp(22),dp(10),dp(10));results.addView(empty);return;
        }
        mediaSummary.setText(items.size()+" Medienhinweise  •  "+playable+" Kandidaten"+(playing>0?"  •  "+playing+" aktiv":""));
        ArrayList<Item> ordered=new ArrayList<>(items.values());
        ordered.sort((a,b)->Boolean.compare(b.playing,a.playing));
        for(Item i:ordered){
            LinearLayout card=vertical();card.setPadding(dp(13),dp(12),dp(13),dp(12));card.setBackground(shape(CARD,BORDER,13));
            TextView type=text(i.kind.label+(i.playing?"  •  WIRD ABGESPIELT":""),11,ACCENT,true);card.addView(type);
            card.addView(text(i.source,12,MUTED,false));
            TextView url=text(i.kind==MediaClassifier.Kind.BLOB?"Browserinterner Medienpuffer":i.url,13,TEXT,false);url.setTextIsSelectable(true);
            url.setPadding(0,dp(7),0,dp(8));card.addView(url);
            LinearLayout buttons=horizontal();
            if(i.kind.playable()){
                Button play=button("Abspielen",true);play.setOnClickListener(v->play(i));
                buttons.addView(play,new LinearLayout.LayoutParams(0,dp(42),1));
            }
            if(i.kind!=MediaClassifier.Kind.BLOB){
                Button c=button("Kopieren",false);c.setOnClickListener(v->copyText(i.url));
                LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,dp(42),1);bp.setMargins(dp(4),0,0,0);buttons.addView(c,bp);
            }
            card.addView(buttons);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,0,0,dp(9));results.addView(card,lp);
        }
    }
    private void play(Item i){
        if(!i.kind.playable()||!MediaClassifier.https(i.url))return;
        playerUrl=i.url;
        web.evaluateJavascript("(function(){document.querySelectorAll('video').forEach(v=>v.pause());})()",null);
        show("player");video.stopPlayback();playerTitle.setText("Direkte Wiedergabe");
        playerStatus.setText("Quelle wird geladen …");
        // No WebView cookies, custom authorization, or referer headers are passed.
        video.setVideoURI(Uri.parse(playerUrl));
    }
    private void show(String tab){
        selectedTab=tab;
        if(!"player".equals(tab)&&video!=null&&video.isPlaying())video.pause();
        browserPanel.setVisibility("browser".equals(tab)?View.VISIBLE:View.GONE);
        mediaPanel.setVisibility("media".equals(tab)?View.VISIBLE:View.GONE);
        playerPanel.setVisibility("player".equals(tab)?View.VISIBLE:View.GONE);
        styleButton(browserTab,"browser".equals(tab));styleButton(mediaTab,"media".equals(tab));styleButton(playerTab,"player".equals(tab));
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
    @Override protected void onPause(){paused=true;if(web!=null)web.onPause();if(video!=null&&video.isPlaying())video.pause();super.onPause();}
    @Override protected void onResume(){super.onResume();paused=false;if(web!=null)web.onResume();}
    @Override public void onBackPressed(){
        if(customView!=null){exitFullscreen();return;}
        if(!"browser".equals(selectedTab)){show("browser");return;}
        if(web.canGoBack()){stepHistory(-1);return;}
        super.onBackPressed();
    }
    @Override protected void onDestroy(){closed=true;handler.removeCallbacksAndMessages(null);if(video!=null)video.stopPlayback();if(web!=null){web.stopLoading();web.destroy();}super.onDestroy();}
}
