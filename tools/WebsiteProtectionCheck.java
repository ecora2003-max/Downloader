package com.ecora.downloader;
public final class WebsiteProtectionCheck {
    private static int n;
    private static void check(boolean b){if(!b)throw new AssertionError("Website protection check "+(n+1));n++;}
    public static void main(String[] args){
        String site="https://www.Example.org/video",other="https://other.org/";
        WebsiteProtection rules=new WebsiteProtection();
        check(!rules.applies(site));check(rules.add(site));check(!rules.add("https://example.org/"));
        check(rules.applies("https://example.org/other"));check(!rules.applies("https://sub.example.org/"));
        check(!rules.applies("https://example.org.evil.org/"));check(!rules.applies("http://example.org/"));
        check(!rules.applies("https://example.org:8443/"));check(!rules.add("https://user:secret@example.org/"));
        check(!rules.setEnabled("nonexistent.org",true));check(!rules.applies("https://nonexistent.org/"));
        check(rules.add(other));check(rules.setEnabled("example.org",false));
        check(rules.contains(site));check(!rules.applies(site));check(rules.applies(other));
        check(rules.activeSnapshot().size()==1);check(rules.snapshot().size()==2);
        WebsiteProtection restored=new WebsiteProtection();
        for(String host:rules.snapshot())restored.restore(host,rules.activeSnapshot().contains(host));
        check(restored.contains(site));check(!restored.applies(site));check(restored.applies(other));
        check(restored.add(site));check(restored.applies(site));check(restored.snapshot().size()==2);
        check(restored.setEnabled("other.org",false));check(!restored.applies(other));check(restored.applies(site));
        NavigationGuard g=new NavigationGuard();
        g.setEnabled(false,site);g.authorize(site);
        g.setWebsiteProtection(restored.applies(site));
        check(g.enabled());check(!g.allowsPopup());check(!g.allowMainFrame("https://evil.org/",false));
        check(g.allowMainFrame("https://example.org/internal",false));
        g.setInternalBlocked(true,site);check(!g.allowMainFrame("https://example.org/internal",false));
        g.setWebsiteProtection(restored.applies(other));g.authorize(other);
        check(!g.enabled());check(g.allowsPopup());check(g.allowMainFrame(site,false));
        g.started(site);g.setWebsiteProtection(restored.applies(site));check(g.enabled());
        check(restored.remove("example.org"));g.setWebsiteProtection(restored.applies(site));check(!g.enabled());
        check(!restored.contains(site));check(!restored.applies(site));check(restored.contains(other));
        g.setEnabled(true,site);check(g.enabled());g.setWebsiteProtection(false);check(g.enabled());
        WebsiteProtection legacyOff=new WebsiteProtection();
        legacyOff.restore("example.org",false);legacyOff.restore("other.org",false);
        check(legacyOff.snapshot().size()==2);check(legacyOff.activeSnapshot().isEmpty());
        WebsiteProtection legacyOn=new WebsiteProtection();
        legacyOn.restore("example.org",true);legacyOn.restore("other.org",true);
        check(legacyOn.activeSnapshot().size()==2);
        legacyOn.restore("https://invalid.org",true);check(legacyOn.snapshot().size()==2);
        System.out.println(n+" website protection checks passed.");
    }
}
