# 開發操作紀錄

以下保留 MINI-S008 改寫前的根目錄 README 原文。內容含歷史狀態，請勿視為目前版本的驗收結果；原文相對路徑以 Repo 根目錄為基準。

# MiniMarket

以 Kotlin／Spring Boot 後端與 Jetpack Compose Android App 為正式方向的購物平台，採 AI Agent 協作及人工驗收。

server/ 為新建的 Spring Boot 官方骨架，操作見 server/README.md。backend/ 保留已驗證的 Ktor 技術試作；spikes 保留購物規則測試，Git 歷史不改寫。Android 尚待實作；目前可使用瀏覽器訪客購物頁操作商品、購物車與訂單。

正式後端選型任務 MINI-S003，選型變更與實測限制見 docs/adr/spring-boot.md；原 MINI-S002 成果維持歷史。開發先讀 AGENTS.md 與共用規範快照，不把骨架視為成熟架構或產品完成。

MINI-S004 已接上 Spring Boot／PostgreSQL 商品、權威報價、訪客訂單保存及原子扣庫存。操作見 [後端與預覽說明](server/README.md)。本輪真實交易、HTTP、重送及併發測試與桌面／手機購物流程通過；Android、付款、配送及人工驗收未完成，不列為完整 MVP。

## 本機埠號（MINI-S007／STD-S008）

使用 Node.js 22.12 以上，先 `cp .env.example .env` → 修改 `APP_PORT` → `npm run dev:store`（JAR 建置與資料庫前置見下文）。沒有 `.env` 時預設 8140；外部環境變數優先於 `.env`。實際環境檔已被 Git 忽略，請勿提交。MiniMarket 為單一入口，沒有 API_PORT。

Spring Boot 以 `server.port=${APP_PORT:8140}` 宣告唯一程式預設值；Node 啟動及測試讀取同一設定，啟動時只監聽 127.0.0.1。`.env` 由 Node 原生讀取，不執行 Shell；直接使用 Gradle／java 啟動時須自行匯出 APP_PORT，Spring Boot 不會自動讀取根目錄 `.env`。

`MINI_PREVIEW_PORT` 已淘汰，Node 入口暫時相容並提示；APP_PORT 優先，合法範圍 1024～65535。瀏覽器測試的 MINI_BASE_URL 可明確覆寫，否則由 APP_PORT 推算。Postman 用 `npm run test:postman -- guest-checkout` 或 `npm run test:postman -- local-login` 傳入推算的 base_url；集合不再保存固定網址，直接使用 Postman 時需明確提供 base_url。OpenAPI 使用相對伺服器網址 `/`。未放寬 CORS 或 CSRF。

設定測試：`npm run test:config`。沙箱外請分別在預設值及 `APP_PORT=19231 npm run dev:store` 啟動後，以相同環境執行購物與後台瀏覽器驗證。

## 本機人工驗收（MINI-S006）

需要既有 Java 21、Gradle 快取、Node.js、psql 與本機 PostgreSQL。先用自己的環境變數設定 `JAVA_HOME`（Java 21）及 `MINI_DATABASE_URL`（本機專用 `agentcraft_mini_s004_preview` 或 `agentcraft_mini_s006_preview` PostgreSQL URL）；不要提交或貼出連線帳密。無預設登入帳號。

一行建置並啟動（從 Repo 根目錄）：`./server/gradlew -p server --offline bootJar --no-daemon && npm run dev:store`。啟動時執行 Migration，商品為空才自動載入 6 分類、24 商品與 40 筆訂單。`APP_PORT` 預設 8140；可用 `npm run seed:demo` 重建展示商品／訂單（清除既有訂單、保留帳號，僅限指定的本機預覽資料庫）。非空資料不會自動覆寫。

在同樣已設定環境的另一個終端執行 `./scripts/create-account.sh`，依序輸入自訂帳號、`MANAGER`（店長）或 `STAFF`（店員）、密碼及確認。密碼不回顯，至少 12 字元且 UTF-8 不超過 72 位元組；帳號限 1～160 個英數字或 `@._+-`，區分大小寫；重複帳號會失敗。

自動化可用 `./scripts/create-account.sh --username "$MINI_ACCOUNT_NAME" --role STAFF --password-stdin`，從標準輸入提供一行密碼；此模式不詢問確認。`--password-stdin` 可放在參數任何位置，`--username`／`--role` 也接受 `--role=STAFF` 寫法；缺值（例如 `--role --password-stdin`）會直接失敗，不會把旗標誤當成值。請由秘密管理工具或未回顯的終端輸入傳入，勿把密碼放在命令列參數、Shell 歷史或版本化檔案中。CLI 不啟動 HTTP、不輸出密碼或雜湊，成功結束碼為 0，失敗非 0。

1. 未登入開啟 <http://127.0.0.1:8140/admin>，應導向登入；使用剛建立的店長帳號登入，看到全部訂單摘要與商品庫存。
2. 設定某項商品的新庫存，重新整理確認保存；另開訪客購物頁 <http://127.0.0.1:8140/>，確認查商品、報價及下單仍可操作。
3. 登出後重新開啟 `/admin` 應再要求登入；另建 STAFF 帳號，確認可看訂單及庫存、沒有調整操作。自動化整合測試另驗證偽造店員操作會回 403。
4. 使用錯誤密碼與不存在帳號，應都顯示相同通用訊息；同 IP 五次失敗後，正確帳密也暫停，等待十五分鐘再試。限流會影響本機同一來源的所有帳號。
5. Ctrl+C 停止預覽；資料庫帳號、商品及訂單保留，Session 與限流隨程序結束失效。這是本機驗收，未發布。

驗證指令：`./server/gradlew -p server --offline test build --no-daemon`（完整含 Docker Testcontainers）；不含整合測試為 `./server/gradlew -p server --offline test -PunitOnly build --no-daemon`。本機真實 PostgreSQL 路徑：將 `MINI_DATABASE_URL` 設為專用 `agentcraft_mini_s004_test` 後執行 `npm run test:orders`，會重設合成商品／訂單並建立測試帳號；預覽啟動後 `npm run test:browser` 驗證既有購物頁。執行結果與待確認項目見 [MINI-S005 紀錄](docs/ai/MINI-S005.md)，不要將指令存在視為測試通過。

OpenAPI 3.1 規格位於 `postman/specs/minimarket.json`，`OpenApiContractTests` 在不連資料庫的 MVC 切片中雙向核對 JSON API 路由，納入 `-PunitOnly`。


MINI-S006 提供商品實拍照片（24 張 Unsplash 照片，授權見 [docs/photo-credits.md](docs/photo-credits.md)）、分類搜尋、持久購物車與自動報價、手機購物車抽屜、訂單查詢，以及總覽／訂單／商品庫存後台。店長可依序推進訂單狀態，店員唯讀。新版操作與沙箱外驗證請讀 [server/README.md](server/README.md) 及 [MINI-S006 紀錄](docs/ai/MINI-S006.md)；2026-12-08 已在本機實跑：完整 Gradle test build、`npm run test:orders`（39 項）、預覽 seed、`npm run test:browser` 與後台瀏覽器測試全部通過；axe 未執行，人工驗收待本人確認。前述 MINI-S004／MINI-S005 成功紀錄屬舊版本，不能視為新版測試通過。


# MINI-S011 改寫前的 README 原文（MINI-S008 版）

以下為 MINI-S011 改寫前的根目錄 README 全文，標題各降兩級，其餘文字未變更；相對路徑同樣以 Repo 根目錄為基準。

### MiniMarket

給小型商店使用的購物網站，讓顧客瀏覽商品、免註冊下單，店家則透過後台處理訂單與庫存。

#### 為什麼做這個

小型商店需要把商品、訂單和剩餘庫存放在同一個流程中管理。多人同時購買時，系統必須避免接下超過庫存的訂單；顧客重複按下送出，也不應產生多筆訂單。這個專案以訪客購物與店家後台練習這些交易問題，金額由伺服器依資料庫價格計算。

#### 主要功能

- 商品瀏覽：依分類或關鍵字找商品，查看價格與庫存。
- 購物車：調整商品數量、自動取得報價，重新整理後保留購物車。
- 訪客下單：免註冊建立訂單，並依訂單識別碼查詢明細與處理狀態。
- 庫存提示：標示低庫存與售完商品，售完時停用加入購物車按鈕。
- 訂單管理：後台檢視訂單，店長可依序推進新訂單、備貨中與已完成狀態。
- 店家總覽：查看今日訂單、營收、待處理訂單與低庫存摘要。
- 角色權限：店長可調整庫存與訂單狀態，店員僅能檢視。

#### 技術棧

- 語言：Kotlin、JavaScript、SQL。
- 後端框架：Spring Boot、Spring MVC、Spring Security、Spring JDBC。
- 資料庫：PostgreSQL；Flyway 管理資料庫結構版本。
- 前端：HTML、CSS、原生 JavaScript，由 Spring Boot 提供網頁。
- 測試：JUnit、Spring Boot Test、Testcontainers、Playwright、Node.js test runner、Postman。
- CI：GitHub Actions，執行 Spring Boot 測試與 JAR 建置、共用工程規範一致性檢查。

正式後端位於 `server/`；`backend/` 保留早期 Ktor 技術試作。

#### 技術亮點

- **伺服器端重新計價**：下單只接受商品識別碼與數量，後端依資料庫單價計算金額，避免採信前端傳入價格。（`server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt`、`server/src/main/kotlin/tw/agentcraft/minimarket/cart/domain/CartQuote.kt`）
- **PostgreSQL 列鎖定與交易**：依商品識別碼排序後以 `SELECT … FOR UPDATE` 鎖定庫存，訂單、明細與扣庫存在同一交易內完成，避免併發超賣與部分寫入。（`server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt`）
- **Idempotency-Key 與交易鎖**：相同識別碼的請求先取得 advisory lock；相同購物車重送回傳原訂單，不同內容重用識別碼則拒絕，避免重複下單。（`server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt`）
- **Spring Security 角色授權**：後端限制店長才能修改庫存與訂單狀態，並保留後台表單的 CSRF 防護，避免只靠介面隱藏按鈕控管操作。（`server/src/main/kotlin/tw/agentcraft/minimarket/orders/StoreSecurity.kt`）
- **Flyway Migration**：以版本化 SQL 演進商品、訂單、帳號與狀態欄位，讓資料庫結構變更可追蹤。（`server/src/main/resources/db/migration/`）
- **OpenAPI 路由契約測試**：在不連資料庫的 MVC 測試中雙向核對 JSON API 路由，協助發現規格與實作路由不一致。（`server/src/test/kotlin/tw/agentcraft/minimarket/OpenApiContractTests.kt`、`postman/specs/minimarket.json`）

#### 畫面

![訪客購物頁](docs/images/store.png)
![店長訂單後台](docs/images/admin-orders.png)

#### 本機啟動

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

#### 測試

```sh
### 本機埠號與環境檔設定
npm run test:config

### 不含資料庫整合測試的測試與建置
./server/gradlew -p server --offline test -PunitOnly build --no-daemon

### 完整測試與建置，需要 Docker 執行 Testcontainers
./server/gradlew -p server --offline test build --no-daemon

### 文件／工程規範一致性
node scripts/check-standard.mjs
node workspace-packages/engineering-standard/scripts/check.mjs
```

- 真實 PostgreSQL 整合測試：將 `MINI_DATABASE_URL` 指向專用 `agentcraft_mini_s004_test` 後執行 `npm run test:orders`；會重設測試商品與訂單並建立測試帳號。
- 購物頁測試：備妥 Playwright Chromium、啟動預覽且至少有一項庫存達 4 件的商品後，執行 `npm run test:browser`。測試會建立訂單並扣庫存。
- 後台測試：由秘密環境提供 `MINI_ADMIN_USER`、`MINI_ADMIN_PASSWORD` 與 `MINI_EXPECT_ORDER`，執行 `node scripts/test-admin-browser.mjs`。
- Postman：預覽啟動後執行 `npm run test:postman -- guest-checkout --env-var product_id=60001`，需已安裝 Postman CLI 並有對應展示商品。

瀏覽器與 Postman 包裝指令會依 `APP_PORT` 推算網址。完整前置條件與歷史結果見[後端說明](server/README.md)及[任務紀錄](docs/ai/)。

#### 專案狀態與限制

- 已完成 Spring Boot 後端與網頁購物頁／店長後台；目前供本機展示，尚未正式部署。
- Jetpack Compose Android App 為規劃方向，尚未建立專案。
- 尚未串接付款與配送，不是可直接營運的完整電商服務。
- 訪客以訂單 UUID 查詢，沒有會員訂單歸戶；取得該識別碼即可查閱訂單，須自行保管。
- 購物車報價不保留價格或庫存，下單時會重新驗證。
- 本機登入限流與 Session 隨程序結束失效，未驗證多節點部署及正式環境負載。
- 無障礙 axe 檢查仍待完成，購物頁與後台介面已由本人人工驗收；歷史測試結果不代表每次修改後皆已通過。

#### 開發方式

本專案以 AI Agent 協作開發，每次變更經本人審查程式碼與測試結果後才合併；詳細任務紀錄見 [docs/ai/](docs/ai/)，原 README 操作與驗收細節保留於[開發操作紀錄](docs/development-log.md)。
