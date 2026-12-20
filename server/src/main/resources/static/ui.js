// 原生 dialog 提供 Escape、模態焦點限制；關閉時明確還原觸發者焦點。
export function openDialog(dialog, trigger) {
 if (dialog.open) return;
 dialog.addEventListener('close', () => trigger?.focus(), {once:true});
 dialog.showModal();
}
export function showUndo(region, undo, delay=8000, timer=globalThis) {
 region.hidden=false;
 let handle;
 const dismiss=()=>{region.hidden=true;undo.removeEventListener('click',restore);region.removeEventListener('focusin',pause);region.removeEventListener('focusout',resume);timer.clearTimeout(handle)};
 const restore=()=>{region.dispatchEvent(new Event('undo'));dismiss()};
 const pause=()=>timer.clearTimeout(handle);
 const resume=()=>{pause();handle=timer.setTimeout(()=>{if(!region.contains(region.ownerDocument.activeElement))dismiss()},delay)};
 undo.addEventListener('click',restore);
 region.addEventListener('focusin',pause);
 region.addEventListener('focusout',resume);
 resume();
 return dismiss;
}

export {icon} from './icons/icon.js';
