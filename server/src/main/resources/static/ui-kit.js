import {openDialog,showUndo} from './ui.js';
const samples=document.getElementById('samples');
const themes=['light','dark'];
const states=['一般','hover','focus','disabled','載入中'];
const icon=name=>{const paths={menu:'M4 6h16M4 12h16M4 18h16',search:'M15 15l5 5M17 10a7 7 0 1 1-14 0 7 7 0 0 1 14 0',bag:'M5 8h14l-1 13H6L5 8M9 8V6a3 3 0 0 1 6 0v2',close:'M6 6l12 12M18 6L6 18',page:'M6 3h9l4 4v14H6V3M10 11h5M10 15h5',error:'M12 7v6M12 17v1M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20',offline:'M3 3l18 18M4 10a13 13 0 0 1 4-3M12 6a13 13 0 0 1 8 4M8 15a6 6 0 0 1 7-1M12 19v1'};return `<svg class="ui-icon" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="${paths[name]}"/></svg>`};
const variants=[['品牌主要','ui-button--brand'],['主要',''],['主要（小）','ui-button--small'],['次要','ui-button--secondary'],['圖示','ui-button--icon'],['LINE','ui-button--line']];
// 每個 iframe 是獨立主題根節點，也讓 dialog 的 top layer 使用正確色票。
if(!new URLSearchParams(location.search).has('sample')) {
 for(const theme of themes){const section=document.createElement('section');const heading=document.createElement('h2');heading.textContent=theme==='light'?'淺色全元件':'深色全元件';const frame=document.createElement('iframe');frame.src=`ui-kit.html?sample=${theme}`;frame.title=heading.textContent;frame.width='100%';frame.height='3500';frame.addEventListener('load',()=>{frame.height=String(frame.contentDocument.documentElement.scrollHeight+32)});section.append(heading,frame);samples.append(section)}
} else {
 document.documentElement.dataset.theme=new URLSearchParams(location.search).get('sample')==='dark'?'dark':'light';
 const section=(title,html)=>`<section><h2>${title}</h2>${html}</section>`;
 const attrs=i=>`${i===1?'data-state="hover"':i===2?'data-state="focus"':i===3?'disabled':i===4?'aria-busy="true"':''}`;
 let html=variants.map(([label,variant])=>section(label,`<div class="ui-kit__row">${states.map((state,i)=>`<button class="ui-button ${variant}" ${attrs(i)} aria-label="${label}・${state}">${label==='圖示'?icon('bag'):label}</button>`).join('')}</div>`)).join('');
 html+=section('篩選膠囊／分類與底線分頁', ['ui-filter','ui-tab'].map(cls=>`<div class="ui-kit__row">${states.slice(0,4).map((state,i)=>`<button class="${cls}" ${attrs(i)}>茶葉・${state}</button>`).join('')}<button class="${cls}" ${cls==='ui-filter'?'aria-pressed="true"':'aria-current="true"'}>已選取</button></div>`).join(''));
 html+=section('標籤',`<div class="ui-kit__row"><span class="ui-tag">新品</span><span class="ui-tag ui-tag--success">店長推薦</span><span class="ui-tag ui-tag--muted">缺貨</span><span class="ui-tag ui-tag--warning">貨到通知</span></div><p>靜態標籤無互動狀態。</p>`);
 html+=section('輸入框',`<div class="ui-kit__columns">${states.map((state,i)=>`<label class="ui-field">訂單識別碼・${state}<input class="ui-input" ${attrs(i)} placeholder="輸入識別碼" ${i===4?'readonly aria-describedby="input-loading"':''}>${i===4?'<span id="input-loading" class="ui-loading" role="status">載入中，請稍候</span>':''}</label>`).join('')}<label class="ui-field">錯誤<input class="ui-input" aria-invalid="true" aria-describedby="input-error" value="格式錯誤"><span id="input-error" class="ui-error">請確認訂單識別碼格式</span></label></div>`);
 html+=section('商品卡',`<div class="ui-kit__columns">${['一般','缺貨','載入失敗'].map((s,i)=>`<article class="ui-product"><div class="ui-product__art">${i===2?'商品圖片準備中':'茶葉示意'}<button class="ui-button ui-button--small ui-product__add" aria-label="加入購物車：小店茶葉" ${i===1?'disabled':''}>＋ 加入</button></div><div class="ui-product__body"><h3>小店茶葉・${s}</h3><p class="ui-product__price">$120</p></div></article>`).join('')}</div>`);
 html+=section('頁首與後台側欄',`<header class="ui-header"><button class="ui-button ui-button--icon" aria-label="選單">${icon('menu')}</button><strong>MiniMarket</strong><div><button class="ui-button ui-button--icon" aria-label="搜尋">${icon('search')}</button><button class="ui-button ui-button--icon" aria-label="購物袋">${icon('bag')}</button></div></header><nav class="ui-sidebar" aria-label="後台"><a class="ui-button ui-button--secondary" href="#states">訂單</a><button class="ui-button ui-button--secondary" disabled>庫存（停用）</button></nav>`);
 html+=section('對話框與購物車抽屜',`<div class="ui-kit__row"><button class="ui-button" data-open="modal">開啟對話框</button><button class="ui-button" data-open="drawer">開啟購物車</button></div><div class="ui-dialog">浮層一般內容 <span class="ui-error">錯誤：請稍後重試</span></div><dialog id="modal" class="ui-dialog" aria-labelledby="modal-title"><h2 id="modal-title">確認操作</h2><p>使用 Tab、Shift+Tab 與 Escape 操作。</p><form method="dialog"><button class="ui-button">關閉</button></form></dialog><dialog id="drawer" class="ui-dialog ui-drawer" aria-labelledby="drawer-title"><div class="ui-drawer__handle" aria-hidden="true"></div><header class="ui-drawer__header"><h2 id="drawer-title">購物袋・1 件</h2><form method="dialog"><button class="ui-button ui-button--icon" aria-label="關閉購物袋">${icon('close')}</button></form></header><div class="ui-drawer__content"><p>茶葉 × 1・$120</p><p class="ui-error">示範錯誤：庫存不足</p></div><div class="ui-drawer__footer"><p class="ui-drawer__subtotal"><span>小計（運費結帳時計算）</span><strong>$120</strong></p><button class="ui-button ui-button--brand">前往結帳</button><form method="dialog"><button class="ui-button ui-button--secondary">繼續逛逛</button></form></div></dialog>`);
 html+=section('復原提示',`<button class="ui-button ui-button--secondary" id="remove">示範移除</button><div class="ui-toast" id="undo-region" role="status" hidden><span id="undo-message">已移除</span><button class="ui-button ui-button--small" id="undo">復原</button></div><p id="undo-result" role="status"></p>`);
 html+=section('狀態頁',`<div id="states" class="ui-kit__columns">${[['空狀態','購物袋還是空的','開始逛逛'],['搜尋無結果','換個關鍵字再試試','清除搜尋'],['404','找不到這個頁面','回到首頁'],['500','系統暫時無法處理','稍後重試'],['離線','請確認網路連線','重新連線']].map(([title,desc,action],i)=>`<article class="ui-status"><span class="ui-status__icon">${icon(['bag','search','page','error','offline'][i])}</span><h2>${title}</h2><p>${desc}</p>${i===1?'<div class="ui-kit__row" aria-label="建議關鍵字"><button class="ui-filter">綠茶</button><button class="ui-filter">烏龍茶</button><button class="ui-filter">茶包</button></div>':''}<button class="ui-button ui-button--small ${i===0?'ui-button--brand':''}">${action}</button></article>`).join('')}<article class="ui-status" aria-busy="true" aria-label="商品載入中"><div class="ui-skeleton"></div><div class="ui-skeleton"></div><p>載入中</p></article></div>`);
 samples.innerHTML=html;
 // 複合元件亦逐一展示共用狀態；靜態預覽不開啟 top layer。
 const matrix=document.createElement('section');
 matrix.innerHTML='<h2>複合元件狀態矩陣</h2><p>每組依序為一般、hover、focus、停用、錯誤、載入中。預覽中的動作不連接業務資料。</p>';
 for(const [name,selector] of [['商品卡','.ui-product'],['頁首','.ui-header'],['後台側欄','.ui-sidebar'],['浮層','.ui-dialog:not(dialog)'],['購物車抽屜','#drawer'],['對話框','#modal'],['復原提示','.ui-toast'],['空狀態','.ui-status'],['搜尋無結果','.ui-status:nth-child(2)'],['404','.ui-status:nth-child(3)'],['500','.ui-status:nth-child(4)'],['離線','.ui-status:nth-child(5)']]) {
  const original=samples.querySelector(selector);
  const heading=document.createElement('h3');heading.textContent=name;matrix.append(heading);
  const grid=document.createElement('div');grid.className='ui-kit__columns';
  for(const state of ['一般','hover','focus','disabled','錯誤','載入中']) {
   const cell=document.createElement('article');const label=document.createElement('p');label.textContent=state;
   const preview=document.createElement('div');preview.className=original.className.replace('ui-drawer','ui-drawer-preview');preview.innerHTML=original.innerHTML;preview.hidden=false;
   preview.querySelectorAll('[id]').forEach(node=>node.removeAttribute('id'));
   preview.querySelectorAll('[aria-labelledby],[aria-describedby],[data-open]').forEach(node=>{node.removeAttribute('aria-labelledby');node.removeAttribute('aria-describedby');node.removeAttribute('data-open')});
   preview.querySelectorAll('form').forEach(form=>form.addEventListener('submit',event=>event.preventDefault()));
   preview.querySelectorAll('a').forEach(link=>{const button=document.createElement('button');button.className=link.className;button.textContent=link.textContent;link.replaceWith(button)});
   if(['hover','focus'].includes(state)){preview.dataset.state=state;preview.querySelectorAll('button,input').forEach(node=>node.dataset.state=state)}
   if(state==='disabled')preview.querySelectorAll('button,input').forEach(node=>node.disabled=true);
   if(state==='錯誤'){const message=document.createElement('p');message.className='ui-error';message.textContent='示範錯誤：請稍後重試';preview.append(message)}
   if(state==='載入中'){preview.setAttribute('aria-busy','true');const skeleton=document.createElement('div');skeleton.className='ui-skeleton';skeleton.setAttribute('aria-label','載入中');preview.append(skeleton);preview.querySelectorAll('button').forEach(node=>node.disabled=true)}
   cell.append(label,preview);grid.append(cell);
  }
  matrix.append(grid);
 }
 samples.append(matrix);

 document.querySelectorAll('[data-open]').forEach(button=>button.addEventListener('click',()=>openDialog(document.getElementById(button.dataset.open),button)));
 let dismiss;
 const region=document.getElementById('undo-region');
 document.getElementById('remove').addEventListener('click',()=>{dismiss?.();document.getElementById('undo-result').textContent='';dismiss=showUndo(region,document.getElementById('undo'))});
 region.addEventListener('undo',()=>{document.getElementById('undo-result').textContent='已復原';document.getElementById('remove').focus()});
 document.querySelectorAll('.ui-filter:not(:disabled)').forEach(button=>button.addEventListener('click',()=>button.setAttribute('aria-pressed',button.getAttribute('aria-pressed')!=='true')));
 document.querySelectorAll('.ui-tab:not(:disabled)').forEach(button=>button.addEventListener('click',()=>{button.parentElement.querySelectorAll('.ui-tab').forEach(tab=>tab.removeAttribute('aria-current'));button.setAttribute('aria-current','true')}));
}
document.querySelectorAll('[data-mode]').forEach(button=>button.addEventListener('click',()=>{document.documentElement.dataset.theme=button.dataset.mode}));
