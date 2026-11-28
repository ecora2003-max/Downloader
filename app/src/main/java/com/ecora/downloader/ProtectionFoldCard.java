package com.ecora.downloader;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** A fixed heading and a bottom-right action row, with a clipped content area in between. */
final class ProtectionFoldCard extends ViewGroup {
    private final int gap,chevronWidth;
    private View heading,details,actions;
    ProtectionFoldCard(Context context,int gap,int chevronWidth){
        super(context);this.gap=gap;this.chevronWidth=chevronWidth;
        setClipChildren(true);setClipToPadding(true);
    }
    void setSections(View heading,View details,View actions){
        this.heading=heading;this.details=details;this.actions=actions;
        addView(heading,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
        addView(details,new LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.MATCH_PARENT));
        addView(actions,new LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT));
    }
    private int exact(int size){return MeasureSpec.makeMeasureSpec(Math.max(0,size),MeasureSpec.EXACTLY);}
    @Override protected void onMeasure(int widthSpec,int heightSpec){
        int width=MeasureSpec.getSize(widthSpec),height=MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(width,height);
        if(heading==null)return;
        int w=Math.max(0,width-getPaddingLeft()-getPaddingRight());
        int h=Math.max(0,height-getPaddingTop()-getPaddingBottom());
        int freeHeight=MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED);
        actions.measure(exact(w),freeHeight);
        // The additional footer action is hidden when folded. Reserve only the
        // chevron's width so the title never reflows when the action fades in.
        heading.measure(exact(w-chevronWidth-gap),freeHeight);
        if(details.getVisibility()!=GONE){
            int detailHeight=BrowserChromePolicy.disclosureDetailsHeight(h,heading.getMeasuredHeight(),actions.getMeasuredHeight(),gap);
            details.measure(exact(w),exact(detailHeight));
        }
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        if(heading==null)return;
        int x=getPaddingLeft(),y=getPaddingTop();
        int w=Math.max(0,r-l-x-getPaddingRight());
        int h=Math.max(0,b-t-y-getPaddingBottom());
        int headerHeight=heading.getMeasuredHeight(),actionHeight=actions.getMeasuredHeight();
        int footerTop=y+BrowserChromePolicy.disclosureFooterTop(h,actionHeight);
        heading.layout(x,y,x+heading.getMeasuredWidth(),y+headerHeight);
        if(details.getVisibility()!=GONE){
            int detailsTop=y+headerHeight;
            int detailsHeight=BrowserChromePolicy.disclosureDetailsHeight(h,headerHeight,actionHeight,gap);
            details.layout(x,detailsTop,x+w,detailsTop+detailsHeight);
        }
        actions.layout(x+w-actions.getMeasuredWidth(),footerTop,x+w,footerTop+actionHeight);
    }
}
