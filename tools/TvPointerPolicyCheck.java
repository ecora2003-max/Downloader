package com.ecora.downloader;

public final class TvPointerPolicyCheck {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    public static void main(String[] args){
        check(TvPointerPolicy.step(1080,0)>0,"first press moves");
        check(TvPointerPolicy.step(1080,1500)>TvPointerPolicy.step(1080,0),"hold accelerates");
        check(TvPointerPolicy.step(1080,10000)==TvPointerPolicy.step(1080,1500),"bounded speed");
        check(TvPointerPolicy.clamp(-20,5,100)==5,"top/left clamp");
        check(TvPointerPolicy.clamp(120,5,100)==100,"bottom/right clamp");
        check(!TvPointerPolicy.outward(50,5,100,1),"interior no scrolling");
        check(TvPointerPolicy.outward(5,5,100,-1),"upper edge scroll upward");
        check(TvPointerPolicy.outward(100,5,100,1),"lower edge scroll downward");
        check(!TvPointerPolicy.outward(5,5,100,1),"move inward from upper edge");
        check(!TvPointerPolicy.outward(100,5,100,-1),"move inward from lower edge");
        check(TvPointerPolicy.edgeTicks(1500)>TvPointerPolicy.edgeTicks(0),"edge acceleration");
        System.out.println("TV pointer policy: 11 checks passed");
    }
}
