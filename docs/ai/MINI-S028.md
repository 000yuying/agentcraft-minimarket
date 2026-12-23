# MINI-S028 後端：訂單查詢結果與物流進度

這份紀錄供審查者與接手者了解訪客查單 API 的行為、防護與未決事項。狀態：實作與測試完成，未 commit、未人工驗收。

## 做了什麼

設計稿 MM-06：訪客以「訂單編號＋手機末三碼」查詢，取得狀態與進度。新增 `POST /api/orders/lookup`（OpenAPI 已同步）。

- 訂單編號：新增 `guest_orders.order_no`（`MM-YYYYMMDD-NNN`，台北時區當日流水號），由資料庫觸發器在新增訂單時產生，不改 `OrderService.create` 的寫入；既有訂單依日期補號。
- 手機末三碼：新增可為空的 `guest_orders.phone_last3`。目前沒有任何寫入路徑（見待決定 1），所以**經由正常下單建立的訂單，目前用查單 API 一律查不到（404）**；測試是以 SQL 補假資料驗證查單。
- 進度：新增 `order_status_events`，狀態變更（含後台改狀態）由觸發器記錄；回應 `steps` 為 NEW、PREPARING、COMPLETED 三步，含是否到達、是否為目前、首次到達時間。
- 回應不含手機、姓名、地址與內部 UUID，`Cache-Control: no-store`。
- 用 POST 避免個資進入網址與存取日誌；`StoreSecurity.kt` 僅在 CSRF 例外清單加上 `/api/orders/lookup`（與既有匿名下單相同做法）。

## 個資與列舉防護

- 編號不存在、末三碼不符、訂單未登記手機，一律回相同 404 與相同訊息；比對用固定長度雜湊的常數時間比較。
- 兩道失敗限流（單一 app 記憶體計數，擴充副本前須改共用計數）：同 IP 每 15 分鐘失敗 10 次；同一訂單編號每 15 分鐘失敗 5 次（編號不存在也照算，換 IP 也無法對同一編號窮舉 1000 種末三碼）。超過回 429＋`Retry-After`，期間連正確答案也拒絕；成功查詢會清掉該編號失敗次數。設定鍵 `minimarket.throttle.lookup-ip-failures`、`lookup-order-failures`、`lookup-window-seconds`。
- 另受既有寫入限流（每 IP 每分鐘 60 次）約束。格式不符回 400，不計入失敗次數；未知欄位回 400。
- 已知取捨：編號每日僅三位流水號、末三碼僅 1000 種，安全性主要靠限流；他人可刻意猜錯 5 次鎖住某編號 15 分鐘（影響可用性，不外洩資料）。

## 與設計稿的落差

設計稿結果頁還有付款狀態、三種取貨方式各自步驟、門市、物流單號與物流紀錄，以及簡訊連結直達。目前系統沒有付款、取貨方式（MINI-S023 只試算、不存）、物流商資料，這些不編造，只提供現有三態與時間。

## 待決定事項

1. 誰、何時寫入手機末三碼？建議在訂單建立請求加選填聯絡電話並只存末三碼（需連同 S023 取貨方式一併設計，並更新隱私說明）；在此之前此 API 對所有訂單都回 404。
2. 取貨方式與物流商、物流單號是否入庫、由誰更新？建議另開工單，新增 `fulfillment_method`、物流事件表，再擴充 `steps`。
3. 付款狀態是否納入進度？目前系統沒有付款流程，建議等金流決策。
4. 限流門檻（IP 10 次、編號 5 次、15 分鐘）為我的暫定值，建議本人確認。
5. 簡訊連結直達結果頁：連結不得帶手機末三碼，需另定一次性權杖，建議與簡訊通知工單一起做。
6. 歷史訂單狀態時間未知，只補「成立」事件；已完成的舊訂單其他步驟 `at` 為 null。

## 實際執行的指令與結果

- `server/gradlew -p server --offline test build --no-daemon`（Java 21）：BUILD SUCCESSFUL（需資料庫測試略過）。
- 臨時 PostgreSQL 容器（隨機埠、隨機密碼、資料庫 agentcraft_mini_s004_test）上 `npm run test:orders`：BUILD SUCCESSFUL，含新增 OrderLookupTests 4 項、OrderLookupIntegrationTests 9 項、OrderLookupIpThrottleTests 1 項，0 失敗；既有測試全數通過。已移除自己的容器。
- `node scripts/check-standard.mjs`：一致；`git diff --check`：無問題。
- 未執行：瀏覽器與前端（不在範圍）、Flyway 在已有大量資料庫的遷移效能。

## 獨立審查修正：建單回應提供訂單編號（2026-12-23）

`POST /api/orders` 與 `GET /api/orders/{id}` 的回應新增 `orderNumber`（資料庫欄位 `order_no`，名稱沿用查單 API 既有的 `orderNumber`），同一識別重送回傳同一個編號；OpenAPI 的 `Order` 同步。新增「HTTP 建單 → 取得編號 → 重送與查詢相同」測試，修正前失敗。沒有新增電話欄位或寫入規則，正常訂單仍查不到，等待決定 1。首頁仍顯示原本的訂單識別碼，本次不改畫面。

`./server/gradlew -p server --offline --no-daemon test bootJar`（Java 21、PostgreSQL 18.3 專用容器）：77 項，0 失敗、0 略過。

## 異動檔案

新增：`orders/OrderLookup.kt`、`db/migration/V8__order_lookup.sql`、兩個測試檔。修改：`postman/specs/minimarket.json`（僅新增路徑與兩個 schema）、`StoreSecurity.kt`（一行）、`OpenApiContractTests.kt`（一行 MockBean，因新控制器依賴 OrderLookupService）。
注意：V8 版本號若與其他分支（#25～#28）同時合併，需協調順序；他們目前都未新增 migration。

## 併入最新 develop 時的補充（2026-12-23）

示範重置（`DemoReset`）與本機 `scripts/seed-demo.mjs` 補上清除 `order_status_events`、`order_number_counters`，順序為明細 → 狀態歷程 → 訂單 → 流水號 → 商品。原本歷程靠外鍵連動刪除，流水號則沒有清除，重置後範例訂單的編號會一直往後跳。`DemoResetIntegrationTests` 新增一項測試：下單並變更狀態後連續重置兩次，核對歷程筆數與每日編號。
