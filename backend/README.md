# MiniMarket Ktor 後端骨架

這是透過 Ktor 官方 Project Generator 產生的最小後端，讓開發者先確認工具鏈、HTTP 與測試可執行。尚未提供商品、購物車、資料庫或 Android App 功能。

需 Java 21 工具鏈及網路。於本目錄執行：

```sh
./gradlew test build --no-daemon
java -jar build/libs/minimarket-all.jar -host=127.0.0.1 -port=8013
```

首次執行會下載 Gradle、Kotlin 與依賴；成功後瀏覽 http://127.0.0.1:8013/ 應顯示 Hello, World!，以 Ctrl+C 停止。埠號被占用時改用空閒的本機埠，不終止其他服務。

Ktor 3.6.2 與 Kotlin 2.4.20 明確列在 Gradle 設定；本輪 1 項 HTTP 測試、完整 build 與 JAR 啟動驗證通過。Compose、資料庫及容器驗證尚未完成，詳見 ../docs/adr/framework-initialization.md。

官方來源：https://start.ktor.io、https://ktor.io/docs/server-create-a-new-project.html。
