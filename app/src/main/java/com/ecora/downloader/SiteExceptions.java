package com.ecora.downloader;

import java.net.URI;
import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.List;

final class SiteExceptions {
    private final LinkedHashSet<String> hosts = new LinkedHashSet<>();
    static String key(String url) {
        if(!MediaClassifier.https(url))return null;
        try {
            URI u=new URI(url);
            String host=u.getHost().toLowerCase(Locale.ROOT);
            if(host.startsWith("www."))host=host.substring(4);
            return host+(u.getPort()!=-1&&u.getPort()!=443?":"+u.getPort():"");
        }catch(Exception e){return null;}
    }
    boolean contains(String url){String key=key(url);return key!=null&&hosts.contains(key);}
    boolean allow(String url){String key=key(url);return key!=null&&hosts.add(key);}
    boolean revoke(String url){String key=key(url);return key!=null&&hosts.remove(key);}
    void restore(String key){if(key!=null&&key.equals(key("https://"+key)))hosts.add(key);}
    List<String> snapshot(){return new ArrayList<>(hosts);}
}
