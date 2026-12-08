'use strict';
// 送出後顯示載入中，避免重複送出；輸入時清除錯誤樣式。
const form = document.getElementById('login-form');
const submit = document.getElementById('login-submit');
form.addEventListener('submit', () => {
 submit.disabled = true;
 submit.setAttribute('aria-busy', 'true');
 submit.innerHTML = '<span class="spinner" aria-hidden="true"></span>登入中…';
});
form.querySelectorAll('input').forEach(input => input.addEventListener('input', () => {
 form.querySelectorAll('.input-error').forEach(el => { el.classList.remove('input-error'); el.removeAttribute('aria-invalid'); });
}));
window.addEventListener('pageshow', () => { submit.disabled = false; submit.removeAttribute('aria-busy'); submit.textContent = '登入'; });
