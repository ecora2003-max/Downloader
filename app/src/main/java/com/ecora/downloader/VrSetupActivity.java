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

/** Standalone preflight for the video player; the browser embeds the same view. */
public final class VrSetupActivity extends Activity {
    private VrSetupPanel panel;
    @Override public void onCreate(Bundle state){
        boolean dark=getIntent().getBooleanExtra("dark",false);
        if(dark)setTheme(android.R.style.Theme_Material_NoActionBar);
        super.onCreate(state);
        int bg=dark?0xff111318:0xfff4f4f6;
        getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        panel=new VrSetupPanel(this,dark,false,this::finish,()->{setResult(RESULT_OK);finish();});
        setContentView(panel);
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(panel!=null)panel.handleResult(request,result,data);}
    @Override protected void onDestroy(){if(panel!=null)panel.dispose();super.onDestroy();}
}

/** Shared settings UI and profile import controller. No new window is needed in the browser. */
final class VrSetupPanel extends LinearLayout {
    private static final int QR=801, MANUAL_FILE=802;
    private final Activity host;
    private final boolean inline;
    private final Runnable close,start;
    private VrPreferences prefs;
    private VrMath.Config config;
    private VrProfile profile;
    private VrOptics optics;
    private LinearLayout body;
    private int bg,ink,muted,accent;
    private boolean destroyed,externalPending;
    VrSetupPanel(Activity host,boolean dark,boolean inline,Runnable close,Runnable start){
        super(host);this.host=host;this.inline=inline;this.close=close;this.start=start;
        setOrientation(VERTICAL);
        bg=dark?0xff111318:0xfff4f4f6;ink=dark?0xfff1f3f7:0xff181b21;muted=dark?0xffa9b2c0:0xff5c6673;accent=dark?0xff96c6ff:0xff175cac;
        prefs=new VrPreferences(host);config=prefs.load();profile=prefs.profile();optics=prefs.optics();render();
    }
    boolean externalPending(){return externalPending;}
    void dispose(){destroyed=true;}
    private void launch(Intent intent,int request){
        externalPending=true;
        try{host.startActivityForResult(intent,request);}
        catch(RuntimeException e){externalPending=false;Toast.makeText(host,"Auswahl nicht verfügbar",Toast.LENGTH_SHORT).show();}
    }
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int size,int color){TextView t=new TextView(host);t.setText(value);t.setTextSize(size);t.setTextColor(color);return t;}
    private void section(String title){TextView t=text(title,18,ink);t.setTypeface(null,android.graphics.Typeface.BOLD);t.setPadding(0,dp(18),0,dp(5));body.addView(t);}
    private Button button(String title,Runnable click,boolean primary){
        Button b=new Button(host);b.setText(title);b.setAllCaps(false);b.setTextColor(primary?Color.WHITE:ink);b.setTextSize(15);b.setOnClickListener(v->click.run());
        android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setCornerRadius(dp(25));d.setColor(primary?0xff175cac:(inline?(bg==0xff111318?0x88272d36:0x88e5e8ec):(bg==0xff111318?0xff272d36:0xffe5e8ec)));
        b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x227f9ebd),d,null));
        return b;
    }
    private void addButton(String title,Runnable action){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.topMargin=dp(7);body.addView(button(title,action,false),lp);}
    private void render(){
        LinearLayout outer=new LinearLayout(host);outer.setOrientation(LinearLayout.VERTICAL);outer.setBackgroundColor(inline?Color.TRANSPARENT:bg);outer.setPadding(inline?0:dp(18),inline?0:dp(8),inline?0:dp(18),inline?0:dp(10));
        if(!inline){LinearLayout top=new LinearLayout(host);top.setGravity(Gravity.CENTER_VERTICAL);top.addView(button("‹",close,false),new LinearLayout.LayoutParams(dp(52),dp(46)));TextView title=text("  VR-Einrichtung",25,ink);title.setTypeface(null,android.graphics.Typeface.BOLD);top.addView(title);outer.addView(top);}
        ScrollView scroll=new ScrollView(host);scroll.setFillViewport(true);body=new LinearLayout(host);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(1),dp(6),dp(1),dp(18));scroll.addView(body);outer.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body.addView(text("Richte deine Smartphone-VR-Brille ein, bevor du das Handy einsetzt. Alle Einstellungen werden gespeichert.",15,muted));
        section("Brillenprofil");
        body.addView(text(optics.name+"\n"+String.format(Locale.GERMANY,"Linsenabstand %.1f mm · Sichtfeld %.0f°",config.ipd*1000,config.fov),16,ink));
        addButton("Meine Brille übernehmen · 62 mm / 105°",()->applyManual(VrManualProfile.personal()));
        addButton("JSON-Brillenprofil importieren",this::chooseManualFile);
        addButton("QR-Code scannen",()->launch(new Intent(host,VrQrActivity.class),QR));
        addButton("Profil-Link / Code einfügen",this::pasteProfile);
        addButton("Standard-Brillenprofil auswählen",()->new AlertDialog.Builder(host).setTitle("Nur für passende Brillen").setItems(new String[]{"Google Cardboard v1 (2014)","Google Cardboard v2 (2015)"},(d,w)->accept(w==0?VrProfile.V1:VrProfile.V2)).setNegativeButton("Abbrechen",null).show());
        if(profile!=null||optics.calibrated)addButton("Optik auf Standard zurücksetzen",()->{prefs.clearProfile();profile=null;optics=prefs.optics();config=new VrMath.Config(config.width,config.distance,config.x,config.y,.064f,0,78,config.dwell);prefs.save(config);render();});
        section("Leinwand");
        VrScreenGeometry.Spec screen=prefs.screen();
        String[] shapes={"Flach","Zylindrisch · horizontal","Sphärisch · horizontal und vertikal"};
        addButton("Form: "+screen.mode.label,()->new AlertDialog.Builder(host).setTitle("Leinwandform")
            .setSingleChoiceItems(shapes,screen.mode.ordinal(),(dialog,which)->{
                prefs.saveScreen(screen.withMode(VrScreenGeometry.Mode.values()[which]));dialog.dismiss();render();
            }).setNegativeButton("Abbrechen",null).show());
        if(screen.mode!=VrScreenGeometry.Mode.FLAT)
            slider("Krümmung",20,110,screen.degrees,v->v+"°",(c,v)->{prefs.saveScreen(prefs.screen().withDegrees(v));return c;});
        if(screen.mode!=VrScreenGeometry.Mode.FLAT)body.addView(text("Bei starker seitlicher Verschiebung wird die Krümmung begrenzt, damit alle Bereiche bedienbar bleiben.",13,muted));
        slider("Größe",14,48,Math.round(config.width*10),v->String.format(Locale.GERMANY,"%.1f m",v/10f),(c,v)->new VrMath.Config(v/10f,c.distance,c.x,c.y,c.ipd,c.warp,c.fov,c.dwell));
        slider("Abstand",15,50,Math.round(config.distance*10),v->String.format(Locale.GERMANY,"%.1f m",v/10f),(c,v)->new VrMath.Config(c.width,v/10f,c.x,c.y,c.ipd,c.warp,c.fov,c.dwell));
        slider("Horizontale Position",-120,120,Math.round(config.x*100),v->v+" cm",(c,v)->new VrMath.Config(c.width,c.distance,v/100f,c.y,c.ipd,c.warp,c.fov,c.dwell));
        slider("Vertikale Position",-120,120,Math.round(config.y*100),v->v+" cm",(c,v)->new VrMath.Config(c.width,c.distance,c.x,v/100f,c.ipd,c.warp,c.fov,c.dwell));
        section("Optik");
        slider("Augen-/Linsenabstand",50,78,Math.round(config.ipd*1000),v->v+" mm",(c,v)->new VrMath.Config(c.width,c.distance,c.x,c.y,v/1000f,c.warp,c.fov,c.dwell));
        slider("Sichtfeld / vertikal",40,120,Math.round(config.fov),v->v+"°",(c,v)->new VrMath.Config(c.width,c.distance,c.x,c.y,c.ipd,c.warp,v,c.dwell));
        opticalSlider("Display–Linsenabstand","screenToLens",15,100,Math.round(optics.distance*1000),v->v+" mm");
        opticalSlider("Vertikaler Abstand","verticalDistance",5,100,Math.round(optics.tray*1000),v->v+" mm");
        addButton("Vertikale Ausrichtung: "+optics.alignmentName(),()->new AlertDialog.Builder(host).setTitle("Vertikale Ausrichtung").setSingleChoiceItems(new String[]{"Unten","Zentriert","Oben"},optics.alignment,(d,w)->{setOptics("alignment",w);d.dismiss();render();}).setNegativeButton("Abbrechen",null).show());
        body.addView(text("Bei zentrierter Ausrichtung wird der vertikale Abstand gespeichert, aber nicht angewendet.",13,muted));
        section("Verzerrungskorrektur (Distortion Correction)");
        toggle("Linsenkorrektur aktiv",optics.enabled,b->{optics=optics.enabled(b);prefs.saveOptics(optics);});
        opticalSlider("K1 · radial","k1",-2000,3000,Math.round(optics.coefficient(0)*1000),this::coefficientText);
        opticalSlider("K2 · radial","k2",-2000,3000,Math.round(optics.coefficient(1)*1000),this::coefficientText);
        opticalSlider("K3 · radial","k3",-2000,3000,Math.round(optics.coefficient(2)*1000),this::coefficientText);
        addButton("Kalibrierungswerte exakt eingeben",this::preciseOptics);
        slider("Zusätzliche Feinjustierung",-22,22,Math.round(config.warp*100),v->String.format(Locale.GERMANY,"%+.2f",v/100f),(c,v)->new VrMath.Config(c.width,c.distance,c.x,c.y,c.ipd,v/100f,c.fov,c.dwell));
        body.addView(text("K1–K3 korrigieren die Linsenoptik im VR-Renderer. Die Linsenkorrektur ist unabhängig von der gewählten Leinwandform. QR- und JSON-Werte sind Ausgangspunkte für die Kalibrierung.",13,muted));
        section("Steuerung & Umgebung");
        toggle("Blickhalten zum Auswählen",config.dwell,b->{config=new VrMath.Config(config.width,config.distance,config.x,config.y,config.ipd,config.warp,config.fov,b);prefs.save(config);});
        int ms=prefs.dwellMs();slider("Blickhaltezeit",7,35,Math.round(ms/100f),v->String.format(Locale.GERMANY,"%.1f s",v/10f),(c,v)->{prefs.dwellMs(v*100);return c;});
        toggle("Raumgitter anzeigen",prefs.grid(),prefs::grid);
        toggle("Kinomodus beim Start",prefs.cinema(),prefs::cinema);
        body.addView(text("Tippen oder Brillentaste = auswählen. Nach 4 s verschwindet der Blickpunkt; einmal tippen, um ihn wieder anzuzeigen. Lang halten = neu zentrieren. ↑ / ↓ im Dock oder Richtungstasten = scrollen. Das Kino-Dock kann jederzeit wieder eingeblendet werden.",14,muted));
        addButton("Alle VR-Einstellungen zurücksetzen",()->new AlertDialog.Builder(host).setTitle("VR zurücksetzen?").setMessage("Nur VR-Profil und Kalibrierung werden gelöscht. Browserdaten bleiben erhalten.").setNegativeButton("Abbrechen",null).setPositiveButton("Zurücksetzen",(d,w)->{config=prefs.reset();profile=null;optics=prefs.optics();render();}).show());
        Button startButton=button("VR starten",start,true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(54));lp.topMargin=dp(8);outer.addView(startButton,lp);removeAllViews();addView(outer,new LinearLayout.LayoutParams(-1,-1));
    }
    private interface Formatter{String format(int v);}
    private interface Change{VrMath.Config apply(VrMath.Config c,int v);}
    private interface Flag{void set(boolean v);}
    private void toggle(String title,boolean checked,Flag change){Switch s=new Switch(host);s.setText(title);s.setTextColor(ink);s.setTextSize(15);s.setChecked(checked);s.setPadding(0,dp(8),0,dp(8));s.setOnCheckedChangeListener((b,v)->change.set(v));body.addView(s);}
    private void slider(String title,int lo,int hi,int value,Formatter fmt,Change transform){
        LinearLayout r=new LinearLayout(host);r.setGravity(Gravity.CENTER_VERTICAL);TextView label=text(title,15,ink),val=text(fmt.format(value),15,accent);r.addView(label,new LinearLayout.LayoutParams(0,-2,1));r.addView(val);body.addView(r);
        SeekBar bar=new SeekBar(host);bar.setMax(hi-lo);bar.setProgress(Math.max(0,Math.min(hi-lo,value-lo)));bar.setProgressTintList(ColorStateList.valueOf(accent));bar.setThumbTintList(ColorStateList.valueOf(accent));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int n,boolean user){if(user){int v=n+lo;val.setText(fmt.format(v));config=transform.apply(config,v);prefs.save(config);}}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
        body.addView(bar,new LinearLayout.LayoutParams(-1,dp(40)));
    }
    private String coefficientText(int value){return String.format(Locale.GERMANY,"%.3f",value/1000f);}
    private void setOptics(String key,int value){optics=optics.set(key,value);prefs.saveOptics(optics);}
    private void opticalSlider(String title,String key,int lo,int hi,int value,Formatter fmt){
        slider(title,lo,hi,value,fmt,(c,v)->{setOptics(key,v);return c;});
    }
    private void preciseOptics(){
        LinearLayout form=new LinearLayout(host);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),dp(6),dp(20),dp(6));
        String[] names={"Linsenabstand (mm)","Display–Linse (mm)","Vertikaler Abstand (mm)","Sichtfeld (°)","K1","K2","K3"};
        String[] values={""+Math.round(config.ipd*1000),""+Math.round(optics.distance*1000),""+Math.round(optics.tray*1000),""+Math.round(config.fov),
            coefficientText(Math.round(optics.coefficient(0)*1000)),coefficientText(Math.round(optics.coefficient(1)*1000)),coefficientText(Math.round(optics.coefficient(2)*1000))};
        EditText[] fields=new EditText[names.length];
        for(int i=0;i<names.length;i++){
            form.addView(text(names[i],13,muted));EditText e=new EditText(host);fields[i]=e;e.setSingleLine(true);e.setTextColor(ink);
            e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);e.setText(values[i]);form.addView(e);
        }
        ScrollView scroll=new ScrollView(host);scroll.addView(form);
        AlertDialog d=new AlertDialog.Builder(host).setTitle("Exakte Optikwerte").setView(scroll).setNegativeButton("Abbrechen",null).setPositiveButton("Speichern",null).create();
        d.setOnShowListener(x->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                int[] parsed=new int[7];
                for(int i=0;i<fields.length;i++){double n=Double.parseDouble(fields[i].getText().toString().trim().replace(',','.'));if(i>=4)n*=1000;if(!Double.isFinite(n)||Math.abs(n)>100000||Math.abs(n-Math.rint(n))>.0001)throw new IllegalArgumentException();parsed[i]=(int)Math.rint(n);}
                new VrManualProfile(optics.name,parsed[0],parsed[1],parsed[2],optics.alignment,parsed[3],parsed[4],parsed[5],parsed[6]); // validates all before saving
                optics=optics.set("screenToLens",parsed[1]).set("verticalDistance",parsed[2]).set("k1",parsed[4]).set("k2",parsed[5]).set("k3",parsed[6]);
                config=new VrMath.Config(config.width,config.distance,config.x,config.y,parsed[0]/1000f,config.warp,parsed[3],config.dwell);
                prefs.saveOptics(optics);prefs.save(config);d.dismiss();render();
            }catch(RuntimeException e){Toast.makeText(host,"Bitte gültige Werte im Einstellbereich eingeben (K1–K3: −2 bis +3).",Toast.LENGTH_LONG).show();}
        }));d.show();
    }
    private void applyManual(VrManualProfile manual){
        config=prefs.importManual(manual,config);profile=null;optics=prefs.optics();render();
        Toast.makeText(host,"Manuelles Brillenprofil übernommen",Toast.LENGTH_SHORT).show();
    }
    private void chooseManualFile(){
        try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");launch(i,MANUAL_FILE);}
        catch(RuntimeException e){Toast.makeText(host,"Dateiauswahl nicht verfügbar",Toast.LENGTH_SHORT).show();}
    }
    private void importManualText(String raw){
        try{
            java.util.List<VrManualProfile> list=VrManualProfile.parse(raw);
            if(list.size()==1){applyManual(list.get(0));return;}
            String[] names=new String[list.size()];for(int i=0;i<names.length;i++)names[i]=list.get(i).optics.name;
            new AlertDialog.Builder(host).setTitle("Brillenprofil wählen").setItems(names,(d,w)->applyManual(list.get(w))).setNegativeButton("Abbrechen",null).show();
        }catch(IllegalArgumentException e){new AlertDialog.Builder(host).setTitle("Profil nicht importiert").setMessage(e.getMessage()).setPositiveButton("OK",null).show();}
    }
    private void readManualFile(android.net.Uri uri){
        new Thread(()->{
            try(java.io.InputStream in=host.getContentResolver().openInputStream(uri);java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){
                if(in==null)throw new java.io.IOException();byte[] b=new byte[4096];int count;
                while((count=in.read(b))!=-1){if(out.size()+count>VrManualProfile.MAX_BYTES)throw new java.io.IOException("Profil-Datei zu groß");out.write(b,0,count);}
                String raw=new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);host.runOnUiThread(()->{if(!destroyed&&!host.isFinishing())importManualText(raw);});
            }catch(Exception e){host.runOnUiThread(()->{if(!destroyed&&!host.isFinishing())new AlertDialog.Builder(host).setTitle("Profil nicht importiert").setMessage("Die Datei kann nicht gelesen werden oder ist größer als 64 KiB.").setPositiveButton("OK",null).show();});}
        },"vr-manual-profile").start();
    }
    private void pasteProfile(){
        EditText edit=new EditText(host);edit.setSingleLine(false);edit.setHint("Cardboard-Link / VRMedia JSON");edit.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        new AlertDialog.Builder(host).setTitle("Cardboard-Profil").setView(edit).setNegativeButton("Abbrechen",null).setPositiveButton("Importieren",(d,w)->accept(edit.getText().toString())).show();
    }
    private void copyCode(String value){
        if(value==null)return;
        android.content.ClipboardManager clipboard=(android.content.ClipboardManager)host.getSystemService(Activity.CLIPBOARD_SERVICE);
        if(clipboard!=null)clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Brillen-QR-Code",value));
        Toast.makeText(host,"Gelesener Code kopiert",Toast.LENGTH_SHORT).show();
    }
    private void accept(String value){
        if(value!=null&&value.trim().startsWith("{")){importManualText(value);return;}
        try{VrProfile parsed=VrProfile.parse(value);config=prefs.importProfile(parsed,config);profile=parsed;optics=prefs.optics();render();Toast.makeText(host,"Brillenprofil übernommen",Toast.LENGTH_SHORT).show();return;}
        catch(IllegalArgumentException ignored){}
        java.net.URI link=VrProfileLink.candidate(value);
        if(link!=null){
            new AlertDialog.Builder(host).setTitle("Profil-Link erkannt")
                .setMessage("Der QR-Code enthält eine URL von "+link.getHost()+" statt direkter Brillendaten. Browsa kann nach deiner Zustimmung bis zu fünf HTTPS-Weiterleitungen prüfen, ohne die Website zu öffnen.\n\n"+value)
                .setNegativeButton("Abbrechen",null).setNeutralButton("Code kopieren",(d,w)->copyCode(value))
                .setPositiveButton("Profil auflösen",(d,w)->resolve(value)).show();return;
        }
        showUnrecognized(value,"Der QR-Code wurde gelesen, enthält aber kein unterstütztes Cardboard-Profil. Ein Foto des QR-Codes oder der kopierte Inhalt hilft bei der Fehlersuche.");
    }
    private void showUnrecognized(String value,String message){
        String shown=value==null?"":value.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ");
        if(shown.length()>1400)shown=shown.substring(0,1400)+"…";
        new AlertDialog.Builder(host).setTitle("Profil nicht erkannt").setMessage(message+"\n\nGelesener Inhalt:\n"+shown)
            .setNeutralButton("Code kopieren",(d,w)->copyCode(value)).setPositiveButton("OK",null).show();
    }
    private void resolve(String link){
        Toast.makeText(host,"Brillenprofil wird aufgelöst …",Toast.LENGTH_SHORT).show();
        new Thread(()->{final String resolved=VrProfileLink.resolve(link);host.runOnUiThread(()->{
            if(destroyed||host.isFinishing())return;
            if(resolved!=null)accept(resolved);
            else showUnrecognized(link,"Kein direktes Brillenprofil gefunden. Der Link ist möglicherweise abgelaufen oder verweist nur auf eine Herstellerseite. Verwende ein Standardprofil nur, wenn es zu deiner Brille passt, oder die manuelle Kalibrierung.");
        });},"vr-profile-link").start();
    }
    boolean handleResult(int request,int result,Intent data){
        if(request!=QR&&request!=MANUAL_FILE)return false;
        externalPending=false;
        if(!destroyed&&result==Activity.RESULT_OK&&data!=null){if(request==QR)accept(data.getStringExtra("qr"));else if(data.getData()!=null)readManualFile(data.getData());}
        return true;
    }
}
