package com.ecora.downloader;
final class SectionNavigationCheck {
    private static int checks;
    static void check(boolean pass){if(!pass)throw new AssertionError("check "+(checks+1));checks++;}
    public static void main(String[] args){
        check("media".equals(SectionNavigation.swipe("browser",90)));
        check("downloads".equals(SectionNavigation.swipe("media",90)));
        check("player".equals(SectionNavigation.swipe("downloads",90)));
        check("downloads".equals(SectionNavigation.swipe("player",-90)));
        check("media".equals(SectionNavigation.swipe("downloads",-90)));
        check("browser".equals(SectionNavigation.swipe("media",-90)));
        check(SectionNavigation.swipe("browser",-90)==null);
        check(SectionNavigation.swipe("player",90)==null);
        check(SectionNavigation.swipe("media",0)==null);
        check(SectionNavigation.direction("browser","downloads")==1);
        check(SectionNavigation.direction("player","media")==-1);
        check(SectionNavigation.direction("media","media")==0);
        check(!SectionNavigation.commit(30,0,400,70));
        check(!SectionNavigation.commit(90,80,400,70));
        check(SectionNavigation.commit(90,10,400,70));
        check(SectionNavigation.commit(-90,10,400,70));
        check(SectionNavigation.commit(40,1,180,70));
        for(int direction:new int[]{-1,1}){
            check(SectionNavigation.incoming(direction,412,0)==direction*412);
            check(SectionNavigation.outgoing(direction,412,0)==0);
            check(SectionNavigation.incoming(direction,412,1)==0);
            check(SectionNavigation.outgoing(direction,412,1)==-direction*412);
            for(int i=0;i<=100;i++){
                float p=i/100f;
                check(Math.abs(SectionNavigation.incoming(direction,412,p)-SectionNavigation.outgoing(direction,412,p)-direction*412)<.001f);
            }
        }
        System.out.println("SectionNavigation: "+checks+" checks passed");
    }
}
