package com.ecora.downloader;

/** Monotonic inactivity timer: rotation alone never wakes an idle pointer. */
final class VrPointerPolicy {
    static final long IDLE_MS=4000,FADE_MS=220;
    static boolean interactive(long now,long last,boolean held){
        return held||now-last<IDLE_MS;
    }
    static float alpha(long now,long last,boolean held){
        if(held)return 1;
        float t=Math.max(0,Math.min(1,(now-last-IDLE_MS)/(float)FADE_MS));
        return 1-t*t*(3-2*t);
    }
}
