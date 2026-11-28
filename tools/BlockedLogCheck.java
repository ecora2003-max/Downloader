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
        expect(log.blockedCount()==0);
        BlockedLog.Entry denied=log.add(null,"Pop-up");
        BlockedLog.Entry permitted=log.add("https://example.org/","Erlaubt",true);
        expect(log.count()==2&&log.blockedCount()==1&&permitted.allowed());
        other.markAllowed(denied);expect(log.blockedCount()==1&&!denied.allowed());
        log.markAllowed(denied);expect(log.blockedCount()==0&&denied.allowed());
        log.markAllowed(denied);expect(log.blockedCount()==0);
        BlockedLog.Entry pending=log.add(null,"Pop-up");
        for(int i=0;i<600;i++)log.add("https://example.org/"+i,"Blockiert");
        expect(log.blockedCount()==601&&log.snapshot().size()==BlockedLog.LIMIT);
        log.markAllowed(pending);expect(log.blockedCount()==600);
        log.clear();log.markAllowed(denied);expect(log.blockedCount()==0&&log.count()==0);
        System.out.println(count+" blocked log checks passed.");
    }
}
