package com.ecora.downloader;
public final class DownloadProgressCheck {
    private static int checks;
    private static void expect(int expected,int actual){checks++;if(expected!=actual)throw new AssertionError("Expected "+expected+" got "+actual);}
    public static void main(String[] args){
        expect(-1,DownloadProgress.percent(0,-1,false));
        expect(-1,DownloadProgress.percent(50,0,false));
        expect(0,DownloadProgress.percent(0,100,false));
        expect(23,DownloadProgress.percent(23,100,false));
        expect(33,DownloadProgress.percent(1,3,false));
        expect(99,DownloadProgress.percent(100,100,false));
        expect(99,DownloadProgress.percent(120,100,false));
        expect(100,DownloadProgress.percent(100,100,true));
        expect(100,DownloadProgress.percent(0,-1,true));
        expect(0,DownloadProgress.percent(-5,100,false));
        expect(50,DownloadProgress.percent(Long.MAX_VALUE/2,Long.MAX_VALUE,false));
        System.out.println(checks+" download progress checks passed.");
    }
}
