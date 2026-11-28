package com.ecora.downloader;
public final class SiteExceptionsCheck {
    private static int count;
    private static void expect(boolean v){count++;if(!v)throw new AssertionError("Check "+count);}
    public static void main(String[] args){
        SiteExceptions rules=new SiteExceptions();
        expect(!rules.contains("https://example.org/a"));
        expect(rules.allow("https://www.Example.org/a?token=1"));
        expect(rules.contains("https://example.org/b"));
        expect(rules.contains("https://www.example.org/c"));
        expect(rules.contains("https://example.org:443/c"));
        expect(!rules.contains("https://evil.example.org/c"));
        expect(!rules.contains("https://example.org.evil.test/c"));
        expect(!rules.contains("http://example.org/a"));
        expect(!rules.contains("https://example.org:8443/a"));
        expect(!rules.allow("https://user:pass@example.org/a"));
        expect(!rules.allow("javascript:alert(1)"));
        expect(!rules.allow(null));
        expect(rules.allow("https://example.org:8443/a"));
        expect(rules.contains("https://example.org:8443/b"));
        SiteExceptions restored=new SiteExceptions();
        for(String host:rules.snapshot())restored.restore(host);
        expect(restored.contains("https://example.org/a"));
        expect(restored.contains("https://www.example.org:8443/b"));
        expect(restored.revoke("https://www.example.org/a"));
        expect(!restored.contains("https://example.org/b"));
        expect(restored.contains("https://example.org:8443/b"));
        BlockedLog log=new BlockedLog();
        BlockedLog.Entry past=log.add("https://example.org/a","Pop-up");
        expect(!past.allowed()&&rules.contains(past.url));
        BlockedLog.Entry next=log.add("https://example.org/b","Weiterleitung",true);
        expect(next.allowed()&&log.count()==2);
        expect(log.snapshot().get(1)==past);
        System.out.println(count+" site exception checks passed.");
    }
}
