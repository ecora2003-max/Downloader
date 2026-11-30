package com.ecora.downloader;

/** Shared geometry for both eyes, texture mapping and cyclopean gaze input.
 *  A curved plane wraps a 2D source, not a 180/360-degree video projection. */
final class VrScreenGeometry {
    enum Mode {
        FLAT("Flach"), CYLINDER("Zylindrisch"), SPHERE("Sphärisch");
        final String label;
        Mode(String label){this.label=label;}
    }
    static final class Spec {
        final Mode mode;
        final int degrees;
        Spec(Mode mode,int degrees){
            this.mode=mode==null?Mode.FLAT:mode;
            this.degrees=Math.max(20,Math.min(110,degrees));
        }
        static Spec defaults(){return new Spec(Mode.FLAT,70);}
        Spec withMode(Mode mode){return new Spec(mode,degrees);}
        Spec withDegrees(int degrees){return new Spec(mode,degrees);}
        // Avoid a folded/overlapping silhouette when the user moves a
        // strongly curved, small screen far to one side. Limit its corner
        // normal to a forward-visible angle relative to the center ray.
        int effectiveDegrees(VrMath.Config c){
            if(mode==Mode.FLAT)return 0;
            double offset=mode==Mode.SPHERE?Math.hypot(c.x,c.y):Math.abs(c.x);
            double diagonal=mode==Mode.SPHERE?Math.hypot(1,1.0/VrMath.ASPECT):1;
            double limit=Math.toDegrees(2*Math.atan2(c.distance-.15,offset)/diagonal);
            return Math.min(degrees,(int)Math.floor(limit));
        }
        double angle(VrMath.Config c){return Math.toRadians(effectiveDegrees(c));}
    }

    // u and v are the original display coordinates (top left = 0,0).
    static void point(VrMath.Config c,Spec s,float u,float v,float[] out,int at){
        if(s.mode==Mode.FLAT){
            out[at]=c.x+(u-.5f)*c.width;
            out[at+1]=c.y+(.5f-v)*c.height();
            out[at+2]=-c.distance;
            return;
        }
        double angle=s.angle(c),r=c.width/angle,theta=(u-.5)*angle;
        double phi=s.mode==Mode.SPHERE?(.5-v)*angle/VrMath.ASPECT:0;
        double cosPhi=Math.cos(phi);
        out[at]=(float)(c.x+r*cosPhi*Math.sin(theta));
        out[at+1]=(float)(c.y+(s.mode==Mode.SPHERE?r*Math.sin(phi):(.5-v)*c.height()));
        out[at+2]=(float)(-c.distance+r*(1-cosPhi*Math.cos(theta)));
    }

    // Intersect the same surface rendered by the texture mesh. Test both
    // roots: the viewer can be inside or outside the circle/sphere.
    static VrMath.Hit gaze(float[] pose,VrMath.Config c,Spec s){
        if(s.mode==Mode.FLAT)return VrMath.gaze(pose,c);
        double dx=-pose[2],dy=-pose[5],dz=-pose[8];
        if(!Double.isFinite(dx)||!Double.isFinite(dy)||!Double.isFinite(dz)||dz>=-.001)return null;
        double angle=s.angle(c),r=c.width/angle,centerZ=-c.distance+r;
        boolean sphere=s.mode==Mode.SPHERE;
        double a=dx*dx+dz*dz+(sphere?dy*dy:0);
        double b=-dx*c.x-dz*centerZ-(sphere?dy*c.y:0);
        double k=c.x*c.x+centerZ*centerZ+(sphere?c.y*c.y:0)-r*r;
        double disc=b*b-a*k;
        if(a<1e-12||disc<-1e-9)return null;
        double root=Math.sqrt(Math.max(0,disc));
        VrMath.Hit first=uv((-b-root)/a,dx,dy,dz,c,s,centerZ,angle);
        return first!=null?first:uv((-b+root)/a,dx,dy,dz,c,s,centerZ,angle);
    }
    private static VrMath.Hit uv(double t,double dx,double dy,double dz,VrMath.Config c,Spec s,double z,double angle){
        if(t<=0||!Double.isFinite(t))return null;
        double x=t*dx-c.x,y=t*dy-c.y,front=z-t*dz;
        double u=Math.atan2(x,front)/angle+.5;
        double v=s.mode==Mode.SPHERE?.5-Math.atan2(y,Math.hypot(x,front))*VrMath.ASPECT/angle:.5-y/c.height();
        if(!Double.isFinite(u)||!Double.isFinite(v)||u<-.00001||u>1.00001||v<-.00001||v>1.00001)return null;
        return new VrMath.Hit((float)Math.max(0,Math.min(1,u)),(float)Math.max(0,Math.min(1,v)));
    }

    // Interleaved world position xyz + existing GL texture uv (bottom-left).
    static float[] mesh(VrMath.Config c,Spec s,int nx,int ny){
        float[] a=new float[nx*ny*6*5];int at=0;
        int[] dx={0,1,1,0,1,0},dy={0,0,1,0,1,1};
        for(int y=0;y<ny;y++)for(int x=0;x<nx;x++)for(int i=0;i<6;i++){
            float u=(x+dx[i])/(float)nx,v=(y+dy[i])/(float)ny;
            point(c,s,u,1-v,a,at);a[at+3]=u;a[at+4]=v;at+=5;
        }
        return a;
    }
}
