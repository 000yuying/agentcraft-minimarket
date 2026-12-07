# MiniMarket

以 Kotlin／Spring Boot 後端與 Jetpack Compose Android App 為正式方向的購物平台，採 AI Agent 協作及人工驗收。

server/ 為新建的 Spring Boot 官方骨架，操作見 server/README.md。backend/ 保留已驗證的 Ktor 技術試作；spikes 保留購物規則測試，Git 歷史不改寫。Android 尚待實作；目前可使用瀏覽器訪客購物頁操作商品、購物車與訂單。

最新任務 MINI-S003，選型變更與實測限制見 docs/adr/spring-boot.md；原 MINI-S002 成果維持歷史。開發先讀 AGENTS.md 與共用規範快照，不把骨架視為成熟架構或產品完成。

MINI-S004 已接上 Spring Boot／PostgreSQL 商品、權威報價、訪客訂單保存及原子扣庫存。操作見 [後端與預覽說明](server/README.md)。本輪真實交易、HTTP、重送及併發測試與桌面／手機購物流程通過；Android、付款、配送及人工驗收未完成，不列為完整 MVP。
