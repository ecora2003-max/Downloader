package com.ecora.downloader;

/** Fit a native dialog into the virtual canvas without changing its proportions. */
final class VrPopupGeometry {
    final float left,top,width,height,scale;
    private VrPopupGeometry(float left,float top,float width,float height,float scale){
        this.left=left;this.top=top;this.width=width;this.height=height;this.scale=scale;
    }
    static VrPopupGeometry fit(int sourceWidth,int sourceHeight,int canvasWidth,int canvasHeight){
        if(sourceWidth<=0||sourceHeight<=0||canvasWidth<=0||canvasHeight<=0)return null;
        float scale=Math.min(canvasWidth*.92f/sourceWidth,canvasHeight*.92f/sourceHeight);
        float width=sourceWidth*scale,height=sourceHeight*scale;
        return new VrPopupGeometry((canvasWidth-width)/2,(canvasHeight-height)/2,width,height,scale);
    }
    boolean contains(float x,float y){return x>=left&&x<left+width&&y>=top&&y<top+height;}
    float sourceX(float x){return(x-left)/scale;}
    float sourceY(float y){return(y-top)/scale;}
}
