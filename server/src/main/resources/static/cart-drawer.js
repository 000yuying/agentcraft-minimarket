// 原生 dialog 負責焦點限制與 Esc；所有觸發鈕共用此入口，不改動交易狀態。
export function initCartDrawer({dialog, successDialog, showShop=()=>false}) {
 let opener=null;
 const open=trigger=>{
  if(dialog.open)return;
  opener=trigger;
  dialog.showModal();
  document.documentElement.classList.add('cart-modal-open');
  dialog.querySelector('#close-cart').focus();
 };
 document.addEventListener('click',event=>{
  const trigger=event.target.closest('#open-cart, [data-open-cart]');
  if(trigger){event.preventDefault();open(trigger);return;}
  if(!dialog.contains(event.target))return;
  const browse=event.target.closest('[data-cart-browse]');
  // 「繼續逛逛」在購物頁只要關閉抽屜；在關於頁則要先切回商品區。
  const switched=(browse||event.target.closest('.cart-continue'))&&showShop();
  if(browse||switched){
   const target=document.querySelector('#picks:not([hidden]) h2, #catalog h2');
   if(target){target.tabIndex=-1;opener=target;}
   dialog.close();
   if(target){target.focus();target.scrollIntoView({block:'start'});}
  }
  else if(event.target.closest('#close-cart, [data-cart-close]'))dialog.close();
 });
 dialog.addEventListener('click',event=>{
  if(event.target!==dialog)return;
  const rect=dialog.getBoundingClientRect();
  if(event.clientX<rect.left||event.clientX>rect.right||event.clientY<rect.top||event.clientY>rect.bottom)dialog.close();
 });
 dialog.addEventListener('close',()=>{
  document.documentElement.classList.remove('cart-modal-open');
  if(!successDialog?.open&&opener?.isConnected)opener.focus({preventScroll:true});
 });
 return {open};
}
