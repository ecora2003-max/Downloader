package com.ecora.downloader;

import java.net.URI;
import java.util.Locale;

/** Only send recognized HTTPS media URLs, never browser credentials or document URLs. */
final class CastMediaPolicy {
    static String contentType(String url, MediaClassifier.Kind kind) {
        if (kind == null || !kind.candidate() || !MediaClassifier.https(url)) return null;
        if (kind == MediaClassifier.Kind.HLS) return "application/x-mpegURL";
        if (kind == MediaClassifier.Kind.DASH) return "application/dash+xml";
        String path = URI.create(url).getPath().toLowerCase(Locale.ROOT);
        if (path.endsWith(".webm")) return "video/webm";
        if (path.endsWith(".mov")) return "video/quicktime";
        if (path.endsWith(".ogv")) return "video/ogg";
        if (path.endsWith(".3gp")) return "video/3gpp";
        if (path.endsWith(".mkv")) return "video/x-matroska";
        // Includes MP4, M4V and extensionless HTML video sources.
        return "video/mp4";
    }
}
