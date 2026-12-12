# MiniMarket 使用說明

MiniMarket 是一個給小型商店使用的購物網站，目前在「自己電腦本機」執行與示範。
顧客不用註冊就能逛商品、下訂單；店長與店員則在後台查看訂單與庫存。

它可以幫你：

- 讓顧客依分類或關鍵字找商品，看到價格與剩餘庫存。
- 讓顧客把商品放進購物車，免註冊下單，並用「訂單識別碼」查詢訂單進度。
- 由伺服器依資料庫價格計算金額，顧客無法自己改價格。
- 多人同時搶購時，不會賣出超過庫存的數量；重複按下送出也不會產生兩筆訂單。
- 讓店長在後台推進訂單狀態、修改庫存；店員只能查看。

> **重要原則：** MiniMarket 目前是作品與練習專案，**還沒有正式上線**，也**不會**收款或安排配送。
> 金額與庫存一律以伺服器計算為準，前端畫面送來的價格不會被採用。
> 沒有預設帳號密碼；帳號由你自己建立，示範帳號的密碼也必須由你的環境變數提供。

---

## 為什麼做這個

想像一家小雜貨店把最後 3 包咖啡豆放上網站，同一時間有好幾位顧客按下購買。
如果系統沒有處理好，就可能接下超過庫存的訂單；顧客因網路卡頓重按送出，也可能重複下單。
MiniMarket 用「訪客購物＋店家後台」練習這些交易問題，並讓金額全部由伺服器依資料庫價格計算。

## 畫面

![訪客購物頁](docs/images/store.png)
![店長訂單後台](docs/images/admin-orders.png)

---

## 一、第一次啟動要怎麼設定？

開始前，請先確認電腦已經裝好：

| 工具 | 用途 |
| --- | --- |
| Java 21 | 建置與執行後端（網站背後處理訂單、庫存與登入的程式） |
| Node.js 22.12 以上與 npm | 執行啟動、建帳號與測試用的小工具 |
| PostgreSQL 與 `psql` | 存放商品、訂單、帳號的資料庫，以及它的指令列工具 |
| Docker（選用） | 只有要跑完整資料庫測試，或試正式環境容器時才需要 |

以下指令都在 MiniMarket 資料夾（Repo 根目錄，也就是專案程式資料夾的最上層）執行。

### 1. 建立設定檔並安裝工具套件

```sh
cp .env.example .env
npm ci
```

看到 `added ... packages` 而且沒有出現 `npm ERR!`，就代表安裝成功。

### 2. 設定 Java 與資料庫連線（放在你自己的環境，不寫進檔案）

在終端機設定兩個環境變數（只在這個視窗有效的設定）：

- `JAVA_HOME`：指向 Java 21 的安裝位置。
- `MINI_DATABASE_URL`：本機 PostgreSQL 的連線網址，格式為 `postgresql://<帳號>:<密碼>@127.0.0.1:5432/<資料庫名稱>`。

為了避免誤動到其他資料，本機預覽**只接受**主機為 `127.0.0.1` 或 `localhost`、且資料庫名稱是 `agentcraft_mini_s004_preview` 或 `agentcraft_mini_s006_preview` 的連線。
資料庫不存在時，啟動腳本會自動建立。
**千萬不要把資料庫密碼交給 AI Agent（會自己寫程式的 AI 助手），也不要把 `.env` 推上 Git。**

### 3. 建置後端

```sh
./server/gradlew -p server bootJar --no-daemon
```

第一次需要連網下載套件，會比較久。看到 `BUILD SUCCESSFUL` 就代表成功。
之後如果套件都已下載過，可以加上 `--offline` 改成不連網建置。

### 4. 啟動網站

```sh
npm run dev:store
```

啟動時會自動套用 Migration（用程式建立或調整資料庫結構）。
如果商品是空的，會先看到 `已載入 6 分類、24 商品與 40 筆示範訂單；既有商店帳號保留。`
最後看到 `MiniMarket 預覽：http://127.0.0.1:8140/` 就代表成功，打開這個網址會看到購物頁。
要停止時，在終端機按 `Ctrl+C`。

### 5. 建立後台帳號

網站啟動後，另開一個終端機，設定相同的 `JAVA_HOME` 與 `MINI_DATABASE_URL`，再執行：

```sh
./scripts/create-account.sh
```

依提示輸入帳號、角色（`MANAGER` 店長或 `STAFF` 店員），以及兩次密碼（至少 12 個字元、UTF-8 不超過 72 bytes）。
看到 `帳號建立成功` 就代表完成。接著到 <http://127.0.0.1:8140/login> 登入後台。

**想快速建立示範店長帳號：** 先在自己的環境設定 `MINI_DEMO_PASSWORD`（示範密碼，不寫進檔案），再執行：

```sh
./scripts/create-account.sh --seed-demo
```

它會建立一個「角色@test.com」格式的店長帳號，密碼就是 `MINI_DEMO_PASSWORD`。
看到 `示範店長帳號 … 已建立或更新` 就代表成功。重跑一次會把這個帳號恢復成店長，並更新成目前的密碼。

**會被擋下的情況：**

- 沒有設定 `MINI_DEMO_PASSWORD`：顯示「請先設定 MINI_DEMO_PASSWORD 環境變數」。
- 在正式環境（production）執行：顯示「正式環境禁止建立示範帳號」。
- 資料庫不是本機專用的預覽或測試資料庫：顯示「僅允許 MiniMarket 本機專用預覽或測試資料庫」。

### 本機設定（埠號與環境變數）

- **埠號**是網址冒號後面的數字。預設是 `8140`，購物頁、後台與 API 都用同一個網址。
- 要換埠號，改 `.env` 的 `APP_PORT`（1024～65535）。終端機裡設定的同名環境變數會優先。
- 啟動腳本只讓自己的電腦連線（只監聽 `127.0.0.1`）。
- 直接用 Gradle 或 Java 啟動時，**不會**讀取根目錄的 `.env`，請改用 `npm run dev:store`。
- 想把商品與訂單重設成示範資料：執行 `npm run seed:demo`。它會清掉現有商品與訂單再重建，但保留帳號。

---

## 二、日常怎麼操作？（常見情境）

### 1. 顧客瀏覽與挑選商品

打開購物頁，可以依分類切換，或輸入關鍵字搜尋。每個商品都顯示價格與庫存。

- 庫存剩 5 件以下會標示「剩 N 件」。
- 賣完會標示「已售完」，「加入購物車」按鈕也會停用。
- 搜尋不到時，會提示換個關鍵字或改選「全部」分類。

### 2. 顧客使用購物車

按「加入購物車」後，可以增減數量或移除商品。
每次調整，系統都會向伺服器重新報價，畫面顯示「價格已依伺服器更新」。
購物車存在瀏覽器裡，重新整理後還會在。

**注意：** 報價不會幫你保留價格或庫存，真正送出訂單時會再檢查一次。數量也不能超過目前庫存。

### 3. 顧客免註冊下單

按下建立訂單後，系統會：

1. 只收「商品編號＋數量」，由伺服器依資料庫價格算出總額。
2. 鎖住相關商品的庫存，在同一次資料庫交易中建立訂單並扣庫存，全部成功或全部取消。
3. 成功後顯示「訂單識別碼」（一串很長的編號）與「複製」按鈕。

**請自己保管訂單識別碼。** 沒有會員帳號，任何拿到識別碼的人都能查到這筆訂單。

**會被擋下的情況：**

- 庫存不夠：顯示「商品庫存不足，請重新報價」，購物車會保留，可調整後重試。
- 一次超過 100 種商品，或數量不是正整數。
- 同一張訂單的重送識別被拿來送「不同內容」的購物車：會被拒絕。內容相同的重送，則回傳原本那筆訂單，不會重複建立。

### 4. 顧客查詢訂單

在購物頁貼上訂單識別碼，可以看到品項、總額、建立時間與處理狀態（新訂單、備貨中、已完成）。
識別碼格式不對或查不到時，會提示你確認識別碼。

### 5. 店長、店員使用後台

登入 <http://127.0.0.1:8140/login> 後進入後台。

- **訂單頁：** 看到新訂單、備貨中、已完成的數量與金額、需要補貨的商品、近 14 天的長條圖，以及可依狀態切換、每頁 10 筆的訂單列表。
- **商品庫存頁：** 看到每個商品的單價、庫存與狀態（充足、剩 N、售完）。
- **店長**可以把訂單依序推進：新訂單 → 備貨中 → 已完成，也能直接修改庫存數量。
- **店員**的畫面標示「店員（唯讀）」，只能查看。

**會被擋下的情況：**

- 店員送出修改庫存或推進訂單的請求：伺服器拒絕，不只是把按鈕藏起來。
- 想跳過步驟（例如新訂單直接變已完成）或往回改：伺服器拒絕。
- 庫存填負數：拒絕。
- 密碼連續輸錯 5 次：同一來源會暫停登入一段時間，畫面顯示「登入失敗，請檢查帳密或稍後再試」。

---

## 三、目前狀態與限制

- 購物頁與店長後台已完成，並由本人親自操作驗收；目前只在本機示範，尚未正式上線。
- **Android App 還沒開始開發。** 規劃使用 Jetpack Compose（Android 官方的畫面開發工具），目前沒有任何 Android 專案。
- 沒有付款與配送，不是可以直接營運的電商網站。
- 沒有會員，訂單只靠識別碼查詢。
- 登入次數限制與登入狀態只存在程式記憶體中，重新啟動就會清空；尚未驗證多台伺服器同時運作與正式流量。
- 正式上線用的容器（Docker，把程式和執行環境打包在一起的工具）設定已完成，並在本機實測；還沒有真正部署，也還沒透過正式 HTTPS 網址完整驗證。做法見[Docker 部署說明](docs/deployment/docker.md)。
- 無障礙自動檢查（axe）還沒完成；過去的測試結果不代表每次修改後都重新通過。
- 商品照片的來源與授權見[商品照片授權紀錄](docs/photo-credits.md)；進度見[專案進度](docs/progress.md)。

---

## 四、給開發者：技術組成與設計重點

正式後端在 `server/`；`backend/` 是早期 Ktor 技術試作，只保留作紀錄。

### 技術組成

| 用途 | 使用技術 |
| --- | --- |
| 後端 | Kotlin、Spring Boot（Spring MVC、Spring Security、Spring JDBC） |
| 資料庫 | PostgreSQL；Flyway 管理資料庫結構版本 |
| 購物頁與後台 | HTML、CSS、原生 JavaScript，由 Spring Boot 直接提供，不需要前端建置 |
| 正式環境容器 | Docker 多階段建置、Java 21 執行映像、本機驗證用 PostgreSQL 18 |
| 測試 | JUnit、Spring Boot Test、Testcontainers（測試時自動開臨時資料庫容器）、Playwright（自動操作瀏覽器）、Node.js 內建測試工具、Postman |
| 自動檢查 | GitHub Actions：Spring Boot 測試與 JAR 建置、共用工程規範檢查 |

### 設計重點

| 要解決的問題 | 做法 | 相關檔案 |
| --- | --- | --- |
| 顧客不能自己改價格 | 下單只收商品編號與數量，金額由後端依資料庫單價計算 | [`OrderService.kt`](server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt)、[`CartQuote.kt`](server/src/main/kotlin/tw/agentcraft/minimarket/cart/domain/CartQuote.kt) |
| 多人同時購買不能超賣 | 依商品編號排序後用 `SELECT … FOR UPDATE` 鎖住庫存列；訂單、明細、扣庫存在同一個交易完成 | [`OrderService.kt`](server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt) |
| 重按送出不能重複下單 | 請求帶 `Idempotency-Key`（重送識別）；同一識別先取得資料庫鎖，相同內容回傳原訂單，不同內容拒絕 | [`OrderService.kt`](server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt)、[`store.js`](server/src/main/resources/static/store.js) |
| 權限不能只靠藏按鈕 | Spring Security 限制只有店長能改庫存與訂單狀態；後台表單帶 CSRF 權杖（防止別的網站冒用你的登入狀態） | [`StoreSecurity.kt`](server/src/main/kotlin/tw/agentcraft/minimarket/orders/StoreSecurity.kt) |
| 訂單狀態不能跳級或倒退 | 更新時同時比對目前狀態，只有符合前一步才會成功 | [`AdminController.kt`](server/src/main/kotlin/tw/agentcraft/minimarket/admin/AdminController.kt) |
| 資料庫結構變更要可追蹤 | 用 Flyway 版本化 SQL（V1～V5）演進商品、訂單、帳號與狀態欄位 | [`migration/`](server/src/main/resources/db/migration/) |
| API 文件和實際程式可能對不上 | 不連資料庫的測試會把 OpenAPI 規格（描述 API 的標準格式）和實際路由雙向比對 | [`OpenApiContractTests.kt`](server/src/test/kotlin/tw/agentcraft/minimarket/OpenApiContractTests.kt)、[`minimarket.json`](postman/specs/minimarket.json) |
| 示範帳號不能誤建到正式環境 | 建帳腳本與 Java 程式兩層檢查：拒絕正式環境、只允許本機專用資料庫；密碼只從環境變數讀取 | [`create-account.mjs`](scripts/create-account.mjs)、[`AccountCommand.kt`](server/src/main/kotlin/tw/agentcraft/minimarket/admin/AccountCommand.kt) |
| 正式環境不能洩漏錯誤細節 | production 設定隱藏錯誤訊息與堆疊、登入 Cookie 只走 HTTPS；容器以非管理者身分執行，只開放本機埠 | [`application-production.properties`](server/src/main/resources/application-production.properties)、`Dockerfile`、[`compose.yaml`](deploy/compose.yaml) |

---

## 五、驗證與測試

### 1. 一般開發檢查

| 指令 | 檢查什麼 |
| --- | --- |
| `npm run test:config` | 埠號與 `.env` 設定的讀取規則 |
| `node --test scripts/test-demo-account.mjs` | 示範店長建帳的安全檢查（缺密碼、正式環境、非法資料庫都會被拒絕） |
| `./server/gradlew -p server --offline test -PunitOnly build --no-daemon` | 不需要資料庫的後端測試與建置 |
| `./server/gradlew -p server --offline test build --no-daemon` | 完整後端測試與建置；需要 Docker，會自動開臨時資料庫 |
| `node scripts/check-standard.mjs` | 共用工程規範是否為正確版本 |
| `node workspace-packages/engineering-standard/scripts/check.mjs` | 共用工程規範的內容與格式 |

Gradle 指令加了 `--offline`，第一次執行前要先完成「一、第一次啟動」的建置，讓套件下載好。
最後兩項只檢查規範文件是否一致，不代表已通過所有架構或安全檢查。

### 2. 需要資料庫或瀏覽器的測試

| 指令 | 前置條件 | 會做什麼 |
| --- | --- | --- |
| `npm run test:orders` | `MINI_DATABASE_URL` 指向本機專用的 `agentcraft_mini_s004_test` | 用真實 PostgreSQL 測下單、庫存與帳號；會重設測試商品與訂單 |
| `npm run test:browser` | 網站已啟動、已裝好 Playwright Chromium、至少一項商品庫存有 4 件以上 | 用真實瀏覽器跑購物流程；**會真的建立訂單並扣庫存** |
| `node scripts/test-admin-browser.mjs` | 由環境變數提供 `MINI_ADMIN_USER`、`MINI_ADMIN_PASSWORD`、`MINI_EXPECT_ORDER` | 用真實瀏覽器檢查後台 |
| `npm run test:postman -- guest-checkout --env-var product_id=60001` | 網站已啟動、已安裝 Postman CLI、有對應的示範商品 | 用 Postman 集合測訪客下單 API |

瀏覽器與 Postman 測試會依 `APP_PORT` 自動推算網址。完整前置條件見[後端說明](server/README.md)。

### 3. 正式環境容器驗證

建置映像、啟動容器、檢查健康狀態與資料庫的步驟和前置條件，請看[Docker 部署說明](docs/deployment/docker.md)。
那裡的檢查只代表容器可以運作，不等於已經核准上線。

---

## 六、開發方式與詳細紀錄

本專案由 AI Agent 協作開發，每次修改都經過本人檢查程式與測試結果後才合併。

- 先前版本的 README 原文與操作驗收細節：[開發紀錄](docs/development-log.md)
- 每項任務的交接紀錄：[docs/ai/](docs/ai/)
- 後端框架選擇：[Spring Boot 決策紀錄](docs/adr/spring-boot.md)

## 公開示範模式

這個模式供訪客試用，會公開示範帳密。請使用獨立、可全部清除的資料庫，名稱須含以 `_` 或 `-` 分隔的 `demo`，例如 `minimarket_demo`。不存放真實資料，也不會實際收款或出貨。

設定 `MINIMARKET_DEMO_MODE=true` 與 `MINIMARKET_DEMO_PASSWORD`（至少 12 字元、UTF-8 不超過 72 bytes）。店長為 `manager@test.com`，可看訂單、推進狀態及調整庫存；店員為 `staff@test.com`，只能查看。登入頁可點選角色帶入帳密，密碼不直接顯示。`GET /api/demo` 提供帳號與合格的示範密碼，禁止快取；關閉模式時回 404。舊的 `MINI_DEMO_PASSWORD` 建帳流程仍保留原有正式環境防護，與此模式分開。

示範主機的設定檔放在 Infrastructure Repo 的 `deploy/server/minimarket/compose.yaml`（主機上為 `/opt/stacks/minimarket/compose.yaml`），僅有 app，連接既有外部網路 `db_net`、`web_net`，資料庫主機名稱為 `postgres`，不發布主機埠。Cloudflare Tunnel 的 cloudflared 容器應連上 `web_net`，轉送到 `http://app:8140`；PostgreSQL 由主機共用服務提供。`deploy/compose.yaml` 仍供本機開發驗證使用。

從 `deploy/.env.example` 複製設定到主機的受保護環境檔；不得提交密碼。主機 `.env` 的 `MINIMARKET_TAG` 是目前上線版本的 Git 短 SHA；之後的部署由 GitHub Actions 手動觸發（Run workflow 選 dev），主機的部署腳本會從 GHCR 拉映像、更新版本並等健康檢查，失敗就換回原版本。執行重置：

```sh
docker compose -f /opt/stacks/minimarket/compose.yaml run --rm --no-deps app --reset-demo
```

成功會列出商品、庫存、訂單與帳號筆數及耗時；失敗會以非零狀態結束。三個閘門是示範模式、實際連線資料庫名稱與密碼。重置會清除全部訂單、明細、商品及帳號，再建立與本機 `npm run seed:demo` 相同的示範商品（`server/src/main/resources/demo/catalog.json`）、40 筆範例訂單（不扣庫存）與兩個帳號，讓所有既有登入 Session 與 CSRF token 失效；沒有持久 token 或伺服器端購物車資料表。訪客瀏覽器內的購物車仍會在結帳時重新計價。資料庫交易鎖會讓重置與下單、已登入操作互斥；失敗時整筆回復。

主機須以 cron 或 systemd timer 每小時執行上述重置命令，並保存退出狀態與日誌。例如 cron 使用 `0 * * * *`，命令中的工作目錄、compose 路徑及 env 路徑應改為主機實際絕對路徑。首次開站前先重置一次。`MINIMARKET_DEMO_RESET_MINUTES=60` **只用於顯示**，不會自動建立排程；修改頻率須同步修改主機排程。重置容器有 768 MiB 上限，與 app 同時執行的主機記憶體需求須另行量測。

`TRUSTED_PROXIES` 僅填 cloudflared 到 app 的實際來源 IP 或 CIDR（逗號分隔）；未設定就忽略代理標頭，`*` 與非法值會阻止啟動。請固定 Tunnel 容器位址，避免信任整個共用網段。應用程式由右向左辨識可信代理鏈，再交給 Spring 處理；部署前務必確認 Cloudflare 清理／追加 `X-Forwarded-For` 的實際行為。登入沿用每 IP 5 次失敗後暫停 15 分鐘，暫停時回 429；訪客下單每 IP 每分鐘 10 次，其他需登入的寫入每 IP 每分鐘 60 次，超過回 429。限流存在單一 app 記憶體中，重啟會清除；增加 app 副本前須改成共用計數。

Release workflow 的手動 `target` 可選 `none`／`dev`／`prod`；`none` 只建置，選擇部署環境才會用 SSH 呼叫 `minimarket <短 SHA 標籤>`。主機部署入口、GitHub environment 核准、Secret 與 Tunnel／重置排程須由部署負責人備妥。FlowERP 參考路徑目前不存在，本輪的 `DEPLOY_HOST`、`DEPLOY_USER`、`DEPLOY_SSH_KEY`、`DEPLOY_PORT` 尚待與其實際命名核對，不能據此宣稱部署流程已驗收。詳見 [MINI-S014 交接](docs/ai/MINI-S014.md)。
