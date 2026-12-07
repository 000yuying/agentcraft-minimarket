# MINI-S004：Android 與正式後端契約準備

目的：建立可持續的跨專案工程流程；人工負責產品、技術及合併決策。

修改範圍：只修改本任務必要檔案，保留既有測試、框架、歷史；不部署或合併。
優先級：P1；角色：Architect。
前置任務：ERP-S003、MINI-S003。

驗收條件：實作及反向案例有可重跑證據；來源與 SHA 可追溯；文件與交接同步；人工核准另記錄。
測試案例：正常、非法輸入、失敗回復、授權及來源缺少；依產品風險補充併發／離線案例。

執行、Commit、PR 與人工核准尚未產生者保持空白，不把角色分工當成多位真人審查。

狀態與依賴的規劃來源為 Portal workspace-management/portfolio.json；工程事實以本 Repo Commit、測試與 PR 為準。

## 2026-12-06 購物車權威報價核心與交接

分支 feat/MINI-S004-cart-quote；獨立 worktree，保留原產品工作目錄。依本輪授權先實作不依賴 Docker、Android 或 ERP 整合的純業務功能；原 ERP-S003／MINI-S003 正式整合與人工驗收前置保留。

新增 server 的 cart/domain/CartQuote.kt 及 CartQuoteTests，沿用既有 catalog/domain 的 BigDecimal 價格規則，不改 Spring HTTP API、Migration、共用工程規範或 Android 選型。輸入只接受商品識別與數量；以後端目錄單價／庫存報價，產生快照，不扣庫存，不把報價當作已建立訂單。

實際測試：Java 21／既有 Gradle 快取執行 `./gradlew test -PunitOnly bootJar --no-daemon` 成功；XML 核對 CartQuoteTests 8 項與 PricingTests 3 項均零失敗、零略過。涵蓋十進位精度、庫存不變、空購物車、未知／零識別、重複目錄／品項、非法數量／價格／庫存、零元商品、剛好足額庫存、目錄變價與 100 品項上限。建置曾報既有 Gradle transforms 快取缺漏警告，工具重新產生後 BUILD SUCCESSFUL；未清除使用者快取或修改權限。

未執行：本輪 Testcontainers／PostgreSQL／HTTP、商品目錄存取、正式訂單交易、真實併發、Android、E2E、效能及人工驗收。沒有新增網站網址或手機畫面，不能用 JVM 測試取代 Android 驗收。下一步依原 Roadmap 接續真實商品／訂單整合，價格及庫存再次由後端驗證。

## 2026-12-06 訪客購物核心流程交付

沿用 MINI-S004、feat/MINI-S004-cart-quote 獨立 worktree，接續先前純報價核心。新增商品目錄 HTTP、購物車報價、訪客訂單保存／查詢、交易內重新計價與扣庫存，以及桌面手機可操作購物頁。無登入帳號、金流、配送或個資；訂單 UUID 為訪客查詢憑證。API、Migration、兩項合成商品載入與可重跑驗證腳本一併保存；不更改共用規範、跨產品依賴或既有 Ktor 試作。

本輪使用 MiniMarket 獨立本機 PostgreSQL 18.3 測試及預覽資料庫，真實 HTTP／交易測試通過，沒有借用其他產品資料表。15 項 Gradle 測試（11 原純規則、4 新整合）與 bootJar 通過；六連線重送只建一筆、雙連線搶購不超賣、SQL 品項寫入失敗後訂單及庫存完整回滾。首次發現 Spring Security 錯誤派送把 500 遮成 403，已修正並重跑通過；未隱藏失敗。Postman 3 請求／5 斷言、集合 lint 零錯誤警告；桌面 1280px／手機 390px 購物、下單、重新整理及查單均通過。

可用預覽 http://127.0.0.1:8024/，訪客模式無須帳號；僅在程序持續執行時可用。8014 原有服務占埠，保留未終止。Gradle、Chromium 及本機網路原受 Sandbox 限制，依授權在外部執行成功；Docker 本輪未恢復／驗證。Android SDK 尚未安裝且磁碟容量偏低，未下載工具鏈，不宣稱完成 App。正式付款、配送、效能、遠端 CI、人工驗收、合併及部署未執行。操作與重跑見 server/README.md；下一步以既有訂單契約整合 Jetpack Compose 並驗證原生操作。

Postman init 在沙箱內 Keychain 失敗，外部初始化成功但未配置雲端 workspace ID；workspace lint 回報 WSP005／WSP006，未當成通過。未提交空白 ID 的生成設定或額外插件規則；保留本機 OpenAPI 與可獨立執行、lint 通過的集合，不建立虛構雲端綁定。
