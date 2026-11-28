package com.ecora.downloader;

import android.content.Context;
import android.graphics.Matrix;
import android.graphics.SurfaceTexture;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;
import android.view.TextureView;

/** A local video composited into the same window as the app, including the VR presentation.
 *  The decoder is retained when the app view moves between physical and virtual displays. */
final class LocalVideoView extends TextureView implements TextureView.SurfaceTextureListener {
    static final int ERROR_NO_SURFACE=-10001, ERROR_LOAD_TIMEOUT=-10002, ERROR_OPEN=-10003;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private MediaPlayer media;
    private Surface surface;
    private boolean prepared,announced,requested,source,visible;
    private int width,height;
    private MediaPlayer.OnPreparedListener onPrepared;
    private MediaPlayer.OnCompletionListener onCompletion;
    private MediaPlayer.OnErrorListener onError;
    private final Runnable timeout=()->{
        if(media!=null&&visible&&(!announced||surface==null||!surface.isValid()))
            fail(media,prepared?ERROR_NO_SURFACE:ERROR_LOAD_TIMEOUT,0);
    };

    LocalVideoView(Context context){
        super(context);
        setOpaque(false);
        setSurfaceTextureListener(this);
    }
    void setOnPreparedListener(MediaPlayer.OnPreparedListener listener){onPrepared=listener;}
    void setOnCompletionListener(MediaPlayer.OnCompletionListener listener){onCompletion=listener;}
    void setOnErrorListener(MediaPlayer.OnErrorListener listener){onError=listener;}
    boolean hasSource(){return source;}
    boolean wantsPlayback(){return requested;}
    void setVideoURI(Uri uri){
        stopPlayback();source=true;
        MediaPlayer next=new MediaPlayer();media=next;
        try{
            next.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build());
            next.setOnPreparedListener(mp->{
                if(mp!=media)return;
                prepared=true;width=mp.getVideoWidth();height=mp.getVideoHeight();fitVideo();
                attachSurface();
            });
            next.setOnVideoSizeChangedListener((mp,w,h)->{
                if(mp==media){width=w;height=h;fitVideo();}
            });
            next.setOnCompletionListener(mp->{
                if(mp!=media)return;
                requested=false;setKeepScreenOn(false);
                if(onCompletion!=null)onCompletion.onCompletion(mp);
            });
            next.setOnErrorListener((mp,what,extra)->{fail(mp,what,extra);return true;});
            next.setDataSource(getContext(),uri);
            next.prepareAsync();
            armTimeout();
        }catch(Exception failure){fail(next,ERROR_OPEN,0);}
    }
    private void armTimeout(){
        handler.removeCallbacks(timeout);
        if(media!=null&&visible&&(!announced||surface==null||!surface.isValid()))handler.postDelayed(timeout,15000);
    }
    private void attachSurface(){
        MediaPlayer mp=media;
        if(mp==null||!prepared||surface==null||!surface.isValid())return;
        try{
            mp.setSurface(surface);
        }catch(RuntimeException failure){fail(mp,ERROR_NO_SURFACE,0);return;}
        handler.removeCallbacks(timeout);
        if(!announced){
            announced=true;
            if(onPrepared!=null)onPrepared.onPrepared(mp);
        }
        maybeStart();
    }
    private void maybeStart(){
        if(media==null||!LocalVideoGeometry.mayPlay(prepared&&announced,surface!=null&&surface.isValid(),visible,requested))return;
        MediaPlayer mp=media;
        try{if(!mp.isPlaying())mp.start();setKeepScreenOn(true);}
        catch(RuntimeException failure){fail(mp,ERROR_OPEN,0);}
    }
    void start(){requested=true;maybeStart();}
    void pause(){requested=false;pauseEngine();}
    private void pauseEngine(){
        setKeepScreenOn(false);
        if(media!=null&&prepared){
            try{if(media.isPlaying())media.pause();}catch(RuntimeException ignored){}
        }
    }
    boolean isPlaying(){try{return media!=null&&prepared&&media.isPlaying();}catch(RuntimeException ignored){return false;}}
    int getDuration(){try{return media!=null&&prepared?media.getDuration():0;}catch(RuntimeException ignored){return 0;}}
    int getCurrentPosition(){try{return media!=null&&prepared?media.getCurrentPosition():0;}catch(RuntimeException ignored){return 0;}}
    void seekTo(int ms){
        if(media!=null&&prepared)try{media.seekTo(Math.max(0,ms));}catch(RuntimeException ignored){}
    }
    void stopPlayback(){releaseMedia();source=false;width=height=0;fitVideo();}
    private void releaseMedia(){
        handler.removeCallbacks(timeout);requested=false;prepared=false;announced=false;
        setKeepScreenOn(false);
        MediaPlayer old=media;media=null;
        if(old!=null)try{old.release();}catch(RuntimeException ignored){}
    }
    private void fail(MediaPlayer mp,int what,int extra){
        if(mp!=media)return;
        releaseMedia();
        if(onError!=null)onError.onError(mp,what,extra);
    }
    @Override public void onVisibilityAggregated(boolean shown){
        super.onVisibilityAggregated(shown);
        visible=shown;
        if(shown){armTimeout();maybeStart();}
        else{handler.removeCallbacks(timeout);pauseEngine();}
    }
    @Override public void onSurfaceTextureAvailable(SurfaceTexture texture,int w,int h){
        if(surface!=null)surface.release();
        surface=new Surface(texture);fitVideo();attachSurface();
    }
    @Override public void onSurfaceTextureSizeChanged(SurfaceTexture texture,int w,int h){fitVideo();}
    @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture texture){
        // Pause the actual decoder, not the user's play intent, during a window change.
        pauseEngine();
        if(media!=null&&prepared)try{media.setSurface(null);}catch(RuntimeException ignored){}
        if(surface!=null){surface.release();surface=null;}
        armTimeout();
        return true;
    }
    @Override public void onSurfaceTextureUpdated(SurfaceTexture texture){}
    private void fitVideo(){
        int w=getWidth(),h=getHeight();
        Matrix matrix=new Matrix();
        float[] scale=LocalVideoGeometry.fit(w,h,width,height);
        matrix.setScale(scale[0],scale[1],w*.5f,h*.5f);
        setTransform(matrix);
    }
}
