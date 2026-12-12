/* 示範設定載入失敗時，商店照常運作。密碼僅帶入 password 欄位。 */
export async function loadDemo(fetcher = fetch) {
 try {
  const response = await fetcher('/api/demo', { cache: 'no-store', signal: AbortSignal.timeout(5000) });
  if (!response.ok) return null;
  const info = await response.json();
  if (!Number.isInteger(info.reset_minutes) || info.reset_minutes <= 0 || !Array.isArray(info.accounts)) return null;
  return info;
 } catch { return null; }
}
async function showDemo() {
 const info = await loadDemo();
 if (!info) return;
 const banner = document.createElement('aside');
 banner.className = 'demo-banner';
 banner.textContent = `這是示範環境，資料每 ${info.reset_minutes} 分鐘重置；請勿輸入真實資料，也不會實際收款或出貨。`;
 document.body.prepend(banner);
 const form = document.getElementById('login-form');
 if (!form) return;
 const choices = document.createElement('section');
 choices.className = 'demo-accounts';
 const title = document.createElement('h2'); title.textContent = '試用示範帳號'; choices.append(title);
 for (const account of info.accounts) {
  const button = document.createElement('button');
  button.type = 'button'; button.className = 'btn';
  button.textContent = `${account.label}（${account.email}）：${account.role === 'MANAGER' ? '查看訂單、推進訂單狀態與調整庫存' : '查看訂單與商品庫存'}；帶入帳密`;
  button.disabled = !info.password;
  button.onclick = () => { form.elements.username.value = account.email; form.elements.password.value = info.password; };
  choices.append(button);
 }
 if (!info.password) { const notice = document.createElement('p'); notice.textContent = '示範帳號暫時無法使用。'; choices.append(notice); }
 form.before(choices);
}
if (typeof document !== 'undefined') showDemo();
