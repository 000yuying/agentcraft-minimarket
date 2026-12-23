# MINI-S041 後端：結帳時庫存不足擋下

日期：2026-12-22；分支：feat/MINI-S041-stock-guard-checkout（基於 develop 5678bf9）。狀態：實作待 Code Review 與人工驗收。只含 Spring Boot 後端；前端畫面另有工單。未 commit、push、開 PR，未改 Portal、state.json 與工單，未新增依賴，未新增 migration。

## 這份紀錄給誰看、在說什麼

給審查者、前端工程師與接手的 Agent：說明「顧客按下送出訂單時，若商品被別人先買走，後端怎麼擋、回什麼」。設計依據為設計稿 `MMCheckoutGuard`（MM-17）與 `MMCartDrawer`（「商品保留到結帳完成，不另外預扣庫存」）。

## 先核對既有實作（核對結果）

既有 `OrderService.create` 在同一個交易內已做到：

1. 依商品識別（id）排序後 `SELECT … FOR UPDATE` 鎖定商品列，避免兩張購物車反向加鎖造成死結。
2. 鎖定後檢查庫存，不足就丟 `OrderConflict` 回 409，整張訂單不成立、不扣任何庫存。
3. 扣庫存用 `UPDATE … SET stock=stock-? WHERE id=? AND stock>=?`，資料庫另有 `CHECK (stock >= 0)` 兜底。
4. 同一個 `Idempotency-Key` 重送回原訂單，不重複扣庫存。

先只加測試、不改程式時跑新整合測試（真實 PostgreSQL）：20 執行緒搶 5 件、16 執行緒反向順序搶兩種商品、重送衝突三項**通過**，證明既有程式不會超賣也不會死結；兩項「回應要列出不足品項」**失敗**（409 只有 `{"error":"商品庫存不足，請重新報價"}`）。

落差：前端無法得知「哪一樣不夠、還剩幾件」，做不出設計稿的「你要 3 罐，目前只剩 1 罐／改成 1 罐」。本任務補的就是這一塊。

## 修改內容

- `POST /api/orders` 庫存不足時仍回 409，回應改為：

  ```json
  {"error":"有 1 樣商品庫存不足，請調整數量後再送出","code":"INSUFFICIENT_STOCK",
   "shortages":[{"productId":92001,"name":"測試烏龍茶","requested":6,"available":5}]}
  ```

  `shortages` 依商品識別遞增、只列不足的品項；`available` 是鎖定商品列當下的實際庫存，0 代表售完。保留 `error` 欄位，現有 `store.js` 讀 `data.error` 不受影響（顯示文字由「商品庫存不足，請重新報價」改為上列新句子）。
- 同鍵不同內容的重送衝突仍是 409 `{"error":…}`，**沒有** `code`，前端可用 `code` 區分兩種 409。
- OpenAPI（`postman/specs/minimarket.json`，只追加）：`/api/orders` 409 補上 `content`（`anyOf` StockShortageError／Error），新增 `Error`、`StockShortage`、`StockShortageError` 三個 schema。

## 檔案清單

| 檔案 | 異動 |
| --- | --- |
| server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderService.kt | 最小範圍：`OrderConflict` 加 `open`；新增 `StockShortage`、`StockShortageConflict`（繼承 `OrderConflict`，既有 `catch (OrderConflict)` 與測試不受影響）；原本一行庫存判斷換成產生不足清單（4 行）。 |
| server/src/main/kotlin/tw/agentcraft/minimarket/orders/OrderController.kt | 新增 3 行例外處理，回傳 `code` 與 `shortages`。 |
| postman/specs/minimarket.json | 只追加，見上。 |
| server/src/test/kotlin/tw/agentcraft/minimarket/orders/StockGuardIntegrationTests.kt | 新增，PostgreSQL 整合測試 5 項（含多執行緒）。 |
| server/src/test/kotlin/tw/agentcraft/minimarket/orders/StockShortageContractTests.kt | 新增，MVC 409 回應形狀與 OpenAPI 必填欄位一致。 |
| docs/ai/MINI-S041.md、docs/progress.md | 本紀錄；progress 只追加。 |

未修改 StoreSecurity.kt、CartQuote.kt、migration（未用到 V9）。

## 驗證（實際執行）

測試資料庫為臨時 `postgres:18.3-alpine` 容器（隨機密碼、隨機本機埠、資料庫 `agentcraft_mini_s004_test`），測完已移除；Java 為 Temurin 21。

| 指令 | 結果 |
| --- | --- |
| 改程式前：`./gradlew --offline test -PexternalDatabase --tests '*StockGuardIntegrationTests'` | 5 項中 3 項通過（併發不超賣、不死結、重送衝突）、2 項失敗（缺不足品項），符合預期 |
| `MINI_DATABASE_URL=postgresql://postgres:<隨機>@127.0.0.1:<埠>/agentcraft_mini_s004_test npm run test:orders` | BUILD SUCCESSFUL；65 項、0 失敗、2 略過（DemoResetIntegrationTests 既有條件略過） |
| 同上僅 StockGuard，`--rerun` 連跑 3 次 | 3 次皆 5/5 通過 |
| `./server/gradlew -p server --offline test build --no-daemon` | BUILD SUCCESSFUL；67 項、0 失敗、22 略過（需外部資料庫的測試） |
| `node scripts/check-standard.mjs` | 工程規範引用 0.2.1：一致 |
| `node workspace-packages/engineering-standard/scripts/check.mjs` | 結束碼 0 |

多執行緒測試內容：
- 庫存 5 件、20 執行緒用柵欄同時各買 1 件 → 恰 5 筆 201、15 筆 409，庫存 0、訂單明細售出 5。
- 兩種商品各 10 件、16 執行緒一半寫「餅乾→堅果」一半「堅果→餅乾」→ 無 5xx（無死結）、10 筆 201、6 筆 409，兩商品庫存皆 0、售出各 10。

未執行：Postman CLI（`npm run test:postman`）、瀏覽器測試、正式環境驗證。

## 落差與未完成

1. **報價 API 與規格不一致（既有）**：OpenAPI 寫 `/api/cart/quote` 庫存不足回 409，實作 `quoteCart` 用 `require` 回 400「商品庫存不足」且不列品項。本任務未改，見待決定第 3 項。
2. **規格把 409 也列在 `GET /api/products`（既有）**：該端點實際不會回 409，屬既有文件雜訊，未改。
3. 錯誤訊息文字改變；`store.js` 會直接顯示新句子，前端工單應改用 `shortages` 呈現設計稿逐項提示。
4. 設計稿 MM-19 的「同一張購物車 10 分鐘內再次送出攔下」不在本工單範圍；目前只有 `Idempotency-Key` 冪等。
5. 庫存不足不寫稽核紀錄或通知店長（設計稿有「貨到通知」入口），未實作。

## 待決定（附建議）

1. **部分商品不足時整單拒絕或部分成立**：建議維持「整單拒絕、全部不扣庫存」（現況）。理由：設計稿 MMCheckoutGuard 寫「訂單還沒送出」並讓顧客自己改數量或移除；部分成立會造成付款金額與顧客預期不同、退款流程更複雜。
2. **保留庫存多久**：建議「不預扣、送單當下才鎖定扣除」（現況），與購物車抽屜文案「商品保留到結帳完成，不另外預扣庫存」一致。若日後串接第三方金流需等待付款，再另開工單評估「待付款保留 N 分鐘」與逾時釋放（需新 migration，屆時從 V9 起編）。
3. **報價 API 庫存不足的回應**：建議改成與下單一致的 409＋`shortages`，讓購物車頁在送單前就能顯示「只剩 N 件」；這會把現有 400 改為 409，屬契約變更，需確認後另開工單或併入本單。
4. **`error` 訊息與欄位命名**：建議前端以 `code`／`shortages` 為準，`error` 僅作後備顯示；若要改句子或改用 RFC 9457（Problem Details）格式，請一併決定。
