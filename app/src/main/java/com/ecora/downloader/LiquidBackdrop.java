package com.ecora.downloader;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Cached, multi-layer ice-blue ambience. No wallpaper capture or per-frame bitmap. */
final class LiquidBackdrop extends Drawable {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF area=new RectF();
    private Shader base,halo,blue,light;
    @Override protected void onBoundsChange(Rect b){
        area.set(b);float w=area.width(),h=area.height(),x=area.left,y=area.top;
        if(w<=0||h<=0)return;
        float r=Math.max(w,h);
        base=new LinearGradient(x,y,x+w,y+h,new int[]{0xffd8eafa,0xffb7d1ee,0xffd5e6f8},new float[]{0,.52f,1},Shader.TileMode.CLAMP);
        halo=new RadialGradient(x+w*.13f,y+h*.18f,r*.66f,new int[]{0xcaffffff,0x00ffffff},null,Shader.TileMode.CLAMP);
        blue=new RadialGradient(x+w*.97f,y+h*.41f,r*.60f,new int[]{0x6880b7ec,0x0080b7ec},null,Shader.TileMode.CLAMP);
        light=new RadialGradient(x+w*.65f,y+h*.83f,r*.46f,new int[]{0xb5f7fcff,0x00f7fcff},null,Shader.TileMode.CLAMP);
    }
    @Override public void draw(Canvas canvas){if(base==null)return;paint.setShader(base);canvas.drawRect(area,paint);paint.setShader(halo);canvas.drawRect(area,paint);paint.setShader(blue);canvas.drawRect(area,paint);paint.setShader(light);canvas.drawRect(area,paint);}
    @Override public void setAlpha(int value){paint.setAlpha(value);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
