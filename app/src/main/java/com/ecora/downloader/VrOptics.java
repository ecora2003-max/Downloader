package com.ecora.downloader;

/** Optical parameters in metres and tangent-of-angle space, not video/texture coordinates. */
final class VrOptics {
    static final int BOTTOM=0,CENTER=1,TOP=2;
    final String name;
    final float distance,tray;
    final int alignment;
    final float[] coefficients,angles;
    final boolean calibrated,enabled;

    VrOptics(String name,float distance,float tray,int alignment,float[] coefficients,float[] angles,boolean calibrated,boolean enabled){
        this.name=name;
        this.distance=VrMath.clamp(distance,.015f,.100f,.055f);
        this.tray=VrMath.clamp(tray,.005f,.100f,.035f);
        this.alignment=Math.max(BOTTOM,Math.min(TOP,alignment));
        this.coefficients=new float[Math.max(3,Math.min(8,coefficients.length))];
        for(int i=0;i<this.coefficients.length&&i<coefficients.length;i++)this.coefficients[i]=VrMath.clamp(coefficients[i],-2,3,0);
        this.angles=angles==null?null:angles.clone();
        this.calibrated=calibrated;this.enabled=enabled;
    }
    static VrOptics defaults(){return new VrOptics("Manuell",.055f,.035f,CENTER,new float[3],null,false,true);}
    static VrOptics fromCardboard(VrProfile p){return new VrOptics(p.name,p.distance,p.tray,p.alignment,p.coefficients,p.angles,true,true);}
    VrOptics enabled(boolean value){return new VrOptics(name,distance,tray,alignment,coefficients,angles,calibrated,value);}
    float coefficient(int index){return index<coefficients.length?coefficients[index]:0;}
    String alignmentName(){return alignment==BOTTOM?"Unten":alignment==TOP?"Oben":"Zentriert";}
    VrOptics set(String key,int value){
        float d=distance,t=tray;int a=alignment;float[] k=coefficients.clone();
        switch(key){
            case "screenToLens":d=value/1000f;break;
            case "verticalDistance":t=value/1000f;break;
            case "alignment":a=value;break;
            case "k1":k[0]=value/1000f;break;
            case "k2":k[1]=value/1000f;break;
            case "k3":k[2]=value/1000f;break;
            default:return this;
        }
        return new VrOptics(name,d,t,a,k,angles,true,enabled);
    }
    VrOptics adjust(String key,int direction){
        switch(key){
            case "screenToLens":return set(key,Math.round(distance*1000)+direction);
            case "verticalDistance":return set(key,Math.round(tray*1000)+direction);
            case "alignment":return set(key,(alignment+3+direction)%3);
            case "k1":return set(key,Math.round(coefficient(0)*1000)+direction*5);
            case "k2":return set(key,Math.round(coefficient(1)*1000)+direction*5);
            case "k3":return set(key,Math.round(coefficient(2)*1000)+direction*5);
            default:return this;
        }
    }
    double radial(double r){
        double r2=r*r,p=0;
        for(int i=coefficients.length-1;i>=0;i--)p=coefficients[i]+r2*p;
        return r*(1+r2*p);
    }
    double derivative(double r){
        double r2=r*r,p=0;
        for(int i=coefficients.length-1;i>=0;i--)p=(2*i+3)*coefficients[i]+r2*p;
        return 1+r2*p;
    }
    // Restrict inversion to the first monotonic branch. Extreme negative sliders
    // must never fold the mesh back over itself or produce an unbounded result.
    double monotonicLimit(double max){
        double previous=0;
        for(int i=1;i<=128;i++){
            double r=max*i/128;
            if(derivative(r)<.05){
                double lo=previous,hi=r;
                for(int j=0;j<20;j++){double mid=(lo+hi)/2;if(derivative(mid)>=.05)lo=mid;else hi=mid;}
                return Math.max(.0001,lo);
            }
            previous=r;
        }
        return max;
    }
    double inverseRadius(double radius,double limit){
        if(radius<=0)return 0;
        double end=radial(limit);
        if(radius>=end)return limit+(radius-end)/Math.max(.05,derivative(limit));
        double lo=0,hi=limit;
        for(int i=0;i<24;i++){double m=(lo+hi)/2;if(radial(m)<radius)lo=m;else hi=m;}
        return (lo+hi)/2;
    }
    static float tangent(float deg){return (float)Math.tan(Math.toRadians(deg));}
    static final class Eye {
        final float tanX,tanY,centerX,centerY,limit,slope;
        final float left,right,bottom,top,opticX,opticY,opticCenterX,opticCenterY;
        Eye(float tx,float ty,float cx,float cy,float limit,float slope,float left,float right,float bottom,float top,float ox,float oy,float ocx,float ocy){
            tanX=tx;tanY=ty;centerX=cx;centerY=cy;this.limit=limit;this.slope=slope;
            this.left=left;this.right=right;this.bottom=bottom;this.top=top;
            opticX=ox;opticY=oy;opticCenterX=ocx;opticCenterY=ocy;
        }
    }
    Eye eye(VrMath.Config c,int eye,float physicalW,float physicalH){
        float tx=physicalW/4/distance,ty=physicalH/2/distance;
        float cx=VrMath.clamp((eye==0?1:-1)*(physicalW/4-c.ipd/2)/(physicalW/4),-.95f,.95f,0);
        float cy=alignment==CENTER?0:VrMath.clamp((alignment==BOTTOM?1:-1)*(tray-physicalH/2)/(physicalH/2),-.95f,.95f,0);
        double radius=Math.hypot(tx*(1+Math.abs(cx)),ty*(1+Math.abs(cy)));
        float limit=(float)monotonicLimit(Math.max(3,radius+.25));
        float slope=(float)Math.max(.05,derivative(limit));
        if(angles!=null){
            float scale=tangent(c.fov/2)/tangent((angles[2]+angles[3])/2);
            float l=tangent(angles[eye==0?0:1]),r=tangent(angles[eye==0?1:0]);
            float b=tangent(angles[2]),t=tangent(angles[3]);
            return new Eye(tx,ty,cx,cy,limit,slope,l*scale,r*scale,b*scale,t*scale,(r+l)/2,(b+t)/2,(r-l)/2,(t-b)/2);
        }
        // Manual FOV is the full vertical view angle. One common tangent-space
        // scale on both axes preserves the aspect of the virtual flat screen.
        float vertical=tangent(c.fov/2),aspect=tx/ty;
        float natural=(float)Math.max(.01,radial(Math.min(ty,limit)));
        return new Eye(tx,ty,cx,cy,limit,slope,vertical*aspect,vertical*aspect,vertical,vertical,natural*aspect,natural,0,0);
    }
}
