import {icon} from '../server/src/main/resources/static/icons/icon.js';
import {activeFilters, filterProducts, noFilters, readFilters, writeFilters} from '../server/src/main/resources/static/catalog-filter.js';
import {readFileSync} from 'node:fs';
import vm from 'node:vm';
import test from 'node:test';
import assert from 'node:assert/strict';
const source=readFileSync(new URL('../server/src/main/resources/static/store.js',import.meta.url),'utf8').replace(/^import .*;\n/gm, '');
const ids=Object.fromEntries(['picks','staples','picks-products','staples-products','all-products-link'].map(id=>[id,{querySelectorAll:()=>[]}]));
const context=vm.createContext({icon,navigator:{onLine:true},document:{getElementById:id=>ids[id]}});
vm.runInContext(source.slice(0,source.indexOf('const storage ='))+'const LOW_STOCK=5;let products=[],cart=[],busy=false;'+source.slice(source.indexOf('const safePhoto ='),source.indexOf('const query ='))+source.slice(source.indexOf('// 推薦與常備清單'),source.indexOf('function card(p)'))+source.slice(source.indexOf('function orderProgress('),source.indexOf('function renderOrder(')),context);
const run=code=>vm.runInContext(code,context);
test('缺少推薦商品整區隱藏，不顯示假資料',()=>{run('products=[];renderCurated()');assert.equal(ids.picks.hidden,true);assert.equal(ids.staples.hidden,true)});
test('推薦與常備沿用真實庫存、購物車、busy 與圖片備援',()=>{
 run("products=[{id:1,name:'茉莉綠茶',illustration:'/products/jasmine.webp',stock:3,unitPrice:120},{id:2,name:'海鹽',illustration:'/products/sea-salt.webp',stock:0,unitPrice:80}];cart=[{productId:1,quantity:2}];renderCurated()");
 assert.equal(ids.picks.hidden,false);assert.match(ids['picks-products'].innerHTML,/剩 3 件/);assert.match(ids['picks-products'].innerHTML,/icons.svg#check[\s\S]*已加入 2/);assert.match(ids['picks-products'].innerHTML,/將茉莉綠茶再加一件到購物車，目前 2 件/);assert.match(ids['picks-products'].innerHTML,/商品圖片準備中/);assert.match(ids['staples-products'].innerHTML,/disabled/);assert.match(ids['staples-products'].innerHTML,/售完/);
 run('busy=true;renderCurated()');assert.match(ids['picks-products'].innerHTML,/disabled/);
});
test('查單進度依真實狀態呈現，未知狀態不偽造進度',()=>{
 assert.match(run("orderProgress('NEW')"),/aria-label="訂單進度"/);
 assert.equal((run("orderProgress('NEW')").match(/class="done"/g)||[]).length,1);
 assert.match(run("orderProgress('PREPARING')"),/class="current"><span class="step-mark step-mark--now"[^>]*><\/span>備貨中/);
 assert.match(run("orderProgress('COMPLETED')"),/icons.svg#check[\s\S]*<\/span>可取貨/);assert.doesNotMatch(run("orderProgress('NEW')"),/step-mark--now/);
 assert.equal(run("orderProgress('UNKNOWN')"),'');
});

test('金額緊接錢號，保留千分位與小數',()=>{
 assert.equal(run('money(380)'), '$380');
 assert.equal(run('money(1234.5)'), '$1,234.5');
 assert.equal(run('money(0)'), '$0');
});

const shelf=[{name:'高山烏龍茶包',category:'茶葉',unitPrice:120,stock:9},{name:'東方美人茶',category:'茶葉',unitPrice:260,stock:0},{name:'咖啡豆',category:'咖啡',unitPrice:500,stock:2},{name:'濾掛咖啡',category:'咖啡',unitPrice:200,stock:5}];
const names=(filters={},rest={})=>filterProducts(shelf,{category:'全部',q:'',...rest,filters:{...noFilters(),...filters}}).map(p=>p.name);
test('價格、現貨與分類可合併篩選，邊界價格兩邊都包含',()=>{
 assert.deepEqual(names({price:'0-200'}),['高山烏龍茶包','濾掛咖啡']);
 assert.deepEqual(names({price:'200-500'}),['東方美人茶','咖啡豆','濾掛咖啡']);
 assert.deepEqual(names({price:'500-'}),['咖啡豆']);
 assert.deepEqual(names({stock:true},{category:'茶葉'}),['高山烏龍茶包']);
 assert.deepEqual(names({},{q:' 咖啡 '}),['咖啡豆','濾掛咖啡']);
});
test('排序不改動原本的商品順序',()=>{
 assert.deepEqual(names({sort:'price_desc'}),['咖啡豆','東方美人茶','濾掛咖啡','高山烏龍茶包']);
 assert.equal(names({sort:'price_asc'})[0],'高山烏龍茶包');assert.equal(shelf[0].name,'高山烏龍茶包');assert.equal(shelf[2].name,'咖啡豆');
});
test('條件寫入網址後可還原，保留其他參數並忽略不認得的值',()=>{
 const state={category:'茶葉',q:'烏龍 & 茶',filters:{price:'200-500',stock:true,sort:'price_asc'}};
 const search=writeFilters('?from=line',state);
 assert.match(search,/from=line/);assert.deepEqual(readFilters(search),state);
 assert.equal(writeFilters(search.replace('from=line&',''),{category:'全部',q:'',filters:noFilters()}),'');
 assert.deepEqual(readFilters('?price=abc&sort=x&stock=yes'),{category:'全部',q:'',filters:noFilters()});
});
test('已套用條件只列出真的有套用的項目',()=>{
 assert.deepEqual(activeFilters({q:'',filters:{...noFilters(),sort:'price_asc'}}),[]);
 assert.deepEqual(activeFilters({q:'茶',filters:{price:'500-',stock:true,sort:''}}).map(x=>x.key),['q','price','stock']);
});
