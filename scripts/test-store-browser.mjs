import {chromium} from 'playwright';
import assert from 'node:assert/strict';
const browser=await chromium.launch({headless:true});
try {
 for(const viewport of [{width:1280,height:900},{width:390,height:844}]) {
  const page=await browser.newPage({viewport});
  await page.goto(process.env.MINI_BASE_URL || 'http://127.0.0.1:8024/');
  await page.getByLabel(/示範茶包/).waitFor();
  await page.getByLabel(/示範茶包/).fill('2');
  await page.getByRole('button',{name:'計算購物車'}).click();
  await page.getByRole('button',{name:'建立訂單'}).waitFor({state:'visible'});
  await page.waitForFunction(()=>!document.getElementById('submit').disabled);
  await page.getByRole('button',{name:'建立訂單'}).click();
  await page.waitForFunction(()=>document.getElementById('order').textContent.includes('訂單已保存'));
  const id=await page.getByLabel('訂單識別碼',{exact:true}).inputValue();
  assert.match(id,/^[a-f0-9-]{36}$/);
  await page.reload();
  assert.equal(await page.getByLabel('訂單識別碼',{exact:true}).inputValue(),id);
  await page.getByRole('button',{name:'查詢',exact:true}).click();
  await page.waitForFunction(()=>document.getElementById('order').textContent.includes('總額'));
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=window.innerWidth),true);
  console.log(`${viewport.width}px 商品→購物車→訂單→重新載入→查詢：通過`);
  await page.close();
 }
} finally {await browser.close();}
