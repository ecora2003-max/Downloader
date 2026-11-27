// Only hide clearly identified, positioned advertising containers with a close control.
// This is cosmetic filtering, not a network blocker, and never clicks or deletes nodes.
(function(enabled) {
    var key = "__downloaderAdvertisingOverlaysV1";
    var previous = window[key];
    if (!enabled) {
        if (previous && typeof previous.stop === "function") previous.stop();
        return 0;
    }
    if (previous && typeof previous.scan === "function") return previous.scan();

    var hidden = new Map();
    var timer = 0;
    var candidateSelector = '[id*="ad" i],[class*="ad" i],[id*="werbung" i],[class*="werbung" i],'
        + '[id*="sponsored" i],[class*="sponsored" i],[data-ad-overlay],[data-advertisement]';
    var adPattern = /(?:^| )(?:advertisement|advertising|advert|werbung|sponsored)(?: |$)|(?:^| )(?:ads? (?:popup|pop up|overlay|modal|dialog|interstitial|layer|banner|container|wrapper)|(?:popup|pop up|overlay|modal|dialog|interstitial|layer|banner) ads?)(?: |$)/i;
    var sensitivePattern = /\b(?:consent|cookie|privacy|gdpr|captcha|age[ -]?(?:gate|check|verification|restriction)|sign[ -]?in|log[ -]?in|authentication|paywall|checkout|payment|subscribe to (?:continue|access)|subscription required|verify (?:your )?age|(?:over|under|at least) 18|18 years|18 jahre|vollj[aä]hrig|(?:age|identity) verification|access denied|permission required|ad[ -]?block(?:er|ing)?|disable (?:your )?ad[ -]?blocker|datenschutz|einwilligung|alters(?:pr[uü]fung|verifikation|best[aä]tigung)|anmelden|zahlung)\b/i;
    var closeSelector = 'button,[role="button"],a,[aria-label],[title],[class*="close" i],[id*="close" i]';

    function normalize(value) {
        return String(value || "").replace(/([a-z0-9])([A-Z])/g, "$1 $2")
            .toLowerCase().replace(/[^a-z0-9äöüß]+/g, " ").trim();
    }
    function identity(node) {
        return normalize([node.id, node.getAttribute("class"), node.getAttribute("aria-label"),
            node.getAttribute("role"), node.getAttribute("title")].join(" "));
    }
    function isAdvertisement(node) {
        return adPattern.test(identity(node)) || node.hasAttribute("data-ad-overlay")
            || node.hasAttribute("data-advertisement");
    }
    function isSensitive(node) {
        if (node.matches("html,body,main,[role=main],form,video,audio")
                || node.querySelector("main,[role=main],form,input,textarea,select,video,audio")) return true;
        // Preserve consent, login, payment, age checks and anti-adblock/access dialogs.
        return sensitivePattern.test(identity(node)) ||
            sensitivePattern.test((node.textContent || "").slice(0, 4000)) ||
            !!node.querySelector('[id*="consent" i],[class*="consent" i],[id*="paywall" i],[class*="paywall" i],[id*="age-gate" i],[class*="age-gate" i],[id*="captcha" i],[class*="captcha" i]');
    }
    function hasClose(node) {
        return Array.prototype.some.call(node.querySelectorAll(closeSelector), function(control) {
            var label = normalize([control.getAttribute("aria-label"),control.getAttribute("title"),control.id,control.getAttribute("class")].join(" "));
            var text = (control.textContent || "").trim();
            return /^(?:x|×|✕|✖|✗|close|schließen|schliessen|dismiss)$/i.test(text)
                || /(?:^| )(?:close|dismiss|schließen|schliessen)(?: |$)/i.test(label);
        });
    }
    function isOverlay(node) {
        var css = getComputedStyle(node);
        if (css.position !== "fixed" && css.position !== "absolute" && css.position !== "sticky") return false;
        if (css.display === "none" || css.visibility === "hidden" || Number(css.opacity) === 0) return false;
        if (css.position !== "fixed" && Number(css.zIndex) < 10 && node.getAttribute("role") !== "dialog") return false;
        if (css.position !== "fixed" && css.zIndex === "auto" && node.getAttribute("role") !== "dialog") return false;
        var box = node.getBoundingClientRect();
        return box.width >= 80 && box.height >= 45 && box.right > 0 && box.bottom > 0
            && box.left < window.innerWidth && box.top < window.innerHeight;
    }
    function restore(node, old) {
        // Do not overwrite a display change made by the website after we hid the element.
        if (node.style.getPropertyValue("display") === "none" &&
                node.style.getPropertyPriority("display") === "important") {
            if (old.value) node.style.setProperty("display", old.value, old.priority);
            else node.style.removeProperty("display");
        }
        hidden.delete(node);
    }
    function scan() {
        hidden.forEach(function(old,node) {
            if (!node.isConnected || !isAdvertisement(node) || isSensitive(node) || !hasClose(node)) {
                restore(node, old);
            } else if (node.style.getPropertyValue("display") !== "none" ||
                    node.style.getPropertyPriority("display") !== "important") {
                hidden.delete(node); // Website changed the inline display; reevaluate below.
            }
        });
        Array.prototype.forEach.call(document.querySelectorAll(candidateSelector), function(node) {
            if (hidden.has(node) || !isAdvertisement(node) || !isOverlay(node) ||
                    isSensitive(node) || !hasClose(node)) return;
            hidden.set(node, {value:node.style.getPropertyValue("display"),priority:node.style.getPropertyPriority("display")});
            node.style.setProperty("display", "none", "important");
        });
        return hidden.size;
    }
    function schedule() {
        if (timer) return;
        timer = window.setTimeout(function() { timer = 0; scan(); }, 200);
    }
    var observer = new MutationObserver(schedule);
    observer.observe(document, {subtree:true,childList:true,attributes:true,
        attributeFilter:["class","id","style","role","aria-label","title","data-ad-overlay","data-advertisement"]});
    window[key] = {
        scan:scan,
        stop:function() {
            observer.disconnect();
            if (timer) window.clearTimeout(timer);
            hidden.forEach(function(old,node) { restore(node,old); });
            delete window[key];
        }
    };
    return scan();
})
