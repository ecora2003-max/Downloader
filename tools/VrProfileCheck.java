package com.ecora.downloader;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import com.google.zxing.*;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

final class VrProfileCheck {
    private static int count;
    static void check(boolean value,String desc){if(!value)throw new AssertionError(desc);count++;}
    static void bad(String value){try{VrProfile.parse(value);throw new AssertionError("Accepted invalid profile: "+value);}catch(IllegalArgumentException expected){count++;}}
    static void str(ByteArrayOutputStream b,int field,String v){byte[] a=v.getBytes(StandardCharsets.UTF_8);b.write(field*8+2);b.write(a.length);b.write(a,0,a.length);}
    static byte[] f32(float v){return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(v).array();}
    static void floatField(ByteArrayOutputStream b,int field,float v){b.write(field*8+5);byte[] a=f32(v);b.write(a,0,4);}
    static void packed(ByteArrayOutputStream b,int field,float... values){b.write(field*8+2);b.write(values.length*4);for(float v:values){byte[] a=f32(v);b.write(a,0,4);}}
    static String profile(float ipd){
        ByteArrayOutputStream b=new ByteArrayOutputStream();str(b,1,"Browsa test");str(b,2,"Viewer");floatField(b,3,.0368f);floatField(b,4,ipd);packed(b,5,50,45,42,48);floatField(b,6,.035f);packed(b,7,.2626f,.2679f);
        b.write(88);b.write(1);b.write(96);b.write(3);str(b,14,"unknown");
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b.toByteArray());
    }
    public static void main(String[] args)throws Exception{
        String payload=profile(.062f),url="https://google.com/cardboard/cfg?p="+payload;
        VrProfile p=VrProfile.parse(url);
        check(p.name.equals("Browsa test Viewer"),"name");check(Math.abs(p.ipd-.062f)<.0001f,"ipd");check(p.verticalFov()==90,"fov");check(p.coefficients.length==2,"coefficients");check(p.alignment==1&&p.button==3,"alignment/button");check(p.payload.equals(payload),"roundtrip");
        check(VrProfile.parse("http://vr.google.com/cardboard/cfg?p="+payload).name.equals(p.name),"legacy");
        check(VrProfile.parse(payload).name.equals(p.name),"direct payload");
        check(VrProfile.parse("https://example.com/viewer?p="+payload).name.equals(p.name),"manufacturer data offline");check(VrProfile.parse("https://google.com.evil/cardboard/cfg?p="+payload).name.equals(p.name),"valid local data only, no host trust implied");bad(url+"&p="+payload);bad("https://google.com@evil.test/cardboard/cfg?p="+payload);bad("https://google.com:888/cardboard/cfg?p="+payload);bad("https://google.com/wrong?p=not-a-profile");bad("wert");bad(null);bad(profile(Float.NaN));bad(profile(.15f));bad(payload.substring(0,payload.length()-3));
        check("https://goo.gl/Abc123".equals(VrProfile.shortLink("http://goo.gl/Abc123")),"legacy short link");check(VrProfile.shortLink("https://goo.gl.evil/Abc123")==null,"host check");check(VrProfile.shortLink("https://goo.gl/Abc123?x=1")==null,"no query");

        check(VrProfile.parse("http://g.co/cardboard").name.contains("Cardboard v1"),"official v1 QR");
        check(VrProfile.parse("https://google.com/cardboard/").name.contains("Cardboard v1"),"old v1 alias");
        check(VrProfile.parse(VrProfile.V2).name.contains("2015"),"official v2 profile");
        check(VrProfile.parse("google.com/cardboard/cfg?p="+payload).name.equals(p.name),"missing URL scheme");
        check(VrProfile.parse("https://maker.com/#p="+payload).name.equals(p.name),"local fragment");
        check(VrProfile.parse("p="+payload.replace("-", "%2D").replace("_","%5F")).name.equals(p.name),"percent encoded data");
        check(VrProfileLink.candidate("http://goo.gl/Abc123").toString().equals("https://goo.gl/Abc123"),"secure short link");
        check(VrProfileLink.candidate("https://viewer.example.com/profile?ref=abc")!=null,"manufacturer redirect");
        check(VrProfileLink.candidate("https://127.0.0.1/cardboard")==null,"no IP links");
        check(VrProfileLink.candidate("https://host.local/viewer")==null,"no local links");
        check(VrProfileLink.candidate("https://user:pass@goo.gl/Abc123")==null,"no credentials");
        check(!VrProfileLink.publicAddress(java.net.InetAddress.getByName("192.168.1.1")),"no local network");
        check(!VrProfileLink.publicAddress(java.net.InetAddress.getByName("100.64.0.1")),"no cgnat");
        check(!VrProfileLink.publicAddress(java.net.InetAddress.getByName("fc00::1")),"no private IPv6");
        check(VrProfileLink.publicAddress(java.net.InetAddress.getByName("8.8.8.8")),"public DNS");
        String[] fixture={
            "000000000000000000000000000000000000000000000000000000000",
            "000000000000000000000000000000000000000000000000000000000",
            "000000000000000000000000000000000000000000000000000000000",
            "000000000000000000000000000000000000000000000000000000000",
            "000011111110111101100110011001101111101100001011111110000",
            "000010000010100100011011111110100100111110111010000010000",
            "000010111010101101110000111110001011011011011010111010000",
            "000010111010001100001001101010111001110111010010111010000",
            "000010111010111010000110111111110011100011000010111010000",
            "000010000010011011011001011000101100000110100010000010000",
            "000011111110101010101010101010101010101010101011111110000",
            "000000000000011010111011111000101111001010111000000000000",
            "000010011111111110011100011111101010001111011100101110000",
            "000011110001000100100001110110100010111001111110101000000",
            "000011100011011101101100101110011001010110100100101010000",
            "000010001000010010010111011111100111101100000100011000000",
            "000001011111011010111101110010101100101010111100110110000",
            "000011111001110100101110011111101110110000110010111100000",
            "000010011010000101001011110000111011011101000001001110000",
            "000000001101010001000011010100001010011110111010011010000",
            "000000010010101100110011010110101101100011111001110100000",
            "000000110001111100111110010101000110111001011111111110000",
            "000001110111111000010010000101100000110111100001111010000",
            "000011111100001100011011110000011111111010010010010110000",
            "000011001111011101011110100111101010000110110001000100000",
            "000001010100010010100000110001011111111111111111001110000",
            "000010101111100001111010011111100100111100001111101010000",
            "000011111000100100001001101000111110111111011000111110000",
            "000010001010100111110011011010101100100010001010110110000",
            "000010111000100111110000111000100111110010101000111010000",
            "000010111111100101001010101111110110101110001111100110000",
            "000001111101111001001000100110110010001000100010111010000",
            "000011110111010111110011101111000011101111110001100010000",
            "000010110001011001010110000001111011111011011111001100000",
            "000010100010000001011110100100111011110011111011000010000",
            "000001000001111110001001100101010110000100011001010000000",
            "000011110011010000010111111100011010001011110101000000000",
            "000000000000010111001011100011011011101001101101111000000",
            "000010111111111111100001010111110111101111010111110110000",
            "000000011100101100101110000100011110010111010100011010000",
            "000010110010100111001001111101101100101010010110000100000",
            "000010111100010010111110100110101110000110101001111110000",
            "000001000110110100010111101001010001010111111110001110000",
            "000001110001101011010001100111001110011001110010001110000",
            "000011100010001000001010101111100101111010011111101100000",
            "000000000000100111011101001000111011011101011000101000000",
            "000011111110101001010000111010110000010100001010101010000",
            "000010000010100001001110001000101011001000011000110100000",
            "000010111010100100101111001111101110011111101111111110000",
            "000010111010110111101001010000110111011011101001001010000",
            "000010111010001001111010011011101101010000100011100100000",
            "000010000010010001010101111000001001101110110010011110000",
            "000011111110111001111011101110100101110010101011111010000",
            "000000000000000000000000000000000000000000000000000000000",
            "000000000000000000000000000000000000000000000000000000000",
            "000000000000000000000000000000000000000000000000000000000",
            "000000000000000000000000000000000000000000000000000000000"
        };
        int side=fixture.length*4;byte[] image=new byte[side*side];
        for(int y=0;y<side;y++)for(int x=0;x<side;x++)image[y*side+x]=(byte)(fixture[y/4].charAt(x/4)=='1'?0:255);
        String decoded=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new PlanarYUVLuminanceSource(image,side,side,0,0,side,side,false)))).getText();
        check(decoded.equals(url),"independent QR fixture");check(VrProfile.parse(decoded).name.equals(p.name),"QR import");
        if(args.length>0){byte[] bytes=java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(args[0]));int w=Integer.parseInt(args[1]);int h=Integer.parseInt(args[2]);String got=new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(new PlanarYUVLuminanceSource(bytes,w,h,0,0,w,h,false)))).getText();check(got.equals(url),"camera QR decoding");check(VrProfile.parse(got).name.equals(p.name),"decode and parse");}
        if(args.length==0)System.out.println(url);
        System.out.println("VrProfile: "+count+" checks passed");
    }
}
