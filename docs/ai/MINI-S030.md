# MINI-S030 關於店家與門市資訊

供派工者、審查者與本人核對實作及重跑驗證。入口為首頁 `/#about`。狀態：已依 2026-12-23 獨立驗收意見修正並重新驗證，待再次審查與人工驗收；未提交、推送、合併或部署。

## 依驗收意見修正（2026-12-23）

已併入 `origin/develop`（含 MINI-S025 購物車抽屜）。`store.js` 衝突保留 develop 的復原按鈕與本工單的分類切換；`docs/progress.md` 兩段都保留。

| 驗收問題 | 修正 |
| --- | --- |
| 關於頁的「繼續選購」「看店長推薦」「繼續逛逛」停在原頁 | `store.js` 的 `showShop()`／`focusProducts()` 共用：切回購物頁、捲動並把焦點移到商品區。購物頁上的「繼續逛逛」維持只關閉抽屜。成功視窗按 Esc 仍留在關於頁，焦點回購物車鈕 |
| 商品數寫「尚未提供」、空照片框 | 商品數與兩張商品照來自 `/api/products`，替代文字為商品名；沒有資料時整塊隱藏 |
| 整頁都是「尚未提供」 | 移除評分、開店年份、店長留言、服務、地圖、地址、時間、公休等無資料區塊，收成一段示範說明；資料到位再加回 |
| 手機導航／電話在最下方且直排 | 800px 以下門市資訊移到標題正下方，640px 以下三鈕並排；手機頁首不放「關於店家」，改由頁尾進入 |
| 程式聚焦的標題出現整條外框 | 只取消 `#about-title` 的外框 |

導航、電話、LINE 三鈕保留停用狀態（設計稿的位置），補上邊框以免在淺底上看不出是按鈕。

## 檔案

`server/src/main/resources/static/` 的 `index.html`、`store.css`、`store.js`、`cart-drawer.js`；`scripts/test-about-browser.mjs`；`docs/images/MINI-S030/`。API、資料模型、權限、依賴均未修改。

## 實際驗證（2026-12-23）

| 檢查 | 結果 |
| --- | --- |
| `./server/gradlew -p server --offline test bootJar`（Java 21、PostgreSQL 18.3 專用容器） | 61 項，0 失敗、0 略過 |
| Node 單元測試 8 個檔 | 32 項通過 |
| `node scripts/test-about-browser.mjs`（替身站與真實 Spring 各一次） | 各 10 組通過 |
| 同一腳本對修改前的靜態檔 | 失敗於「看店長推薦：仍停在關於頁」 |
| `test-cart-drawer.mjs` | 4 組通過 |
| `test-store-browser.mjs`（真實 Spring） | 390／1280 通過 |
| 兩項規範檢查、`git diff HEAD --check` | 通過 |

瀏覽器腳本需要 Playwright；工作樹沒有時設定 `MINI_PLAYWRIGHT_MODULE=<playwright/index.mjs 絕對路徑>`。`test-cart-drawer.mjs` 直接匯入 `playwright`，本次以暫存的模組解析設定指向既有安裝，未安裝依賴。

## 限制

未在實機、Safari、Firefox 或螢幕報讀軟體驗證。故事、營業時間表、地圖、三張資料卡與取貨說明沒有資料來源，尚未對上設計稿。MINI-S057 合併時 `store.js` 的 `loadProducts` 會衝突一處：取 S057 版本，並在成功路徑的 `renderCart();` 後加 `renderAbout();`；已模擬，兩邊瀏覽器腳本全過。

## 待本人決定

1. 首頁既有文案（開店第 12 年、今天營業到 20:00、週二至週日 10:00–20:00、15:00 前下單當天出貨、到店自取）與關於頁「示範專案、不實際收款或出貨」矛盾。建議：首頁改成示範說法（本工單未改首頁文案）。
2. 門市資料來源：建議由後端工單提供已核准資料與契約；另一做法是本人提供可公開的靜態內容。
3. 後台維護畫面沒有設計稿與契約：建議本工單只驗收訪客頁，後台另開工單。
