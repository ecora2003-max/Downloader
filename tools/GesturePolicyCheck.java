package com.ecora.downloader;
final class GesturePolicyCheck {
    private static int count;
    private static void check(boolean a){if(!a)throw new AssertionError("check "+(count+1));count++;}
    public static void main(String[] args){
        check(GesturePolicy.horizontal(40,6,18));
        check(GesturePolicy.horizontal(-40,6,18));
        check(!GesturePolicy.horizontal(5,0,18));
        check(!GesturePolicy.horizontal(40,35,18));
        check(!GesturePolicy.horizontal(2,70,18));
        check(GesturePolicy.refresh(2,40,18,true));
        check(!GesturePolicy.refresh(2,-40,18,true));
        check(!GesturePolicy.refresh(2,40,18,false));
        check(!GesturePolicy.refresh(40,40,18,true));
        check(!GesturePolicy.refresh(0,3,18,true));
        check(GesturePolicy.commitSwipe(101,390,90));
        check(GesturePolicy.commitSwipe(-95,390,90));
        check(!GesturePolicy.commitSwipe(40,390,90));
        check(GesturePolicy.commitSwipe(60,200,90));
        check(GesturePolicy.adjacent(1,3,50)==0);
        check(GesturePolicy.adjacent(1,3,-50)==2);
        check(GesturePolicy.adjacent(0,3,50)==-1);
        check(GesturePolicy.adjacent(2,3,-50)==-1);
        check(GesturePolicy.adjacent(0,1,-50)==-1);
        check(GesturePolicy.adjacent(0,3,0)==-1);
        System.out.println(count+" gesture policy checks passed.");
    }
}
