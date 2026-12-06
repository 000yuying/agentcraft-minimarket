# MiniMarket Spring Boot 後端

用途：在商品與訂單功能開發前驗證 Kotlin 後端、安全預設、資料庫與建置。需 Java 21、可連線的 Docker（整合測試）及網路。

在本目錄執行 ./gradlew test bootJar --no-daemon，使用 Testcontainers 的合成 PostgreSQL；純單元與打包可執行 ./gradlew test -PunitOnly bootJar --no-daemon，後者不等於整合測試通過。

啟動 JAR 前透過程序環境設定 DATABASE_URL（JDBC PostgreSQL URL）、DATABASE_USERNAME、DATABASE_PASSWORD，再執行 java -jar build/libs/minimarket-0.0.1-SNAPSHOT.jar。Migration 會在啟動時執行，只能使用自己的開發資料庫；不要提交帳密。/actuator/health 是健康查詢，其餘尚無正式產品 API，匿名存取受 Spring Security 限制。

正式版本與取捨見 ../docs/adr/spring-boot.md；Ktor 保留於 ../backend 作歷史試作。Android 尚未初始化，這不是已完成的購物平台。

## MINI-S004：後端權威購物車報價核心

已新增 cart/domain/CartQuote.kt，供後續 Android 與 API 整合使用。這是可單獨測試的後端業務核心，尚未公開成 HTTP 端點。輸入購物車只提供商品識別及數量，單價與庫存從本次後端目錄取得，不接受 App 傳入總價。每次重新報價使用當次目錄，前次報價不自動成為訂單承諾。

`quoteCart` 驗證空購物車、重複商品、未知／非正商品識別、非正數量、目錄價格／庫存及庫存不足；單次最多 100 種商品，以 BigDecimal 保留十進位精度。成功回傳各商品快照、小計與總額，**不扣庫存**；正式提交訂單仍須在資料庫交易內重新驗證並扣庫存，不能直接信任報價快照。

在本目錄執行 `./gradlew test -PunitOnly bootJar --no-daemon`：本輪新增 8 項 CartQuoteTests 與既有 3 項 PricingTests 通過，正式 bootJar 成功。尚未跑本輪 PostgreSQL／HTTP 整合，沒有新增可用產品網址、Android 畫面或截圖。下一步依 MINI-S003／ERP-S003 原前置驗收，接上商品目錄查詢、訂單交易與 Jetpack Compose；不以純規則通過宣稱 MVP 完成。
