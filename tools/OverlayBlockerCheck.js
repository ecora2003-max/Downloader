// Local fixture tests for the exact script bundled in the APK.
// Minimal DOM simulation: tests detection and reversible inline style changes, not browser layout.
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const source = fs.readFileSync(path.join(__dirname, "../app/src/main/assets/overlay_blocker.js"), "utf8");
function selectorMatch(node, selector) {
    return selector.split(",").some(s => {
        s = s.trim();
        if (!s.startsWith("[")) return node.tag === s;
        const match = s.match(/^\[([\w-]+)(?:(\*=|=)(?:"([^"]*)"|([^\] ]+))( i)?)?\]$/);
        if (!match) throw Error("Unsupported test selector: " + s);
        let value = node.getAttribute(match[1]), expected = match[3] ?? match[4];
        if (value === null) return false;
        if (!match[2]) return true;
        if (match[5]) { value = value.toLowerCase(); expected = expected.toLowerCase(); }
        return match[2] === "=" ? value === expected : value.includes(expected);
    });
}
class Element {
    constructor(tag, attrs = {}, text = "", css = {}) {
        this.tag = tag; this.attrs = attrs; this.text = text; this.children = [];
        this.css = {position:"fixed", zIndex:"100", opacity:"1", visibility:"visible", display:"block", ...css};
        this.isConnected = true;
        const properties = new Map();
        this.style = {
            getPropertyValue: k => properties.get(k)?.[0] || "",
            getPropertyPriority: k => properties.get(k)?.[1] || "",
            setProperty: (k,v,p) => properties.set(k,[v,p || ""]),
            removeProperty: k => properties.delete(k)
        };
    }
    get id() { return this.attrs.id || ""; }
    get textContent() { return this.text + this.children.map(x=>x.textContent).join(" "); }
    getAttribute(name) { return this.attrs[name] ?? null; }
    hasAttribute(name) { return this.getAttribute(name) !== null; }
    matches(selector) { return selectorMatch(this,selector); }
    querySelectorAll(selector) {
        return this.children.flatMap(n => [...(n.matches(selector) ? [n] : []), ...n.querySelectorAll(selector)]);
    }
    querySelector(selector) { return this.querySelectorAll(selector)[0] || null; }
    getBoundingClientRect() { return {width:340,height:200,right:340,bottom:200,left:0,top:0}; }
    append(node) { this.children.push(node); return node; }
}
const document = new Element("html");
const jobs = new Map(); let serial=0, observer;
const window = {innerWidth:400,innerHeight:700,setTimeout(fn){jobs.set(++serial,fn);return serial;},clearTimeout(n){jobs.delete(n);}};
const context = vm.createContext({document,window,getComputedStyle: n=>({...n.css,display:n.style.getPropertyValue("display") || n.css.display}),
    MutationObserver: class {constructor(fn){this.fn=fn;} observe(){observer=this;} disconnect(){observer=null;}}});
function execute(enabled){ return vm.runInContext(source + "(" + enabled + ")",context); }
function add(id, text="", css={}, tag="div"){
    const node = document.append(new Element(tag,{id},text,css));
    node.append(new Element("button",{"aria-label":"Close"},"×"));
    return node;
}
function hidden(node){return node.style.getPropertyValue("display")==="none";}
function mutate(){ if(observer)observer.fn(); for(const [id,fn] of [...jobs]){jobs.delete(id);fn();} }
let count=0;
function check(name, fn){fn();count++;console.log("PASS",name);}
const first=add("ad-overlay","Sponsored offer"), second=add("advertisementPopup"), legit=add("normal-dialog","Help");
const cookie=add("advertisement-banner","Cookie consent"), age=add("ad-modal","Verify your age");
const login=add("ad-popup","Sign in"), paywall=add("ad-overlay-payment","Payment required");
const notice=add("header"), normalAd=add("advertisement","", {position:"static"});
const noClose=document.append(new Element("div",{id:"ad-overlay-no-close"}));
const player=add("ad-popup-player");player.append(new Element("video"));
const form=add("ad-popup-form");form.append(new Element("form"));
const antiAdblock=add("advertisement-banner","Disable your ad blocker");
first.style.setProperty("display","flex","");
check("detects fixed advertising overlay",()=>assert.equal(execute(true),2));
check("hides known ads",()=>assert.ok(hidden(first)&&hidden(second)));
for(const [name,node] of Object.entries({legit,cookie,age,login,paywall,notice,normalAd,noClose,player,form,antiAdblock}))
    check("preserves "+name,()=>assert.ok(!hidden(node)));
const late=add("ads-modal","Ad");
check("late overlay is automatically hidden",()=>{mutate();assert.ok(hidden(late));});
check("count includes inserted overlay",()=>assert.equal(execute(true),3));
check("repurposed dialog restored",()=>{late.attrs.id="ordinary-dialog";mutate();assert.ok(!hidden(late));});
check("detached overlay removed from count",()=>{second.isConnected=false;document.children=document.children.filter(n=>n!==second);mutate();assert.equal(execute(true),1);assert.ok(!hidden(second));});
check("off restores previous display",()=>{assert.equal(execute(false),0);assert.equal(first.style.getPropertyValue("display"),"flex");});
check("off disconnects observer",()=>assert.equal(observer,null));
const more=add("adPopup");
check("new overlays remain visible while off",()=>{mutate();assert.ok(!hidden(more));});
check("reenabling hides eligible overlays",()=>{assert.equal(execute(true),2);assert.ok(hidden(more));});
check("site changes to inline display preserved on off",()=>{more.style.setProperty("display","grid","");execute(false);assert.equal(more.style.getPropertyValue("display"),"grid");});
console.log(count+" overlay checks passed.");
