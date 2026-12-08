# MINI-S010：示範店長帳號 seed

日期：2026-12-09。分支：`feat/MINI-S010-demo-accounts`。尚未 commit、推送、合併或發布。

## 實作與決策

沿用 `scripts/create-account.mjs` → `AccountCommand` → `Accounts`，新增 `./scripts/create-account.sh --seed-demo`。密碼僅取自 `MINI_DEMO_PASSWORD` 環境變數，不接受命令列密碼或 stdin 混用，未設定或空白時拒絕。沿用既有密碼長度與 BCrypt 雜湊規則，不儲存明碼。

建立 `manager@test.com`／`MANAGER`；以 PostgreSQL `ON CONFLICT` 原子更新角色與密碼。選擇更新而非略過，讓重跑能恢復已修改角色或舊密碼的示範帳號。

維持既有本機主機與專用資料庫白名單。Node 包裝及直接啟動 AccountCommand 均有防護，Spring 初始化階段再次核對實際解析後的資料來源、APP_ENV 及啟用 profiles，於 Migration 前拒絕正式環境（production／prod）或非白名單資料庫。一般互動建帳行為保留。

## 驗證

- `node --test scripts/test-demo-account.mjs`：3 項通過（密碼缺漏、正式環境與 profiles 拒絕且不洩密、非法資料庫拒絕）。測試密碼於執行時隨機產生。
- `node --check scripts/create-account.mjs`、`git diff --check`：通過。
- `node scripts/check-standard.mjs` 與 `node workspace-packages/engineering-standard/scripts/check.mjs`：通過；不等同全部架構及靜態分析通過。
- 新增 `DemoAccountTests`：密碼缺漏、正式設定、資料庫白名單與參數互斥。
- 新增 `AdminIntegrationTests` 案例：建立後降為店員、重跑兩次，驗證恢復店長、更新密碼、舊密碼失效與僅一筆帳號。整合案例僅限專用測試資料庫，結束移除測試帳號。
- Gradle 離線 `test -PunitOnly bootJar` 因沙箱禁止鎖定 Socket 而未開始編譯；沙箱外執行申請遭拒絕（approval request failed）。Kotlin 測試、資料庫整合與 JAR 建置未驗證，不宣稱通過。待於允許環境重跑；完整整合使用既有 MINI_TEST_DATABASE_* 專用設定。

## 交接

README「本機啟動」已補用法，密碼由本人秘密環境提供，未設定或使用任何實際示範密碼。未操作執行中的資料庫，未建立實際示範帳號。

Portal `workspace-management` 位於本 worktree 可寫範圍外，未同步；請將 MINI-S010 索引同步為「實作完成，待編譯／整合驗證與人工審查」，證據指向本文件。未把任務標為人工驗收完成。

建議 commit：`feat(MINI-S010): 新增本機示範店長帳號 seed 與安全檢查`
