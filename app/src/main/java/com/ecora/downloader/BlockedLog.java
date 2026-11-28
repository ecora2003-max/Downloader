package com.ecora.downloader;

import java.util.ArrayList;
import java.util.List;

final class BlockedLog {
    static final int LIMIT = 500;
    static final class Entry {
        final long time = System.currentTimeMillis();
        final String reason;
        String url;
        private boolean allowed;
        private final BlockedLog owner;
        private final long generation;
        Entry(BlockedLog owner,long generation,String url,String reason,boolean allowed) {
            this.owner=owner;this.generation=generation;this.url=url;this.reason=reason;this.allowed=allowed;
        }
        boolean allowed(){return allowed;}
        boolean openable() { return MediaClassifier.https(url); }
    }
    private final ArrayList<Entry> entries = new ArrayList<>();
    private int count,blockedCount;
    private long generation;
    Entry add(String url, String reason) {
        return add(url,reason,false);
    }
    Entry add(String url,String reason,boolean allowed) {
        Entry entry = new Entry(this,generation,url,reason,allowed);
        count++;if(!allowed)blockedCount++;
        entries.add(0, entry);
        if (entries.size() > LIMIT) entries.remove(entries.size()-1);
        return entry;
    }
    void identify(Entry entry, String url) {
        if (entry != null && entry.url == null && MediaClassifier.https(url)) entry.url = url;
    }
    void markAllowed(Entry entry){
        if(entry==null||entry.owner!=this||entry.generation!=generation||entry.allowed)return;
        entry.allowed=true;blockedCount--;
    }
    int count() { return count; }
    int blockedCount(){return blockedCount;}
    List<Entry> snapshot() { return new ArrayList<>(entries); }
    void clear() { entries.clear(); count=blockedCount=0;generation++; }
}
