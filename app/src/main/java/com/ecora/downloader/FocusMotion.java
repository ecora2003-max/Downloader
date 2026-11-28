package com.ecora.downloader;

/** Lightweight deterministic slide, contact squash and damped settling. */
final class FocusMotion {
    static final class Frame {
        final float position, scaleX, scaleY, contact;
        Frame(float position,float scaleX,float scaleY,float contact){
            this.position=position;this.scaleX=scaleX;this.scaleY=scaleY;this.contact=contact;
        }
    }
    private static float smooth(float t){return t*t*(3-2*t);}
    private static float mix(float a,float b,float t){return a+(b-a)*smooth(t);}
    static Frame frame(float from,float to,float progress){
        float t=Math.max(0,Math.min(1,progress)),direction=Math.signum(to-from);
        if(direction==0||t>=1)return new Frame(to,1,1,0);
        if(t<=.78f){
            float p=t/.78f, travel=smooth(p);
            return new Frame(from+(to-from)*travel,1,1,0);
        }
        // A restrained 3% compression, no overshoot or extra bounce.
        float x=t<.88f?mix(1,.97f,(t-.78f)/.10f):mix(.97f,1,(t-.88f)/.12f);
        // Keep the leading edge of the bubble at the contact point while it squashes.
        return new Frame(to,x,1+(1-x)*.25f,direction*(1-x)*.5f);
    }
}
