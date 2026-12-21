# MINI-S023 後端：結帳（免註冊）

日期：2026-12-21；分支：feat/MINI-S023-guest-checkout-backend。狀態：實作與自動測試完成，未提交、未人工驗收。

## 這是什麼

讓訪客不用註冊，就能在送出訂單前看到取貨方式、運費、優惠碼折抵與總額。只做試算：不建立訂單、不扣庫存、不收款，也不接收任何個資。

## API

| 路徑 | 用途 |
| --- | --- |
| `GET /api/checkout/options` | 三種取貨方式（`STORE_PICKUP`、`CONVENIENCE_STORE`、`HOME_DELIVERY`）的可用性、運費，以及免運門檻 |
| `POST /api/checkout/quote` | 送 `lines`、`shippingMethod`、選填 `couponCode`，回小計、運費、折扣、總額 |

失敗情境：購物車或欄位不合法、庫存不足、優惠碼無效或未達門檻回 400；取貨方式未開放回 409；超過寫入限流回 429（與其他寫入請求共用每個 IP 每分鐘 60 次）。契約見 [OpenAPI](../../postman/specs/minimarket.json)。

## 設定

金額屬店家決定，預設不設定。設定鍵前綴為 `minimarket.checkout.`：

| 鍵 | 預設 | 未設定時 |
| --- | --- | --- |
| `store-pickup-fee` | 0 | 到店自取免運費 |
| `convenience-store-fee` | 無 | 超商取貨不可選 |
| `home-delivery-fee` | 無 | 宅配不可選 |
| `free-shipping-threshold` | 無 | 沒有免運 |
| `coupons[n].code`、`.amount`、`.min-spend` | 空清單 | 任何優惠碼都無效 |

因此合併後示範站只有到店自取可選。`deploy/compose.yaml` 目前沒有傳入任何 `MINIMARKET_CHECKOUT_*` 環境變數，決定金額後要一併補上。本次沒有改部署設定，也沒有用環境變數實際啟動驗證過設定綁定（測試以 Spring 屬性注入）。

## 計算規則（待本人確認）

- 免運門檻看折扣前的商品小計，沿用結帳設計稿的算法，適用所有收費的取貨方式。
- 優惠碼只支援折固定金額，折扣最多折到商品小計歸零，不折抵運費；不分大小寫，一次一個。

## 測試

- `./server/gradlew -p server --offline test build --no-daemon`（Java 21）：66 項，0 失敗；17 項需外部資料庫而略過。
- 用完即刪的 PostgreSQL 18.3 容器上執行 `npm run test:orders`（含示範重置測試）：64 項，0 失敗、0 略過（此模式排除 `MiniMarketApplicationTests` 2 項）。
- 本任務新增 `CheckoutPricingTests` 7 項、`CheckoutApiTests` 3 項（經正式安全設定匿名呼叫，目錄以 mock 提供）。
- 共用規範兩項檢查一致。未執行瀏覽器、Postman 測試（本次無畫面變更）。

## 未完成與落差

- `POST /api/orders` 沒有改：訂單仍只有商品總額，不含取貨方式、運費、折扣；聯絡資料、付款、發票也未保存。
- 優惠碼的期間、總量、每人次數、打折與免運券屬 MINI-S035。設計稿的 WELCOME50 限新會員首購，訪客結帳無法判定身分。
- 庫存不足只回文字訊息，沒有設計稿要的品項與剩餘數量。
- 設計稿運費互相矛盾：結帳頁宅配 100 元，首頁頁尾寫未滿酌收 80 元。
- 既有 OpenAPI 寫 `/api/cart/quote` 庫存不足回 409，實作回 400；本次未改，新端點依實作寫 400。

## 下一步

本人決定運費、免運門檻、優惠規則與下單範圍後，MINI-S024 依此契約接畫面。回復方式：移除 `checkout` 套件、`StoreSecurity` 兩處路徑與 OpenAPI 兩個端點；沒有 Migration。

## 派工者驗收（2026-12-21）

gradle test build 與規範檢查通過（需外部資料庫的案例在此略過；實作時另以臨時資料庫跑 test:orders 64 項通過）。未驗證：Postman 與實際環境變數啟動。
