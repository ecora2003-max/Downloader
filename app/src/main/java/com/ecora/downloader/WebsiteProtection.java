package com.ecora.downloader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;

/** Persistent opt-in rules for the existing navigation guard, not blocklist exceptions. */
final class WebsiteProtection {
    private final SiteExceptions sites = new SiteExceptions();
    private final HashSet<String> activeHosts = new HashSet<>();
    boolean contains(String url){return sites.contains(url);}
    boolean applies(String url){return activeHosts.contains(SiteExceptions.key(url));}
    boolean add(String url){
        String host=SiteExceptions.key(url);
        if(host==null)return false;
        boolean added=sites.allow(url);
        return activeHosts.add(host)||added;
    }
    boolean setEnabled(String host,boolean enabled){
        if(host==null||!sites.contains("https://"+host))return false;
        String key=SiteExceptions.key("https://"+host);
        return enabled?activeHosts.add(key):activeHosts.remove(key);
    }
    boolean remove(String host){
        if(host==null||!sites.revoke("https://"+host))return false;
        activeHosts.remove(SiteExceptions.key("https://"+host));return true;
    }
    void restore(String host,boolean enabled){
        sites.restore(host);
        if(host!=null&&host.equals(SiteExceptions.key("https://"+host))&&sites.contains("https://"+host))
            setEnabled(host,enabled);
    }
    List<String> snapshot(){
        List<String> list=new ArrayList<>(sites.snapshot());
        Collections.sort(list);return list;
    }
    List<String> activeSnapshot(){
        List<String> list=new ArrayList<>(activeHosts);
        Collections.sort(list);return list;
    }
}
