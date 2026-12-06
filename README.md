# MiniMarket

以 Kotlin／Spring Boot 後端與 Jetpack Compose Android App 為正式方向的購物平台，採 AI Agent 協作及人工驗收。

server/ 為新建的 Spring Boot 官方骨架，操作見 server/README.md。backend/ 保留已驗證的 Ktor 技術試作；spikes 保留購物規則測試，Git 歷史不改寫。Android、商品與訂單功能仍待實作。

最新任務 MINI-S003，選型變更與實測限制見 docs/adr/spring-boot.md；原 MINI-S002 成果維持歷史。開發先讀 AGENTS.md 與共用規範快照，不把骨架視為成熟架構或產品完成。

MINI-S004 已新增後端權威購物車報價核心與 8 項測試；本輪連同既有 3 項價格測試及 bootJar 通過。操作與限制見 server/README.md。商品／訂單 HTTP、資料庫交易及 Android 尚未交付，保持原 Roadmap 與前置驗收。
