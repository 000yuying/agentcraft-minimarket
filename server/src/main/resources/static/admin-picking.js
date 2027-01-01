// 揀貨勾選：進度只記在這台裝置，方便中途離開再回來；沒有這支程式時，瀏覽器仍會要求全部勾選。
const detail=document.querySelector('[data-pick-order]');
const form=document.getElementById('pick-form');
const key=`minimarket-pick-${detail.dataset.pickOrder}`;
function read(){try{const saved=JSON.parse(localStorage.getItem(key)||'[]');return Array.isArray(saved)?saved:[];}catch{return [];}}
function start(){
 const boxes=[...document.querySelectorAll('[data-pick]')];
 const submit=form.querySelector('[data-pick-submit]');
 const count=document.querySelector('[data-pick-count]');
 const update=()=>{
  const done=boxes.filter(box=>box.checked).length,left=boxes.length-done;
  count.textContent=`已揀 ${done}／${boxes.length}`;
  submit.textContent=left?`還有 ${left} 項沒揀`:'標記完成';
  submit.disabled=left>0||!navigator.onLine;
 };
 const show=()=>{const saved=read();for(const box of boxes)box.checked=saved.includes(box.dataset.pick);update();};
 for(const box of boxes)box.addEventListener('change',()=>{
  // 只更動這一項；其他分頁可能剛勾了別項。
  const id=box.dataset.pick,others=read().filter(item=>item!==id);
  try{localStorage.setItem(key,JSON.stringify(box.checked?[...others,id]:others));}catch{/* 無法保存時仍可在本頁勾選 */}
  update();
 });
 window.addEventListener('storage',event=>{if(event.key===key||event.key===null)show();});
 // 等共用的離線處理更新按鈕後，再依勾選進度重算。
 for(const name of ['online','offline'])window.addEventListener(name,()=>setTimeout(update));
 show();
}
if(form)start();
// 伺服器確認完成後才清除；送出失敗時勾選仍在。
else try{localStorage.removeItem(key);}catch{/* 不影響查看 */}
