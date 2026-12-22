// sprite 回應不快取，離線後才重繪的圖示會抓不到；連線時先把圖形讀進記憶體再直接嵌入。
const shapes=new Map();
export async function cacheIcons() {
 const response=await fetch('/icons/icons.svg');
 const sprite=new DOMParser().parseFromString(await response.text(),'image/svg+xml');
 for(const symbol of sprite.querySelectorAll('symbol'))shapes.set(symbol.id,symbol.innerHTML);
}
// 名稱僅接受本機 sprite 的識別字，不插入任意標記。
export function icon(name) {
 if (!/^[a-z][a-z0-9-]*$/.test(name)) throw new Error('無效圖示名稱');
 return `<svg class="ui-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">${shapes.get(name)||`<use href="/icons/icons.svg#${name}"></use>`}</svg>`;
}
