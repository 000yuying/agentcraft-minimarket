// 真實瀏覽器操作靜態前台；API 替身僅驗證前端，不代表後端整合通過。
import {createServer} from 'node:http';
import {readFile} from 'node:fs/promises';
import assert from 'node:assert/strict';
import {chromium} from 'playwright';
const root=new URL('../server/src/main/resources/static/',import.meta.url);
const server=createServer(async(req,res)=>{
 try{
  const path=new URL(req.url,'http://localhost').pathname;
  if(path.includes('..'))throw Error();
  res.setHeader('Content-Type',path.endsWith('.js')?'text/javascript':path.endsWith('.css')?'text/css':path.endsWith('.svg')?'image/svg+xml':path.endsWith('.woff2')?'font/woff2':'text/html');
  res.end(await readFile(new URL('.'+(path==='/'?'/index.html':path),root)));
 }catch{res.writeHead(404).end();}
});
let browser;
try{
 await new Promise((resolve,reject)=>{server.once('error',reject);server.listen(0,'127.0.0.1',resolve)});
 browser=await chromium.launch({headless:true});
 for(const width of [390,1440])for(const theme of ['light','dark']){
  const page=await browser.newPage({viewport:{width,height:900}});
  let failQuote=false,failOrder=true;
  const errors=[];page.on('pageerror',e=>errors.push(e.message));
  await page.route('**/api/**',async route=>{
   const path=new URL(route.request().url()).pathname;
   const body=route.request().postDataJSON();
   const lines=body?.lines?.map(l=>({...l,name:'測試茶葉',unitPrice:120,subtotal:120*l.quantity}));
   let status=200,data;
   if(path==='/api/products')data=[{id:1,name:'測試茶葉',category:'茶葉',unitPrice:120,stock:3}];
   else if(path==='/api/cart/quote'){status=failQuote?409:200;data=failQuote?{error:'商品庫存不足'}:{lines,total:lines.reduce((n,l)=>n+l.subtotal,0)};}
   else if(path==='/api/orders'){status=failOrder?409:200;data=failOrder?{error:'建立訂單失敗'}:{id:'12345678-1234-1234-1234-123456789abc',orderNumber:'MM-20261221-001',status:'NEW',createdAt:'2026-12-21T00:00:00Z',lines,total:120};}
   else{status=404;data={};}
   await route.fulfill({status,json:data});
  });
  await page.goto(`http://127.0.0.1:${server.address().port}`);
  await page.evaluate(t=>document.documentElement.dataset.theme=t,theme);
  await page.locator('[data-add="1"]').first().waitFor();
  // 用瀏覽器真正的插入文字，欄位的長度限制才會生效。
  const paste=async(selector,text)=>{await page.locator(selector).fill('');await page.locator(selector).focus();await page.evaluate(value=>document.execCommand('insertText',false,value),text);};
  await paste('#lookup-phone','0900-000-328');assert.equal(await page.locator('#lookup-phone').inputValue(),'328');await page.locator('#lookup-phone').fill('');
  const trigger=page.locator('#open-cart'),dialog=page.locator('#cart-dialog');
  await trigger.click();
  assert.equal(await page.locator('#close-cart').evaluate(el=>el===document.activeElement),true);
  assert.equal(await page.getByText('購物車還是空的',{exact:true}).isVisible(),true);
  await page.keyboard.press('Escape');assert.equal(await trigger.evaluate(el=>el===document.activeElement),true);
  await page.locator('[data-add="1"]').first().click();await trigger.click();
  await page.waitForFunction(()=>!document.getElementById('checkout').disabled);
  failQuote=true;await page.locator('[data-change="1"][data-delta="1"]').click();
  await page.getByText(/商品庫存不足/).waitFor();assert.equal(await page.locator('#checkout').isDisabled(),true);
  failQuote=false;await page.locator('#retry-quote').click();await page.waitForFunction(()=>!document.getElementById('checkout').disabled);
  await page.locator('[data-change="1"][data-delta="1"]').click();await page.waitForFunction(()=>!document.getElementById('checkout').disabled);
  assert.equal(await page.locator('[data-change="1"][data-delta="1"]').isDisabled(),true);
  await page.locator('[data-remove="1"]').click();await page.locator('#undo-cart').click();
  await page.waitForFunction(()=>!document.getElementById('checkout').disabled);
  // 末三碼沒填就擋下並移到欄位；貼上完整號碼只留最後三碼。
  await page.locator('#checkout').click();assert.equal(await page.locator('#phone-error').isVisible(),true);assert.equal(await page.evaluate(()=>document.activeElement.id),'phone-last3');
  await paste('#phone-last3','0900-000-328');assert.equal(await page.locator('#phone-last3').inputValue(),'328');assert.equal(await page.locator('#phone-error').isHidden(),true);
  await page.locator('#checkout').click();await page.getByText(/建立訂單失敗/).waitFor();
  assert.equal(await page.locator('.cart-line').count(),1);
  // 長清單時底部仍在視窗內。
  await page.locator('#cart-lines').evaluate(el=>{for(let i=0;i<20;i++)el.append(el.firstElementChild.cloneNode(true))});
  const footer=await page.locator('.cart-footer').boundingBox();assert.ok(footer.y+footer.height<=901);
  for(const selector of ['#close-cart','#checkout','#phone-last3','.quantity button','.remove']){
   const box=await page.locator(selector).first().boundingBox();assert.ok(box.height>=44,selector);
  }
  for(let i=0;i<8;i++){await page.keyboard.press('Tab');assert.equal(await page.evaluate(()=>document.activeElement===document.body||document.getElementById('cart-dialog').contains(document.activeElement)),true);}
  await page.locator('#close-cart').click();assert.equal(await trigger.evaluate(el=>el===document.activeElement),true);
  // 第二個頁面區塊的動態觸發鈕共用抽屜，不依賴固定 id。
  await page.evaluate(()=>{const b=document.createElement('button');b.dataset.openCart='';b.textContent='另一個入口';document.body.append(b)});
  const other=page.getByRole('button',{name:'另一個入口'});await other.click();await page.keyboard.press('Escape');assert.equal(await other.evaluate(el=>el===document.activeElement),true);
  await page.reload();await trigger.click();await page.waitForFunction(()=>!document.getElementById('checkout').disabled);
  failOrder=false;await page.locator('#phone-last3').fill('328');await page.locator('#checkout').click();await page.locator('#success-dialog[open]').waitFor();
  assert.equal(await dialog.evaluate(el=>el.open),false);
  assert.deepEqual(errors,[]);
  // 其他分頁的待確認訂單結束後，不留下對方的末三碼。
  await page.locator('#close-success').click();await page.locator('#phone-last3').evaluate(el=>{el.value='111';el.dispatchEvent(new Event('input'));});
  const phones=await page.evaluate(()=>{const send=value=>{localStorage.setItem('mini-pending-order',value);window.dispatchEvent(new StorageEvent('storage',{key:'mini-pending-order'}));};
   send(JSON.stringify({key:'12345678-1234-1234-1234-123456789abc',lines:[{productId:1,quantity:1}],phoneLast3:'222',sentAt:1}));const during=document.getElementById('phone-last3').value;send('null');return [during,document.getElementById('phone-last3').value];});
  assert.deepEqual(phones,['222','111']);
  console.log(`PASS ${width}px ${theme}：空車、焦點、Esc、多入口、報價失敗／重試、庫存上限、移除復原、下單失敗保留／成功、保存、長清單及觸控`);
  await page.close();
 }
}finally{await browser?.close();await new Promise(resolve=>server.close(resolve));}
