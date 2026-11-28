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
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextClock;
import android.widget.TextView;
import java.util.Locale;

/** App-owned status information. No overlay permission, polling or access to notifications. */
final class BrowserStatusOverlay extends FrameLayout {
    private final TextClock clock;
    private final TextView battery;
    private final BatteryGlyph glyph;
    private boolean registered;
    private int ink=Color.TRANSPARENT;
    private final BroadcastReceiver batteryReceiver=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent i){readBattery(i);}
    };
    BrowserStatusOverlay(Context context){
        super(context);setClickable(false);setFocusable(false);setClipChildren(false);
        clock=new TextClock(context);
        clock.setFormat24Hour("HH:mm");clock.setFormat12Hour("h:mm");
        clock.setTextSize(14);clock.setGravity(Gravity.CENTER_VERTICAL);clock.setIncludeFontPadding(false);
        clock.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);
        battery=new TextView(context);battery.setTextSize(12);battery.setGravity(Gravity.CENTER_VERTICAL);
        battery.setIncludeFontPadding(false);battery.setTypeface(android.graphics.Typeface.DEFAULT,android.graphics.Typeface.BOLD);
        battery.setCompoundDrawablePadding(dp(4));
        glyph=new BatteryGlyph(dp(25),dp(15));
        glyph.setBounds(0,0,glyph.getIntrinsicWidth(),glyph.getIntrinsicHeight());
        battery.setCompoundDrawables(null,null,glyph,null);battery.setVisibility(INVISIBLE);
        addView(clock,new FrameLayout.LayoutParams(-2,dp(32),Gravity.TOP|Gravity.LEFT));
        addView(battery,new FrameLayout.LayoutParams(-2,dp(32),Gravity.TOP|Gravity.RIGHT));
        setInk(Color.WHITE);
    }
    void position(int safeLeft,int safeRight,int centerY){
        int top=Math.max(0,centerY-dp(16));
        for(TextView v:new TextView[]{clock,battery}){
            FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)v.getLayoutParams();
            int l=v==clock?safeLeft+dp(16):0,r=v==battery?safeRight+dp(16):0;
            if(p.leftMargin!=l||p.rightMargin!=r||p.topMargin!=top){p.setMargins(l,top,r,0);v.setLayoutParams(p);}
        }
        if(getLayoutParams()!=null){
            int height=top+dp(32);
            android.view.ViewGroup.LayoutParams p=getLayoutParams();
            if(p.height!=height){p.height=height;setLayoutParams(p);}
        }
    }
    void setInk(int value){
        if(ink==value)return;
        ink=value;
        int shadow=value==Color.WHITE?0x70000000:0x70ffffff;
        for(TextView v:new TextView[]{clock,battery}){
            v.setTextColor(value);v.setShadowLayer(dp(1),0,0,shadow);
        }
        glyph.ink=value;glyph.invalidateSelf();
    }
    private void readBattery(Intent i){
        if(i==null)return;
        int level=i.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=i.getIntExtra(BatteryManager.EXTRA_SCALE,0);
        if(level<0||scale<=0){battery.setVisibility(INVISIBLE);return;}
        int percent=BrowserChromePolicy.batteryPercent(level,scale);
        int status=i.getIntExtra(BatteryManager.EXTRA_STATUS,0);
        boolean charging=status==BatteryManager.BATTERY_STATUS_CHARGING||status==BatteryManager.BATTERY_STATUS_FULL;
        glyph.percent=percent;glyph.charging=charging;glyph.ink=ink;glyph.invalidateSelf();
        battery.setText(String.format(Locale.ROOT,"%d%%",percent));
        battery.setContentDescription("Akku "+percent+" Prozent"+(charging?", wird geladen":""));
        battery.setVisibility(VISIBLE);
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(!registered){
            IntentFilter filter=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent sticky=Build.VERSION.SDK_INT>=33?getContext().registerReceiver(batteryReceiver,filter,Context.RECEIVER_NOT_EXPORTED):getContext().registerReceiver(batteryReceiver,filter);
            registered=true;readBattery(sticky);
        }
    }
    @Override protected void onDetachedFromWindow(){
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
            c.scale(getBounds().width()/25f,getBounds().height()/15f);
            p.setColor(ink);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.25f);
            c.drawRoundRect(.8f,2.2f,21.5f,12.8f,2f,2f,p);
            p.setStyle(Paint.Style.FILL);
            c.drawRoundRect(22.7f,5.5f,24.3f,9.5f,.8f,.8f,p);
            if(percent>0){p.setColor(percent<=15&&!charging?0xffed655e:ink);c.drawRoundRect(2.6f,4f,2.6f+17.1f*percent/100f,11f,1f,1f,p);}
            if(charging){
                p.setColor(ink==Color.WHITE?Color.BLACK:Color.WHITE);
                android.graphics.Path bolt=new android.graphics.Path();bolt.moveTo(12.5f,3.8f);bolt.lineTo(8.8f,8f);bolt.lineTo(11.1f,8f);bolt.lineTo(10.5f,11.5f);bolt.lineTo(14.5f,6.8f);bolt.lineTo(12.1f,6.8f);bolt.close();c.drawPath(bolt,p);
            }
            c.restore();
        }
        @Override public void setAlpha(int a){p.setAlpha(a);}
        @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
        @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    }
}
