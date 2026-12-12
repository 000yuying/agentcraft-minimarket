# MINI-S011 README 新手友善版

日期：2026-12-11。分支：docs/MINI-S011-readme（已合併尚未進 develop 的 MINI-S009 Docker 與 MINI-S010 示範店長 seed）。範圍：僅文件，未修改程式、設定或測試，未新增套件。

## 交付

- 根 README 改為「使用說明（新手友善版）」：開頭用途與「它可以幫你」、重要原則、為什麼做這個、保留原「畫面」截圖，接著依序為第一次啟動、常見情境、目前狀態與限制、技術組成與設計重點、驗證與測試、開發紀錄連結。
- 涵蓋 MINI-S009（容器設定已本機實測、未正式部署）與 MINI-S010（`--seed-demo`，密碼只由 `MINI_DEMO_PASSWORD` 提供，示範帳號只寫「角色@test.com」格式）。
- 如實寫明 Android App 尚未開始、目前沒有 Android 專案。
- 改寫前 README（MINI-S008 版）全文附於 docs/development-log.md 末段，標題降兩級，其餘文字未變更。

## 查證來源

- 成功訊息：`MiniMarket 預覽：http://127.0.0.1:<APP_PORT>/`（scripts/dev-store.mjs）、`已載入 6 分類、24 商品與 40 筆示範訂單；既有商店帳號保留。`（scripts/seed-demo.mjs）、`帳號建立成功`與`示範店長帳號 … 已建立或更新`（AccountCommand.kt）、`BUILD SUCCESSFUL`（本輪實際執行 Gradle 輸出）。
- 埠號 8140 依 application.properties 的 `server.port=${APP_PORT:8140}` 與 scripts/local-env.mjs；路由依 OrderController.kt、AdminController.kt、StoreSecurity.kt。
- 低庫存門檻 5、購物車上限 100 種、狀態依序推進、店員唯讀、登入失敗 5 次暫停、資料庫白名單、錯誤訊息，依 store.js、OrderService.kt、AdminController.kt、LoginThrottle.kt、create-account.mjs、dev-store.mjs。

## 驗證

- `node scripts/check-standard.mjs`：通過（0.2.1 引用一致）。
- `node workspace-packages/engineering-standard/scripts/check.mjs`：通過。
- `npm ci` 後 `npm run test:config`：3 項通過。
- `node --test scripts/test-demo-account.mjs`：3 項通過。
- `./server/gradlew -p server test -PunitOnly bootJar --no-daemon`（Java 21，連網取得依賴）：BUILD SUCCESSFUL。
- README 相對連結與 README 中提到的檔案路徑存在性檢查：通過。
- `git diff --check`：通過。
- 未執行：完整含 Testcontainers 的 Gradle 測試、`npm run test:orders`、瀏覽器與 Postman 測試、Docker 容器驗證；未啟動網站服務，未使用 8140。

## 交接

未 commit、未推送、未合併。待本人審查文件。建議 commit：`docs(MINI-S011): README 改為新手友善版使用說明`。Portal 全域進度在可寫範圍外，交由派工者同步。
