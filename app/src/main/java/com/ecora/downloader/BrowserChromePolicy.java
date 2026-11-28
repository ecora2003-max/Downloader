package com.ecora.downloader;

/** Pure policies shared by the actual UI and regression tests. */
final class BrowserChromePolicy {
    static boolean showStatus(boolean vr,boolean playing){return !vr&&!playing;}
    static boolean showCounters(boolean playing,boolean browser,boolean overview,boolean collapsed){
        return !playing&&browser&&!overview&&!collapsed;
    }
    static int cameraHeight(int minHeight,int center,int top){return Math.max(minHeight,2*(center-top));}
    static int cameraBottomPadding(int height,int center,int top){return Math.max(0,height-2*(center-top));}
    static int batteryPercent(int level,int scale){return level<0||scale<=0?-1:Math.max(0,Math.min(100,Math.round(100f*level/scale)));}
}
