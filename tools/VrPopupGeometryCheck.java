package com.ecora.downloader;
final class VrPopupGeometryCheck {
    private static int count;
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);count++;}
    static void near(float a,float b,String label){check(Math.abs(a-b)<.002f,label);}
    public static void main(String[] args){
        for(int[] pair:new int[][]{{880,640,1440,800},{2440,1080,1440,780},{420,850,1440,900},{1,1,1440,900},{900,900,400,250}}){
            VrPopupGeometry g=VrPopupGeometry.fit(pair[0],pair[1],pair[2],pair[3]);
            check(g!=null,"valid layout");check(g.width<=pair[2]&&g.height<=pair[3],"fit canvas");
            near(g.width/g.height,pair[0]/(float)pair[1],"aspect");
            near(g.left+g.width/2,pair[2]/2f,"centred x");near(g.top+g.height/2,pair[3]/2f,"centred y");
            near(g.sourceX(g.left+g.width*.32f),pair[0]*.32f,"hit x");
            near(g.sourceY(g.top+g.height*.66f),pair[1]*.66f,"hit y");
            check(g.contains(g.left+g.width/2,g.top+g.height/2),"inside");
            check(!g.contains(g.left-1,g.top+g.height/2),"outside");
        }
        check(VrPopupGeometry.fit(0,640,1440,800)==null,"invalid source");
        check(VrPopupGeometry.fit(880,640,1440,0)==null,"invalid canvas");
        System.out.println("VrPopupGeometry: "+count+" checks passed");
    }
}
