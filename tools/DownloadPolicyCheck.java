package com.ecora.downloader;
public final class DownloadPolicyCheck {
    private static int count;
    private static void expect(boolean result){count++;if(!result)throw new AssertionError("Check "+count);}
    public static void main(String[] args){
        expect(DownloadPolicy.allowed("https://example.org/file.pdf", "application/pdf"));
        expect(DownloadPolicy.allowed("https://example.org/movie.mp4", "video/mp4"));
        expect(!DownloadPolicy.allowed("https://example.org/master.m3u8",null));
        expect(!DownloadPolicy.allowed("https://example.org/manifest.mpd",null));
        expect(!DownloadPolicy.allowed("https://example.org/media","application/vnd.apple.mpegurl; charset=utf-8"));
        expect(!DownloadPolicy.allowed("https://example.org/media","application/dash+xml"));
        expect(!DownloadPolicy.allowed("blob:https://example.org/x",null));
        expect(!DownloadPolicy.allowed("file:///secret",null));
        expect(!DownloadPolicy.allowed("http://example.org/file",null));
        expect(!DownloadPolicy.allowed("https://user:pass@example.org/file",null));
        expect(!DownloadPolicy.allowed(null,null));
        expect(!DownloadPolicy.allowed("https://example.org/" + new String(new char[17000]).replace('\0','x'),null));
        expect(DownloadPolicy.safeFilename(null).equals("download"));
        expect(DownloadPolicy.safeFilename("..").equals("download"));
        expect(!DownloadPolicy.safeFilename("../a\\b\u0000.mp4").contains("/"));
        expect(!DownloadPolicy.safeFilename("../a\\b\u0000.mp4").contains("\\"));
        expect(!DownloadPolicy.safeFilename("a\u0000.mp4").contains("\u0000"));
        expect(!DownloadPolicy.safeFilename("a\u202Etxt.exe").contains("\u202E"));
        expect(DownloadPolicy.uniqueFilename("sample.mp4",123).equals("sample-123.mp4"));
        String longName = new String(new char[150]).replace('\0','a')+".mp4";
        expect(DownloadPolicy.safeFilename(longName).length()<=110);
        expect(DownloadPolicy.safeFilename(longName).endsWith(".mp4"));
        System.out.println(count+" download policy checks passed.");
    }
}
