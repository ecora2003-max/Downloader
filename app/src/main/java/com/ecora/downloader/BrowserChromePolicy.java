package com.ecora.downloader;

/** Pure policies shared by the actual UI and regression tests. */
final class BrowserChromePolicy {
    /** Inline playback is not fullscreen and must never suppress the cast controls. */
    static boolean hideStatusForVideo(boolean fullscreen,boolean localPlayerPlaying){
        return fullscreen||localPlayerPlaying;
    }
    static boolean showStatus(boolean vr,boolean statusHidden){return !vr&&!statusHidden;}
    static boolean showCounters(boolean statusHidden,boolean browser,boolean overview,boolean collapsed){
        return showCounters(statusHidden,browser,overview,collapsed,false);
    }
    static boolean showCounters(boolean statusHidden,boolean browser,boolean overview,boolean collapsed,boolean inlinePlaying){
        return !statusHidden&&browser&&!overview&&(!collapsed||inlinePlaying);
    }
    static boolean showStatusGradient(boolean vr,boolean playing,boolean browser,boolean overview){
        return !vr&&!playing&&browser&&!overview;
    }
    static final float TAB_CARD_OPACITY=.80f;
    static final int TAB_PREVIEW_GAP_DP=8;
    static int tabOverviewHeadingOffsetDp(int screenHeightDp){
        return Math.max(12,Math.min(36,Math.round(screenHeightDp*.036f)));
    }
    static int tabOverviewGridGapDp(int screenHeightDp){
        return Math.max(20,Math.min(38,Math.round(screenHeightDp*.040f)));
    }
    static int tabOverviewHeaderHeight(int closeHeight,int headingOffset,int headingHeight){
        return Math.max(closeHeight,headingOffset+headingHeight);
    }
    static int tabCardTopRowHeight(int closeHeight,int titleHeight){return Math.max(closeHeight,titleHeight);}
    // The nested thumbnail retains the old viewport aspect ratio, with its own inner margin.
    static int tabCardHeight(int width,int horizontalPadding,int headerHeight,int maxPreview){
        int previewWidth=Math.max(1,width-horizontalPadding);
        return headerHeight+Math.max(1,Math.min(maxPreview,Math.round(previewWidth*1.32f)));
    }
    static int menuWidth(int available,int preferred,int horizontalMargin){
        return Math.max(0,Math.min(preferred,available-2*horizontalMargin));
    }
    static float pointerTip(float buttonCenter,float bubbleLeft,float width){
        return Math.max(0,Math.min(width,buttonCenter-bubbleLeft));
    }
    // The sole bottom swipe target is an existing tab, never a media destination.
    static boolean allowWebTabSwipe(boolean browser,boolean addressFocused,boolean overlayOpen,int tabCount,boolean overAddress){
        return browser&&!addressFocused&&!overlayOpen&&tabCount>1&&overAddress;
    }
    static int libraryTop(int reservedTop,int islandTop,int islandHeight,int gap){
        return Math.max(reservedTop,islandTop+islandHeight)+gap;
    }
    static float notchPointer(int islandLeft,int islandWidth,int counterWidth,int bubbleLeft,int bubbleWidth,boolean left){
        float center=left?islandLeft+counterWidth*.5f:islandLeft+islandWidth-counterWidth*.5f;
        return pointerTip(center,bubbleLeft,bubbleWidth);
    }
    static float toolPointer(int menuLeft,int buttonLeft,int buttonWidth,int bubbleLeft,int bubbleWidth){
        return pointerTip(menuLeft+buttonLeft+buttonWidth*.5f,bubbleLeft,bubbleWidth);
    }
    static int toolbarBottom(int systemBottom,int keyboardBottom,boolean editingAddress){
        return editingAddress?Math.max(systemBottom,keyboardBottom):systemBottom;
    }
    static boolean toolbarCovered(int systemBottom,int keyboardBottom,boolean editingAddress){
        return !editingAddress&&keyboardBottom>systemBottom;
    }
    static int diagonalHeadingInset(float glyphCenterY,float glyphCenterX){
        return Math.max(0,Math.round(glyphCenterY-glyphCenterX));
    }
    private static float unit(float progress){return Math.max(0,Math.min(1,progress));}
    static int dimChromeAlpha(float progress){return Math.round(255*(1-.42f*unit(progress)));}
    // Preserve the established notch shortcut opacity; keep the bottom tiles a little clearer.
    static float inactiveControlAlpha(float progress){return 1-.52f*unit(progress);}
    static float browserTileAlpha(float progress){return 1-.40f*unit(progress);}
    static float browserContentAlpha(float progress){return 1-.36f*unit(progress);}
    // Subtle material-only transparency; foreground content remains fully opaque.
    static final int NOTCH_SURFACE_ALPHA=218;
    static int protectionContentHeight(int viewport,int minimum){return Math.max(viewport,minimum);}
    static int protectionCardHeight(int bodyHeight,int otherHeight,int headerHeight,boolean expanded){
        return expanded?Math.max(headerHeight,bodyHeight-otherHeight):headerHeight;
    }
    /** Height budget for the two independent disclosure cards and their fixed siblings. */
    static int[] protectionCardHeights(int viewport,int other,int aHeader,int bHeader,
            int aDetails,int bDetails,boolean aOpen,boolean bOpen){
        int a=aHeader+(aOpen?aDetails:0),b=bHeader+(bOpen?bDetails:0);
        int free=Math.max(0,viewport-other-a-b);
        if(aOpen&&bOpen){a+=free/2;b+=free-free/2;}
        else if(aOpen)a+=free;
        else if(bOpen)b+=free;
        return new int[]{a,b,Math.max(viewport,other+a+b)};
    }
    // The protection center starts with neither disclosure expanded.
    static final int INITIAL_PROTECTION_DISCLOSURE=-1;
    static int toggleProtectionDisclosure(int current,int target){
        return current==target?-1:target;
    }
    static float protectionFocusProgress(float dimA,float dimB){return unit(dimA+dimB);}
    static float protectionInactiveAlpha(float progress){return protectionSurfaceAlpha(progress);}
    static float protectionSurfaceAlpha(float progress){return 1f-.45f*unit(progress);}
    static int protectionBlurStep(float progress){return browserBlurStep(.16f*unit(progress));}
    // Preserve the focused card's approximate composite opacity above the faded shell.
    static int protectionFocusedMaterialAlpha(float focus,float ownDim){
        final float original=92f/255f,outer=NOTCH_SURFACE_ALPHA/255f;
        float behind=outer*protectionSurfaceAlpha(focus);
        float compensated=1f-(1f-original)*(1f-outer)/(1f-behind);
        return Math.round(255f*(original+(compensated-original)*(1f-unit(ownDim))));
    }
    static float protectionClosingActionAlpha(float start,float progress){
        return start*(1f-unit(progress*2.5f));
    }
    static float protectionActionAlpha(float start,boolean expanded,float progress,
            int cardHeight,int safeHeight,int fadeDistance){
        float wanted=expanded?start+(1f-start)*unit((progress-.08f)/.80f)
            :protectionClosingActionAlpha(start,progress);
        // The footer moves with the bottom edge. Do not show its action in the heading.
        float room=unit((cardHeight-safeHeight)/(float)Math.max(1,fadeDistance));
        return Math.min(wanted,room);
    }
    static int disclosureFooterTop(int contentHeight,int actionHeight){
        return Math.max(0,contentHeight-actionHeight);
    }
    static int disclosureDetailsHeight(int contentHeight,int headingHeight,int actionHeight,int gap){
        return Math.max(0,disclosureFooterTop(contentHeight,actionHeight)-headingHeight-gap);
    }
    static float disclosureRotation(float from,boolean expanded,float progress){
        return from+((expanded?180f:0f)-from)*unit(progress);
    }
    static int foldHeight(int from,int to,float progress){
        return Math.round(from+(to-from)*unit(progress));
    }
    static int grantedOverlayHeight(int viewport,int maximum,int margin){return Math.max(0,Math.min(maximum,viewport-2*margin));}
    static float grantedBackdropAlpha(float progress){return 1-.55f*unit(progress);}
    // A restrained 4dp maximum, with enough cached steps for the short fade.
    static final int BROWSER_BLUR_STEPS=20;
    static int browserBlurStep(float progress){return Math.round(BROWSER_BLUR_STEPS*unit(progress));}
    static float browserBlurRadius(int step,float density){return 4f*density*unit(step/(float)BROWSER_BLUR_STEPS);}
    static int cameraHeight(int minHeight,int center,int top){return Math.max(minHeight,2*(center-top));}
    static int cameraBottomPadding(int height,int center,int top){return Math.max(0,height-2*(center-top));}
    /** Include the entire touch row, the clock/battery bounds and the safe camera inset. */
    static int statusBandHeight(int safeTop,int counterTop,int counterHeight,int statusCenter,int statusHalfHeight){
        return Math.max(safeTop,Math.max(counterTop+counterHeight,Math.max(0,statusCenter-statusHalfHeight)+2*statusHalfHeight));
    }
    /** Responsive status geometry in window pixels. Hit targets may extend below the visual band. */
    static final class StatusLayout {
        final int edge, statusCenter, counterCenter, counterLeft, side, gap, band;
        StatusLayout(int edge,int statusCenter,int counterCenter,int counterLeft,int side,int gap,int band){
            this.edge=edge;this.statusCenter=statusCenter;this.counterCenter=counterCenter;
            this.counterLeft=counterLeft;this.side=side;this.gap=gap;this.band=band;
        }
    }
    static StatusLayout statusLayout(int width,int safeLeft,int safeRight,int safeTop,
            int cameraLeft,int cameraRight,int cameraCenterY,int counterWidth,int clockWidth,int rightWidth,float density){
        int usable=Math.max(0,width-safeLeft-safeRight);
        int edge=Math.min(Math.round(usable*.064f),Math.round(40*density));
        int spacing=Math.round(4*density),halfVisual=Math.round(11*density),halfRow=Math.round(14*density);
        int side=Math.min(counterWidth,usable/2);
        int centerX=safeLeft+usable/2;
        boolean camera=cameraRight>cameraLeft;
        int cameraX=(cameraLeft+cameraRight)/2;
        boolean central=camera&&Math.abs(cameraX-centerX)<=usable*.07f
            &&cameraRight-cameraLeft<=usable*.16f;
        int statusCenter=Math.max(halfRow,safeTop/2);
        if(central)statusCenter=Math.max(halfRow,cameraCenterY);
        // Keep the outside groups clear of non-central cutouts and unusually wide camera areas.
        if(camera&&(!central||safeLeft+edge+clockWidth+spacing>cameraLeft
                ||width-safeRight-edge-rightWidth-spacing<cameraRight)){
            central=false;statusCenter=safeTop+halfRow;
        }
        int middle=central?cameraX:centerX;
        // Desired counter centres: about 38.5% and 61.5% of usable width.
        int offset=Math.round(usable*.115f);
        int gap=Math.max(0,2*offset-side);
        if(central)gap=Math.max(gap,cameraRight-cameraLeft+2*spacing);
        int left=middle-side-gap/2;
        boolean fits=left>=safeLeft+edge+clockWidth+spacing &&
            left+2*side+gap<=width-safeRight-edge-rightWidth-spacing;
        int counterCenter=statusCenter;
        if(!fits){
            // Only unusually narrow windows / large text use a second, centred counter row.
            counterCenter=Math.max(safeTop,statusCenter+halfVisual)+halfRow+spacing;
            gap=Math.max(0,Math.min(gap,usable-2*side));left=safeLeft+(usable-2*side-gap)/2;
        }
        int band=Math.max(safeTop,Math.max(statusCenter,counterCenter)+halfVisual);
        return new StatusLayout(edge,statusCenter,counterCenter,left,side,gap,band);
    }
    static boolean customStatusVisible(boolean vr,boolean playing,boolean nativeVisible){
        return showStatus(vr,playing)&&!nativeVisible;
    }
    static int reservedTop(boolean vr,boolean fullscreen,boolean playing,int safeTop,int bandHeight){
        // Fullscreen and VR use the uninterrupted canvas. Local-player playback
        // respects the physical cutout; inline browser playback reserves the status band.
        if(vr||fullscreen)return 0;
        return playing?safeTop:Math.max(safeTop,bandHeight);
    }
    static int batteryPercent(int level,int scale){return level<0||scale<=0?-1:Math.max(0,Math.min(100,Math.round(100f*level/scale)));}
}
