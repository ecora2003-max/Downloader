package com.ecora.downloader;

import java.util.ArrayList;
import java.util.List;

final class BlockedLog {
    static final int LIMIT = 500;
    static final class Entry {
        final long time = System.currentTimeMillis();
        final String reason;
        String url;
        Entry(String url, String reason) { this.url = url; this.reason = reason; }
        boolean openable() { return MediaClassifier.https(url); }
    }
    private final ArrayList<Entry> entries = new ArrayList<>();
    private int count;
    Entry add(String url, String reason) {
        Entry entry = new Entry(url, reason);
        count++;
        entries.add(0, entry);
        if (entries.size() > LIMIT) entries.remove(entries.size()-1);
        return entry;
    }
    void identify(Entry entry, String url) {
        if (entry != null && entry.url == null && MediaClassifier.https(url)) entry.url = url;
    }
    int count() { return count; }
    List<Entry> snapshot() { return new ArrayList<>(entries); }
    void clear() { entries.clear(); count = 0; }
}
