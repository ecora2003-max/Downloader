package com.ecora.downloader;
final class LocalVideoGeometryCheck {
    private static int count;
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);count++;}
    private static void fit(int w,int h,int vw,int vh,float x,float y){
        float[] result=LocalVideoGeometry.fit(w,h,vw,vh);
        check(Math.abs(result[0]-x)<.001f&&Math.abs(result[1]-y)<.001f,"fit "+w+"x"+h+" / "+vw+"x"+vh);
    }
    public static void main(String[] args){
        fit(1440,810,1920,1080,1,1);
        fit(1440,400,1920,1080,400f*16/9/1440,1);
        fit(1080,1920,1920,1080,1,1080f*9/16/1920);
        fit(1440,400,1080,1920,225f/1440,1);
        fit(0,0,1920,1080,1,1);
        fit(1440,400,0,0,1,1);
        for(int flags=0;flags<16;flags++)
            check(LocalVideoGeometry.mayPlay((flags&1)!=0,(flags&2)!=0,(flags&4)!=0,(flags&8)!=0)==(flags==15),"play gates "+flags);
        System.out.println("LocalVideoGeometry: "+count+" checks passed");
    }
}
