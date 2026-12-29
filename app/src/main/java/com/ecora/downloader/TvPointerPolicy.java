package com.ecora.downloader;

/** Pixel-independent motion and edge-scroll decisions for the TV remote. */
final class TvPointerPolicy {
    static final long FIRST_REPEAT_MS=220, REPEAT_MS=32, IDLE_MS=3500;
    static float step(float span,long heldMs) {
        return Math.max(4f,span*(0.010f+0.030f*Math.min(1f,Math.max(0f,(heldMs-220f)/1100f))));
    }
    static float clamp(float value,float min,float max) {return Math.max(min,Math.min(max,value));}
    static boolean outward(float coordinate,float min,float max,int direction) {
        return direction<0?coordinate<=min+0.5f:direction>0&&coordinate>=max-0.5f;
    }
    static float edgeTicks(long heldMs) {return 0.65f+1.15f*Math.min(1f,Math.max(0f,(heldMs-220f)/900f));}
}
