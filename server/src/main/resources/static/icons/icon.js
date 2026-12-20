// 名稱僅接受本機 sprite 的識別字，不插入任意標記。
export function icon(name) {
 if (!/^[a-z][a-z0-9-]*$/.test(name)) throw new Error('無效圖示名稱');
 return `<svg class="ui-icon" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><use href="/icons/icons.svg#${name}"></use></svg>`;
}
