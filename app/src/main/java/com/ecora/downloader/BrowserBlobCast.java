package com.ecora.downloader;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Base64;
import android.webkit.WebView;
import org.json.JSONObject;
import org.json.JSONTokener;
import java.io.IOException;
import java.util.UUID;

/** Reads only the chosen browser-owned media URL. No native JS interface or remote proxy. */
final class BrowserBlobCast implements AutoCloseable {
    interface Host {
        void ready(BrowserBlobCast job,String url,String mime,boolean live);
        void fallback(BrowserBlobCast job,String reason);
        void failed(BrowserBlobCast job,String reason);
    }
    private final Context context;
    private final WebView view;
    private final String url;
    private final Host host;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final String key="__browsaCast_"+UUID.randomUUID().toString().replace("-","");
    private LocalCastRelay relay;
    private boolean closed, live, ready, started;
    private long deadline, expectedSize=-1, lastData;
    private String mime;
    private final Runnable watchdog=new Runnable(){public void run(){
        if(closed)return;long now=SystemClock.elapsedRealtime();
        if((!ready&&now>deadline)||(live&&now-lastData>30000)){unavailable("Der Medienpuffer liefert keine übertragbaren Daten.");return;}
        handler.postDelayed(this,2000);
    }};
    BrowserBlobCast(Context context,WebView view,String url,Host host){
        this.context=context;this.view=view;this.url=url;this.host=host;
    }
    // Locate the exact video in the current document or accessible child documents.
    private String find(){
        return "const url="+JSONObject.quote(url)+";function find(d,n){if(n>5)return null;for(const v of d.querySelectorAll('video'))if((v.currentSrc||v.src)===url)return v;for(const f of d.querySelectorAll('iframe')){try{const v=f.contentDocument&&find(f.contentDocument,n+1);if(v)return v;}catch(e){}}return null;}const v=find(document,0);";
    }
    private String preamble(){return "(function(){const k="+JSONObject.quote(key)+";";}
    void start(boolean capture){
        if(closed)return;
        if(!url.startsWith("blob:")){fail("Kein gültiger Browser-Medienpuffer.");return;}
        live=capture;started=true;deadline=SystemClock.elapsedRealtime()+20000;lastData=SystemClock.elapsedRealtime();handler.postDelayed(watchdog,2000);
        String common="const s={state:'waiting',q:[],bytes:0,offset:0,mime:'',blob:null,done:false,error:''};window[k]=s;"+
            "function reject(x){s.error=x;s.state='error';}"+find()+
            "if(!v){reject('Video ist nicht mehr im ursprünglichen Tab verfügbar.');return;}"+
            "if(v.mediaKeys){reject('Geschützte Videos können nicht erfasst werden.');return;}"+
            "const w=v.ownerDocument.defaultView;";
        String code;
        if(!capture){
            code="w.fetch(url).then(r=>{if(!r.ok)throw Error();return r.blob();}).then(b=>{"+
                "if(window[k]!==s)return;if(v.mediaKeys){reject('Geschützte Videos können nicht erfasst werden.');return;}"+
                "if(!b.size||b.size>"+LocalCastRelay.LIMIT+"){reject('BLOB ist leer oder zu groß.');return;}"+
                "let m=b.type.split(';')[0].toLowerCase();if(!['video/mp4','video/webm','video/quicktime','video/ogg','video/mpeg'].includes(m)){reject('Kein kompatibles Videoformat im BLOB.');return;}"+
                "s.blob=b;s.mime=m;s.size=b.size;s.state='ready';}).catch(()=>reject('Dieser BLOB ist ein laufender Medienpuffer, keine Videodatei.'));";
        }else{
            code="try{if(v.paused||v.ended){reject('Starte das Video zuerst.');return;}"+
                "if(typeof v.captureStream!=='function'||!w.MediaRecorder){reject('Dieser WebView unterstützt keine direkte Videoaufnahme.');return;}"+
                "const stream=v.captureStream();s.stream=stream;const tracks=stream.getVideoTracks();if(!tracks.length||tracks.every(t=>t.muted||t.readyState!=='live')){stream.getTracks().forEach(t=>t.stop());reject('Die Videoquelle erlaubt keine Aufnahme.');return;}"+
                "const formats=['video/webm;codecs=vp8,opus','video/webm;codecs=vp8','video/webm'];"+
                "const format=formats.find(m=>w.MediaRecorder.isTypeSupported(m));if(!format){stream.getTracks().forEach(t=>t.stop());reject('Kein kompatibler Aufnahme-Codec.');return;}"+
                "const r=new w.MediaRecorder(stream,{mimeType:format,videoBitsPerSecond:1800000,audioBitsPerSecond:96000});s.rec=r;s.mime='video/webm';"+
                "r.ondataavailable=e=>{if(window[k]!==s||!e.data.size)return;if(s.bytes+e.data.size>16777216){reject('Videoaufnahme kann nicht schnell genug übertragen werden.');if(r.state!=='inactive')r.stop();return;}s.q.push(e.data);s.bytes+=e.data.size;};"+
                "r.onerror=()=>reject('Videoaufnahme fehlgeschlagen.');r.onstop=()=>{s.done=true;};"+
                "s.timer=w.setInterval(()=>{if(v.mediaKeys||tracks.every(t=>t.muted||t.readyState!=='live')){reject('Die Videoquelle erlaubt keine weitere Aufnahme.');if(r.state!=='inactive')r.stop();}},1000);"+
                "r.start(750);s.state='ready';}catch(e){reject('Diese Videoquelle unterstützt keine Aufnahme.');}";
        }
        try{view.evaluateJavascript(preamble()+common+code+"})()",ignored->schedule(100));}
        catch(RuntimeException e){fail("Video ist nicht mehr verfügbar.");}
    }
    private void schedule(long ms){if(!closed)handler.postDelayed(this::poll,ms);}
    private void poll(){
        if(closed)return;
        long now=SystemClock.elapsedRealtime();
        if((!ready&&now>deadline)||(live&&now-lastData>30000)){unavailable("Der Medienpuffer liefert keine übertragbaren Daten.");return;}
        String script=preamble()+
            "const s=window[k];if(!s)return JSON.stringify({state:'gone'});"+
            "if(s.state==='error')return JSON.stringify({state:'error',error:s.error});"+
            "if(s.state!=='ready')return JSON.stringify({state:s.state});"+
            "if(s.packet!==undefined){const p=s.packet;delete s.packet;return JSON.stringify({state:'data',mime:s.mime,size:s.size||0,data:p});}"+
            "if(s.reading)return JSON.stringify({state:'wait'});"+
            "let b=null;if(s.blob){if(s.offset>=s.blob.size)return JSON.stringify({state:'done',mime:s.mime,size:s.size});b=s.blob.slice(s.offset,s.offset+196608);s.offset+=b.size;}"+
            "else if(s.q.length){const first=s.q[0];b=first.slice(0,196608);s.bytes-=b.size;if(b.size===first.size)s.q.shift();else s.q[0]=first.slice(b.size);}"+
            "else if(s.done)return JSON.stringify({state:'done',mime:s.mime,size:0});"+
            "if(b){s.reading=true;const r=new FileReader();r.onload=()=>{s.packet=String(r.result).split(',')[1];s.reading=false;};r.onerror=()=>{s.state='error';s.error='Medienpuffer konnte nicht gelesen werden.';s.reading=false;};r.readAsDataURL(b);}"+
            "return JSON.stringify({state:'wait',mime:s.mime,size:s.size||0});})()";
        try{view.evaluateJavascript(script,this::receive);}catch(RuntimeException e){fail("Video-Tab wurde geschlossen.");}
    }
    private void receive(String raw){
        if(closed)return;
        try{
            Object decoded=new JSONTokener(raw==null?"null":raw).nextValue();
            if(!(decoded instanceof String)){unavailable("Video-Tab hat keine Daten geliefert.");return;}
            JSONObject o=new JSONObject((String)decoded);String state=o.optString("state");
            if("error".equals(state)||"gone".equals(state)){unavailable(o.optString("error","Video ist nicht mehr verfügbar."));return;}
            String detected=o.optString("mime");
            if(relay==null&&!detected.isEmpty()){
                if(!detected.matches("video/(mp4|webm|quicktime|ogg|mpeg)")){unavailable("Nicht unterstütztes Videoformat.");return;}
                mime=detected;expectedSize=o.optLong("size",-1);
                if(!live&&(expectedSize<=0||expectedSize>LocalCastRelay.LIMIT)){unavailable("BLOB zu groß oder leer.");return;}
                relay=new LocalCastRelay(context,mime,live);
            }
            if("data".equals(state)){
                if(relay==null)throw new IOException();
                byte[] data=Base64.decode(o.getString("data"),Base64.DEFAULT);
                if(data.length>196608)throw new IOException();
                relay.append(data);lastData=SystemClock.elapsedRealtime();
                if(!live)deadline=lastData+20000;
                if(live&&!ready&&relay.size()>=16384)announce();
            }
            if("done".equals(state)){
                if(relay==null||relay.size()==0||(!live&&relay.size()!=expectedSize)){unavailable("Unvollständiger Medienpuffer.");return;}
                relay.finish();if(!ready)announce();handler.removeCallbacks(watchdog);stopScript();return;
            }
            schedule("data".equals(state)?0:live?100:25);
        }catch(Exception e){fail(e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Lokale Videoübertragung fehlgeschlagen.");}
    }
    private void announce(){ready=true;host.ready(this,relay.url,mime,live);}
    private void unavailable(String reason){if(!live&&!ready){close();host.fallback(this,reason);}else fail(reason);}
    private void fail(String reason){close();host.failed(this,reason);}
    private void stopScript(){
        if(!started)return;started=false;
        try{view.evaluateJavascript(preamble()+"const s=window[k];delete window[k];if(s){try{if(s.rec&&s.rec.state!=='inactive')s.rec.stop();if(s.timer)clearInterval(s.timer);if(s.stream)s.stream.getTracks().forEach(t=>t.stop());}catch(e){}}})()",null);}catch(RuntimeException ignored){}
    }
    @Override public void close(){if(closed)return;closed=true;handler.removeCallbacksAndMessages(null);stopScript();if(relay!=null)relay.close();}
}
