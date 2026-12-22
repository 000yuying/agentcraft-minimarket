# MINI-S025 前端購物車抽屜

日期：2026-12-21。分支：feat/MINI-S025-cart-drawer-frontend。待審查，未 commit／push／合併／部署；未連網、未新增依賴。開工 Git 工作目錄乾淨，無 `.codegraph/`。

## 實作與範圍

已讀 AGENTS、README、progress、MINI-S020 交接、UI 盤點、架構／分層／模組／coding／Web 語言指南及 portfolio 規範；對照 OpenAPI 的商品、報價與訂單契約及既有 store.js。唯讀設計來源：MMCartDrawer.dc.html、MiniMarket.dc.html，另核對 MMCartDrawerMobile.dc.html。

新增獨立 cart-drawer.js／css，沿用原生 dialog、既有 tokens、購物車狀態與 API。固定標題及底部操作，品項獨立捲動；桌面右側 460px、手機全螢幕；空車、件數、庫存上限提示及最近一次移除復原。復原會合併移除後重新加入的數量並檢查已載入庫存，仍須經後端重新報價；不宣稱預留庫存。開啟聚焦關閉鈕，Esc 由原生 dialog 處理；關閉還原實際觸發鈕，訂單成功切換不搶焦點，重繪數量控制保留焦點。`data-open-cart` 可供目前文件內的動態入口使用。

共用檔案：index 只增加樣式及抽屜內容結構；store.js 保留交易流程，加入模態初始化、復原及呈現狀態；StoreSecurity 只增加兩個具名靜態資產白名單。未改後端資料模型、API、部署或既有測試。

**跨頁尚未完整交付**：此分支目前只在首頁（含查單區）載入購物車。獨立模態模組仍需現有 dialog／交易 adapter，不是單獨引用就能建立整個購物車。未修改未合併 MINI-S021／S022；商品頁合併後須掛載共用交易狀態及抽屜標記，驗證不離開該頁開啟。登入、後台、404 尚未加入抽屜；「任何頁面」涵蓋範圍待本人確認，不宣稱全站通過。

## 文件落差

- `docs/design/ui-inventory.md:17` 原盤點記載手機底部面板，本次已改全螢幕並在文件前段補更新說明。
- `docs/design/ui-inventory.md:7` 記載未見自帶字型，但 static/fonts 及 tokens.css:1–3 已有自帶 Inter／Fraunces／JetBrains Mono；屬先前圖示字型工單，保留歷史盤點、不重寫範圍外內容。
- `README.md:134` 原只說增減／移除，已補抽屜、復原、Esc、焦點及手機說明。
- `index.html:5` 公告寫滿 $800 免運／配送，但現行報價與下單 API 沒有運費、配送或優惠碼，README:138 與現行程式均明確不預留庫存。既有公告屬前案文案，本次不擴大改動；抽屜不複製設計稿「商品保留到結帳完成」或免運結論。

## 待人決定（停止相關部分）

1. 免運差額、運費、優惠碼與「前往結帳」：目前只有直接建立訂單 API，無結帳頁與配送規則。可先沿用現行建立訂單，或另案提供配送／結帳契約後完整接入。現行按鈕保留「建立訂單」，避免誤導。
2. 規格、加購推薦（含店長每週二烤）、最近看過：現行 API 沒有對應資料或規則；可等正式契約，或由本人核准本機瀏覽紀錄及推薦來源。未假造資料。
3. 全站範圍：可限定顧客商品頁（待 MINI-S022 整合），或納入登入、後台及錯誤頁並抽離共用購物車控制器；本次未自行選定。

## 驗證

- `node --test scripts/test-cart-drawer-unit.mjs`：4 項通過，含重複開啟、防搶焦點、失效觸發鈕、內部空白／遮罩及動態入口。
- `npm run test:redesign`：16 項通過，既有主題色票對比包含 4.5:1 檢查；不代表新增抽屜所有實際畫面已驗收。
- `node scripts/check-standard.mjs`、`node workspace-packages/engineering-standard/scripts/check.mjs`：通過，只代表規範引用一致。
- store.js 與新增測試語法、`git diff --check`：通過。
- `node scripts/test-cart-drawer.mjs`：已實際嘗試，listen 127.0.0.1 遭 EPERM；申請沙箱外執行遭拒（approval request failed）。尚未啟動瀏覽器。新增測試涵蓋 390／1440 × 淺／深、正常與報價／下單失敗、重試、保存、成功模態切換、庫存、復原、長內容、44px、鍵盤與多入口；API 為替身，不代表真實後端整合測試。
- 未執行 Gradle、資料庫整合、Spring 匿名資產 HTTP、截圖比對及實際畫面／輔助科技驗收。派工者補跑 `node scripts/test-cart-drawer.mjs`，再跑既有真實商店瀏覽器流程。

Portal 全域進度超出本 worktree 可寫範圍，尚未同步；請接手者依本紀錄同步 MINI-S025 的部分實作、待決策與驗證限制。

## 派工者驗收（2026-12-21）

新增 4 項與既有 16 項通過；390 與 1440 寬、淺深色瀏覽器流程通過（API 為替身）。未驗證：未經 Spring 啟動驗證匿名靜態資源。
