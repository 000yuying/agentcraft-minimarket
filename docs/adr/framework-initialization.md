# MINI-S002：主要框架初始化決策

用途：讓接手者了解本次採用方向、如何確認版本，以及哪些驗收尚未完成。日期：2026-12-05。

## 人工指定與歷史關係
使用 Ktor 官方 CLI 0.5.3 與官方 Project Generator 產生 backend；產生器原預設 3.6.1，本輪依官方最新穩定發布更新為 3.6.2。
本決策取代先前「候選框架排序」；舊試作與待選型紀錄保留為歷史，不再代表目前授權。未因 Beta 改用其他框架。

## 實際版本與來源
Ktor 3.6.2、Kotlin 2.4.20、Gradle 9.5.1、JVM 21 工具鏈。官方來源：[安裝與發布文件](https://ktor.io/docs/releases.html)。版本鎖由既有 composer.lock、backend/go.mod／go.sum、Cargo.lock、Gradle 版本目錄或 requirements.lock.txt 追溯，依專案實際檔案為準。

## 本機證據
Gradle test build 通過，1 項 HTTP feature 測試與可執行 JAR 已產生；指定 8013 埠啟動後 / HTTP 200。原 8080 埠被其他服務使用，未終止該服務。
只使用合成資料；PostgreSQL 18.3-alpine 驗證容器限本機 loopback 連線，非正式部署。

## 限制與下一步
Jetpack Compose Android、資料庫與 Migration、容器映像仍待驗證，不把 JVM 後端成功等同 Android App 完成。
Go／Rust 首次官方初始化在連結或產生 archive 時遭遇 No space left on device；清理本輪暫存快取後重跑成功，未以此作為變更框架的理由。此機磁碟剩餘空間偏低，安裝 Android SDK 或建置其他大型產物前需先確認容量。
不合併待審分支、不發布或公開 Repository；CI Workflow 存在不等於目前 Commit 的遠端執行已通過。

## 授權與依賴追溯
Ktor 為 Apache-2.0（官方 GitHub license API 已核對）；Kotlin 官方授權原文須隨工具鏈版本另核對，不由 Ktor 授權推定所有依賴。Gradle 版本目錄明確鎖定 Ktor 3.6.2、Kotlin 2.4.20；Java 工具鏈指定 21。
