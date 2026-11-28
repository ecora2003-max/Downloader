package com.ecora.downloader;

final class LocalVideoGeometry {
    private LocalVideoGeometry(){}
    static float[] fit(int viewWidth,int viewHeight,int videoWidth,int videoHeight){
        if(viewWidth<=0||viewHeight<=0||videoWidth<=0||videoHeight<=0)return new float[]{1,1};
        float scale=Math.min(viewWidth/(float)videoWidth,viewHeight/(float)videoHeight);
        return new float[]{videoWidth*scale/viewWidth,videoHeight*scale/viewHeight};
    }
    static boolean mayPlay(boolean prepared,boolean surface,boolean visible,boolean requested){
        return prepared&&surface&&visible&&requested;
    }
}
