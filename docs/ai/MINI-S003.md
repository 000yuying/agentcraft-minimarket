# MINI-S003：Spring Boot 正式後端初始化

目的：依最新人工指定建立正式 Kotlin 後端，保留 Ktor 試作、測試與 Git 歷史。分支：feat/MINI-S003-spring-boot。

官方 Spring Boot 4.2.0／Kotlin 2.4.21／Gradle 9.9.3 已建立，Java 21 編譯、3 項純價格規則測試及 bootJar 通過；版本目錄與 Gradle 依賴鎖已產生。Docker daemon 在沙箱內外均未於 12 秒回應，Testcontainers 的資料庫／HTTP 整合測試未完成，不宣稱通過。

官方 Initializr 骨架位於 server；包含 Security、MVC、JPA、Flyway、PostgreSQL、Actuator 及 Testcontainers。catalog/domain 的價格規則與 HTTP／資料庫獨立；目前尚無商品 API、Android 或完整訂單流程。整合測試及 CI 都保留，沒有因 Docker 未回應而移除。詳見 ../adr/spring-boot.md 與 server/README.md。
