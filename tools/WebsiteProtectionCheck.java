package com.ecora.downloader;
public final class WebsiteProtectionCheck {
    private static int n;
    private static void check(boolean b){if(!b)throw new AssertionError("Website protection check "+(n+1));n++;}
    public static void main(String[] args){
        String site="https://www.Example.org/video";
        WebsiteProtection rules=new WebsiteProtection();
        check(rules.enabled());check(!rules.applies(site));
        check(rules.add(site));check(!rules.add("https://example.org/"));
        check(rules.applies("https://example.org/other"));check(!rules.applies("https://sub.example.org/"));
        check(!rules.applies("https://example.org.evil.org/"));check(!rules.applies("http://example.org/"));
        check(!rules.applies("https://example.org:8443/"));check(!rules.add("https://user:secret@example.org/"));
        rules.setEnabled(false);check(rules.contains(site));check(!rules.applies(site));
        WebsiteProtection restored=new WebsiteProtection();
        restored.setEnabled(rules.enabled());for(String host:rules.snapshot())restored.restore(host);
        check(restored.contains(site));check(!restored.applies(site));
        restored.setEnabled(true);check(restored.applies(site));
        NavigationGuard g=new NavigationGuard();
        g.setEnabled(false,site);g.authorize(site);
        g.setWebsiteProtection(restored.applies(site));
        check(g.enabled());check(!g.allowsPopup());check(!g.allowMainFrame("https://evil.org/",false));
        check(g.allowMainFrame("https://example.org/internal",false));
        g.setInternalBlocked(true,site);check(!g.allowMainFrame("https://example.org/internal",false));
        g.setWebsiteProtection(restored.applies("https://other.org/"));g.authorize("https://other.org/");
        check(!g.enabled());check(g.allowsPopup());check(g.allowMainFrame(site,false));
        g.started(site);g.setWebsiteProtection(restored.applies(site));check(g.enabled());
        check(restored.remove("example.org"));g.setWebsiteProtection(restored.applies(site));check(!g.enabled());
        check(restored.snapshot().isEmpty());
        g.setEnabled(true,site);check(g.enabled());g.setWebsiteProtection(false);check(g.enabled());
        System.out.println(n+" website protection checks passed.");
    }
}
