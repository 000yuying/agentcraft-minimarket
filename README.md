# MiniMarket

給小型商店使用的購物網站，讓顧客瀏覽商品、免註冊下單，店家則透過後台處理訂單與庫存。

## 為什麼做這個

小型商店需要把商品、訂單和剩餘庫存放在同一個流程中管理。多人同時購買時，系統必須避免接下超過庫存的訂單；顧客重複按下送出，也不應產生多筆訂單。這個專案以訪客購物與店家後台練習這些交易問題，金額由伺服器依資料庫價格計算。

## 主要功能

- 商品瀏覽：依分類或關鍵字找商品，查看價格與庫存。
- 購物車：調整商品數量、自動取得報價，重新整理後保留購物車。
- 訪客下單：免註冊建立訂單，並依訂單識別碼查詢明細與處理狀態。
- 庫存提示：標示低庫存與售完商品，售完時停用加入購物車按鈕。
- 訂單管理：後台檢視訂單，店長可依序推進新訂單、備貨中與已完成狀態。
- 店家總覽：查看今日訂單、營收、待處理訂單與低庫存摘要。
- 角色權限：店長可調整庫存與訂單狀態，店員僅能檢視。

## 技術棧

- 語言：Kotlin、JavaScript、SQL。
- 後端框架：Spring Boot、Spring MVC、Spring Security、Spring JDBC。
- 資料庫：PostgreSQL；Flyway 管理資料庫結構版本。
- 前端：HTML、CSS、原生 JavaScript，由 Spring Boot 提供網頁。
- 測試：JUnit、Spring Boot Test、Testcontainers、Playwright、Node.js test runner、Postman。
- CI：GitHub Actions，執行 Spring Boot 測試與 JAR 建置、共用工程規範一致性檢查。

正式後端位於 `server/`；`backend/` 保留早期 Ktor 技術試作。

## 技術亮點

- **伺服器端重新計價**：下單只接受商品識別碼與數量，後端依資料庫單價計算金額，避免採信前端傳入價格。（`server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt`、`server/src/main/kotlin/tw/agentcraft/minimarket/cart/domain/CartQuote.kt`）
- **PostgreSQL 列鎖定與交易**：依商品識別碼排序後以 `SELECT … FOR UPDATE` 鎖定庫存，訂單、明細與扣庫存在同一交易內完成，避免併發超賣與部分寫入。（`server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt`）
- **Idempotency-Key 與交易鎖**：相同識別碼的請求先取得 advisory lock；相同購物車重送回傳原訂單，不同內容重用識別碼則拒絕，避免重複下單。（`server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt`）
- **Spring Security 角色授權**：後端限制店長才能修改庫存與訂單狀態，並保留後台表單的 CSRF 防護，避免只靠介面隱藏按鈕控管操作。（`server/src/main/kotlin/tw/agentcraft/minimarket/orders/StoreSecurity.kt`）
- **Flyway Migration**：以版本化 SQL 演進商品、訂單、帳號與狀態欄位，讓資料庫結構變更可追蹤。（`server/src/main/resources/db/migration/`）
- **OpenAPI 路由契約測試**：在不連資料庫的 MVC 測試中雙向核對 JSON API 路由，協助發現規格與實作路由不一致。（`server/src/test/kotlin/tw/agentcraft/minimarket/OpenApiContractTests.kt`、`postman/specs/minimarket.json`）

## 畫面

![訪客購物頁](docs/images/store.png)
![店長訂單後台](docs/images/admin-orders.png)

## 本機啟動

容器正式設定與本機驗證請見 [Docker 部署說明](docs/deployment/docker.md)。

需要 Java 21、Node.js 22.12 以上、PostgreSQL 與 `psql`。以下從 Repo 根目錄執行：

1. 複製環境檔並安裝前端測試與工具依賴：

   ```sh
   cp .env.example .env
   npm ci
   ```

2. 自行設定 Java 21 的 `JAVA_HOME` 與 `MINI_DATABASE_URL` 環境變數。預覽只接受本機 PostgreSQL，資料庫名稱須為 `agentcraft_mini_s004_preview` 或 `agentcraft_mini_s006_preview`。連線憑證由自己的秘密環境提供。
3. 建置並啟動。已有 Gradle 依賴快取可用以下離線指令；首次建置需移除 `--offline`，讓 Gradle 下載依賴。

   ```sh
   ./server/gradlew -p server --offline bootJar --no-daemon
   npm run dev:store
   ```

4. 開啟購物頁 <http://127.0.0.1:8140/>。後台為 <http://127.0.0.1:8140/admin>；另開相同環境的終端執行 `./scripts/create-account.sh`，自行建立店長（`MANAGER`）或店員（`STAFF`）帳號，沒有預設帳號密碼。

示範店長：先由秘密環境提供 `MINI_DEMO_PASSWORD`，再執行 `./scripts/create-account.sh --seed-demo` 建立 `manager@test.com`；重跑會更新為店長與該密碼，僅允許上述本機專用預覽資料庫或 `agentcraft_mini_s004_test`，正式環境拒絕。密碼沿用至少 12 字元、UTF-8 不超過 72 位元組的限制。

預設埠為 `8140`，可在 `.env` 修改 `APP_PORT`（1024～65535），外部環境變數優先。購物頁與 API 使用同一入口，啟動腳本只監聽 `127.0.0.1`。直接用 Gradle／Java 啟動不會自動讀取根目錄 `.env`。

啟動時套用 Migration，商品為空才載入 6 分類、24 商品與 40 筆展示訂單。`npm run seed:demo` 會清除並重建展示商品與訂單，保留帳號。停止服務使用 Ctrl+C。詳細建帳、安全限制與操作見[後端說明](server/README.md)及[開發操作紀錄](docs/development-log.md)。

## 測試

```sh
# 本機埠號與環境檔設定
npm run test:config

# 不含資料庫整合測試的測試與建置
./server/gradlew -p server --offline test -PunitOnly build --no-daemon

# 完整測試與建置，需要 Docker 執行 Testcontainers
./server/gradlew -p server --offline test build --no-daemon

# 文件／工程規範一致性
node scripts/check-standard.mjs
node workspace-packages/engineering-standard/scripts/check.mjs
```

- 真實 PostgreSQL 整合測試：將 `MINI_DATABASE_URL` 指向專用 `agentcraft_mini_s004_test` 後執行 `npm run test:orders`；會重設測試商品與訂單並建立測試帳號。
- 購物頁測試：備妥 Playwright Chromium、啟動預覽且至少有一項庫存達 4 件的商品後，執行 `npm run test:browser`。測試會建立訂單並扣庫存。
- 後台測試：由秘密環境提供 `MINI_ADMIN_USER`、`MINI_ADMIN_PASSWORD` 與 `MINI_EXPECT_ORDER`，執行 `node scripts/test-admin-browser.mjs`。
- Postman：預覽啟動後執行 `npm run test:postman -- guest-checkout --env-var product_id=60001`，需已安裝 Postman CLI 並有對應展示商品。

瀏覽器與 Postman 包裝指令會依 `APP_PORT` 推算網址。完整前置條件與歷史結果見[後端說明](server/README.md)及[任務紀錄](docs/ai/)。

## 專案狀態與限制

- 已完成 Spring Boot 後端與網頁購物頁／店長後台；目前供本機展示，尚未正式部署。
- Jetpack Compose Android App 為規劃方向，尚未建立專案。
- 尚未串接付款與配送，不是可直接營運的完整電商服務。
- 訪客以訂單 UUID 查詢，沒有會員訂單歸戶；取得該識別碼即可查閱訂單，須自行保管。
- 購物車報價不保留價格或庫存，下單時會重新驗證。
- 本機登入限流與 Session 隨程序結束失效，未驗證多節點部署及正式環境負載。
- 無障礙 axe 檢查仍待完成，購物頁與後台介面已由本人人工驗收；歷史測試結果不代表每次修改後皆已通過。

## 開發方式

本專案以 AI Agent 協作開發，每次變更經本人審查程式碼與測試結果後才合併；詳細任務紀錄見 [docs/ai/](docs/ai/)，原 README 操作與驗收細節保留於[開發操作紀錄](docs/development-log.md)。
