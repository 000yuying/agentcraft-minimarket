import { baseUrl } from './local-env.mjs';
import {chromium} from 'playwright';
import assert from 'node:assert/strict';
const base=baseUrl;
const browser=await chromium.launch({headless:true});
try {
 for(const width of [390,1280]) {
  const page=await browser.newPage({viewport:{width,height:900}});
  await page.goto(base);
  const products=await (await page.request.get(new URL('/api/products',base).href)).json();
  const product=products.find(p=>p.stock>=4);
  assert.ok(product,'需要至少一項庫存充足的商品，請先 seed');
  for(const selector of ['.announcement','.store-hero','.services','#picks','#staples','#catalog','#lookup','#visit']) assert.equal(await page.locator(selector).count(),1);
  assert.equal(await page.locator('.store-hero a, .store-hero button').count(),1);
  assert.equal(await page.locator('.store-hero a').textContent(),'開始逛逛 →');
  assert.equal(await page.locator('html').getAttribute('data-theme'),'light');
  for(const mode of ['dark','system','light']) {
   await page.locator('[data-theme-toggle]').click();
   assert.equal(await page.locator('html').getAttribute('data-theme'),mode);
   await page.reload();
   assert.equal(await page.locator('html').getAttribute('data-theme'),mode);
  }
  await page.locator('#catalog').scrollIntoViewIfNeeded();
  // 商品照片：視窗內的商品卡圖片（lazy 載入）都要載入成功，且維持正方形。
  const visible=()=>[...document.querySelectorAll('#products .art img')].filter(img=>img.getBoundingClientRect().top<innerHeight&&img.getBoundingClientRect().bottom>0);
  await page.waitForFunction(`(${visible})().length>0&&(${visible})().every(img=>img.complete)`);
  const photos=await page.$$eval('#products .art img',imgs=>imgs.filter(img=>img.getBoundingClientRect().top<innerHeight&&img.getBoundingClientRect().bottom>0).map(img=>({ok:img.naturalWidth>0,src:img.getAttribute('src'),w:img.getBoundingClientRect().width,h:img.getBoundingClientRect().height})));
  for(const photo of photos){assert.ok(photo.ok,`商品照片載入失敗：${photo.src}`);assert.match(photo.src,/^\/products\/[a-z0-9-]+\.webp$/);assert.ok(Math.abs(photo.w-photo.h)<=1,'商品照片需為正方形');}
  await page.getByRole('button',{name:product.category,exact:true}).click();
  const add=page.locator('#products').getByRole('button',{name:`將${product.name}加入購物車`,exact:true});
  await add.click();
  await page.getByRole('button',{name:/^購物車 /}).first().click();
  if(width===390) {
   const drawer=await page.locator('dialog#cart-dialog.drawer').boundingBox();
   assert.ok(drawer,'購物車面板應顯示');
   assert.equal(drawer.width,page.viewportSize().width,'390px 購物車面板寬度應等於視窗寬度');
  }
  await page.getByRole('button',{name:`增加${product.name}數量`,exact:true}).click();
  await page.waitForFunction(()=>!document.getElementById('checkout').disabled);
  const checkout=page.getByRole('button',{name:'建立訂單',exact:true});
  for(const button of [add,checkout,page.getByRole('button',{name:`增加${product.name}數量`,exact:true})]) {
   const box=await button.boundingBox();assert.ok(box && box.height>=44,'主要按鈕高度至少 44px');
  }
  await page.locator('#phone-last3').fill('328');
  await checkout.click();
  const success=page.getByRole('dialog',{name:'訂單已建立'});
  await success.waitFor();
  const id=await success.getByRole('textbox',{name:'訂單編號',exact:true}).inputValue();
  assert.match(id,/^MM-\d{8}-\d{3,}$/);
  await success.getByRole('button',{name:'複製',exact:true}).waitFor();
  await page.reload();
  assert.equal(await page.locator('#order-id').inputValue(),id);
  await page.locator('#lookup-phone').fill('328');
  await page.getByRole('button',{name:'查詢',exact:true}).click();
  await page.waitForFunction(()=>document.getElementById('lookup-message').textContent==='已找到訂單');
  assert.ok((await page.locator('#lookup-result').textContent()).includes('總額'));
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
  console.log(`${width}px 分類→加入→調數量→下單→訂單編號與複製→重整查單：通過`);
  await page.close();
 }
} finally {await browser.close();}
