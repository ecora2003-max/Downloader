package com.ecora.downloader;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.view.animation.LinearInterpolator;
import android.widget.LinearLayout;

/** Paint a single independently moving glass focus bubble behind the actual buttons. */
final class FocusSegment extends LinearLayout {
    private final Drawable focus;
    private ValueAnimator animator;
    private float position,scaleX=1,scaleY=1,contact=0;
    private int selected=-1;
    FocusSegment(Context context,Drawable focus){
        super(context);this.focus=focus;setOrientation(HORIZONTAL);setWillNotDraw(false);
    }
    float position(){return position;}
    void select(int index,boolean animated){
        if(selected==index)return;
        selectFrom(selected<0?index:position,index,animated&&selected>=0);
    }
    void selectFrom(float from,int index,boolean animated){
        if(animator!=null){animator.cancel();animator=null;}
        selected=index;position=from;scaleX=scaleY=1;contact=0;
        if(!animated||!ValueAnimator.areAnimatorsEnabled()||Math.abs(from-index)<.001f){
            position=index;invalidate();return;
        }
        animator=ValueAnimator.ofFloat(0,1);animator.setDuration(285);animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a->{
            FocusMotion.Frame f=FocusMotion.frame(from,index,(Float)a.getAnimatedValue());
            position=f.position;scaleX=f.scaleX;scaleY=f.scaleY;contact=f.contact;invalidate();
        });
        animator.start();invalidate();
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        int count=getChildCount();
        if(selected<0||count==0)return;
        float left=getPaddingLeft(),right=getWidth()-getPaddingRight();
        float top=getPaddingTop(),bottom=getHeight()-getPaddingBottom();
        if(right<=left||bottom<=top)return;
        float width=(right-left)/count,center=left+(position+.5f+contact)*width;
        float halfWidth=width*.5f*scaleX,halfHeight=(bottom-top)*.5f*scaleY;
        float cy=(bottom+top)*.5f;
        int saved=canvas.save();
        canvas.clipRect(0,0,getWidth(),getHeight());
        focus.setBounds(Math.round(center-halfWidth),Math.round(cy-halfHeight),Math.round(center+halfWidth),Math.round(cy+halfHeight));
        focus.draw(canvas);canvas.restoreToCount(saved);
    }
    @Override protected void onDetachedFromWindow(){
        if(animator!=null){animator.cancel();animator=null;}
        if(selected>=0)position=selected;scaleX=scaleY=1;contact=0;
        super.onDetachedFromWindow();
    }
}
