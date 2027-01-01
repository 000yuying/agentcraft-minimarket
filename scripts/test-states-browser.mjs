// 使用已安裝的 Playwright；資料為測試替身，不寫入產品或資料庫。
import {createServer} from 'node:http';
import {readFile} from 'node:fs/promises';
import assert from 'node:assert/strict';
const {chromium}=await import(process.env.MINI_PLAYWRIGHT_MODULE||'playwright');
const root=new URL('../server/src/main/resources/static/',import.meta.url);
// 僅測試靜態狀態模組；真實後台模板與權限另以 Spring 整合測試驗證。
const fixture=body=>`<!doctype html><html lang="zh-Hant-TW"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><script src="/theme.js"></script><link rel="stylesheet" href="/tokens.css"><link rel="stylesheet" href="/admin.css"><link rel="stylesheet" href="/states.css"><script type="module" src="/admin-states.js"></script></head><body>${body}</body></html>`;
const fixtures={
 '/admin-fixture':fixture('<div class="table-scroll"><table><tbody></tbody></table><p class="empty">這個分類目前沒有訂單。</p></div><form><input value="12"><button>儲存</button><button disabled>唯讀操作</button></form>'),
 '/login-fixture':fixture('<form id="login-form"><input name="username" value="demo"><button>登入</button></form>'),
};
const server=createServer(async(req,res)=>{
 // 比照 Spring Security：靜態資源不快取，離線後無法重抓。
 res.setHeader('Cache-Control','no-cache, no-store, max-age=0, must-revalidate');
 try{
  const path=new URL(req.url,'http://localhost').pathname;
  if(fixtures[path]){res.setHeader('Content-Type','text/html; charset=utf-8');res.end(fixtures[path]);return;}
  if(path.includes('..')){res.writeHead(400).end();return;}
  const body=await readFile(new URL('.'+(path==='/'?'/index.html':path),root));
  res.setHeader('Content-Type',path.endsWith('.js')?'text/javascript':path.endsWith('.css')?'text/css':path.endsWith('.svg')?'image/svg+xml':path.endsWith('.webp')?'image/webp':path.endsWith('.woff2')?'font/woff2':'text/html; charset=utf-8');res.end(body);
 }catch{res.writeHead(404).end();}
});
await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
const base=`http://127.0.0.1:${server.address().port}`;
const paths=['ethiopia-beans','oolong','jasmine','oriental','soy-sauce','sesame-oil','sea-salt','nuts'];
const catalog=paths.map((name,i)=>({id:i+1,name:i===1?'高山茶葉':`測試商品${i+1}`,category:i<4?'茶葉':'調味料',stock:9,unitPrice:100,illustration:`/products/${name}.webp`}));
const scenarios=[];
const scenario=(name,fn)=>scenarios.push({name,fn});
let browser;

// mode：ok 正常、fail 回 503、empty 沒有商品、html 閘道回 502 網頁。
async function open(width,theme,state={mode:'ok',quoteFail:false,delay:0}){
 const context=await browser.newContext({viewport:{width,height:900}});const page=await context.newPage();
 page.setDefaultTimeout(4000);
 const errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.route('**/api/demo',route=>route.fulfill({json:{}}));
 await page.route('**/api/products',async route=>{
  if(state.delay)await new Promise(r=>setTimeout(r,state.delay));
  if(state.mode==='fail')return route.fulfill({status:503,json:{error:'服務暫時無法使用'}});
  if(state.mode==='html')return route.fulfill({status:502,contentType:'text/html',body:'<html>Bad Gateway</html>'});
  return route.fulfill({json:state.mode==='empty'?[]:catalog});
 });
 await page.route('**/api/cart/quote',route=>{
  if(state.quoteFail)return route.fulfill({status:409,json:{error:'商品庫存不足'}});
  const lines=route.request().postDataJSON().lines.map(l=>({...l,subtotal:100*l.quantity}));
  return route.fulfill({json:{lines,total:lines.reduce((n,l)=>n+l.subtotal,0)}});
 });
 await page.addInitScript(value=>localStorage.setItem('mini-theme',value),theme);
 return {context,page,errors,state};
}
const banner=page=>page.locator('.connection-state');
const bannerIncludes=(page,text)=>page.waitForFunction(t=>document.querySelector('.connection-state')?.textContent.includes(t),text);
const reconnect=async context=>{await context.setOffline(true);await context.setOffline(false);};
const addToCart=async page=>{await page.locator('#products [data-add="1"]').click();};

scenario('列表重試成功後，頂端舊提示會清除',async({width,theme})=>{
 const {context,page,state}=await open(width,theme);
 await page.goto(base);await addToCart(page);
 state.mode='fail';await reconnect(context);
 await page.locator('#retry-products').waitFor();await bannerIncludes(page,'資料尚未更新');
 assert.equal(await page.locator('#products [data-product]').count(),catalog.length,'保留既有商品');
 state.mode='ok';await page.locator('#retry-products').focus();await page.keyboard.press('Enter');
 await bannerIncludes(page,'已重新連線');
 assert.equal(await page.evaluate(()=>document.activeElement.id),'list-title','鍵盤重試後焦點移到列表標題');
 await banner(page).waitFor({state:'hidden',timeout:7000});
 await context.close();
});
scenario('橫條內可重試，商品與報價一起更新',async({width,theme})=>{
 const {context,page,state}=await open(width,theme);
 await page.goto(base);await addToCart(page);
 state.quoteFail=true;await reconnect(context);await bannerIncludes(page,'資料尚未更新');
 const retry=banner(page).getByRole('button',{name:'重試'});
 const box=await retry.boundingBox();assert.ok(box.height>=44&&box.width>=44);
 state.quoteFail=false;await retry.focus();await page.keyboard.press('Enter');
 await bannerIncludes(page,'已重新連線');
 assert.equal(await page.evaluate(()=>document.activeElement.id),'list-title');
 assert.equal(await page.locator('#checkout').isEnabled(),true);
 await context.close();
});
scenario('重新報價成功後，頂端舊提示會清除',async({width,theme})=>{
 const {context,page,state}=await open(width,theme);
 await page.goto(base);await addToCart(page);
 state.quoteFail=true;await reconnect(context);await bannerIncludes(page,'資料尚未更新');
 state.quoteFail=false;await page.locator('#open-cart').click();await page.locator('#retry-quote').click();
 await bannerIncludes(page,'已重新連線');
 await context.close();
});
scenario('商品讀取失敗時，搜尋不說店裡沒有',async({width,theme})=>{
 const {context,page,state}=await open(width,theme);
 state.mode='fail';await page.goto(base);await page.locator('#retry-products').waitFor();
 await page.locator('#search').fill('茶');
 const text=await page.locator('#catalog').innerText();
 assert.doesNotMatch(text,/店裡還沒有|目前沒有商品|共 0 項|商品準備中/);
 assert.match(text,/商品讀取失敗/);assert.equal(await page.locator('[data-reset-search]').count(),0);
 state.mode='ok';await page.locator('#retry-products').click();
 await page.locator('#products [data-product]').first().waitFor();
 assert.equal(await page.locator('#list-count').textContent(),'共 1 項');
 await context.close();
});
scenario('載入中輸入搜尋，骨架不被空狀態蓋掉',async({width,theme})=>{
 const {context,page,state}=await open(width,theme);
 state.delay=1500;await page.goto(base);await page.locator('#products .state-skeleton').first().waitFor();
 await page.locator('#search').fill('茶');
 assert.equal(await page.locator('#products .state-skeleton').count(),8);
 assert.equal(await page.locator('#list-count').textContent(),'');
 await context.close();
});
scenario('骨架與載入後版面一致，含分類膠囊',async({width,theme})=>{
 const {context,page,state}=await open(width,theme);
 state.delay=1500;await page.goto(base);await page.locator('#products .state-skeleton').first().waitFor();
 assert.ok(await page.locator('#categories .state-pill').count()>=3);
 const height=selector=>page.locator(selector).first().evaluate(el=>el.getBoundingClientRect().height);
 const areas=['#picks-products','#staples-products','#products'];
 const before=[];for(const area of areas)before.push(await height(`${area} .state-skeleton`));
 await page.locator('#products [data-product]').first().waitFor();
 const after=[await height('#picks-products .product'),await height('#staples-products .staple'),await height('#products .product')];
 areas.forEach((area,i)=>assert.ok(Math.abs(before[i]-after[i])<=32,`${area} 骨架 ${before[i]}、實際 ${after[i]}`));
 await context.close();
});
scenario('離線時購物車說明正確、操作停用，恢復後重新報價',async({width,theme})=>{
 const {context,page}=await open(width,theme);
 await page.goto(base);await addToCart(page);await page.locator('#open-cart').click();
 await page.waitForFunction(()=>!document.querySelector('#checkout').disabled);
 await context.setOffline(true);await page.waitForFunction(()=>document.querySelector('#checkout').disabled);
 assert.equal(await page.locator('#quote-message').textContent(),'目前沒有網路，商品都還在；連線後會重新計算。');
 for(const selector of ['[data-remove="1"]','[data-change="1"][data-delta="1"]'])assert.equal(await page.locator(selector).isDisabled(),true,selector);
 assert.equal(await page.locator('#products [data-add="1"]').textContent(),'連線後可加入');
 assert.match(await page.locator('#products [data-add="1"]').getAttribute('aria-label'),/連上網路後才能加入購物車/);
 assert.match(await banner(page).textContent(),/目前沒有網路/);assert.equal(await banner(page).locator('svg').count(),1);
 await context.setOffline(false);await bannerIncludes(page,'已重新連線');
 assert.equal(await page.locator('#checkout').isEnabled(),true);
 assert.equal(await page.locator('#quote-message').textContent(),'價格已依伺服器更新');
 await context.close();
});
scenario('離線時不能復原已移除的商品',async({width,theme})=>{
 const {context,page}=await open(width,theme);
 await page.goto(base);await addToCart(page);await page.locator('#open-cart').click();
 await page.locator('[data-remove="1"]').click();await context.setOffline(true);
 await page.waitForFunction(()=>document.querySelector('#undo-cart').disabled);
 await context.close();
});
scenario('搜尋無結果與沒有商品分開說明，不顯示開發備註',async({width,theme})=>{
 const {context,page,state}=await open(width,theme);
 await page.goto(base);await page.locator('#products [data-product]').first().waitFor();
 await page.locator('#search').fill('找不到');
 assert.match(await page.locator('#products').innerText(),/換個說法試試，或看看全部商品/);
 assert.doesNotMatch(await page.locator('#products').innerText(),/尚未提供/);
 await page.locator('[data-reset-search]').click();await page.locator('#products [data-product]').first().waitFor();
 state.mode='empty';await reconnect(context);
 await page.getByRole('heading',{name:'商品準備中',exact:true}).waitFor();
 assert.equal(await page.locator('#products button').count(),0);
 assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
 await context.close();
});
scenario('閘道回網頁時顯示中文錯誤',async({width,theme})=>{
 const {context,page,state}=await open(width,theme);
 state.mode='html';await page.goto(base);await page.locator('#retry-products').waitFor();
 const text=await page.locator('#catalog-message').innerText();
 assert.doesNotMatch(text,/Unexpected|JSON/);assert.match(text,/無法完成操作/);
 await context.close();
});
scenario('後台用後台的說法，停用後恢復且保留輸入',async({width,theme})=>{
 const {context,page,errors}=await open(width,theme);
 await page.goto(`${base}/admin-fixture`);
 await page.getByRole('heading',{name:'目前沒有資料'}).waitFor();
 await context.setOffline(true);await page.waitForFunction(()=>document.querySelector('form input').disabled);
 assert.match(await banner(page).textContent(),/尚未送出的內容仍在畫面上/);
 assert.doesNotMatch(await banner(page).textContent(),/購物車/);
 await context.setOffline(false);await page.getByRole('button',{name:'重新載入列表'}).waitFor();
 assert.equal(await page.locator('form input').inputValue(),'12');assert.equal(await page.locator('form input').isEnabled(),true);
 assert.equal(await page.getByRole('button',{name:'唯讀操作'}).isDisabled(),true);
 assert.deepEqual(errors,[]);await context.close();
});
scenario('登入頁離線提示不叫人重新載入列表',async({width,theme})=>{
 const {context,page,errors}=await open(width,theme);
 await page.goto(`${base}/login-fixture`);await page.waitForLoadState('networkidle');
 await context.setOffline(true);await page.waitForFunction(()=>document.querySelector('form button').disabled);
 assert.match(await banner(page).textContent(),/連上網路後才能登入/);
 await context.setOffline(false);await bannerIncludes(page,'網路已恢復');
 assert.equal(await banner(page).locator('button').count(),0);assert.equal(await page.locator('form button').isEnabled(),true);
 assert.deepEqual(errors,[]);await context.close();
});

scenario('離線後橫條、購物車圖示與商品照片仍看得到',async({width,theme})=>{
 for(const path of ['/','/login-fixture']){
  const {context,page}=await open(width,theme);
  await page.goto(base+path);await page.waitForLoadState('networkidle');
  if(path==='/'){await addToCart(page);await page.locator('#open-cart').click();await page.waitForFunction(()=>!document.querySelector('#checkout').disabled);}
  await context.setOffline(true);await banner(page).waitFor();
  await page.waitForTimeout(300);
  const drawn=selector=>page.locator(selector).first().evaluate(el=>el.getBBox().width);
  assert.ok(await drawn('.connection-state svg')>0,`${path} 橫條圖示空白`);
  if(path==='/'){
   assert.ok(await drawn('[data-change="1"][data-delta="-1"] svg')>0,'購物車數量圖示空白');
   assert.ok(await page.locator('#products img').first().evaluate(el=>el.naturalWidth)>0,'商品照片消失');
  }
  await context.close();
 }
});

scenario('窄手機的離線加入按鈕左右留白、單行不溢出',async({theme})=>{
 for(const width of [320,360,390]){
  const {context,page}=await open(width,theme);
  await page.goto(base);await page.locator('#products [data-add]').first().waitFor();
  await context.setOffline(true);await page.waitForFunction(()=>document.querySelector('#products [data-add]').disabled);
  const results=await page.locator('#products [data-add]').evaluateAll(buttons=>buttons.map(button=>{
   const range=document.createRange();range.selectNodeContents(button);
   const text=range.getBoundingClientRect(),box=button.getBoundingClientRect();
   return {left:text.left-box.left,right:box.right-text.right,lines:range.getClientRects().length,overflow:button.scrollWidth>button.clientWidth,label:button.getAttribute('aria-label')};
  }));
  for(const r of results){
   assert.ok(r.left>=12&&r.right>=12,`${width}px 留白 ${r.left.toFixed(1)}／${r.right.toFixed(1)}`);
   assert.equal(r.lines,1,`${width}px 換行`);assert.equal(r.overflow,false,`${width}px 溢出`);
   assert.match(r.label,/連上網路後才能加入購物車/);
  }
  await context.close();
 }
});

// 有狀態的下單替身：同一識別只建一筆，售完後仍可用原識別取回，與後端行為一致。
// lose：伺服器已建單但回應遺失；drop：請求沒送到伺服器；fail：回 503；hold：先建單，等 release 才回應。
async function openShop(width,theme){
 const context=await browser.newContext({viewport:{width,height:900}});
 const shop={stock:1,mode:'ok',orders:new Map(),keys:[],release:null};
 const line=l=>({...l,name:'最後一包茶',unitPrice:100,subtotal:100*l.quantity});
 await context.route('**/api/demo',route=>route.fulfill({json:{}}));
 await context.route('**/api/products',route=>route.fulfill({json:[{...catalog[0],name:'最後一包茶',stock:shop.stock},...catalog.slice(1)]}));
 await context.route('**/api/cart/quote',route=>{
  const lines=route.request().postDataJSON().lines.map(line);
  if(lines.some(l=>l.productId===1&&l.quantity>shop.stock))return route.fulfill({status:400,json:{error:'商品庫存不足'}});
  return route.fulfill({json:{lines,total:lines.reduce((n,l)=>n+l.subtotal,0)}});
 });
 await context.route('**/api/orders',async route=>{
  const key=route.request().headers()['idempotency-key'],lines=route.request().postDataJSON().lines,mode=shop.mode;
  shop.keys.push(key);
  if(mode==='drop')return route.abort('connectionreset');
  if(mode==='fail')return route.fulfill({status:503,json:{error:'服務暫時無法使用'}});
  let order=shop.orders.get(key);
  if(!order){
   if(lines.some(l=>l.productId===1&&l.quantity>shop.stock))return route.fulfill({status:409,json:{error:'商品庫存不足，請重新報價'}});
   for(const l of lines)if(l.productId===1)shop.stock-=l.quantity;
   order={id:crypto.randomUUID(),orderNumber:`MM-20261223-${String(shop.orders.size+1).padStart(3,'0')}`,phoneLast3:route.request().postDataJSON().phoneLast3,status:'NEW',createdAt:'2026-12-23T00:00:00Z',lines:lines.map(line),total:100};
   shop.orders.set(key,order);
  }
  if(mode==='lose')return route.abort('connectionreset');
  if(mode==='hold')await new Promise(resolve=>{shop.release=resolve;});
  return route.fulfill({status:201,json:order});
 });
 await context.addInitScript(value=>localStorage.setItem('mini-theme',value),theme);
 const tab=async()=>{const page=await context.newPage();page.setDefaultTimeout(4000);await page.goto(base);await page.locator('#products [data-product]').first().waitFor();return page;};
 return {context,shop,tab};
}
const checkoutReady=page=>page.waitForFunction(()=>!document.querySelector('#checkout').disabled);
const buy=async page=>{await addToCart(page);await page.locator('#open-cart').click();await checkoutReady(page);await page.locator('#phone-last3').fill('328');await page.locator('#checkout').click();};
const confirmReady=page=>page.waitForFunction(()=>{const b=document.querySelector('#checkout');return b.textContent==='確認這筆訂單'&&!b.disabled;});
const stored=(page,key)=>page.evaluate(k=>JSON.parse(localStorage.getItem(k)||'null'),key);
const showsOrder=async(page,shop)=>{
 await page.locator('#success-dialog[open]').waitFor();
 assert.equal(shop.orders.size,1,'只能有一筆訂單');
 assert.equal(await page.locator('#success-code').inputValue(),[...shop.orders.values()][0].orderNumber);
 assert.equal([...shop.orders.values()][0].phoneLast3,'328','重送要帶原本的末三碼');
};

scenario('下單成功但回應遺失，離線恢復後以同一識別取回原訂單',async({width,theme})=>{
 const {context,shop,tab}=await openShop(width,theme);const page=await tab();
 shop.mode='lose';await buy(page);await confirmReady(page);
 await context.setOffline(true);await page.waitForFunction(()=>document.querySelector('#checkout').disabled);
 assert.match(await page.locator('#quote-message').innerText(),/沒有網路.*還沒收到.*結果/s);
 shop.mode='ok';await context.setOffline(false);await bannerIncludes(page,'已重新連線');await confirmReady(page);
 assert.equal(shop.stock,0);assert.equal(shop.keys.length,1,'恢復連線不可自動重送');
 assert.match(await page.locator('#quote-message').innerText(),/不會重複下單/);
 assert.equal(await page.locator('.cart-line').count(),1,'保留原購物車');
 assert.equal(await page.locator('.cart-limit').count(),0,'不把自己買完說成庫存上限');
 for(const selector of ['[data-remove="1"]','[data-change="1"][data-delta="1"]'])assert.equal(await page.locator(selector).isDisabled(),true,selector);
 const box=await page.locator('#checkout').boundingBox();assert.ok(box.height>=44&&box.y+box.height<=900);
 await page.locator('#checkout').focus();await page.keyboard.press('Enter');await showsOrder(page,shop);
 assert.equal(new Set(shop.keys).size,1);
 assert.equal(await stored(page,'mini-pending-order'),null);assert.deepEqual(await stored(page,'mini-cart'),[]);
 await context.close();
});
scenario('重新整理後仍可確認原訂單，加入商品會先帶到購物車',async({width,theme})=>{
 const {context,shop,tab}=await openShop(width,theme);const page=await tab();
 shop.mode='lose';await buy(page);await confirmReady(page);
 shop.mode='ok';await page.reload();await page.locator('#products [data-product]').first().waitFor();await confirmReady(page);
 await page.locator('#products [data-add="2"]').click();await page.locator('#cart-dialog[open]').waitFor();
 assert.equal(await page.locator('.cart-line').count(),1,'結果未確認前不改購物車');
 await page.locator('#checkout').click();await showsOrder(page,shop);assert.equal(new Set(shop.keys).size,1);
 await context.close();
});
scenario('多分頁共用未確認訂單，一邊確認後另一邊不能重複下單',async({width,theme})=>{
 const {context,shop,tab}=await openShop(width,theme);shop.stock=5;
 const first=await tab();const second=await tab();
 shop.mode='lose';await buy(first);await confirmReady(first);await confirmReady(second);
 shop.mode='ok';await second.locator('#open-cart').click();await second.locator('#checkout').click();await showsOrder(second,shop);
 await first.waitForFunction(()=>!document.querySelector('.cart-line'));
 assert.equal(await first.locator('#checkout').isDisabled(),true);
 assert.equal(await first.locator('#checkout').textContent(),'建立訂單');
 assert.equal(shop.orders.size,1);assert.equal(new Set(shop.keys).size,1);
 await context.close();
});
scenario('較晚收到的回應不清掉另一分頁的新購物車',async({width,theme})=>{
 const {context,shop,tab}=await openShop(width,theme);shop.stock=5;
 const first=await tab();const second=await tab();
 shop.mode='hold';await buy(first);await confirmReady(second);const release=await (async()=>{while(!shop.release)await new Promise(r=>setTimeout(r,20));return shop.release;})();
 shop.mode='ok';await second.locator('#open-cart').click();await second.locator('#checkout').click();await showsOrder(second,shop);
 await second.locator('#close-success').click();await second.locator('#products [data-add="2"]').click();await checkoutReady(second);
 release();await showsOrder(first,shop);
 assert.deepEqual(await stored(second,'mini-cart'),[{productId:2,quantity:1}]);
 await first.waitForFunction(()=>document.querySelector('[data-count]').textContent==='1');
 await context.close();
});
scenario('確認時仍沒有結果就保留識別，明確失敗才回到一般流程',async({width,theme})=>{
 const {context,shop,tab}=await openShop(width,theme);const page=await tab();
 shop.mode='drop';await buy(page);await confirmReady(page);
 shop.mode='fail';await page.locator('#checkout').click();
 await page.waitForFunction(()=>document.querySelector('#quote-message').textContent.includes('服務暫時無法使用'));await confirmReady(page);
 assert.equal(new Set(shop.keys).size,1);
 shop.mode='ok';shop.stock=0;await page.locator('#checkout').click();
 await page.waitForFunction(()=>document.querySelector('#quote-message').textContent.includes('上一筆訂單沒有成立'));
 await page.locator('#retry-quote').waitFor();
 assert.equal(await stored(page,'mini-pending-order'),null);assert.equal(shop.orders.size,0);
 assert.equal(await page.locator('#checkout').textContent(),'建立訂單');assert.equal(await page.locator('#checkout').isDisabled(),true);
 assert.equal(await page.locator('.cart-line').count(),1,'購物車保留');
 shop.stock=1;await page.locator('#retry-quote').click();await checkoutReady(page);await page.locator('#checkout').click();await showsOrder(page,shop);
 assert.equal(new Set(shop.keys).size,2,'明確失敗後改用新識別');
 await context.close();
});
scenario('第一次下單就被明確拒絕，可直接調整購物車',async({width,theme})=>{
 const {context,shop,tab}=await openShop(width,theme);const page=await tab();
 await addToCart(page);await page.locator('#open-cart').click();await checkoutReady(page);
 shop.stock=0;await page.locator('#phone-last3').fill('328');await page.locator('#checkout').click();
 await page.waitForFunction(()=>document.querySelector('#quote-message').textContent.includes('購物車已保留'));
 assert.equal(await stored(page,'mini-pending-order'),null);
 assert.equal(await page.locator('#checkout').textContent(),'建立訂單');assert.equal(await page.locator('[data-remove="1"]').isEnabled(),true);
 await context.close();
});

scenario('用訂單編號和手機末三碼查進度，錯誤說明清楚',async({width,theme})=>{
 const {context,tab}=await openShop(width,theme);const bodies=[];
 let reply={status:404,json:{error:'查無符合的訂單'}};
 await context.route('**/api/orders/lookup',route=>{bodies.push(route.request().postDataJSON());return route.fulfill(reply);});
 const page=await tab(),said=text=>page.waitForFunction(t=>document.querySelector('#lookup-message').textContent.includes(t),text);
 const focused=()=>page.evaluate(()=>document.activeElement.id);
 await page.locator('#order-id').fill('018');await page.locator('#lookup-submit').click();await said('格式像');assert.equal(await focused(),'order-id');
 await page.locator('#order-id').fill('#mm-20261223-018');await page.locator('#lookup-submit').click();await said('手機末三碼');assert.equal(await focused(),'lookup-phone');assert.equal(bodies.length,0,'格式不對不送出');
 await page.locator('#lookup-phone').fill('328');await page.locator('#lookup-submit').click();await said('找不到這筆訂單');
 assert.deepEqual(bodies,[{orderNumber:'MM-20261223-018',phoneLast3:'328'}]);
 reply={status:429,headers:{'Retry-After':'840'},json:{error:'查詢次數過多，請稍後再試'}};await page.locator('#lookup-submit').click();await said('14 分鐘後再試');
 reply={status:200,json:{orderNumber:'MM-20261223-018',status:'PREPARING',createdAt:'2026-12-23T00:00:00Z',total:100,lines:[{productId:1,name:'最後一包茶',quantity:1,unitPrice:100,subtotal:100}],steps:[{code:'NEW',reached:true,current:false,at:'2026-12-23T00:00:00Z'},{code:'PREPARING',reached:true,current:true,at:'2026-12-23T02:30:00Z'},{code:'COMPLETED',reached:false,current:false,at:null}]}};
 await page.locator('#lookup-submit').click();await said('已找到訂單');
 assert.equal(await page.locator('.order-headline').textContent(),'店長正在備貨');
 assert.deepEqual((await page.locator('.order-timeline li').allTextContents()).map(t=>t.replace(/\s+/g,' ')),['12/23 10:30店長開始備貨','12/23 08:00訂單成立'],'新的在上面，顯示臺灣時間');
 assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
 for(const selector of ['#order-id','#lookup-phone','#lookup-submit'])assert.ok((await page.locator(selector).boundingBox()).height>=44,selector);
 await context.close();
});

const failures=[];
try{
 browser=await chromium.launch({headless:true});
 for(const width of [390,1440])for(const theme of ['light','dark']){
  for(const {name,fn} of scenarios){
   try{await fn({width,theme});console.log(`PASS ${width} ${theme}：${name}`);}
   catch(error){failures.push(name);console.log(`FAIL ${width} ${theme}：${name}：${error.message.split('\n')[0]}`);for(const context of browser.contexts())await context.close();}
  }
 }
}finally{await browser?.close();await new Promise(resolve=>server.close(resolve));}
if(failures.length){console.log(`失敗 ${failures.length} 項`);process.exitCode=1;}
