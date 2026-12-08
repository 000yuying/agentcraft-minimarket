# MiniMarket 後端與預覽（MINI-S006）

正式後端是 server/ 的 Spring Boot／Kotlin；backend/ 保留 Ktor 試作。購物頁支援訪客商品搜尋、分類、購物車、自動報價及訂單查詢；後台提供登入、總覽、訂單狀態與商品庫存。尚未提供付款、配送或 Android App。本輪僅修改 worktree，未提交或發布。

## 啟動與示範資料

需要 Java 21、Node.js 22.12 以上、既有 Gradle 快取、PostgreSQL 與 psql。先依根目錄 README 複製 `.env.example` 為 `.env` 並修改 `APP_PORT`，再 `npm ci`，自行設定 Java 21 的 JAVA_HOME，以及本機 MINI_DATABASE_URL；帳密僅由環境提供，不提交或印出。允許 localhost／127.0.0.1 的 `agentcraft_mini_s004_preview` 或 `agentcraft_mini_s006_preview`，使用 postgres／postgresql URL；不接受其他資料庫。

從 Repo 根目錄執行：

```sh
./server/gradlew -p server --offline bootJar --no-daemon
npm run dev:store
```

腳本只在不存在時建立 URL 指定的資料庫，Migration 完成後 products 為空才執行 seed。預設 http://127.0.0.1:8140/；可用 APP_PORT 指定 1024～65535。占埠時不要停止不明服務。修改程式後以 Ctrl+C 停止，再建置及啟動。

`npm run seed:demo` 可重跑：**單一交易清除並重建商品及全部訪客訂單**，保留 store_accounts。內容為 6 分類、24 商品、40 筆近 14 天訂單、100 筆明細，各狀態及低庫存／售完商品皆有；歷史訂單不扣庫存。先確定 Migration V4 已套用；未先啟動新版預覽時可先由技術負責人執行 Migration。

同樣環境下執行 `./scripts/create-account.sh`，以互動方式自行輸入帳號、MANAGER（店長）或 STAFF（店員）、隱藏密碼與確認。沒有預設帳號或密碼；密碼至少 12 字元、UTF-8 不超過 72 位元組。CLI 的 stdin 自動化流程見根 README，不將密碼放進命令列或版本化檔案。

開啟 `/admin` 後登入，總覽顯示今日訂單／營收、待處理訂單與低庫存數；`/admin/orders` 依狀態篩選，店長可新訂單 → 備貨中 → 已完成；`/admin/products` 調整庫存。店員只能讀取。所有後台表單保留 CSRF；登出後 Session 失效。登入錯誤為通用提示，同 IP 五次失敗會暫停十五分鐘。

## API 與交易

[OpenAPI 3.1](../postman/specs/minimarket.json) 為契約，OpenApiContractTests 雙向核對 JSON API 路由。

| 操作 | API | 回傳 |
| --- | --- | --- |
| 商品 | GET /api/products | id、name、unitPrice、stock、category、illustration（商品照片路徑，如 /products/oolong.webp；可空） |
| 權威報價 | POST /api/cart/quote | lines、total；不扣庫存 |
| 下單 | POST /api/orders | id、lines、total、status、createdAt |
| 查詢 | GET /api/orders/{id} | 同下單；不存在為 404 |

下單要求 Idempotency-Key UUID，相同鍵及內容重送讀回同筆訂單；不同內容重用為 409。單價及庫存取自資料庫，按商品識別排序鎖定，訂單、明細與扣庫存在同一交易內。非法資料為 400，庫存不足為 409。報價不是價格保留。status 為 NEW／PREPARING／COMPLETED；createdAt 為 ISO-8601。訂單 UUID 是訪客查詢憑證，請保管。

V4 新增分類、插圖 slug 及訂單狀態，既有資料預設其他分類及 NEW。V5 把既有 slug 改寫為照片路徑 `/products/<slug>.webp`（圖檔在 static/products/，沒有 slug 的商品維持 null）。後台 POST /admin/orders/{id}/status 是受保護的 HTML 表單路由，限下一狀態，非法轉換 400；沒有新增公開 JSON 路由。

## 驗證（以下需在沙箱外執行）

```sh
./server/gradlew -p server --offline test -PunitOnly build --no-daemon
```

完整含 Docker：`./server/gradlew -p server --offline test build --no-daemon`。外部 PostgreSQL 測試以 MINI_DATABASE_URL 指向專用 `agentcraft_mini_s004_test`，執行 `npm run test:orders`；會重設測試商品與訂單並建立合成帳號，禁止指向預覽資料庫。

先 seed 並啟動預覽，再 `npm run test:browser`；MINI_BASE_URL 未設定時由 APP_PORT 推算 http://127.0.0.1:<APP_PORT>/。Playwright 於 390／1280px 檢查分類、加入、數量、自動報價、下單、識別碼與複製按鈕、重新整理查單，以及按鈕高度與整頁橫向溢出；測試會建立訂單並扣庫存，需至少一項庫存 ≥4 的商品。Chromium 需由外部環境先安裝。

後台驗證：由秘密環境提供 MINI_ADMIN_USER／MINI_ADMIN_PASSWORD，提供 MINI_EXPECT_ORDER 完整識別碼，執行 `node scripts/test-admin-browser.mjs`。不把密碼寫入檔案或輸出。另需店長／店員手動驗證、390／768／1280px 淺深色截圖、axe 與鍵盤操作。

保存請求：`postman collection lint postman/collections/guest-checkout`；預覽啟動後可跑 `npm run test:postman -- guest-checkout --env-var product_id=60001`。本輪僅 lint 通過，未執行 HTTP。

2026-12-08 已在本機實跑：完整 Gradle test build、`npm run test:orders`（39 項）、預覽 seed、`npm run test:browser` 與後台瀏覽器測試全部通過；axe 未執行，人工驗收待本人確認。完整變更與結果見 [MINI-S006](../docs/ai/MINI-S006.md)。
