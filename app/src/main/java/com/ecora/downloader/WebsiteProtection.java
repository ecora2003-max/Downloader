package com.ecora.downloader;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Persistent opt-in rules for the existing navigation guard, not blocklist exceptions. */
final class WebsiteProtection {
    private final SiteExceptions sites = new SiteExceptions();
    private boolean enabled = true;
    boolean enabled(){return enabled;}
    void setEnabled(boolean value){enabled=value;}
    boolean contains(String url){return sites.contains(url);}
    boolean applies(String url){return enabled&&contains(url);}
    boolean add(String url){return sites.allow(url);}
    boolean remove(String host){return sites.revoke("https://"+host);}
    void restore(String host){sites.restore(host);}
    List<String> snapshot(){
        List<String> list=new ArrayList<>(sites.snapshot());
        Collections.sort(list);return list;
    }
}
