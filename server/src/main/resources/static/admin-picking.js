// 揀貨勾選：進度只記在這台裝置，方便中途離開再回來；沒有這支程式時，瀏覽器仍會要求全部勾選。
const form=document.getElementById('pick-form');
const boxes=[...document.querySelectorAll('[data-pick]')];
const submit=form.querySelector('[data-pick-submit]');
const count=document.querySelector('[data-pick-count]');
const key=`minimarket-pick-${form.dataset.order}`;
function read(){try{const saved=JSON.parse(localStorage.getItem(key)||'[]');return Array.isArray(saved)?saved:[];}catch{return [];}}
function update(){
 const done=boxes.filter(box=>box.checked).length,left=boxes.length-done;
 count.textContent=`已揀 ${done}／${boxes.length}`;
 submit.textContent=left?`還有 ${left} 項沒揀`:'標記完成';
 submit.disabled=left>0||!navigator.onLine;
}
const saved=read();
for(const box of boxes){
 box.checked=saved.includes(box.dataset.pick);
 box.addEventListener('change',()=>{
  try{localStorage.setItem(key,JSON.stringify(boxes.filter(item=>item.checked).map(item=>item.dataset.pick)));}catch{/* 無法保存時仍可在本頁勾選 */}
  update();
 });
}
form.addEventListener('submit',event=>{if(!event.defaultPrevented)try{localStorage.removeItem(key);}catch{/* 不影響送出 */}});
// 等共用的離線處理更新按鈕後，再依勾選進度重算。
for(const name of ['online','offline'])window.addEventListener(name,()=>setTimeout(update));
update();
