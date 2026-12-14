# MINI-S020 前端改版：小店首頁與 CIS 套用

這份紀錄供本人與接手者審查、重跑測試及驗收使用。

- 目標：依本人核准的高保真畫板（`docs/design/hifi/MiniMarket*.dc.html`）與 CIS1～4，把購物首頁改成巷口小店風格，套用遮陽棚標誌、陶土紅色系與 Fraunces 字標；保留購物車、下單、查單與後台功能及 API。
- 規格：[MINI-S020 前端改版規格](../design/MINI-S020-frontend-redesign.md)。
- 分支：`feat/MINI-S020-frontend-redesign`；基準：`origin/develop`（d5362c5）。
- 狀態：規格與實作已提交，待 Code Review 與人工驗收；未合併、未部署。
- 依賴：既有 Spring Boot 靜態頁、`/api/products` 等 API、Playwright 瀏覽器測試（需本機資料庫）。

## 設計決定

- 預設淺色，提供淺色／深色／跟隨系統三段手動切換。
- 字標：用 `fonttools` 把 Fraunces 600（SIL OFL 1.1）的「MiniMarket」外框化成 SVG 路徑（字距 -0.03em，座標取整數），存為 `server/src/main/resources/static/brand/minimarket-wordmark.svg`；網站不載入任何字型檔。
- 內文沿用本機字體堆疊（Noto Sans TC 優先），價格用表格數字，不用 Inter。
- 對比度以 `python3 docs/design/tools/MINI-S020-contrast.py` 實算，結果寫在規格 4.3；輸入框外框、成功綠、危險紅三處因對比或辨識度與畫板不同。
- 查單沿用訂單識別碼，不做畫板上的「手機末三碼」（API 不支援）。

## 實際執行的指令與結果

- `git worktree add ... -b feat/MINI-S020-frontend-redesign origin/develop`：建立獨立工作目錄。
- `python3 docs/design/tools/MINI-S020-contrast.py`：全部一般文字組合 ≥ 4.5:1，非文字元件 ≥ 3:1。
- 以 Playwright 截圖核對外框化字標顯示正常。
- 實作與測試結果：見下方「實作交接」與「規劃 AI 複驗」。

## 2026-12-13 實作交接（Codex CLI）

- 依規格第 4／6／9／10 節套用色票、首頁區塊、遮陽棚標誌、既有 SVG 字標及三態主題；頁尾個資使用佔位文字。
- 推薦／常備區只使用 API 有回傳的商品，沿用購物車操作、busy 防護與圖片備援；新增真實狀態的查單進度，移除舊主打與單獨查單頁面。
- 保留 API、報價、冪等鍵、表單、CSRF 與權限流程；靜態白名單僅新增 theme.js、favicon.svg、brand/**。未修改字標、未新增依賴。
- `node --test scripts/test-product-images.mjs scripts/test-local-env.mjs scripts/test-demo-account.mjs scripts/test-demo-ui.mjs scripts/test-theme.mjs scripts/test-store-redesign.mjs`：19 項通過。
- `node --check`：static 內全部 JS，以及 test-store-browser.mjs、test-product-images.mjs、test-theme.mjs、test-store-redesign.mjs 均通過。
- `node scripts/check-standard.mjs`、`node workspace-packages/engineering-standard/scripts/check.mjs`：通過；僅代表規範一致。
- `git diff --check`：修正一處行尾空白後通過。
- 瀏覽器、資料庫整合與 Kotlin／Gradle 測試未執行；未啟動服務。390／1280px 實際畫面、完整購物與後台流程仍待環境驗收，不宣稱通過。
- test-store-browser.mjs 已補首頁結構、Hero 單一按鈕、三態主題與重整持久性，並先捲到 catalog 再驗證圖片；保留原購物流程與 390px 溢位檢查。
- Portal 全域進度：由主代理統一更新，本任務不修改 Portal。

## 規劃 AI 複驗（2026-12-13）

- 小修：手機（<640px）全部商品格改為兩欄，避免單欄過長（`store.css`）。
- `JAVA_HOME=<本機 Java 21> ./server/gradlew -p server --offline test -PunitOnly bootJar --no-daemon`：34 項通過（排除 integration 標記），bootJar 建置成功。Testcontainers 整合測試未執行。
- 以一次性 PostgreSQL 18 容器（本機 127.0.0.1、腳本白名單內的預覽資料庫名稱、隨機密碼）與 `npm run dev:store`（APP_PORT=8158，自動載入示範資料）啟動：
  - `npm run test:browser`：390px 與 1280px「分類→加入→調數量→下單→識別碼與複製→重整查單」皆通過（含新增的首頁區塊、單一主要按鈕與主題檢查）。
  - 以 `create-account.mjs --password-stdin` 建立臨時店長帳號後執行 `scripts/test-admin-browser.mjs`：後台登入、指定訂單可見、商品庫存縮圖載入皆通過。
  - Playwright 截圖逐張檢視：1440px 淺色／深色、390px、登入頁、後台深色；390px 與 1440px 無橫向捲軸；後台主題切換鈕可循環並更新 aria-label。唯一 404 為非示範模式下的 `/api/demo`（既有行為）。
  - 驗證後已停止服務並刪除容器與臨時密碼檔。
- Node 19 項、`node --check`、兩項規範檢查、`git diff --check` 通過；以 grep 檢查差異無私人路徑、金鑰樣式字串與真實個資。
- 未執行：axe 自動無障礙掃描、實機螢幕報讀、Testcontainers 整合測試、正式環境部署。

## 2026-12-14 缺陷修正

- 僅在 640px 以下覆寫購物車面板 `max-width:100%`，保留桌面版；390px 瀏覽器流程新增面板寬度等於視窗寬度的斷言。
- 僅調整 `authenticationEntryPoint`：`/api/` 維持 403，`/admin` 與 `/admin/` 子路徑維持導向 `/login`，其他匿名請求使用 `sendError(404)`。授權規則、CSRF、篩選器均未修改。
- 新增 Spring Boot 靜態 404 錯誤頁，沿用 tokens.css、store.css、theme.js，提供三態主題與至少 44px 高的「回首頁」連結；未變更宅配文案或新增相依。
- 新增 `StoreSecurityIntegrationTests`：標記 integration、匯入既有 TestcontainersConfiguration，使用不跟隨轉址的真實 HTTP，涵蓋匿名後台（含不存在子路徑）、缺少／有效 CSRF 權杖的匿名寫入、私人 API、訪客 404／首頁連結與首頁 200；不需測試資料庫環境變數。
- 實際檢查：六份既有 Node 測試共 21 項通過；`node --check scripts/test-store-browser.mjs`、兩項工程規範檢查及 `git diff --check` 通過。人工檢視差異，安全設定異動僅限上述回應分流。
- `JAVA_HOME=<本機 Java 21> ./server/gradlew -p server --offline test -PunitOnly --no-daemon` 在 wrapper 鎖檔遭沙箱拒絕，尚未編譯；沙箱外執行的核准請求遭拒，未取得 Kotlin 編譯或單元測試結果。
- 依本輪限制未啟停任何服務，因此未執行瀏覽器與 Testcontainers 整合測試；未 commit、push、合併或發布。Portal 全域進度由主代理統一更新，本輪僅追加本任務紀錄。
