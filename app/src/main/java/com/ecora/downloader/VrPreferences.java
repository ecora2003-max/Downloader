package com.ecora.downloader;

import android.content.Context;
import android.content.SharedPreferences;

/** One shared preflight and in-session configuration, independent from browser storage. */
final class VrPreferences {
    final SharedPreferences p;
    VrPreferences(Context c){p=c.getSharedPreferences("browsa_vr",Context.MODE_PRIVATE);}
    VrMath.Config load(){
        VrMath.Config d=VrMath.Config.defaults();
        return new VrMath.Config(p.getFloat("width",d.width),p.getFloat("distance",d.distance),p.getFloat("x",d.x),p.getFloat("y",d.y),
            p.getFloat("ipd",d.ipd),p.getFloat("warp",d.warp),p.getFloat("fov",d.fov),p.getBoolean("dwell",false));
    }
    void save(VrMath.Config c){p.edit().putFloat("width",c.width).putFloat("distance",c.distance).putFloat("x",c.x).putFloat("y",c.y)
        .putFloat("ipd",c.ipd).putFloat("warp",c.warp).putFloat("fov",c.fov).putBoolean("dwell",c.dwell).apply();}
    VrScreenGeometry.Spec screen(){
        VrScreenGeometry.Mode mode=VrScreenGeometry.Mode.FLAT;
        try{mode=VrScreenGeometry.Mode.valueOf(p.getString("screenMode","FLAT"));}catch(IllegalArgumentException ignored){}
        return new VrScreenGeometry.Spec(mode,p.getInt("screenDegrees",70));
    }
    void saveScreen(VrScreenGeometry.Spec s){p.edit().putString("screenMode",s.mode.name()).putInt("screenDegrees",s.degrees).apply();}
    VrProfile profile(){try{return VrProfile.parse(p.getString("profile",""));}catch(RuntimeException e){return null;}}
    VrMath.Config importProfile(VrProfile profile,VrMath.Config c){
        p.edit().putString("profile",profile.payload).apply();
        saveOptics(VrOptics.fromCardboard(profile));
        VrMath.Config imported=new VrMath.Config(c.width,c.distance,c.x,c.y,profile.ipd,0,profile.verticalFov(),c.dwell||profile.button==0);
        save(imported);return imported;
    }
    VrMath.Config reset(){p.edit().clear().apply();return VrMath.Config.defaults();}
    void clearProfile(){p.edit().remove("profile").apply();saveOptics(VrOptics.defaults());}
    VrOptics optics(){
        VrProfile profile=profile();
        VrOptics d=profile==null?VrOptics.defaults():VrOptics.fromCardboard(profile);
        if(!p.contains("opticsName"))return d; // legacy installations retain their existing QR/warp
        float[] coefficients=new float[Math.max(3,Math.min(8,p.getInt("opticsCount",d.coefficients.length)))];
        for(int i=0;i<coefficients.length;i++)coefficients[i]=p.getFloat("opticsK"+i,d.coefficient(i));
        return new VrOptics(p.getString("opticsName",d.name),p.getFloat("opticsDistance",d.distance),p.getFloat("opticsTray",d.tray),
            p.getInt("opticsAlignment",d.alignment),coefficients,d.angles,p.getBoolean("opticsCalibrated",d.calibrated),p.getBoolean("opticsEnabled",true));
    }
    void saveOptics(VrOptics o){
        SharedPreferences.Editor e=p.edit().putString("opticsName",o.name).putFloat("opticsDistance",o.distance).putFloat("opticsTray",o.tray)
            .putInt("opticsAlignment",o.alignment).putBoolean("opticsCalibrated",o.calibrated).putBoolean("opticsEnabled",o.enabled)
            .putInt("opticsCount",o.coefficients.length);
        for(int i=0;i<o.coefficients.length;i++)e.putFloat("opticsK"+i,o.coefficient(i));
        e.apply();
    }
    VrMath.Config importManual(VrManualProfile manual,VrMath.Config c){
        p.edit().remove("profile").apply();saveOptics(manual.optics);
        VrMath.Config result=manual.apply(c);save(result);return result;
    }
    boolean cinema(){return p.getBoolean("cinema",false);}
    void cinema(boolean value){p.edit().putBoolean("cinema",value).apply();}
    int dwellMs(){return Math.max(700,Math.min(3500,p.getInt("dwellMs",1450)));}
    void dwellMs(int value){p.edit().putInt("dwellMs",value).apply();}
    boolean grid(){return p.getBoolean("grid",true);}
    void grid(boolean value){p.edit().putBoolean("grid",value).apply();}
}
