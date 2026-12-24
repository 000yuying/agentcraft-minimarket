// 需先啟動示範服務；使用真實後端建立一筆訂單，走完搜尋、揀貨與完成。
import { baseUrl } from './local-env.mjs';
import { chromium } from 'playwright';
import assert from 'node:assert/strict';
const { MINI_ADMIN_USER: user, MINI_ADMIN_PASSWORD: password, MINI_SHOTS: shots } = process.env;
if (!user || !password) throw new Error('請以環境變數提供 MINI_ADMIN_USER、MINI_ADMIN_PASSWORD。');
const browser = await chromium.launch({ headless: true });
try {
 for (const [width, height, theme] of [[1440, 1000, 'light'], [1440, 1000, 'dark'], [390, 844, 'light'], [390, 844, 'dark']]) {
  const context = await browser.newContext({ viewport: { width, height }, colorScheme: theme });
  await context.addInitScript(value => localStorage.setItem('mini-theme', value), theme);
  const page = await context.newPage(); page.setDefaultTimeout(10000);
  const errors = []; page.on('pageerror', error => errors.push(error.message));
  const shot = async name => { if (shots) await page.screenshot({ path: `${shots}/${name}-${width}-${theme}.png` }); };
  const fits = async () => assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true, '沒有水平捲動');
  await page.goto(new URL('/', baseUrl).href);
  const order = await page.evaluate(async () => {
   const products = (await (await fetch('/api/products')).json()).filter(item => item.stock > 3).slice(0, 2);
   const response = await fetch('/api/orders', { method: 'POST', headers: { 'Content-Type': 'application/json', 'Idempotency-Key': crypto.randomUUID() }, body: JSON.stringify({ lines: products.map(item => ({ productId: item.id, quantity: 2 })), phoneLast3: '678' }) });
   if (!response.ok) throw new Error(`建立訂單失敗 ${response.status}`);
   return response.json();
  });
  await page.goto(new URL('/admin', baseUrl).href);
  await page.getByLabel('帳號', { exact: true }).fill(user);
  await page.getByLabel('密碼', { exact: true }).fill(password);
  await page.getByRole('button', { name: '登入', exact: true }).click();
  await page.waitForURL('**/admin');

  const find = page.getByRole('searchbox', { name: '搜尋訂單編號' });
  await find.fill('不存在的編號'); await find.press('Enter'); await page.getByText('找不到符合').waitFor(); await fits();
  // 搜尋文字只能當純文字顯示，不可被當成 HTML 執行。
  const hostile = '<img src=x onerror=window.pwned=1>';
  await find.fill(hostile); await find.press('Enter'); await page.getByText(`找不到符合「${hostile}」`).waitFor();
  assert.equal(await page.evaluate(() => window.pwned ?? document.querySelectorAll('.state-empty img').length), 0);
  await find.fill(order.orderNumber); await page.getByRole('button', { name: '搜尋' }).click();
  await page.waitForURL(url => url.searchParams.get('q') === order.orderNumber);
  assert.equal(await page.locator('tbody tr').count(), 1); await shot('search');
  assert.equal(await page.evaluate(() => document.documentElement.dataset.theme), theme, '主題已套用');
  assert.ok((await page.locator('.rail').boundingBox()).height < (width < 640 ? 80 : 1001), '導覽列沒有被撐高');
  await page.getByRole('link', { name: order.orderNumber }).click();

  await page.getByRole('heading', { name: `訂單 ${order.orderNumber}` }).waitFor();
  await page.getByText('678', { exact: true }).waitFor();
  assert.equal(await page.getByRole('checkbox').count(), 0, '開始備貨前不能勾選');
  await page.getByRole('button', { name: '開始備貨' }).click();
  await page.getByRole('button', { name: '還有 2 項沒揀' }).waitFor();
  await page.getByRole('checkbox').first().check(); await page.getByText('已揀 1／2').waitFor(); await fits(); await shot('pick');
  assert.equal(await page.getByRole('button', { name: '還有 1 項沒揀' }).isDisabled(), true);
  await page.reload(); await page.getByText('已揀 1／2').waitFor(); // 重新整理後進度仍在
  // 另一個分頁勾第二項：兩邊都保留彼此的勾選。
  const second = await context.newPage(); await second.goto(page.url());
  await second.getByRole('checkbox').nth(1).check(); await page.getByText('已揀 2／2').waitFor(); await second.close();
  const complete = page.getByRole('button', { name: '標記完成' });
  await context.setOffline(true); await page.waitForFunction(() => document.querySelector('[data-pick-submit]').disabled);
  await context.setOffline(false); await page.waitForFunction(() => !document.querySelector('[data-pick-submit]').disabled);
  // 送出失敗時勾選仍在。
  await page.route('**/status', route => route.fulfill({ status: 503, body: '' }), { times: 1 });
  const detail = page.url(); await complete.click(); await page.waitForURL('**/status'); await page.goto(detail); await page.getByText('已揀 2／2').waitFor();
  await complete.click(); await page.getByText('這筆訂單已完成。').waitFor(); await fits(); await shot('done');
  assert.equal(await page.locator('.order-history li').count(), 3);
  assert.equal(await page.evaluate(() => Object.keys(localStorage).some(key => key.startsWith('minimarket-pick-'))), false, '完成後清掉勾選紀錄');
  assert.deepEqual(errors, []);
  console.log(`PASS ${width}px ${theme}：搜尋、明細、揀貨、重新整理、離線與完成`);
  await context.close();
 }
} finally { await browser.close(); }
