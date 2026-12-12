'use strict';
const $ = id => document.getElementById(id);
const money = value => `$ ${Number(value).toLocaleString('zh-TW', {maximumFractionDigits:2})}`;
const escape = value => String(value).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const storage = {get(key) {try{return localStorage.getItem(key);}catch{return null;}}, set(key,value) {try{localStorage.setItem(key,value);}catch{$('feedback').textContent='瀏覽器無法保存資料，請先記下訂單識別碼。';}}};
const LOW_STOCK = 5;
let products = [], category = '全部', cart = [], quote = null, quotedCart = null, revision = 0, busy = false, retryKey = null;
try { const saved = JSON.parse(storage.get('mini-cart') || '[]'); if(Array.isArray(saved)) cart = saved.filter(l => Number.isSafeInteger(l.productId) && l.productId>0 && Number.isSafeInteger(l.quantity) && l.quantity>0).filter((l,i,a)=>a.findIndex(x=>x.productId===l.productId)===i); } catch {}

async function api(path, body, key) {
 const response = await fetch(path, {method:body?'POST':'GET',headers:body?{'Content-Type':'application/json',...(key?{'Idempotency-Key':key}:{})}:{},body:body?JSON.stringify(body):undefined, signal:AbortSignal.timeout(15000)});
 const data = await response.json();
 if(!response.ok) throw new Error(data.error || (response.status===404?'找不到訂單，請確認識別碼。':'無法完成操作，請稍後重試。'));
 return data;
}
function message(error) {return error.name==='TimeoutError'?'連線逾時，請稍後重試。':error instanceof TypeError?'無法連接商店，請檢查連線後重試。':error.message;}
const safePhoto = p => p?.illustration && /^\/products\/[a-z0-9-]+\.webp$/.test(p.illustration) ? p.illustration : null;
// 分類圖示只使用既有文字色，不依賴外部圖片。
const categoryPaths = {
 '茶葉': 'M5 19C5 9 11 4 20 4c0 9-5 15-15 15Zm0 0L16 8',
 '咖啡': 'M4 7h12v9a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4V7Zm12 1h2a3 3 0 0 1 0 6h-2M7 3v2m5-2v2',
 '零食': 'M6 3h12l-1 5 2 13H5L7 8 6 3Zm1 5h10M9 12h6m-6 4h6',
 '飲品': 'M6 7h12l-2 14H8L6 7Zm6 0 2-5h4M7 11h10',
 '調味料': 'M9 3h6v4l3 4v10H6V11l3-4V3Zm0 4h6M6 14h12',
 '日用品': 'M7 8h10v13H7V8Zm3 0V4h7m-7-2h6m1 2h3',
};
function imageFallback(p) {
 const path = (Object.hasOwn(categoryPaths,p?.category) ? categoryPaths[p.category] : null) || 'M4 7h16v14H4V7Zm0 0 8-4 8 4M12 7v14';
 return `<span class="image-fallback" role="img" aria-label="${escape(p?.name || '商品')}：商品圖片準備中"${safePhoto(p)?' hidden':''}><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${path}"/></svg><span>商品圖片準備中</span></span>`;
}
const image = p => (safePhoto(p) ? `<img src="${safePhoto(p)}" alt="${escape(p.name)}" loading="lazy" decoding="async" width="600" height="600">` : '') + imageFallback(p);
function guardImages(root) {
 root.querySelectorAll('img').forEach(img=>{
  const fallback = img.nextElementSibling;
  const showFallback = () => {fallback.hidden=false;img.remove();};
  img.addEventListener('error',showFallback,{once:true});
  if(img.complete && img.naturalWidth===0) showFallback();
 });
}
const query = () => $('search').value.trim().toLocaleLowerCase();

function renderCategories() {
 const names = [...new Set(products.map(p=>p.category))];
 const counts = Object.fromEntries(names.map(c=>[c, products.filter(p=>p.category===c).length]));
 $('categories').innerHTML = [['全部', products.length], ...names.map(c=>[c, counts[c]])].map(([c,n])=>`<button type="button" aria-pressed="${c===category}" data-category="${escape(c)}">${escape(c)}<span class="num" aria-hidden="true">${n}</span></button>`).join('');
}

// 主打與提示卡完全由商品資料推算，不寫死商品名稱。
function renderPromo() {
 const inStock = products.filter(p=>p.stock>0);
 if(!inStock.length){$('promo').hidden=true;return;}
 const byStock = [...inStock].sort((a,b)=>a.stock-b.stock||a.id-b.id);
 const lowest = byStock[0];
 const rest = inStock.filter(p=>p.id!==lowest.id);
 const pool = rest.filter(p=>p.stock<=10).length ? rest.filter(p=>p.stock<=10) : (rest.length ? rest : inStock);
 const hero = [...pool].sort((a,b)=>b.unitPrice-a.unitPrice||a.id-b.id)[0];
 const cheapest = [...inStock].sort((a,b)=>a.unitPrice-b.unitPrice||a.id-b.id)[0];
 const heroStock = hero.stock<=10 ? `只剩 ${hero.stock} 件` : `現貨 ${hero.stock} 件`;
 $('promo').innerHTML = `<div class="hero"><div><div class="hero-kicker">本週主打・${escape(hero.category)}</div><div id="hero-title" class="hero-title">${escape(hero.name)}<br>${heroStock}</div><button type="button" class="btn hero-add" data-add="${hero.id}" aria-describedby="hero-title" ${busy?'disabled':''}>加入購物車 ${money(hero.unitPrice)}</button></div><div class="hero-art">${image(hero)}</div></div>
 <div class="tips"><div class="tip tip-warning"><div class="tip-label">快沒貨了</div><div class="tip-text">${escape(lowest.name)} 剩 ${lowest.stock} 件</div></div>
 <div class="tip tip-success"><div class="tip-label">${escape(cheapest.category)}最低價</div><div class="tip-text">${escape(cheapest.name)} <span class="num">${money(cheapest.unitPrice)}</span></div></div></div>`;
 $('promo').hidden=false;
 guardImages($('promo'));
}

function card(p) {
 const sold = p.stock===0, low = !sold && p.stock<=LOW_STOCK;
 const tag = sold ? '<span class="tag tag-danger">已售完</span>' : low ? `<span class="tag tag-warning">剩 ${p.stock} 件</span>` : '';
 const button = sold ? `<button type="button" class="btn" disabled>已售完</button>` : `<button type="button" class="btn btn-primary" data-add="${p.id}" aria-label="將${escape(p.name)}加入購物車" ${busy?'disabled':''}>加入購物車</button>`;
 return `<article class="product${sold?' sold':''}" data-product="${p.id}">${tag}<div class="art">${image(p)}</div><span class="category">${escape(p.category)}</span><h3>${escape(p.name)}</h3><div class="price-row"><span class="price num">${money(p.unitPrice)}</span><span class="stock num">庫存 ${p.stock}</span></div>${button}</article>`;
}
function renderProducts() {
 renderCategories();
 const q = query();
 const shown = products.filter(p=>(category==='全部'||p.category===category)&&p.name.toLocaleLowerCase().includes(q));
 $('list-title').textContent = q ? `「${$('search').value.trim()}」的搜尋結果` : category==='全部' ? '全部商品' : category;
 $('list-count').textContent = `共 ${shown.length} 項`;
 $('products').innerHTML = shown.map(card).join('') || `<p class="empty">找不到符合的商品。請換個關鍵字，或選「全部」分類再試一次。</p>`;
 guardImages($('products'));
}
async function loadProducts() {
 $('catalog-message').textContent='';
 const timer = setTimeout(()=>{$('products').innerHTML=Array.from({length:8},()=>'<div class="skeleton" aria-hidden="true"></div>').join('');$('catalog-message').textContent='商品載入中…';},300);
 try {products=await api('/api/products'); clearTimeout(timer);$('catalog-message').textContent='';renderPromo();renderProducts();renderCart();}
 catch(error) {clearTimeout(timer);$('products').innerHTML='';$('catalog-message').innerHTML=`<p class="danger">${escape(message(error))}</p><button id="retry-products" type="button" class="btn">重試</button>`;$('retry-products').onclick=loadProducts;}
}
function estimate() {return cart.reduce((sum,l)=>sum+(products.find(p=>p.id===l.productId)?.unitPrice||0)*l.quantity,0);}
function renderCart() {
 const count=cart.reduce((n,l)=>n+l.quantity,0);
 document.querySelectorAll('[data-count]').forEach(el=>el.textContent=count);
 document.querySelectorAll('[data-cart-total]').forEach(el=>el.textContent=money(quote?quote.total:estimate()));
 $('cart-lines').innerHTML=cart.map(l=>{const p=products.find(p=>p.id===l.productId);const name=escape(p?.name||'商品已下架');return `<article class="cart-line"><div class="thumb">${image(p)}</div><div><h3>${name}</h3><div class="unit num">${p?money(p.unitPrice):'—'} / 件</div></div><div class="cart-controls"><div class="quantity"><button type="button" data-change="${l.productId}" data-delta="-1" aria-label="減少${escape(p?.name||'商品')}數量" ${busy||l.quantity<=1?'disabled':''}>－</button><span class="num" aria-label="數量">${l.quantity}</span><button type="button" data-change="${l.productId}" data-delta="1" aria-label="增加${escape(p?.name||'商品')}數量" ${busy||!p||l.quantity>=p.stock?'disabled':''}>＋</button></div><button type="button" class="remove" aria-label="移除${escape(p?.name||'商品')}" data-remove="${l.productId}" ${busy?'disabled':''}>移除</button><strong class="num">${quote?money(quote.lines.find(x=>x.productId===l.productId)?.subtotal||0):'—'}</strong></div></article>`;}).join('')||'<p class="empty">購物車還沒有商品。選好商品後按「加入購物車」。</p>';
 guardImages($('cart-lines'));
 $('total').textContent=quote?money(quote.total):'—';$('checkout').disabled=!quote||busy;
}
async function requote() {
 const current=++revision;quote=null;quotedCart=null;retryKey=null;renderCart();
 storage.set('mini-cart',JSON.stringify(cart));
 if(!cart.length){$('quote-message').textContent='';return;}
 $('quote-message').textContent='計算中…';
 const snapshot=JSON.parse(JSON.stringify(cart));
 try {const result=await api('/api/cart/quote',{lines:snapshot});if(current!==revision)return;quote=result;quotedCart=snapshot;$('quote-message').textContent='價格已依伺服器更新';renderCart();}
 catch(error){if(current!==revision)return;$('quote-message').innerHTML=`<span class="danger">${escape(message(error))} 請調整商品數量或重試。</span> <button id="retry-quote" type="button" class="btn">重新報價</button>`;$('retry-quote').onclick=requote;}
}
function changeCart(id, delta, remove=false) {
 if(busy)return;
 const p=products.find(p=>p.id===id), existing=cart.find(l=>l.productId===id);
 if(remove){cart=cart.filter(l=>l.productId!==id);}else if(p){const quantity=(existing?.quantity||0)+delta;if(quantity<1||quantity>p.stock)return;if(existing)existing.quantity=quantity;else cart.push({productId:id,quantity});}
 requote();$('feedback').textContent=remove?'已移除商品':`已更新購物車${p?`：${p.name}`:''}`;
}
$('categories').onclick=e=>{const button=e.target.closest('[data-category]');if(button){category=button.dataset.category;renderProducts();}};
$('search').oninput=renderProducts;
$('search-form').onsubmit=e=>{e.preventDefault();renderProducts();$('list-title').scrollIntoView({block:'nearest'});};
const addHandler=e=>{const button=e.target.closest('[data-add]');if(button)changeCart(Number(button.dataset.add),1);};
$('products').onclick=addHandler;$('promo').onclick=addHandler;
$('cart').onclick=e=>{const button=e.target.closest('button');if(!button)return;if(button.dataset.change)changeCart(Number(button.dataset.change),Number(button.dataset.delta));if(button.dataset.remove)changeCart(Number(button.dataset.remove),0,true);};
const cartDialog=$('cart-dialog');
let opener=null;
$('open-cart').onclick=()=>{opener=document.activeElement;cartDialog.showModal();$('cart').focus();};
$('close-cart').onclick=()=>cartDialog.close();
cartDialog.addEventListener('click',e=>{if(e.target===cartDialog)cartDialog.close();});
cartDialog.addEventListener('close',()=>{if(opener&&!$('success-dialog').open)opener.focus();});
const states={NEW:['info','● 新訂單'],PREPARING:['warning','● 備貨中'],COMPLETED:['success','✓ 已完成']};
function renderOrder(target,order,copy=false){const state=states[order.status]||['info','處理中'];target.innerHTML=`<div class="order-result"><label class="field" for="${copy?'success':'lookup'}-code">訂單識別碼</label><div class="copy-row"><input id="${copy?'success':'lookup'}-code" class="input order-code mono" readonly value="${escape(order.id)}">${copy?'<button type="button" class="btn copy-order">複製</button>':''}</div>${copy?'<p class="copy-feedback small" role="status"></p>':''}<p><span class="tag tag-${state[0]}">${state[1]}</span> <span class="muted small">建立時間：${escape(new Date(order.createdAt).toLocaleString('zh-TW',{timeZone:'Asia/Taipei',hour12:false}))}</span></p><ul class="order-lines">${order.lines.map(l=>`<li><span class="order-line-name"><span class="thumb">${image(products.find(p=>p.id===l.productId))}</span><span>${escape(l.name)} × ${l.quantity}</span></span><strong class="num">${money(l.subtotal)}</strong></li>`).join('')}</ul><p class="order-total">總額 <strong class="num">${money(order.total)}</strong></p></div>`;
 guardImages(target);
 if(copy)target.querySelector('.copy-order').onclick=async()=>{const feedback=target.querySelector('.copy-feedback');try{await navigator.clipboard.writeText(order.id);feedback.textContent='已複製';}catch{target.querySelector('input').select();feedback.textContent='無法自動複製，已選取識別碼，請手動複製。';}};
}
$('checkout').onclick=async()=>{
 if(!quote||!quotedCart||busy)return;
 busy=true;renderCart();renderProducts();$('quote-message').textContent='正在建立訂單…';if(!retryKey) {
  try {const pending=JSON.parse(storage.get('mini-pending-order')||'null');if(pending&&JSON.stringify(pending.lines)===JSON.stringify(quotedCart)&&/^[a-f0-9-]{36}$/i.test(pending.key))retryKey=pending.key;}catch{}
  retryKey ||= crypto.randomUUID();
 }
 storage.set('mini-pending-order',JSON.stringify({key:retryKey,lines:quotedCart}));
 try {const order=await api('/api/orders',{lines:quotedCart},retryKey);storage.set('mini-last-order',order.id);storage.set('mini-pending-order','null');$('order-id').value=order.id;cart=[];await requote();renderOrder($('success-result'),order,true);$('success-dialog').showModal();cartDialog.close();await loadProducts();}
 catch(error){$('quote-message').textContent=`${message(error)} 購物車已保留，可重試建立訂單。`;}
 finally{busy=false;renderCart();renderProducts();renderPromo();}
};
$('close-success').onclick=()=>$('success-dialog').close();
$('success-dialog').addEventListener('close',()=>$('search').focus());
$('order-id').value=storage.get('mini-last-order')||'';
$('lookup-form').onsubmit=async e=>{e.preventDefault();const id=$('order-id').value.trim();if(!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id)){$('lookup-message').textContent='識別碼格式不正確，請貼上完整的訂單識別碼。';return;}$('lookup-message').textContent='查詢中…';$('lookup-result').innerHTML='';try{const order=await api(`/api/orders/${id}`);renderOrder($('lookup-result'),order);$('lookup-message').textContent='已找到訂單';}catch(error){$('lookup-message').textContent=message(error);}};
renderCart();
loadProducts().then(()=>{if(cart.length)requote();});

function showLookupPage() {
 const lookup = location.hash === '#lookup';
 document.querySelector('.shop').classList.toggle('lookup-page', lookup);
 document.querySelector('.shop > .categories').hidden = lookup;
 for (const id of ['promo', 'products', 'catalog-message']) document.getElementById(id).classList.toggle('lookup-page-hidden', lookup);
 document.querySelector('.list-head').classList.toggle('lookup-page-hidden', lookup);
 document.getElementById('lookup').hidden = !lookup;
 if (lookup) document.getElementById('order-id').focus();
}
window.addEventListener('hashchange', showLookupPage);
showLookupPage();
