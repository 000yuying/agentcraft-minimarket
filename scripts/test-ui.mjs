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

test('Lucide sprite、靜態畫面與動態圖示不含替代字元或自繪 path',()=>{
 const sprite=read('icons/icons.svg');
 for(const file of ['ui-kit.js','store.js','theme.js','icons/icon.js','index.html']){
  const source=read(file);
  assert.doesNotMatch(source,/[▦♙✓◷▥⌂⚙▣▯☁◌▤≡⇄◉☾◐♧☼＋－●○↻‹›⚠□]/,file);
  if(file!=='index.html') assert.doesNotMatch(source,/<path\b|<circle\b|<rect\b/,file);
 }
 for(const name of ['menu','search','shopping-bag','x','plus','minus','check','wifi-off','image-off','rotate-cw','copy','chart-no-axes-column','package','clipboard-list','log-out','triangle-alert','store'])assert.ok(sprite.includes(`id="${name}"`));
 // sprite 必須是良構 XML：每個 symbol 只含圖形，沒有殘留的巢狀 svg 開頭標籤。
 assert.equal((sprite.match(/<svg\b/g)||[]).length,1);assert.equal((sprite.match(/<\/svg>/g)||[]).length,1);
 assert.equal((sprite.match(/<symbol\b/g)||[]).length,(sprite.match(/<\/symbol>/g)||[]).length);
 // 所有被引用的圖示都存在於 sprite；後台 Kotlin 產生的 HTML 也一併檢查。
 const admin=readFileSync(new URL('../server/src/main/kotlin/tw/agentcraft/minimarket/admin/AdminController.kt',import.meta.url),'utf8');
 assert.doesNotMatch(admin,/[▦♙✓◷▥⌂⚙▣▯☁◌▤≡⇄◉☾◐♧☼＋●○↻‹›⚠□]/,'AdminController');// 標題分隔的全形「－」是文字，不是圖示。
 const used=new Set([...['index.html','store.js','ui-kit.js','theme.js'].flatMap(f=>[...read(f).matchAll(/icons\.svg#([a-z-]+)|icon\('([a-z-]+)'\)/g)].map(m=>m[1]||m[2])),...[...admin.matchAll(/ic\("([a-z-]+)"/g)].map(m=>m[1])]);
 for(const name of used)assert.ok(sprite.includes(`id="${name}"`),`缺少圖示 ${name}`);
 assert.match(read('icons/icon.js'),/stroke-width="1.8".*stroke-linecap="round".*stroke-linejoin="round".*aria-hidden="true"/);
 assert.match(read('icons/LICENSE'),/ISC License/);
});
test('本機字型的宣告、檔案、授權與公開路徑一致',()=>{
 for(const name of ['inter','fraunces','jetbrains-mono']){
  const file=`fonts/${name}-latin-wght-normal.woff2`;
  assert.match(read(file),/^wOF2/);
  assert.ok(css.includes(`url("/${file}")`));
  assert.match(read(`fonts/${name}-LICENSE`),/SIL OPEN FONT LICENSE/i);
 }
 const faces=[...css.matchAll(/@font-face\{([^}]+)\}/g)];assert.equal(faces.length,3);
 for(const [,face] of faces){assert.match(face,/font-weight:100 900/);assert.match(face,/font-display:swap/);assert.match(face,/unicode-range:U\+0000-00FF/)}
 assert.doesNotMatch(css,/ui-serif|Georgia|Noto Serif TC|fonts.googleapis/);
 assert.match(css,/--ac-font:Inter/);
 const security=readFileSync(new URL('../server/src/main/kotlin/tw/agentcraft/minimarket/orders/StoreSecurity.kt',import.meta.url),'utf8');
 assert.match(security,/"\/fonts\/\*\*", "\/icons\/\*\*"/);
});
