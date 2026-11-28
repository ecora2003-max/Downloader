package com.ecora.downloader;
final class FocusMotionCheck {
    static int checks;
    static void check(boolean ok){if(!ok)throw new AssertionError("check "+checks);checks++;}
    public static void main(String[] args){
        FocusMotion.Frame start=FocusMotion.frame(0,1,0);
        check(start.position==0&&start.scaleX==1);
        FocusMotion.Frame slide=FocusMotion.frame(0,1,.3f);
        check(slide.position>0&&slide.position<1&&slide.scaleX==1);
        FocusMotion.Frame contact=FocusMotion.frame(0,1,.88f);
        check(contact.position==1&&contact.scaleX>=.969f&&contact.scaleX<.99f&&contact.scaleY>1&&contact.contact>0);
        check(Math.abs(contact.contact+contact.scaleX/2-.5f)<.001f);
        FocusMotion.Frame reverse=FocusMotion.frame(1,0,.88f);
        check(reverse.position==0&&reverse.contact<0&&reverse.scaleX==contact.scaleX);
        FocusMotion.Frame rebound=FocusMotion.frame(0,1,.94f);
        check(rebound.scaleX>contact.scaleX&&rebound.scaleX<=1&&rebound.scaleY>=1);
        FocusMotion.Frame end=FocusMotion.frame(0,1,1);
        check(end.position==1&&end.scaleX==1&&end.scaleY==1&&end.contact==0);
        for(int i=0;i<=100;i++){
            FocusMotion.Frame f=FocusMotion.frame(3,0,i/100f);
            check(f.position>=0&&f.position<=3&&f.scaleX>=.969f&&f.scaleX<=1.001f);
        }
        System.out.println("FocusMotion: "+checks+" checks passed");
    }
}
