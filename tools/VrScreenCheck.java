package com.ecora.downloader;

public final class VrScreenCheck {
    private static int checks;
    private static void require(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    private static float[] ray(float x,float y,float z){
        float d=(float)Math.sqrt(x*x+y*y+z*z);
        return new float[]{1,0,-x/d,0,1,-y/d,0,0,-z/d};
    }
    public static void main(String[] args){
        float[] p=new float[3];
        for(VrScreenGeometry.Mode mode:VrScreenGeometry.Mode.values())
        for(int degrees:new int[]{20,70,110})
        for(float width:new float[]{1.4f,2.8f,4.8f})
        for(float distance:new float[]{1.5f,2.5f,5f})
        for(float x:new float[]{-1.2f,0,1.2f})
        for(float y:new float[]{-1.2f,0,1.2f}){
            VrMath.Config c=new VrMath.Config(width,distance,x,y,.064f,0,78,false);
            VrScreenGeometry.Spec s=new VrScreenGeometry.Spec(mode,degrees);
            for(float u:new float[]{.001f,.2f,.5f,.8f,.999f})
            for(float v:new float[]{.001f,.2f,.5f,.8f,.999f}){
                VrScreenGeometry.point(c,s,u,v,p,0);
                require(Float.isFinite(p[0])&&Float.isFinite(p[1])&&p[2]<-.05f,"invalid/behind eye");
                VrMath.Hit hit=VrScreenGeometry.gaze(ray(p[0],p[1],p[2]),c,s);
                require(hit!=null&&Math.abs(hit.u-u)<.0002&&Math.abs(hit.v-v)<.0002,
                        "roundtrip "+mode+" "+degrees+" w="+width+" d="+distance+" x="+x+" y="+y+" "+u+","+v+" hit="+(hit==null?"none":hit.u+","+hit.v));
            }
            float[] mesh=VrScreenGeometry.mesh(c,s,4,3);
            require(mesh.length==4*3*6*5,"mesh size");
            for(int i=0;i<mesh.length;i+=5){
                VrScreenGeometry.point(c,s,mesh[i+3],1-mesh[i+4],p,0);
                require(p[0]==mesh[i]&&p[1]==mesh[i+1]&&p[2]==mesh[i+2],"mesh uv");
            }
            require(VrScreenGeometry.gaze(ray(0,0,1),c,s)==null,"behind");
        }
        long t=1000;
        require(VrPointerPolicy.alpha(t,t,false)==1,"visible");
        require(VrPointerPolicy.interactive(t+3999,t,false),"active before idle");
        require(!VrPointerPolicy.interactive(t+4000,t,false),"no invisible dwell");
        require(Math.abs(VrPointerPolicy.alpha(t+4110,t,false)-.5f)<.0001,"fade midpoint");
        require(VrPointerPolicy.alpha(t+4220,t,false)==0,"hidden");
        require(VrPointerPolicy.alpha(t+9000,t,true)==1&&VrPointerPolicy.interactive(t+9000,t,true),"held");
        require(VrPointerPolicy.alpha(t+9000,t+9000,false)==1,"wake");
        System.out.println("VR screen and pointer: "+checks+" checks passed");
    }
}
