package com.ecora.downloader;

/** Per-tab presentation policy; no change to the original mobile UA when desktop is disabled. */
final class BrowserDisplayPolicy {
    static String desktopUserAgent(String mobile) {
        if (mobile == null) return "";
        return mobile.replaceFirst("\\([^)]*Android[^)]*\\)", "(X11; Linux x86_64)")
            .replace(" Version/4.0", "").replace(" Mobile ", " ");
    }

    /** Preserve mobile layout declarations, but make pinch zoom available in both modes. */
    static String viewportScript(boolean desktop) {
        return "(function(){const desktop="+desktop+";const h=document.head;if(!h)return;"
            +"const key='__browsaViewportObserver';if(window[key]){window[key].disconnect();}"
            +"const selector='meta[name=viewport i]';"
            +"function update(){let metas=Array.from(h.querySelectorAll(selector));"
            +"if(!metas.length){const m=document.createElement('meta');m.name='viewport';"
            +"m.content=desktop?'width=1280':'width=device-width, initial-scale=1';h.appendChild(m);metas=[m];}"
            +"for(const m of metas){let parts=desktop?['width=1280']:(m.content||'').split(',')"
            +".map(s=>s.trim()).filter(s=>s&&!/^(user-scalable|maximum-scale|minimum-scale)\\s*=/i.test(s));"
            +"parts.push('minimum-scale=0.1','maximum-scale=10','user-scalable=yes');"
            +"const value=parts.join(', ');if(m.content!==value)m.content=value;}}"
            +"update();const observer=new MutationObserver(records=>{"
            +"if(records.some(r=>r.type==='attributes'?r.target.matches(selector):"
            +"Array.from(r.addedNodes).concat(Array.from(r.removedNodes)).some(n=>n.nodeType===1&&"
            +"(n.matches(selector)||n.querySelector(selector)))))update();});"
            +"observer.observe(h,{subtree:true,childList:true,attributes:true,attributeFilter:['content','name']});"
            +"window[key]=observer;})();";
    }
}
