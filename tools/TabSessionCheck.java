package com.ecora.downloader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class TabSessionCheck {
    private static int checks;
    private static void check(boolean ok){if(!ok)throw new AssertionError("check "+checks);checks++;}
    public static void main(String[] args){
        TabSession.Entry a=new TabSession.Entry("https://example.com/a#top","Beispiel – 🎬\nÜbersicht",true,false,true);
        TabSession.Entry b=new TabSession.Entry("https://example.org/?q=one%20two","",false,true,false);
        TabSession.Entry c=new TabSession.Entry("https://example.com/a#top","Zweiter Tab",true,true,false);
        TabSession initial=new TabSession(Arrays.asList(a,b,c),1);
        TabSession restored=TabSession.decode(initial.encode());
        check(restored.entries.size()==3&&restored.active==1);
        check(restored.entries.get(0).url.equals(a.url)&&restored.entries.get(0).title.equals(a.title));
        check(restored.entries.get(1).url.equals(b.url)&&restored.entries.get(1).title.isEmpty());
        check(!restored.entries.get(1).protectedMode&&restored.entries.get(1).internalBlocked&&!restored.entries.get(1).overlayProtection);
        check(restored.entries.get(0).protectedMode&&!restored.entries.get(0).internalBlocked&&restored.entries.get(0).overlayProtection);
        check(restored.entries.get(2).url.equals(a.url)&&restored.entries.get(2).title.equals(c.title));
        check(initial.encode().equals(restored.encode()));
        // Removing the active page before writing is durable; duplicates remain separate.
        TabSession closed=TabSession.decode(new TabSession(Arrays.asList(a,c),1).encode());
        check(closed.entries.size()==2&&closed.active==1&&closed.entries.get(1).title.equals(c.title));
        check(TabSession.decode("").entries.isEmpty());
        check(TabSession.decode("2\n0").entries.isEmpty());
        check(TabSession.decode("1\n99\ninvalid").entries.isEmpty());
        String[] lines=initial.encode().split("\n");
        String corrupt="1\n2\n"+lines[2]+"\nnot a row\n"+lines[4];
        TabSession repaired=TabSession.decode(corrupt);
        check(repaired.entries.size()==2&&repaired.active==1);
        check(repaired.entries.get(1).title.equals(c.title));
        List<TabSession.Entry> invalid=Arrays.asList(a,new TabSession.Entry("file:///secret","",true,false,true),
            new TabSession.Entry("https://user:password@example.com/","",true,false,true),c);
        check(new TabSession(invalid,3).active==1&&new TabSession(invalid,3).entries.size()==2);
        check(new TabSession(invalid,1).active==0);
        check(new TabSession(Collections.emptyList(),8).entries.isEmpty());
        ArrayList<TabSession.Entry> many=new ArrayList<>();for(int i=0;i<20;i++)many.add(a);
        TabSession bounded=TabSession.decode(new TabSession(many,19).encode());
        check(bounded.entries.size()==12&&bounded.active==11);
        check(new TabSession(Arrays.asList(a,b),-1).active==0);
        StringBuilder longTitle=new StringBuilder();for(int i=0;i<3000;i++)longTitle.append('a');
        check(new TabSession.Entry(a.url,longTitle.toString(),true,false,true).title.length()==2048);
        NavigationGuard guard=new NavigationGuard();guard.setEnabled(false,a.url);guard.setWebsiteProtection(true);
        check(guard.enabled()&&!guard.userEnabled());
        guard.setWebsiteProtection(false);check(!guard.enabled()&&!guard.userEnabled());
        System.out.println("TabSession: "+checks+" checks passed");
    }
}
