package com.ecora.downloader;

final class DownloadProgress {
    private DownloadProgress(){}
    /** -1 means total size is unavailable. Never reports 100 before completion. */
    static int percent(long downloaded,long total,boolean completed) {
        if(completed)return 100;
        if(total<=0)return -1;
        return (int)Math.max(0,Math.min(99,Math.floor(100.0*Math.max(0,downloaded)/total)));
    }
}
