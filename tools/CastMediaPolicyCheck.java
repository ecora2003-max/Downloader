package com.ecora.downloader;

public final class CastMediaPolicyCheck {
    private static void check(String expected,String url,MediaClassifier.Kind kind) {
        String actual=CastMediaPolicy.contentType(url,kind);
        if (!java.util.Objects.equals(expected,actual)) throw new AssertionError(url+": "+actual);
    }
    public static void main(String[] args) {
        check("video/mp4","https://example.test/a.MP4?token=1",MediaClassifier.Kind.VIDEO);
        check("video/mp4","https://example.test/video",MediaClassifier.Kind.VIDEO);
        check("video/webm","https://example.test/a.webm",MediaClassifier.Kind.VIDEO);
        check("application/x-mpegURL","https://example.test/a.m3u8",MediaClassifier.Kind.HLS);
        check("application/dash+xml","https://example.test/a.mpd",MediaClassifier.Kind.DASH);
        check(null,"https://example.test/embed",MediaClassifier.Kind.EMBED);
        check(null,"blob:https://example.test/123",MediaClassifier.Kind.BLOB);
        check(null,"https://user@example.test/a.mp4",MediaClassifier.Kind.VIDEO);
        check(null,"http://example.test/a.mp4",MediaClassifier.Kind.VIDEO);
        System.out.println("Cast media policy checks passed");
    }
}
