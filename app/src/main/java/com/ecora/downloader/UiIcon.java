package com.ecora.downloader;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;

/** Small original line icons with a common 24-unit grid. */
final class UiIcon extends Drawable {
    private final String name;
    private final int size;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    UiIcon(String name,int color,int size) {
        this.name=name;this.size=size;p.setColor(color);p.setStrokeWidth(1.8f);
        p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
        p.setStyle(Paint.Style.STROKE);setBounds(0,0,size,size);
    }
    private void path(Canvas c,float... points) {
        Path a=new Path();a.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)a.lineTo(points[i],points[i+1]);
        c.drawPath(a,p);
    }
    @Override public void draw(Canvas canvas) {
        canvas.save();canvas.translate(getBounds().left,getBounds().top);
        canvas.scale(getBounds().width()/24f,getBounds().height()/24f);
        switch(name) {
            case "back":path(canvas,14,5,7,12,14,19);path(canvas,7,12,21,12);break;
            case "forward":path(canvas,10,5,17,12,10,19);path(canvas,3,12,17,12);break;
            case "vr":canvas.drawRoundRect(2.5f,7,21.5f,18,3,3,p);canvas.drawCircle(7.5f,12.5f,2,p);canvas.drawCircle(16.5f,12.5f,2,p);path(canvas,10,17,12,14.5f,14,17);break;
            case "tabs":canvas.drawRoundRect(5,7,16,21,2,2,p);path(canvas,9,4,19,4,19,17);break;
            case "more":for(int y=5;y<=19;y+=7)canvas.drawCircle(12,y,1.2f,p);break;
            case "down":path(canvas,5,9,12,16,19,9);break;
            case "up":path(canvas,5,15,12,8,19,15);break;
            case "close":path(canvas,6,6,18,18);path(canvas,18,6,6,18);break;
            case "plus":path(canvas,12,5,12,19);path(canvas,5,12,19,12);break;
            case "shield":
                path(canvas,12,3,20,6,20,12,18,17,12,21,6,17,4,12,4,6,12,3);
                path(canvas,8,12,11,15,16,9);break;
            case "shield-off":
                path(canvas,12,3,20,6,20,12,18,17,12,21,6,17,4,12,4,6,12,3);
                path(canvas,8,8,16,16);path(canvas,16,8,8,16);break;
            case "shield-center":
                path(canvas,12,3,20,6,20,12,18,17,12,21,6,17,4,12,4,6,12,3);
                canvas.drawCircle(12,11.5f,2.5f,p);break;
            case "filter":case "filter-on":
                path(canvas,3,5,21,5,14,13,14,19,10,16,10,13,3,5);
                if(name.equals("filter-on"))path(canvas,16,17,18,19,22,15);break;
            case "desktop":canvas.drawRoundRect(3,3,21,16,2,2,p);path(canvas,12,16,12,21);path(canvas,7,21,17,21);break;
            case "cast":
                path(canvas,3,7,3,4,21,4,21,20,16,20);
                canvas.drawArc(-8,9,14,31,270,90,false,p);
                canvas.drawArc(-4,13,10,27,270,90,false,p);
                canvas.drawCircle(3,20,0.8f,p);break;
            case "film":
                canvas.drawRoundRect(3,4,21,20,2,2,p);path(canvas,7,4,7,20);path(canvas,17,4,17,20);
                for(int y=8;y<=16;y+=4){path(canvas,3,y,7,y);path(canvas,17,y,21,y);}break;
            case "bookmark":case "bookmark-filled":
                if(name.endsWith("filled"))p.setStyle(Paint.Style.FILL_AND_STROKE);
                path(canvas,6,4,18,4,18,21,12,16,6,21,6,4);p.setStyle(Paint.Style.STROKE);break;
            case "globe":
                canvas.drawCircle(12,12,9,p);canvas.drawOval(8,3,16,21,p);
                path(canvas,3,12,21,12);break;
            case "play":path(canvas,7,4,20,12,7,20,7,4);break;
            case "pause":canvas.drawRoundRect(7,5,10,19,1,1,p);canvas.drawRoundRect(14,5,17,19,1,1,p);break;
            case "fullscreen":path(canvas,4,9,4,4,9,4);path(canvas,15,4,20,4,20,9);path(canvas,20,15,20,20,15,20);path(canvas,9,20,4,20,4,15);break;
            case "minimize":path(canvas,4,9,9,9,9,4);path(canvas,15,4,15,9,20,9);path(canvas,20,15,15,15,15,20);path(canvas,9,20,9,15,4,15);break;
            case "download":path(canvas,12,3,12,15);path(canvas,7,10,12,15,17,10);path(canvas,4,17,4,21,20,21,20,17);break;
            case "refresh":canvas.drawArc(4,4,20,20,0,315,false,p);path(canvas,18,2,18,6.35f,13.6f,6.35f);break;
            case "file":path(canvas,6,3,14,3,19,8,19,21,6,21,6,3);path(canvas,14,3,14,8,19,8);break;
            default:canvas.drawCircle(12,12,8,p);
        }
        canvas.restore();
    }
    @Override public int getIntrinsicWidth(){return size;}
    @Override public int getIntrinsicHeight(){return size;}
    @Override public void setAlpha(int a){p.setAlpha(a);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
