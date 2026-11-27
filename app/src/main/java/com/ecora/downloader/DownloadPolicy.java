package com.ecora.downloader;

import java.util.Locale;

final class DownloadPolicy {
    private DownloadPolicy() {}

    static boolean isManifest(String url, String mime) {
        String type = mime == null ? "" : mime.toLowerCase(Locale.ROOT).split(";", 2)[0].trim();
        MediaClassifier.Kind kind = MediaClassifier.networkKind(url);
        return kind == MediaClassifier.Kind.HLS || kind == MediaClassifier.Kind.DASH
            || type.equals("application/vnd.apple.mpegurl") || type.equals("application/x-mpegurl")
            || type.equals("audio/mpegurl") || type.equals("audio/x-mpegurl")
            || type.equals("application/dash+xml") || type.equals("video/vnd.mpegurl");
    }

    static boolean allowed(String url, String mime) {
        return url != null && url.length() <= 16384 && MediaClassifier.https(url) && !isManifest(url, mime);
    }

    static String safeFilename(String candidate) {
        if (candidate == null) return "download";
        // Do not allow path separators, control/format characters, or dot-path names.
        String value = candidate.replaceAll("[\\\\/:*?\"<>|\\p{Cc}\\p{Cf}]", "_").trim();
        while (value.startsWith(".")) value = value.substring(1);
        while (value.endsWith(".")) value = value.substring(0,value.length()-1);
        if (value.isEmpty()) return "download";
        int max = 110;
        if (value.length() > max) {
            int dot = value.lastIndexOf('.');
            String extension = dot > 0 && value.length()-dot <= 12 ? value.substring(dot) : "";
            int end = max - extension.length();
            if (Character.isHighSurrogate(value.charAt(end-1))) end--;
            value = value.substring(0,end) + extension;
        }
        return value;
    }

    // Unique filenames avoid accidental replacement of another download.
    static String uniqueFilename(String name, long id) {
        String value = safeFilename(name);
        int dot = value.lastIndexOf('.');
        if (dot > 0 && value.length()-dot <= 12)
            return value.substring(0,dot) + "-" + id + value.substring(dot);
        return value + "-" + id;
    }
}
