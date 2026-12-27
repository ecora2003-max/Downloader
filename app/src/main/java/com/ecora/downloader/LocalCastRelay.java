package com.ecora.downloader;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.LinkAddress;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.*;

/** Short-lived, capability-protected media endpoint on the local Wi-Fi interface only. */
final class LocalCastRelay implements AutoCloseable {
    static final long LIMIT = 256L * 1024 * 1024;
    private final File file;
    private final RandomAccessFile writer;
    private final ServerSocket server;
    private final ExecutorService clients = Executors.newFixedThreadPool(3);
    private final java.util.Set<Socket> sockets = java.util.Collections.newSetFromMap(new ConcurrentHashMap<Socket,Boolean>());
    private final String path = "/" + UUID.randomUUID().toString() + "/video";
    private final String mime;
    private final boolean live;
    private volatile long length;
    private volatile boolean finished, closed;
    private final Object changed = new Object();
    final String url;

    LocalCastRelay(Context context, String mime, boolean live) throws IOException {
        this.mime = mime; this.live = live;
        InetAddress local = wifiAddress(context);
        server = new ServerSocket();
        File tmp = null; RandomAccessFile output = null;
        try {
            server.bind(new InetSocketAddress(local,0), 8);
            tmp = File.createTempFile("cast-", ".media", context.getCacheDir());
            output = new RandomAccessFile(tmp,"rw");
        } catch (IOException e) {
            server.close(); if (output != null) output.close(); if (tmp != null) tmp.delete(); throw e;
        }
        file = tmp; writer = output;
        url = "http://" + local.getHostAddress() + ":" + server.getLocalPort() + path;
        Thread accept = new Thread(this::accept,"Browsa Cast relay"); accept.setDaemon(true); accept.start();
    }
    private static InetAddress wifiAddress(Context context) throws IOException {
        ConnectivityManager manager = (ConnectivityManager)context.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (manager != null) for (Network network : manager.getAllNetworks()) {
            NetworkCapabilities caps = manager.getNetworkCapabilities(network);
            if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) continue;
            LinkProperties props = manager.getLinkProperties(network);
            if (props != null) for (LinkAddress link : props.getLinkAddresses()) {
                InetAddress address = link.getAddress();
                if (address instanceof Inet4Address && address.isSiteLocalAddress()) return address;
            }
        }
        throw new IOException("Kein lokales WLAN mit IPv4 verfügbar.");
    }
    synchronized void append(byte[] bytes) throws IOException {
        if (closed || finished || bytes.length > LIMIT-length) throw new IOException("Medienpuffer voll oder beendet.");
        writer.write(bytes); length += bytes.length;
        synchronized(changed){changed.notifyAll();}
    }
    void finish(){finished=true;synchronized(changed){changed.notifyAll();}}
    long size(){return length;}
    private void accept(){
        while(!closed) try {
            Socket s = server.accept();
            if(sockets.size() >= 3){s.close();continue;}
            sockets.add(s);
            try {clients.execute(()->{try(Socket socket=s){serve(socket);}catch(IOException ignored){}finally{sockets.remove(s);}});}
            catch(RejectedExecutionException e){sockets.remove(s);s.close();}
        }catch(IOException e){if(!closed)close();}
    }
    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        while(data.size()<8192){int c=in.read();if(c<0)return null;if(c=='\n')return new String(data.toByteArray(),StandardCharsets.US_ASCII).trim();data.write(c);}
        throw new IOException("Header too long");
    }
    private static final String COMMON="Access-Control-Allow-Origin: *\r\nAccess-Control-Allow-Methods: GET, HEAD, OPTIONS\r\nAccess-Control-Allow-Headers: Range\r\nAccess-Control-Expose-Headers: Content-Length, Content-Range, Accept-Ranges\r\nAccess-Control-Allow-Private-Network: true\r\nCache-Control: no-store\r\nConnection: close\r\n";
    private static void headers(OutputStream out,String status,String extra) throws IOException {
        out.write(("HTTP/1.1 "+status+"\r\n"+COMMON+extra+"\r\n").getBytes(StandardCharsets.US_ASCII));out.flush();
    }
    private void serve(Socket s)throws IOException{
        s.setSoTimeout(10000);
        InputStream in=new BufferedInputStream(s.getInputStream()); OutputStream out=new BufferedOutputStream(s.getOutputStream());
        String req=line(in);if(req==null)return;String[] parts=req.split(" ");
        if(parts.length!=3)return;
        String range=null;
        for(int i=0;i<64;i++){String h=line(in);if(h==null)return;if(h.isEmpty())break;if(h.regionMatches(true,0,"Range:",0,6))range=h.substring(6).trim();if(i==63)return;}
        if(!path.equals(parts[1])){headers(out,"404 Not Found","Content-Length: 0\r\n");return;}
        if("OPTIONS".equals(parts[0])){headers(out,"204 No Content","Content-Length: 0\r\n");return;}
        boolean head="HEAD".equals(parts[0]);
        if(!head&&!"GET".equals(parts[0])){headers(out,"405 Method Not Allowed","Content-Length: 0\r\n");return;}
        if(live){
            headers(out,"200 OK","Content-Type: "+mime+"\r\nAccept-Ranges: none\r\n");
            if(head)return;
            try(RandomAccessFile reader=new RandomAccessFile(file,"r")){
                byte[] buf=new byte[32768];long offset=0;
                while(!closed){
                    long available=length-offset;
                    if(available>0){int n=reader.read(buf,0,(int)Math.min(buf.length,available));if(n<0)break;out.write(buf,0,n);out.flush();offset+=n;}
                    else if(finished)break;
                    else synchronized(changed){try{changed.wait(1000);}catch(InterruptedException e){Thread.currentThread().interrupt();return;}}
                }
            }
            return;
        }
        long total=length, start=0,end=total-1;boolean partial=false;
        if(!finished){headers(out,"503 Service Unavailable","Content-Length: 0\r\n");return;}
        if(range!=null){
            try{
                if(!range.matches("bytes=[0-9]*-[0-9]*"))throw new IllegalArgumentException();
                String[] r=range.substring(6).split("-", -1);
                if(r[0].isEmpty()){long suffix=Long.parseLong(r[1]);if(suffix<=0)throw new IllegalArgumentException();start=Math.max(0,total-suffix);}
                else {start=Long.parseLong(r[0]);if(!r[1].isEmpty())end=Math.min(end,Long.parseLong(r[1]));}
                if(start>=total||start>end)throw new IllegalArgumentException();
                partial=true;
            }catch(RuntimeException e){headers(out,"416 Range Not Satisfiable","Content-Range: bytes */"+total+"\r\nContent-Length: 0\r\n");return;}
        }
        headers(out,partial?"206 Partial Content":"200 OK","Content-Type: "+mime+"\r\nAccept-Ranges: bytes\r\nContent-Length: "+(end-start+1)+"\r\n"+(partial?"Content-Range: bytes "+start+"-"+end+"/"+total+"\r\n":""));
        if(head)return;
        try(RandomAccessFile reader=new RandomAccessFile(file,"r")){
            reader.seek(start);byte[] buf=new byte[32768];long left=end-start+1;
            while(!closed&&left>0){int n=reader.read(buf,0,(int)Math.min(buf.length,left));if(n<0)break;out.write(buf,0,n);left-=n;}out.flush();
        }
    }
    @Override public synchronized void close(){
        if(closed)return;closed=true;finish();
        try{server.close();}catch(IOException ignored){}
        for(Socket s:sockets)try{s.close();}catch(IOException ignored){}
        clients.shutdownNow();try{writer.close();}catch(IOException ignored){}file.delete();
    }
}
