package com.ecora.downloader;
final class VrOpticsCheck {
    private static int count;
    private static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);count++;}
    private static void near(double actual,double expected,double tolerance,String label){check(Math.abs(actual-expected)<tolerance,label+": "+actual+" != "+expected);}
    public static void main(String[] args){
        VrManualProfile personal=VrManualProfile.personal();
        VrOptics o=personal.optics;VrMath.Config c=personal.apply(VrMath.Config.defaults());
        check(o.calibrated&&o.enabled,"manual correction on");
        near(c.ipd,.062,.000001,"lens spacing");near(o.distance,.055,.000001,"screen distance");
        near(o.tray,.035,.000001,"vertical distance");near(c.fov,105,.000001,"manual FOV");
        check(o.alignment==VrOptics.CENTER,"center alignment");
        near(o.coefficient(0),.404,.000001,"K1");near(o.coefficient(1),.335,.000001,"K2");near(o.coefficient(2),0,.000001,"K3");
        near(c.width/c.height(),VrMath.ASPECT,.000001,"flat screen aspect");
        VrMath.Config previous=new VrMath.Config(3.4f,3.2f,.1f,-.2f,.064f,.2f,78,true);
        VrMath.Config next=personal.apply(previous);
        near(next.width,previous.width,.000001,"canvas width preserved");
        near(next.distance,previous.distance,.000001,"canvas distance preserved");
        near(next.x,previous.x,.000001,"canvas offset preserved");check(next.dwell,"dwell preserved");near(next.warp,0,.000001,"no duplicate legacy warp");
        VrOptics.Eye left=o.eye(c,0,.155f,.071f),right=o.eye(c,1,.155f,.071f);
        near(left.centerX,-right.centerX,.000001,"mirror lenses");near(left.centerY,0,.000001,"center Y");
        near(left.tanX,.155/4/.055,.000001,"physical screen tangent X");near(left.tanY,.071/2/.055,.000001,"physical screen tangent Y");
        near(left.left/left.top,left.tanX/left.tanY,.000001,"projection preserves aspect");
        near(left.top,Math.tan(Math.toRadians(52.5)),.000001,"105° full vertical angle");
        for(double r:new double[]{.01,.05,.2,.5,.75,1,1.5,2}){
            double expected=r*(1+.404*r*r+.335*Math.pow(r,4));
            near(o.radial(r),expected,2e-6,"radial polynomial");
            near(o.inverseRadius(o.radial(r),left.limit),r,1e-6,"inverse round trip");
        }
        VrOptics withK3=o.set("k3",250);
        check(withK3.radial(.9)>o.radial(.9),"K3 influences geometry");
        check(o.set("k1",0).radial(.7)<o.radial(.7),"K1 influences geometry");
        check(o.set("k2",0).radial(.7)<o.radial(.7),"K2 influences geometry");
        check(o.set("screenToLens",60).eye(c,0,.155f,.071f).tanY<left.tanY,"distance affects optics");
        near(o.set("verticalDistance",60).eye(c,0,.155f,.071f).centerY,0,1e-6,"center ignores tray");
        check(o.set("verticalDistance",45).set("alignment",VrOptics.BOTTOM).eye(c,0,.155f,.071f).centerY>0,"bottom tray moves up");
        check(o.set("verticalDistance",45).set("alignment",VrOptics.TOP).eye(c,0,.155f,.071f).centerY<0,"top tray moves down");
        check(!o.enabled(false).enabled,"disable correction");
        near(o.adjust("k1",-1).coefficient(0),.399,.000001,"precise live step");
        near(o.adjust("screenToLens",1).distance,.056,.000001,"distance step");
        near(o.adjust("alignment",1).alignment,VrOptics.TOP,.000001,"alignment step");
        VrOptics.Eye zoom=o.eye(c.adjust("fov",1),0,.155f,.071f);
        check(zoom.top>left.top,"FOV adjustable");
        near(zoom.opticY,left.opticY,1e-6,"zoom doesn't change physical lens");
        VrOptics bad=o.set("k1",-2000).set("k2",-2000).set("k3",-2000);
        double limit=bad.monotonicLimit(3);
        check(limit>0&&limit<1,"negative coefficients bounded");
        double prev=0;
        for(int i=1;i<=40;i++){double result=bad.inverseRadius(i*.1,limit);check(Double.isFinite(result)&&result>prev,"inverse monotonic even outside visible range");prev=result;}
        VrProfile qr=VrProfile.parse(VrProfile.V2);VrOptics q=VrOptics.fromCardboard(qr);
        near(q.distance,qr.distance,1e-6,"QR optics preserved");
        near(q.coefficient(0),qr.coefficients[0],1e-6,"QR coefficients preserved");
        check(q.angles.length==4&&q.calibrated,"QR retains asymmetric projection");
        check(!VrOptics.defaults().calibrated,"legacy manual defaults retained");
        try{new VrManualProfile("bad",62,0,35,1,105,404,335,0);throw new AssertionError("invalid distance");}catch(IllegalArgumentException expected){count++;}
        System.out.println("VrOptics: "+count+" checks passed");
    }
}
