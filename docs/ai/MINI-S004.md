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
