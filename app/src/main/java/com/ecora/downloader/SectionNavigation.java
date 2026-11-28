package com.ecora.downloader;

/** Shared linear order for buttons, chrome gestures, and the page-slide direction. */
final class SectionNavigation {
    private static final String[] ORDER={"browser","media","downloads","player"};
    static int index(String section){
        for(int i=0;i<ORDER.length;i++)if(ORDER[i].equals(section))return i;
        return -1;
    }
    static int direction(String from,String to){
        int a=index(from),b=index(to);
        return a<0||b<0?0:Integer.signum(b-a);
    }
    /** A rightward finger movement selects the icon on the right (not the web-tab convention). */
    static String swipe(String current,float dx){
        int i=index(current);
        if(i<0||dx==0)return null;
        int next=i+(dx>0?1:-1);
        return next>=0&&next<ORDER.length?ORDER[next]:null;
    }
    static boolean commit(float dx,float dy,float width,float minimum){
        return width>0&&GesturePolicy.horizontal(dx,dy,Math.min(width*.20f,minimum));
    }
    static float outgoing(int direction,float width,float progress){return -direction*width*clamp(progress);}
    static float incoming(int direction,float width,float progress){return direction*width*(1-clamp(progress));}
    private static float clamp(float p){return Math.max(0,Math.min(1,p));}
}
