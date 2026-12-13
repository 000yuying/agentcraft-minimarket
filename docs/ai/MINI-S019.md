---
task: MINI-S019
branch: feat/MINI-S019-screenshots
status: review
updated: 2026-12-13
completed:
  - 重拍 README 截圖 docs/images/store.png 與 docs/images/admin-orders.png（1440×900、淺色主題），呈現 MINI-S017 改版後的介面
  - README「三、目前狀態與限制」中「截圖早於 MINI-S017」的說明改為已重拍
  - 另產出 Portal 用的作品集圖片 3 張與預覽影片 1 支（放在 Repo 外的暫存目錄，交由 Portal 任務另行套用）
remaining:
  - Portal 的 minimarket-1～3.jpg 與 minimarket-preview.mp4 需由 Portal 任務替換，本任務不修改 Portal Repo
verification:
  passed:
    - 本機以 npm run dev:store 啟動（APP_PORT=8148、獨立 PostgreSQL 18 容器），自動載入示範資料 6 分類、24 商品、40 筆訂單
    - Playwright 截圖與錄影過程無頁面錯誤、無 4xx／5xx 回應（示範模式未開啟時 GET /api/demo 回 404 屬預期）
    - 逐張檢視輸出：淺色主題、無真實資料、無錯誤訊息
    - node scripts/check-standard.mjs
    - git diff --check
    - gitleaks（origin/develop..HEAD）
  not_run:
    - 產品測試（本任務只換圖片與文件，未修改程式）
blockers: []
next_action: 本人審查 PR 後決定是否合併；Portal 另開任務替換作品集素材
---

# MINI-S019：MINI-S017 改版後重拍截圖與預覽影片

## 問題

MINI-S017 調整了配色與介面（品牌色改為紅褐、主打區淡底、商品卡按鈕改為外框樣式、頁首新增「查訂單」），README 與 Portal 的截圖仍是改版前的畫面，MINI-S018 只在 README 註明截圖過時。

## 做法

- 從 develop 建立獨立 worktree，建置 bootJar 後以 `npm run dev:store` 在 8148 埠啟動（8140 已被其他服務使用，未停止它）；資料庫使用本任務專用的 PostgreSQL 容器，資料庫名稱為腳本白名單內的本機預覽名稱，啟動時自動載入 `seed-demo` 示範資料。
- 後台以 `./scripts/create-account.sh --seed-demo` 建立示範店長 `manager@test.com`，密碼為隨機值、只存在本機環境變數，未寫入任何檔案。
- 以 Playwright 固定 `colorScheme: light` 拍攝：
  - README：購物頁、店長訂單後台，1440×900、deviceScaleFactor 1。
  - Portal 素材：購物頁 1200×750 @2x；後台統計卡＋近 14 天圖表、訂單列表兩個區塊以 1310 寬 @2x 裁切，寬度 2400 px，轉 JPEG 品質 80。
  - 預覽影片：1200×750 錄製「加入兩項商品 → 開啟購物車 → 增加數量（伺服器重新報價）→ 關閉」，縮為 960×600、20 fps、H.264 yuv420p、無音軌、faststart、移除中繼資料，約 8.6 秒。
- 未建立任何訂單；商品照片為既有授權素材（見 [商品照片授權紀錄](../photo-credits.md)）。

## 限制

- 示範訂單的日期與統計數字依拍攝當天（2026-12-13）產生，與舊圖不同屬正常。
- 未拍深色主題與手機版畫面。
- Portal 素材未放入本 Repo，需 Portal 任務另行替換與驗收。
