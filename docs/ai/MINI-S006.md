# MINI-S006：介面改版

日期：2026-12-07。分支：feat/MINI-S006-ui-redesign。範圍：面試／作品集 demo 等級購物頁、登入及店家後台；未 commit、未 push、未合併、未發布。此紀錄不代表人工驗收通過。

## 變更與資料邊界

- `server/src/main/resources/static/`：tokens.css 集中設計值及深色模式；index.html、store.js、store.css 實作分類搜尋、商品格、庫存狀態、持久購物車、權威自動報價、手機 dialog、成功訂單與複製、UUID 查詢；illustrations/ 共 24 張透明 SVG。
- AdminController：登入卡片、共用骨架、總覽、訂單狀態分頁、商品庫存頁、角色文字及 CSRF 表單。顯示臺北時間及 NT$ 金額，動態文字 escape。StoreSecurity 開放指定靜態資源，狀態更新及調庫存仍限 MANAGER。
- `V4__catalog_and_order_status.sql`：products 新增 category（非空、預設其他）與可空 illustration；guest_orders 新增 status（NEW／PREPARING／COMPLETED、預設 NEW）。既有商品與訂單相容。
- CatalogProduct／OrderService：商品回傳 category、illustration；建立及查詢訂單回傳 status、createdAt（ISO-8601 Instant），重送仍讀同一訂單。建立時間取自資料庫。既有價格、交易、鎖定及原子扣庫存保留。
- `POST /admin/orders/{id}/status` 為 HTML 表單重新導向，參數 status 只能指定下一狀態；有條件原子 UPDATE 拒絕跳級、倒退、重送及無效識別（400）。MANAGER 與 CSRF 由 Security 強制檢查。沒有新增 JSON 路由。
- `postman/specs/minimarket.json` 同步 Product／Order schema；商品保存請求補新欄位斷言。OpenApiContractTests 保留路由雙向核對，並新增 MVC 切片驗證實際 JSON 新欄位及 ISO-8601 時間。GuestOrderTests 補分類、插圖、狀態及建立時間；AdminIntegrationTests 補狀態轉換、店員與缺 CSRF；Migration 成功筆數由 3 改為 4。
- scripts/seed-demo.mjs、dev-store.mjs、create-account.mjs、test-store-browser.mjs、test-admin-browser.mjs 與 package.json；操作及設計文件同步更新。

## 示範資料與啟動

先設定 Java 21 的 JAVA_HOME 與 MINI_DATABASE_URL。連線 URL 僅允許 localhost／127.0.0.1 的 `agentcraft_mini_s004_preview` 或 `agentcraft_mini_s006_preview`（postgres／postgresql 協定）。不得提交帳密或輸出完整 URL。

1. `./server/gradlew -p server --offline bootJar --no-daemon`
2. `npm run dev:store`：只建立 URL 指定的專用資料庫，啟動後先套用 Migration；products 為空才自動執行 seed。`MINI_PREVIEW_PORT` 預設 8024，可設定 1024～65535。
3. 要重設展示內容時執行 `npm run seed:demo`。它會在單一 transaction 依序清除 guest_order_lines、guest_orders、products，重建 6 分類／24 商品／40 訂單／100 明細；保留 store_accounts。歷史訂單不扣庫存，分布在近 14 天，各狀態皆有。非空商品不會在重啟時自動重設。
4. 同環境執行 `./scripts/create-account.sh`，自行建立 MANAGER／STAFF 測試帳號，密碼由隱藏互動輸入；無預設密碼。
5. 改程式後 Ctrl+C 停止，再建置 JAR、重新 `npm run dev:store`；不要終止其他服務。

## 本輪實際驗證

| 指令／檢查 | 實際結果 |
| --- | --- |
| `./server/gradlew -p server --offline test -PunitOnly build --no-daemon` | 失敗，沙箱拒絕寫入使用者 Gradle wrapper 鎖檔，未進入編譯 |
| 使用 `/tmp/mini-s006-gradle` 的既有離線快取、Java 21 重跑相同指令 | 失敗，Gradle FileLockContentionHandler 建立 Socket 遭 Operation not permitted；未進入編譯，不能宣稱 Gradle 單元測試或 build 通過 |
| Java 21 直接呼叫離線 `K2JVMCompiler`（2.4.21，依 gradle.lockfile 的 testCompileClasspath，套用 spring allopen） | 全部主程式與測試原始碼編譯通過，含需 DB 的整合測試原始碼；非 Gradle 打包 |
| 直接呼叫 JUnit Launcher（鎖檔 testRuntimeClasspath，排除 integration 標籤） | 25／25 通過，含兩項 OpenApiContractTests；非 Gradle test 任務 |
| `node scripts/check-standard.mjs` | 通過，0.2.1 引用一致 |
| `node workspace-packages/engineering-standard/scripts/check.mjs` | 通過，規範內容與格式一致；非全部架構分析 |
| `node --check`（全部 scripts/*.mjs 及 static/store.js） | 通過 |
| `postman collection lint postman/collections/guest-checkout` | 通過，3 請求、0 錯誤、0 警告 |
| `postman status` | 本機 CLI 不支援此子命令，未初始化或連線雲端 |
| seed 使用暫存 psql 替身擷取 SQL，再以 Python 驗證 | 通過：BEGIN／COMMIT、未動帳號、24 商品、40 訂單、100 明細、各明細小計與訂單總額、三種狀態、24 個 SVG 與 slug 對應；未執行 SQL |
| WCAG 相對亮度公式 | 已實算，結果見 docs/design/brand.md；非整頁無障礙驗收 |
| `git diff --check` | 通過 |

補充執行紀錄：直接 JUnit 第一次使用全部快取 JAR，23 通過、1 因混入舊 SLF4J 導致 Spring Context 無法載入。改為精確採用 gradle.lockfile 的 testRuntimeClasspath 後，既有 24 項通過；新增 JSON 回應測試後重編譯並重跑 25 項全部通過。這是暫存離線驗證程序，不更動依賴鎖或 Gradle 設定，也不取代指定 build 指令。seed 另外確認拒絕測試資料庫、非本機主機、錯誤協定及 URL 參數；CSS 確認元件檔無直接色碼與像素設計尺寸（640／1024 媒體斷點除外）。

## 沙箱外必跑項目（本輪未執行）

- Java 21：`./server/gradlew -p server --offline test -PunitOnly build --no-daemon`，先確認編譯及單元測試。
- 專用 `agentcraft_mini_s004_test`：`npm run test:orders`（含 PostgreSQL／HTTP 與新增後台權限案例）；Docker 可用時執行完整 Gradle test build，含四筆 Migration 斷言。
- 真實預覽：先 seed，再 `MINI_BASE_URL=http://127.0.0.1:8024/ npm run test:browser`。Playwright 在 390／1280px 走分類、加入、增量、自動報價、下單、識別碼及複製按鈕、重整查單，檢查主要按鈕高度與整頁溢出；會扣庫存。
- 後台：以環境提供 MINI_ADMIN_USER／MINI_ADMIN_PASSWORD／MINI_EXPECT_ORDER，執行 `node scripts/test-admin-browser.mjs`；密碼不得寫入檔案、命令列或輸出。另以店員人工確認無操作按鈕。
- 390／768／1280px 淺深色截圖（保存在 Repo 外）、axe（若可用）及手動鍵盤焦點操作；尚未執行。檢查 Esc、關閉及焦點返回、複製權限失敗、錯誤重試、空資料、售完商品、並行報價與下單重送。
- Postman HTTP 保存請求執行、真實 seed 重跑／回滾／拒絕非預覽資料庫、預覽埠切換與帳號 CLI 尚未實測。

## 已知限制與交接

本輪無資料庫與瀏覽器連線，無法確認畫面實際呈現、Migration 執行及整合測試結果；Gradle 受本機 Socket 限制，正式 build／bootJar 仍待外部確認。已另外直接編譯全部 Kotlin 原始碼並執行 25 項不含整合的 JUnit 測試通過。沒有付款、配送或 Android 變更。Session、限流仍為單程序記憶體；訂單識別碼是訪客查詢憑證。

CSS 媒體條件無法引用自訂屬性，因此僅於媒體條件重述 tokens.css 的 640／1024px，理由與規則見品牌文件。報價失敗保留購物車，建立失敗保留 Idempotency-Key 與對應購物車於 localStorage，相同內容重整後重試沿用原鍵。遇到網路中斷且修改購物車前，仍應先查訂單或由後台確認是否已建立，勿將此展示版視為正式付款流程。

Portal workspace-management 位於本 worktree 外，本次依「只修改此 worktree」限制未同步；請技術負責人將 MINI-S006 的實作與上述未驗證事項同步到全域進度。沒有人工核准紀錄，不把本輪標為已完成驗收。


## 完整修改檔案清單

- `CHANGELOG.md`
- `README.md`
- `docs/ai/MINI-S006.md`
- `docs/design/brand.md`
- `docs/progress.md`
- `package.json`
- `postman/collections/guest-checkout/products.request.yaml`
- `postman/specs/minimarket.json`
- `scripts/create-account.mjs`
- `scripts/dev-store.mjs`
- `scripts/seed-demo.mjs`
- `scripts/test-admin-browser.mjs`
- `scripts/test-store-browser.mjs`
- `server/README.md`
- `server/src/main/kotlin/tw/agentcraft/minimarket/admin/AdminController.kt`
- `server/src/main/kotlin/tw/agentcraft/minimarket/cart/domain/CartQuote.kt`
- `server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt`
- `server/src/main/kotlin/tw/agentcraft/minimarket/orders/StoreSecurity.kt`
- `server/src/main/resources/db/migration/V4__catalog_and_order_status.sql`
- `server/src/main/resources/static/admin.css`
- `server/src/main/resources/static/illustrations/brazil-beans.svg`
- `server/src/main/resources/static/illustrations/chips.svg`
- `server/src/main/resources/static/illustrations/cold-tea.svg`
- `server/src/main/resources/static/illustrations/cookies.svg`
- `server/src/main/resources/static/illustrations/dish-soap.svg`
- `server/src/main/resources/static/illustrations/drip-dark.svg`
- `server/src/main/resources/static/illustrations/drip-medium.svg`
- `server/src/main/resources/static/illustrations/ethiopia-beans.svg`
- `server/src/main/resources/static/illustrations/honey-tea.svg`
- `server/src/main/resources/static/illustrations/jasmine.svg`
- `server/src/main/resources/static/illustrations/nuts.svg`
- `server/src/main/resources/static/illustrations/oolong.svg`
- `server/src/main/resources/static/illustrations/orange-juice.svg`
- `server/src/main/resources/static/illustrations/oriental.svg`
- `server/src/main/resources/static/illustrations/paper-towel.svg`
- `server/src/main/resources/static/illustrations/pepper.svg`
- `server/src/main/resources/static/illustrations/sea-salt.svg`
- `server/src/main/resources/static/illustrations/sesame-oil.svg`
- `server/src/main/resources/static/illustrations/soy-milk.svg`
- `server/src/main/resources/static/illustrations/soy-sauce.svg`
- `server/src/main/resources/static/illustrations/sparkling.svg`
- `server/src/main/resources/static/illustrations/sponge.svg`
- `server/src/main/resources/static/illustrations/strawberry.svg`
- `server/src/main/resources/static/illustrations/tissue.svg`
- `server/src/main/resources/static/index.html`
- `server/src/main/resources/static/store.css`
- `server/src/main/resources/static/store.js`
- `server/src/main/resources/static/tokens.css`
- `server/src/test/kotlin/tw/agentcraft/minimarket/MiniMarketApplicationTests.kt`
- `server/src/test/kotlin/tw/agentcraft/minimarket/OpenApiContractTests.kt`
- `server/src/test/kotlin/tw/agentcraft/minimarket/admin/AdminIntegrationTests.kt`
- `server/src/test/kotlin/tw/agentcraft/minimarket/orders/GuestOrderTests.kt`

## 第二輪：依核准設計稿改版與沙箱外驗收（2026-12-08）

接續上方 Codex 未提交的改版，依 MiniMarket.dc.html／Main.dc.html 重做畫面；未改動 MINI-S005 提交，未推送。

### 做了什麼

- 主色改為 `#0A6E8F`（深色 `#38BDF8`），tokens.css 新增頁面底、主色深階／淡底、狀態淡底、停用色等 token；元件 CSS 不寫色碼。
- 購物頁（index.html、store.js、store.css）：頂列品牌＋搜尋（輸入即篩選）＋購物車（件數與金額）；左側分類附件數，<1024px 改為橫向捲動膠囊；主打橫幅與兩張提示卡全由商品資料推算；商品格含售完／剩 N 件標籤，售完按鈕停用並顯示「已售完」（不做到貨通知）；購物車改為抽屜，報價與下單沿用既有 API；查訂單保留在頁尾區。
- 後台（AdminController、admin.css、login.js）：左側圖示列；「訂單」頁首含最後更新時間與重新整理；摘要卡（新訂單／備貨中＋最久一筆／已完成＋已完成金額／需要補貨）；近 14 天訂單長條圖（伺服器端 SVG、依 created_at）；訂單表狀態分頁附筆數、每頁 10 筆分頁（切換狀態回第 1 頁）、店長操作「開始備貨／標記完成」、店員無操作欄；手機訂單表改卡片。登入頁改為置中卡片、44px 輸入框、可見標籤、錯誤紅框與白話提示、送出後「登入中…」。商品庫存頁同步新樣式。
- 統計全部由伺服器端用既有資料即時計算，未新增 API，OpenAPI 不需變更。後台沒有 CSV 匯出功能，因此不放「匯出 CSV」按鈕。
- seed-demo.mjs：示範訂單識別碼改由序號雜湊產生（仍固定可重跑），避免 40 筆前 8 碼都相同。
- `.gitignore` 加入 `.logs/`（本機預覽執行紀錄）。

### 驗收證據（本機實跑）

| 項目 | 結果 |
| --- | --- |
| `./server/gradlew -p server --offline test build --no-daemon`（Java 21、含 Testcontainers） | 通過 |
| `npm run test:orders`（專用 `agentcraft_mini_s004_test`，含後台整合與 V4 Migration） | 39 項全部通過、0 略過 |
| 預覽資料庫 `agentcraft_mini_s006_preview`：啟動套用 Migration、`npm run seed:demo` | 通過：24 商品、40 訂單（新 14／備貨中 13／已完成 13） |
| `npm run test:browser`（390／1280px 分類→加入→調數量→下單→複製→查單） | 通過 |
| `node scripts/test-admin-browser.mjs`（qa@test.com 店長） | 通過 |
| 店員 qa-staff@test.com | 無「店長操作」欄與按鈕，角色顯示「店員（唯讀）」 |
| 分頁 | 第 1 頁 10 筆、第 2 頁 10 筆；切到「備貨中」回第 1／2 頁；分頁按鈕高 44px |
| 截圖 390／768／1280 淺深色（/、/admin）＋ /login 390／1280 淺深色 | 無整頁橫向捲動、無 console error；存於 Repo 外 |
| axe | 未安裝，未執行 |

測試帳號 qa@test.com（MANAGER）、qa-staff@test.com（STAFF）以 `create-account.mjs --password-stdin` 建立於預覽資料庫，密碼未寫入任何檔案。8024 以新版 JAR 執行，log 寫在 `.logs/minimarket.log`（不進版控）。

### 與設計稿差異

- 圖示列的房子圖示在設計稿是「總覽」；本版後台首頁就是訂單儀表板，房子改為「回到購物頁」，另加登出。
- 不放「匯出 CSV」（後端沒有此功能）、不做「到貨通知」，售完按鈕顯示「已售完」。
- 「依熱門排序」沒有熱門度資料，改顯示「共 N 項」。
- 商品單位一律「件」（資料沒有包／盒／瓶單位）。
- 金額沿用設計稿「$ 金額」格式。

### 未完成

- axe 自動無障礙檢查未執行；鍵盤只抽查 Tab 焦點順序與抽屜／對話框的 Esc 關閉。
- 人工驗收與合併仍待本人確認。

## 第三輪：商品插圖改為實拍照片（2026-12-08）

本人已核准「全換」。24 張扁平 SVG 全部改為 Unsplash 實拍照片，舊 SVG 已刪除。

### 做了什麼

- 照片：原始 800×800 JPEG 以 cwebp 縮為 600×600 WebP（品質 78、移除中繼資料），放在 `server/src/main/resources/static/products/<slug>.webp`，單張 8–60KB、共約 560KB。攝影者與 Unsplash 頁面列在 [docs/photo-credits.md](../photo-credits.md)。
- 資料：新增 `V5__product_photos.sql`，把既有 `illustration` slug 改寫為 `/products/<slug>.webp`（沒有 slug 的商品維持 null）；不改舊 Migration。`seed-demo.mjs` 直接寫入照片路徑。API 欄位名稱沿用 `illustration`，OpenAPI 補上說明與範例。
- 畫面：store.js 與 AdminController 只接受符合 `/products/<slug>.webp` 的路徑；購物頁商品卡、主打橫幅、購物車、訂單明細（新增縮圖）與後台商品庫存縮圖都改為正方形容器加 `object-fit: cover`。移除不再使用的 `--ac-art`、`--ac-art-img` token 與手機版商品圖高度覆寫。StoreSecurity 開放 `/products/**`，移除 `/illustrations/**`。
- 測試：OpenApiContractTests 改驗證照片路徑；Migration 成功筆數 4 → 5；`test-store-browser.mjs` 檢查視窗內商品照片載入成功且為正方形；`test-admin-browser.mjs` 檢查後台商品庫存縮圖載入成功。
- 文件：README、server/README、docs/design/brand.md（改為「商品照片規則」）、docs/progress.md、CHANGELOG。

### 驗收證據（本機實跑）

| 項目 | 結果 |
| --- | --- |
| `./server/gradlew -p server --offline test bootJar build --no-daemon`（Java 21、含 Testcontainers） | 通過；41 項，14 項需外部資料庫的整合測試依設計略過，改由下一列執行 |
| `npm run test:orders`（專用 `agentcraft_mini_s004_test`） | 39 項全部通過、0 略過（含 V5 Migration 筆數） |
| 8024 重啟 | Flyway 套用 `5 - product photos` 成功；`/api/products` 24 項皆為照片路徑；`/products/*.webp` 回 200、`image/webp` |
| `npm run test:browser`（390／1280px） | 通過，含照片載入與正方形檢查 |
| `node scripts/test-admin-browser.mjs`（qa@test.com 店長、qa-staff@test.com 店員） | 皆通過，含商品庫存照片縮圖 |
| 1440px 淺／深色截圖（購物頁、購物車、訂單明細、後台商品庫存） | 24 張商品卡比例 1.00、無破圖、無 console error、無占位符；存於 Repo 外 |

### 照片貼切度（待本人判斷是否另找）

- 檸檬洗碗精：照片是水槽泡沫與碗盤，沒有洗碗精瓶。
- 蜂蜜綠茶：照片是加薄荷的檸檬飲，看不出綠茶。
- 純芝麻油：金黃色油瓶較像橄欖油，芝麻油應偏深褐。
- 廚房紙巾：有紙巾卷，但前景是藍色清潔噴瓶，搶走主角。
- 釀造醬油：倒醬汁的情境照，可用但非瓶裝商品。
- 海鹽：照片是大塊結晶鹽，與一般細海鹽包裝印象不同。
- 草莓夾心餅：心形果醬餅乾，接近但不是夾心餅。
