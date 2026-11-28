package com.ecora.downloader;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;

/** Keeps the main frame on an explicitly opened document while protection is on. */
final class NavigationGuard {
    private boolean enabled = true, websiteProtected, internalAllowed = true, loading;
    private String anchor = "";

    boolean enabled() { return enabled || websiteProtected; }
    boolean userEnabled() { return enabled; }
    boolean websiteProtected(){return websiteProtected;}
    void setWebsiteProtection(boolean value){websiteProtected=value;}
    boolean allowsPopup() { return !enabled(); }
    boolean documentMatches(String target){return sameDocument(anchor,target);}
    /**
     * A real tap can request a second window even for an ordinary internal link.
     * Permit only same-host HTTPS targets in the existing tab; never grant a
     * script-created window, an external target, or a different port implicitly.
     */
    boolean allowCapturedInternal(String source,String target,boolean userGesture){
        return enabled() && internalAllowed && userGesture
            && MediaClassifier.https(source) && MediaClassifier.https(target)
            && sameDocument(anchor,source) && sameSiteHost(source,target);
    }
    String anchor() { return anchor; }
    boolean internalAllowed() { return internalAllowed; }
    boolean internalBlocked(){return !internalAllowed;}
    void setInternalBlocked(boolean block,String currentUrl){setInternalAllowed(!block,currentUrl);}
    void setInternalAllowed(boolean value, String currentUrl) {
        internalAllowed = value;
        loading = false;
        if (MediaClassifier.https(currentUrl)) anchor = currentUrl;
    }

    void setEnabled(boolean value, String currentUrl) {
        enabled = value;
        loading = false;
        if (MediaClassifier.https(currentUrl)) anchor = currentUrl;
    }

    void authorize(String url) {
        if (!MediaClassifier.https(url)) return;
        anchor = url;
        loading = true;
    }

    boolean allowMainFrame(String target, boolean serverRedirect) {
        if (!MediaClassifier.https(target)) return false;
        if (!enabled() || anchor.isEmpty() || sameDocument(anchor, target)) return true;
        if (internalAllowed && sameSiteHost(anchor, target)) return true;
        // Allow canonical HTTPS redirects during an explicit load, not later script/click redirects.
        if (loading && serverRedirect && sameSiteHost(anchor, target)) {
            anchor = target;
            return true;
        }
        return false;
    }

    void started(String url) {
        if (MediaClassifier.https(url) && allowMainFrame(url, false)) {
            anchor = url;
        }
    }

    /** SPA/history callbacks have no onPageStarted; keep the recovery anchor current. */
    void visited(String url) {
        if (allowMainFrame(url,false)) anchor=url;
    }

    void finished(String url) {
        if (!MediaClassifier.https(url)) return;
        if (!enabled() || anchor.isEmpty() || sameDocument(anchor, url) || (internalAllowed && sameSiteHost(anchor, url))) {
            anchor = url;
            loading = false;
        }
    }

    private static boolean sameDocument(String first, String second) {
        try {
            URI a = new URI(first), b = new URI(second);
            return a.getHost().equalsIgnoreCase(b.getHost())
                && port(a) == port(b)
                && path(a).equals(path(b))
                && Objects.equals(a.getRawQuery(), b.getRawQuery());
        } catch (Exception e) { return false; }
    }

    private static boolean sameSiteHost(String first, String second) {
        try {
            URI a = new URI(first), b = new URI(second);
            return host(a).equals(host(b)) && port(a) == port(b);
        } catch (Exception e) { return false; }
    }

    private static String host(URI u) {
        String host = u.getHost().toLowerCase(Locale.ROOT);
        return host.startsWith("www.") ? host.substring(4) : host;
    }
    private static int port(URI u) { return u.getPort() == -1 ? 443 : u.getPort(); }
    private static String path(URI u) {
        String path = u.getRawPath();
        return path == null || path.isEmpty() ? "/" : path;
    }
}
