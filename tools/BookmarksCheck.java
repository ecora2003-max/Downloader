package com.ecora.downloader;
public final class BookmarksCheck {
    private static int count;
    private static void expect(boolean value){count++;if(!value)throw new AssertionError("Check "+count);}
    public static void main(String[] args){
        Bookmarks b=new Bookmarks();
        expect(b.size()==0);
        expect(b.put("https://example.org/a"," Alpha "));
        expect(b.contains("https://example.org/a"));
        expect(b.get("https://example.org/a").title.equals("Alpha"));
        expect(b.put("https://example.org/a","Renamed"));
        expect(b.size()==1);
        expect(b.get("https://example.org/a").title.equals("Renamed"));
        expect(b.put("https://example.org/b",""));
        expect(b.get("https://example.org/b").title.equals("https://example.org/b"));
        expect(b.snapshot().size()==2);
        expect(!b.put("javascript:alert(1)","Bad"));
        expect(!b.put("file:///tmp/a","Bad"));
        expect(!b.put("https://user:pass@example.org/","Bad"));
        expect(!b.put(null,"Bad"));
        expect(b.remove("https://example.org/a"));
        expect(!b.contains("https://example.org/a"));
        expect(!b.remove("https://example.org/a"));
        for(int i=1;i<Bookmarks.LIMIT;i++)if(!b.put("https://example.org/"+i,"Item"))throw new AssertionError("Capacity");
        expect(b.size()==Bookmarks.LIMIT);
        expect(!b.put("https://other.org/x","Too many"));
        expect(b.put("https://example.org/b","Updated at limit"));
        System.out.println(count+" bookmark checks passed.");
    }
}
