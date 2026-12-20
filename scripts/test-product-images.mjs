import {icon} from '../server/src/main/resources/static/icons/icon.js';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
import test from 'node:test';
import assert from 'node:assert/strict';

// 執行商店實際的圖片函式；以最小 DOM 替身觸發載入失敗，不需要瀏覽器。
const source=readFileSync(new URL('../server/src/main/resources/static/store.js',import.meta.url),'utf8').replace(/^import .*;\n/, '');
const context=vm.createContext({icon});
vm.runInContext(source.slice(source.indexOf('const escape ='),source.indexOf('const storage ='))+source.slice(source.indexOf('const safePhoto ='),source.indexOf('const query ='))+';globalThis.renderImage=image;globalThis.guard=guardImages;',context);
const categories=['茶葉','咖啡','零食','飲品','調味料','日用品','其他'];
test('無圖片與不合法路徑皆顯示 Lucide image-off 與備援文字',()=>{
 const icons=new Set();
 for(const category of categories){
  for(const illustration of [null,'','https://example.invalid/photo.webp']){
   const html=context.renderImage({name:'海鹽',category,illustration});
   assert.match(html,/商品圖片準備中/);
   assert.match(html,/<svg /);
   assert.doesNotMatch(html,/<img| hidden/);
   icons.add(html.match(/icons.svg#([^"]+)/)[1]);
  }
 }
 assert.deepEqual([...icons],['image-off']);
});
test('有效圖片有商品 alt、lazy 與固定尺寸，備援先隱藏',()=>{
 const html=context.renderImage({name:'海鹽 "精選"',category:'調味料',illustration:'/products/sea-salt.webp'});
 assert.match(html,/alt="海鹽 &quot;精選&quot;"/);
 assert.match(html,/loading="lazy"/);
 assert.match(html,/width="600" height="600"/);
 assert.match(html,/ hidden>/);
});
for(const cachedFailure of [false,true]) test(cachedFailure?'已快取的載入失敗立即顯示備援':'載入錯誤事件顯示分類備援與文字',()=>{
 const fallback={hidden:true,html:context.renderImage({name:'純芝麻油',category:'調味料'})};
 let handler,removed=false;
 const img={complete:cachedFailure,naturalWidth:0,nextElementSibling:fallback,addEventListener(event,callback,options){assert.equal(event,'error');assert.equal(options.once,true);handler=callback;},remove(){removed=true;}};
 context.guard({querySelectorAll:()=>[img]});
 if(!cachedFailure){assert.equal(fallback.hidden,true);handler();}
 assert.equal(fallback.hidden,false);
 assert.equal(removed,true);
 assert.match(fallback.html,/商品圖片準備中/);
 assert.match(fallback.html,/<svg /);
});
