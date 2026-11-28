package com.ecora.downloader;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Very quiet, system-adaptive neutral backdrop, without a colored wash or a white halo. */
final class LiquidBackdrop extends Drawable {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF area=new RectF();
    private final boolean dark;
    private Shader base,ambient;
    LiquidBackdrop(boolean dark){this.dark=dark;}
    @Override protected void onBoundsChange(Rect bounds){
        area.set(bounds);float w=area.width(),h=area.height(),x=area.left,y=area.top;
        if(w<=0||h<=0){base=null;ambient=null;return;}
        base=new LinearGradient(x,y,x+w,y+h,dark?
            new int[]{0xff151517,0xff19191c,0xff121214}:new int[]{0xfff5f5f7,0xffededf0,0xfff7f7f8},
            new float[]{0,.56f,1},Shader.TileMode.CLAMP);
        ambient=new RadialGradient(x+w*.84f,y+h*.18f,Math.max(w,h)*.58f,
            dark?new int[]{0x162f3541,0x002f3541}:new int[]{0x1794a0b0,0x0094a0b0},null,Shader.TileMode.CLAMP);
    }
    @Override public void draw(Canvas canvas){
        if(base==null)return;paint.setShader(base);canvas.drawRect(area,paint);paint.setShader(ambient);canvas.drawRect(area,paint);
    }
    @Override public void setAlpha(int value){paint.setAlpha(value);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.OPAQUE;}
}
