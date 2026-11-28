package com.ecora.downloader;

import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Cardboard DeviceParams wire format. No QR link is opened as a web page. */
final class VrProfile {
    final String name, payload;
    final float distance, ipd, tray;
    final float[] angles, coefficients;
    final int alignment, button;
    private VrProfile(String name,String payload,float distance,float ipd,float tray,float[] angles,float[] coefficients,int alignment,int button){
        this.name=name;this.payload=payload;this.distance=distance;this.ipd=ipd;this.tray=tray;
        this.angles=angles;this.coefficients=coefficients;this.alignment=alignment;this.button=button;
    }
    float verticalFov(){return angles[2]+angles[3];}
    static String shortLink(String input){
        if(input==null||input.length()>4000)return null;
        try{
            URI u=new URI(input.trim().startsWith("goo.gl/")?"https://"+input.trim():input.trim());
            if(("https".equalsIgnoreCase(u.getScheme())||"http".equalsIgnoreCase(u.getScheme()))&&"goo.gl".equalsIgnoreCase(u.getHost())&&u.getUserInfo()==null&&u.getPort()==-1&&u.getRawQuery()==null&&u.getRawFragment()==null&&u.getPath().matches("/[A-Za-z0-9]{3,24}"))
                return "https://goo.gl"+u.getPath();
        }catch(Exception ignored){}
        return null;
    }
    static VrProfile parse(String input){
        if(input==null||input.length()>8192)throw new IllegalArgumentException("Ungültiger Brillencode");
        String payload=input.trim();
        if(payload.contains("://")){
            try{
                URI u=new URI(payload);String host=u.getHost(),scheme=u.getScheme();
                if(!("http".equalsIgnoreCase(scheme)||"https".equalsIgnoreCase(scheme))||u.getUserInfo()!=null||u.getPort()!=-1||host==null||
                    !(host.equalsIgnoreCase("google.com")||host.equalsIgnoreCase("www.google.com")||host.equalsIgnoreCase("vr.google.com"))||
                    !"/cardboard/cfg".equals(u.getPath()))throw new IllegalArgumentException();
                String query=u.getRawQuery();payload=null;
                if(query!=null)for(String part:query.split("&"))if(part.startsWith("p=")){if(payload!=null)throw new IllegalArgumentException();payload=part.substring(2);}
            }catch(Exception ex){throw new IllegalArgumentException("Kein Cardboard-Profil");}
        }
        if(payload==null||!payload.matches("[A-Za-z0-9_-]{8,5464}={0,2}"))throw new IllegalArgumentException("Kein Cardboard-Profil");
        try{
            byte[] data=Base64.getUrlDecoder().decode(payload);
            if(data.length>4096)throw new IllegalArgumentException();
            ByteBuffer b=ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
            String vendor="",model="";float distance=0,ipd=0,tray=.035f;int alignment=0,button=1;
            List<Float> angles=new ArrayList<>(),coefficients=new ArrayList<>();
            while(b.hasRemaining()){
                long tag=varint(b);int field=(int)(tag>>>3),wire=(int)(tag&7);if(field<=0||tag>Integer.MAX_VALUE)throw new IllegalArgumentException();
                if((field==1||field==2)&&wire==2){
                    byte[] raw=bytes(b,256);String s=new String(raw,StandardCharsets.UTF_8).replaceAll("[\\p{Cntrl}\\p{Cf}]","").trim();
                    if(field==1)vendor=s;else model=s;
                }else if((field==3||field==4||field==6)&&wire==5){
                    float f=b.getFloat();if(field==3)distance=f;else if(field==4)ipd=f;else tray=f;
                }else if((field==5||field==7)&&(wire==2||wire==5)){
                    List<Float> out=field==5?angles:coefficients;
                    if(wire==5)out.add(b.getFloat());else{
                        byte[] raw=bytes(b,32);if(raw.length%4!=0)throw new IllegalArgumentException();
                        ByteBuffer part=ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);while(part.hasRemaining())out.add(part.getFloat());
                    }
                    if(out.size()>8)throw new IllegalArgumentException();
                }else if((field==11||field==12)&&wire==0){long n=varint(b);if(n>3)throw new IllegalArgumentException();if(field==11)alignment=(int)n;else button=(int)n;}
                else skip(b,wire);
            }
            if(!in(distance,.015f,.10f)||!in(ipd,.050f,.078f)||!in(tray,.005f,.10f)||angles.size()!=4||coefficients.isEmpty()||alignment>2)throw new IllegalArgumentException();
            for(float a:angles)if(!in(a,10,75))throw new IllegalArgumentException();
            for(float k:coefficients)if(!in(k,-2,3))throw new IllegalArgumentException();
            String name=(vendor+" "+model).trim();if(name.isEmpty())name="Cardboard-Profil";
            return new VrProfile(name,Base64.getUrlEncoder().withoutPadding().encodeToString(data),distance,ipd,tray,array(angles),array(coefficients),alignment,button);
        }catch(RuntimeException ex){throw new IllegalArgumentException("Ungültige oder nicht unterstützte Cardboard-Brillendaten");}
    }
    private static float[] array(List<Float> list){float[] a=new float[list.size()];for(int i=0;i<a.length;i++)a[i]=list.get(i);return a;}
    private static boolean in(float f,float lo,float hi){return Float.isFinite(f)&&f>=lo&&f<=hi;}
    private static long varint(ByteBuffer b){long n=0;for(int i=0;i<10;i++){int c=b.get()&255;if(i==9&&(c&254)!=0)throw new IllegalArgumentException();n|=(long)(c&127)<<(7*i);if((c&128)==0)return n;}throw new IllegalArgumentException();}
    private static int len(ByteBuffer b,int max){long n=varint(b);if(n<0||n>max||n>b.remaining())throw new IllegalArgumentException();return(int)n;}
    private static byte[] bytes(ByteBuffer b,int max){byte[] a=new byte[len(b,max)];b.get(a);return a;}
    private static void skip(ByteBuffer b,int wire){switch(wire){case 0:varint(b);break;case 1:b.getLong();break;case 2:int size=len(b,4096);b.position(b.position()+size);break;case 5:b.getInt();break;default:throw new IllegalArgumentException();}}
}
