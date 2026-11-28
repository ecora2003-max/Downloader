package com.ecora.downloader;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.os.BatteryManager;
import android.os.Build;
import android.media.AudioManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.net.wifi.SupplicantState;
import android.provider.Settings;
import android.telephony.TelephonyManager;
import android.telephony.SignalStrength;
import android.widget.LinearLayout;
import android.widget.ImageView;
import android.view.View;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextClock;
import android.widget.TextView;

/** App-owned status information. Only ordinary public device-state APIs; no notification access. */
final class BrowserStatusOverlay extends FrameLayout {
    private final TextClock clock;
    private final ImageView battery;
    private final LinearLayout right;
    private final Indicator mute,cell,wifi;
    private final WifiManager wifiManager;
    private final TelephonyManager telephony;
    private final AudioManager audio;
    private final Runnable systemRefresh=new Runnable(){
        @Override public void run(){
            if(!registered)return;
            if(isShown()&&hasWindowFocus())refreshSystemState();
            postDelayed(this,1000);
        }
    };
    private final BatteryGlyph glyph;
    private boolean registered;
    private int ink=Color.TRANSPARENT;
    private final BroadcastReceiver batteryReceiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){
            if(Intent.ACTION_BATTERY_CHANGED.equals(i.getAction()))readBattery(i);
            else if(isShown())refreshSystemState();
        }
    };
    BrowserStatusOverlay(Context context){
        super(context);setClickable(false);setFocusable(false);setClipChildren(false);
        clock=new TextClock(context);
        clock.setFormat24Hour("HH:mm");clock.setFormat12Hour("h:mm");
        clock.setTextSize(14);clock.setGravity(Gravity.CENTER_VERTICAL);clock.setIncludeFontPadding(false);
        clock.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);
        right=new LinearLayout(context);right.setOrientation(LinearLayout.HORIZONTAL);right.setGravity(Gravity.CENTER_VERTICAL);
        mute=new Indicator(context,0);cell=new Indicator(context,1);wifi=new Indicator(context,2);
        for(Indicator indicator:new Indicator[]{mute,cell,wifi}){
            LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(15),dp(15));
            ip.rightMargin=dp(2);right.addView(indicator,ip);indicator.setVisibility(GONE);
        }
        battery=new ImageView(context);battery.setScaleType(ImageView.ScaleType.FIT_CENTER);
        glyph=new BatteryGlyph(dp(30),dp(16));
        battery.setImageDrawable(glyph);battery.setVisibility(INVISIBLE);
        right.addView(battery,new LinearLayout.LayoutParams(dp(30),dp(16)));
        addView(clock,new FrameLayout.LayoutParams(-2,dp(28),Gravity.TOP|Gravity.LEFT));
        addView(right,new FrameLayout.LayoutParams(-2,dp(28),Gravity.TOP|Gravity.RIGHT));
        wifiManager=(WifiManager)context.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
        telephony=(TelephonyManager)context.getSystemService(Context.TELEPHONY_SERVICE);
        audio=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
        setInk(Color.WHITE);
    }
    int clockWidth(){return (int)Math.ceil(clock.getPaint().measureText("88:88"));}
    int rightWidth(){return dp(81);}
    void position(int safeLeft,int safeRight,int edge,int centerY){
        int top=Math.max(0,centerY-dp(14));
        for(View v:new View[]{clock,right}){
            FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)v.getLayoutParams();
            int l=v==clock?safeLeft+edge:0,r=v==right?safeRight+edge:0;
            if(p.leftMargin!=l||p.rightMargin!=r||p.topMargin!=top){p.setMargins(l,top,r,0);v.setLayoutParams(p);}
        }
        if(getLayoutParams()!=null){
            int height=top+dp(28);
            android.view.ViewGroup.LayoutParams p=getLayoutParams();
            if(p.height!=height){p.height=height;setLayoutParams(p);}
        }
    }
    void setInk(int value){
        if(ink==value)return;
        ink=value;
        clock.setTextColor(value);clock.setShadowLayer(dp(1),0,0,value==Color.WHITE?0x70000000:0x70ffffff);
        for(Indicator indicator:new Indicator[]{mute,cell,wifi})indicator.invalidate();
        glyph.ink=value;glyph.invalidateSelf();
    }
    private void refreshSystemState(){
        int ringer=-1,mobile=-1,wlan=-1;
        try{if(audio!=null){
            int mode=audio.getRingerMode();
            if(mode==AudioManager.RINGER_MODE_SILENT||mode==AudioManager.RINGER_MODE_VIBRATE)ringer=mode;
        }}catch(RuntimeException ignored){}
        try{if(wifiManager!=null){
            WifiInfo info=wifiManager.getConnectionInfo();
            if(info!=null&&info.getSupplicantState()==SupplicantState.COMPLETED&&info.getRssi()>-127)
                wlan=WifiManager.calculateSignalLevel(info.getRssi(),5);
        }}catch(RuntimeException ignored){}
        try{if(Build.VERSION.SDK_INT>=28&&telephony!=null&&
                Settings.Global.getInt(getContext().getContentResolver(),Settings.Global.AIRPLANE_MODE_ON,0)==0&&
                telephony.getSimState()!=TelephonyManager.SIM_STATE_ABSENT){
            SignalStrength strength=telephony.getSignalStrength();
            if(strength!=null)mobile=strength.getLevel();
        }}catch(RuntimeException ignored){}
        mute.level(ringer,ringer==AudioManager.RINGER_MODE_VIBRATE?"Vibrationsmodus":"Lautlos");
        cell.level(mobile,"Mobilfunksignal "+mobile+" von 4");
        wifi.level(wlan,"WLAN-Signal "+wlan+" von 4");
    }
    private final class Indicator extends View {
        private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int kind;
        private int value=-1;
        Indicator(Context c,int kind){super(c);this.kind=kind;setClickable(false);setFocusable(false);}
        void level(int next,String description){
            if(value==next)return;
            value=next;setVisibility(next<0?GONE:VISIBLE);setContentDescription(next<0?null:description);invalidate();
        }
        @Override protected void onDraw(Canvas canvas){
            if(value<0)return;
            canvas.save();canvas.scale(getWidth()/16f,getHeight()/16f);
            paint.setColor(ink);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            if(kind==0){
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.5f);
                if(value==AudioManager.RINGER_MODE_VIBRATE){
                    canvas.drawRoundRect(5,3,11,13,1,1,paint);
                    canvas.drawLine(2,5,2,11,paint);canvas.drawLine(14,5,14,11,paint);
                }else{
                    android.graphics.Path bell=new android.graphics.Path();bell.moveTo(4,11);bell.lineTo(5,9);bell.lineTo(5,6);bell.quadTo(5,3,8,3);bell.quadTo(11,3,11,6);bell.lineTo(11,9);bell.lineTo(12,11);bell.close();canvas.drawPath(bell,paint);
                    canvas.drawLine(7,13,9,13,paint);canvas.drawLine(2,2,14,14,paint);
                }
            }else if(kind==1){
                paint.setStyle(Paint.Style.FILL);
                for(int i=0;i<4;i++){paint.setColor(LiquidPalette.withAlpha(ink,i<value?255:78));canvas.drawRoundRect(1+i*3.6f,13-(i+1)*2.7f,3.6f+i*3.6f,13,1,1,paint);}
            }else{
                paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.7f);
                // Three ascending arcs and the dot; dim segments above the reported level.
                for(int i=0;i<3;i++){
                    float radius=4+3*i;paint.setColor(LiquidPalette.withAlpha(ink,value>=i+2?255:78));
                    canvas.drawArc(8-radius,13-radius,8+radius,13+radius,225,90,false,paint);
                }
                paint.setStyle(Paint.Style.FILL);paint.setColor(LiquidPalette.withAlpha(ink,value>0?255:78));canvas.drawCircle(8,13,1.15f,paint);
            }
            canvas.restore();
        }
    }
    private void readBattery(Intent i){
        if(i==null)return;
        int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,0);
        if(level<0||scale<=0){battery.setVisibility(INVISIBLE);return;}
        int percent=BrowserChromePolicy.batteryPercent(level,scale);
        int status=i.getIntExtra(BatteryManager.EXTRA_STATUS,0);
        boolean charging=status==BatteryManager.BATTERY_STATUS_CHARGING||status==BatteryManager.BATTERY_STATUS_FULL;
        glyph.percent=percent;glyph.charging=charging;glyph.ink=ink;glyph.invalidateSelf();
        battery.setContentDescription("Akku "+percent+" Prozent"+(charging?", wird geladen":""));
        battery.setVisibility(VISIBLE);
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(!registered){
            IntentFilter filter=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            filter.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
            filter.addAction(WifiManager.RSSI_CHANGED_ACTION);
            filter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
            filter.addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED);
            Intent sticky=Build.VERSION.SDK_INT>=33?getContext().registerReceiver(batteryReceiver,filter,Context.RECEIVER_NOT_EXPORTED):getContext().registerReceiver(batteryReceiver,filter);
            registered=true;
            if(sticky!=null&&Intent.ACTION_BATTERY_CHANGED.equals(sticky.getAction()))readBattery(sticky);
            else readBattery(getContext().registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
            refreshSystemState();removeCallbacks(systemRefresh);postDelayed(systemRefresh,1000);
        }
    }
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(systemRefresh);
        if(registered){getContext().unregisterReceiver(batteryReceiver);registered=false;}
        super.onDetachedFromWindow();
    }
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private static final class BatteryGlyph extends Drawable {
        final int width,height;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        int ink=Color.WHITE,percent;boolean charging;
        BatteryGlyph(int w,int h){width=w;height=h;}
        @Override public int getIntrinsicWidth(){return width;}
        @Override public int getIntrinsicHeight(){return height;}
        @Override public void draw(Canvas c){
            c.save();c.translate(getBounds().left,getBounds().top);
            c.scale(getBounds().width()/30f,getBounds().height()/16f);
            int body=charging?0xff43c969:percent<=15?0xffed655e:ink;
            // A compact battery with its live percentage inside, leaving room for network icons.
            p.setColor(body);p.setStyle(Paint.Style.FILL);
            c.drawRoundRect(.5f,2.4f,24.7f,13.6f,3.5f,3.5f,p);
            c.drawRoundRect(25.5f,5.8f,27f,10.2f,.7f,.7f,p);
            p.setColor(charging||ink==Color.WHITE||percent<=15?0xff191919:Color.WHITE);
            p.setTextAlign(Paint.Align.CENTER);p.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);p.setTextSize(9.8f);
            c.drawText(String.valueOf(percent),12.6f,11.3f,p);
            if(charging){
                p.setColor(ink);android.graphics.Path bolt=new android.graphics.Path();
                bolt.moveTo(29.4f,3);bolt.lineTo(25.8f,8.7f);bolt.lineTo(28.1f,8.7f);bolt.lineTo(26.9f,14);
                bolt.lineTo(30,7);bolt.lineTo(27.9f,7);bolt.close();c.drawPath(bolt,p);
            }
            c.restore();
        }
        @Override public void setAlpha(int a){p.setAlpha(a);}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
