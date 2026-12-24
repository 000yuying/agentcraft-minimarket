import {emptyState, watchConnection} from './states.js';
// 後台與登入頁共用；本檔只含畫面行為、不含任何資料，未登入也可取得。
// 後台為伺服器產生的完整頁面，不添加假的非同步載入骨架。
const disabled=new Map();
function lockForms(){
 for(const control of document.querySelectorAll('form button, form input:not([type=hidden]), form select')){
  if(!navigator.onLine){if(!disabled.has(control))disabled.set(control,control.disabled);control.disabled=true;}
  else if(disabled.has(control)){control.disabled=disabled.get(control);disabled.delete(control);}
 }
}
for(const table of document.querySelectorAll('.table-scroll table')){
 if(table.tBodies[0]?.rows.length===0){
  const existing=table.parentElement.querySelector('.empty');
  const message=existing?.textContent||'目前沒有商品。商品建立功能尚未提供。';existing?.remove();
  const region=document.createElement('div');region.innerHTML=emptyState('目前沒有資料','','package');
  // message 可能含使用者輸入的搜尋文字，只能當純文字放入。
  region.querySelector('p').textContent=message;table.after(region);
 }
}
const login=document.getElementById('login-form');
// 重新載入由使用者觸發，避免遺失尚未送出的庫存輸入；不重送 POST。
watchConnection(null,login
 ?{offlineText:'已輸入的內容仍在畫面上；連上網路後才能登入。',restored:{text:'可以繼續登入。'}}
 :{offlineText:'尚未送出的內容仍在畫面上；連上網路後才能送出。',restored:{text:'請重新載入以更新列表；尚未送出的內容將清除。',label:'重新載入列表',run:()=>location.reload()}});
window.addEventListener('offline',lockForms);window.addEventListener('online',lockForms);lockForms();
document.addEventListener('submit',event=>{if(!navigator.onLine)event.preventDefault();},true);
