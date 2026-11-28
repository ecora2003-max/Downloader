package com.ecora.downloader;

/** One bounded scroll step; does not emulate a click or move an inactive page. */
final class VrScrollPolicy {
    static final float STEP_FRACTION=.20f;
    static final int ANIMATION_MS=180;
    static int step(int direction,int viewport){
        if(direction==0||viewport<=0)return 0;
        return (direction<0?-1:1)*Math.max(1,Math.round(viewport*STEP_FRACTION));
    }
    /** Fallback for pages that scroll inside a DOM container rather than the root WebView. */
    static String webFallback(int direction){
        int sign=Integer.signum(direction);
        return "(function(d){if(!d)return false;try{"+
            "function move(e){if(!e||e.clientHeight<=0)return false;"+
            "var max=e.scrollHeight-e.clientHeight,top=e.scrollTop;"+
            "if(max<=1||(d>0?top>=max-1:top<=0))return false;"+
            "var by=d*Math.max(1,Math.round(e.clientHeight*"+STEP_FRACTION+"));"+
            "try{e.scrollBy({top:by,behavior:'smooth'});}catch(err){e.scrollTop=top+by;}return true;}"+
            "function scrollDoc(doc,depth){var w=doc.defaultView;if(!w||depth>3)return false;"+
            "var root=doc.scrollingElement||doc.documentElement||doc.body;"+
            "if(move(root))return true;"+
            "var width=w.innerWidth,height=w.innerHeight;if(width<1||height<1)return false;"+
            "var samples=[.5,.7,.3];for(var i=0;i<samples.length;i++){"+
            "var e=doc.elementFromPoint(width*.5,height*samples[i]);"+
            "while(e&&e!==root){"+
            "if(e.tagName==='IFRAME'){try{if(e.contentDocument&&scrollDoc(e.contentDocument,depth+1))return true;}catch(err){}}"+
            "var overflow=w.getComputedStyle(e).overflowY;"+
            "if(/^(auto|scroll|overlay)$/.test(overflow)&&move(e))return true;"+
            "e=e.parentElement||(e.getRootNode&&e.getRootNode().host)||null;}}return false;}"+
            "return scrollDoc(document,0);}catch(err){return false;}})("+sign+")";
    }
    static int anchor(long id,int fallback,long[] ids){
        if(ids.length==0)return -1;
        for(int i=0;i<ids.length;i++)if(ids[i]==id)return i;
        return Math.max(0,Math.min(ids.length-1,fallback));
    }
}
