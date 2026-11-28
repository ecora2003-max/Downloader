package com.ecora.downloader;

/** UI-only colors. Website-supplied color hints may tint the glass but never security indicators. */
final class LiquidPalette {
    private LiquidPalette() {}
    static int mix(int a,int b,float amount) {
        float f=Math.max(0f,Math.min(1f,amount));
        int result=0;
        for(int i=0;i<32;i+=8)result|=Math.round(((a>>>i)&255)*(1-f)+((b>>>i)&255)*f)<<i;
        return result;
    }
    static int themeHint(String raw,int fallback) {
        if(raw==null||raw.length()>80)return fallback;
        String v=raw.trim();
        try{
            if(v.matches("#[0-9a-fA-F]{6}"))return (int)(0xff000000L|Long.parseLong(v.substring(1),16));
            if(v.matches("#[0-9a-fA-F]{3}")){
                int r=Integer.parseInt(v.substring(1,2),16)*17,g=Integer.parseInt(v.substring(2,3),16)*17,b=Integer.parseInt(v.substring(3,4),16)*17;
                return 0xff000000|(r<<16)|(g<<8)|b;
            }
            if(v.matches("rgb\\(\\s*[0-9]{1,3}\\s*,\\s*[0-9]{1,3}\\s*,\\s*[0-9]{1,3}\\s*\\)")){
                String[] parts=v.substring(4,v.length()-1).split(",");
                int r=Integer.parseInt(parts[0].trim()),g=Integer.parseInt(parts[1].trim()),b=Integer.parseInt(parts[2].trim());
                if(r<=255&&g<=255&&b<=255)return 0xff000000|(r<<16)|(g<<8)|b;
            }
        }catch(RuntimeException ignored){}
        return fallback;
    }
    static int chromeTint(int base,int source) {
        // Limit the site's influence; opaque neutral base preserves readable controls.
        return mix(base,source|0xff000000,0.14f);
    }
    // Stronger tint over opposite-brightness pages keeps controls legible. A matching page
    // gets more visible underlying color. Hints never override light/dark or safety colors.
    static int materialTint(int base,int hint,int background,boolean dark,boolean menu) {
        boolean opposite=isLight(background)==dark;
        int a=menu?(opposite?184:(dark?152:144)):(opposite?224:(dark?200:188));
        return withAlpha(chromeTint(base,hint),a);
    }
    private static double linear(int channel){double c=channel/255.0;return c<=0.04045?c/12.92:Math.pow((c+0.055)/1.055,2.4);}
    static boolean isLight(int rgb){
        double luminance=.2126*linear((rgb>>>16)&255)+.7152*linear((rgb>>>8)&255)+.0722*linear(rgb&255);
        return luminance>.179;
    }
    static int withAlpha(int color,int alpha){return (color&0x00ffffff)|(Math.max(0,Math.min(255,alpha))<<24);}
}
