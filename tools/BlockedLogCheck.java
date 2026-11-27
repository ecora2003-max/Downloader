package com.ecora.downloader;
public final class BlockedLogCheck {
    private static int count;
    private static void expect(boolean value){count++;if(!value)throw new AssertionError("Check "+count);}
    public static void main(String[] args){
        BlockedLog log=new BlockedLog();
        BlockedLog.Entry entry=log.add(null,"Pop-up");
        expect(log.count()==1);
        expect(!entry.openable());
        log.identify(entry,"javascript:alert(1)");
        expect(entry.url==null);
        log.identify(entry,"https://example.org/ad");
        expect(entry.openable());
        log.identify(entry,"https://example.org/other");
        expect(entry.url.equals("https://example.org/ad"));
        log.add("https://example.org/ad","Weiterleitung");
        expect(log.count()==2);
        expect(log.snapshot().get(1)==entry);
        BlockedLog other=new BlockedLog();
        expect(other.count()==0);
        for(int i=0;i<600;i++)log.add("https://example.org/"+i,"Weiterleitung");
        expect(log.count()==602);
        expect(log.snapshot().size()==BlockedLog.LIMIT);
        log.clear();expect(log.count()==0&&log.snapshot().isEmpty());
        System.out.println(count+" blocked log checks passed.");
    }
}
