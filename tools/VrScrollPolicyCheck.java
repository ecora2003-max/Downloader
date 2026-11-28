package com.ecora.downloader;
final class VrScrollPolicyCheck {
    private static int count;
    private static void check(boolean valid,String label){if(!valid)throw new AssertionError(label);count++;}
    public static void main(String[] args){
        check(VrScrollPolicy.step(1,800)==496,"down");check(VrScrollPolicy.step(-1,800)==-496,"up");
        check(VrScrollPolicy.step(0,800)==0,"no scrolling");check(VrScrollPolicy.step(1,0)==0,"unlaid view");
        check(VrScrollPolicy.step(2,1)==1,"at least one pixel");
        check(VrScrollPolicy.anchor(7,0,new long[]{9,7,6})==1,"same ID after reorder");
        check(VrScrollPolicy.anchor(7,2,new long[]{9,6})==1,"missing item clamp");
        check(VrScrollPolicy.anchor(7,-1,new long[]{9,6})==0,"negative fallback");
        check(VrScrollPolicy.anchor(7,0,new long[]{})==-1,"empty list");
        System.out.println("VrScrollPolicy: "+count+" checks passed");
    }
}
