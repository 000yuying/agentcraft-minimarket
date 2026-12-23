# MINI-S033 後端：後台商品上架與規格

日期：2026-12-22；分支：feat/MINI-S033-admin-products-backend（來自最新 origin/develop）。狀態：實作完成，待 Code Review 與人工驗收；未提交、未推送、未開 PR。

這份紀錄給審查者、PM 與接手的工程師：說明這次新增了哪些店長商品維護 API、沿用了什麼資料模型、哪些產品規則還沒決定。

## 開工前核對（文件與程式是否一致）

- MINI-S021 已在 develop：`GET /api/products/{id}`、V7 `product_variants`（分組、標籤、排序），規格就是一列 products（可售 SKU），價格與庫存只有 products 一份。本任務沿用，不重做，也不改前台詳情行為。
- 既有後台只有網頁表單 `POST /admin/stock`（店長設定庫存絕對數量），沒有新增商品、改名、改價或設定規格的方式；S021 紀錄也寫明「分組資料的管理介面待產品確認是否另開工單」，本工單即補這塊後端。
- 設計稿 `MMAdminProducts`／`MMAdminProductsMobile`（MM-10）比現有資料模型多出：規格原價、規格 SKU 代碼、規格前台顯示開關、商品上架狀態（上架中／草稿／排程）、一句話介紹（30 字）、多張照片與拖曳排序、運送方式與需冷藏、低庫存門檻 3 件（可在門市設定修改）、售完貨到通知與等待人數、商品列表的低庫存／售完／草稿篩選。這些在工單沒有寫規則，且多數會改變前台商品列表行為，本次不實作，列入下方待決定事項。
- 落差：既有後台與首頁的低庫存門檻是 5（`stock <= 5`），設計稿寫 3，兩者不一致；本次 API 不計算低庫存，只回傳庫存數字。

## 新增 API（全部需店長登入）

| 方法與路徑 | 用途 |
| --- | --- |
| `GET /api/admin/products` | 全部商品與規格分組（依 id 排序、未分頁） |
| `GET /api/admin/products/{id}` | 單一商品與規格 |
| `POST /api/admin/products` | 新增商品（name、category、unitPrice、stock、illustration 選填），回 201 |
| `PUT /api/admin/products/{id}` | 整筆更新名稱、分類、售價、照片路徑（不含庫存，省略照片視為移除） |
| `PUT /api/admin/products/{id}/stock` | 設定庫存絕對數量（與既有 `/admin/stock` 相同語意） |
| `PUT /api/admin/products/{id}/variants` | 整組設定規格：陣列順序即顯示順序，空陣列＝取消分組 |

回應格式 `AdminProduct`：`product`（沿用既有 Product）、`variants`（實際設定的規格，未設定時為空陣列，不補「單一規格」）、`variantOf`（此 SKU 已屬於哪個商品，否則 null）。錯誤一律 `{"error": "中文說明"}`：400 欄位錯誤／未知欄位／格式錯誤、404 商品不存在、409 規格歸屬衝突、401 未登入、403 非店長或缺 CSRF。契約在 `postman/specs/minimarket.json`，`OpenApiContractTests` 會雙向比對路由。

規格規則（程式強制）：每個規格連結一個既有 SKU（可含商品自己）、同一商品內 SKU 與名稱不得重複、最多 50 個；一個 SKU 只能屬於一個商品的規格；已有規格的商品不能再當別人的規格，已是規格的 SKU 也不能再設定自己的規格（不巢狀）。寫入時依 id 排序 `FOR UPDATE` 鎖住商品與 SKU，同時編輯不同分組也不會搶到同一個 SKU，且不會死結。

欄位驗證：名稱 1～160 字、分類 1～40 字（前後空白去除）；售價 0 以上、最多兩位小數；庫存 0 以上整數；照片只接受站內 `/products/<英數連字號>.webp`（與既有後台顯示規則一致），總長最多 64 字元。

## 權限與安全設定

新增 `AdminCatalogSecurity`：`/api/admin/**` 專用、排在既有 `StoreSecurity` 前面的過濾鏈。沿用同一個登入 Session 與 CSRF token、示範重置使舊 Session 失效（DemoSessions）與寫入限流（WriteThrottle）。與網頁後台不同之處：未登入回 401 JSON、不導向登入頁；店員或缺 CSRF 回 403 JSON。寫入請求須在 `X-CSRF-TOKEN` 標頭帶 token。

獨立成檔的原因：minimarket#25～#27 都修改 `StoreSecurity.kt` 同一行白名單，本任務不碰該檔以免衝突。限制：寫入限流計數與 StoreSecurity 各自一份（同一 IP 對 /api/admin 與其他寫入各有 60 次／分）。那些 PR 合併後可再評估是否併回 StoreSecurity。

## 資料庫

沒有新增 Migration；完全沿用 V1～V7 既有欄位與 `product_variants`。目前最大編號仍是 V7；若後續決定加上架狀態、原價等欄位，請先確認其他未合併 PR 沒有占用 V8。

## 與其他未合併 PR 的衝突評估

- 不修改 `StoreSecurity.kt`、`OrderService.kt`、`OrderController.kt`，既有商品列表與詳情行為不變（MINI-S026 PR #27 改的就是列表）。
- OpenAPI 新路徑插在 `/api/orders/{id}` 之後、新 schema 插在 `Cart` 之後，避開 #26、#27 在 paths 與 schemas 尾端的修改區塊。
- `OpenApiContractTests.kt` 只在 Mock 宣告區新增一行 `@MockitoBean AdminCatalogService`（MVC 切片會掃到新控制器），與 #27 在檔尾新增測試不相鄰。

## 測試

新增 `catalog/AdminCatalogIntegrationTests`（Testcontainers PostgreSQL、MockMvc 走完整安全鏈，另有一項以真實 HTTP 表單登入）：

- 權限：匿名 GET／POST 401 且不導向；店員 GET／POST／PUT 403；店長缺 CSRF 403 且不寫入；店長 200；既有 `/api/products` 與 `/admin/products` 行為不變。
- 真實登入：店長登入後以 Session 讀取 200、缺 CSRF 標頭 403、帶 `X-CSRF-TOKEN` 建立 201；店員登入後網頁後台 200、API 403。
- 商品：新增（去除空白、出現在既有列表）、整筆更新不動庫存、省略照片即移除、設定庫存、10 種錯誤輸入 400、更新帶庫存欄位 400、不存在 404、非法 id 400。
- 規格：三規格排序與各自價格庫存、前台詳情讀到同一份分組、variantOf、重新排序與移除、空陣列取消回到「單一規格」；8 種錯誤輸入 400、SKU 已屬他人／巢狀 409、不存在 404，失敗時不改資料。

### 實際執行（2026-12-22，本機 Java 21／Docker）

- `JAVA_HOME=<Temurin 21> ./server/gradlew -p server --offline test build --no-daemon`：BUILD SUCCESSFUL；66 項測試、0 失敗、17 項略過（AdminIntegrationTests 11、GuestOrderTests 4、DemoResetIntegrationTests 2，這些需外部資料庫環境變數，屬既有設計）；AdminCatalogIntegrationTests 5 項全數通過，OpenApiContractTests 3 項通過。
- 臨時容器 `postgres:18.3-alpine`（`POSTGRES_DB=agentcraft_mini_s004_test`、隨機空閒埠、臨時密碼）執行 `MINI_DATABASE_URL=postgresql://postgres:<臨時密碼>@127.0.0.1:<埠>/agentcraft_mini_s004_test npm run test:orders`：BUILD SUCCESSFUL；64 項、0 失敗、2 項略過（DemoResetIntegrationTests，既有條件）。用完已移除自己啟動的容器。
- `node scripts/check-standard.mjs`：工程規範引用 0.2.1 一致（只驗證規範引用，不代表通過全部架構檢查）。
- 敏感資訊：以關鍵字人工檢查差異，無金鑰或真實帳密；測試帳密為明顯的本機測試字串。尚未使用專用 secret 掃描工具。
- 過程中修正：KDoc 內寫 `/api/admin/**` 造成巢狀註解編譯失敗、Bean 名稱與設定類別同名衝突、MockMvc 無 servletPath 致網頁後台導向判斷不同（改以真實 HTTP 驗證）。

### 獨立審查修正：照片路徑長度（2026-12-23）

原本只檢查格式，65 字元以上的路徑會通過驗證，寫入 `VARCHAR(64)` 時才被資料庫拒絕而變成 500。現在新增與更新都先檢查 64 字元上限，超過回 400 欄位訊息；OpenAPI 兩個請求 schema 加上 `maxLength: 64`。沒有修改資料庫欄位。新增 64／65 字元邊界測試各一項（新增、更新），修正前兩項都失敗。

`./server/gradlew -p server --offline --no-daemon test bootJar`（Java 21、PostgreSQL 18.3 專用容器）：68 項，0 失敗、0 略過。

## 待決定事項（附建議）

1. 上架狀態（上架中／草稿／排程）：建議 products 加 `status` 與 `publish_at`，前台列表與詳情只顯示上架中；但這會改變既有商品列表，需與 MINI-S026 協調後另開工單。
2. 規格原價、SKU 代碼、前台顯示開關：建議原價放在 SKU（products）上、可為 null，SKU 代碼唯一且選填；顯示開關與上架狀態一起決定。
3. 規格只當 SKU、不在列表重複出現：目前規格 SKU 仍會出現在既有商品列表（S021 既有行為）。建議列表只列「不是別人規格」的商品，需改列表，請與 #27 一起決定。
4. 一個 SKU 能否屬於多個商品（例如組合包）：本次採最嚴格的「只能屬於一個」，之後要放寬比收緊容易。若確定維持，建議再加 `UNIQUE(sku_id)` 的資料庫限制。
5. 新增規格時是否自動建立 SKU：本次只連結既有 SKU（先用 POST 建商品、再設定規格），不替使用者決定 SKU 名稱。建議前端以兩步完成，或另開「建立規格並建立 SKU」端點。
6. 照片上傳與多張排序：本次不提供上傳，只接受站內既有照片路徑。上傳涉及儲存位置、大小與格式限制、壓縮、成本，請本人決定。
7. 一句話介紹、運送方式、需冷藏：需要新欄位與前台呈現，建議與結帳運送方式（MINI-S023）一起規劃。
8. 低庫存門檻：設計稿 3 件且可在門市設定修改，現有後台寫死 5。建議做成門市設定，前後台共用同一個值。
9. 刪除或下架商品：本次不提供刪除（已有訂單的商品因外鍵無法刪），建議以上架狀態取代刪除。
10. 店員能否讀取：工單要求店長權限，本次 GET 也只限店長；若店員需在手機看庫存，可放寬 GET 給店員。
11. 庫存調整語意：本次與既有表單一致為「設定絕對數量」；設計稿有 ± 按鈕，若要避免與同時下單互相覆蓋，建議改為加減量或帶上預期舊值。
12. 列表分頁與篩選（全部／低庫存／售完／草稿）：本次未分頁，商品數成長後建議加分頁與篩選參數。

## 審查修正：示範模式並行讀取（PR #31，2026-12-23）

- 問題：示範模式的已登入請求先進入 READ COMMITTED 外層交易，內層指定的 REPEATABLE READ 不生效。商品與規格分兩次查詢，中間若新增規格 SKU，列表會拋出 `NoSuchElementException` 而回 500。單筆查詢在規格 SKU 於兩次查詢之間被刪除時也有同樣問題（目前沒有刪除商品的 API，只有直接改資料庫才會遇到）。兩者都經測試重現屬實。
- 作法：列表與單筆改成同一個 SQL 查詢，一次取得商品、規格與所屬商品；移除不生效的隔離層級設定。示範交易、API 格式與排序不變。
- 測試：`DemoResetIntegrationTests` 新增 2 項，以資料表鎖固定重現查詢期間的資料變更，修正前都失敗。
- 實跑：自建 `postgres:18.3-alpine` 容器，`./server/gradlew -p server --offline --no-daemon test bootJar`，70 項通過、0 失敗、0 略過；兩項規範檢查與 `git diff --check` 通過。容器、volume、`server/build`、`server/.gradle` 已移除。

## 檔案清單（S033）

- server/src/main/kotlin/tw/agentcraft/minimarket/catalog/AdminCatalog.kt（新增）
- server/src/main/kotlin/tw/agentcraft/minimarket/catalog/AdminCatalogController.kt（新增）
- server/src/main/kotlin/tw/agentcraft/minimarket/catalog/AdminCatalogSecurity.kt（新增）
- server/src/test/kotlin/tw/agentcraft/minimarket/catalog/AdminCatalogIntegrationTests.kt（新增）
- server/src/test/kotlin/tw/agentcraft/minimarket/OpenApiContractTests.kt（新增一行 Mock，未改斷言）
- postman/specs/minimarket.json（新增路徑與 schema）
- docs/ai/MINI-S033.md、docs/progress.md（S033 段落）

Portal 工單與全域進度不在本次可寫範圍，交由派工者更新。
