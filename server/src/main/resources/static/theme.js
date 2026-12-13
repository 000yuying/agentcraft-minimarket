'use strict';
(() => {
 const modes = ['light', 'dark', 'system'];
 const labels = {light:'淺色', dark:'深色', system:'跟隨系統'};
 let mode = 'light';
 try {const saved = localStorage.getItem('mini-theme'); if(modes.includes(saved)) mode = saved;} catch {}
 const apply = () => {
  document.documentElement.dataset.theme = mode;
  document.querySelectorAll('[data-theme-toggle]').forEach(button => {
   button.setAttribute('aria-label', `切換顯示模式，目前：${labels[mode]}`);
   button.textContent = {light:'☼', dark:'☾', system:'◐'}[mode];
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
