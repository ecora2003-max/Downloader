package com.ecora.downloader;

import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;

final class Bookmarks {
    static final int LIMIT=1000;
    static final class Entry {
        final String url,title;
        Entry(String url,String title){this.url=url;this.title=title;}
    }
    private final LinkedHashMap<String, Entry> entries=new LinkedHashMap<>();
    boolean contains(String url){return entries.containsKey(url);}
    int size(){return entries.size();}
    boolean put(String url,String title){
        if(url==null||url.length()>16384||!MediaClassifier.https(url))return false;
        if(!contains(url)&&size()>=LIMIT)return false;
        String name=title==null?"":title.trim();
        if(name.isEmpty())name=url;
        if(name.length()>512)name=name.substring(0,512);
        entries.put(url,new Entry(url,name));
        return true;
    }
    Entry get(String url){return entries.get(url);}
    boolean remove(String url){return entries.remove(url)!=null;}
    List<Entry> snapshot(){return new ArrayList<>(entries.values());}
}
