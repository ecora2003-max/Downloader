// Run with the exact fallback scripts emitted by VrScrollPolicyCheck.
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const down = fs.readFileSync(process.argv[2], 'utf8');
const up = fs.readFileSync(process.argv[3], 'utf8');
let checks = 0;
function element(height, content, top, parent=null, overflow='auto') {
    return {clientHeight:height, scrollHeight:content, scrollTop:top, parentElement:parent, overflow,
        scrollBy({top: delta, behavior}) {
            assert.equal(behavior,'smooth');
            this.scrollTop = Math.min(this.scrollHeight-this.clientHeight, Math.max(0,this.scrollTop+delta));
        }};
}
function doc(root, hit) {
    return {scrollingElement:root, defaultView:{innerWidth:1000,innerHeight:800,getComputedStyle:e=>({overflowY:e.overflow})},
        elementFromPoint:()=>hit};
}
function run(script, document){return vm.runInNewContext(script,{document});}
function check(ok, desc){assert.ok(ok,desc);checks++;}
{
    const root=element(800,2400,0);
    check(run(down,doc(root,root))&&root.scrollTop===496,'scroll down root');
    check(run(up,doc(root,root))&&root.scrollTop===0,'scroll up root');
    check(!run(up,doc(root,root))&&root.scrollTop===0,'top boundary');
}
{
    const root=element(800,800,0), scroller=element(500,1500,300,root), item=element(50,50,0,scroller);
    check(run(down,doc(root,item))&&scroller.scrollTop===610,'nested container down');
    check(run(up,doc(root,item))&&scroller.scrollTop===300,'nested container up');
    scroller.scrollTop=990;
    check(run(down,doc(root,item))&&scroller.scrollTop===1000,'clamp nested to bottom');
    check(!run(down,doc(root,item)),'bottom boundary');
}
{
    const root=element(800,800,0), frameRoot=element(400,1000,0);
    const frame={tagName:'IFRAME',parentElement:root,overflow:'hidden',contentDocument:doc(frameRoot,frameRoot)};
    check(run(down,doc(root,frame))&&frameRoot.scrollTop===248,'same-origin iframe');
}
{
    const root=element(800,800,0), hidden=element(200,1000,0,root,'hidden');
    check(!run(down,doc(root,hidden))&&hidden.scrollTop===0,'ignore hidden scroll container');
    const scroller=element(400,1000,0,root);delete scroller.scrollBy;
    check(run(down,doc(root,scroller))&&scroller.scrollTop===248,'fallback without scrollBy');
}
console.log('VR WebScroll: '+checks+' checks passed.');
