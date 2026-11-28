package com.ecora.downloader;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.StateListAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewTreeObserver;
import android.graphics.PointF;
import android.view.animation.DecelerateInterpolator;
import java.util.WeakHashMap;

/** Small, interruptible UI transitions. Never intercepts gestures or changes content layout. */
final class BrowserChromeMotion {
    private final WeakHashMap<View,Boolean> targets=new WeakHashMap<>();
    private final WeakHashMap<View,Integer> revealTokens=new WeakHashMap<>();
    private int sequence;
    static PointF origin(View source){
        if(source==null||!source.isShown()||source.getWidth()==0||source.getHeight()==0)return null;
        int[] xy=new int[2];source.getLocationOnScreen(xy);
        return new PointF(xy[0]+source.getWidth()*.5f,xy[1]+source.getHeight()*.5f);
    }
    private static void pivot(View target,PointF from){
        int[] xy=new int[2];target.getLocationOnScreen(xy);
        target.setPivotX(from.x-xy[0]);target.setPivotY(from.y-xy[1]);
    }
    void resetReveal(View v){
        if(v==null)return;
        revealTokens.remove(v);v.animate().cancel();v.setScaleX(1);v.setScaleY(1);v.setAlpha(1f);
        v.setTranslationX(0);v.setTranslationY(0);v.setPivotX(v.getWidth()*.5f);v.setPivotY(v.getHeight()*.5f);
    }
    private boolean current(View target,int token){
        Integer value=revealTokens.get(target);return value!=null&&value==token;
    }
    /** Prepare before the first frame, then grow from the exact source position. */
    void reveal(View target,PointF from,boolean animate){
        resetReveal(target);
        if(target==null||from==null||!animate||!ValueAnimator.areAnimatorsEnabled())return;
        final int token=++sequence;revealTokens.put(target,token);
        target.setAlpha(0f);
        ViewTreeObserver observer=target.getViewTreeObserver();
        observer.addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                if(target.getViewTreeObserver().isAlive())target.getViewTreeObserver().removeOnPreDrawListener(this);
                if(!current(target,token)||!target.isShown())return true;
                pivot(target,from);target.setScaleX(.12f);target.setScaleY(.12f);target.setAlpha(.2f);
                target.animate().scaleX(1).scaleY(1).alpha(1).setDuration(235)
                    .setInterpolator(new DecelerateInterpolator(1.6f))
                    .withEndAction(()->{if(current(target,token))resetReveal(target);}).start();
                return true;
            }
        });
        target.invalidate();
    }
    void unfold(View target,boolean show,PointF from,boolean animate){
        if(target==null)return;
        Boolean previous=targets.put(target,show);
        if(!animate||from==null||!ValueAnimator.areAnimatorsEnabled()){
            resetReveal(target);target.setVisibility(show?View.VISIBLE:View.GONE);return;
        }
        if(previous!=null&&previous==show)return;
        if(show){target.setVisibility(View.VISIBLE);reveal(target,from,true);return;}
        resetReveal(target);
        if(target.getVisibility()!=View.VISIBLE){target.setVisibility(View.GONE);return;}
        pivot(target,from);final int token=++sequence;revealTokens.put(target,token);
        target.animate().scaleX(.10f).scaleY(.10f).alpha(0).setDuration(150)
            .setInterpolator(new DecelerateInterpolator(1.3f))
            .withEndAction(()->{if(current(target,token)){resetReveal(target);target.setVisibility(View.GONE);}}).start();
    }
    void visible(View v,boolean show,float offset,boolean animate){
        if(v==null)return;
        Boolean previous=targets.put(v,show);
        if(!animate||!ValueAnimator.areAnimatorsEnabled()){
            v.animate().cancel();finish(v,show);return;
        }
        if(previous!=null&&previous==show)return;
        if(previous==null&&((v.getVisibility()==View.VISIBLE)==show)){finish(v,show);return;}
        v.animate().cancel();
        if(show&&v.getVisibility()!=View.VISIBLE){
            v.setAlpha(0f);v.setTranslationY(offset);v.setVisibility(View.VISIBLE);
        }
        if(!show&&v.getVisibility()!=View.VISIBLE){finish(v,false);return;}
        v.animate().alpha(show?1f:0f).translationY(show?0f:offset)
            .setDuration(show?145:110).setInterpolator(new DecelerateInterpolator(1.6f))
            .withEndAction(()->{Boolean current=targets.get(v);if(current!=null&&current==show)finish(v,show);}).start();
    }
    private static void finish(View v,boolean show){
        v.setVisibility(show?View.VISIBLE:View.GONE);v.setAlpha(1f);v.setTranslationY(0f);
    }
    static void press(View v){
        StateListAnimator state=new StateListAnimator();
        state.addState(new int[]{android.R.attr.state_enabled,android.R.attr.state_pressed},scale(v,.96f,75));
        state.addState(new int[]{},scale(v,1f,115));
        v.setStateListAnimator(state);
    }
    private static AnimatorSet scale(View v,float scale,long millis){
        AnimatorSet a=new AnimatorSet();
        a.playTogether(ObjectAnimator.ofFloat(v,View.SCALE_X,scale),ObjectAnimator.ofFloat(v,View.SCALE_Y,scale));
        a.setDuration(millis);a.setInterpolator(new DecelerateInterpolator(1.5f));return a;
    }
}
