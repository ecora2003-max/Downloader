package com.ecora.downloader;
final class BrowserChromePolicyCheck {
    static int checks;
    static void check(boolean result){if(!result)throw new AssertionError("check "+checks);checks++;}
    public static void main(String[] args){
        check(BrowserChromePolicy.showStatusGradient(false,false,true,false));
        check(!BrowserChromePolicy.showStatusGradient(true,false,true,false));
        check(!BrowserChromePolicy.showStatusGradient(false,true,true,false));
        check(!BrowserChromePolicy.showStatusGradient(false,false,false,false));
        check(!BrowserChromePolicy.showStatusGradient(false,false,true,true));
        check(BrowserChromePolicy.menuWidth(400,288,8)==288);
        check(BrowserChromePolicy.menuWidth(270,288,8)==254);
        check(BrowserChromePolicy.menuWidth(10,288,8)==0);
        check(BrowserChromePolicy.pointerTip(266,0,288)==266);
        check(BrowserChromePolicy.pointerTip(366,100,288)==266);
        check(BrowserChromePolicy.pointerTip(-2,0,288)==0);
        check(BrowserChromePolicy.pointerTip(300,0,288)==288);
        check(BrowserChromePolicy.showStatus(false,false));
        check(!BrowserChromePolicy.showStatus(true,false));
        check(!BrowserChromePolicy.showStatus(false,true));
        check(!BrowserChromePolicy.showStatus(true,true));
        check(BrowserChromePolicy.showCounters(false,true,false,false));
        check(!BrowserChromePolicy.showCounters(true,true,false,false));
        check(!BrowserChromePolicy.showCounters(false,false,false,false));
        check(!BrowserChromePolicy.showCounters(false,true,true,false));
        check(!BrowserChromePolicy.showCounters(false,true,false,true));
        for(int center:new int[]{8,14,17,24,35}){
            int top=Math.max(0,center-17),height=BrowserChromePolicy.cameraHeight(44,center,top);
            int pad=BrowserChromePolicy.cameraBottomPadding(height,center,top);
            check(height>=44);check(top+(height-pad)/2==center);check(pad>=0);
        }
        // No notch: one 44dp row, not a second system bar.
        check(BrowserChromePolicy.statusBandHeight(24,0,44,22,16)==44);
        // Central camera with the whole 44dp touch target reserved.
        check(BrowserChromePolicy.statusBandHeight(40,7,44,24,16)==51);
        // Side notch and narrow-screen two-row layout.
        check(BrowserChromePolicy.statusBandHeight(38,38,44,60,16)==82);
        check(BrowserChromePolicy.statusBandHeight(24,44,44,22,16)==88);
        check(BrowserChromePolicy.statusBandHeight(72,0,44,20,16)==72);
        check(BrowserChromePolicy.reservedTop(false,false,false,24,44)==44);
        check(BrowserChromePolicy.reservedTop(false,false,false,50,44)==50);
        check(BrowserChromePolicy.reservedTop(false,false,true,24,44)==24);
        check(BrowserChromePolicy.reservedTop(false,true,true,24,44)==0);
        check(BrowserChromePolicy.reservedTop(true,false,false,24,44)==0);
        check(BrowserChromePolicy.batteryPercent(94,100)==94);
        check(BrowserChromePolicy.batteryPercent(1,3)==33);
        check(BrowserChromePolicy.batteryPercent(2,3)==67);
        check(BrowserChromePolicy.batteryPercent(0,100)==0);
        check(BrowserChromePolicy.batteryPercent(101,100)==100);
        check(BrowserChromePolicy.batteryPercent(-1,100)==-1);
        check(BrowserChromePolicy.batteryPercent(50,0)==-1);
        System.out.println("BrowserChromePolicy: "+checks+" checks passed");
    }
}
