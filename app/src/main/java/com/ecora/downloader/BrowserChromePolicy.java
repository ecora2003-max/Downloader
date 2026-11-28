package com.ecora.downloader;

/** Pure policies shared by the actual UI and regression tests. */
final class BrowserChromePolicy {
    static boolean showStatus(boolean vr,boolean playing){return !vr&&!playing;}
    static boolean showCounters(boolean playing,boolean browser,boolean overview,boolean collapsed){
        return !playing&&browser&&!overview&&!collapsed;
    }
    static boolean showStatusGradient(boolean vr,boolean playing,boolean browser,boolean overview){
        return !vr&&!playing&&browser&&!overview;
    }
    static int menuWidth(int available,int preferred,int horizontalMargin){
        return Math.max(0,Math.min(preferred,available-2*horizontalMargin));
    }
    static float pointerTip(float buttonCenter,float bubbleLeft,float width){
        return Math.max(0,Math.min(width,buttonCenter-bubbleLeft));
    }
    static int cameraHeight(int minHeight,int center,int top){return Math.max(minHeight,2*(center-top));}
    static int cameraBottomPadding(int height,int center,int top){return Math.max(0,height-2*(center-top));}
    /** Include the entire touch row, the clock/battery bounds and the safe camera inset. */
    static int statusBandHeight(int safeTop,int counterTop,int counterHeight,int statusCenter,int statusHalfHeight){
        return Math.max(safeTop,Math.max(counterTop+counterHeight,Math.max(0,statusCenter-statusHalfHeight)+2*statusHalfHeight));
    }
    static int reservedTop(boolean vr,boolean fullscreen,boolean playing,int safeTop,int bandHeight){
        // Fullscreen and VR use the original uninterrupted canvas. Inline playback
        // still respects a physical display cutout even though its status UI is hidden.
        if(vr||fullscreen)return 0;
        return playing?safeTop:Math.max(safeTop,bandHeight);
    }
    static int batteryPercent(int level,int scale){return level<0||scale<=0?-1:Math.max(0,Math.min(100,Math.round(100f*level/scale)));}
}
