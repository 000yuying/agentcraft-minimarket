# MINI-S020 前端改版：小店首頁與 CIS 套用

這份紀錄供本人與接手者審查、重跑測試及驗收使用。

- 目標：依本人核准的高保真畫板（`docs/design/hifi/MiniMarket*.dc.html`）與 CIS1～4，把購物首頁改成巷口小店風格，套用遮陽棚標誌、陶土紅色系與 Fraunces 字標；保留購物車、下單、查單與後台功能及 API。
- 規格：[MINI-S020 前端改版規格](../design/MINI-S020-frontend-redesign.md)。
- 分支：`feat/MINI-S020-frontend-redesign`；基準：`origin/develop`（d5362c5）。
- 狀態：規格已提交；實作進行中（由 Codex CLI 依規格實作，再由規劃 AI 檢查）。
- 依賴：既有 Spring Boot 靜態頁、`/api/products` 等 API、Playwright 瀏覽器測試（需本機資料庫）。

## 設計決定

- 預設淺色，提供淺色／深色／跟隨系統三段手動切換。
- 字標：用 `fonttools` 把 Fraunces 600（SIL OFL 1.1）的「MiniMarket」外框化成 SVG 路徑（字距 -0.03em，座標取整數），存為 `server/src/main/resources/static/brand/minimarket-wordmark.svg`；網站不載入任何字型檔。
- 內文沿用本機字體堆疊（Noto Sans TC 優先），價格用表格數字，不用 Inter。
- 對比度以 `python3 docs/design/tools/MINI-S020-contrast.py` 實算，結果寫在規格 4.3；輸入框外框、成功綠、危險紅三處因對比或辨識度與畫板不同。
- 查單沿用訂單識別碼，不做畫板上的「手機末三碼」（API 不支援）。

## 實際執行的指令與結果

- `git worktree add ... -b feat/MINI-S020-frontend-redesign origin/develop`：建立獨立工作目錄。
- `python3 docs/design/tools/MINI-S020-contrast.py`：全部一般文字組合 ≥ 4.5:1，非文字元件 ≥ 3:1。
- 以 Playwright 截圖核對外框化字標顯示正常。
- 實作與測試結果：待實作 Commit 補上。
