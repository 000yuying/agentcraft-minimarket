# MINI-S015 商品分類備援圖交接

這份紀錄供本人與接手的規劃 AI 審查、重跑測試及驗收使用。

- 目標／範圍：商品缺圖或載入失敗時顯示分類 SVG 與「商品圖片準備中」，補商品名稱 alt，保留固定比例及 lazy 載入。
- 分支：`feat/MINI-S015-product-image`；模式 B；狀態：實作完成，待審查與實機驗證。
- 依賴：既有商店原生 JavaScript／CSS、商品 API 的 category 與 illustration。
- 驗收條件：無圖片與載入失敗均出現分類圖示及文字；390px 無橫向捲軸、既有觸控目標至少 44px、輔助文字至少 12px。
- 實際證據：Node 10 項測試通過、語法與兩項規範檢查通過；Gradle 未進入編譯。未執行瀏覽器驗收。
- 限制／下一步：由規劃 AI 於沙箱外重跑離線 Gradle、390px 瀏覽器與載入失敗驗證；本人審查後決定是否提交。未 commit、push、合併或發布。
- Portal 全域進度：位於本工作目錄可寫範圍外，未修改；請接手者同步本紀錄的狀態與限制。

## 原因查證

`/api/products` 的商品資料由 `OrderService.products()` 直接查詢資料庫的 `category`、`illustration`，前端只接受 `/products/[a-z0-9-]+.webp`。

seed 中海鹽（60018）為 `/products/sea-salt.webp`、純芝麻油（60020）為 `/products/sesame-oil.webp`；檔案皆存在，`file` 識別為 600×600 WebP。因此本分支的 seed 並非缺網址，也沒有對應檔案缺失證據。未連線現場資料庫、未啟動網站，無法確認檢查報告所見空白究竟是舊資料未填 illustration、網址不符合白名單、部署資產遺漏或實際載入失敗；不推定任一項為已證實根因。

已確認前端缺陷：原本無合法網址或 error 事件只顯示 aria-hidden 的「□」，沒有分類圖示與備援說明，照片 alt 也是空字串；原本亦未檢查綁定事件前已完成的載入失敗。此次修補上述可確認的備援缺口，不改 seed 或資料庫。

## 變更檔案與設計決定

- `server/src/main/resources/static/store.js`：沿用共用圖片函式，六種分類使用自製 SVG，未知分類用盒子；缺網址直接顯示備援，有網址先隱藏備援，error 或 complete 且 naturalWidth 為零時顯示。圖片商品名稱經 HTML 跳脫，保留 600×600、lazy 與 async。
- `server/src/main/resources/static/store.css`：沿用既有 muted 色與字型、正方形圖片區，備援置中且文字 12px；縮圖用較小圖示並換行，避免撐開容器。不新增互動控制項，既有按鈕尺寸未變。
- `scripts/test-product-images.mjs`：Node 內建測試執行實際圖片函式，以最小 DOM 替身測無圖片、不合法網址、分類差異、alt 跳脫與 lazy、error 及事件綁定前的失敗。這不是瀏覽器渲染測試。
- `docs/progress.md`、本報告：任務登記與交接。

未修改頁首、後台登入或 `/api/demo`。沒有下載外部圖片或新增套件。

## 實際執行的指令與結果

- `file server/src/main/resources/static/products/{sea-salt,sesame-oil}.webp`：兩張皆為 600×600 WebP。
- `node --test scripts/test-product-images.mjs scripts/test-local-env.mjs scripts/test-demo-account.mjs`：10 項通過（本次圖片 4 項、既有 6 項）。只檢視摘要與失敗項目。
- `node --check server/src/main/resources/static/store.js`：通過。原生 JavaScript 無獨立 typecheck 指令或 TypeScript 設定；語法檢查不能視為型別檢查。
- `node scripts/check-standard.mjs`：0.2.1 引用一致。
- `node workspace-packages/engineering-standard/scripts/check.mjs`：內容與格式通過。上述兩項不代表全部架構或靜態分析通過。
- `JAVA_HOME=<本機 Java 21> ./server/gradlew -p server --offline test -PunitOnly build --no-daemon`：失敗，wrapper 的 zip.lck 遭沙箱拒絕，未編譯。申請使用沙箱外既有快取遭自動核准流程拒絕，停止嘗試；沒有下載依賴。前端不需獨立 build，靜態檔由 Spring Boot 打包。
- `git diff --stat`：先確認程式變更範圍，再閱讀程式差異。
- `git diff --check`：通過。

## 沒跑的項目與原因

依模式 B 不執行瀏覽器／E2E、截圖、需資料庫的整合測試。390px 實際是否無橫向捲軸、縮圖文字顯示與觸控尺寸仍待規劃 AI 驗證；本次只靜態確認備援可換行、沿用固定容器且未新增按鈕。後端單元與 build 受上述沙箱權限阻擋，不能宣稱通過。

## 待本人決定

- 是否以本次分類備援作為缺圖正式呈現方式，並完成實機驗收。
- 若要確認海鹽、純芝麻油現場空白的唯一原因，需在原檢查環境核對 API illustration 值與圖片請求狀態；本任務未重設資料或替換照片。

## 建議 commit 訊息

```text
fix(MINI-S015): 商品缺圖時顯示分類備援圖示與說明

原因：缺圖或載入失敗時只有方框，缺少清楚的替代內容。

修改：加入分類 SVG 與商品圖片準備中文字，補上商品名稱 alt，保留固定比例與延遲載入。

測試：Node 10 項、JavaScript 語法、兩項規範與差異格式檢查通過；Gradle 受沙箱限制，瀏覽器與資料庫驗證待執行。
```
