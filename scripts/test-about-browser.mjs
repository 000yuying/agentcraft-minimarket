// MINI-S030：不需資料庫；測試資料只供測試使用，不寫入產品頁。
// 可用 MINI_BASE_URL 指向實際 Spring 服務；否則啟動唯讀靜態測試站。
import {createServer} from 'node:http';
import {readFile} from 'node:fs/promises';
import assert from 'node:assert/strict';
const {chromium}=await import(process.env.MINI_PLAYWRIGHT_MODULE || 'playwright');
const root=new URL('../server/src/main/resources/static/',import.meta.url);
let server;
let browser;
try {
 let base=process.env.MINI_BASE_URL;
 if(!base){
  server=createServer(async(req,res)=>{
   const file=new URL(req.url,'http://localhost').pathname.slice(1)||'index.html';
   if(file.includes('..')){res.writeHead(400).end();return;}
   try {
    const body=await readFile(new URL(file,root));
    res.setHeader('Content-Type',file.endsWith('.js')?'text/javascript':file.endsWith('.css')?'text/css':file.endsWith('.svg')?'image/svg+xml':file.endsWith('.woff2')?'font/woff2':file.endsWith('.webp')?'image/webp':'text/html');
    res.end(body);
   }catch{res.writeHead(404).end();}
  });
  await new Promise((resolve,reject)=>{server.once('error',reject);server.listen(0,'127.0.0.1',resolve);});
  base=`http://127.0.0.1:${server.address().port}`;
 }
 browser=await chromium.launch({headless:true});
 const products=[{id:1,name:'測試烏龍茶',category:'茶葉',unitPrice:100,stock:5,illustration:'/products/oolong.webp'},{id:2,name:'測試咖啡豆',category:'咖啡',unitPrice:200,stock:5,illustration:'/products/ethiopia-beans.webp'}];
 const open=async(width,theme,failure=false)=>{
  const page=await browser.newPage({viewport:{width,height:width<640?844:900}});
  const errors=[];page.on('pageerror',e=>errors.push(e.message));
  await page.addInitScript(theme=>localStorage.setItem('mini-theme',theme),theme);
  await page.route('**/api/demo',route=>route.fulfill({json:{enabled:false}}));
  await page.route('**/api/products',route=>route.fulfill(failure?{status:503,json:{error:'測試連線失敗'}}:{json:products}));
  await page.route('**/api/cart/quote',route=>{const lines=route.request().postDataJSON().lines.map(l=>({...l,subtotal:100*l.quantity}));return route.fulfill({json:{lines,total:100}});});
  await page.route('**/api/orders',route=>route.fulfill({json:{id:'12345678-1234-1234-1234-123456789abc',orderNumber:'MM-20261222-001',status:'NEW',createdAt:'2026-12-22T00:00:00Z',lines:[{productId:1,name:'測試烏龍茶',quantity:1,subtotal:100}],total:100}}));
  return {page,errors};
 };
 // 關於頁上的三個「回去逛」按鈕都要回到商品區，焦點落在看得見的標題。
 const atProducts=async(page,label)=>{
  await page.locator('#storefront').waitFor({state:'visible',timeout:3000}).catch(()=>assert.fail(`${label}：仍停在關於頁`));
  await page.waitForFunction(()=>{const el=document.activeElement;if(!['picks-title','list-title'].includes(el.id))return false;const top=el.getBoundingClientRect().top;return top>=-1&&top<innerHeight;},null,{timeout:3000}).catch(()=>assert.fail(`${label}：焦點未移到商品區`));
 };
 const goAbout=async page=>{await page.evaluate(()=>{location.hash='about'});await page.locator('#about-title').waitFor();};
 for(const width of [390,1440]){
  const {page,errors}=await open(width,'light');
  await page.goto(`${base}/#about`);
  await page.locator('#open-cart').click();await page.getByRole('button',{name:'看店長推薦'}).click();
  await atProducts(page,'看店長推薦');
  await page.locator('[data-add="1"]').first().click();
  // 購物頁上的「繼續逛逛」維持原行為：關閉抽屜、焦點還給購物車鈕。
  await page.locator('#open-cart').click();await page.getByRole('button',{name:'繼續逛逛'}).click();
  assert.equal(await page.locator('#open-cart').evaluate(el=>el===document.activeElement),true);
  await goAbout(page);await page.locator('#open-cart').click();await page.getByRole('button',{name:'繼續逛逛'}).click();
  await atProducts(page,'繼續逛逛');
  await goAbout(page);await page.locator('#open-cart').click();
  await page.waitForFunction(()=>!document.getElementById('checkout').disabled);
  await page.locator('#phone-last3').fill('328');await page.locator('#checkout').click();await page.getByRole('button',{name:'繼續選購'}).click();
  await atProducts(page,'繼續選購');
  await goAbout(page);await page.getByRole('link',{name:'回商品列表',exact:true}).click();await atProducts(page,'回商品列表');
  assert.deepEqual(errors,[]);await page.close();
  console.log(`PASS ${width}px：看店長推薦、繼續逛逛、繼續選購、回商品列表都回到商品區並移動焦點`);
 }
 for(const width of [390,1440])for(const theme of ['light','dark'])for(const failure of [false,true]){
  const {page,errors}=await open(width,theme,failure);
  await page.goto(`${base}/#about`);
  const title=page.getByRole('heading',{name:'關於店家',exact:true});
  await title.waitFor();
  assert.equal(await page.locator('#storefront').isVisible(),false);
  assert.equal(await title.evaluate(el=>el===document.activeElement),true);
  assert.equal(await title.evaluate(el=>getComputedStyle(el).outlineStyle),'none','程式聚焦的標題不應出現外框');
  assert.equal(await page.locator('html').getAttribute('data-theme'),theme);
  if(failure){
   await page.waitForFunction(()=>document.querySelector('#catalog-message .danger'));
   assert.equal(await page.locator('#about-stats').isVisible(),false);
   assert.equal(await page.locator('#about-photos').isVisible(),false);
  }else{
   await page.locator('#about-stats').waitFor();
   assert.equal(await page.locator('#about-count').textContent(),String(products.length));
   assert.deepEqual(await page.locator('#about-photos img').evaluateAll(list=>list.map(img=>img.alt)),['測試烏龍茶','測試咖啡豆']);
  }
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false,'水平溢位');
  const boxes=[];
  for(const button of await page.locator('.about-actions button').all()){
   assert.equal(await button.isDisabled(),true);
   const box=await button.boundingBox();assert.ok(box.width>=44&&box.height>=44);boxes.push(box);
  }
  assert.equal(boxes.length,3);
  if(width<640){
   assert.ok(boxes.every(box=>box.y===boxes[0].y),'手機三鈕並排');
   assert.ok(boxes[0].y+boxes[0].height<844*.7,`手機導航與電話要在首屏：${boxes[0].y}`);
   assert.equal(await page.locator('.head-actions [data-about-link]').isVisible(),false);
  }
  const text=await page.locator('#about-page').innerText();
  assert.match(text,/不會實際收款或出貨/);
  assert.ok(text.split('尚未提供').length<=2,'缺資料說明只出現一次');
  assert.doesNotMatch(text,/4\.9|2014|10:00|營業中|步行.*5.*分鐘|12\/30/);
  const contrasts=await page.evaluate(()=>{
   function lum(color){const rgb=color.match(/[\d.]+/g).slice(0,3).map(Number).map(v=>v/255).map(v=>v<=.04045?v/12.92:((v+.055)/1.055)**2.4);return rgb.reduce((sum,v,i)=>sum+v*[.2126,.7152,.0722][i],0);}
   return ['.about-head .eyebrow','.about-copy','.about-copy .muted','.about-stats dt','.about-visit h2','.about-visit .muted','.about-actions button'].map(selector=>{
    const el=document.querySelector(selector),style=getComputedStyle(el);let bg=style.backgroundColor,parent=el;
    while(bg==='rgba(0, 0, 0, 0)'&&parent.parentElement){parent=parent.parentElement;bg=getComputedStyle(parent).backgroundColor;}
    const a=lum(style.color),b=lum(bg);return [selector,(Math.max(a,b)+.05)/(Math.min(a,b)+.05)];
   });
  });
  for(const [selector,ratio] of contrasts)assert.ok(ratio>=4.5,`${selector}: ${ratio}`);
  await page.reload();await title.waitFor();
  await page.getByRole('link',{name:'跳到關於店家'}).focus();await page.keyboard.press('Enter');await title.waitFor();
  await page.locator('[data-theme-toggle]').click();
  assert.notEqual(await page.locator('html').getAttribute('data-theme'),theme);
  await page.locator('#open-cart').click();assert.equal(await page.locator('#cart-dialog').evaluate(el=>el.open),true);
  await page.keyboard.press('Escape');assert.equal(await page.locator('#open-cart').evaluate(el=>el===document.activeElement),true);
  if(!failure){
   await page.locator('#header-categories a').first().click();
   await page.locator('#storefront').waitFor({state:'visible'});
   await page.locator('.footer-bottom [data-about-link]').click();await title.waitFor();
  }
  await page.getByRole('link',{name:'回商品列表',exact:true}).click();
  await page.locator('#storefront').waitFor({state:'visible'});
  if(failure)await page.getByText('測試連線失敗',{exact:true}).waitFor();
  await page.locator('.footer-bottom [data-about-link]').click();await title.waitFor();
  assert.deepEqual(errors,[]);
  console.log(`PASS ${width}px ${theme} 商品 API ${failure?'失敗':'成功'}：入口、重整、鍵盤、主題、停用、商品數、購物車、返回、無溢位`);
  await page.close();
 }
}finally{await browser?.close();if(server?.listening)await new Promise(resolve=>server.close(resolve));}
