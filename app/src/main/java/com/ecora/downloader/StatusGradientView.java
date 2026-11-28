package com.ecora.downloader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.View;

/** Opaque status band fading over the actual page, with no touch interception. */
final class StatusGradientView extends View {
    private final Paint paint=new Paint();
    private int color,band,fade;
    StatusGradientView(Context context){
        super(context);setClickable(false);setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void configure(int background,int reserved,int length){
        int next=background|0xff000000;
        if(color==next&&band==reserved&&fade==length)return;
        color=next;band=reserved;fade=length;
        invalidate();
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        if(band<=0)return;
        paint.setShader(null);paint.setColor(color);canvas.drawRect(0,0,getWidth(),Math.min(band,getHeight()),paint);
        if(fade>0&&getHeight()>band){
            paint.setShader(new LinearGradient(0,band,0,band+fade,
                new int[]{color,LiquidPalette.withAlpha(color,175),LiquidPalette.withAlpha(color,48),LiquidPalette.withAlpha(color,0)},
                new float[]{0,.29f,.72f,1},Shader.TileMode.CLAMP));
            canvas.drawRect(0,band,getWidth(),getHeight(),paint);paint.setShader(null);
        }
    }
}
