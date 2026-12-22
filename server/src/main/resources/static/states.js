import {icon, cacheIcons} from './icons/icon.js';
export function emptyState(title, description, symbol='search', action='') {
 return `<div class="state-empty"><span class="state-empty__icon">${icon(symbol)}</span><h3>${title}</h3><p>${description}</p>${action}</div>`;
}
// 骨架要和載入後的版面一致：card 為商品卡、pick 為推薦卡、row 為橫式小卡、pill 為分類膠囊。
const skeletons = {
 card:'<div class="state-skeleton" aria-hidden="true"><span class="sk-art"></span><span class="sk-small"></span><span></span><span></span><span class="sk-button"></span></div>',
 pick:'<div class="state-skeleton state-skeleton--pick" aria-hidden="true"><span class="sk-art"></span><span></span><span class="sk-text"></span></div>',
 row:'<div class="state-skeleton state-skeleton--row" aria-hidden="true"><span class="sk-art"></span><div><span></span><span class="sk-small"></span></div></div>',
 pill:'<span class="state-pill" aria-hidden="true"></span>',
};
export function skeletonCards(count=8, kind='card') {
 return skeletons[kind].repeat(count);
}
// online 事件只代表網路介面恢復；刷新成功後才宣告資料更新。
// 沒有 refresh（後台是伺服器產生的整頁）時只提示恢復，可附上由使用者按下的動作。
export function watchConnection(refresh, {win=window, nav=navigator, doc=document, offlineText='畫面和購物車都保留著，恢復後會自動更新；連上網路後才能送出操作。', restored={text:''}, onRetry=()=>{}}={}) {
 if(win.DOMParser)cacheIcons().catch(()=>{});
 const banner=doc.createElement('aside');banner.className='connection-state';banner.setAttribute('role','status');banner.hidden=true;doc.body.prepend(banner);
 let version=0, timer, failed=false, action;
 const show=(symbol,title,text,{success=false,button}={})=>{
  action=button?.run;
  banner.innerHTML=`${icon(symbol)}<strong>${title}</strong>${text?`<span>${text}</span>`:''}${button?`<button type="button" class="btn">${button.label}</button>`:''}`;
  banner.classList.toggle('connection-state--ok',success);banner.hidden=false;
 };
 const done=(title,text)=>{failed=false;show('check',title,text,{success:true});timer=win.setTimeout(()=>{banner.hidden=true;},5000);};
 const update=async()=>{
  const current=++version;win.clearTimeout(timer);failed=false;
  if(!nav.onLine){show('wifi-off','目前沒有網路',offlineText);return;}
  if(!refresh){
   if(restored.label)show('check','網路已恢復',restored.text,{success:true,button:restored});
   else done('網路已恢復',restored.text);
   return;
  }
  show('rotate-cw','網路已恢復','正在更新資料…');
  let ok=false;try{ok=await refresh();}catch{}
  if(current!==version||!nav.onLine)return;
  if(ok)done('已重新連線','價格與庫存已更新');
  else{failed=true;show('triangle-alert','資料尚未更新','價格與庫存可能不是最新的。',{button:{label:'重試',run:update}});}
 };
 banner.addEventListener('click',event=>{if(event.target.closest('button')&&action){const run=action;onRetry(event);run();}});
 win.addEventListener('offline',update);win.addEventListener('online',update);
 if(!nav.onLine)update();
 // 其他入口重試成功時，清除頂端「尚未更新」的舊提示。
 return {banner, resolve(){if(failed&&nav.onLine)done('已重新連線','價格與庫存已更新');}};
}
