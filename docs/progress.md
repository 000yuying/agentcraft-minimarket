> 本文件保留不同工作階段的歷史。正式技術方向已由人工指定；較早「尚未選型」或工具缺少敘述不代表目前狀態。最新證據以對應 ADR、鎖檔及 Portal 工程盤點的時間／SHA 為準。

# 專案進度

任務：MINI-S001；日期：2026-12-05。

本階段建立獨立 Git 與私人遠端，分支使用 main、develop、feat/*、fix/*、hotfix/*。框架、產品功能、部署尚未驗收。

## Repository 初始化驗收
MINI-S001：本機與私人遠端、main／develop 已建立並核對一致。分支保護受帳號方案限制；產品功能、框架與部署不列為完成。詳細 SHA 與待辦見 docs/ai/MINI-S001.md。

## 第二階段：MINI-S002
Java 23.0.2 可用，但 Kotlin CLI 未安裝，Compose／Ktor 尚未驗證；購物規則試作 2 項測試通過。
需求與暫定架構、重跑方式見 [任務紀錄](ai/MINI-S002.md)。尚未完成正式產品或框架核准。

## MINI-S002 主要框架指定後的實作
Ktor 3.6.2、Kotlin 2.4.20、Gradle 9.5.1、JVM 21 工具鏈。Gradle test build 通過，1 項 HTTP feature 測試與可執行 JAR 已產生；指定 8013 埠啟動後 / HTTP 200。原 8080 埠被其他服務使用，未終止該服務。
Jetpack Compose Android、資料庫與 Migration、容器映像仍待驗證，不把 JVM 後端成功等同 Android App 完成。
詳細決策與限制見 [框架初始化 ADR](adr/framework-initialization.md)。先前待選型內容保留作歷史，本次指定已生效。

## STD-S004：共用品質規範引用
新增 0.2.0 待審快照、版本鎖、Agent 閱讀入口與規範一致性 CI。保留原有試作及 Git 歷史，不把引用文件等同產品架構完成；本專案尚未導入的架構／靜態／覆蓋率檢查仍標為未執行。

## MINI-S003：正式 Spring Boot 後端
官方 Spring Boot 4.2.0／Kotlin 2.4.21／Gradle 9.9.3 已建立，Java 21 編譯、3 項純價格規則測試及 bootJar 通過；版本目錄與 Gradle 依賴鎖已產生。Docker daemon 在沙箱內外均未於 12 秒回應，Testcontainers 的資料庫／HTTP 整合測試未完成，不宣稱通過。
Ktor 維持技術試作；Android、資料庫與 HTTP 驗收另列，未合併或部署。

## STD-S005 跨專案管理盤點
共用規範採 0.2.1 待審快照，Office 顯示版本化目標、M0～M6 與任務依賴。正式後續任務已登記於本 Repo docs/ai；本輪未展開產品業務功能，未合併或部署。實際 Git／版本／此 HEAD 的 CI 以 Portal workspace-management/repository-audit.json 的盤點時間與 SHA 為準，快照不是即時連線。

## STD-S005 工程能力分配
訂單與 Android 整合：L1 規格；Spring Boot 技術驗證不等於訂單產品完成。能力評估、工程來源與擁有者練習統一於 Portal portfolio.json，由 Office 唯讀呈現；本 Repo 只同步 0.2.1 待審規範，不實作新產品功能。獨立 Debug、模擬面試及人工驗收尚未開始。

## MINI-S004 購物車報價核心（2026-12-06）

已實作以後端目錄單價及庫存產生購物車小計／總額的純業務核心，拒絕未知商品、重複品項、非法數量及庫存不足。新增 8 項及既有 3 項測試均通過，bootJar 成功；未公開 HTTP、扣庫存或建立訂單，也未驗證 Android。原 ERP-S003／MINI-S003 整合前置保留，不列為完整 MVP。
