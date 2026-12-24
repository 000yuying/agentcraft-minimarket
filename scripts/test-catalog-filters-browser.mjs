// 需先啟動示範服務；用真實商品走過篩選、排序、網址還原與手機面板。
import { baseUrl } from './local-env.mjs';
import { chromium } from 'playwright';
import assert from 'node:assert/strict';
const { MINI_SHOTS: shots } = process.env;
const browser = await chromium.launch({ headless: true });
try {
 for (const [width, height, theme] of [[1440, 1000, 'light'], [1440, 1000, 'dark'], [390, 844, 'light'], [390, 844, 'dark']]) {
  const context = await browser.newContext({ viewport: { width, height } });
  await context.addInitScript(value => localStorage.setItem('mini-theme', value), theme);
  const page = await context.newPage(); page.setDefaultTimeout(8000);
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  const mobile = width < 1024, dialog = page.locator('#filter-dialog');
  const shot = async name => { if (shots) { await page.waitForTimeout(400); await page.screenshot({ path: `${shots}/${name}-${width}-${theme}.png` }); } };
  const prices = async () => (await page.locator('#products .price').allTextContents()).map(text => Number(text.replace(/[$,]/g, '')));
  const total = () => page.locator('#products [data-product]').count();
  await page.goto(new URL('/', baseUrl).href); await page.locator('#products [data-product]').first().waitFor();
  const all = await total();
  await page.evaluate(() => document.documentElement.style.scrollBehavior = 'auto');
  await page.locator('#catalog').evaluate(el => el.scrollIntoView());

  if (mobile) {
   await page.locator('#open-filters').click(); await dialog.waitFor();
   await dialog.getByRole('radio', { name: '$200 以下' }).check(); await shot('filter-panel');
   assert.match(await page.locator('#apply-filters').textContent(), /^看 \d+ 樣商品$/);
   assert.equal(await total(), all, '按下前不套用');
   await page.keyboard.press('Escape'); assert.equal(await total(), all, '關閉面板就放棄');
   assert.equal(await page.evaluate(() => document.activeElement.id), 'open-filters');
   await page.locator('#open-filters').click(); await dialog.getByRole('radio', { name: '$200 以下' }).check(); await dialog.getByRole('switch', { name: '只看有現貨' }).click();
   await page.locator('#apply-filters').click(); await dialog.waitFor({ state: 'hidden' });
  } else {
   await page.getByRole('radio', { name: '$200 以下' }).check();
   await page.getByRole('switch', { name: '只看有現貨' }).click();
  }
  assert.ok(await total() < all); assert.ok((await prices()).every(price => price <= 200));
  await page.getByLabel('排序').selectOption('price_desc');
  const sorted = await prices(); assert.deepEqual(sorted, [...sorted].sort((a, b) => b - a));
  assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true, '沒有水平捲動');
  for (const selector of ['#sort', '#active-filters button', ...(mobile ? ['#open-filters'] : ['.price-options span', '.stock-only'])]) assert.ok((await page.locator(selector).first().boundingBox()).height >= 44, selector);
  await shot('filtered');

  // 重新整理或分享網址，條件不變。
  const count = await total(); await page.reload(); await page.locator('#products [data-product]').first().waitFor();
  assert.equal(await total(), count); assert.equal(await page.getByLabel('排序').inputValue(), 'price_desc');
  // 條件可單獨移除，焦點留在條件列。
  await page.getByRole('button', { name: '移除條件：只看有現貨' }).click();
  assert.equal(await page.evaluate(() => document.activeElement.closest('#active-filters') !== null), true);
  // 沒有結果時可一鍵清除。
  await page.locator('#search').fill('不存在的商品'); await page.locator('#products').getByRole('button', { name: '清除條件' }).click();
  assert.equal(await total(), all); assert.equal(await page.locator('#active-filters').isHidden(), true);
  assert.equal(new URL(page.url()).searchParams.has('price'), false);
  // 看不懂的網址不會變成空白列表。
  await page.goto(new URL('/?category=沒有的分類&price=x&sort=y', baseUrl).href); await page.locator('#products [data-product]').first().waitFor();
  assert.equal(await total(), all);
  assert.deepEqual(errors, []);
  console.log(`PASS ${width}px ${theme}：篩選、排序、網址還原、移除條件與空結果`);
  await context.close();
 }
} finally { await browser.close(); }
