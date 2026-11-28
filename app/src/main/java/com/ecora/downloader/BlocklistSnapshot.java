package com.ecora.downloader;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

/** Validated, bounded two-source snapshots. All changes are applied together or not at all. */
final class BlocklistSnapshot {
    static final int MAX_BYTES=4*1024*1024, MAX_HOSTS=120000;
    static final long DAY=24*60*60*1000L, RETRY=60*60*1000L;
    private static final int MAGIC=0x44424c31;
    static final String[] ASSETS={"network_hosts_stevenblack.txt","network_hosts_adaway.txt"};
    static final String[] URLS={
        "https://raw.githubusercontent.com/StevenBlack/hosts/master/data/StevenBlack/hosts",
        "https://raw.githubusercontent.com/AdAway/adaway.github.io/master/hosts.txt"
    };
    private static final String[] MARKERS={"Hosts contributed by Steven Black","AdAway default blocklist"};
    private final byte[][] raw;
    private final int[] counts;
    final Set<String> hosts;
    final long updatedAt;

    private BlocklistSnapshot(byte[][] bytes,int[] counts,Set<String> hosts,long updatedAt){
        this.raw=bytes;this.counts=counts;this.hosts=Collections.unmodifiableSet(hosts);this.updatedAt=updatedAt;
    }
    int count(int source){return counts[source];}
    static boolean due(long last,long now,long interval){return last<=0||last>now||now-last>=interval;}
    static byte[] readBounded(InputStream in,long expected)throws IOException{
        if(expected>MAX_BYTES||expected==0)throw new IOException("Unexpected list length");
        ByteArrayOutputStream data=new ByteArrayOutputStream(expected>0?(int)expected:8192);
        byte[] buffer=new byte[8192];int size;
        while((size=in.read(buffer))!=-1){
            if(size>MAX_BYTES-data.size())throw new IOException("Host list too large");
            data.write(buffer,0,size);
        }
        if(expected>=0&&expected!=data.size())throw new IOException("Incomplete list");
        return data.toByteArray();
    }
    static BlocklistSnapshot validate(byte[][] bytes,long updated,BlocklistSnapshot previous)throws IOException{
        if(bytes==null||bytes.length!=ASSETS.length||updated<0)throw new IOException("Invalid snapshot");
        Set<String> union=new HashSet<>();int[] counts=new int[ASSETS.length];byte[][] retained=new byte[ASSETS.length][];
        for(int i=0;i<ASSETS.length;i++){
            if(bytes[i]==null||bytes[i].length<1000||bytes[i].length>MAX_BYTES)throw new IOException("Invalid list size");
            // Decode strictly, including detecting a truncated multibyte sequence.
            String contents=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes[i])).toString();
            if(contents.indexOf(MARKERS[i])<0||!contents.endsWith("\n")||contents.indexOf('\0')>=0)
                throw new IOException("Invalid source or incomplete list");
            HashSet<String> distinct=new HashSet<>();
            try(BufferedReader reader=new BufferedReader(new StringReader(contents))){
                String line;
                while((line=reader.readLine())!=null){
                    if(line.length()>8192)throw new IOException("Overlong line");
                    int comment=line.indexOf('#');if(comment>=0)line=line.substring(0,comment);
                    line=line.trim();if(line.isEmpty())continue;
                    String[] fields=line.split("\\s+");
                    if(fields.length<2||!(fields[0].equals("0.0.0.0")||fields[0].equals("127.0.0.1")||
                        fields[0].equals("::")||fields[0].equals("::1")))throw new IOException("Invalid hosts syntax");
                    for(int j=1;j<fields.length;j++){
                        String host=NetworkBlocker.normalizeHost(fields[j]);
                        if(host==null){
                            if(fields[j].equalsIgnoreCase("localhost")||fields[j].equalsIgnoreCase("localhost.localdomain")||
                               fields[j].equalsIgnoreCase("ip6-localhost")||fields[j].equalsIgnoreCase("ip6-loopback"))continue;
                            throw new IOException("Invalid hostname");
                        }
                        if(host.equals("localhost.localdomain"))continue;
                        distinct.add(host);
                        if(distinct.size()>MAX_HOSTS)throw new IOException("Too many hosts");
                    }
                }
            }
            int minimum=previous==null?1000:Math.max(1000,previous.count(i)/2);
            if(distinct.size()<minimum)throw new IOException("Unexpectedly incomplete host list");
            counts[i]=distinct.size();union.addAll(distinct);retained[i]=bytes[i].clone();
        }
        return new BlocklistSnapshot(retained,counts,union,updated);
    }
    // Store both original texts, their SHA-256 checksums and the timestamp in one atomic file.
    void write(OutputStream stream)throws IOException{
        DataOutputStream out=new DataOutputStream(stream);
        out.writeInt(MAGIC);out.writeLong(updatedAt);
        for(byte[] bytes:raw){out.writeInt(bytes.length);out.write(bytes);out.write(hash(bytes));}
        out.flush();
    }
    static BlocklistSnapshot read(InputStream stream,BlocklistSnapshot baseline)throws IOException{
        DataInputStream in=new DataInputStream(stream);
        if(in.readInt()!=MAGIC)throw new IOException("Unknown snapshot format");
        long when=in.readLong();if(when<=0)throw new IOException("Invalid snapshot timestamp");
        byte[][] bytes=new byte[ASSETS.length][];
        for(int i=0;i<bytes.length;i++){
            int len=in.readInt();if(len<1000||len>MAX_BYTES)throw new IOException("Invalid cached size");
            bytes[i]=new byte[len];in.readFully(bytes[i]);byte[] digest=new byte[32];in.readFully(digest);
            if(!MessageDigest.isEqual(hash(bytes[i]),digest))throw new IOException("Cached list checksum mismatch");
        }
        if(in.read()!=-1)throw new IOException("Unexpected snapshot data");
        return validate(bytes,when,baseline);
    }
    private static byte[] hash(byte[] bytes)throws IOException{
        try{return MessageDigest.getInstance("SHA-256").digest(bytes);}
        catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
}
