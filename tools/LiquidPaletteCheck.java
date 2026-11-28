package com.ecora.downloader;

final class LiquidPaletteCheck {
    static int count;
    static void check(boolean value,String label){if(!value)throw new AssertionError(label);count++;}
    public static void main(String[] args){
        int base=0xfff0f7ff;
        check(LiquidPalette.themeHint("#abc",base)==0xffaabbcc,"short hex");
        check(LiquidPalette.themeHint("#123456",base)==0xff123456,"hex");
        check(LiquidPalette.themeHint("rgb(1, 128, 255)",base)==0xff0180ff,"rgb");
        for(String invalid:new String[]{null,"","rgb(256, 0, 0)","rgba(12, 15, 20, 0.5)","javascript:alert(1)","#12345678","red","rgb(-1,0,0)","rgb(1,2,3) ;",new String(new char[81])}){
            check(LiquidPalette.themeHint(invalid,base)==base,"invalid CSS hint");
        }
        check(LiquidPalette.chromeTint(base,base)==base,"neutral");
        check(LiquidPalette.chromeTint(base,0xff000000)==0xffced4db,"dark source bounded on light UI");
        check(LiquidPalette.chromeTint(0xff20354b,0xffffffff)==0xff3f5164,"light source bounded on dark UI");
        check(LiquidPalette.withAlpha(0xff123456,239)==0xef123456,"alpha");
        check(LiquidPalette.mix(base,0xff000000,-1f)==base,"clamp below");
        check(LiquidPalette.mix(base,0xff000000,2f)==0xff000000,"clamp above");
        check(!LiquidPalette.isLight(0xff202124),"Google dark page: light system icons");
        check(LiquidPalette.isLight(0xffc4dbf3),"ice glass: dark system icons");
        check(!LiquidPalette.isLight(0xff000000),"black system background");
        check(LiquidPalette.isLight(0xffffffff),"white system background");
        int night=0xff242427,day=0xffe9e9ec;
        check((LiquidPalette.materialTint(night,night,0xff202124,true,false)>>>24)==200,"translucent on dark page");
        check((LiquidPalette.materialTint(night,night,0xffffffff,true,false)>>>24)==224,"dark controls legible on light page");
        check((LiquidPalette.materialTint(day,day,0xffffffff,false,false)>>>24)==188,"translucent on light page");
        check((LiquidPalette.materialTint(day,day,0xff000000,false,false)>>>24)==224,"light controls legible on dark page");
        check((LiquidPalette.materialTint(night,night,0xff202124,true,true)>>>24)==152,"menu is more translucent than main bar");
        check((LiquidPalette.materialTint(day,day,0xff000000,false,true)>>>24)==184,"opposite page menu tint stays readable but lighter");
        for(boolean dark:new boolean[]{false,true})for(int bg:new int[]{0xff000000,0xffffffff}){
            int palette=dark?night:day;
            check((LiquidPalette.materialTint(palette,palette,bg,dark,true)>>>24)<
                (LiquidPalette.materialTint(palette,palette,bg,dark,false)>>>24),"menu hierarchy independent of page brightness");
        }
        check(!LiquidPalette.isLight(LiquidPalette.materialTint(night,0xffffffff,0xffffffff,true,false)),"website cannot override theme");
        check(LiquidPalette.isLight(LiquidPalette.materialTint(day,0xff000000,0xff000000,false,false)),"dark hint cannot override day theme");
        System.out.println("LiquidPalette: "+count+" checks passed");
    }
}
