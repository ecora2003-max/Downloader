package com.ecora.downloader;

import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;

/** Only after explicit user approval: HTTPS redirects, no website rendering or response body. */
final class VrProfileLink {
    static URI candidate(String input){
        URI uri=VrProfile.url(input);
        if(uri==null||uri.getHost()==null||uri.getUserInfo()!=null||uri.getPort()!=-1&&uri.getPort()!=443&&uri.getPort()!=80)return null;
        String host=uri.getHost().toLowerCase(Locale.ROOT);
        if(!host.matches("(?=.{1,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}")||host.endsWith(".local")||host.endsWith(".localhost")||host.endsWith(".internal")||host.endsWith(".lan")||host.endsWith(".home")||host.endsWith(".test")||host.endsWith(".invalid")||host.endsWith(".onion"))return null;
        try{
            String path=uri.getRawPath();return new URI("https://"+host+(path==null||path.isEmpty()?"/":path)+(uri.getRawQuery()==null?"":"?"+uri.getRawQuery()));
        }catch(Exception e){return null;}
    }
    static boolean publicAddress(InetAddress address){
        if(address.isAnyLocalAddress()||address.isLoopbackAddress()||address.isLinkLocalAddress()||address.isSiteLocalAddress()||address.isMulticastAddress())return false;
        byte[] bytes=address.getAddress();
        if(bytes.length==4){int a=bytes[0]&255,b=bytes[1]&255;
            return a!=0&&a!=127&&a<224&&!(a==100&&b>=64&&b<=127)&&!(a==192&&b==0)&&!(a==198&&(b==18||b==19));
        }
        if(bytes.length==16){int a=bytes[0]&255,b=bytes[1]&255;return (a&0xe0)==0x20&&!(a==0x20&&b==1&&bytes[2]==0x0d&&(bytes[3]&255)==0xb8);}
        return false;
    }
    static String resolve(String input){
        URI next=candidate(input);
        if(next==null)return null;
        for(int i=0;i<5;i++){
            HttpsURLConnection conn=null;
            try{
                for(InetAddress ip:InetAddress.getAllByName(next.getHost()))if(!publicAddress(ip))return null;
                conn=(HttpsURLConnection)new URL(next.toString()).openConnection();
                conn.setInstanceFollowRedirects(false);conn.setConnectTimeout(4000);conn.setReadTimeout(4000);
                conn.setUseCaches(false);conn.setRequestProperty("User-Agent","Browsa VR profile");
                conn.setRequestProperty("Cookie","");conn.setRequestProperty("Authorization","");
                int status=conn.getResponseCode();if(status<300||status>=400)return null;
                String location=conn.getHeaderField("Location");if(location==null||location.length()>8192)return null;
                URI target=next.resolve(location);
                // Direct profile data is safe to parse even if an old Google URL says http.
                try{VrProfile.parse(target.toString());return target.toString();}catch(IllegalArgumentException ignored){}
                next=candidate(target.toString());if(next==null)return null;
            }catch(Exception e){return null;}finally{if(conn!=null)conn.disconnect();}
        }
        return null;
    }
}
