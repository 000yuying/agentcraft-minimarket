import {icon} from './icons/icon.js';
'use strict';
const $ = id => document.getElementById(id);
const money = value => `$${Number(value).toLocaleString('zh-TW', {maximumFractionDigits:2})}`;
const escape = value => String(value).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const storage = {get(key) {try{return localStorage.getItem(key);}catch{return null;}}, set(key,value) {try{localStorage.setItem(key,value);}catch{$('feedback').textContent='瀏覽器無法保存資料，請先記下訂單識別碼。';}}};
import {initCartDrawer} from './cart-drawer.js';
const LOW_STOCK = 5;
let products = [], category = '全部', cart = [], quote = null, quotedCart = null, revision = 0, busy = false, retryKey = null, removedLine = null;
try { const saved = JSON.parse(storage.get('mini-cart') || '[]'); if(Array.isArray(saved)) cart = saved.filter(l => Number.isSafeInteger(l.productId) && l.productId>0 && Number.isSafeInteger(l.quantity) && l.quantity>0).filter((l,i,a)=>a.findIndex(x=>x.productId===l.productId)===i); } catch {}

async function api(path, body, key) {
 const response = await fetch(path, {method:body?'POST':'GET',headers:body?{'Content-Type':'application/json',...(key?{'Idempotency-Key':key}:{})}:{},body:body?JSON.stringify(body):undefined, signal:AbortSignal.timeout(15000)});
 const data = await response.json();
 if(!response.ok) throw new Error(data.error || (response.status===404?'找不到訂單，請確認識別碼。':'無法完成操作，請稍後重試。'));
 return data;
}
function message(error) {return error.name==='TimeoutError'?'連線逾時，請稍後重試。':error instanceof TypeError?'無法連接商店，請檢查連線後重試。':error.message;}
const safePhoto = p => p?.illustration && /^\/products\/[a-z0-9-]+\.webp$/.test(p.illustration) ? p.illustration : null;
// 圖片缺漏時顯示 Lucide image-off，只用既有文字色，不依賴外部圖片。
function imageFallback(p) {
 return `<span class="image-fallback" role="img" aria-label="${escape(p?.name || '商品')}：商品圖片準備中"${safePhoto(p)?' hidden':''}>${icon('image-off')}<span>商品圖片準備中</span></span>`;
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
 $('header-categories').innerHTML=['全部',...names].map(c=>`<a href="#catalog" data-category="${escape(c)}" ${c===category?'aria-current="true"':''}>${c==='全部'?'全部商品':escape(c)}</a>`).join('');
 $('categories').innerHTML = [['全部', products.length], ...names.map(c=>[c, counts[c]])].map(([c,n])=>`<button type="button" aria-pressed="${c===category}" data-category="${escape(c)}">${escape(c)}<span class="num" aria-hidden="true">${n}</span></button>`).join('');
}

// 推薦與常備清單只呈現 API 實際回傳的商品。
const picks = {
 '/products/ethiopia-beans.webp':'淺焙，有柑橘和花香。我早上都手沖這支。',
 '/products/oolong.webp':'辦公室回沖三次還很香，最好入門的一包。',
 '/products/jasmine.webp':'花香很乾淨，冰鎮後加一點蜂蜜剛好。',
 '/products/oriental.webp':'天然的蜜香，送長輩不會失手。',
};
const staples = ['/products/soy-sauce.webp','/products/sesame-oil.webp','/products/sea-salt.webp','/products/nuts.webp'];
function curatedButton(p, compact=false) {
 const quantity=cart.find(l=>l.productId===p.id)?.quantity||0;
 const name=quantity&&!compact?`將${escape(p.name)}再加一件到購物車，目前 ${quantity} 件`:`將${escape(p.name)}加入購物車`;
 return `<button type="button" class="btn ${compact?'':'pick-add'} ${quantity?'added':''}" data-add="${p.id}" aria-label="${name}" ${busy||p.stock===0?'disabled':''}>${p.stock===0?(compact?'售完':'已售完'):compact?'+':quantity?`${icon('check')} 已加入 ${quantity}`:'+ 加入'}</button>`;
}
function renderCurated() {
 const selected=Object.keys(picks).map(path=>products.find(p=>p.illustration===path)).filter(Boolean);
 const regular=staples.map(path=>products.find(p=>p.illustration===path)).filter(Boolean);
 $('picks').hidden=!selected.length;$('staples').hidden=!regular.length;
 $('all-products-link').innerHTML=`全部 ${products.length} 樣商品 →`;
 $('picks-products').innerHTML=selected.map(p=>`<article class="product${p.stock===0?' sold':''}"><div class="art">${image(p)}${p.stock===0?'<span class="tag tag-danger">已售完</span>':p.stock<=LOW_STOCK?`<span class="tag tag-warning">剩 ${p.stock} 件</span>`:''}${curatedButton(p)}</div><div class="product-name"><h3>${escape(p.name)}</h3><span class="price num">${money(p.unitPrice)}</span></div><p class="review">「${picks[p.illustration]}」</p></article>`).join('');
 $('staples-products').innerHTML=regular.map(p=>`<article class="staple${p.stock===0?' sold':''}"><div class="art">${image(p)}</div><div><h3>${escape(p.name)}</h3><p class="num">${money(p.unitPrice)}</p>${p.stock===0?'<span class="tag tag-danger">售完</span>':''}</div>${curatedButton(p,true)}</article>`).join('');
 guardImages($('picks-products'));guardImages($('staples-products'));
}

function card(p) {
 const sold = p.stock===0, low = !sold && p.stock<=LOW_STOCK;
 const tag = sold ? '<span class="tag tag-danger">已售完</span>' : low ? `<span class="tag tag-warning">剩 ${p.stock} 件</span>` : '';
 const button = sold ? `<button type="button" class="btn" disabled>已售完</button>` : `<button type="button" class="btn" data-add="${p.id}" aria-label="將${escape(p.name)}加入購物車" ${busy?'disabled':''}>加入購物車</button>`;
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
 const timer = setTimeout(()=>{$('products').innerHTML=Array.from({length:8},()=>'<div class="skeleton" aria-hidden="true"></div>').join('');$('catalog-message').textContent='商品載入中…';for(const id of ['picks-products','staples-products'])$(id).innerHTML=Array.from({length:4},()=>'<div class="skeleton" aria-hidden="true"></div>').join('');},300);
 try {products=await api('/api/products'); clearTimeout(timer);$('catalog-message').textContent='';renderCurated();renderProducts();renderCart();renderAbout();}
 catch(error) {clearTimeout(timer);$('picks').hidden=true;$('staples').hidden=true;$('products').innerHTML='';$('catalog-message').innerHTML=`<p class="danger">${escape(message(error))}</p><button id="retry-products" type="button" class="btn">重試</button>`;$('retry-products').onclick=loadProducts;}
}
function estimate() {return cart.reduce((sum,l)=>sum+(products.find(p=>p.id===l.productId)?.unitPrice||0)*l.quantity,0);}
function renderCart() {
 const focused=document.activeElement;
 const focusKey=focused?.closest('#cart-lines button') ? ['change','remove'].find(key=>focused.dataset[key]) : null;
 const focusValue=focusKey?focused.dataset[focusKey]:null, focusDelta=focused?.dataset?.delta;

 const count=cart.reduce((n,l)=>n+l.quantity,0);
 document.querySelectorAll('[data-count]').forEach(el=>el.textContent=count);
 document.querySelectorAll('[data-cart-total]').forEach(el=>el.textContent=money(quote?quote.total:estimate()));
 $('cart-lines').innerHTML=cart.map(l=>{const p=products.find(p=>p.id===l.productId);const name=escape(p?.name||'商品已下架');return `<article class="cart-line"><div class="thumb">${image(p)}</div><div><h3>${name}</h3><div class="unit num">${p?money(p.unitPrice):'—'} / 件</div></div><div class="cart-controls"><div class="quantity"><button type="button" data-change="${l.productId}" data-delta="-1" aria-label="減少${escape(p?.name||'商品')}數量" ${busy||l.quantity<=1?'disabled':''}>${icon('minus')}</button><span class="num" aria-label="數量">${l.quantity}</span><button type="button" data-change="${l.productId}" data-delta="1" aria-label="增加${escape(p?.name||'商品')}數量" ${busy||!p||l.quantity>=p.stock?'disabled':''}>${icon('plus')}</button></div><button type="button" class="remove" aria-label="移除${escape(p?.name||'商品')}" data-remove="${l.productId}" ${busy?'disabled':''}>移除</button><strong class="num">${quote?money(quote.lines.find(x=>x.productId===l.productId)?.subtotal||0):'—'}</strong></div>${p&&l.quantity>=p.stock?`<p class="cart-limit warning">目前只剩 ${p.stock} 件，已加到上限</p>`:''}</article>`;}).join('')||`<div class="cart-empty-state">${icon('shopping-bag')}<h3>購物車還是空的</h3><p>先看看店長這週在喝的，<br>或用搜尋找你要的東西。</p><button type="button" class="btn btn-primary" data-cart-browse>看店長推薦</button></div>`;
 guardImages($('cart-lines'));
 if(focusKey){
  const replacement=[...$('cart-lines').querySelectorAll('button')].find(button=>button.dataset[focusKey]===focusValue&&button.dataset.delta===focusDelta&&!button.disabled);
  (replacement||$('close-cart')).focus({preventScroll:true});
 }

 $('cart-dialog').classList.toggle('cart-empty',!cart.length);
 $('undo-cart').disabled=busy;
 $('cart-undo').hidden=!removedLine;
 $('undo-message').textContent=removedLine?'已移除商品':'';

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
 if(remove){removedLine=existing?{...existing}:null;cart=cart.filter(l=>l.productId!==id);}else if(p){const quantity=(existing?.quantity||0)+delta;if(quantity<1||quantity>p.stock)return;if(existing)existing.quantity=quantity;else cart.push({productId:id,quantity});}
 renderCurated();requote();$('cart-undo').hidden=!removedLine;$('feedback').textContent=remove?'已移除商品':`已更新購物車${p?`：${p.name}`:''}`;
}
$('undo-cart').onclick=()=>{
 if(busy||!removedLine)return;
 const product=products.find(p=>p.id===removedLine.productId);
 const restoredQuantity=removedLine.quantity+(cart.find(l=>l.productId===removedLine.productId)?.quantity||0);
 if(!product||product.stock<restoredQuantity){$('undo-message').textContent='目前庫存不足，無法復原原數量。';return;}
 cart=cart.filter(l=>l.productId!==removedLine.productId).concat({...removedLine,quantity:restoredQuantity});
 removedLine=null;$('cart-undo').hidden=true;renderCurated();requote();$('close-cart').focus();
};
const categoryHandler = e => {
 const button = e.target.closest('[data-category]');
 if (!button) return;
 e.preventDefault();
 category = button.dataset.category;
 renderProducts();
 showShop();
 $('catalog').scrollIntoView();
};
$('categories').onclick=categoryHandler;$('header-categories').onclick=categoryHandler;
$('search').oninput=renderProducts;
$('search-form').onsubmit=e=>{e.preventDefault();renderProducts();$('list-title').scrollIntoView({block:'nearest'});};
const addHandler=e=>{const button=e.target.closest('[data-add]');if(button)changeCart(Number(button.dataset.add),1);};
$('products').onclick=addHandler;$('picks-products').onclick=addHandler;$('staples-products').onclick=addHandler;
$('cart').onclick=e=>{const button=e.target.closest('button');if(!button)return;if(button.dataset.change)changeCart(Number(button.dataset.change),Number(button.dataset.delta));if(button.dataset.remove)changeCart(Number(button.dataset.remove),0,true);};
const cartDialog=$('cart-dialog');
initCartDrawer({dialog:cartDialog, successDialog:$('success-dialog'), showShop});
const states={NEW:['info','新訂單'],PREPARING:['warning','備貨中'],COMPLETED:['success','已完成']};
function orderProgress(status) {
 const step={NEW:0,PREPARING:1,COMPLETED:2}[status];
 if(step===undefined)return '';
 return `<ol class="order-progress" aria-label="訂單進度"><li class="done"><span class="step-mark" aria-hidden="true">${icon('check')}</span>已下單</li><li class="${step===1?'current':step===2?'done':''}"><span class="step-mark${step===1?' step-mark--now':''}" aria-hidden="true">${step===2?icon('check'):''}</span>備貨中</li><li class="${step===2?'done':''}"><span class="step-mark" aria-hidden="true">${step===2?icon('check'):''}</span>可取貨</li></ol>`;
}
function renderOrder(target,order,copy=false){const state=states[order.status]||['info','處理中'];target.innerHTML=`<div class="order-result"><label class="field" for="${copy?'success':'lookup'}-code">訂單識別碼</label><div class="copy-row"><input id="${copy?'success':'lookup'}-code" class="input order-code mono" readonly value="${escape(order.id)}">${copy?`<button type="button" class="btn copy-order">${icon('copy')}複製</button>`:''}</div>${copy?'<p class="copy-feedback small" role="status"></p>':''}<p><span class="tag tag-${state[0]}">${state[1]}</span> <span class="muted small">建立時間：${escape(new Date(order.createdAt).toLocaleString('zh-TW',{timeZone:'Asia/Taipei',hour12:false}))}</span></p>${orderProgress(order.status)}<ul class="order-lines">${order.lines.map(l=>`<li><span class="order-line-name"><span class="thumb">${image(products.find(p=>p.id===l.productId))}</span><span>${escape(l.name)} × ${l.quantity}</span></span><strong class="num">${money(l.subtotal)}</strong></li>`).join('')}</ul><p class="order-total">總額 <strong class="num">${money(order.total)}</strong></p></div>`;
 guardImages(target);
 if(copy)target.querySelector('.copy-order').onclick=async()=>{const feedback=target.querySelector('.copy-feedback');try{await navigator.clipboard.writeText(order.id);feedback.textContent='已複製';}catch{target.querySelector('input').select();feedback.textContent='無法自動複製，已選取識別碼，請手動複製。';}};
}
$('checkout').onclick=async()=>{
 if(!quote||!quotedCart||busy)return;
 busy=true;renderCart();renderProducts();renderCurated();$('quote-message').textContent='正在建立訂單…';if(!retryKey) {
  try {const pending=JSON.parse(storage.get('mini-pending-order')||'null');if(pending&&JSON.stringify(pending.lines)===JSON.stringify(quotedCart)&&/^[a-f0-9-]{36}$/i.test(pending.key))retryKey=pending.key;}catch{}
  retryKey ||= crypto.randomUUID();
 }
 storage.set('mini-pending-order',JSON.stringify({key:retryKey,lines:quotedCart}));
 try {const order=await api('/api/orders',{lines:quotedCart},retryKey);storage.set('mini-last-order',order.id);storage.set('mini-pending-order','null');$('order-id').value=order.id;cart=[];removedLine=null;await requote();renderOrder($('success-result'),order,true);$('success-dialog').showModal();cartDialog.close();await loadProducts();}
 catch(error){$('quote-message').textContent=`${message(error)} 購物車已保留，可重試建立訂單。`;}
 finally{busy=false;renderCart();renderProducts();renderCurated();}
};
$('close-success').onclick=()=>$('success-dialog').close('browse');
$('success-dialog').addEventListener('close',()=>{
 const browse=$('success-dialog').returnValue==='browse';$('success-dialog').returnValue='';
 if($('about-page').hidden)$('search').focus();
 else if(browse){showShop();focusProducts();}
 else $('open-cart').focus();
});
$('order-id').value=storage.get('mini-last-order')||'';
$('lookup-form').onsubmit=async e=>{e.preventDefault();const id=$('order-id').value.trim();if(!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id)){$('lookup-message').textContent='識別碼格式不正確，請貼上完整的訂單識別碼。';return;}$('lookup-message').textContent='查詢中…';$('lookup-result').innerHTML='';try{const order=await api(`/api/orders/${id}`);renderOrder($('lookup-result'),order);$('lookup-message').textContent='已找到訂單';}catch(error){$('lookup-message').textContent=message(error);}};
renderCart();
loadProducts().then(()=>{if(cart.length)requote();});

// 關於頁上的購物動線共用：商品區在隱藏中，要先切回購物頁才能捲動與移動焦點。
function showShop() {
 if($('about-page').hidden)return false;
 location.hash='catalog';showStorePage();return true;
}
function focusProducts(target=$('picks').hidden?$('list-title'):$('picks-title')) {
 target.tabIndex=-1;target.focus({preventScroll:true});target.scrollIntoView({block:'start'});
}
document.querySelector('[data-back-shop]').onclick=e=>{e.preventDefault();showShop();focusProducts($('list-title'));};

// 關於頁只顯示有資料來源的內容：商品數與商品照片都來自 /api/products，沒有資料就整塊隱藏。
function renderAbout() {
 $('about-stats').hidden=!products.length;
 $('about-count').textContent=products.length;
 const photos=['/products/oolong.webp','/products/ethiopia-beans.webp'].map(path=>products.find(p=>p.illustration===path)).filter(Boolean);
 $('about-photos').hidden=!photos.length;
 $('about-photos').innerHTML=photos.map(p=>`<div class="about-photo">${image(p)}</div>`).join('');
 guardImages($('about-photos'));
}

// 使用首頁片段路由，沿用公開靜態資源與購物車，不增加伺服器路由。
function showStorePage() {
 const about = ['#about', '#about-title'].includes(location.hash);
 $('storefront').hidden = about;
 $('about-page').hidden = !about;
 document.querySelector('.announcement').hidden = about;
 document.querySelector('.footer-grid').hidden = about;
 const skip = document.querySelector('.skip-link');
 skip.href = about ? '#about-title' : '#picks';
 skip.textContent = about ? '跳到關於店家' : '跳到商品';
 document.querySelectorAll('[data-about-link]').forEach(link => {
  if (about) link.setAttribute('aria-current', 'page');
  else link.removeAttribute('aria-current');
 });
 document.title = about ? '關於店家與門市資訊｜MiniMarket' : 'MiniMarket｜巷口的茶與日常雜貨';
 if (about) $('about-title').focus();
}
window.addEventListener('hashchange', showStorePage);
showStorePage();

function focusLookup() {
 if(location.hash==='#lookup'){$('lookup').scrollIntoView();$('order-id').focus({preventScroll:true});}
}
window.addEventListener('hashchange',focusLookup);
focusLookup();
