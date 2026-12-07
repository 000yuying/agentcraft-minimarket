const $ = id => document.getElementById(id);
let pending = null;
let busy = false;
const inputs = new Map();
async function api(path, options = {}) {
  const response = await fetch(path, { ...options, headers: { 'Content-Type': 'application/json', ...options.headers } });
  const body = await response.json();
  if (!response.ok) throw new Error(body.error || `請求失敗 (${response.status})`);
  return body;
}
async function run(action) {
  if (busy) return;
  busy = true;
  try { $('status').textContent = '處理中…'; await action(); $('status').textContent = '完成'; }
  catch (error) { $('status').textContent = error.message; }
  finally { busy = false; }
}
function money(value) { return Number(value).toLocaleString('zh-TW', { style: 'currency', currency: 'TWD' }); }
async function load() {
  const products = await api('/api/products');
  $('products').replaceChildren(); inputs.clear();
  for (const product of products) {
    const row = document.createElement('li');
    const label = document.createElement('label');
    label.textContent = `${product.name} · ${money(product.unitPrice)} · 庫存 ${product.stock}　數量 `;
    const input = document.createElement('input'); input.type = 'number'; input.min = '0'; input.max = String(product.stock); input.value = '0';
    input.addEventListener('input', () => { pending = null; $('submit').disabled = true; $('quote-result').textContent = '購物車已變更，請重新計算'; });
    label.append(input); row.append(label); $('products').append(row); inputs.set(product.id, input);
  }
  if (!products.length) $('products').textContent = '尚無可購買商品，請由管理者載入示範商品。';
}
function lines() {
  const result = [];
  for (const [productId, input] of inputs) {
    const quantity = Number(input.value);
    if (!Number.isSafeInteger(quantity) || quantity < 0) throw new Error('數量須為非負整數');
    if (quantity) result.push({ productId, quantity });
  }
  return result;
}
function showOrder(order) {
  $('order-id').value = order.id;
  try { localStorage.setItem('minimarket-last-order', order.id); } catch {}
  $('order').textContent = `訂單 ${order.id}\n${order.lines.map(line => `${line.name} × ${line.quantity} = ${money(line.subtotal)}`).join('\n')}\n總額 ${money(order.total)}\n訂單已保存，尚未付款。`;
}
$('reload').onclick = () => run(load);
$('quote').onclick = () => run(async () => {
  const cart = { lines: lines() };
  const quote = await api('/api/cart/quote', { method: 'POST', body: JSON.stringify(cart) });
  pending = { key: crypto.randomUUID(), cart };
  $('quote-result').textContent = quote.lines.map(line => `${line.name} × ${line.quantity} = ${money(line.subtotal)}`).join('\n') + `\n總額 ${money(quote.total)}；提交時會重新驗證價格與庫存。`;
  $('submit').disabled = false;
});
$('submit').onclick = () => run(async () => {
  if (!pending) throw new Error('請先計算購物車');
  const order = await api('/api/orders', { method: 'POST', headers: { 'Idempotency-Key': pending.key }, body: JSON.stringify(pending.cart) });
  showOrder(order); pending = null; $('submit').disabled = true; $('quote-result').textContent = ''; await load();
});
$('lookup').onclick = () => run(async () => {
  const id = $('order-id').value.trim();
  if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id)) throw new Error('請輸入有效訂單識別碼');
  showOrder(await api(`/api/orders/${encodeURIComponent(id)}`));
});
try { $('order-id').value = localStorage.getItem('minimarket-last-order') || ''; } catch {}
run(load);
