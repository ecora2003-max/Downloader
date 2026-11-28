package com.ecora.downloader;

/** Pure headset geometry: metres, radians via sensor matrices, normalized panel coordinates. */
final class VrMath {
    static final float ASPECT=16f/10f;
    static final int MIN_RENDER_WIDTH=1440,MAX_RENDER_WIDTH=2560,TARGET_LAYOUT_DP=800;
    /** The physical screen geometry stays 16:10; only the virtual UI pixel budget changes. */
    static final class Viewport {
        final int width,height,densityDpi;
        Viewport(int width,int densityDpi){
            this.width=width;this.height=width*5/8;this.densityDpi=densityDpi;
        }
    }
    static Viewport viewport(int phoneDensityDpi,int textureLimit){
        int density=Math.max(120,Math.min(640,phoneDensityDpi>0?phoneDensityDpi:320));
        int limit=Math.min(MAX_RENDER_WIDTH,textureLimit>0?textureLimit:2048);
        int wanted=Math.max(MIN_RENDER_WIDTH,Math.round(TARGET_LAYOUT_DP*density/160f));
        // Always keep 16:10 with integer dimensions and respect the GPU limit.
        int width=Math.max(8,Math.min(wanted,limit)/8*8);
        // The VR dock and responsive WebViews should have a wide logical layout too,
        // even when the pixel budget is capped on high-density/older devices.
        int dpi=Math.max(120,Math.min(density,Math.round(width*160f/TARGET_LAYOUT_DP)));
        return new Viewport(width,dpi);
    }
    static Viewport fallbackViewport(int phoneDensityDpi){
        return new Viewport(MIN_RENDER_WIDTH,Math.max(120,Math.min(360,phoneDensityDpi>0?phoneDensityDpi:320)));
    }
    static final float[] IDENTITY={1,0,0,0,1,0,0,0,1};
    static final class Config {
        final float width,distance,x,y,ipd,warp,fov;
        final boolean dwell;
        Config(float width,float distance,float x,float y,float ipd,float warp,float fov,boolean dwell){
            this.width=clamp(width,1.4f,4.8f,2.8f);this.distance=clamp(distance,1.5f,5f,2.5f);
            this.x=clamp(x,-1.2f,1.2f,0);this.y=clamp(y,-1.2f,1.2f,0);
            this.ipd=clamp(ipd,.050f,.078f,.064f);this.warp=clamp(warp,-.22f,.22f,0);
            this.fov=clamp(fov,40f,120f,78f);this.dwell=dwell;
        }
        static Config defaults(){return new Config(2.8f,2.5f,0,0,.064f,0,78,false);}
        Config adjust(String key,int direction){
            return new Config(width+("size".equals(key)?direction*.15f:0),
                distance+("distance".equals(key)?direction*.20f:0),
                x+("x".equals(key)?direction*.08f:0),y+("y".equals(key)?direction*.08f:0),
                ipd+("ipd".equals(key)?direction*.002f:0),warp+("warp".equals(key)?direction*.02f:0),
                fov+("fov".equals(key)?direction*2f:0),"dwell".equals(key)?!dwell:dwell);
        }
        float height(){return width/ASPECT;}
    }
    static float clamp(float x,float lo,float hi,float fallback){return Float.isFinite(x)?Math.max(lo,Math.min(hi,x)):fallback;}
    /** Rrelative = Rreference transpose * Rcurrent. Inputs are row-major rotations. */
    static float[] relative(float[] reference,float[] current){
        float[] out=new float[9];
        for(int i=0;i<3;i++)for(int j=0;j<3;j++)
            for(int k=0;k<3;k++)out[i*3+j]+=reference[k*3+i]*current[k*3+j];
        return out;
    }
    static final class Hit {
        final float u,v;
        Hit(float u,float v){this.u=u;this.v=v;}
    }
    /** World-locked flat panel. The viewer's forward ray is its local negative Z axis. */
    static Hit gaze(float[] pose,Config c){
        float dz=-pose[8];if(!Float.isFinite(dz)||dz>=-.001f)return null;
        float t=-c.distance/dz;
        float x=-pose[2]*t,y=-pose[5]*t;
        float u=(x-c.x)/c.width+.5f,v=.5f-(y-c.y)/c.height();
        if(!Float.isFinite(u)||!Float.isFinite(v)||u<0||u>1||v<0||v>1)return null;
        return new Hit(u,v);
    }
    /** Column-major OpenGL view matrix; each eye has a local horizontal offset. */
    static void view(float[] pose,float eye,float[] out){
        java.util.Arrays.fill(out,0);
        for(int row=0;row<3;row++)for(int col=0;col<3;col++)out[col*4+row]=pose[col*3+row];
        out[12]=-eye;out[15]=1;
    }
    static boolean near(Hit a,Hit b,float tolerance){
        return a!=null&&b!=null&&(a.u-b.u)*(a.u-b.u)+(a.v-b.v)*(a.v-b.v)<=tolerance*tolerance;
    }
}
