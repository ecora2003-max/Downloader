package com.ecora.downloader;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class NetworkBlockerCheck {
    private static int checks;
    private static void ok(boolean value,String name){checks++;if(!value)throw new AssertionError(name);}
    private static boolean blocked(NetworkBlocker n,String url){return n.matchUrl(url)!=null;}
    public static void main(String[] args)throws Exception{
        NetworkBlocker n=new NetworkBlocker();
        ok(n.enabled(),"enabled by default");
        Set<String> parsed=NetworkBlocker.readHosts(new StringReader(
            "# ignore\n0.0.0.0 ads.example.org TRACK.Example.org. # note\n127.0.0.1 localhost\n::1 tracker.example.net\n:: 192.0.2.1\n1.2.3.4 legitimate.example.org\n0.0.0.0 bad..example.com -bad.example.org invalid.local\n"));
        ok(parsed.equals(new HashSet<>(Arrays.asList("ads.example.org","track.example.org","tracker.example.net"))),"hosts parser");
        n.setHosts(parsed);
        ok(n.hostCount()==3,"host count");
        ok(blocked(n,"https://ads.example.org/creative.js"),"host exact");
        ok(blocked(n,"https://TRACK.example.org./pixel"),"case and trailing dot");
        ok(blocked(n,"http://tracker.example.net/a"),"http tracking");
        ok(!blocked(n,"https://sub.ads.example.org/a"),"exact rule does not generalize");
        ok(!blocked(n,"https://ads.example.org.good.test/"),"host confusion");
        ok(!blocked(n,"https://good.test/ads.example.org"),"path confusion");
        ok(!blocked(n,"https://good.test/?host=ads.example.org"),"query confusion");
        ok(!blocked(n,"https://ads.example.org@good.test/"),"userinfo confusion");
        ok(blocked(n,"https://sub.doubleclick.net:8443/ad.js"),"suffix subdomain");
        ok(blocked(n,"https://doubleclick.net/"),"suffix root");
        ok(!blocked(n,"https://notdoubleclick.net/a"),"suffix boundary");
        ok(!blocked(n,"https://doubleclick.net.good.test/"),"suffix boundary right");
        ok(blocked(n,"https://www.facebook.com/tr?id=123"),"mixed host endpoint");
        ok(blocked(n,"https://www.facebook.com/tr/a"),"mixed host endpoint children");
        ok(!blocked(n,"https://www.facebook.com/travel"),"path boundary");
        ok(!blocked(n,"https://www.facebook.com/profile"),"mixed host allowed");
        ok(blocked(n,"https://connect.facebook.net/en_US/fbevents.js"),"pixel script");
        ok(blocked(n,"https://www.google.com/pagead/foo"),"ad endpoint");
        ok(blocked(n,"https://www.google.com/ccm/collect"),"collection endpoint");
        ok(!blocked(n,"https://www.google.com/search?q=ad"),"search allowed");
        ok(blocked(n,"https://www.youtube.com/pagead/view"),"youtube ad endpoint");
        ok(!blocked(n,"https://www.youtube.com/watch?v=abc"),"video page allowed");
        ok(!blocked(n,"ftp://doubleclick.net/a"),"network scheme scope");
        ok(!blocked(n,"data:text/plain,a"),"data ignored");
        ok(!blocked(n,"bad url"),"bad url ignored");
        ok(NetworkBlocker.normalizeHost("bücher.example").equals("xn--bcher-kva.example"),"IDN");
        ok(NetworkBlocker.normalizeHost("127.0.0.1")==null,"IP not a host rule");
        ok(NetworkBlocker.normalizeHost("localhost")==null,"localhost excluded");
        ok(NetworkBlocker.normalizeHost("a..example")==null,"invalid label");
        n.allow("ADS.example.org.");ok(!blocked(n,"https://ads.example.org/a"),"exact allow");
        ok(n.isAllowed("ads.example.org"),"allow normalized");
        n.allow("doubleclick.net");ok(!blocked(n,"https://doubleclick.net/a"),"allow root");
        ok(blocked(n,"https://sub.doubleclick.net/a"),"no implicit child allow");
        n.allow("sub.doubleclick.net");ok(!blocked(n,"https://sub.doubleclick.net/a"),"allow child");
        n.revoke("SUB.doubleclick.net");ok(blocked(n,"https://sub.doubleclick.net/a"),"revoke");
        n.setAllowed(Arrays.asList("tracker.example.net","invalid","TRACK.example.org."));
        ok(n.allowedHosts().size()==2,"restore sanitized exceptions");
        ok(!blocked(n,"https://track.example.org/a"),"restored allowing");
        n.setEnabled(false);ok(!blocked(n,"https://doubleclick.net/a"),"disabled");
        n.setEnabled(true);ok(blocked(n,"https://doubleclick.net/a"),"enabled again");
        NetworkBlocker.Match m=n.matchUrl("https://doubleclick.net/private/path?secret=1");
        ok(m.host.equals("doubleclick.net")&&!m.reason.contains("secret"),"private path not retained");
        n.record(m);n.record(m);ok(n.total()==2&&n.entries().size()==1&&n.entries().get(0).count==2,"group count");
        n.record(n.matchUrl("https://sub.doubleclick.net/a"));ok(n.entries().get(0).host.equals("sub.doubleclick.net"),"recency");
        n.allow("doubleclick.net");ok(n.entries().size()==2&&n.isAllowed("doubleclick.net"),"history retained after allow");
        n.clear();ok(n.total()==0&&n.entries().isEmpty()&&n.isAllowed("doubleclick.net"),"clear not exceptions");
        for(int i=0;i<420;i++)n.record(n.matchUrl("https://h"+i+".doubleclick.net/"));
        ok(n.entries().size()==400&&n.total()==420&&n.entries().get(0).host.equals("h419.doubleclick.net"),"bounded log");
        n.clear();
        ArrayList<Thread> threads=new ArrayList<>();
        for(int i=0;i<4;i++){Thread t=new Thread(()->{for(int j=0;j<500;j++)n.record(n.matchUrl("https://ad.doubleclick.net/a"));});threads.add(t);t.start();}
        for(Thread t:threads)t.join();
        ok(n.total()==2000&&n.entries().get(0).count==2000,"concurrent requests");
        HashSet<String> bundled=new HashSet<>();
        for(String f:new String[]{"network_hosts_stevenblack.txt","network_hosts_adaway.txt"}){
            try(Reader r=Files.newBufferedReader(Paths.get("app/src/main/assets/"+f),StandardCharsets.UTF_8)){
                Set<String> list=NetworkBlocker.readHosts(r);ok(list.size()>1000,f+" parsed");bundled.addAll(list);
            }
        }
        n.setHosts(bundled);n.setAllowed(Collections.emptySet());
        ok(n.hostCount()>8000,"bundled rule count");
        ok(blocked(n,"https://pagead2.googlesyndication.com/a"),"advertising");
        ok(blocked(n,"https://www.google-analytics.com/collect"),"analytics");
        ok(blocked(n,"https://secure.adnxs.com/track"),"ad network");
        ok(!blocked(n,"https://example.com/article"),"ordinary site");
        ok(!blocked(n,"https://www.google.com/search"),"search with lists");
        ok(!blocked(n,"https://www.youtube.com/watch?v=test"),"video with lists");
        ok(!blocked(n,"https://www.facebook.com/profile"),"mixed-use with lists");
        System.out.println("NetworkBlocker: "+checks+" checks passed; "+n.hostCount()+" unique hosts, "+n.suffixCount()+" suffix rules");
    }
}
