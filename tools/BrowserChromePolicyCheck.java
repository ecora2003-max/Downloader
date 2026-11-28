package com.ecora.downloader;
final class BrowserChromePolicyCheck {
    static int checks;
    static void check(boolean result){if(!result)throw new AssertionError("check "+checks);checks++;}
    public static void main(String[] args){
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
