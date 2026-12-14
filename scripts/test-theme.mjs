import {readFileSync} from 'node:fs';
import vm from 'node:vm';
import test from 'node:test';
import assert from 'node:assert/strict';
const source=readFileSync(new URL('../server/src/main/resources/static/theme.js',import.meta.url),'utf8');
function setup(saved,fail=false,loading=false) {
 const buttons=Array.from({length:2},()=>({setAttribute(key,value){this[key]=value},addEventListener(_,fn){this.click=fn}}));
 const root={dataset:{}};const feedback={};let ready;
 const document={documentElement:root,readyState:loading?'loading':'complete',querySelectorAll:()=>buttons,getElementById:()=>feedback,addEventListener(_,fn){ready=fn}};
 const localStorage={getItem(){if(fail)throw Error();return saved},setItem(_,value){if(fail)throw Error();saved=value}};
 vm.runInNewContext(source,{document,localStorage});
 return {root,buttons,feedback,ready,saved:()=>saved};
}
test('無選擇或不合法設定預設淺色',()=>{for(const value of [null,'','invalid'])assert.equal(setup(value).root.dataset.theme,'light')});
test('head 立即套用，DOM 載入後綁定全部按鈕',()=>{const app=setup('dark',false,true);assert.equal(app.root.dataset.theme,'dark');assert.equal(app.buttons[0].click,undefined);app.ready();app.buttons[1].click();assert.equal(app.root.dataset.theme,'system')});
test('三態循環、儲存、標籤與通知同步',()=>{const app=setup('light');for(const [mode,label] of [['dark','深色'],['system','跟隨系統'],['light','淺色']]){app.buttons[0].click();assert.equal(app.root.dataset.theme,mode);assert.equal(app.saved(),mode);for(const button of app.buttons)assert.match(button['aria-label'],new RegExp(label));assert.equal(app.feedback.textContent,`顯示模式：${label}`)}});
test('儲存空間不可用仍可切換',()=>{const app=setup(null,true);app.buttons[0].click();assert.equal(app.root.dataset.theme,'dark');app.buttons[1].click();assert.equal(app.root.dataset.theme,'system')});

test('共用主題按鈕在三態使用隱藏於輔助科技的 18px 線條 SVG',()=>{
 const app=setup('light');
 const icons=[];
 for(let i=0;i<3;i++) {
  for(const button of app.buttons) {
   assert.match(button.innerHTML, /<svg width="18" height="18"/);
   assert.match(button.innerHTML, /stroke="currentColor"/);
   assert.match(button.innerHTML, /aria-hidden="true"/);
  }
  icons.push(app.buttons[0].innerHTML);
  app.buttons[0].click();
 }
 assert.equal(new Set(icons).size,3);
});
