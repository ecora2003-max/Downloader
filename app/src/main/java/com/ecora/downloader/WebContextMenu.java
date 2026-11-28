package com.ecora.downloader;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Original Browser context-menu options. Targets are absolute HTTPS URLs reported by WebView. */
final class WebContextMenu {
    enum Action { OPEN, NEW_TAB, COPY, SHARE, DOWNLOAD }
    static final class Option {
        final String label,url,mime;
        final Action action;
        Option(String label,Action action,String url,String mime) {
            this.label=label;this.action=action;this.url=url;this.mime=mime;
        }
    }
    private WebContextMenu(){}
    static String target(String url) {
        return url!=null&&url.length()<=16384&&MediaClassifier.https(url)?url:null;
    }
    static List<Option> options(String link,String image) {
        link=target(link);image=target(image);
        List<Option> list=new ArrayList<>();
        // When both targets are identical, the image actions are sufficient.
        if(link!=null&&!link.equals(image)){
            list.add(new Option("Öffnen",Action.OPEN,link,null));
            list.add(new Option("In neuem Tab öffnen",Action.NEW_TAB,link,null));
            list.add(new Option("Link kopieren",Action.COPY,link,null));
            list.add(new Option("Link teilen",Action.SHARE,link,null));
            if(directFile(link)&&DownloadPolicy.allowed(link,null))
                list.add(new Option("Datei herunterladen",Action.DOWNLOAD,link,null));
        }
        if(image!=null){
            list.add(new Option("Bild öffnen",Action.OPEN,image,null));
            list.add(new Option("Bild in neuem Tab öffnen",Action.NEW_TAB,image,null));
            if(DownloadPolicy.allowed(image,null))
                list.add(new Option("Bild herunterladen",Action.DOWNLOAD,image,imageMime(image)));
            list.add(new Option("Bildadresse kopieren",Action.COPY,image,null));
            list.add(new Option("Bildadresse teilen",Action.SHARE,image,null));
        }
        return list;
    }
    private static String extension(String url) {
        if(target(url)==null)return "";
        try {
            String p=new URI(url).getPath();
            if(p==null)return "";
            int slash=p.lastIndexOf('/'),dot=p.lastIndexOf('.');
            return dot>slash?p.substring(dot+1).toLowerCase(Locale.ROOT):"";
        }catch(Exception ignored){return "";}
    }
    static String imageMime(String url) {
        switch(extension(url)){
            case "jpg":case "jpeg":return "image/jpeg";
            case "png":return "image/png";
            case "gif":return "image/gif";
            case "webp":return "image/webp";
            case "avif":return "image/avif";
            case "bmp":return "image/bmp";
            case "svg":return "image/svg+xml";
            case "heic":return "image/heic";
            case "heif":return "image/heif";
            case "ico":return "image/x-icon";
            case "tiff":case "tif":return "image/tiff";
            default:return null; // Never invent a MIME type for an extensionless URL.
        }
    }
    static boolean directFile(String url) {
        return imageMime(url)!=null||extension(url).matches("pdf|zip|7z|rar|tar|gz|txt|csv|json|epub|docx?|xlsx?|pptx?|odt|ods|odp|mp[34]|webm|m4[av]|mov|mkv|og[gv]|opus|flac|wav|aac|3gp|apk");
    }
}
