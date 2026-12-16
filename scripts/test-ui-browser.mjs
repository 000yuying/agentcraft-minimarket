// 不需資料庫；可透過 MINI_PLAYWRIGHT_MODULE 指定工作空間既有模組。
import {createServer} from 'node:http';
import {readFile} from 'node:fs/promises';
import assert from 'node:assert/strict';
const {chromium}=await import(process.env.MINI_PLAYWRIGHT_MODULE || 'playwright');
const root=new URL('../server/src/main/resources/static/',import.meta.url);
const server=createServer(async(req,res)=>{
 const file=new URL(req.url,'http://localhost').pathname.slice(1);
 if(!['ui-kit.html','ui-kit.js','ui.js','ui.css','tokens.css','icons/icon.js','icons/icons.svg','fonts/inter-latin-wght-normal.woff2','fonts/fraunces-latin-wght-normal.woff2','fonts/jetbrains-mono-latin-wght-normal.woff2'].includes(file)){res.writeHead(404).end();return}
 res.setHeader('Content-Type',file.endsWith('.svg')?'image/svg+xml':file.endsWith('.woff2')?'font/woff2':file.endsWith('.js')?'text/javascript':file.endsWith('.css')?'text/css':'text/html');
 res.end(await readFile(new URL(file,root)));
});
await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
let browser;
try{
 browser=await chromium.launch({headless:true});
 for(const width of [1440,390])for(const theme of ['light','dark']){
  const page=await browser.newPage({viewport:{width,height:900}});
  const errors=[];page.on('pageerror',error=>errors.push(error.message));
  await page.goto(`http://127.0.0.1:${server.address().port}/ui-kit.html?sample=${theme}`);
  await page.locator('.ui-product').first().waitFor();
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false,'水平溢位');
  for(const variant of ['', '--small','--secondary','--icon','--line','--brand']){
   const button=page.locator(variant?`.ui-button${variant}[aria-busy=true]`:'.ui-button[aria-busy=true]:not([class*="ui-button--"])').first();
   const handle=await button.elementHandle();// 移除 aria-busy 後 locator 會失配，改用元素控制代碼量測前後尺寸。
   const before=await handle.boundingBox();
   assert.equal(await button.evaluate(el=>getComputedStyle(el,'::after').position),'absolute');
   await handle.evaluate(el=>el.removeAttribute('aria-busy'));
   const after=await handle.boundingBox();assert.equal(before.width,after.width);assert.equal(before.height,after.height);
   await handle.evaluate(el=>el.setAttribute('aria-busy','true'));
  }
  await page.emulateMedia({reducedMotion:'reduce'});
  assert.equal(await page.locator('.ui-button[aria-busy=true]').first().evaluate(el=>getComputedStyle(el,'::after').animationName),'none');
  assert.equal(await page.locator('#input-loading').isVisible(),true);
  const trigger=page.locator('[data-open=drawer]');await trigger.click();
  const drawer=page.locator('#drawer');assert.equal(await drawer.evaluate(el=>el.open),true);
  // 增加內容確認底部操作列不隨內容捲走。
  await drawer.locator('.ui-drawer__content').evaluate(el=>{for(let i=0;i<50;i++)el.append(document.createElement('p'));el.firstElementChild.textContent='茶葉 × 1・$120';for(const p of el.querySelectorAll('p'))p.textContent='茶葉 × 1・$120'});
  const footer=await drawer.locator('.ui-drawer__footer').boundingBox();assert.ok(footer.y+footer.height<=901);
  const action=await drawer.locator('.ui-button--brand').boundingBox();assert.ok(action.width>300);
  for(let i=0;i<8;i++){await page.keyboard.press('Tab');// 原生 dialog 在最後一個元素後會讓焦點短暫移到瀏覽器介面（activeElement 為 body），但絕不會落到背後頁面的控制項。
  assert.equal(await page.evaluate(()=>{const a=document.activeElement;return a===document.body||document.querySelector('#drawer').contains(a)}),true)}
  await page.keyboard.press('Escape');assert.equal(await drawer.evaluate(el=>el.open),false);assert.equal(await trigger.evaluate(el=>el===document.activeElement),true);
  await trigger.click();await drawer.getByRole('button',{name:'關閉購物袋',exact:true}).click();assert.equal(await trigger.evaluate(el=>el===document.activeElement),true);
  assert.deepEqual(errors,[]);console.log(`PASS ${width}px ${theme}：無溢位、六種按鈕載入尺寸、減少動態、輸入提示、抽屜固定底部／Tab／Escape／關閉焦點`);
  await page.close();
 }
}finally{await browser?.close();await new Promise(resolve=>server.close(resolve))}
