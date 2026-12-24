import {emptyState, skeletonCards, watchConnection} from './states.js';
import {icon} from './icons/icon.js';
import {PRICES, SORTS, noFilters, readFilters, writeFilters, filterProducts, activeFilters} from './catalog-filter.js';
'use strict';
const $ = id => document.getElementById(id);
const money = value => `$${Number(value).toLocaleString('zh-TW', {maximumFractionDigits:2})}`;
const escape = value => String(value).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const storage = {ok:true, get(key) {try{return localStorage.getItem(key);}catch{return null;}}, set(key,value) {try{localStorage.setItem(key,value);}catch{storage.ok=false;$('feedback').textContent='瀏覽器無法保存資料，請先記下訂單編號。';}}};
import {initCartDrawer} from './cart-drawer.js';
const LOW_STOCK = 5;
let loadRevision=0, loadState='loading', connection;
const OFFLINE_CART='目前沒有網路，商品都還在；連線後會重新計算。';
const opened = readFilters(location.search);
let filters = opened.filters, category = opened.category;
let products = [], cart = [], quote = null, quotedCart = null, revision = 0, busy = false, removedLine = null;
// 已送出但還不知道結果的訂單 {key,lines,sentAt}；確認前不報價、不改購物車，也不產生新識別。
let pending = null;
const validLine = l => Number.isSafeInteger(l?.productId) && l.productId>0 && Number.isSafeInteger(l.quantity) && l.quantity>0;
function storedCart() {
 try {const saved=JSON.parse(storage.get('mini-cart')||'[]');if(Array.isArray(saved))return saved.filter(validLine).filter((l,i,a)=>a.findIndex(x=>x.productId===l.productId)===i);} catch {}
 return [];
}
function storedPending() {
 try {
  const saved=JSON.parse(storage.get('mini-pending-order')||'null');
  if(!saved||!/^[a-f0-9-]{36}$/i.test(saved.key)||!Array.isArray(saved.lines)||!saved.lines.length||!saved.lines.every(validLine))return null;
  // 舊版在明確失敗後也會留下紀錄（沒有 sentAt）；和購物車不同就不當成待確認，避免送出顧客已放棄的內容。
  return saved.sentAt||JSON.stringify(saved.lines)===JSON.stringify(storedCart())?saved:null;
 } catch {return null;}
}
// 其他分頁可能已改變結果，因此以瀏覽器保存的內容為準；無法保存時才用本頁記憶。
const currentPending = () => storage.ok ? storedPending() : pending;
const copyLines = lines => lines.map(l=>({...l}));
function readSaved() {pending=currentPending();cart=pending?copyLines(pending.lines):storedCart();}
readSaved();

async function api(path, body, key) {
 if(!navigator.onLine) throw new Error('目前沒有網路，請連線後重試。');
 const response = await fetch(path, {method:body?'POST':'GET',headers:body?{'Content-Type':'application/json',...(key?{'Idempotency-Key':key}:{})}:{},body:body?JSON.stringify(body):undefined, signal:AbortSignal.timeout(15000)});
 // 閘道錯誤可能回 HTML，不把瀏覽器的英文解析錯誤顯示給顧客。
 const data = await response.json().catch(()=>null);
 if(!response.ok) throw Object.assign(new Error(data?.error || (response.status===404?'找不到這筆訂單。':'無法完成操作，請稍後重試。')),{status:response.status,retryAfter:Number(response.headers.get('Retry-After'))||0});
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
const selection = (chosen=filters) => ({category, q:$('search').value, filters:chosen});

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
 // 網址裡的分類可能已經沒有商品，讀到商品後才能判斷。
 if(loadState==='ready'&&category!=='全部'&&!products.some(p=>p.category===category)){category='全部';renderCategories();}
 const shown = filterProducts(products,selection());
 renderFilters();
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
  : filters.price||filters.stock ? emptyState('沒有符合條件的商品','放寬價格或庫存條件，再看看其他商品。','search','<button type="button" class="btn" data-clear-filters>清除條件</button>')
  : emptyState(q?`店裡還沒有「${escape($('search').value.trim())}」`:'這個分類目前沒有商品','換個說法試試，或看看全部商品。','search','<button type="button" class="btn" data-reset-search>查看全部商品</button>'));
 guardImages($('products'));
}
// 電腦版在列表左側、選了立即套用；窄畫面收進面板，按「看 N 樣商品」才套用。
const filterDialog=$('filter-dialog'), wideCatalog=matchMedia('(min-width:1024px)');
let draft=null;
$('sort').innerHTML=SORTS.map(item=>`<option value="${item.key}">${item.label}</option>`).join('');
$('price-options').innerHTML=PRICES.map(item=>`<label><input type="radio" name="price" value="${item.key}"><span>${item.label}</span></label>`).join('');
$('search').value=opened.q;
function showFields(chosen) {
 document.querySelectorAll('#price-options input').forEach(input=>{input.checked=input.value===chosen.price;});
 $('in-stock').checked=chosen.stock;
}
function renderFilters() {
 if(!draft)showFields(filters);
 else $('apply-filters').textContent=`看 ${filterProducts(products,selection(draft)).length} 樣商品`;
 $('sort').value=filters.sort;
 const active=activeFilters(selection()), inPanel=active.filter(item=>item.key!=='q').length;
 $('filter-count').textContent=inPanel?`・${inPanel}`:'';
 $('active-filters').hidden=!active.length;
 $('active-filters').innerHTML=active.map(item=>`<button type="button" data-remove-filter="${item.key}" aria-label="移除條件：${escape(item.label)}">${escape(item.label)}${icon('x')}</button>`).join('')+(active.length?'<button type="button" class="link-button" data-clear-filters>清除條件</button>':'');
 if(loadState==='ready')try{history.replaceState(history.state,'',`${location.pathname}${writeFilters(location.search,selection())}${location.hash}`);}catch{/* 網址只是方便分享，更新失敗不影響列表 */}
}
function placeFields() {
 if(wideCatalog.matches&&filterDialog.open)filterDialog.close();
 (wideCatalog.matches?$('filter-side'):$('filter-slot')).append($('filter-fields'));
}
wideCatalog.addEventListener('change',placeFields);placeFields();
$('filter-fields').onchange=()=>{
 const chosen={...(draft||filters),price:document.querySelector('#price-options input:checked')?.value||'',stock:$('in-stock').checked};
 if(draft)draft=chosen;else filters=chosen;
 draft?renderFilters():renderProducts();
};
$('sort').onchange=()=>{filters={...filters,sort:$('sort').value};renderProducts();};
$('open-filters').onclick=()=>{draft={...filters};showFields(draft);renderFilters();filterDialog.showModal();};
$('close-filters').onclick=()=>filterDialog.close();
// 點到面板內的空隙時 target 也是 dialog，要用位置判斷，否則會弄丟已選的條件。
filterDialog.onclick=event=>{
 const box=filterDialog.getBoundingClientRect();
 if(event.target===filterDialog&&(event.clientX<box.left||event.clientX>box.right||event.clientY<box.top||event.clientY>box.bottom))filterDialog.close();
};
filterDialog.addEventListener('close',()=>{draft=null;renderFilters();});
$('clear-draft').onclick=()=>{draft={...noFilters(),sort:draft.sort};showFields(draft);renderFilters();};
$('apply-filters').onclick=()=>{filters=draft;filterDialog.close();renderProducts();};
function removeFilter(key) {
 if(!key||key==='q')$('search').value='';
 filters=key?{...filters,...(key==='price'?{price:''}:key==='stock'?{stock:false}:{})}:{...noFilters(),sort:filters.sort};
 renderProducts();
 // 移除後原按鈕已消失，把焦點留在條件列；沒有條件時移到標題。
 const next=$('active-filters').querySelector('button');
 if(next)next.focus({preventScroll:true});else{$('list-title').tabIndex=-1;$('list-title').focus({preventScroll:true});}
}
$('catalog').addEventListener('click',event=>{
 const button=event.target.closest('[data-remove-filter],[data-clear-filters]');
 if(button)removeFilter(button.dataset.removeFilter);
});
function focusList(event) {
 $('list-title').tabIndex=-1;$('list-title').focus({preventScroll:event.detail!==0});
}
// 頂端橫條與列表的「重試」共用：商品、報價一起更新。
async function refreshStore() {
 const loaded=await loadProducts();
 if(cart.length)await requote();
 renderProducts();renderCurated();renderCart();
 return loaded&&(!cart.length||!!quote||!!pending);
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
 try {const result=await api('/api/products'); clearTimeout(timer);if(request!==loadRevision)return false;products=result;loadState='ready';$('catalog-message').textContent='';renderCurated();renderProducts();renderCart();renderAbout();return true;}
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
 $('cart-lines').innerHTML=cart.map(l=>{const p=products.find(p=>p.id===l.productId);const name=escape(p?.name||(loadState==='ready'?'商品已下架':'商品資料尚未載入'));return `<article class="cart-line"><div class="thumb">${image(p)}</div><div><h3>${name}</h3><div class="unit num">${p?money(p.unitPrice):'—'} / 件</div></div><div class="cart-controls"><div class="quantity"><button type="button" data-change="${l.productId}" data-delta="-1" aria-label="減少${escape(p?.name||'商品')}數量" ${busy||pending||!navigator.onLine||l.quantity<=1?'disabled':''}>${icon('minus')}</button><span class="num" aria-label="數量">${l.quantity}</span><button type="button" data-change="${l.productId}" data-delta="1" aria-label="增加${escape(p?.name||'商品')}數量" ${busy||pending||!navigator.onLine||!p||l.quantity>=p.stock?'disabled':''}>${icon('plus')}</button></div><button type="button" class="remove" aria-label="移除${escape(p?.name||'商品')}" data-remove="${l.productId}" ${busy||pending||!navigator.onLine?'disabled':''}>移除</button><strong class="num">${quote?money(quote.lines.find(x=>x.productId===l.productId)?.subtotal||0):'—'}</strong></div>${p&&!pending&&l.quantity>=p.stock?`<p class="cart-limit warning">目前只剩 ${p.stock} 件，已加到上限</p>`:''}</article>`;}).join('')||`<div class="cart-empty-state">${icon('shopping-bag')}<h3>購物車還是空的</h3><p>先看看店長這週在喝的，<br>或用搜尋找你要的東西。</p><button type="button" class="btn btn-primary" data-cart-browse>看店長推薦</button></div>`;
 guardImages($('cart-lines'));
 if(focusKey){
  const replacement=[...$('cart-lines').querySelectorAll('button')].find(button=>button.dataset[focusKey]===focusValue&&button.dataset.delta===focusDelta&&!button.disabled);
  (replacement||$('close-cart')).focus({preventScroll:true});
 }

 $('cart-dialog').classList.toggle('cart-empty',!cart.length);
 $('undo-cart').disabled=busy||!!pending||!navigator.onLine;
 $('cart-undo').hidden=!removedLine;
 $('undo-message').textContent=removedLine?'已移除商品':'';

 $('total').textContent=quote?money(quote.total):'—';$('checkout').textContent=pending?'確認這筆訂單':'建立訂單';$('checkout').disabled=!(quote||pending)||busy||!navigator.onLine;
 // 待確認的訂單要用原本的內容重送，末三碼不能再改。
 if(pending?.phoneLast3)$('phone-last3').value=pending.phoneLast3;
 $('phone-last3').disabled=busy||!!pending;
}
function pendingMessage(reason='') {
 const unknown='還沒收到上一筆訂單的結果';
 $('quote-message').innerHTML=navigator.onLine
  ? `${reason?`<span class="danger">${escape(reason)}</span> `:''}${unknown}，購物車先幫你保留。按「確認這筆訂單」，已成立會顯示原訂單；還沒成立才會以目前價格建立，不會重複下單。`
  : `目前沒有網路，${unknown}；連線後請按「確認這筆訂單」，不會重複下單。`;
}
// note 說明為什麼要重新報價，和報價結果一起顯示。
async function requote(note='') {
 const current=++revision;quote=null;quotedCart=null;renderCart();
 if(pending){pendingMessage();if(loadState==='ready')connection?.resolve();return;}
 const prefix=note?`<span class="danger">${escape(note)}</span> `:'';
 storage.set('mini-cart',JSON.stringify(cart));
 if(!cart.length){$('quote-message').textContent='';if(loadState==='ready')connection?.resolve();return;}
 if(!navigator.onLine){$('quote-message').innerHTML=prefix+OFFLINE_CART;return;}
 $('quote-message').innerHTML=`${prefix}計算中…`;
 const snapshot=JSON.parse(JSON.stringify(cart));
 try {const result=await api('/api/cart/quote',{lines:snapshot});if(current!==revision)return;quote=result;quotedCart=snapshot;$('quote-message').innerHTML=`${prefix}價格已依伺服器更新`;renderCart();if(loadState==='ready')connection?.resolve();}
 catch(error){if(current!==revision)return;$('quote-message').innerHTML=`${prefix}<span class="danger">${escape(message(error))} 請調整商品數量或重試。</span> <button id="retry-quote" type="button" class="btn">重新報價</button>`;$('retry-quote').onclick=()=>requote();}
}
function changeCart(id, delta, remove=false) {
 if(busy||!navigator.onLine)return;
 if(pending){$('feedback').textContent='請先確認上一筆訂單的結果';if(!cartDialog.open)$('open-cart').click();return;}
 const p=products.find(p=>p.id===id), existing=cart.find(l=>l.productId===id);
 if(remove){removedLine=existing?{...existing}:null;cart=cart.filter(l=>l.productId!==id);}else if(p){const quantity=(existing?.quantity||0)+delta;if(quantity<1||quantity>p.stock)return;if(existing)existing.quantity=quantity;else cart.push({productId:id,quantity});}
 renderCurated();requote();$('cart-undo').hidden=!removedLine;$('feedback').textContent=remove?'已移除商品':`已更新購物車${p?`：${p.name}`:''}`;
}
$('undo-cart').onclick=()=>{
 if(busy||pending||!navigator.onLine||!removedLine)return;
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
const addHandler=e=>{if(e.target.closest('[data-reset-search]')){$('search').value='';category='全部';filters=noFilters();renderProducts();$('search').focus();return;}const button=e.target.closest('[data-add]');if(button)changeCart(Number(button.dataset.add),1);};
$('products').onclick=addHandler;$('picks-products').onclick=addHandler;$('staples-products').onclick=addHandler;
$('cart').onclick=e=>{const button=e.target.closest('button');if(!button)return;if(button.dataset.change)changeCart(Number(button.dataset.change),Number(button.dataset.delta));if(button.dataset.remove)changeCart(Number(button.dataset.remove),0,true);};
const cartDialog=$('cart-dialog');
initCartDrawer({dialog:cartDialog, successDialog:$('success-dialog'), showShop});
const states={NEW:['info','新訂單'],PREPARING:['warning','備貨中'],COMPLETED:['success','已完成']};
const progressLabels=['已下單','備貨中','已完成'];
function orderProgress(status) {
 const step={NEW:0,PREPARING:1,COMPLETED:2}[status];
 if(step===undefined)return '';
 // 備貨中是進行中的步驟；已下單與已完成到了就算完成。
 return `<ol class="order-progress" aria-label="訂單進度">${progressLabels.map((label,i)=>{
  const now=i===1&&step===1, done=i<step||(i===step&&!now);
  return `<li class="${now?'current':done?'done':''}"><span class="step-mark${now?' step-mark--now':''}" aria-hidden="true">${done?icon('check'):''}</span>${label}</li>`;
 }).join('')}</ol>`;
}
const headlines={NEW:'訂單成立，等店長備貨',PREPARING:'店長正在備貨',COMPLETED:'訂單已完成'};
const events={NEW:'訂單成立',PREPARING:'店長開始備貨',COMPLETED:'訂單完成'};
const taipei=(value,options)=>new Date(value).toLocaleString('zh-TW',{timeZone:'Asia/Taipei',hour12:false,...options});
// 只列出有時間的紀錄；較早的訂單沒有保存時間，不補假資料。
function orderTimeline(steps=[]) {
 const rows=steps.filter(s=>s.at&&events[s.code]).reverse();
 return rows.length?`<h4>處理紀錄</h4><ol class="order-timeline">${rows.map(s=>`<li><time class="num" datetime="${escape(s.at)}">${escape(taipei(s.at,{month:'2-digit',day:'2-digit',hour:'2-digit',minute:'2-digit'}))}</time><span>${events[s.code]}</span></li>`).join('')}</ol>`:'';
}
// phone 為剛下單時填的末三碼；查單時不傳，畫面不顯示複製與提醒。
function renderOrder(target,order,phone) {
 const created=phone!==undefined,state=states[order.status]||['info','處理中'];
 const number=created
  ?`<label class="field" for="success-code">訂單編號</label><div class="copy-row"><input id="success-code" class="input order-code mono" readonly value="${escape(order.orderNumber)}"><button type="button" class="btn copy-order">${icon('copy')}複製</button></div><p class="copy-feedback small" role="status"></p>${phone?`<p class="order-tip">查進度時，輸入這組編號和手機末三碼 <strong class="mono">${escape(phone)}</strong>。</p>`:''}`
  :`<p class="muted small">訂單 <span class="mono">${escape(order.orderNumber)}</span></p><h3 class="order-headline">${headlines[order.status]||'訂單處理中'}</h3>`;
 target.innerHTML=`<div class="order-result">${number}<p><span class="tag tag-${state[0]}">${state[1]}</span> <span class="muted small">建立時間：${escape(taipei(order.createdAt))}</span></p>${orderProgress(order.status)}${created?'':orderTimeline(order.steps)}<ul class="order-lines">${order.lines.map(l=>`<li><span class="order-line-name"><span class="thumb">${image(products.find(p=>p.id===l.productId))}</span><span>${escape(l.name)} × ${l.quantity}</span></span><strong class="num">${money(l.subtotal)}</strong></li>`).join('')}</ul><p class="order-total">總額 <strong class="num">${money(order.total)}</strong></p></div>`;
 guardImages(target);
 if(created)target.querySelector('.copy-order').onclick=async()=>{const feedback=target.querySelector('.copy-feedback');try{await navigator.clipboard.writeText(order.orderNumber);feedback.textContent='已複製';}catch{target.querySelector('input').select();feedback.textContent='無法自動複製，已選取訂單編號，請手動複製。';}};
}
// 只留數字，貼上完整號碼時取最後三碼；完整號碼不會送出。
// 欄位不設 maxlength：瀏覽器會先把貼上的完整號碼截成前 3 碼。
let typedPhone='';
const lastThree = value => value.replace(/\D/g,'').slice(-3);
const phoneOk = () => /^\d{3}$/.test($('phone-last3').value);
function showPhoneError(show){$('phone-error').hidden=!show;$('phone-last3').toggleAttribute('aria-invalid',show);if(show)$('phone-last3').setAttribute('aria-invalid','true');}
$('phone-last3').oninput=()=>{typedPhone=$('phone-last3').value=lastThree($('phone-last3').value);if(phoneOk())showPhoneError(false);};
$('lookup-phone').oninput=()=>{$('lookup-phone').value=lastThree($('lookup-phone').value);};
// 改用瀏覽器保存的最新內容；其他分頁下單、確認或改購物車後都走這裡。
function syncSaved(note='') {
 const waiting=!!pending;readSaved();
 // 其他分頁的訂單確認後，換回這個分頁原本填的末三碼。
 if(waiting&&!pending)$('phone-last3').value=typedPhone;
 removedLine=null;renderCurated();return requote(note);}
// 伺服器明確拒絕才算沒有成立。確認舊訂單時，限流等回應不能說明第一次的結果，仍視為未知。
const rejected = (status,resend) => resend ? [400,409].includes(status) : status>=400&&status<500&&status!==408;
$('checkout').onclick=async()=>{
 if(busy||!navigator.onLine)return;
 const resend=!!pending;
 // 另一個分頁剛送出、確認或改過購物車：先顯示最新狀態，由顧客再按一次。
 if(storage.ok&&(currentPending()?.key!==pending?.key||(!resend&&storage.get('mini-cart')!==JSON.stringify(cart)))){await syncSaved();return;}
 if(!resend&&(!quote||!quotedCart))return;
 if(!resend&&!phoneOk()){showPhoneError(true);$('phone-last3').focus();return;}
 const sent=pending||{key:crypto.randomUUID(),lines:quotedCart,phoneLast3:$('phone-last3').value,sentAt:Date.now()};
 pending=sent;storage.set('mini-pending-order',JSON.stringify(sent));
 busy=true;renderCart();renderProducts();renderCurated();$('quote-message').textContent=resend?'正在確認訂單…':'正在建立訂單…';
 let order=null,failure=null;
 try {order=await api('/api/orders',{lines:sent.lines,...(sent.phoneLast3?{phoneLast3:sent.phoneLast3}:{})},sent.key);} catch(error) {failure=error;}
 busy=false;
 const mine=currentPending()?.key===sent.key;
 const settle=()=>{pending=null;storage.set('mini-pending-order','null');};
 if(order){
  // 先清購物車再清識別，其他分頁不會看到「沒有待確認、購物車卻還在」的狀態。
  if(mine){storage.set('mini-cart','[]');cart=[];removedLine=null;settle();}
  storage.set('mini-last-order',order.orderNumber);$('order-id').value=order.orderNumber;$('lookup-phone').value='';
  if(mine)await requote();else await syncSaved();
  renderOrder($('success-result'),order,sent.phoneLast3);if(mine)$('phone-last3').value=typedPhone='';$('success-dialog').showModal();cartDialog.close();await loadProducts();
 } else if(!mine) await syncSaved();
 else if(rejected(failure.status,resend)){
  settle();
  if(resend){await loadProducts();await requote(`上一筆訂單沒有成立：${message(failure)}`);}
  else {renderCart();$('quote-message').textContent=`${message(failure)} 購物車已保留，可重試建立訂單。`;}
 } else {quote=null;quotedCart=null;revision++;renderCart();pendingMessage(message(failure));}
 renderProducts();renderCurated();
};
window.addEventListener('storage',event=>{
 // 送出中不打斷；拿到結果後會重新讀取。
 if(!busy&&storage.ok&&(event.key===null||event.key==='mini-pending-order'||event.key==='mini-cart'))syncSaved();
});
$('close-success').onclick=()=>$('success-dialog').close('browse');
$('success-dialog').addEventListener('close',()=>{
 const browse=$('success-dialog').returnValue==='browse';$('success-dialog').returnValue='';
 if($('about-page').hidden)$('search').focus();
 else if(browse){showShop();focusProducts();}
 else $('open-cart').focus();
});
const isLegacyId = value => /^[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}$/i.test(value);
$('order-id').value=storage.get('mini-last-order')||'';
function lookupError(text,field) {
 $('lookup-message').textContent=text;$('lookup-message').className='danger';
 if(field){$(field).setAttribute('aria-invalid','true');$(field).focus();}
}
$('lookup-form').onsubmit=async e=>{
 e.preventDefault();
 const number=$('order-id').value.trim().replace(/^#/,''),phone=$('lookup-phone').value;
 $('lookup-result').innerHTML='';
 for(const id of ['order-id','lookup-phone'])$(id).removeAttribute('aria-invalid');
 // 改版前的訂單只有識別碼、沒有末三碼，仍可用識別碼查。
 const legacy=isLegacyId(number);
 if(!legacy&&!/^MM-\d{8}-\d{3,}$/i.test(number)){lookupError('訂單編號格式像 MM-20261225-018，請再確認一次。','order-id');return;}
 if(!legacy&&!/^\d{3}$/.test(phone)){lookupError('請填下單時留的手機末三碼。','lookup-phone');return;}
 $('lookup-message').className='';$('lookup-message').textContent='查詢中…';$('lookup-submit').disabled=true;
 try{
  const order=legacy?await api(`/api/orders/${number}`):await api('/api/orders/lookup',{orderNumber:number.toUpperCase(),phoneLast3:phone});
  renderOrder($('lookup-result'),order);$('lookup-message').textContent='已找到訂單';
 }catch(error){
  lookupError(error.status===404?'找不到這筆訂單，請確認訂單編號和手機末三碼。':error.status===429&&error.retryAfter?`查詢太多次了，請 ${Math.ceil(error.retryAfter/60)} 分鐘後再試。`:message(error));
 }finally{$('lookup-submit').disabled=false;}
};
if(pending)requote();else renderCart();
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
// 上一頁、下一頁會換回舊網址；條件以畫面為準，補寫回網址，兩者才一致。
window.addEventListener('popstate', renderFilters);
showStorePage();

function focusLookup() {
 if(location.hash==='#lookup'){$('lookup').scrollIntoView();$('order-id').focus({preventScroll:true});}
}
window.addEventListener('hashchange',focusLookup);
focusLookup();

window.addEventListener('offline',()=>{quote=null;quotedCart=null;revision++;renderProducts();renderCurated();renderCart();if(busy)return;if(pending)pendingMessage();else if(cart.length)$('quote-message').textContent=OFFLINE_CART;});
connection=watchConnection(refreshStore,{onRetry:focusList});
