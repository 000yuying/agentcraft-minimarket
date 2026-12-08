# MINI-S007：本機埠號由環境檔設定

日期：2026-12-08。分支：feat/MINI-S007-local-port；起點：6d906cc（MINI-S006）。目的：依本人核准 STD-S008，統一本機 APP_PORT，消除啟動與測試網址的固定埠號。

## 修改

- `.env.example` 提供預設 APP_PORT；實際 `.env`／`.env.local` 已確認被 .gitignore 忽略。
- `server/src/main/resources/application.properties` 使用 `server.port=${APP_PORT:8140}`，是唯一程式預設來源。
- `scripts/local-env.mjs` 用 Node 原生 loadEnvFile 讀取根目錄 .env，缺檔使用預設；外部環境優先。集中驗證 1024～65535 整數，暫時相容 MINI_PREVIEW_PORT 並提示淘汰，APP_PORT 優先。
- dev-store 不再傳入固定 server.port，透過 APP_PORT 傳給 Spring Boot；健康檢查使用相同埠。仍僅監聽 127.0.0.1。
- 兩個瀏覽器腳本 MINI_BASE_URL 未指定時由 APP_PORT 推算。Postman 移除集合的固定網址，以 test-postman 包裝入口提供 base_url；OpenAPI servers 改相對網址 `/`，未改端點契約。
- 新增 test:config、test:postman，README、server/README、CHANGELOG 與 progress 同步。無 API_PORT、Android、CORS／CSRF 或業務邏輯變更。

## 實際驗證

| 指令 | 結果 |
| --- | --- |
| `npm ci --offline --ignore-scripts` | 通過，安裝 2 套件，audit 零弱點 |
| `npm run test:config` | 3 項通過：預設／範例一致、舊名警告／優先序／非法值、真實環境檔／外部環境優先／網址衍生 |
| `for f in scripts/*.mjs; do node --check "$f" || exit; done` | 通過；本專案無獨立 Node 型別檢查指令 |
| `node scripts/check-standard.mjs` | 通過，0.2.1 引用一致 |
| `node workspace-packages/engineering-standard/scripts/check.mjs` | 通過，內容與格式一致；非完整架構或靜態分析 |
| `postman collection lint postman/collections/guest-checkout` | 通過，3 請求、零錯誤／警告 |
| `postman collection lint postman/collections/local-login` | 通過，2 請求、零錯誤／警告 |
| `./server/gradlew -p server --offline test build --no-daemon` | 失敗：Gradle wrapper 鎖檔 Operation not permitted；未進入編譯，不宣稱 build 或 Kotlin 測試通過 |
| `npm run test:orders` | 失敗：未提供 MINI_DATABASE_URL，Invalid URL；未連線或修改資料庫 |
| `npm run test:browser` | 最初缺 Playwright；離線安裝後重跑仍失敗，缺 Chromium executable；未啟動瀏覽器 |
| `node scripts/test-admin-browser.mjs` | 離線安裝後重跑失敗：缺管理員帳號、密碼與預期訂單；未進行登入 |
| `git check-ignore .env .env.local` | 兩檔皆被忽略 |
| `git diff --check` | 通過 |

舊埠號掃描指令：

```sh
grep -REn '(4173|8000|8035|8015|8024|1423|8014|5178)' scripts server/src backend postman .github --exclude='*.webp'
```

最終結果無輸出（grep 結束碼 1，代表無命中）；範圍含測試、設定與 Postman 隱藏 metadata。歷史任務文件保留原始驗證埠號，不改寫過往證據。新預設數字僅於 application.properties 與 .env.example，文件可描述預設值。

## 限制與交接

依使用者要求保留沙箱限制，由派工者於沙箱外使用預設與自訂 APP_PORT 實際啟動、健康檢查及執行購物／後台瀏覽器測試；需先建置 JAR、備妥專用 PostgreSQL、Chromium 及自行建立的帳號。直接 Gradle／java 入口不自動載入 .env，須自行匯出環境變數；標準 npm 啟動會自動讀取。

Portal workspace-management 位於允許寫入範圍外，未同步全域進度，交接請依本紀錄更新 MINI-S007 索引及限制。未推送、未合併、未開 PR、未發布；人工驗收未執行。

提交嘗試：`git add …` 及 `git commit -m 'feat(MINI-S007): 本機埠號改由環境檔設定'` 均被沙箱拒絕建立共用 worktree Git metadata 的 index.lock（Operation not permitted）。未建立新 commit，修改與新檔保留在指定分支工作目錄；依使用者要求不繞過限制。由派工者在沙箱外檢查差異後以相同標題提交，不加 Co-Authored-By。
