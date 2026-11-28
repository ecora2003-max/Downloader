package com.ecora.downloader;
import java.util.List;

final class WebContextMenuCheck {
    private static int count;
    private static void check(boolean result){if(!result)throw new AssertionError("Check "+(count+1));count++;}
    private static WebContextMenu.Option find(List<WebContextMenu.Option> options,String label){
        for(WebContextMenu.Option option:options)if(option.label.equals(label))return option;
        return null;
    }
    public static void main(String[] args){
        String link="https://example.org/page",image="https://cdn.example.org/picture.PNG?size=2";
        List<WebContextMenu.Option> plain=WebContextMenu.options(link,null);
        check(plain.size()==4);
        check(find(plain,"Öffnen").action==WebContextMenu.Action.OPEN);
        check(find(plain,"In neuem Tab öffnen").url.equals(link));
        check(find(plain,"Link kopieren").action==WebContextMenu.Action.COPY);
        check(find(plain,"Link teilen").action==WebContextMenu.Action.SHARE);
        check(find(plain,"Datei herunterladen")==null);
        List<WebContextMenu.Option> photo=WebContextMenu.options(null,image);
        check(photo.size()==5);
        check(find(photo,"Bild öffnen").url.equals(image));
        check(find(photo,"Bild in neuem Tab öffnen").action==WebContextMenu.Action.NEW_TAB);
        check(find(photo,"Bild herunterladen").action==WebContextMenu.Action.DOWNLOAD);
        check(find(photo,"Bild herunterladen").mime.equals("image/png"));
        check(find(photo,"Bildadresse kopieren").url.equals(image));
        check(find(photo,"Bildadresse teilen").action==WebContextMenu.Action.SHARE);
        List<WebContextMenu.Option> both=WebContextMenu.options(link,image);
        check(both.size()==9);
        check(find(both,"Öffnen").url.equals(link));
        check(find(both,"Bild herunterladen").url.equals(image));
        check(find(both,"Bild in neuem Tab öffnen").url.equals(image));
        check(WebContextMenu.options(image,image).size()==5);
        check(WebContextMenu.options("https://example.org/a.pdf",null).size()==5);
        check(find(WebContextMenu.options("https://example.org/a.mp4",null),"Datei herunterladen")!=null);
        check(find(WebContextMenu.options("https://example.org/master.m3u8",null),"Datei herunterladen")==null);
        check(find(WebContextMenu.options("https://example.org/master.mpd",null),"Datei herunterladen")==null);
        check(find(WebContextMenu.options(null,"https://example.org/master.m3u8"),"Bild herunterladen")==null);
        check(find(WebContextMenu.options(null,"https://example.org/image?id=42"),"Bild herunterladen").mime==null);
        check(WebContextMenu.imageMime("https://example.org/pic.JPEG").equals("image/jpeg"));
        check(WebContextMenu.imageMime("https://example.org/x.avif?file=foo").equals("image/avif"));
        check(WebContextMenu.options("javascript:alert(1)",null).isEmpty());
        check(WebContextMenu.options("file:///etc/passwd",null).isEmpty());
        check(WebContextMenu.options("http://example.org/x",null).isEmpty());
        check(WebContextMenu.options("https://user:pass@example.org/x",null).isEmpty());
        check(WebContextMenu.options(null,"data:image/png;base64,AA").isEmpty());
        check(WebContextMenu.options(null,"blob:https://example.org/id").isEmpty());
        check(WebContextMenu.options("intent://something",null).isEmpty());
        check(WebContextMenu.options("/relative",null).isEmpty());
        check(WebContextMenu.options(null,null).isEmpty());
        check(WebContextMenu.options("https://example.org/"+new String(new char[17000]).replace((char)0,'x'),null).isEmpty());
        check(WebContextMenu.options("javascript:x",image).size()==5);
        check(WebContextMenu.options(link,"data:image/png;base64,AA").size()==4);
        check(!WebContextMenu.directFile("https://example.org/path.pdf/subpage"));
        check(WebContextMenu.directFile("https://example.org/file.zip?download=yes"));
        System.out.println(count+" web context menu checks passed.");
    }
}
