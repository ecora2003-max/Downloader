package com.ecora.downloader;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.List;

/** Compact local session metadata. Nothing here serializes a WebView, cookie, or screenshot. */
final class TabSession {
    static final int MAX_TABS=12;
    private static final int MAX_URL=65535,MAX_TITLE=2048,MAX_ENCODED=4*1024*1024;
    static final class Entry {
        final String url,title;
        final boolean protectedMode,internalBlocked,overlayProtection,desktopMode;
        Entry(String url,String title,boolean protectedMode,boolean internalBlocked,boolean overlayProtection){
            this(url,title,protectedMode,internalBlocked,overlayProtection,false);
        }
        Entry(String url,String title,boolean protectedMode,boolean internalBlocked,boolean overlayProtection,boolean desktopMode){
            this.url=url;
            String label=title==null?"":title;
            this.title=label.length()>MAX_TITLE?label.substring(0,MAX_TITLE):label;
            this.protectedMode=protectedMode;this.internalBlocked=internalBlocked;this.overlayProtection=overlayProtection;this.desktopMode=desktopMode;
        }
        boolean valid(){return url!=null&&url.length()<=MAX_URL&&MediaClassifier.https(url);}
        int flags(){return (protectedMode?1:0)|(internalBlocked?2:0)|(overlayProtection?4:0)|(desktopMode?8:0);}
    }
    final List<Entry> entries;
    final int active;
    TabSession(List<Entry> input,int requestedActive){
        ArrayList<Entry> valid=new ArrayList<>();
        int selected=0;
        for(int i=0;i<input.size()&&i<MAX_TABS;i++){
            Entry e=input.get(i);
            if(e!=null&&e.valid()){
                // When a corrupted row was removed, keep the nearest preceding valid selection.
                if(i<=requestedActive)selected=valid.size();
                valid.add(e);
            }
        }
        entries=Collections.unmodifiableList(valid);
        active=selected;
    }
    private static String encodeText(String value){
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
    private static String decodeText(String value){
        return new String(Base64.getUrlDecoder().decode(value),StandardCharsets.UTF_8);
    }
    String encode(){
        StringBuilder out=new StringBuilder("1\n").append(active);
        for(Entry e:entries)out.append('\n').append(e.flags()).append('\t').append(encodeText(e.url)).append('\t').append(encodeText(e.title));
        return out.toString();
    }
    static TabSession decode(String raw){
        ArrayList<Entry> rows=new ArrayList<>();
        if(raw==null||raw.length()>MAX_ENCODED)return new TabSession(rows,0);
        String[] lines=raw.split("\n",MAX_TABS+3);
        if(lines.length<2||!"1".equals(lines[0]))return new TabSession(rows,0);
        int selected=0;
        try{selected=Integer.parseInt(lines[1]);}catch(NumberFormatException ignored){}
        for(int i=2;i<lines.length&&rows.size()<MAX_TABS;i++){
            Entry entry=null;
            try{
                String[] values=lines[i].split("\t",-1);
                if(values.length==3){
                    int flags=Integer.parseInt(values[0]);
                    if(flags>=0&&flags<=15)entry=new Entry(decodeText(values[1]),decodeText(values[2]),
                        (flags&1)!=0,(flags&2)!=0,(flags&4)!=0,(flags&8)!=0);
                }
            }catch(IllegalArgumentException ignored){}
            rows.add(entry);
        }
        return new TabSession(rows,selected);
    }
}
