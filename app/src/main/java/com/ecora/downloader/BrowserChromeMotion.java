package com.ecora.downloader;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.StateListAnimator;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import java.util.WeakHashMap;

/** Small, interruptible UI transitions. Never intercepts gestures or changes content layout. */
final class BrowserChromeMotion {
    private final WeakHashMap<View,Boolean> targets=new WeakHashMap<>();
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
