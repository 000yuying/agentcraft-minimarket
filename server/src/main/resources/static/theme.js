'use strict';
(() => {
 const modes = ['light', 'dark', 'system'];
 const labels = {light:'淺色', dark:'深色', system:'跟隨系統'};
 const icons = {
  light:'<circle cx="12" cy="12" r="4"/><path d="M12 2v2m0 16v2M2 12h2m16 0h2M5 5l1.5 1.5m11 11L19 19M5 19l1.5-1.5m11-11L19 5"/>',
  dark:'<path d="M20.5 13A8.5 8.5 0 0 1 11 3.5 8.5 8.5 0 1 0 20.5 13z"/>',
  system:'<rect x="3" y="4" width="18" height="13" rx="2"/><path d="M8 21h8m-4-4v4"/>'
 };
 let mode = 'light';
 try {const saved = localStorage.getItem('mini-theme'); if(modes.includes(saved)) mode = saved;} catch {}
 const apply = () => {
  document.documentElement.dataset.theme = mode;
  document.querySelectorAll('[data-theme-toggle]').forEach(button => {
   button.setAttribute('aria-label', `切換顯示模式，目前：${labels[mode]}`);
   button.innerHTML = `<svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${icons[mode]}</svg>`;
  });
 };
 apply();
 const bind = () => {
  apply();
  document.querySelectorAll('[data-theme-toggle]').forEach(button => button.addEventListener('click', () => {
   mode = modes[(modes.indexOf(mode) + 1) % modes.length];
   try {localStorage.setItem('mini-theme', mode);} catch {}
   apply();
   const feedback = document.getElementById('feedback') || document.getElementById('theme-feedback');
   if(feedback) feedback.textContent = `顯示模式：${labels[mode]}`;
  }));
 };
 if(document.readyState === 'loading') document.addEventListener('DOMContentLoaded', bind, {once:true}); else bind();
})();
