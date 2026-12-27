package com.ecora.downloader;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Handler;
import android.os.Looper;
import android.widget.ArrayAdapter;
import androidx.mediarouter.media.MediaRouter;
import androidx.mediarouter.media.MediaRouteSelector;
import com.google.android.gms.cast.MediaInfo;
import com.google.android.gms.cast.MediaLoadRequestData;
import com.google.android.gms.cast.MediaMetadata;
import com.google.android.gms.cast.framework.CastContext;
import com.google.android.gms.cast.framework.CastSession;
import com.google.android.gms.cast.framework.SessionManager;
import com.google.android.gms.cast.framework.SessionManagerListener;
import com.google.android.gms.cast.framework.media.RemoteMediaClient;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/** Lazily initializes Cast and scans only while the user is choosing a device. */
final class MediaCastController {
    private final Activity activity;
    private final Consumer<String> message;
    private final Consumer<String> rejected;
    private final Runnable ended;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private CastContext context;
    private SessionManager sessions;
    private MediaRouter router;
    private AlertDialog chooser;
    private MediaRouter.Callback discovery;
    private boolean destroyed, initializing;
    private MediaInfo pending;
    private final Runnable timeout = () -> {
        if (pending != null) {
            reject(pending); pending = null;
            notifyUser("Zeitüberschreitung beim Verbinden mit Google Cast.");
        }
    };
    MediaCastController(Activity activity, Consumer<String> message, Consumer<String> rejected, Runnable ended) {
        this.activity = activity; this.message = message; this.rejected = rejected; this.ended = ended;
    }
    private void reject(MediaInfo media){ if(media!=null && !destroyed) rejected.accept(media.getContentId()); }
    private void notifyUser(String text) {
        if (!destroyed) message.accept(text);
    }
    void cast(String url, String mime) { cast(url,mime,false); }
    void cast(String url, String mime, boolean live) {
        if (destroyed) return;
        if (initializing) { notifyUser("Google Cast wird gestartet …"); rejected.accept(url); return; }
        MediaMetadata metadata = new MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE);
        metadata.putString(MediaMetadata.KEY_TITLE,"Browsa · Video");
        MediaInfo media = new MediaInfo.Builder(url).setContentUrl(url)
            .setContentType(mime).setStreamType(live ? MediaInfo.STREAM_TYPE_LIVE : MediaInfo.STREAM_TYPE_BUFFERED)
            .setMetadata(metadata).build();
        if (context != null) { chooseOrLoad(media); return; }
        initializing = true;
        notifyUser("Google Cast wird gestartet …");
        try {
            CastContext.getSharedInstance(activity,executor)
                .addOnSuccessListener(result -> {
                    initializing = false;
                    if (destroyed) return;
                    try {
                        context = result;
                        sessions = context.getSessionManager();
                        sessions.addSessionManagerListener(listener,CastSession.class);
                        router = MediaRouter.getInstance(activity);
                        chooseOrLoad(media);
                    } catch (RuntimeException e) {
                        reset(); reject(media);
                        notifyUser("Google Cast konnte nicht initialisiert werden.");
                    }
                })
                .addOnFailureListener(error -> {
                    initializing = false; reject(media);
                    notifyUser("Google Cast nicht verfügbar. Prüfe Google Play-Dienste.");
                });
        } catch (RuntimeException e) {
            initializing = false; reject(media);
            notifyUser("Google Cast nicht verfügbar. Prüfe Google Play-Dienste.");
        }
    }
    private void chooseOrLoad(MediaInfo media) {
        if (destroyed || activity.isFinishing()) { reject(media); return; }
        CastSession session = sessions.getCurrentCastSession();
        if (session != null && session.isConnected()) {
            RemoteMediaClient client = session.getRemoteMediaClient();
            String play = client != null && client.isPlaying() ? "Pause" : "Fortsetzen";
            AlertDialog control = new AlertDialog.Builder(activity).setTitle("Google Cast")
                .setItems(new String[]{"Dieses Video abspielen",play,"Übertragung beenden"},(d,which)->{
                    if (which == 0) load(session,media);
                    else if (which == 1 && client != null) {
                        reject(media); if (client.isPlaying()) client.pause(); else client.play();
                    } else if (which == 2) { reject(media); sessions.endCurrentSession(true); }
                }).setNegativeButton("Abbrechen",(d,w)->reject(media)).create();
            control.setOnCancelListener(d->reject(media));control.show();
            return;
        }
        if (chooser != null && chooser.isShowing()) { reject(media); return; }
        if (pending != null) { reject(media); notifyUser("Verbindung wird aufgebaut …"); return; }
        MediaRouteSelector selector = context.getMergedSelector();
        ArrayList<MediaRouter.RouteInfo> routes = new ArrayList<>();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(activity,android.R.layout.simple_list_item_1);
        Runnable refresh = () -> {
            routes.clear(); adapter.clear();
            for (MediaRouter.RouteInfo route : router.getRoutes()) {
                if (!route.isDefault() && route.isEnabled() && route.matchesSelector(selector)) {
                    routes.add(route); adapter.add(route.getName());
                }
            }
            if (routes.isEmpty()) adapter.add("Suche nach Cast-Geräten …");
        };
        chooser = new AlertDialog.Builder(activity).setTitle("Auf Gerät übertragen")
            .setAdapter(adapter,(d,index)->{})
            .setNegativeButton("Abbrechen",null).create();
        final boolean[] selected={false};
        chooser.setOnDismissListener(d -> { if(!selected[0])reject(media); stopDiscovery(); });
        chooser.show();
        chooser.getListView().setOnItemClickListener((parent,view,index,id)->{
            if (index >= routes.size()) return;
            MediaRouter.RouteInfo route = routes.get(index);
            selected[0]=true; pending = media;
            handler.postDelayed(timeout,30000);
            chooser.dismiss();
            try { route.select(); }
            catch (RuntimeException e) { failPending(); }
        });
        discovery = new MediaRouter.Callback() {
            @Override public void onRouteAdded(MediaRouter r,MediaRouter.RouteInfo route){refresh.run();}
            @Override public void onRouteRemoved(MediaRouter r,MediaRouter.RouteInfo route){refresh.run();}
            @Override public void onRouteChanged(MediaRouter r,MediaRouter.RouteInfo route){refresh.run();}
        };
        router.addCallback(selector,discovery,MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN);
        refresh.run();
    }
    private void stopDiscovery(){
        if(discovery != null && router != null) router.removeCallback(discovery);
        discovery = null; chooser = null;
    }
    private void failPending(){
        if (pending != null) notifyUser("Verbindung zu Google Cast fehlgeschlagen.");
        reject(pending); pending = null; handler.removeCallbacks(timeout);
    }
    private void sendPending(CastSession session) {
        MediaInfo media = pending; pending = null; handler.removeCallbacks(timeout);
        if (media != null) load(session,media);
    }
    private void load(CastSession session, MediaInfo media) {
        RemoteMediaClient client = session.getRemoteMediaClient();
        if (!session.isConnected() || client == null) {
            reject(media); notifyUser("Cast-Gerät nicht verbunden."); return;
        }
        try {
            client.load(new MediaLoadRequestData.Builder().setMediaInfo(media).setAutoplay(true).build())
                .setResultCallback(result -> {
                    if (result.getStatus().isSuccess()) notifyUser("Stream an Cast-Gerät gesendet.");
                    else { reject(media); notifyUser("Stream konnte nicht geladen werden. Die Videoquelle ist möglicherweise geschützt oder nicht kompatibel."); }
                });
        } catch (RuntimeException e) { reject(media); notifyUser("Stream konnte nicht geladen werden."); }
    }
    private final SessionManagerListener<CastSession> listener = new SessionManagerListener<CastSession>() {
        @Override public void onSessionStarting(CastSession s) {}
        @Override public void onSessionStarted(CastSession s,String id){sendPending(s);}
        @Override public void onSessionStartFailed(CastSession s,int error){failPending();}
        @Override public void onSessionEnding(CastSession s){}
        @Override public void onSessionEnded(CastSession s,int error){failPending();ended.run();}
        @Override public void onSessionResuming(CastSession s,String id){}
        @Override public void onSessionResumed(CastSession s,boolean suspended){sendPending(s);}
        @Override public void onSessionResumeFailed(CastSession s,int error){failPending();}
        @Override public void onSessionSuspended(CastSession s,int reason){}
    };
    private void reset(){
        if (sessions != null) sessions.removeSessionManagerListener(listener,CastSession.class);
        sessions = null; context = null;
    }
    void destroy(){
        destroyed = true; pending = null; handler.removeCallbacksAndMessages(null);
        if (chooser != null) chooser.dismiss();
        stopDiscovery(); reset(); executor.shutdownNow();
    }
}
