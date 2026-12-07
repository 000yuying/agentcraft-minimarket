import {chromium} from 'playwright';
import assert from 'node:assert/strict';
const {MINI_ADMIN_USER:user,MINI_ADMIN_PASSWORD:password,MINI_EXPECT_ORDER:order}=process.env;
if(!user||!password||!order)throw new Error('請提供管理員帳號、密碼與預期訂單環境變數');
const browser=await chromium.launch({headless:true});
try {
 const page=await browser.newPage({viewport:{width:1280,height:900}});
 await page.goto(new URL('/admin',process.env.MINI_BASE_URL||'http://127.0.0.1:8024/').href);
 await page.getByLabel('帳號',{exact:true}).fill(user);
 await page.getByLabel('密碼',{exact:true}).fill(password);
 await page.getByRole('button',{name:'登入',exact:true}).click();
 await page.waitForURL('**/admin');
 await page.getByRole('link',{name:'訂單',exact:true}).click();
 await page.locator(`[title="${order}"]`).waitFor();
 assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
 await page.getByRole('link',{name:'商品庫存',exact:true}).click();
 await page.waitForFunction(()=>{const imgs=[...document.querySelectorAll('.thumbnail img')];return imgs.length>0&&imgs.every(img=>img.complete&&img.naturalWidth>0);});
 console.log('後台商品庫存照片縮圖載入：通過');
 console.log('後台登入與指定訂單可見：通過');
} catch {
 console.error('後台瀏覽器驗證失敗，請確認服務、登入資料與預期訂單；為保護密碼不輸出操作追蹤。');
 process.exitCode=1;
} finally {await browser.close();}
