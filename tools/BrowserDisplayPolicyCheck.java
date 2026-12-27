package com.ecora.downloader;

import java.util.Arrays;

final class BrowserDisplayPolicyCheck {
    private static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args){
        String original="Mozilla/5.0 (Linux; Android 15; Pixel; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.0.0 Mobile Safari/537.36";
        String desktop=BrowserDisplayPolicy.desktopUserAgent(original);
        check(desktop.contains("(X11; Linux x86_64)"));
        check(desktop.contains("Chrome/131.0.0.0"));
        check(!desktop.contains("Android")&&!desktop.contains("Mobile")&&!desktop.contains("Version/4.0"));
        check(BrowserDisplayPolicy.desktopUserAgent(desktop).equals(desktop));
        check(BrowserDisplayPolicy.viewportScript(false).contains("user-scalable=yes"));
        check(BrowserDisplayPolicy.viewportScript(true).contains("width=1280"));
        TabSession.Entry mobile=new TabSession.Entry("https://example.test","mobile",true,false,true);
        TabSession.Entry pc=new TabSession.Entry("https://example.test","pc",true,false,true,true);
        TabSession decoded=TabSession.decode(new TabSession(Arrays.asList(mobile,pc),1).encode());
        check(decoded.entries.size()==2&&decoded.active==1);
        check(!decoded.entries.get(0).desktopMode&&decoded.entries.get(1).desktopMode);
        check(!TabSession.decode(new TabSession(Arrays.asList(mobile),0).encode()).entries.get(0).desktopMode);
        System.out.println("Desktop display and tab session policy checks passed");
    }
}
