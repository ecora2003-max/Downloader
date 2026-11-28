package com.ecora.downloader;

/** One bounded scroll step; does not emulate a click or move an inactive page. */
final class VrScrollPolicy {
    static int step(int direction,int viewport){
        if(direction==0||viewport<=0)return 0;
        return (direction<0?-1:1)*Math.max(1,Math.round(viewport*.62f));
    }
    static int anchor(long id,int fallback,long[] ids){
        if(ids.length==0)return -1;
        for(int i=0;i<ids.length;i++)if(ids[i]==id)return i;
        return Math.max(0,Math.min(ids.length-1,fallback));
    }
}
