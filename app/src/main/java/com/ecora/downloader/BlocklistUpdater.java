package com.ecora.downloader;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Network;
import android.util.AtomicFile;
import android.util.Log;
import java.io.*;
import java.net.*;
import java.util.HashSet;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;

/** Shared app-process updater. No WebView cookies, page addresses, or user data sent. */
final class BlocklistUpdater {
    static final NetworkBlocker POLICY=new NetworkBlocker();
    private static final String TAG="DownloaderBlocklists";
    private static final AtomicBoolean RUNNING=new AtomicBoolean(false);
    private static volatile BlocklistSnapshot current, bundled;
    private static volatile boolean initialized, failed;
    private static volatile long lastAttempt;
    enum Result {UPDATED, FAILED, BUSY, CANCELLED, SKIPPED}
    static final class Cancellation {
        private volatile boolean cancelled;
        private volatile HttpsURLConnection connection;
        void cancel(){
            cancelled=true;HttpsURLConnection c=connection;
            if(c!=null)new Thread(()->{try{c.disconnect();}catch(RuntimeException ignored){}},"BlocklistCancel").start();
        }
        void attach(HttpsURLConnection c)throws IOException{connection=c;check();}
        void detach(){connection=null;}
        void check()throws IOException{if(cancelled||Thread.currentThread().isInterrupted())throw new IOException("Cancelled");}
        boolean cancelled(){return cancelled;}
    }
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("network_protection",Context.MODE_PRIVATE);}
    private static AtomicFile cache(Context c){return new AtomicFile(new File(c.getFilesDir(),"network_blocklists_v1.bin"));}
    static synchronized void initialize(Context c){
        if(initialized)return;
        SharedPreferences p=prefs(c);
        POLICY.setEnabled(p.getBoolean("enabled",true));POLICY.setAllowed(p.getStringSet("allowed_hosts",new HashSet<String>()));
        lastAttempt=p.getLong("list_last_attempt",0);failed=p.getBoolean("list_last_failed",false);
        byte[][] bytes=new byte[BlocklistSnapshot.ASSETS.length][];
        HashSet<String> fallback=new HashSet<>();
        for(int i=0;i<bytes.length;i++){
            try(InputStream in=c.getAssets().open(BlocklistSnapshot.ASSETS[i])){
                bytes[i]=BlocklistSnapshot.readBounded(in,-1);
                try(Reader r=new InputStreamReader(new ByteArrayInputStream(bytes[i]),java.nio.charset.StandardCharsets.UTF_8)){
                    fallback.addAll(NetworkBlocker.readHosts(r));
                }
            }catch(IOException e){Log.w(TAG,"Bundled list unavailable",e);}
        }
        try{bundled=BlocklistSnapshot.validate(bytes,0,null);current=bundled;}
        catch(IOException e){Log.w(TAG,"Bundled lists did not pass strict validation",e);}
        try(InputStream in=cache(c).openRead()){
            current=BlocklistSnapshot.read(in,bundled);
        }catch(FileNotFoundException ignored){}
        catch(IOException e){failed=true;Log.w(TAG,"Cached lists rejected; using bundled lists",e);}
        POLICY.setHosts(current==null?fallback:current.hosts);
        initialized=true;
    }
    static boolean automatic(Context c){return prefs(c).getBoolean("list_auto_update",true);}
    static void setAutomatic(Context c,boolean value){prefs(c).edit().putBoolean("list_auto_update",value).apply();}
    static boolean running(){return RUNNING.get();}
    static boolean failed(){return failed;}
    static long updatedAt(){BlocklistSnapshot s=current;return s==null?0:s.updatedAt;}
    static long lastAttempt(){return lastAttempt;}
    static boolean needsCatchup(Context c){
        initialize(c);long now=System.currentTimeMillis();
        return BlocklistSnapshot.due(updatedAt(),now,BlocklistSnapshot.DAY)&&BlocklistSnapshot.due(lastAttempt,now,BlocklistSnapshot.RETRY);
    }
    static Result refresh(Context c,Network network,Cancellation token,boolean manual){
        initialize(c);
        if(!manual&&(!automatic(c)||!BlocklistSnapshot.due(updatedAt(),System.currentTimeMillis(),BlocklistSnapshot.RETRY)))return Result.SKIPPED;
        if(!RUNNING.compareAndSet(false,true))return Result.BUSY;
        try{
            token.check();long attempt=System.currentTimeMillis();lastAttempt=attempt;
            prefs(c).edit().putLong("list_last_attempt",attempt).apply();
            byte[][] bytes=new byte[BlocklistSnapshot.URLS.length][];
            for(int i=0;i<bytes.length;i++)bytes[i]=download(BlocklistSnapshot.URLS[i],network,token);
            BlocklistSnapshot checked=BlocklistSnapshot.validate(bytes,System.currentTimeMillis(),current);
            // Never accept a list smaller than half the bundled source either.
            if(bundled!=null)for(int i=0;i<bytes.length;i++)if(checked.count(i)<Math.max(1000,bundled.count(i)/2))throw new IOException("List below bundled safety floor");
            token.check();if(!manual&&!automatic(c))return Result.CANCELLED;
            AtomicFile file=cache(c);FileOutputStream out=null;
            try{
                out=file.startWrite();checked.write(out);token.check();
                if(!manual&&!automatic(c))throw new IOException("Automatic updates disabled");
                // Sync the bytes before publication so interrupted writes keep the old snapshot.
                out.getFD().sync();
                file.finishWrite(out);out=null;
                // AtomicFile can log a failed rename rather than throw; verify the persisted generation.
                try(InputStream saved=file.openRead()){
                    BlocklistSnapshot restored=BlocklistSnapshot.read(saved,bundled);
                    if(restored.updatedAt!=checked.updatedAt||!restored.hosts.equals(checked.hosts))
                        throw new IOException("Snapshot commit not verified");
                }
            }catch(IOException|RuntimeException e){if(out!=null)file.failWrite(out);throw e;}
            POLICY.setHosts(checked.hosts);current=checked;failed=false;
            prefs(c).edit().putBoolean("list_last_failed",false).apply();
            return Result.UPDATED;
        }catch(IOException|RuntimeException e){
            if(token.cancelled()||(!manual&&!automatic(c)))return Result.CANCELLED;
            failed=true;prefs(c).edit().putBoolean("list_last_failed",true).apply();
            Log.w(TAG,"List update failed; keeping last usable snapshot",e);return Result.FAILED;
        }finally{RUNNING.set(false);}
    }
    static void refreshManually(Context context){
        Context c=context.getApplicationContext();
        new Thread(()->refresh(c,null,new Cancellation(),true),"BlocklistManual").start();
    }
    private static byte[] download(String address,Network network,Cancellation token)throws IOException{
        token.check();URL url=new URL(address);
        HttpsURLConnection c=(HttpsURLConnection)(network==null?url.openConnection():network.openConnection(url));
        try{
            token.attach(c);c.setInstanceFollowRedirects(false);c.setUseCaches(false);
            c.setConnectTimeout(12000);c.setReadTimeout(12000);
            c.setRequestProperty("Accept","text/plain, application/octet-stream");
            c.setRequestProperty("Accept-Encoding","identity");
            c.setRequestProperty("User-Agent","Downloader-Blocklist-Updater/1.3");
            if(c.getResponseCode()!=200)throw new IOException("Unexpected HTTP status");
            String encoding=c.getContentEncoding();if(encoding!=null&&!encoding.equalsIgnoreCase("identity"))throw new IOException("Unexpected compression");
            final long deadline=System.nanoTime()+60_000_000_000L;
            try(InputStream source=c.getInputStream();InputStream in=new FilterInputStream(source){
                @Override public int read(byte[] b,int off,int len)throws IOException{
                    token.check();if(System.nanoTime()>deadline)throw new IOException("Download deadline exceeded");
                    return super.read(b,off,len);
                }
            }){
                return BlocklistSnapshot.readBounded(in,c.getContentLengthLong());
            }
        }finally{token.detach();c.disconnect();}
    }
}
