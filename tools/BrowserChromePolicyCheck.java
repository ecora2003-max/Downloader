package com.ecora.downloader;
final class BrowserChromePolicyCheck {
    static int checks;
    static void check(boolean result){if(!result)throw new AssertionError("check "+checks);checks++;}
    public static void main(String[] args){
        // Browser inline playback does not enter the fullscreen/local-player status policy.
        boolean inlineHidden=BrowserChromePolicy.hideStatusForVideo(false,false);
        check(!inlineHidden);
        check(BrowserChromePolicy.showCounters(inlineHidden,true,false,false,true));
        check(BrowserChromePolicy.showCounters(inlineHidden,true,false,true,true));
        check(BrowserChromePolicy.showStatusGradient(false,inlineHidden,true,false));
        check(BrowserChromePolicy.reservedTop(false,false,inlineHidden,24,44)==44);
        check(BrowserChromePolicy.customStatusVisible(false,inlineHidden,false));
        check(!BrowserChromePolicy.showCounters(BrowserChromePolicy.hideStatusForVideo(true,false),true,false,true,true));
        check(!BrowserChromePolicy.showCounters(inlineHidden,true,true,false,true));
        check(BrowserChromePolicy.hideStatusForVideo(false,true));
        check(BrowserChromePolicy.showStatusGradient(false,false,true,false));
        check(!BrowserChromePolicy.showStatusGradient(true,false,true,false));
        check(!BrowserChromePolicy.showStatusGradient(false,true,true,false));
        check(!BrowserChromePolicy.showStatusGradient(false,false,false,false));
        check(!BrowserChromePolicy.showStatusGradient(false,false,true,true));
        check(BrowserChromePolicy.TAB_CARD_OPACITY==.80f);
        check(BrowserChromePolicy.tabOverviewHeadingOffsetDp(890)==32);
        check(BrowserChromePolicy.tabOverviewHeadingOffsetDp(250)==12);
        check(BrowserChromePolicy.tabOverviewHeadingOffsetDp(1200)==36);
        check(BrowserChromePolicy.tabOverviewGridGapDp(890)==36);
        check(BrowserChromePolicy.tabOverviewGridGapDp(300)==20);
        check(BrowserChromePolicy.tabOverviewGridGapDp(1200)==38);
        int offset=BrowserChromePolicy.tabOverviewHeadingOffsetDp(890);
        int headerHeight=BrowserChromePolicy.tabOverviewHeaderHeight(48,offset,40);
        check(headerHeight==72);
        check(offset+20-24==28); // Heading center is only 28dp below the X.
        check(headerHeight+BrowserChromePolicy.tabOverviewGridGapDp(890)==108);
        check(BrowserChromePolicy.tabOverviewHeaderHeight(48,12,40)==52);
        check(BrowserChromePolicy.tabCardTopRowHeight(44,24)==44);
        check(BrowserChromePolicy.tabCardTopRowHeight(44,56)==56);
        check(BrowserChromePolicy.tabCardHeight(180,16,2+8+BrowserChromePolicy.tabCardTopRowHeight(44,24)+BrowserChromePolicy.TAB_PREVIEW_GAP_DP,280)==278);
        check(BrowserChromePolicy.tabCardHeight(180,16,83,280)==299);
        check(BrowserChromePolicy.tabCardHeight(320,16,83,280)==363);
        check(BrowserChromePolicy.tabCardHeight(90,16,83,280)==181);
        check(BrowserChromePolicy.tabCardHeight(2,16,83,280)==84);
        check(BrowserChromePolicy.menuWidth(400,288,8)==288);
        check(BrowserChromePolicy.menuWidth(270,288,8)==254);
        check(BrowserChromePolicy.menuWidth(10,288,8)==0);
        check(BrowserChromePolicy.pointerTip(266,0,288)==266);
        check(BrowserChromePolicy.pointerTip(366,100,288)==266);
        check(BrowserChromePolicy.pointerTip(-2,0,288)==0);
        check(BrowserChromePolicy.pointerTip(300,0,288)==288);
        check(BrowserChromePolicy.showStatus(false,false));
        check(!BrowserChromePolicy.showStatus(true,false));
        check(!BrowserChromePolicy.showStatus(false,true));
        check(!BrowserChromePolicy.showStatus(true,true));
        check(BrowserChromePolicy.showCounters(false,true,false,false));
        check(!BrowserChromePolicy.showCounters(true,true,false,false));
        check(!BrowserChromePolicy.showCounters(false,false,false,false));
        check(!BrowserChromePolicy.showCounters(false,true,true,false));
        check(!BrowserChromePolicy.showCounters(false,true,false,true));
        for(int center:new int[]{8,14,17,24,35}){
            int top=Math.max(0,center-17),height=BrowserChromePolicy.cameraHeight(44,center,top);
            int pad=BrowserChromePolicy.cameraBottomPadding(height,center,top);
            check(height>=44);check(top+(height-pad)/2==center);check(pad>=0);
        }
        // No notch: one 44dp row, not a second system bar.
        check(BrowserChromePolicy.statusBandHeight(24,0,44,22,16)==44);
        // Central camera with the whole 44dp touch target reserved.
        check(BrowserChromePolicy.statusBandHeight(40,7,44,24,16)==51);
        // Side notch and narrow-screen two-row layout.
        check(BrowserChromePolicy.statusBandHeight(38,38,44,60,16)==82);
        check(BrowserChromePolicy.statusBandHeight(24,44,44,22,16)==88);
        check(BrowserChromePolicy.statusBandHeight(72,0,44,20,16)==72);
        check(BrowserChromePolicy.reservedTop(false,false,false,24,44)==44);
        check(BrowserChromePolicy.reservedTop(false,false,false,50,44)==50);
        check(BrowserChromePolicy.reservedTop(false,false,true,24,44)==24);
        check(BrowserChromePolicy.reservedTop(false,true,true,24,44)==0);
        check(BrowserChromePolicy.reservedTop(true,false,false,24,44)==0);
        check(BrowserChromePolicy.batteryPercent(94,100)==94);
        check(BrowserChromePolicy.batteryPercent(1,3)==33);
        check(BrowserChromePolicy.batteryPercent(2,3)==67);
        check(BrowserChromePolicy.batteryPercent(0,100)==0);
        check(BrowserChromePolicy.batteryPercent(101,100)==100);
        check(BrowserChromePolicy.batteryPercent(-1,100)==-1);
        check(BrowserChromePolicy.batteryPercent(50,0)==-1);
        check(BrowserChromePolicy.customStatusVisible(false,false,false));
        check(!BrowserChromePolicy.customStatusVisible(false,false,true));
        check(!BrowserChromePolicy.customStatusVisible(true,false,false));
        check(!BrowserChromePolicy.customStatusVisible(false,true,false));
        // Pixel-like centered cutout: the band ends at the visible content, not at 44dp.
        BrowserChromePolicy.StatusLayout pixel=BrowserChromePolicy.statusLayout(412,0,0,31,195,217,20,46,38,81,1);
        check(pixel.edge==26);check(pixel.statusCenter==20&&pixel.counterCenter==20);
        check(pixel.counterLeft+pixel.side<=195-4);check(pixel.counterLeft+pixel.side+pixel.gap>=217+4);
        check(pixel.band==31);check(pixel.band<44);
        // At twice the resolution all geometry scales in proportion.
        BrowserChromePolicy.StatusLayout twice=BrowserChromePolicy.statusLayout(824,0,0,62,390,434,40,92,76,162,2);
        check(Math.abs(twice.edge-2*pixel.edge)<=1);check(Math.abs(twice.counterLeft-2*pixel.counterLeft)<=2);
        check(twice.band==2*pixel.band);
        // Narrow screen: hit regions stay within window and independent of cutout / outer labels.
        BrowserChromePolicy.StatusLayout narrow=BrowserChromePolicy.statusLayout(280,0,0,30,130,150,16,46,40,81,1);
        check(narrow.counterCenter>narrow.statusCenter);
        check(narrow.counterLeft>=0&&narrow.counterLeft+2*narrow.side+narrow.gap<=280);
        BrowserChromePolicy.StatusLayout side=BrowserChromePolicy.statusLayout(412,0,0,32,10,36,20,46,38,81,1);
        check(side.statusCenter>32);check(side.band>side.statusCenter);
        // Popup top tip aligns with the actual right counter at any width.
        check(BrowserChromePolicy.notchPointer(140,132,46,8,396,false)==241);
        check(BrowserChromePolicy.notchPointer(280,264,92,16,792,false)==482);
        check(BrowserChromePolicy.notchPointer(140,132,46,8,396,true)==155);
        check(BrowserChromePolicy.notchPointer(280,264,92,16,792,true)==310);
        check(BrowserChromePolicy.libraryTop(31,0,44,2)==46);
        check(BrowserChromePolicy.libraryTop(65,0,44,2)==67);
        check(BrowserChromePolicy.dimChromeAlpha(0)==255);
        check(BrowserChromePolicy.dimChromeAlpha(1)==148);
        check(BrowserChromePolicy.dimChromeAlpha(.5f)>148&&BrowserChromePolicy.dimChromeAlpha(.5f)<255);
        check(BrowserChromePolicy.inactiveControlAlpha(0)==1f);
        check(Math.abs(BrowserChromePolicy.inactiveControlAlpha(1)-.48f)<.001f);
        check(BrowserChromePolicy.inactiveControlAlpha(-1)==1f);
        check(BrowserChromePolicy.inactiveControlAlpha(2)==BrowserChromePolicy.inactiveControlAlpha(1));
        float last=1;
        for(int i=0;i<=20;i++){
            float a=BrowserChromePolicy.inactiveControlAlpha(i/20f);
            check(a<=last&&a>=.47f);last=a;
        }
        check(BrowserChromePolicy.browserTileAlpha(0)==1f&&BrowserChromePolicy.browserContentAlpha(0)==1f);
        check(Math.abs(BrowserChromePolicy.browserTileAlpha(1)-.60f)<.001f);
        check(Math.abs(BrowserChromePolicy.browserContentAlpha(1)-.64f)<.001f);
        check(BrowserChromePolicy.browserTileAlpha(1)>BrowserChromePolicy.inactiveControlAlpha(1));
        check(BrowserChromePolicy.browserContentAlpha(.5f)<1f&&BrowserChromePolicy.browserContentAlpha(.5f)>BrowserChromePolicy.browserContentAlpha(1));
        check(BrowserChromePolicy.toolPointer(280,5,54,8,396)==304);
        check(BrowserChromePolicy.toolPointer(280,59,54,8,396)==358);
        check(BrowserChromePolicy.toolbarBottom(24,320,true)==320);
        check(BrowserChromePolicy.toolbarBottom(24,320,false)==24);
        check(BrowserChromePolicy.toolbarBottom(24,0,true)==24);
        check(BrowserChromePolicy.toolbarCovered(24,320,false));
        check(!BrowserChromePolicy.toolbarCovered(24,320,true));
        check(!BrowserChromePolicy.toolbarCovered(24,0,false));
        check(BrowserChromePolicy.diagonalHeadingInset(24.5f,14.5f)==10);
        check(BrowserChromePolicy.diagonalHeadingInset(49f,29f)==20);
        check(BrowserChromePolicy.diagonalHeadingInset(7f,8f)==0);
        check(BrowserChromePolicy.NOTCH_SURFACE_ALPHA==218);
        check(BrowserChromePolicy.NOTCH_SURFACE_ALPHA/255f>BrowserChromePolicy.browserTileAlpha(1));
        check(BrowserChromePolicy.NOTCH_SURFACE_ALPHA/255f>BrowserChromePolicy.inactiveControlAlpha(1));
        check(BrowserChromePolicy.protectionCardHeight(700,247,56,true)==453);
        check(BrowserChromePolicy.protectionCardHeight(700,247,56,false)==56);
        check(BrowserChromePolicy.protectionCardHeight(260,247,56,true)==56);
        check(BrowserChromePolicy.protectionCardHeight(420,247,56,true)==173);
        int[] cards=BrowserChromePolicy.protectionCardHeights(700,260,56,56,164,84,true,false);
        check(cards[0]==384&&cards[1]==56&&cards[2]==700);
        cards=BrowserChromePolicy.protectionCardHeights(700,260,56,56,164,84,false,true);
        check(cards[0]==56&&cards[1]==384&&cards[2]==700);
        cards=BrowserChromePolicy.protectionCardHeights(700,260,56,56,164,84,true,true);
        check(cards[0]==260&&cards[1]==180&&cards[2]==700);
        cards=BrowserChromePolicy.protectionCardHeights(340,260,56,56,164,84,true,true);
        check(cards[0]==220&&cards[1]==140&&cards[2]==620);
        cards=BrowserChromePolicy.protectionCardHeights(340,260,56,56,164,84,false,false);
        check(cards[0]==56&&cards[1]==56&&cards[2]==372);
        final int initial=BrowserChromePolicy.INITIAL_PROTECTION_DISCLOSURE;
        check(initial==-1);
        check(BrowserChromePolicy.toggleProtectionDisclosure(initial,0)==0);
        check(BrowserChromePolicy.toggleProtectionDisclosure(initial,1)==1);
        int[] initialCards=BrowserChromePolicy.protectionCardHeights(700,260,56,56,164,84,initial==0,initial==1);
        check(initialCards[0]==56&&initialCards[1]==56);
        check(BrowserChromePolicy.disclosureRotation(0f,initial==0,1f)==0f);
        check(BrowserChromePolicy.disclosureRotation(0f,initial==1,1f)==0f);
        check(BrowserChromePolicy.protectionActionAlpha(0f,initial==0,1f,56,100,24)==0f);
        check(BrowserChromePolicy.protectionActionAlpha(0f,initial==1,1f,56,100,24)==0f);
        check(BrowserChromePolicy.toggleProtectionDisclosure(0,1)==1);
        check(BrowserChromePolicy.toggleProtectionDisclosure(1,0)==0);
        check(BrowserChromePolicy.toggleProtectionDisclosure(0,0)==-1);
        check(BrowserChromePolicy.toggleProtectionDisclosure(1,1)==-1);
        check(BrowserChromePolicy.protectionInactiveAlpha(0f)==1f);
        check(Math.abs(BrowserChromePolicy.protectionInactiveAlpha(1f)-.55f)<.001f);
        check(BrowserChromePolicy.protectionInactiveAlpha(.5f)>BrowserChromePolicy.protectionInactiveAlpha(1f));
        check(BrowserChromePolicy.protectionBlurStep(0f)==0);
        check(BrowserChromePolicy.protectionBlurStep(1f)>0);
        check(BrowserChromePolicy.protectionBlurStep(1f)<BrowserChromePolicy.browserBlurStep(1f));
        check(BrowserChromePolicy.protectionFocusProgress(.35f,.65f)==1f);
        check(BrowserChromePolicy.protectionFocusProgress(0f,0f)==0f);
        check(BrowserChromePolicy.protectionFocusProgress(.4f,0f)==.4f);
        for(int i=0;i<=10;i++){
            float progress=i/10f;
            check(BrowserChromePolicy.protectionInactiveAlpha(progress)==BrowserChromePolicy.protectionSurfaceAlpha(progress));
        }
        check(BrowserChromePolicy.protectionSurfaceAlpha(0f)==1f);
        check(Math.abs(BrowserChromePolicy.protectionSurfaceAlpha(1f)-.55f)<.001f);
        check(BrowserChromePolicy.protectionBlurStep(1f)<=3);
        check(BrowserChromePolicy.protectionFocusedMaterialAlpha(0f,0f)==92);
        check(BrowserChromePolicy.protectionFocusedMaterialAlpha(1f,1f)==92);
        int focused=BrowserChromePolicy.protectionFocusedMaterialAlpha(1f,0f);
        check(focused>92&&focused<255);
        float before=1f-(1f-92f/255f)*(1f-BrowserChromePolicy.NOTCH_SURFACE_ALPHA/255f);
        float after=1f-(1f-focused/255f)*(1f-BrowserChromePolicy.NOTCH_SURFACE_ALPHA/255f*.55f);
        check(Math.abs(before-after)<.002f);
        check(BrowserChromePolicy.protectionClosingActionAlpha(1f,0f)==1f);
        check(BrowserChromePolicy.protectionClosingActionAlpha(1f,.2f)==.5f);
        check(BrowserChromePolicy.protectionClosingActionAlpha(1f,.4f)==0f);
        check(BrowserChromePolicy.protectionClosingActionAlpha(.6f,1f)==0f);
        check(BrowserChromePolicy.protectionActionAlpha(0f,true,0f,56,100,24)==0f);
        check(BrowserChromePolicy.protectionActionAlpha(0f,true,.3f,99,100,24)==0f);
        float earlyAction=BrowserChromePolicy.protectionActionAlpha(0f,true,.4f,132,100,24);
        check(earlyAction>0f&&earlyAction<1f);
        check(BrowserChromePolicy.protectionActionAlpha(0f,true,.9f,175,100,24)==1f);
        check(BrowserChromePolicy.protectionActionAlpha(0f,true,1f,200,100,24)==1f);
        check(BrowserChromePolicy.protectionActionAlpha(.5f,true,0f,135,100,24)==.5f);
        check(BrowserChromePolicy.protectionActionAlpha(1f,false,.2f,120,100,24)==.5f);
        check(BrowserChromePolicy.protectionActionAlpha(1f,false,.2f,99,100,24)==0f);
        check(BrowserChromePolicy.protectionActionAlpha(1f,false,1f,56,100,24)==0f);
        // Heading and bottom controls share one row when folded.
        check(BrowserChromePolicy.disclosureFooterTop(40,40)==0);
        check(BrowserChromePolicy.disclosureDetailsHeight(40,40,40,4)==0);
        check(BrowserChromePolicy.disclosureFooterTop(340,40)==300);
        check(BrowserChromePolicy.disclosureDetailsHeight(340,40,40,4)==256);
        for(int height=40;height<=360;height++){
            int d=BrowserChromePolicy.disclosureDetailsHeight(height,40,40,4);
            int footer=BrowserChromePolicy.disclosureFooterTop(height,40);
            check(d==0||40+d+4<=footer);
        }
        check(BrowserChromePolicy.disclosureRotation(0f,true,0f)==0f);
        check(BrowserChromePolicy.disclosureRotation(0f,true,.5f)==90f);
        check(BrowserChromePolicy.disclosureRotation(0f,true,1f)==180f);
        check(BrowserChromePolicy.disclosureRotation(180f,false,.5f)==90f);
        check(BrowserChromePolicy.disclosureRotation(90f,false,.5f)==45f);
        check(BrowserChromePolicy.disclosureRotation(90f,true,.5f)==135f);
        check(BrowserChromePolicy.foldHeight(453,56,0f)==453);
        check(BrowserChromePolicy.foldHeight(453,56,1f)==56);
        check(BrowserChromePolicy.foldHeight(56,453,.5f)==255);
        check(BrowserChromePolicy.foldHeight(453,56,.5f)==255);
        check(BrowserChromePolicy.protectionContentHeight(700,420)==700);
        check(BrowserChromePolicy.protectionContentHeight(260,420)==420);
        check(BrowserChromePolicy.grantedOverlayHeight(700,390,8)==390);
        check(BrowserChromePolicy.grantedOverlayHeight(260,390,8)==244);
        check(BrowserChromePolicy.grantedOverlayHeight(10,390,8)==0);
        check(BrowserChromePolicy.grantedBackdropAlpha(0)==1f);
        check(Math.abs(BrowserChromePolicy.grantedBackdropAlpha(1)-.45f)<.001f);
        check(BrowserChromePolicy.grantedBackdropAlpha(.5f)>BrowserChromePolicy.grantedBackdropAlpha(1));
        check(BrowserChromePolicy.browserBlurStep(0)==0);
        check(BrowserChromePolicy.browserBlurStep(-1)==0);
        check(BrowserChromePolicy.browserBlurStep(1)==BrowserChromePolicy.BROWSER_BLUR_STEPS);
        check(BrowserChromePolicy.browserBlurStep(2)==BrowserChromePolicy.BROWSER_BLUR_STEPS);
        check(BrowserChromePolicy.browserBlurRadius(0,3)==0f);
        check(BrowserChromePolicy.browserBlurRadius(BrowserChromePolicy.BROWSER_BLUR_STEPS,3)==12f);
        int previousStep=0;
        for(int i=0;i<=100;i++){
            int step=BrowserChromePolicy.browserBlurStep(i/100f);
            check(step>=previousStep&&step<=BrowserChromePolicy.BROWSER_BLUR_STEPS);previousStep=step;
        }
        check(BrowserChromePolicy.allowWebTabSwipe(true,false,false,2,true));
        check(!BrowserChromePolicy.allowWebTabSwipe(true,false,false,1,true));
        check(!BrowserChromePolicy.allowWebTabSwipe(false,false,false,2,true));
        check(!BrowserChromePolicy.allowWebTabSwipe(true,true,false,2,true));
        check(!BrowserChromePolicy.allowWebTabSwipe(true,false,true,2,true));
        check(!BrowserChromePolicy.allowWebTabSwipe(true,false,false,2,false));
        System.out.println("BrowserChromePolicy: "+checks+" checks passed");
    }
}
