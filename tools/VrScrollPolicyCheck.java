package com.ecora.downloader;
final class VrScrollPolicyCheck {
    private static int count;
    private static void check(boolean valid,String label){if(!valid)throw new AssertionError(label);count++;}
    public static void main(String[] args){
        if(args.length==1){System.out.print(VrScrollPolicy.webFallback(Integer.parseInt(args[0])));return;}
        check(VrScrollPolicy.step(1,800)==160,"down");check(VrScrollPolicy.step(-1,800)==-160,"up");
        check(VrScrollPolicy.step(1,1500)==300,"larger VR viewport");
        check(VrScrollPolicy.step(-1,500)==-100,"small dialog viewport");
        check(VrScrollPolicy.step(5,800)==160,"direction normalized");
        check(VrScrollPolicy.step(0,800)==0,"no scrolling");check(VrScrollPolicy.step(1,0)==0,"unlaid view");
        check(VrScrollPolicy.step(2,1)==1,"at least one pixel");
        check(VrScrollPolicy.anchor(7,0,new long[]{9,7,6})==1,"same ID after reorder");
        check(VrScrollPolicy.anchor(7,2,new long[]{9,6})==1,"missing item clamp");
        check(VrScrollPolicy.anchor(7,-1,new long[]{9,6})==0,"negative fallback");
        check(VrScrollPolicy.anchor(7,0,new long[]{})==-1,"empty list");
        check(VrScrollPolicy.webFallback(4).endsWith("(1)"),"positive scroll direction");
        check(VrScrollPolicy.webFallback(-4).endsWith("(-1)"),"negative scroll direction");
        check(VrScrollPolicy.webFallback(0).endsWith("(0)"),"zero scroll direction");
        System.out.println("VrScrollPolicy: "+count+" checks passed");
    }
}
