import {readFileSync} from 'node:fs';
import test from 'node:test';
import assert from 'node:assert/strict';
import {openDialog,showUndo} from '../server/src/main/resources/static/ui.js';
const read=file=>readFileSync(new URL(`../server/src/main/resources/static/${file}`,import.meta.url),'utf8');
const css=read('tokens.css');
const blocks=[...css.matchAll(/(?:^:root \{|:root\[data-theme=dark\]\{|:root\[data-theme=system\]\{)([^}]+)/gm)].map(m=>Object.fromEntries([...m[1].matchAll(/--ac-([\w-]+):([^;]+);/g)].map(m=>[m[1],m[2].trim()])));
function luminance(hex){return hex.slice(1).match(/../g).map(v=>parseInt(v,16)/255).map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4).reduce((sum,v,i)=>sum+v*[.2126,.7152,.0722][i],0)}
const ratio=(a,b)=>{const x=luminance(a),y=luminance(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05)};
test('淺深主題與系統模式色票同步，文字組合達 4.5:1',()=>{
 assert.equal(blocks.length,3);
 for(const raw of blocks){const t={...blocks[0],...raw};for(const [fg,bg] of [['text','page'],['text','bg'],['muted','bg'],['brand','blush-bg'],['success','success-soft'],['warning','warning-soft'],['danger','danger-soft'],['disabled-text','disabled-bg'],['on-line','line-green'],['on-ink','ink'],['on-kraft','kraft'],['panel-text','panel']])assert.ok(ratio(t[fg],t[bg])>=4.5,`${fg}/${bg}: ${ratio(t[fg],t[bg])}`);assert.ok(ratio(t.focus,t.bg)>=3)}
 assert.deepEqual(blocks[1],blocks[2]);assert.equal(blocks[0].success,'#4A5A40');assert.equal(blocks[1].focus,'#6CB6FF');
});
test('元件無硬編碼色碼，展示列出全部狀態與兩個主題',()=>{
 assert.doesNotMatch(read('ui.css'),/#[0-9a-f]{3,8}\b|rgba?\(/i);
 for(const state of ['hover','focus','disabled','載入中','aria-invalid','light','dark','404','500','離線'])assert.ok(read('ui-kit.js').includes(state),state);
 assert.match(read('ui.css'),/min-height:44px/);
});
test('對話框使用原生模態並還原焦點，不重複開啟',()=>{
 let callback,focused=0,opened=0;const dialog={open:false,addEventListener(type,fn,options){assert.equal(type,'close');assert.equal(options.once,true);callback=fn},showModal(){opened++;this.open=true}};
 openDialog(dialog,{focus(){focused++}});openDialog(dialog);assert.equal(opened,1);callback();assert.equal(focused,1);
});
test('復原提示可取消計時並派送復原事件，清除後不再綁定',()=>{
 const region=new EventTarget();Object.assign(region,{hidden:true,contains:()=>false,ownerDocument:{activeElement:null}});const undo=new EventTarget();let pending,cleared=0,restored=0;
 region.addEventListener('undo',()=>restored++);
 showUndo(region,undo,8000,{setTimeout(fn){pending=fn;return 1},clearTimeout(){cleared++}});
 assert.equal(region.hidden,false);region.dispatchEvent(new Event('focusin'));assert.ok(cleared>0);undo.dispatchEvent(new Event('click'));assert.equal(region.hidden,true);assert.equal(restored,1);undo.dispatchEvent(new Event('click'));assert.equal(restored,1);pending();
});
test('初驗修正保留載入尺寸、減少動態效果與抽屜結構',()=>{
 const styles=read('ui.css'),kit=read('ui-kit.js');
 assert.match(styles,/\.ui-button\[aria-busy=true\]::after\{position:absolute/);
 assert.match(styles,/@media\(prefers-reduced-motion:reduce\).*animation:none/);
 assert.match(kit,/aria-describedby="input-loading"/);
 assert.match(kit,/class="ui-loading" role="status"/);
 assert.match(kit,/ui-drawer__content/);assert.match(kit,/ui-drawer__subtotal/);
 assert.match(kit,/aria-label="關閉購物袋"/);assert.match(kit,/建議關鍵字/);
 for(const raw of blocks){const t={...blocks[0],...raw};assert.ok(ratio(t['on-brand'],t.brand)>=4.5)}
 assert.ok(ratio(blocks[1].skeleton,blocks[1].bg)>1.6);
});
