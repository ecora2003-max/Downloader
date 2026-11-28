package com.ecora.downloader;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.Locale;

/** Phone-first preflight; changes are applied immediately to the private VR preferences. */
public final class VrSetupActivity extends Activity {
    private static final int QR=801;
    private VrPreferences prefs;
    private VrMath.Config config;
    private VrProfile profile;
    private LinearLayout body;
    private int bg,ink,muted,accent;
    private boolean destroyed;
    @Override public void onCreate(Bundle state){
        boolean dark=getIntent().getBooleanExtra("dark",false);
        if(dark)setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(state);
        bg=dark?0xff111318:0xfff4f4f6;ink=dark?0xfff1f3f7:0xff181b21;muted=dark?0xffa9b2c0:0xff5c6673;accent=dark?0xff96c6ff:0xff175cac;
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        prefs=new VrPreferences(this);config=prefs.load();profile=prefs.profile();render();
    }
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size,int color){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);return t;}
    private void section(String title){TextView t=text(title,18,ink);t.setTypeface(null,android.graphics.Typeface.BOLD);t.setPadding(0,dp(18),0,dp(5));body.addView(t);}
    private Button button(String title,Runnable click,boolean primary){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(primary?Color.WHITE:ink);b.setTextSize(15);b.setOnClickListener(v->click.run());
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setCornerRadius(dp(25));d.setColor(primary?0xff175cac:(bg==0xff111318?0xff272d36:0xffe5e8ec));
        b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x227f9ebd),d,null));
        return b;
    }
    private void addButton(String title,Runnable action){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.topMargin=dp(7);body.addView(button(title,action,false),lp);}
    private void render(){
        LinearLayout outer=new LinearLayout(this);outer.setOrientation(LinearLayout.VERTICAL);outer.setBackgroundColor(bg);outer.setPadding(dp(18),dp(8),dp(18),dp(10));
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);top.addView(button("‹",this::finish,false),new LinearLayout.LayoutParams(dp(52),dp(46)));TextView title=text("  VR-Einrichtung",25,ink);title.setTypeface(null,android.graphics.Typeface.BOLD);top.addView(title);outer.addView(top);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(1),dp(6),dp(1),dp(18));scroll.addView(body);outer.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body.addView(text("Richte deine Smartphone-VR-Brille ein, bevor du das Handy einsetzt. Alle Einstellungen werden gespeichert.",15,muted));
        section("Brillenprofil");
        body.addView(text(profile==null?"Manuell · Standardoptik":profile.name+"\n"+String.format(Locale.GERMANY,"Linsenabstand %.1f mm · Sichtfeld %.0f°",profile.ipd*1000,profile.verticalFov()),16,ink));
        addButton("QR-Code scannen",()->startActivityForResult(new Intent(this,VrQrActivity.class),QR));
        addButton("Profil-Link / Code einfügen",this::pasteProfile);
        addButton("Standard-Brillenprofil auswählen",()->new AlertDialog.Builder(this).setTitle("Nur für passende Brillen").setItems(new String[]{"Google Cardboard v1 (2014)","Google Cardboard v2 (2015)"},(d,w)->accept(w==0?VrProfile.V1:VrProfile.V2)).setNegativeButton("Abbrechen",null).show());
        if(profile!=null)addButton("Brillenprofil entfernen",()->{prefs.clearProfile();profile=null;config=new VrMath.Config(config.width,config.distance,config.x,config.y,.064f,0,78,config.dwell);prefs.save(config);render();});
        section("Leinwand");
        slider("Größe",14,48,Math.round(config.width*10),v->String.format(Locale.GERMANY,"%.1f m",v/10f),(c,v)->new VrMath.Config(v/10f,c.distance,c.x,c.y,c.ipd,c.warp,c.fov,c.dwell));
        slider("Abstand",15,50,Math.round(config.distance*10),v->String.format(Locale.GERMANY,"%.1f m",v/10f),(c,v)->new VrMath.Config(c.width,v/10f,c.x,c.y,c.ipd,c.warp,c.fov,c.dwell));
        slider("Horizontale Position",-120,120,Math.round(config.x*100),v->v+" cm",(c,v)->new VrMath.Config(c.width,c.distance,v/100f,c.y,c.ipd,c.warp,c.fov,c.dwell));
        slider("Vertikale Position",-120,120,Math.round(config.y*100),v->v+" cm",(c,v)->new VrMath.Config(c.width,c.distance,c.x,v/100f,c.ipd,c.warp,c.fov,c.dwell));
        section("Optik");
        slider("Augen-/Linsenabstand",50,78,Math.round(config.ipd*1000),v->v+" mm",(c,v)->new VrMath.Config(c.width,c.distance,c.x,c.y,v/1000f,c.warp,c.fov,c.dwell));
        slider("Sichtfeld / Zoom",40,120,Math.round(config.fov),v->v+"°",(c,v)->new VrMath.Config(c.width,c.distance,c.x,c.y,c.ipd,c.warp,v,c.dwell));
        slider("Zusätzliche Linsenkorrektur",-22,22,Math.round(config.warp*100),v->String.format(Locale.GERMANY,"%+.2f",v/100f),(c,v)->new VrMath.Config(c.width,c.distance,c.x,c.y,c.ipd,v/100f,c.fov,c.dwell));
        body.addView(text("QR-Werte dienen als Ausgangspunkt. Bei Doppelbildern oder Unschärfe manuell nachjustieren; das Video bleibt auf einer flachen Leinwand.",13,muted));
        section("Steuerung & Umgebung");
        toggle("Blickhalten zum Auswählen",config.dwell,b->{config=new VrMath.Config(config.width,config.distance,config.x,config.y,config.ipd,config.warp,config.fov,b);prefs.save(config);});
        int ms=prefs.dwellMs();slider("Blickhaltezeit",7,35,Math.round(ms/100f),v->String.format(Locale.GERMANY,"%.1f s",v/10f),(c,v)->{prefs.dwellMs(v*100);return c;});
        toggle("Raumgitter anzeigen",prefs.grid(),prefs::grid);
        toggle("Kinomodus beim Start",prefs.cinema(),prefs::cinema);
        body.addView(text("Tippen oder Brillentaste = auswählen. Lang halten = neu zentrieren. ↑ / ↓ im Dock oder Richtungstasten = scrollen. Das Kino-Dock kann jederzeit wieder eingeblendet werden.",14,muted));
        addButton("Alle VR-Einstellungen zurücksetzen",()->new AlertDialog.Builder(this).setTitle("VR zurücksetzen?").setMessage("Nur VR-Profil und Kalibrierung werden gelöscht. Browserdaten bleiben erhalten.").setNegativeButton("Abbrechen",null).setPositiveButton("Zurücksetzen",(d,w)->{config=prefs.reset();profile=null;render();}).show());
        Button start=button("VR starten",()->{setResult(RESULT_OK);finish();},true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(54));lp.topMargin=dp(8);outer.addView(start,lp);setContentView(outer);
    }
    private interface Formatter{String format(int v);}
    private interface Change{VrMath.Config apply(VrMath.Config c,int v);}
    private interface Flag{void set(boolean v);}
    private void toggle(String title,boolean checked,Flag change){Switch s=new Switch(this);s.setText(title);s.setTextColor(ink);s.setTextSize(15);s.setChecked(checked);s.setPadding(0,dp(8),0,dp(8));s.setOnCheckedChangeListener((b,v)->change.set(v));body.addView(s);}
    private void slider(String title,int lo,int hi,int value,Formatter fmt,Change transform){
        LinearLayout r=new LinearLayout(this);r.setGravity(Gravity.CENTER_VERTICAL);TextView label=text(title,15,ink),val=text(fmt.format(value),15,accent);r.addView(label,new LinearLayout.LayoutParams(0,-2,1));r.addView(val);body.addView(r);
        SeekBar bar=new SeekBar(this);bar.setMax(hi-lo);bar.setProgress(Math.max(0,Math.min(hi-lo,value-lo)));bar.setProgressTintList(ColorStateList.valueOf(accent));bar.setThumbTintList(ColorStateList.valueOf(accent));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){if(user){int v=n+lo;val.setText(fmt.format(v));config=transform.apply(config,v);prefs.save(config);}}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
        body.addView(bar,new LinearLayout.LayoutParams(-1,dp(40)));
    }
    private void pasteProfile(){
        EditText edit=new EditText(this);edit.setSingleLine(false);edit.setHint("https://google.com/cardboard/cfg?p=…");edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        new AlertDialog.Builder(this).setTitle("Cardboard-Profil").setView(edit).setNegativeButton("Abbrechen",null).setPositiveButton("Importieren",(d,w)->accept(edit.getText().toString())).show();
    }
    private void copyCode(String value){
        if(value==null)return;
        android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        if(clipboard!=null)clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Brillen-QR-Code",value));
        Toast.makeText(this,"Gelesener Code kopiert",Toast.LENGTH_SHORT).show();
    }
    private void accept(String value){
        try{VrProfile parsed=VrProfile.parse(value);config=prefs.importProfile(parsed,config);profile=parsed;render();Toast.makeText(this,"Brillenprofil übernommen",Toast.LENGTH_SHORT).show();return;}
        catch(IllegalArgumentException ignored){}
        java.net.URI link=VrProfileLink.candidate(value);
        if(link!=null){
            new AlertDialog.Builder(this).setTitle("Profil-Link erkannt")
                .setMessage("Der QR-Code enthält eine URL von "+link.getHost()+" statt direkter Brillendaten. Browsa kann nach deiner Zustimmung bis zu fünf HTTPS-Weiterleitungen prüfen, ohne die Website zu öffnen.\n\n"+value)
                .setNegativeButton("Abbrechen",null).setNeutralButton("Code kopieren",(d,w)->copyCode(value))
                .setPositiveButton("Profil auflösen",(d,w)->resolve(value)).show();return;
        }
        showUnrecognized(value,"Der QR-Code wurde gelesen, enthält aber kein unterstütztes Cardboard-Profil. Ein Foto des QR-Codes oder der kopierte Inhalt hilft bei der Fehlersuche.");
    }
    private void showUnrecognized(String value,String message){
        String shown=value==null?"":value.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ");
        if(shown.length()>1400)shown=shown.substring(0,1400)+"…";
        new AlertDialog.Builder(this).setTitle("Profil nicht erkannt").setMessage(message+"\n\nGelesener Inhalt:\n"+shown)
            .setNeutralButton("Code kopieren",(d,w)->copyCode(value)).setPositiveButton("OK",null).show();
    }
    private void resolve(String link){
        Toast.makeText(this,"Brillenprofil wird aufgelöst …",Toast.LENGTH_SHORT).show();
        new Thread(()->{final String resolved=VrProfileLink.resolve(link);runOnUiThread(()->{
            if(destroyed||isFinishing())return;
            if(resolved!=null)accept(resolved);
            else showUnrecognized(link,"Kein direktes Brillenprofil gefunden. Der Link ist möglicherweise abgelaufen oder verweist nur auf eine Herstellerseite. Verwende ein Standardprofil nur, wenn es zu deiner Brille passt, oder die manuelle Kalibrierung.");
        });},"vr-profile-link").start();
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==QR&&result==RESULT_OK&&data!=null)accept(data.getStringExtra("qr"));}
    @Override protected void onDestroy(){destroyed=true;super.onDestroy();}
}
