# MINI-S045 後端：重複送出訂單防止（下單冪等鍵）

日期：2026-12-22；分支：feat/MINI-S045-duplicate-order-guard。狀態：待 Code Review／人工驗收。未 commit、push 或開 PR；未改 Portal。

## 核對結果：既有機制已具備

`POST /api/orders` 自 MINI-S004 起就要求 `Idempotency-Key`（UUID）。`OrderService.create` 在交易內取 PostgreSQL advisory lock（同識別序列化，列尚不存在時也有效），再查 `guest_orders.request_key`（V2，UNIQUE）：相同購物車內容（依商品排序後的指紋）回原訂單、不同內容回 409；`request_key` 唯一約束為最後防線。因此「單一識別不會重複建單」本來就成立，本任務沒有改動任何主程式、沒有 migration。

## 本任務補的證據（只加測試與契約說明）

新增 `server/src/test/kotlin/tw/agentcraft/minimarket/orders/IdempotencyIntegrationTests.kt`（真實 HTTP＋PostgreSQL，7 項）：
- 20 條執行緒同識別同時送：全 201、回應相同，只 1 筆訂單、1 筆明細、庫存只扣 1。
- 同識別同時送兩種內容：只有一種成立，其餘 409，只 1 筆訂單，庫存與成立數量一致。
- 5 個不同識別各 3 次同時重送：恰 5 筆、庫存扣 5。
- 原訂單成立後庫存售完，同識別重送仍回原訂單；新識別才回 409。
- 首次庫存不足（409）不佔用識別，補貨後同識別可成立。
- 缺少或非 UUID 的識別回 400，不建單、不扣庫存。
- 明細順序不同但內容相同視為同一購物車。

`postman/specs/minimarket.json`：僅在 Idempotency-Key 參數追加 description（重送行為、400／409、目前無有效期限）。

## 與設計稿 MM-19 的落差

設計稿（MMCheckoutGuard）要求：(1) 送出後按鈕鎖定（前端，另有工單）；(2)「同一張購物車 10 分鐘內再次送出會被攔下」並回報「剛剛已送出的那筆訂單」，且提供「我確定要再下一筆」。這是依內容、跨識別的重複偵測，現況沒有，亦不是 Idempotency-Key 能涵蓋的（使用者重新整理後會產生新識別）。其他落差：重送與首次同為 201，客戶端無法分辨；識別永久保存、無期限；示範重置清除訂單後識別可重用。

## 待決定（附建議）
1. 識別有效期限：建議維持永久（隨訂單保存，無額外清理、最安全）；若要期限，建議 24 小時並以 created_at 判斷，過期視為新訂單需另備清理策略。
2. 同識別不同內容：建議維持 409（現況，符合業界慣例）。
3. 依內容的 10 分鐘重複攔截：訪客訂單沒有使用者身分，若以購物車內容全站比對會誤擋不同顧客。建議待有顧客識別（帳號／手機／客戶端憑證）後另開工單，409 回應附原訂單編號，並加 `confirmDuplicate` 旗標對應「我確定要再下一筆」；若採 IP 比對須先評估共用網路誤擋。若做，migration 從 V10 起（本任務未使用 V10）。
4. 重送是否改回 200 或加 `Idempotent-Replayed: true` 標頭：建議加標頭、維持 201（現有前端與測試相容）。此需改 OrderController／OrderService（已被 #25～#31 改動），故未動。

## 驗證
見 docs/progress.md MINI-S045 區塊與回報；Gradle 離線 test build 與外部 PostgreSQL 18.3 的 test:orders 皆 BUILD SUCCESSFUL，check-standard 一致。npm run test:postman 未完成（逾時中止），不宣稱通過。
