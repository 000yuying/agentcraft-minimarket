# MINI-S026 後端：分類列表、篩選與搜尋

日期：2026-12-21；分支：feat/MINI-S026-catalog-search-backend。狀態：實作完成，待 Code Review 與人工驗收；未提交、未發布。前置 MINI-S020。前端畫面屬 MINI-S027。

## 契約

完整定義在 `postman/specs/minimarket.json`。匿名訪客可讀。

| API | 說明 |
| --- | --- |
| `GET /api/products` | 新增選填參數 `q`、`category`（可重複）、`minPrice`、`maxPrice`、`inStock`、`sort`（`price_asc`／`price_desc`） |
| `GET /api/categories` | 回傳 `name`、`count`（含售完），依各分類最早的商品排列 |

例：`/api/products?q=烏龍&category=茶葉&maxPrice=500&inStock=true&sort=price_asc`。

- 回應仍是商品陣列；不帶參數的行為與原本相同。陣列長度即「共 N 樣」，不分頁。
- 條件之間取交集，多個分類取聯集；沒有結果回 200 與 `[]`。
- `q` 只比對商品名稱（與現有前台一致），部分相符、不分英文大小寫；`%`、`_` 視為一般文字。
- 只有一個 `category` 參數值時，半形逗號會分隔成多個分類。
- 價格上下限皆包含端點；同價與未指定排序時依 id。
- 參數型別錯誤、負價格、超過兩位小數、超出欄位上限、最低價高於最高價、關鍵字超過 160 字、控制字元、不支援的排序回 400。
- OpenAPI 原本在 `GET /api/products` 列出的 409 實際不會發生，已移除。
- 未新增依賴與 Migration，未建索引（目前商品量小）。

## 驗證

2026-12-21，Java 21：`server/gradlew -p server --offline test build --no-daemon`，BUILD SUCCESSFUL。共 65 項：48 項通過、0 失敗、17 項略過（`AdminIntegrationTests` 11、`GuestOrderTests` 4、`DemoResetIntegrationTests` 2，本次未提供其外部 PostgreSQL，故未驗證）。本任務的 MVC 契約測試與 `CatalogSearchIntegrationTests`（Testcontainers PostgreSQL，2 項）通過。兩項工程規範檢查通過。未做瀏覽器與 Postman 實測。

## 設計稿與程式、資料的落差（本次未實作）

| 設計稿 | 現況 | 建議 |
| --- | --- | --- |
| 排序「店長推薦」（預設）與推薦標籤 | 沒有推薦欄位 | 由店長在後台標記與排序，另開工單 |
| 排序「新上架」與「新品」標籤 | 沒有上架時間 | 加上架時間欄位，另定「新品」天數（例如 30 天） |
| 茶種（綠茶、烏龍、紅茶、冷泡） | 只有一層分類 | 加子分類資料模型，另開工單 |
| 可到店自取開關 | 沒有取貨方式資料 | 待取貨方式定案（MINI-S050 等）再加 |
| 搜尋建議中的關鍵字項目 | 沒有關鍵字來源 | 第一版只用 `q` 的商品結果當建議 |
| 貨到通知我 | 沒有通知 API，本工單需求未列 | 另開工單 |
| 價格區間「$200 以下／$200–$500／$500 以上」 | 端點重疊 | 決定 200、500 歸屬；建議 ≤200、201–500、≥501（API 已可直接支援整數價） |
| 導覽只有茶葉、咖啡、零食、調味料、日用品 | 示範資料另有「飲品」 | 導覽改用 `/api/categories`，保留飲品 |

另外，商品規格（MINI-S021）的各 SKU 目前在列表中仍各自列出；是否合併成一張商品卡需本人決定。

## 派工者驗收（2026-12-21）

建置與訂單資料庫測試通過，規範檢查一致。未驗證：Postman 與瀏覽器。
