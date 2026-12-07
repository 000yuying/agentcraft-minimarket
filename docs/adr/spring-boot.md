# MINI-S003：正式後端改採 Spring Boot

目的：依使用者最新正式指定，使用 Kotlin／Spring Boot 展示 REST、安全性、資料持久化與觀測的完整工程歷程。server 為正式後端方向，原 backend 的 Ktor 程式、測試、JAR 與 Git 歷史保留作技術試作；不重新初始化 Repository。

官方來源為 https://spring.io/projects/spring-boot/、https://docs.spring.io/spring-boot/system-requirements.html 與 https://start.spring.io/。本輪官方產生器使用 Spring Boot 4.2.0、Kotlin 2.4.21、Gradle 9.9.3、Java 21。框架與 Kotlin 採 Apache-2.0，所有間接依賴以 Gradle 鎖檔追溯，不統稱同一授權。

產生器 metadata 的舊格式 4.2.0.RELEASE 參數曾回傳 HTTP 500；改用發布版名稱 4.2.0 取得官方骨架，沒有改用其他後端。保留官方依賴組合：MVC、Security、Data JPA、Flyway、PostgreSQL、Actuator／Micrometer 與 Testcontainers。MockK、Spring Modulith／ArchUnit 尚未導入。

採功能模組化起點，價格計算位於 catalog/domain，只有 BigDecimal 與輸入規則，不依賴 HTTP／Spring／資料庫。Migration 先建立 products；尚未提供商品或訂單 API，不宣稱完成產品功能。

整合測試使用固定 postgres:18.3-alpine，驗證 Migration、交易回復、健康 HTTP 與匿名存取限制；Docker daemon 本輪沙箱內外查詢均超過 12 秒，整合測試未能完成。未重啟 Docker，未把等待視為通過。測試任務設四分鐘上限，HTTP 具逾時。純單元測試與打包另以 unitOnly 執行；最終結果見任務交接與目標 SHA 的 CI。

Android 只以 Jetpack Compose 為第一階段，Room／MVVM 等尚未初始化；不引入 KMP 或 Compose Multiplatform。後端正式價格與庫存驗證將由後端負責，不能直接信任 App 計算結果。
