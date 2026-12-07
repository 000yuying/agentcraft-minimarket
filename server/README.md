# MiniMarket Spring Boot 後端

用途：在商品與訂單功能開發前驗證 Kotlin 後端、安全預設、資料庫與建置。需 Java 21、可連線的 Docker（整合測試）及網路。

在本目錄執行 ./gradlew test bootJar --no-daemon，使用 Testcontainers 的合成 PostgreSQL；純單元與打包可執行 ./gradlew test -PunitOnly bootJar --no-daemon，後者不等於整合測試通過。

啟動 JAR 前透過程序環境設定 DATABASE_URL（JDBC PostgreSQL URL）、DATABASE_USERNAME、DATABASE_PASSWORD，再執行 java -jar build/libs/minimarket-0.0.1-SNAPSHOT.jar。Migration 會在啟動時執行，只能使用自己的開發資料庫；不要提交帳密。/actuator/health 是健康查詢，其餘尚無正式產品 API，匿名存取受 Spring Security 限制。

正式版本與取捨見 ../docs/adr/spring-boot.md；Ktor 保留於 ../backend 作歷史試作。Android 尚未初始化，這不是已完成的購物平台。
