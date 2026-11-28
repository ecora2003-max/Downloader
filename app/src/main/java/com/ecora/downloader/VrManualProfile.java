package com.ecora.downloader;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONException;

/** Offline reader for version-1 VRMedia manual headset profiles. No links, executable input or network. */
final class VrManualProfile {
    static final int MAX_BYTES=65536;
    final VrOptics optics;
    final float ipd,fov;
    VrManualProfile(String name,int lensSpacing,int screenToLens,int verticalDistance,int alignment,int fov,int k1,int k2,int k3){
        if(lensSpacing<50||lensSpacing>78||screenToLens<15||screenToLens>100||verticalDistance<5||verticalDistance>100
                ||alignment<0||alignment>2||fov<40||fov>120||!validK(k1)||!validK(k2)||!validK(k3))
            throw new IllegalArgumentException("Brillenwerte außerhalb des unterstützten Bereichs");
        this.ipd=lensSpacing/1000f;this.fov=fov;
        optics=new VrOptics(name,screenToLens/1000f,verticalDistance/1000f,alignment,new float[]{k1/1000f,k2/1000f,k3/1000f},null,true,true);
    }
    private static boolean validK(int v){return v>=-2000&&v<=3000;}
    // Supplied by the user as vrmedia-headset-profiles.json, not inferred from a brand.
    static VrManualProfile personal(){return new VrManualProfile("Meine Brille · 62 mm",62,55,35,VrOptics.CENTER,105,404,335,0);}
    private static int integer(JSONObject o,String key)throws JSONException{
        Object value=o.get(key);
        if(!(value instanceof Number))throw new IllegalArgumentException("Ungültiger Wert: "+key);
        double d=((Number)value).doubleValue();
        if(!Double.isFinite(d)||d!=Math.rint(d)||d<Integer.MIN_VALUE||d>Integer.MAX_VALUE)throw new IllegalArgumentException("Ungültiger Wert: "+key);
        return (int)d;
    }
    static List<VrManualProfile> parse(String json){
        if(json==null||json.length()>MAX_BYTES)throw new IllegalArgumentException("Profil-Datei zu groß");
        try{
            JSONObject data=new JSONObject(json);
            if(integer(data,"version")!=1)throw new IllegalArgumentException("Unbekannte Profilversion");
            JSONArray profiles=data.getJSONArray("profiles");
            if(profiles.length()==0||profiles.length()>32)throw new IllegalArgumentException("1 bis 32 Profile erforderlich");
            ArrayList<VrManualProfile> list=new ArrayList<>();
            for(int i=0;i<profiles.length();i++){
                JSONObject p=profiles.getJSONObject(i);
                Object raw=p.get("name");if(!(raw instanceof String))throw new IllegalArgumentException("Profilname fehlt");
                String name=((String)raw).replaceAll("[\\p{Cntrl}\\p{Cf}]","").trim();
                if(name.length()>100)name=name.substring(0,100);
                if(name.isEmpty())name="Manuelles Profil "+(i+1);
                String align=p.getString("verticalAlignment");
                int alignment="bottom".equals(align)?VrOptics.BOTTOM:"center".equals(align)?VrOptics.CENTER:"top".equals(align)?VrOptics.TOP:-1;
                list.add(new VrManualProfile(name,integer(p,"lensSpacingMm"),integer(p,"screenToLensMm"),integer(p,"verticalDistanceMm"),alignment,
                    integer(p,"fovDeg"),integer(p,"k1x1000"),integer(p,"k2x1000"),integer(p,"k3x1000")));
            }
            return list;
        }catch(JSONException e){throw new IllegalArgumentException("Keine lesbare VRMedia-Profil-Datei",e);}
    }
    VrMath.Config apply(VrMath.Config c){return new VrMath.Config(c.width,c.distance,c.x,c.y,ipd,0,fov,c.dwell);}
}
