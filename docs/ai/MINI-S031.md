# MINI-S031 後端：後台訂單管理與出貨

日期：2026-12-22；分支：feat/MINI-S031-admin-orders-backend（來自 origin/develop 5678bf9）。狀態：實作完成、待 Code Review 與人工驗收。前置 MINI-S020。只做後端、OpenAPI 與測試；不改 backend/（Ktor 試作），沒有新增依賴或 Migration，也沒有 commit 或發布。

## 這是什麼

給店長用的後台訂單 JSON API，讓之後的後台畫面（MINI-S032）可以列出訂單、看揀貨清單，並把訂單往下一個狀態推進。

## 開工前核對（文件與程式）

- 既有 `AdminController` 已經用伺服器產生的 HTML 提供 `/admin` 訂單列表（狀態分頁籤、每頁 10 筆、店長推進狀態的表單），以及 `POST /admin/orders/{id}/status` 表單端點。這部分沒有重做，也沒有修改。
- 既有狀態只有三段：`NEW`（新訂單）→ `PREPARING`（備貨中）→ `COMPLETED`（已完成），由 V4 的 CHECK 限制。本任務沿用，不新增狀態。
- 設計稿 `MMAdminOrders`／`MMAdminOrdersMobile`（MM-09）呈現的待付款、已出貨、到店待取、退換貨分頁籤，以及付款方式、取貨方式、出貨期限、顧客姓名與電話、架位、寄件代碼、LINE／簡訊通知，在目前資料庫都沒有來源，訪客訂單也沒有收件資料。這些屬於產品規則，工單沒寫，所以列為待決定，沒有自行實作。
- 缺口：既有後台沒有 JSON API，表單端點非法時一律回 400；本任務新增的 API 會區分 400、404、409。

## 新增 API（只限店長 MANAGER）

| 方法與路徑 | 用途 |
|---|---|
| `GET /api/admin/orders` | 列表。參數 `status`（NEW／PREPARING／COMPLETED）、`q`（可讀訂單編號 `MM-日期-流水號` 或識別碼 UUID 的開頭，可含 #，大小寫不拘）、`page`（從 1 起）、`size`（1～100，預設 20）、`sort`（`oldest` 預設／`newest`）。回傳 `orders`、`counts`（三種狀態與 ALL，套用搜尋條件、不受 status 影響）、`page`、`size`、`totalItems`、`totalPages`。 |
| `GET /api/admin/orders/{id}` | 明細：狀態、總額、商品件數、`nextStatus`（已完成為 null）、`lines`（揀貨清單）。 |
| `POST /api/admin/orders/{id}/status` | JSON `{"status":"PREPARING"}`，只能前進一步；在交易內鎖住該列、比對目前狀態後更新。 |

錯誤格式統一為 `{"error":"…"}`：未登入回 401（新增）、店員回 403、寫入缺 CSRF token 回 403、非法參數回 400、訂單不存在回 404、重送／跳級／倒退／已被別人推進回 409 並附 `currentStatus`。契約寫在 `postman/specs/minimarket.json`（新增三條路徑及 Error、OrderStatus、StatusConflict、AdminOrderSummary、AdminOrderPage、AdminOrderDetail）。

權限實作：店長檢查寫在新的 Controller 內，沒有改 StoreSecurity 的授權規則清單（避免與 #25～#27 衝突）。StoreSecurity 只在未登入的 entry point 多一行：`/api/admin/` 開頭回 401，其他 `/api/` 照舊回 403。這行用 `requestURI` 判斷，因為 MockMvc 的 `servletPath` 是空字串。

## 檔案清單

- server/src/main/kotlin/tw/agentcraft/minimarket/admin/orders/AdminOrderService.kt（新增）
- server/src/main/kotlin/tw/agentcraft/minimarket/admin/orders/AdminOrderController.kt（新增）
- server/src/main/kotlin/tw/agentcraft/minimarket/orders/StoreSecurity.kt（entry point 加 2 行）
- server/src/test/kotlin/tw/agentcraft/minimarket/admin/orders/AdminOrderApiIntegrationTests.kt（新增，7 項，Testcontainers PostgreSQL＋MockMvc）
- server/src/test/kotlin/tw/agentcraft/minimarket/OpenApiContractTests.kt（只加一個 AdminOrderService 的 MockitoBean，讓 MVC 切片能載入新 Controller）
- postman/specs/minimarket.json
- docs/ai/MINI-S031.md、docs/progress.md（S031 段落）

## 測試

新增測試涵蓋：未登入 401、店員 403 且不改資料、缺 CSRF 403；列表的狀態篩選、搜尋、分頁、兩種排序、各狀態數量；非法參數 400（含類似 SQL 注入的字串）；明細與揀貨清單、404、非 UUID 400；逐步推進、跳級／重送／倒退／已完成再推 409；非法 body 400；4 個執行緒同時推進只有一次成功。既有斷言沒有刪改。

實際執行（2026-12-22，本機）：

- `JAVA_HOME=<Java 21> server/gradlew -p server --offline test build --no-daemon`：BUILD SUCCESSFUL；68 項，0 失敗，17 項略過（AdminIntegrationTests、GuestOrderTests、DemoResetIntegrationTests 需外部資料庫）；新增 7 項通過。
- 臨時 postgres:18.3-alpine 容器（POSTGRES_DB=agentcraft_mini_s004_test、隨機埠）執行 `MINI_DATABASE_URL=… npm run test:orders`：BUILD SUCCESSFUL；66 項，0 失敗，2 項略過（示範重置需另一個資料庫）。容器用完已移除。
- `node scripts/check-standard.mjs`：工程規範引用 0.2.1 一致。

## 支援可讀訂單編號（2026-12-23，獨立審查修正）

MINI-S028 讓顧客拿到 `MM-20261223-001` 這種編號，但後台搜尋只接受 UUID，店長照顧客給的編號查會得到 400。現在兩種都能查；清單、明細與推進狀態的回應新增 `orderNumber`。這段依賴 MINI-S028 的 `order_no` 欄位，必須在 MINI-S028 與 MINI-S031 都合併後才能帶入。網頁後台 `/admin` 沒有修改。

Gradle `test bootJar` 118 項通過，0 失敗、0 略過；新增測試在修正前失敗。

## 待決定（附建議）

1. **出貨狀態**：要不要在 PREPARING 與 COMPLETED 之間加 `SHIPPED`（已出貨），以及到店自取的「到店待取」？建議：先加 `SHIPPED`，COMPLETED 代表顧客已取貨或簽收；這需要 Migration 改 CHECK，另開工單或在本工單第二階段做。
2. **寄件代碼與物流商**：設計稿的「產生寄件代碼」需要串接超商／宅配物流商。建議：第一版由店長手動填物流商（固定選項）與追蹤號碼，不串接 API。
3. **通知顧客**：設計稿寫「已用 LINE 和簡訊通知顧客」。訪客訂單沒有聯絡資料，通知管道與費用要本人決定。建議：等結帳收件資料（MINI-S023）合併後再開通知工單，本任務不做。
4. **出貨期限排序與逾時提醒**（15:00 前下單當天出貨、14:00 推播）：建議：期限規則確定後在列表加 `shipBy` 欄位；目前先預設由舊到新排序代替。
5. **付款狀態、取貨方式、顧客資料、架位**：資料庫沒有欄位，依賴 MINI-S023 結帳與商品管理。建議：在結帳後端合併後再擴充明細欄位。
6. **店員能否讀取**：本次照派工要求「後台端點需店長權限」，店員連讀取都回 403；但既有 HTML 後台允許店員唯讀查看訂單。建議：若要一致，把兩個 GET 改成店員也能讀，寫入維持店長。
7. **批次列印出貨單、匯出 CSV**：設計稿有按鈕，工單沒寫。建議：另開工單。
8. **前端取得 CSRF token**：MINI-S032 頁面需要在 HTML 放 token（或改用 Cookie 型 CSRF），屬前端工單決定。

## 限制

- 未做 HTTP 實機（瀏覽器或 curl）驗證，401／403 以 MockMvc 經過完整 Spring Security 過濾鏈驗證。
- 搜尋只比對可讀訂單編號或識別碼的開頭；顧客姓名、電話搜尋要等有顧客資料。
- Portal 全域索引與工單留言不在本次可寫範圍，交給派工者同步。
