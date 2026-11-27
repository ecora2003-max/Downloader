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
        System.out.println(count+" navigation guard checks passed.");
    }
}
