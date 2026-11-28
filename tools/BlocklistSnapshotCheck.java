package com.ecora.downloader;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class BlocklistSnapshotCheck {
    static int checks;
    interface Checked {void run()throws Exception;}
    static void ok(boolean v,String name){checks++;if(!v)throw new AssertionError(name);}
    static void rejects(Checked test,String name)throws Exception{
        checks++;try{test.run();throw new AssertionError("Accepted "+name);}catch(IOException expected){}
    }
    static byte[] utf(String s){return s.getBytes(StandardCharsets.UTF_8);}
    static byte[] add(byte[] bytes,String text){byte[] extra=utf(text),out=Arrays.copyOf(bytes,bytes.length+extra.length);System.arraycopy(extra,0,out,bytes.length,extra.length);return out;}
    static byte[][] replace(byte[][] originals,int i,byte[] data){byte[][] fresh=originals.clone();fresh[i]=data;return fresh;}
    static byte[] generated(String marker,int count){
        StringBuilder s=new StringBuilder("# "+marker+"\n");
        for(int i=0;i<count;i++)s.append("0.0.0.0 host").append(i).append(".example.org\n");
        return utf(s.toString());
    }
    public static void main(String[] args)throws Exception{
        byte[][] raw=new byte[2][];
        for(int i=0;i<2;i++)raw[i]=Files.readAllBytes(Paths.get("app/src/main/assets/"+BlocklistSnapshot.ASSETS[i]));
        BlocklistSnapshot bundled=BlocklistSnapshot.validate(raw,0,null);
        ok(bundled.hosts.size()==9534,"bundled rule count");ok(bundled.count(0)>3000&&bundled.count(1)>6000,"per-source counts");
        ok(bundled.updatedAt==0,"bundled no update time");ok(bundled.hosts.contains("pagead2.googlesyndication.com")||bundled.hosts.contains("www.google-analytics.com"),"real list data");
        long now=1750000000000L;
        byte[][] revised=replace(raw,0,add(raw[0],"0.0.0.0 new-tracker.example.org\n"));
        BlocklistSnapshot next=BlocklistSnapshot.validate(revised,now,bundled);
        ok(next.updatedAt==now&&next.hosts.size()==bundled.hosts.size()+1,"valid update");
        ok(next.hosts.contains("new-tracker.example.org")&&!bundled.hosts.contains("new-tracker.example.org"),"snapshot immutable");
        byte[][] duplicate=replace(raw,0,add(raw[0],"0.0.0.0 ad-assets.futurecdn.net\n"));
        ok(BlocklistSnapshot.validate(duplicate,now,bundled).hosts.size()==bundled.hosts.size(),"deduplicated");
        rejects(()->BlocklistSnapshot.validate(replace(raw,0,utf("<html>error</html>")),now,bundled),"HTML body");
        rejects(()->BlocklistSnapshot.validate(replace(raw,1,raw[0]),now,bundled),"wrong source");
        rejects(()->BlocklistSnapshot.validate(replace(raw,0,Arrays.copyOf(raw[0],raw[0].length-1)),now,bundled),"missing final newline");
        rejects(()->BlocklistSnapshot.validate(replace(raw,0,generated("Hosts contributed by Steven Black",1200)),now,bundled),"severe source shrink");
        rejects(()->BlocklistSnapshot.validate(replace(raw,1,generated("AdAway default blocklist",2000)),now,bundled),"second source shrink");
        rejects(()->BlocklistSnapshot.validate(replace(raw,0,add(raw[0],"8.8.8.8 redirect.example.org\n")),now,bundled),"non-sink IP");
        rejects(()->BlocklistSnapshot.validate(replace(raw,1,add(raw[1],"0.0.0.0 http://tracker.example.org/\n")),now,bundled),"non-hostname");
        rejects(()->BlocklistSnapshot.validate(replace(raw,1,add(raw[1],"0.0.0.0 localhost..net\n")),now,bundled),"malformed label");
        rejects(()->BlocklistSnapshot.validate(replace(raw,0,add(raw[0],"0.0.0.0 tracker.example.net\u0000\n")),now,bundled),"NUL byte");
        byte[] broken=Arrays.copyOf(raw[0],raw[0].length+2);broken[broken.length-2]=(byte)0xc3;broken[broken.length-1]=10;
        rejects(()->BlocklistSnapshot.validate(replace(raw,0,broken),now,bundled),"invalid UTF-8");
        rejects(()->BlocklistSnapshot.validate(replace(raw,0,new byte[BlocklistSnapshot.MAX_BYTES+1]),now,bundled),"oversized");
        ok(Arrays.equals(raw[0],BlocklistSnapshot.readBounded(new ByteArrayInputStream(raw[0]),raw[0].length)),"exact response length");
        ok(Arrays.equals(raw[0],BlocklistSnapshot.readBounded(new ByteArrayInputStream(raw[0]),-1)),"chunked response");
        rejects(()->BlocklistSnapshot.readBounded(new ByteArrayInputStream(raw[0]),raw[0].length+1),"incomplete HTTP response");
        rejects(()->BlocklistSnapshot.readBounded(new ByteArrayInputStream(raw[0]),raw[0].length-1),"wrong content length");
        rejects(()->BlocklistSnapshot.readBounded(new ByteArrayInputStream(new byte[0]),0),"empty response");
        rejects(()->BlocklistSnapshot.readBounded(new ByteArrayInputStream(new byte[0]),BlocklistSnapshot.MAX_BYTES+1),"large response header");
        rejects(()->BlocklistSnapshot.readBounded(new ByteArrayInputStream(new byte[BlocklistSnapshot.MAX_BYTES+1]),-1),"large chunked response");
        ByteArrayOutputStream output=new ByteArrayOutputStream();next.write(output);byte[] data=output.toByteArray();
        BlocklistSnapshot restored=BlocklistSnapshot.read(new ByteArrayInputStream(data),bundled);
        ok(restored.updatedAt==now&&restored.hosts.equals(next.hosts),"cache roundtrip");
        byte[] changed=data.clone();changed[36]^=1;
        rejects(()->BlocklistSnapshot.read(new ByteArrayInputStream(changed),bundled),"checksum mismatch");
        rejects(()->BlocklistSnapshot.read(new ByteArrayInputStream(Arrays.copyOf(data,data.length-1)),bundled),"partial cache");
        rejects(()->BlocklistSnapshot.read(new ByteArrayInputStream(Arrays.copyOf(data,data.length+1)),bundled),"trailing cache bytes");
        byte[] unsafeSize=data.clone();ByteBuffer.wrap(unsafeSize).putInt(12,Integer.MAX_VALUE);
        rejects(()->BlocklistSnapshot.read(new ByteArrayInputStream(unsafeSize),bundled),"unsafe cache allocation");
        byte[] badTime=data.clone();ByteBuffer.wrap(badTime).putLong(4,-1);
        rejects(()->BlocklistSnapshot.read(new ByteArrayInputStream(badTime),bundled),"bad timestamp");
        ok(BlocklistSnapshot.due(0,now,BlocklistSnapshot.DAY),"first launch due");
        ok(!BlocklistSnapshot.due(now-BlocklistSnapshot.DAY+1,now,BlocklistSnapshot.DAY),"recent success not due");
        ok(BlocklistSnapshot.due(now-BlocklistSnapshot.DAY,now,BlocklistSnapshot.DAY),"24h due");
        ok(BlocklistSnapshot.due(now+1,now,BlocklistSnapshot.DAY),"clock correction");
        ok(!BlocklistSnapshot.due(now-BlocklistSnapshot.RETRY+1,now,BlocklistSnapshot.RETRY),"retry cooldown");
        NetworkBlocker policy=new NetworkBlocker();policy.setHosts(bundled.hosts);policy.allow("new-tracker.example.org");
        policy.setEnabled(false);policy.setHosts(next.hosts);
        ok(!policy.enabled()&&policy.isAllowed("new-tracker.example.org"),"settings retained");
        policy.setEnabled(true);ok(policy.matchUrl("https://new-tracker.example.org/a")==null,"allowed host still allowed");
        policy.revoke("new-tracker.example.org");ok(policy.matchUrl("https://new-tracker.example.org/a")!=null,"revoke after refresh");
        rejects(()->BlocklistSnapshot.validate(replace(raw,1,utf("bad")),now,bundled),"atomic two-source failure");
        ok(policy.matchUrl("https://new-tracker.example.org/a")!=null,"previous rules stay active on failed validation");
        System.out.println("BlocklistSnapshot: "+checks+" checks passed; bundled "+bundled.hosts.size()+" hosts");
    }
}
