package com.ecora.downloader;

public final class MediaClassifierCheck {
    private static void expect(Object want, Object got) {
        if (want == null ? got != null : !want.equals(got))
            throw new AssertionError("Expected " + want + ", got " + got);
    }
    public static void main(String[] args) {
        expect(MediaClassifier.Kind.VIDEO, MediaClassifier.networkKind("https://example.org/movie.MP4?token=123"));
        expect(MediaClassifier.Kind.VIDEO, MediaClassifier.networkKind("https://example.org/clip.webm#part"));
        expect(MediaClassifier.Kind.HLS, MediaClassifier.networkKind("https://example.org/master.m3u8?x=1"));
        expect(MediaClassifier.Kind.DASH, MediaClassifier.networkKind("https://example.org/manifest.mpd"));
        expect(null, MediaClassifier.networkKind("https://example.org/part.ts"));
        expect(null, MediaClassifier.networkKind("https://example.org/page?name=x.mp4"));
        expect(null, MediaClassifier.networkKind("http://example.org/a.mp4"));
        expect(null, MediaClassifier.networkKind("https://user:pass@example.org/a.mp4"));
        expect(MediaClassifier.Kind.VIDEO, MediaClassifier.domKind("https://example.org/media?id=9","video"));
        expect(MediaClassifier.Kind.EMBED, MediaClassifier.domKind("https://example.org/embed/9","iframe"));
        expect(MediaClassifier.Kind.BLOB, MediaClassifier.domKind("blob:https://example.org/9","video"));
        expect(null, MediaClassifier.domKind("javascript:alert(1)","video"));
        expect(null, MediaClassifier.domKind("https://example.org/page","link"));
        expect(true, MediaClassifier.Kind.VIDEO.playable());
        expect(true, MediaClassifier.Kind.HLS.playable());
        expect(false, MediaClassifier.Kind.DASH.playable());
        expect(true, MediaClassifier.Kind.VIDEO.candidate());
        expect(true, MediaClassifier.Kind.HLS.candidate());
        expect(true, MediaClassifier.Kind.DASH.candidate());
        expect(false, MediaClassifier.Kind.EMBED.candidate());
        expect(false, MediaClassifier.Kind.BLOB.candidate());
        System.out.println("21 media classification checks passed.");
    }
}
