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

## 2026-12-06 訪客購物核心流程交付

沿用 MINI-S004、feat/MINI-S004-cart-quote 獨立 worktree，接續先前純報價核心。新增商品目錄 HTTP、購物車報價、訪客訂單保存／查詢、交易內重新計價與扣庫存，以及桌面手機可操作購物頁。無登入帳號、金流、配送或個資；訂單 UUID 為訪客查詢憑證。API、Migration、兩項合成商品載入與可重跑驗證腳本一併保存；不更改共用規範、跨產品依賴或既有 Ktor 試作。

本輪使用 MiniMarket 獨立本機 PostgreSQL 18.3 測試及預覽資料庫，真實 HTTP／交易測試通過，沒有借用其他產品資料表。15 項 Gradle 測試（11 原純規則、4 新整合）與 bootJar 通過；六連線重送只建一筆、雙連線搶購不超賣、SQL 品項寫入失敗後訂單及庫存完整回滾。首次發現 Spring Security 錯誤派送把 500 遮成 403，已修正並重跑通過；未隱藏失敗。Postman 3 請求／5 斷言、集合 lint 零錯誤警告；桌面 1280px／手機 390px 購物、下單、重新整理及查單均通過。

可用預覽 http://127.0.0.1:8024/，訪客模式無須帳號；僅在程序持續執行時可用。8014 原有服務占埠，保留未終止。Gradle、Chromium 及本機網路原受 Sandbox 限制，依授權在外部執行成功；Docker 本輪未恢復／驗證。Android SDK 尚未安裝且磁碟容量偏低，未下載工具鏈，不宣稱完成 App。正式付款、配送、效能、遠端 CI、人工驗收、合併及部署未執行。操作與重跑見 server/README.md；下一步以既有訂單契約整合 Jetpack Compose 並驗證原生操作。

## MINI-S005 本機店家後台登入（2026-12-07）

於 feat/MINI-S005-local-login 提供 PostgreSQL 帳號、互動／stdin 建帳 CLI、登入登出、店長庫存調整及店員唯讀，含 CSRF、HttpOnly Session 與 IP 限流。本輪修正匿名後台請求不論 Accept 都導向登入，API 仍回 403；新增無資料庫的 OpenApiContractTests 雙向比對實際 MVC JSON 路由與原位置 OpenAPI。新增 V3，因此既有成功 Migration 預期由 2 更新為 3。

技術驗收（2026-12-07）：離線單元建置 20 項、專用 PostgreSQL 整合 32 項、Docker Testcontainers 完整建置均通過；本機預覽以 curl 實測建帳 CLI、登入成功／失敗、店長調庫存、店員唯讀與偽造 403、CSRF、登出 Session 失效及限流皆符合預期。首次整合測試發現無 Accept 標頭的匿名後台回 403，已修正後重跑通過。未人工驗收、未推送、未合併及發布；詳見 [任務交接](ai/MINI-S005.md)。

## MINI-S006 介面改版（2026-12-07）

在 feat/MINI-S006-ui-redesign 改寫購物頁、登入與後台，新增 tokens 深色模式、24 張商品圖（2026-12-08 由 SVG 改為 Unsplash 實拍照片，見 docs/photo-credits.md）、V4 分類／插圖／訂單狀態、店長依序推進狀態、6 分類 24 商品／40 訂單 seed 與 Playwright 驗證腳本。API／OpenAPI 及資料庫整合測試同步更新；未 commit、push、合併或發布。

兩項工程規範、JavaScript 語法、Postman 集合 lint、seed SQL／SVG 靜態驗證及差異格式檢查通過。指定 Gradle 指令因沙箱鎖檔／Socket 限制未進入編譯；不宣稱 Gradle build 通過；另以離線 Kotlin 編譯器及鎖檔依賴直接編譯全部主程式／測試，25 項不含整合的 JUnit 測試全部通過（含路由及 JSON 新欄位契約）。真實 DB、瀏覽器、截圖、無障礙與人工驗收仍待技術負責人於沙箱外執行。Portal 全域進度因只允許修改本 worktree 未同步，交接時請人工同步。詳見 [任務紀錄](ai/MINI-S006.md)。

2026-12-08 第二輪：依核准設計稿改版購物頁與店長訂單後台（摘要卡、近 14 天長條圖、狀態分頁＋每頁 10 筆、登入頁），主色改為 #0A6E8F；Gradle、資料庫整合（39 項）與瀏覽器測試本機實跑通過，已 commit 未推送。詳見任務紀錄。

## MINI-S007 本機埠號環境檔（2026-12-08）

分支 feat/MINI-S007-local-port，起點 6d906cc。依本人核准 STD-S008 統一 APP_PORT，預設值集中於 Spring Boot application.properties；Node 讀取 .env，外部環境優先，舊 MINI_PREVIEW_PORT 暫時相容並提示淘汰。購物／後台瀏覽器與 Postman 網址由相同設定推算；維持預覽僅監聽 127.0.0.1，未放寬安全設定，Android 未處理。

設定測試 3 項、JavaScript 語法、兩項規範檢查、兩份 Postman lint、舊埠號掃描及 diff 格式檢查通過。Gradle 在 wrapper 鎖檔遭沙箱拒絕；資料庫測試缺 MINI_DATABASE_URL，購物瀏覽器缺 Chromium，後台缺帳號／密碼／訂單；未宣稱整合與建置通過。預設及自訂埠實際啟動待派工者沙箱外驗證。Portal 全域進度不在本 worktree 可寫範圍，尚未同步，請依 docs/ai/MINI-S007.md 人工同步；未推送、合併或發布。

MINI-S007 提交受沙箱 index.lock 寫入限制阻擋，尚未建立 commit；全部修改保留於指定分支工作目錄。

## MINI-S008 面試作品說明（2026-12-08）

根 README 改為面向面試官的專案目的、功能、技術實作、啟動、測試與限制說明；原文全文保留於 docs/development-log.md。未產生截圖，未修改程式、測試或設定。兩項既有工程規範檢查及差異格式檢查通過，未重跑產品測試。未建立 commit、合併或發布。Portal 全域進度不在可寫範圍，尚未同步；交接依 [MINI-S008 紀錄](ai/MINI-S008.md) 人工同步。

## MINI-S009 正式環境容器化（2026-12-09）

於 feat/MINI-S009-docker 新增多階段 JDK／JRE 21 非 root 映像、production profile、PostgreSQL 18 本機驗證 Compose、祕密空白範本與部署文件。前端靜態資產直接包入 JAR；Flyway 啟動遷移、不自動 seed，app 僅發布 loopback 並限制 768MB。既有本機開發方式、產品邏輯及 CI 不變。

兩項規範檢查、差異格式與 deploy/.env 忽略檢查通過。指定離線 Gradle test 在 wrapper 鎖檔遭沙箱拒絕，未進入編譯。Docker／網路／commit 依任務限制未執行；容器與 HTTPS 驗證待 Claude 沙箱外執行。未合併或部署，Portal 全域進度因範圍限制未同步，交接詳見 [任務紀錄](ai/MINI-S009.md) 與 [部署文件](deployment/docker.md)。

## MINI-S010 示範店長帳號 seed（2026-12-09）

新增 `./scripts/create-account.sh --seed-demo`，只從 `MINI_DEMO_PASSWORD` 取得密碼，建立或更新 `manager@test.com` 的店長角色與雜湊。維持本機專用資料庫白名單，拒絕正式環境；直接 JAR 入口與 Spring 實際解析設定亦檢查。README 已補用法。

Node 安全測試 3 項、腳本語法、兩項工程規範與差異格式檢查通過。已補 Kotlin 防護及真實 PostgreSQL 重跑測試，但 Gradle 受沙箱 Socket 限制、沙箱外申請遭拒，未編譯或執行 Kotlin／整合測試。未 commit、推送、合併或發布。Portal 全域進度超出可寫範圍未同步，交接內容見 [任務紀錄](ai/MINI-S010.md)。

## MINI-S011 README 新手友善版（2026-12-11）

README 改為「使用說明（新手友善版）」，指令、埠號、路由、畫面與成功訊息已對照目前程式；保留畫面截圖，涵蓋 MINI-S009 容器設定（本機實測、未正式部署）與 MINI-S010 示範店長 seed（密碼由 MINI_DEMO_PASSWORD 提供），並寫明 Android App 尚未開始。改寫前 README 全文附於[開發紀錄](development-log.md)。兩項規範檢查、設定測試 3 項、示範帳號安全測試 3 項、Gradle 不含資料庫的測試與 bootJar、連結檢查與 git diff --check 通過；資料庫整合、瀏覽器、Postman 與容器驗證未執行。未提交或推送，待本人審查。詳見 [MINI-S011 交接](ai/MINI-S011.md)。

## MINI-S012 自動建置映像（2026-12-12）

新增 `.github/workflows/release.yml`：PR 只建置、不推送；合併到 develop／main 後建置 linux/amd64 映像推到 GHCR 私人倉庫，標籤為短 SHA 與分支名稱。目前只建置不部署，上線時依 Infrastructure 的 CI/CD 規劃加入手動觸發部署。尚未在 GitHub 實際執行。

## MINI-S014 公開示範模式與部署流程（2026-12-12）

於 `feat/MINI-S014-public-demo` 實作示範 API、公開雙角色帳密帶入、交易式重置與跨容器 Session 世代、代理來源驗證及 IP 限流、頁首查訂單入口，以及共用 PostgreSQL／Tunnel 的主機 Compose 與手動部署 job。未提交、推送、合併或部署。Node 測試 8 項與兩項規範檢查通過；Gradle 下載因 DNS 失敗，未進入編譯並依指示停止，後端測試與 JAR 建置未驗證。資料庫、瀏覽器、Docker、CI、實測記憶體待規劃 AI 驗證；FlowERP 參考路徑不存在，Secret 與映像切換慣例待核對。詳細指令、風險與交接見 [MINI-S014](ai/MINI-S014.md)。

## MINI-S015 商品分類備援圖（2026-12-12）

於 `feat/MINI-S015-product-image` 為缺圖與載入失敗加入六種分類 SVG、通用備援及「商品圖片準備中」，補商品名稱 alt，保留固定比例與 lazy。seed 的海鹽與純芝麻油網址與檔案均存在；現場空白的資料／請求原因待原環境查核。未修改頁首、後台登入或 `/api/demo`。

Node 10 項、JavaScript 語法、兩項規範與差異格式檢查通過；無獨立前端 typecheck／build，離線 Gradle 因 wrapper 鎖檔權限遭阻，沙箱外申請被拒，未編譯。依模式 B 未跑瀏覽器、截圖及資料庫整合，390px 實際驗收待規劃 AI 執行。未 commit 或 push；Portal 全域進度超出可寫範圍，請接手者同步。詳見 [MINI-S015 交接](ai/MINI-S015.md)。

## MINI-S018 README 與公開示範站現況對齊（2026-12-13）

README 不再寫「只在本機示範、尚未部署」：開頭、「三、目前狀態與限制」與容器說明改為與公開示範站一致；結尾過時的「公開示範模式」（environment 核准、DEPLOY_* Secret、FlowERP 路徑）改寫為「四、公開示範站」，只留訪客與維運重點，主機細節指向 Infrastructure 部署文件；技術組成表補上 release workflow，Flyway 更正為 V1～V6。僅修改文件；截圖早於 MINI-S017，未重拍。詳見 [MINI-S018 交接](ai/MINI-S018.md)。

## MINI-S019 改版後重拍截圖（2026-12-13）

MINI-S017 介面改版已合併，重拍 README 的購物頁與店長訂單後台截圖（1440×900、淺色主題、本機示範資料），並移除 README 中「截圖早於 MINI-S017」的說明。另產出 Portal 作品集圖片與加入購物車預覽影片，交由 Portal 任務替換，本 Repo 不收錄。只換圖片與文件，未修改程式。詳見 [MINI-S019 交接](ai/MINI-S019.md)。

## MINI-S020 前端改版：小店首頁與 CIS 套用（2026-12-13）

依本人核准的高保真畫板與 CIS1～4 撰寫規格：公告列、頁首（遮陽棚標誌＋Fraunces 外框化字標）、單一主要按鈕的 Hero、服務特色帶、店長推薦、常備商品、全部商品、免註冊查訂單與佔位頁尾；配色改為陶土紅 `#A63F2A` 系，預設淺色並可手動切換深色。保留既有購物車、下單、查單與後台功能及 API。詳見 [MINI-S020 規格](design/MINI-S020-frontend-redesign.md) 與 [MINI-S020 交接](ai/MINI-S020.md)。

## MINI-S020 前端改版實作（2026-12-13）

首頁、CIS、三態主題與後台品牌已實作，保留既有交易流程與 API。Node 19 項、Gradle 單元測試 34 項、bootJar、購物與後台 Playwright 流程（390／1280px）通過；Testcontainers 整合測試與 axe 未執行。待 Code Review 與人工驗收，未合併或部署。詳見 [MINI-S020 交接](ai/MINI-S020.md)。

## MINI-S060 基礎元件與配色（2026-12-15）

於既有 `feat/MINI-S060-ui-foundation` 補齊 `tokens.css` 淺／深／系統色票，新增共用 `ui.css`、`ui.js` 及 `ui-kit.html`／`ui-kit.js` 淺深展示，既有頁面未替換、未更動後端及業務邏輯、未新增套件。新增 Node 元件／tokens 測試納入 `test:redesign`。停用文字首次對比測試失敗，修正後指定 redesign 13 項、theme 5 項、示範／圖片 6 項與 config 3 項通過；兩項規範檢查通過。瀏覽器測試因缺 Playwright 失敗，尚未畫面驗收。

待 Code Review；展示頁目前需登入，但尚未限制為僅開發／示範，複合元件已列靜態狀態矩陣，實際畫面驗收仍待補齊。LINE 深色文字、淺色焦點、停用文字與 44px 篩選等可及性差異待本人確認。檔案與 tokens 修改清單（含稿值）、測試實際結果、未完成事項與存取限制方案見 [MINI-S060 交接](ai/MINI-S060.md)。未 commit、push、merge 或部署；Portal 全域索引超出可寫範圍尚未同步。

## MINI-S060 初驗修正（2026-12-15）

保留未提交基礎改動，補可見載入／減少動態提示、圖片角落加入鈕、抽屜標題關閉與固定底部小計、品牌主按鈕、圓底 SVG 狀態／頁首圖示、搜尋建議及深色骨架對比。指定 redesign 14／theme 5、其他前端 6／config 3 項通過；兩項規範檢查通過。新增四組主題／尺寸的無資料庫瀏覽器測試，但本機監聽遭 EPERM、沙箱外申請亦遭拒，尚未進入瀏覽器驗證。待 Code Review／人工初驗，未提交或發布，Portal 索引超出可寫範圍未同步。詳見 [初驗修正交接](ai/MINI-S060.md)。

## MINI-S061 UI 元件與圖示規範及現況盤點（2026-12-15）

於 `feat/MINI-S061-ui-guidelines`（已對齊含 MINI-S060 的最新 develop）將 UI 元件與圖示規範以精簡版寫入 AGENTS.md（引用共用工程規範 docs/design/ui-components.md、本專案技術組合、重點摘要與過渡規則；Android 圖示庫待決定），並新增 [UI 盤點](design/ui-inventory.md)，依目前程式（含 `AdminController.kt` 產生的後台 HTML、ui 元件與展示頁）列出頁面、自刻元件、圖示、字型與 token 缺口及分批遷移建議。只改文件，未改程式、套件、快照或鎖檔。

`test:redesign` 14 項、`test:theme` 5 項、`test:config` 3 項及兩項工程規範檢查通過；未執行 Gradle、瀏覽器與視覺驗收。待本人審查，未 commit 或 push；Portal 全域進度超出可寫範圍，請接手者同步。詳見 [MINI-S061 交接](ai/MINI-S061.md)。

## MINI-S062 develop 自動部署到示範站（2026-12-15）

依本人 2026-12-15 決定「develop 自動部署到測試、main 手動部署到正式」，修改 `.github/workflows/release.yml`：合併到 develop 後建置映像並自動部署到 dev（示範／測試站）；prod 仍只能從 main 由本人手動觸發，「dev 只接受 develop、prod 只接受 main」的檢查保留。README 部署說明同步更新。待審 PR。 詳見 [任務紀錄](ai/MINI-S062.md)。

## MINI-S060 圖示與字型修正（2026-12-15）

元件展示與靜態店面改用 Lucide sprite，自帶 Inter／Fraunces／JetBrains Mono 與授權；僅 MiniMarket 品牌用 Fraunces，其餘標題與錯誤碼使用無襯線。修正頁首單一按鈕展示、品牌 hover、44px 狀態操作及輸入載入提示定位。Security 唯一最小變更為公開 `/fonts/**`、`/icons/**`，API 未改。

redesign 16、theme 5、config 3、其他前端 6 項與兩項規範檢查通過。瀏覽器測試缺少 Playwright 而未啟動，未安裝依賴或連網；Spring 匿名資源 HTTP 未實測。後台 Controller 內舊圖示因禁止後端修改仍保留。待 Code Review／畫面驗收，未提交或發布，Portal 全域索引超出可寫範圍未同步。完整紀錄見 [圖示與字型修正交接](ai/MINI-S060.md)。

## MINI-S064 第三輪 Lucide 圖示與自帶字型收尾（2026-12-16）

驗收並修正上一輪：重新產生壞掉的 Lucide sprite、還原設計稿原為純文字的位置、後台（Kotlin 產生）符號與自繪圖示改 Lucide、訂單進度節點改圓圈、修正兩個既有瀏覽器測試缺陷。redesign 16、theme 5、config 3、瀏覽器 4 組、完整 Gradle 測試與規範檢查通過；以本機容器資料庫實際啟動並截圖。中文字型待核准，ui-kit 在 Spring 下的 iframe 限制仍在。待人工初驗與 Code Review，未提交。詳見 [任務紀錄](ai/MINI-S064.md)。

## MINI-S021 商品規格與獨立庫存 API（2026-12-21）

新增 Spring Boot 商品詳情 GET /api/products/{id}、V7 規格分組與 OpenAPI；規格沿用可售商品 SKU 的價格、庫存與既有交易鎖，未設定規格的舊商品相容為單一規格。新增 MVC 契約及 PostgreSQL 規格／庫存／重送／搶購測試，未刪改既有斷言。派工者 2026-12-21 於本機執行 ./gradlew --offline test，BUILD SUCCESSFUL（含規格整合測試 4 項）。待驗證、Code Review 與人工驗收；規格資料未編造，未修改 backend/。詳見 [S021 紀錄及檔案清單](ai/MINI-S021.md)。

## MINI-S025 購物車抽屜（2026-12-21）

新增獨立抽屜 JS／CSS，首頁沿用既有購物車、報價及下單 API，加入固定標題／底部操作、手機全螢幕、空車、移除復原與動態觸發鈕焦點管理。4 項新增單元與既有 redesign 16 項、兩項規範檢查通過；瀏覽器因 listen EPERM 且沙箱外申請遭拒，未進入畫面驗證。跨頁尚未完整接入，待 MINI-S022 與全站範圍確認；免運／規格／加購／最近看過缺契約，停止相關部分並待本人決定。未提交、推送或發布，Portal 超出可寫範圍未同步。詳見 [交接紀錄](ai/MINI-S025.md)。

## MINI-S056 錯誤頁前端（2026-12-21）

新增品牌 404／500／403／503 維護靜態頁與手機、淺深色排版；缺少的 LINE、帳號切換及維護查單狀態停用並說明，不假造通知、期限、角色或出貨保證。僅修改目前工作樹前端及文件，未改 API、後端或 Portal，未提交或推送。

新增 Node 測試 6 項、既有 redesign 16 項與 config 3 項、兩項規範檢查及語法檢查通過。無既有型別檢查工具；Gradle wrapper DNS 失敗且沙箱外申請遭拒，未編譯或建置。新增四頁 × 兩尺寸 × 淺深瀏覽器腳本，因沙箱 listen EPERM 尚未執行。後端派送、維護接線、文案及圖示差異、瀏覽器與人工驗收仍待處理，不列為完整工單完成。重跑指令與待決定選項見 [交接](ai/MINI-S056.md)。


### MINI-S056 操作範圍修正（2026-12-21）

依 Chromium 可見控制項小於 44px 的回報，四個錯誤頁的所有連結與按鈕補上至少 44×44px 及禁止 flex 縮小；目前無頁尾連結。瀏覽器斷言加入元素文字、aria-label、尺寸及頁面／視窗／主題。Node 6 項、腳本語法與兩項規範檢查通過；Chromium 重跑因 listen EPERM 受阻，沙箱外申請遭自動審核拒絕，仍待派工者實跑。保留未提交成果，未 commit／push 或新增依賴；Portal 超出可寫範圍未同步。詳見 [修正紀錄](ai/MINI-S056.md)。

## MINI-S030 關於店家與門市資訊（2026-12-22）

新增 `/#about` 訪客頁與首頁入口，沿用購物車、分類與主題；依電腦／手機淺深色設計配置故事、服務、門市與營業資訊。缺少店家資料 API，均明示尚未提供並停用聯絡／導航，不套用假評分、時間或店史。既有前端單元測試 19 項、語法與兩項規範檢查通過；已補瀏覽器測試腳本，但埠權限使其未執行，Gradle 編譯／單元測試／建置亦受快取鎖檔權限阻擋，沙箱外重試核准請求遭拒。待資料來源與後台範圍確認、瀏覽器驗證、Code Review 及人工驗收；未提交或部署。詳見 [MINI-S030 紀錄與重跑指令](ai/MINI-S030.md)。Portal 未修改，由派工者同步。

### MINI-S030 依驗收意見修正（2026-12-23）

併入最新 develop；關於頁的三個返回按鈕改為回到商品區並移動焦點，商品數與照片取自商品 API，無資料區塊收成一段示範說明，手機門市資訊移到上方且三鈕並排。Gradle 61 項、Node 32 項、瀏覽器腳本通過，附四組尺寸／主題截圖。首頁營業宣稱與關於頁矛盾列待人決定。待再次審查與人工驗收，未提交。詳見 [任務紀錄](ai/MINI-S030.md)。

## MINI-S057 前端狀態畫面（2026-12-22）

於 `feat/MINI-S057-state-screens` 加入離線／恢復提示、商品刷新與重新報價、離線操作停用、搜尋／商品／購物車與後台空列表、商品卡片骨架及減少動態支援。後台維持同步模板，恢復連線由使用者重新載入；未改 API、資料模型或新增依賴。會員訂單、收藏、LINE 與搜尋建議缺契約，未實作，待本人決定。

Node 27 項、JS 語法、兩項規範與差異格式檢查通過。專案沒有型別／前端建置 script；Gradle wrapper 下載受 DNS 阻擋且沙箱外核准遭拒，未編譯建置；瀏覽器腳本因未安裝 Playwright 無法執行，四組尺寸／主題與真實後台驗證待派工者重跑。待審查及人工驗收，未提交、推送、合併、發布或修改 Portal。詳見 [交接及重跑指令](ai/MINI-S057.md) 與 [27 項測試輸出](ai/MINI-S057-tests.txt)。

### MINI-S057 依驗收意見修正（2026-12-23）

併入最新 develop；修正重試後舊提示、讀取失敗誤報缺貨、離線購物車說明、骨架版面、後台文案與登入頁 404（僅公開不含資料的 `/admin-states.js`，整合測試證明 API 與後台權限未放寬），並修正離線後圖示空白。Gradle 62 項、Node 36 項、瀏覽器 56 項通過；再次驗收後將離線加入按鈕縮短為「連線後可加入」。待再次審查與人工驗收，未提交。詳見 [任務紀錄](ai/MINI-S057.md)。

### MINI-S057 獨立審查修正（2026-12-23）

下單成功但回應遺失時，改為保留原購物車與識別，讓顧客按「確認這筆訂單」取回原訂單，不再被重新報價擋住；重新整理與多分頁也適用。Gradle 62 項、Node 36 項、瀏覽器 80 項通過，並以真實後端確認只建立一筆訂單。未提交，待人工驗收。詳見 [任務紀錄](ai/MINI-S057.md)。

## MINI-S045 下單重複送出防止（2026-12-22）

核對後端既有 Idempotency-Key＋advisory lock＋request_key UNIQUE 已能保證同識別只建一筆，未改主程式、無 migration。新增 7 項真實 HTTP／PostgreSQL 併發測試（20 連線同識別只建一筆且扣一次庫存等）並在 OpenAPI 補參數說明。與設計稿 MM-19 的「10 分鐘內同內容攔截」仍有落差，待決定項見 [任務紀錄](ai/MINI-S045.md)。待 Code Review；未 commit，Portal 未同步。

## MINI-S045 審查修正（2026-12-23）

「同識別不同內容」的併發測試改為逐一核對：勝出內容全部 201、另一內容全部 409。改壞實作可被測出（已還原）；`test bootJar` 68 項通過、0 略過。主程式未改。詳見 [任務紀錄](ai/MINI-S045.md)。

## MINI-S041 結帳時庫存不足擋下（後端，2026-12-22）

先以 PostgreSQL 多執行緒測試核對既有下單：依商品識別排序鎖列、條件扣庫存與整單回滾已能防止超賣與死結（20 執行緒搶 5 件恰成立 5 筆）；落差是 409 未列出不足品項。補上 `code: INSUFFICIENT_STOCK` 與 `shortages`（商品、要求數量、目前庫存），保留 `error` 欄位相容；OpenAPI 只追加 schema。未新增 migration。`npm run test:orders` 65 項 0 失敗、`gradlew test build` 通過、規範檢查一致。整單拒絕或部分成立、是否預扣保留庫存、報價 API 400／409 不一致列為待決定。待 Code Review 與人工驗收，未提交；Portal 全域進度未同步。詳見 [MINI-S041 紀錄](ai/MINI-S041.md)。

## MINI-S026 分類列表、篩選與搜尋 API（2026-12-21）

`GET /api/products` 新增選填的關鍵字、分類、價格範圍、現貨與價格排序參數（不帶參數行為不變），新增 `GET /api/categories`，同步 OpenAPI 與測試。`server/gradlew -p server --offline test build` 成功：48 項通過、17 項需外部資料庫的測試略過；兩項規範檢查通過。店長推薦、新上架、茶種子分類、到店自取等因缺資料與產品決定未實作。待 Code Review 與人工驗收，未提交；Portal 未同步。詳見 [MINI-S026](ai/MINI-S026.md)。

## MINI-S023 後端：結帳試算（免註冊）（2026-12-21）

新增 `GET /api/checkout/options` 與 `POST /api/checkout/quote`：取貨方式、運費、免運與固定金額優惠碼試算，不建立訂單、不收個資、無 Migration。運費、免運門檻與優惠碼預設不設定，目前只有到店自取可選。Gradle 建置 66 項（17 項需資料庫略過）通過；臨時 PostgreSQL 上 `npm run test:orders` 64 項全部通過。未提交、未人工驗收、未部署；待決定事項與限制見 [任務交接](ai/MINI-S023.md)。

## MINI-S028 訪客查單與進度後端（2026-12-22）

新增 `POST /api/orders/lookup`（訂單編號＋手機末三碼）、V8 遷移（可讀訂單編號、手機末三碼欄位、狀態歷程）與雙層失敗限流，查無與不符回相同 404。`gradlew test build` 與臨時 PostgreSQL 上 `npm run test:orders` 通過。手機末三碼目前無寫入路徑、付款與物流資料不存在，列為待決定。待驗證與人工驗收，未 commit。詳見 [任務紀錄](ai/MINI-S028.md)。

### MINI-S028 獨立審查修正（2026-12-23）

建單與以識別碼查單的回應新增可讀訂單編號 `orderNumber`，重送回傳同一個；OpenAPI 同步。手機末三碼由誰寫入仍待本人決定，目前經正常下單的訂單用查單 API 都查不到。Gradle 77 項通過、0 略過。未提交，待人工驗收。詳見 [任務紀錄](ai/MINI-S028.md)。

## MINI-S031 後台訂單管理 JSON API（2026-12-22）

既有 HTML 後台（/admin 列表與表單推進狀態）保留不動，新增只限店長的 `GET /api/admin/orders`（狀態篩選、訂單編號搜尋、分頁、排序、各狀態數量）、`GET /api/admin/orders/{id}`（揀貨清單、下一狀態）與 `POST /api/admin/orders/{id}/status`（沿用 NEW→PREPARING→COMPLETED，只能前進一步，衝突回 409），並更新 OpenAPI。未登入回 401、店員回 403。沒有新增 Migration 或依賴。

`server/gradlew -p server --offline test build --no-daemon`（Java 21）BUILD SUCCESSFUL，68 項，17 項因未設外部資料庫略過，新增 7 項通過；臨時 PostgreSQL 執行 `npm run test:orders` BUILD SUCCESSFUL，66 項，2 項（示範重置）略過；`node scripts/check-standard.mjs` 一致。出貨狀態、寄件代碼與物流商、通知顧客、出貨期限、店員是否可讀等產品規則待本人決定，未實作。待 Code Review 與人工驗收，未提交。詳見 [MINI-S031 紀錄](ai/MINI-S031.md)。

## MINI-S033 後台商品上架與規格 API（2026-12-22）

新增店長專用 /api/admin/products：商品列表與詳情、新增、整筆更新基本資料、設定庫存、整組設定規格（排序、取消、單一歸屬、不巢狀）；沿用 S021 的 SKU 與 product_variants，未新增 Migration，未改既有商品列表與網頁後台。另設 /api/admin 專用安全鏈：未登入 401、非店長或缺 CSRF 403，不修改 StoreSecurity 以避開未合併 PR 衝突。OpenAPI 與 PostgreSQL 整合測試同步新增。上架狀態、原價、照片上傳等設計稿欄位待本人決定。待 Code Review 與人工驗收，未提交。詳見 [S033 紀錄](ai/MINI-S033.md)。

### MINI-S033 獨立審查修正（2026-12-23）

商品照片路徑加上 64 字元上限（與資料庫欄位一致），新增與更新超過時回 400，不再變成 500；OpenAPI 同步。Gradle 68 項通過、0 略過。未提交，待人工驗收。詳見 [S033 紀錄](ai/MINI-S033.md)。

### MINI-S033 示範模式並行讀取修正（2026-12-23）

後台商品列表與單筆改成單次查詢，示範模式下讀取途中有人新增或移除規格 SKU 不再回 500。Gradle 70 項通過、0 略過。未提交，待人工驗收。詳見 [S033 紀錄](ai/MINI-S033.md)。

## MINI-S029 訂單查詢與進度（2026-12-25）

`feat/MINI-S029-checkout-lookup` 補上手機末三碼的寫入路徑，訪客可用訂單編號查到自己的訂單與處理時間；MINI-S028 的查單 API 因此可以正常使用。自動測試與真實伺服器流程通過，尚未人工驗收。詳見 [MINI-S029](ai/MINI-S029.md)。

## MINI-S032 後台訂單搜尋與揀貨（2026-12-25）

`feat/MINI-S032-admin-orders` 讓店長用訂單編號搜尋、查看明細，並在勾完揀貨清單後標記完成。自動測試與真實伺服器流程通過，尚未人工驗收。詳見 [MINI-S032](ai/MINI-S032.md)。

## MINI-S027 商品篩選與排序（2026-12-25）

`feat/MINI-S027-catalog-filters` 新增價格、現貨篩選與價格排序，條件保存在網址。自動測試與真實伺服器流程通過，尚未人工驗收。詳見 [MINI-S027](ai/MINI-S027.md)。
