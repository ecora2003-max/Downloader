package com.ecora.downloader;

final class VrMathCheck {
    private static int checks;
    private static void check(boolean value,String label){if(!value)throw new AssertionError(label);checks++;}
    private static void near(float a,float b,String label){check(Math.abs(a-b)<.0002f,label+": "+a+" != "+b);}
    private static float[] yaw(float degrees){
        float a=(float)Math.toRadians(degrees),c=(float)Math.cos(a),s=(float)Math.sin(a);
        return new float[]{c,0,s,0,1,0,-s,0,c};
    }
    private static float[] pitch(float degrees){
        float a=(float)Math.toRadians(degrees),c=(float)Math.cos(a),s=(float)Math.sin(a);
        return new float[]{1,0,0,0,c,-s,0,s,c};
    }
    public static void main(String[] args){
        VrMath.Config c=VrMath.Config.defaults();
        VrMath.Hit center=VrMath.gaze(VrMath.IDENTITY,c);
        near(center.u,.5f,"center u");near(center.v,.5f,"center v");
        near(c.width/c.height(),1440f/900f,"panel aspect preserved");
        float[] ref=yaw(23),relative=VrMath.relative(ref,ref);
        for(int i=0;i<9;i++)near(relative[i],VrMath.IDENTITY[i],"recenter "+i);
        float[] turn=VrMath.relative(yaw(10),yaw(20));
        float[] expected=yaw(10);for(int i=0;i<9;i++)near(turn[i],expected[i],"relative turn "+i);
        VrMath.Hit left=VrMath.gaze(yaw(10),c),right=VrMath.gaze(yaw(-10),c);
        check(left.u<.5f&&right.u>.5f,"opposite gaze direction");
        near(left.u+right.u,1f,"left and right symmetric");
        check(VrMath.gaze(pitch(10),c).v<.5f,"look above");
        check(VrMath.gaze(pitch(-10),c).v>.5f,"look below");
        check(VrMath.gaze(yaw(85),c)==null,"outside plane");
        check(VrMath.gaze(yaw(180),c)==null,"behind viewer");
        check(VrMath.gaze(pitch(90),c)==null,"parallel ray");
        VrMath.Config shift=new VrMath.Config(c.width,c.distance,.5f,.3f,c.ipd,c.warp,c.fov,false);
        VrMath.Hit moved=VrMath.gaze(VrMath.IDENTITY,shift);
        near(moved.u,.5f-.5f/c.width,"horizontal correction");
        near(moved.v,.5f+.3f/c.height(),"vertical correction");
        float[] lv=new float[16],rv=new float[16];
        VrMath.view(VrMath.IDENTITY,-c.ipd/2,lv);VrMath.view(VrMath.IDENTITY,c.ipd/2,rv);
        near(lv[12]-rv[12],c.ipd,"correct stereo separation");
        near(lv[15],1,"homogeneous matrix");
        VrMath.view(yaw(30),0,lv);
        near(lv[2],yaw(30)[2],"inverse row/column conversion");
        VrMath.Config limits=new VrMath.Config(Float.NaN,Float.POSITIVE_INFINITY,20,-20,.4f,1,200,true);
        near(limits.width,c.width,"NaN fallback");near(limits.distance,c.distance,"infinite fallback");
        near(limits.x,1.2f,"positive offset limit");near(limits.y,-1.2f,"negative offset limit");
        near(limits.ipd,.078f,"IPD upper limit");near(limits.warp,.22f,"warp limit");near(limits.fov,120f,"FOV limit");
        near(c.adjust("size",1).width,c.width+.15f,"resizing");
        near(c.adjust("distance",-1).distance,c.distance-.2f,"distance");
        check(!c.dwell&&c.adjust("dwell",1).dwell,"optional gaze selection default off");
        check(VrMath.near(center,new VrMath.Hit(.51f,.51f),.025f),"dwell jitter");
        check(!VrMath.near(center,new VrMath.Hit(.55f,.5f),.025f),"dwell move");
        check(!VrMath.near(center,null,.025f),"dwell outside");
        float[] bad=VrMath.IDENTITY.clone();bad[8]=Float.NaN;check(VrMath.gaze(bad,c)==null,"invalid pose");
        System.out.println("VrMath: "+checks+" checks passed");
    }
}
