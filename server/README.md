# MiniMarket 後端與訪客購物預覽

供產品擁有者與接手工程師驗證商品 → 購物車 → 訂單 → 庫存更新。正式後端為 Spring Boot／Kotlin，資料保存於 MiniMarket 專用 PostgreSQL；瀏覽器頁面可在桌面及手機操作，無須測試帳號。尚未提供付款、配送或 Android App。

## 開啟預覽

需要 Java 21、Node.js 22.12 以上、PostgreSQL 18 與 `psql`。從 Repository 根目錄執行 `npm ci`，在 `server/` 執行 `./gradlew test -PunitOnly bootJar --no-daemon` 產生 JAR，再回根目錄執行 `npm run dev:store`。

啟動前由本機環境提供 `MINI_DATABASE_URL`，使用 PostgreSQL 連線 URL，資料庫名稱必須為 `agentcraft_mini_s004_preview`，主機僅允許 localhost 或 127.0.0.1；帳密自行在終端或忽略的本機環境檔設定，不提交或貼回對話。需要建立專用資料庫的權限。腳本不讀取其他產品設定，不刪除或重建既有資料；只在不存在時建立專用資料庫，待 Migration 完成後以不覆寫方式加入兩項合成商品。

預期顯示 http://127.0.0.1:8024/。選擇商品數量、按「計算購物車」、確認報價後按「建立訂單」，應顯示訂單識別碼、總額及尚未付款，商品庫存同步減少。重新整理後按「查詢」，最近一筆訂單仍可讀取；訂單識別碼是訪客查詢憑證，請妥善保管。Ctrl+C 停止預覽；資料庫及訂單保留。8024 已占用時會回報啟動失敗，請勿終止不明來源的服務。

本輪已實際啟動上述網址，僅在本機程序與資料庫仍執行時可用，未部署。

## API 與資料保證

正式契約：[OpenAPI](../postman/specs/minimarket.json)。訪客 API 不使用登入 Cookie，商品查詢、購物車報價及訂單使用 UUID（隨機識別碼）操作。匿名不開放其他 API；此版本沒有後台管理、付費訂單或個資欄位。

| 操作 | API | 成功結果 |
| --- | --- | --- |
| 商品與可售庫存 | GET /api/products | 200，後端目錄 |
| 購物車計價 | POST /api/cart/quote | 200，品項及總額；不扣庫存 |
| 建立訂單 | POST /api/orders | 201，訂單與庫存同一筆交易保存 |
| 查詢訂單 | GET /api/orders/{id} | 200；不存在為 404 |

下單須提供 `Idempotency-Key` UUID（重送識別碼）；相同識別與相同商品數量重送回原訂單，不重複扣庫存。異內容重用為 409。下單時由資料庫重新取得商品價格，依商品識別排序鎖定資料列；庫存不足為 409，非法輸入為 400。未知 JSON 欄位及小數數量拒絕，不接受客戶端指定單價。任何寫入失敗會回滾訂單、品項與庫存。報價不是價格保留，下單結果以提交當下後端價格為準。

## 重跑驗證

純規則與打包：在 server/ 執行 `./gradlew test -PunitOnly bootJar --no-daemon`。不等於資料庫整合通過。

真實 PostgreSQL／HTTP：先建立**專用測試資料庫** `agentcraft_mini_s004_test`，將 `MINI_DATABASE_URL` 指向它，從根目錄執行 `npm run test:orders`。測試會清除此專用資料庫的合成商品及訂單資料；腳本拒絕其他資料庫名稱。本輪 11 項純規則及 4 項真實整合全部通過，含六連線同鍵重送、雙連線搶購、非法輸入及注入品項寫入失敗後完整回滾。Docker Testcontainers 路徑本輪未驗證；`-PexternalDatabase` 明確略過該類別，改驗證本機真實 PostgreSQL。

瀏覽器：先開啟預覽，首次安裝 `npx playwright install chromium --only-shell`，執行 `npm run test:browser`。測試會在預覽資料庫建立合成訂單及扣除示範商品庫存；本輪 1280px 與 390px 的購物、下單、重新整理及查單流程通過，無橫向溢出。

API 保存請求：`postman collection lint postman/collections/guest-checkout`；再對已啟動預覽執行 `postman collection run postman/collections/guest-checkout --env-var product_id=60001`。本輪 3 請求、5 斷言通過。未登入 Postman，沒有雲端執行紀錄；本機結果不代表遠端 CI。

Android SDK、Jetpack Compose 真機操作、正式金流、配送、效能、Docker 與人工驗收仍未完成。正式整合前置及技術方向沿用 MINI-S003／MINI-S004，不以網頁驗證取代 Android 驗收。
