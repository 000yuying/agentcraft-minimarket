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
