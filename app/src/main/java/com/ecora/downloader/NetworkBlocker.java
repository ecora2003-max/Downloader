package com.ecora.downloader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.net.IDN;
import java.net.URI;
import java.util.*;

/** Process-wide HTTP(S) resource policy. Never fetches URLs or stores request paths. */
final class NetworkBlocker {
    private static final Set<String> SUFFIXES=Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
        ("doubleclick.net googlesyndication.com googleadservices.com google-analytics.com googletagmanager.com "+
         "adnxs.com taboola.com outbrain.com criteo.com criteo.net rubiconproject.com openx.net pubmatic.com "+
         "adsrvr.org adform.net advertising.com scorecardresearch.com quantserve.com demdex.net bluekai.com "+
         "2o7.net omtrdc.net moatads.com adsafeprotected.com doubleverify.com exoclick.com exosrv.com "+
         "trafficjunky.net trafficjunky.com popads.net popcash.net propellerads.com adsterra.com ad-maven.com "+
         "onclicka.com clickadu.com hilltopads.net mgid.com revcontent.com bidswitch.net casalemedia.com "+
         "33across.com smartadserver.com yieldmo.com yieldlab.net adition.com rlcdn.com tapad.com mathtag.com "+
         "clarity.ms").split(" "))));
    private volatile Set<String> hosts=Collections.emptySet(), allowed=Collections.emptySet();
    private volatile boolean enabled=true;
    private static final int MAX_LOG_HOSTS=400;
    private final LinkedHashMap<String,Entry> log=new LinkedHashMap<>(16,.75f,true);
    private long total;

    static final class Match {
        final String host,reason;
        Match(String host,String reason){this.host=host;this.reason=reason;}
    }
    static final class Entry {
        final String host,reason;
        final long count;
        Entry(String host,String reason,long count){this.host=host;this.reason=reason;this.count=count;}
    }
    static String normalizeHost(String raw){
        if(raw==null)return null;
        String h=raw.trim().toLowerCase(Locale.ROOT);
        if(h.endsWith("."))h=h.substring(0,h.length()-1);
        if(h.isEmpty()||h.length()>253)return null;
        try{h=IDN.toASCII(h,IDN.USE_STD3_ASCII_RULES).toLowerCase(Locale.ROOT);}
        catch(IllegalArgumentException e){return null;}
        if(h.length()>253||h.indexOf('.')<0||h.endsWith(".")||h.endsWith(".localhost")||h.endsWith(".local"))return null;
        String[] labels=h.split("\\.",-1);
        for(String label:labels){
            if(label.isEmpty()||label.length()>63||label.startsWith("-")||label.endsWith("-"))return null;
            for(int i=0;i<label.length();i++){
                char c=label.charAt(i);
                if(!(c>='a'&&c<='z'||c>='0'&&c<='9'||c=='-'))return null;
            }
        }
        String last=labels[labels.length-1];
        boolean numeric=true;for(int i=0;i<last.length();i++)if(last.charAt(i)<'0'||last.charAt(i)>'9')numeric=false;
        return numeric?null:h;
    }
    static Set<String> readHosts(Reader source)throws IOException{
        Set<String> out=new HashSet<>();
        BufferedReader in=new BufferedReader(source);
        String line;
        while((line=in.readLine())!=null){
            int comment=line.indexOf('#');if(comment>=0)line=line.substring(0,comment);
            String[] parts=line.trim().split("\\s+");
            if(parts.length<2||!(parts[0].equals("0.0.0.0")||parts[0].equals("127.0.0.1")||parts[0].equals("::")||parts[0].equals("::1")))continue;
            for(int i=1;i<parts.length;i++){String host=normalizeHost(parts[i]);if(host!=null)out.add(host);}
        }
        return out;
    }
    void setHosts(Collection<String> values){hosts=normalized(values);}
    void setAllowed(Collection<String> values){allowed=normalized(values);}
    private static Set<String> normalized(Collection<String> values){
        HashSet<String> result=new HashSet<>();
        for(String value:values){String h=normalizeHost(value);if(h!=null)result.add(h);}
        return Collections.unmodifiableSet(result);
    }
    boolean enabled(){return enabled;}
    void setEnabled(boolean value){enabled=value;}
    int hostCount(){return hosts.size();}
    int suffixCount(){return SUFFIXES.size();}
    Set<String> allowedHosts(){return allowed;}
    boolean isAllowed(String host){return allowed.contains(normalizeHost(host));}
    synchronized void allow(String raw){String h=normalizeHost(raw);if(h!=null){HashSet<String> copy=new HashSet<>(allowed);copy.add(h);allowed=Collections.unmodifiableSet(copy);}}
    synchronized void revoke(String raw){HashSet<String> copy=new HashSet<>(allowed);copy.remove(normalizeHost(raw));allowed=Collections.unmodifiableSet(copy);}
    Match match(String scheme,String rawHost,String path){
        if(!enabled||!("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme)))return null;
        String h=normalizeHost(rawHost);
        if(h==null||allowed.contains(h))return null;
        if(hosts.contains(h))return new Match(h,"Hostliste");
        String parent=h;
        while(true){
            if(SUFFIXES.contains(parent))return new Match(h,"Werbe-/Tracking-Domain");
            int dot=parent.indexOf('.');if(dot<0)break;parent=parent.substring(dot+1);
        }
        String p=path==null?"":path;
        // On mixed-use hosts only match specific known advertising/measurement endpoints.
        if((h.equals("www.facebook.com")&&(p.equals("/tr")||p.startsWith("/tr/")))||
           (h.equals("connect.facebook.net")&&p.endsWith("/fbevents.js"))||
           (h.equals("www.google.com")&&(p.startsWith("/pagead/")||p.equals("/ccm/collect")))||
           (h.equals("www.youtube.com")&&p.startsWith("/pagead/")))
            return new Match(h,"Tracking-Endpunkt");
        return null;
    }
    Match matchUrl(String url){
        try{URI uri=new URI(url);return match(uri.getScheme(),uri.getHost(),uri.getPath());}
        catch(Exception ignored){return null;}
    }
    synchronized void record(Match m){
        if(m==null)return;
        total++;
        Entry old=log.get(m.host);
        log.put(m.host,new Entry(m.host,m.reason,old==null?1:old.count+1));
        if(log.size()>MAX_LOG_HOSTS)log.remove(log.keySet().iterator().next());
    }
    synchronized long total(){return total;}
    synchronized List<Entry> entries(){ArrayList<Entry> list=new ArrayList<>(log.values());Collections.reverse(list);return list;}
    synchronized void clear(){log.clear();total=0;}
}
