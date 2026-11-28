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
        if(t<=.62f){
            float p=t/.62f, travel=1-(1-p)*(1-p);
            float stretch=(float)Math.sin(p*Math.PI)*.055f;
            return new Frame(from+(to-from)*travel,1+stretch,1-stretch*.55f,0);
        }
        float x=t<.75f?mix(1,.86f,(t-.62f)/.13f)
            :t<.88f?mix(.86f,1.035f,(t-.75f)/.13f):mix(1.035f,1,(t-.88f)/.12f);
        // Keep the leading edge of the bubble at the contact point while it squashes.
        return new Frame(to,x,1+(1-x)*.48f,direction*(1-x)*.5f);
    }
}
