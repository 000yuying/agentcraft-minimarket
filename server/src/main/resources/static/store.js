import {emptyState, skeletonCards, watchConnection} from './states.js';
import {icon} from './icons/icon.js';
'use strict';
const $ = id => document.getElementById(id);
const money = value => `$${Number(value).toLocaleString('zh-TW', {maximumFractionDigits:2})}`;
const escape = value => String(value).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const storage = {get(key) {try{return localStorage.getItem(key);}catch{return null;}}, set(key,value) {try{localStorage.setItem(key,value);}catch{$('feedback').textContent='瀏覽器無法保存資料，請先記下訂單識別碼。';}}};
import {initCartDrawer} from './cart-drawer.js';
const LOW_STOCK = 5;
let loadRevision=0, loadState='loading', connection;
const OFFLINE_CART='目前沒有網路，商品都還在；連線後會重新計算。';
let products = [], category = '全部', cart = [], quote = null, quotedCart = null, revision = 0, busy = false, retryKey = null, removedLine = null;
try { const saved = JSON.parse(storage.get('mini-cart') || '[]'); if(Array.isArray(saved)) cart = saved.filter(l => Number.isSafeInteger(l.productId) && l.productId>0 && Number.isSafeInteger(l.quantity) && l.quantity>0).filter((l,i,a)=>a.findIndex(x=>x.productId===l.productId)===i); } catch {}

async function api(path, body, key) {
 if(!navigator.onLine) throw new Error('目前沒有網路，請連線後重試。');
 const response = await fetch(path, {method:body?'POST':'GET',headers:body?{'Content-Type':'application/json',...(key?{'Idempotency-Key':key}:{})}:{},body:body?JSON.stringify(body):undefined, signal:AbortSignal.timeout(15000)});
 // 閘道錯誤可能回 HTML，不把瀏覽器的英文解析錯誤顯示給顧客。
 const data = await response.json().catch(()=>null);
 if(!response.ok) throw new Error(data?.error || (response.status===404?'找不到訂單，請確認識別碼。':'無法完成操作，請稍後重試。'));
 if(data===null) throw new Error('商店暫時無法回應，請稍後重試。');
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
 return `<button type="button" class="btn ${compact?'':'pick-add'} ${quantity?'added':''}" data-add="${p.id}" aria-label="${name}" ${busy||!navigator.onLine||p.stock===0?'disabled':''}>${p.stock===0?(compact?'售完':'已售完'):compact?'+':quantity?`${icon('check')} 已加入 ${quantity}`:'+ 加入'}</button>`;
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
 const button = sold ? `<button type="button" class="btn" disabled>已售完</button>` : `<button type="button" class="btn" data-add="${p.id}" aria-label="${navigator.onLine?`將${escape(p.name)}加入購物車`:`連線後可加入：${escape(p.name)}，連上網路後才能加入購物車`}" ${busy||!navigator.onLine?'disabled':''}>${navigator.onLine?'加入購物車':'連線後可加入'}</button>`;
 return `<article class="product${sold?' sold':''}" data-product="${p.id}">${tag}<div class="art">${image(p)}</div><span class="category">${escape(p.category)}</span><h3>${escape(p.name)}</h3><div class="price-row"><span class="price num">${money(p.unitPrice)}</span><span class="stock num">庫存 ${p.stock}</span></div>${button}</article>`;
}
function renderProducts() {
 if(products.length||loadState==='ready')renderCategories();
 else if(loadState==='error'){$('header-categories').innerHTML='';$('categories').innerHTML='';}
 const q = query();
 const shown = products.filter(p=>(category==='全部'||p.category===category)&&p.name.toLocaleLowerCase().includes(q));
 $('list-title').textContent = q ? `「${$('search').value.trim()}」的搜尋結果` : category==='全部' ? '全部商品' : category;
 // 只有成功讀到商品後，才能說「店裡沒有」或「0 項」。
 const unknown = !shown.length && loadState!=='ready';
 $('list-count').textContent = unknown ? '' : `共 ${shown.length} 項`;
 if(unknown){
  if(loadState==='error')$('products').innerHTML=emptyState('商品讀取失敗',q?'目前讀不到完整的商品資料，無法確認店裡有沒有這項商品。請按上方的「重試」。':'目前讀不到商品，請按上方的「重試」。','triangle-alert');
  else if(products.length)$('products').innerHTML='';
  return;
 }
 $('products').innerHTML = shown.map(card).join('') || (!products.length
  ? emptyState('商品準備中','店長正在整理架上的商品，晚點再回來看看。','package')
  : emptyState(q?`店裡還沒有「${escape($('search').value.trim())}」`:'這個分類目前沒有商品','換個說法試試，或看看全部商品。','search','<button type="button" class="btn" data-reset-search>查看全部商品</button>'));
 guardImages($('products'));
}
function focusList(event) {
 $('list-title').tabIndex=-1;$('list-title').focus({preventScroll:event.detail!==0});
}
// 頂端橫條與列表的「重試」共用：商品、報價一起更新。
async function refreshStore() {
 const loaded=await loadProducts();
 if(cart.length)await requote();
 renderProducts();renderCurated();renderCart();
 return loaded&&(!cart.length||!!quote);
}
function showSkeletons() {
 $('products').innerHTML=skeletonCards();$('categories').innerHTML=skeletonCards(6,'pill');
 $('picks-products').innerHTML=skeletonCards(4,'pick');$('staples-products').innerHTML=skeletonCards(4,'row');
}
async function loadProducts() {
 const request=++loadRevision;
 if(!products.length||loadState==='error')loadState='loading';
 if(!products.length){$('products').innerHTML='';$('list-count').textContent='';}
 $('products').setAttribute('aria-busy','true');
 $('catalog-message').textContent='商品載入中…';
 const timer = setTimeout(()=>{if(!products.length&&request===loadRevision)showSkeletons();},300);
 try {const result=await api('/api/products'); clearTimeout(timer);if(request!==loadRevision)return false;products=result;loadState='ready';$('catalog-message').textContent='';renderCurated();renderProducts();renderCart();return true;}
 catch(error) {clearTimeout(timer);if(request!==loadRevision)return false;loadState='error';$('picks').hidden=true;$('staples').hidden=true;renderProducts();renderCart();$('catalog-message').innerHTML=`<p class="danger">${escape(message(error))}</p><button id="retry-products" type="button" class="btn">重試</button>`;$('retry-products').onclick=async event=>{focusList(event);if(await refreshStore())connection.resolve();};return false;}
 finally{if(request===loadRevision)$('products').setAttribute('aria-busy','false');}
}
function estimate() {return cart.reduce((sum,l)=>sum+(products.find(p=>p.id===l.productId)?.unitPrice||0)*l.quantity,0);}
function renderCart() {
 const focused=document.activeElement;
 const focusKey=focused?.closest('#cart-lines button') ? ['change','remove'].find(key=>focused.dataset[key]) : null;
 const focusValue=focusKey?focused.dataset[focusKey]:null, focusDelta=focused?.dataset?.delta;

 const count=cart.reduce((n,l)=>n+l.quantity,0);
 document.querySelectorAll('[data-count]').forEach(el=>el.textContent=count);
 document.querySelectorAll('[data-cart-total]').forEach(el=>el.textContent=money(quote?quote.total:estimate()));
 $('cart-lines').innerHTML=cart.map(l=>{const p=products.find(p=>p.id===l.productId);const name=escape(p?.name||(loadState==='ready'?'商品已下架':'商品資料尚未載入'));return `<article class="cart-line"><div class="thumb">${image(p)}</div><div><h3>${name}</h3><div class="unit num">${p?money(p.unitPrice):'—'} / 件</div></div><div class="cart-controls"><div class="quantity"><button type="button" data-change="${l.productId}" data-delta="-1" aria-label="減少${escape(p?.name||'商品')}數量" ${busy||!navigator.onLine||l.quantity<=1?'disabled':''}>${icon('minus')}</button><span class="num" aria-label="數量">${l.quantity}</span><button type="button" data-change="${l.productId}" data-delta="1" aria-label="增加${escape(p?.name||'商品')}數量" ${busy||!navigator.onLine||!p||l.quantity>=p.stock?'disabled':''}>${icon('plus')}</button></div><button type="button" class="remove" aria-label="移除${escape(p?.name||'商品')}" data-remove="${l.productId}" ${busy||!navigator.onLine?'disabled':''}>移除</button><strong class="num">${quote?money(quote.lines.find(x=>x.productId===l.productId)?.subtotal||0):'—'}</strong></div>${p&&l.quantity>=p.stock?`<p class="cart-limit warning">目前只剩 ${p.stock} 件，已加到上限</p>`:''}</article>`;}).join('')||`<div class="cart-empty-state">${icon('shopping-bag')}<h3>購物車還是空的</h3><p>先看看店長這週在喝的，<br>或用搜尋找你要的東西。</p><button type="button" class="btn btn-primary" data-cart-browse>看店長推薦</button></div>`;
 guardImages($('cart-lines'));
 if(focusKey){
  const replacement=[...$('cart-lines').querySelectorAll('button')].find(button=>button.dataset[focusKey]===focusValue&&button.dataset.delta===focusDelta&&!button.disabled);
  (replacement||$('close-cart')).focus({preventScroll:true});
 }

 $('cart-dialog').classList.toggle('cart-empty',!cart.length);
 $('undo-cart').disabled=busy||!navigator.onLine;
 $('cart-undo').hidden=!removedLine;
 $('undo-message').textContent=removedLine?'已移除商品':'';

 $('total').textContent=quote?money(quote.total):'—';$('checkout').disabled=!quote||busy||!navigator.onLine;
}
async function requote() {
 const current=++revision;quote=null;quotedCart=null;retryKey=null;renderCart();
 storage.set('mini-cart',JSON.stringify(cart));
 if(!cart.length){$('quote-message').textContent='';if(loadState==='ready')connection?.resolve();return;}
 if(!navigator.onLine){$('quote-message').textContent=OFFLINE_CART;return;}
 $('quote-message').textContent='計算中…';
 const snapshot=JSON.parse(JSON.stringify(cart));
 try {const result=await api('/api/cart/quote',{lines:snapshot});if(current!==revision)return;quote=result;quotedCart=snapshot;$('quote-message').textContent='價格已依伺服器更新';renderCart();if(loadState==='ready')connection?.resolve();}
 catch(error){if(current!==revision)return;$('quote-message').innerHTML=`<span class="danger">${escape(message(error))} 請調整商品數量或重試。</span> <button id="retry-quote" type="button" class="btn">重新報價</button>`;$('retry-quote').onclick=requote;}
}
function changeCart(id, delta, remove=false) {
 if(busy||!navigator.onLine)return;
 const p=products.find(p=>p.id===id), existing=cart.find(l=>l.productId===id);
 if(remove){removedLine=existing?{...existing}:null;cart=cart.filter(l=>l.productId!==id);}else if(p){const quantity=(existing?.quantity||0)+delta;if(quantity<1||quantity>p.stock)return;if(existing)existing.quantity=quantity;else cart.push({productId:id,quantity});}
 renderCurated();requote();$('cart-undo').hidden=!removedLine;$('feedback').textContent=remove?'已移除商品':`已更新購物車${p?`：${p.name}`:''}`;
}
$('undo-cart').onclick=()=>{
 if(busy||!navigator.onLine||!removedLine)return;
 const product=products.find(p=>p.id===removedLine.productId);
 const restoredQuantity=removedLine.quantity+(cart.find(l=>l.productId===removedLine.productId)?.quantity||0);
 if(!product||product.stock<restoredQuantity){$('undo-message').textContent='目前庫存不足，無法復原原數量。';return;}
 cart=cart.filter(l=>l.productId!==removedLine.productId).concat({...removedLine,quantity:restoredQuantity});
 removedLine=null;$('cart-undo').hidden=true;renderCurated();requote();$('close-cart').focus();
};
const categoryHandler=e=>{const button=e.target.closest('[data-category]');if(button){e.preventDefault();category=button.dataset.category;renderProducts();$('catalog').scrollIntoView();}};
$('categories').onclick=categoryHandler;$('header-categories').onclick=categoryHandler;
$('search').oninput=renderProducts;
$('search-form').onsubmit=e=>{e.preventDefault();renderProducts();$('list-title').scrollIntoView({block:'nearest'});};
const addHandler=e=>{if(e.target.closest('[data-reset-search]')){$('search').value='';category='全部';renderProducts();$('search').focus();return;}const button=e.target.closest('[data-add]');if(button)changeCart(Number(button.dataset.add),1);};
$('products').onclick=addHandler;$('picks-products').onclick=addHandler;$('staples-products').onclick=addHandler;
$('cart').onclick=e=>{const button=e.target.closest('button');if(!button)return;if(button.dataset.change)changeCart(Number(button.dataset.change),Number(button.dataset.delta));if(button.dataset.remove)changeCart(Number(button.dataset.remove),0,true);};
const cartDialog=$('cart-dialog');
initCartDrawer({dialog:cartDialog, successDialog:$('success-dialog')});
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
 if(!quote||!quotedCart||busy||!navigator.onLine)return;
 busy=true;renderCart();renderProducts();renderCurated();$('quote-message').textContent='正在建立訂單…';if(!retryKey) {
  try {const pending=JSON.parse(storage.get('mini-pending-order')||'null');if(pending&&JSON.stringify(pending.lines)===JSON.stringify(quotedCart)&&/^[a-f0-9-]{36}$/i.test(pending.key))retryKey=pending.key;}catch{}
  retryKey ||= crypto.randomUUID();
 }
 storage.set('mini-pending-order',JSON.stringify({key:retryKey,lines:quotedCart}));
 try {const order=await api('/api/orders',{lines:quotedCart},retryKey);storage.set('mini-last-order',order.id);storage.set('mini-pending-order','null');$('order-id').value=order.id;cart=[];removedLine=null;await requote();renderOrder($('success-result'),order,true);$('success-dialog').showModal();cartDialog.close();await loadProducts();}
 catch(error){$('quote-message').textContent=`${message(error)} 購物車已保留，可重試建立訂單。`;}
 finally{busy=false;renderCart();renderProducts();renderCurated();}
};
$('close-success').onclick=()=>$('success-dialog').close();
$('success-dialog').addEventListener('close',()=>$('search').focus());
$('order-id').value=storage.get('mini-last-order')||'';
$('lookup-form').onsubmit=async e=>{e.preventDefault();const id=$('order-id').value.trim();if(!/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(id)){$('lookup-message').textContent='識別碼格式不正確，請貼上完整的訂單識別碼。';return;}$('lookup-message').textContent='查詢中…';$('lookup-result').innerHTML='';try{const order=await api(`/api/orders/${id}`);renderOrder($('lookup-result'),order);$('lookup-message').textContent='已找到訂單';}catch(error){$('lookup-message').textContent=message(error);}};
renderCart();
loadProducts().then(()=>{if(cart.length)requote();});

function focusLookup() {
 if(location.hash==='#lookup'){$('lookup').scrollIntoView();$('order-id').focus({preventScroll:true});}
}
window.addEventListener('hashchange',focusLookup);
focusLookup();

window.addEventListener('offline',()=>{quote=null;quotedCart=null;revision++;renderProducts();renderCurated();renderCart();if(cart.length&&!busy)$('quote-message').textContent=OFFLINE_CART;});
connection=watchConnection(refreshStore,{onRetry:focusList});
