# MINI-S021 後端：商品頁

日期：2026-12-21；分支：feat/MINI-S021-product-variants-backend。狀態：實作待驗證／Code Review，尚未人工驗收。前置 MINI-S020；依本次明確派工接續實作。不修改 backend/，不新增依賴、不提交、不發布。

## 契約與資料所有權

新增 `GET /api/products/{id}`：回傳 `product` 與非空 `variants`（`label`、`product`）。每個規格使用既有 products 列作為可售 SKU，價格與庫存只有 products 一份權威資料。V7 新增 product_variants，依 position、sku_id 穩定排序；空白標籤、負排序、同頁重複 SKU／標籤由資料庫拒絕。外鍵刪除連帶清除分組，不阻擋既有示範重置。沒有設定規格的舊商品回傳「單一規格」與原商品。

查詢使用唯讀 REPEATABLE_READ 交易，商品與規格取自同一快照。不存在回 404，非法 id 回 400，售完仍回 200／stock=0。OpenAPI 位於 postman/specs/minimarket.json。

購物車、報價、下單、冪等識別與後台庫存維持既有 SKU 編號契約；選規格時送該規格 product.id，沿用原本鎖列扣庫存與店長權限，不另設第二套庫存。商品分組不代表原商品庫存是各規格總和。既有商品列表仍列出可售 SKU，不重新詮釋其 stock。

分組由 Migration 定義結構，沒有自動配置真實商品規格；本任務不發明管理寫入 API、規格包裝或價格。現有後台可調整各 SKU 庫存；分組資料的管理介面待產品確認是否另開工單。

## 驗證

新增 MVC 商品詳情／缺貨／不存在／非法識別測試，沿用雙向路由契約檢查；新增 PostgreSQL 整合測試：多規格排序、各自價格庫存、選規格報價下單、相同識別重送、庫存不足不寫入、舊商品相容與匿名讀取失敗狀態、同規格搶最後一件不超賣。沒有刪改既有斷言。

`JAVA_HOME=<Java 21> ./server/gradlew -p server --offline test -PunitOnly bootJar --no-daemon`：wrapper 快取鎖檔 Operation not permitted，未編譯。沙箱外執行核准請求被拒（approval request failed）；未取得測試／建置成功證據。完整 Testcontainers、HTTP 權限與交易競爭仍須離線環境重跑，不宣稱通過。

## 檔案清單（S021）

- server/src/main/resources/db/migration/V7__product_variants.sql
- server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt
- server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderController.kt
- server/src/main/kotlin/tw/agentcraft/minimarket/orders/StoreSecurity.kt：僅匿名 GET /api/products/* 規則屬 S021；靜態資產白名單屬 S022。
- postman/specs/minimarket.json
- server/src/test/kotlin/tw/agentcraft/minimarket/OpenApiContractTests.kt（只新增測試）
- server/src/test/kotlin/tw/agentcraft/minimarket/orders/ProductVariantIntegrationTests.kt
- docs/ai/MINI-S021.md
- docs/progress.md：S021 區塊。

Portal 超出本次可寫範圍，交由派工者匯入工單留言與更新全域索引。未合併或部署。

## 2026-12-21 派工者驗證

Codex 環境無法執行 Gradle；派工者在本機執行 `./gradlew --offline test`（server/），BUILD SUCCESSFUL，`ProductVariantIntegrationTests` 4 項通過（Testcontainers PostgreSQL）。
