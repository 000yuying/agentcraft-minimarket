# 變更紀錄

## 尚未發布

- MINI-S007：本機入口統一 APP_PORT，新增 .env.example 與原生環境檔讀取；Spring Boot、健康檢查、瀏覽器及 Postman 網址共用設定，舊 MINI_PREVIEW_PORT 暫時相容並提示淘汰。新增設定測試，實際服務驗證仍待沙箱外執行。

- MINI-S006：依核准設計稿改版購物頁（分類、搜尋、主打橫幅、商品格、購物車抽屜）與店長訂單後台（摘要卡、近 14 天長條圖、狀態分頁與分頁、登入頁）；主色改為 #0A6E8F。Gradle、資料庫整合與瀏覽器測試已在本機通過，待人工驗收。
- MINI-S006：24 張扁平 SVG 商品插圖全部換成 Unsplash 實拍照片（600×600 WebP，共約 560KB）；新增 V5 Migration 把 illustration 改為照片路徑，seed 同步；購物頁、主打橫幅、購物車、訂單明細與後台商品庫存縮圖統一正方形 `object-fit: cover`；新增 docs/photo-credits.md 授權紀錄，刪除舊 SVG。

- MINI-S001：建立獨立私人 Repository 與協作入口；產品完成度以進度文件為準。

STD-S005：同步能力證據及人工驗收規範；未增加產品功能或部署。

## MINI-S004（待審）

新增後端權威購物車報價核心與 8 項測試，以目錄價格及庫存驗證品項與數量；不接受 App 總價，也不把報價當成訂單完成。Android、真實資料庫與 HTTP 整合待接續。
