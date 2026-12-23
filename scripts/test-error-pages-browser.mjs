// 靜態畫面測試不取代 Spring 錯誤派送、權限與維護切換驗證。
import {createServer} from 'node:http';
import {readFile} from 'node:fs/promises';
import assert from 'node:assert/strict';
const {chromium} = await import(process.env.MINI_PLAYWRIGHT_MODULE || 'playwright');
const root = new URL('../server/src/main/resources/static/', import.meta.url);
const allowed = new Set(['tokens.css','theme.js','favicon.svg','icons/icons.svg', 'fonts/inter-latin-wght-normal.woff2','fonts/fraunces-latin-wght-normal.woff2', ...['404','500','403','503'].map(code => `error/${code}.html`)]);
const server = createServer(async (req,res) => {
 const path = new URL(req.url, 'http://localhost').pathname.slice(1);
 if (!allowed.has(path)) { res.writeHead(404).end(); return; }
 try {
  res.setHeader('Content-Type', path.endsWith('.css') ? 'text/css' : path.endsWith('.js') ? 'text/javascript' : path.endsWith('.svg') ? 'image/svg+xml' : path.endsWith('.woff2') ? 'font/woff2' : 'text/html');
  res.end(await readFile(new URL(path, root)));
 } catch { res.writeHead(500).end(); }
});
let browser;
try {
 await new Promise((resolve,reject) => {server.once('error',reject);server.listen(0,'127.0.0.1',resolve)});
 browser = await chromium.launch({headless:true});
 for (const width of [390,1440]) for (const theme of ['light','dark']) for (const code of ['404','500','403','503']) {
  const page = await browser.newPage({viewport:{width,height:900}});
  await page.addInitScript(mode => localStorage.setItem('mini-theme',mode), theme);
  const errors=[];page.on('pageerror', e=>errors.push(e.message));
  await page.goto(`http://127.0.0.1:${server.address().port}/error/${code}.html`);
  assert.equal(await page.locator('h1').count(),1);
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth > innerWidth),false);
  assert.equal(await page.locator('html').getAttribute('data-theme'),theme);
  for (const control of await page.locator('a,button').all()) {
   if (!await control.isVisible()) continue;
   const box = await control.boundingBox();
   const label = await control.evaluate(el => ({
    tag: el.tagName.toLowerCase(),
    text: el.textContent.trim().replace(/\s+/g, ' '),
    ariaLabel: el.getAttribute('aria-label'),
   }));
   assert.ok(box && box.height >= 44 && box.width >= 44,
    `${code} ${width}px ${theme}：${label.tag} 文字=${JSON.stringify(label.text)} aria-label=${JSON.stringify(label.ariaLabel)} 尺寸=${box ? `${box.width}×${box.height}px` : '無邊界框'}，至少需要 44×44px`);
  }
  const contrasts = await page.evaluate(() => {
   const luminance = value => {
    const channels = value.match(/[\d.]+/g).slice(0,3).map(Number).map(v => {
     v /= 255; return v <= .04045 ? v / 12.92 : ((v + .055) / 1.055) ** 2.4;
    });
    return channels[0] * .2126 + channels[1] * .7152 + channels[2] * .0722;
   };
   return [...document.querySelectorAll('h1,.error-copy,.error-note,.error-code,.error-actions .btn,.error-nav a,.admin-label')].filter(el => el.getClientRects().length).map(el => {
    let parent = el;
    while (parent && getComputedStyle(parent).backgroundColor === 'rgba(0, 0, 0, 0)') parent = parent.parentElement;
    const fg = luminance(getComputedStyle(el).color);
    const bg = luminance(getComputedStyle(parent || document.body).backgroundColor);
    return {text:el.textContent,ratio:(Math.max(fg,bg)+.05)/(Math.min(fg,bg)+.05)};
   });
  });
  for (const result of contrasts) assert.ok(result.ratio >= 4.5, `${result.text} 對比 ${result.ratio}`);
  await page.keyboard.press('Tab');
  assert.equal(await page.locator('.logo').evaluate(el=>el===document.activeElement),true);
  for(const button of await page.locator('button:disabled').all()) assert.equal(await button.isDisabled(),true);
  if (['500','503'].includes(code)) assert.equal(await page.locator('#retry').getAttribute('href'),'/');
  await page.locator('[data-theme-toggle]').click();
  assert.notEqual(await page.locator('html').getAttribute('data-theme'),theme);
  assert.deepEqual(errors,[]);
  console.log(`通過 ${code} ${width}px ${theme}`);await page.close();
 }
} finally {await browser?.close();if(server.listening) await new Promise(resolve=>server.close(resolve));}
