package com.ecora.downloader;
public final class NavigationGuardCheck {
    private static int count;
    private static void expect(boolean want, boolean actual) {
        ++count;
        if(want!=actual)throw new AssertionError("Check "+count+": expected "+want+", got "+actual);
    }
    public static void main(String[] args) {
        NavigationGuard guard=new NavigationGuard();
        expect(true,guard.enabled());
        expect(true,guard.internalAllowed());
        guard.authorize("https://example.org/video");
        expect(true,guard.allowMainFrame("https://example.org/watch?x=1",false));
        expect(true,guard.allowMainFrame("https://www.example.org/watch",false));
        expect(false,guard.allowMainFrame("https://example.org.evil.test/ad",false));
        expect(false,guard.allowMainFrame("https://api.example.org/ad",false));
        guard.finished("https://www.example.org/watch");
        guard.setInternalAllowed(false,"https://www.example.org/watch");
        expect(false,guard.allowMainFrame("https://www.example.org/other",false));
        guard.authorize("https://example.org/video");
        expect(true,guard.allowMainFrame("https://example.org/video",false));
        expect(false,guard.allowMainFrame("https://other.org/ad",false));
        expect(false,guard.allowMainFrame("https://other.org/ad",true));
        expect(false,guard.allowMainFrame("https://example.org/ad",false));
        expect(true,guard.allowMainFrame("https://www.example.org/watch",true));
        expect(true,guard.allowMainFrame("https://www.example.org/watch#play",false));
        guard.finished("https://www.example.org/watch");
        expect(false,guard.allowMainFrame("https://www.example.org/redirect",true));
        expect(false,guard.allowMainFrame("https://www.example.org/watch?ad=1",false));
        expect(false,guard.allowMainFrame("https://www.example.org:444/watch",false));
        expect(false,guard.allowMainFrame("http://www.example.org/watch",false));
        expect(false,guard.allowMainFrame("intent://ad",false));
        guard.authorize("https://new.org/");
        expect(true,guard.allowMainFrame("https://new.org",false));
        expect(false,guard.allowMainFrame("https://new.org.evil.test",true));
        guard.setEnabled(false,"https://new.org/");
        expect(true,guard.allowMainFrame("https://other.org/ad",false));
        expect(false,guard.allowMainFrame("javascript:alert(1)",false));
        guard.finished("https://other.org/ad");
        guard.setEnabled(true,"https://other.org/ad");
        expect(true,guard.allowMainFrame("https://other.org/ad#time",false));
        expect(false,guard.allowMainFrame("https://new.org/",false));
        guard.setInternalAllowed(true,"https://other.org/ad");
        expect(true,guard.allowMainFrame("https://other.org/page",false));
        NavigationGuard second=new NavigationGuard();
        expect(true,second.internalAllowed());
        expect(false,second.anchor().equals(guard.anchor()));
        second.authorize("https://example.org/a");
        second.finished("https://example.org/a");
        expect(true,second.allowMainFrame("https://example.org/b",false));
        second.started("https://example.org/b");
        expect(true,second.anchor().equals("https://example.org/b"));
        expect(false,second.allowMainFrame("https://other.org/a",true));
        second.setInternalAllowed(false,"https://example.org/b");
        expect(false,second.allowMainFrame("https://example.org/c",false));
        expect(true,second.allowMainFrame("https://example.org/b#top",false));
        expect(false,second.allowsPopup());
        second.setEnabled(false,"https://example.org/b");
        expect(true,second.allowsPopup());
        expect(true,second.allowMainFrame("https://external.org/",false));
        expect(false,second.allowMainFrame("intent://external",false));
        second.setEnabled(true,"https://example.org/b");
        expect(false,second.allowsPopup());
        expect(false,second.allowMainFrame("https://external.org/",false));
        second.setInternalAllowed(false,"https://example.org/b");
        second.authorize("https://example.org/b"); // manual refresh
        expect(true,second.enabled());
        expect(false,second.internalAllowed());
        expect(true,second.allowMainFrame("https://example.org/b",false));
        expect(false,second.allowMainFrame("https://external.org/redirect",true));
        second.finished("https://example.org/b");
        expect(false,second.allowMainFrame("https://example.org/c",false));
        System.out.println(count+" navigation guard checks passed.");
    }
}
