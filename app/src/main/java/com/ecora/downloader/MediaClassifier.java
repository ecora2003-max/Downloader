package com.ecora.downloader;

import java.net.URI;
import java.util.Locale;

final class MediaClassifier {
    enum Kind {
        VIDEO("VIDEO"), HLS("HLS"), DASH("DASH"), EMBED("EINBETTUNG"), BLOB("NUR IM BROWSER");
        final String label;
        Kind(String label) { this.label = label; }
        boolean playable() { return this == VIDEO || this == HLS; }
        boolean candidate() { return this == VIDEO || this == HLS || this == DASH; }
    }
    static boolean https(String raw) {
        try {
            URI u = new URI(raw);
            return "https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null && u.getUserInfo() == null;
        } catch (Exception ignored) { return false; }
    }
    static Kind networkKind(String raw) {
        if (!https(raw)) return null;
        try {
            String path = new URI(raw).getPath().toLowerCase(Locale.ROOT);
            if (path.endsWith(".m3u8")) return Kind.HLS;
            if (path.endsWith(".mpd")) return Kind.DASH;
            if (path.matches(".*\\.(mp4|webm|mov|m4v|ogv|3gp|mkv)$")) return Kind.VIDEO;
        } catch (Exception ignored) {}
        return null;
    }
    static Kind domKind(String raw, String tag) {
        if ("video".equals(tag) && raw.startsWith("blob:")) return Kind.BLOB;
        if (!https(raw)) return null;
        if ("iframe".equals(tag)) return Kind.EMBED;
        Kind kind = networkKind(raw);
        return kind != null ? kind : "video".equals(tag) ? Kind.VIDEO : null;
    }
}
