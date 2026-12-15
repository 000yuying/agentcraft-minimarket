# Agent 協作入口
所有文件、Commit 與 PR 使用繁體中文及臺灣用語。先閱讀 README.md、docs/progress.md 與任務紀錄。
修改前檢查 Git 狀態，保留未提交內容。每個 Agent 使用獨立分支與工作目錄。
分支使用 main、develop、feat/*、fix/*、hotfix/*。main 為穩定版本，develop 為開發整合。
Commit 標題包含實際任務編號；新任務先登記唯一編號。人工確認才能合併與發布。
遠端預設私人，不提交憑證、個資、環境檔、資料庫或私人路徑。提交前檢查差異與敏感資料。
每次交接更新本專案進度及 Portal workspace-management 全域進度，不捏造測試或發布結果。

共用架構及品質規範採 workspace-packages/engineering-standard 內的待審版本快照，由 engineering-standard.lock.json 鎖定。設計修改先讀 docs/architecture/architecture-principles.md、layering-rules.md、module-boundaries.md、docs/coding/coding-principles.md 與對應 language-guides（以上路徑相對快照根目錄）。品質關卡見快照 docs/quality/；優先簡單架構、真實測試及可交接性，不建立無用途抽象。
執行 node scripts/check-standard.mjs 與 node workspace-packages/engineering-standard/scripts/check.mjs 核對引用；這只驗證規範一致，不代表本專案已通過全部架構或靜態分析。

MiniMarket 最新正式後端為 server/ 的 Spring Boot，backend/ 是保留的 Ktor 試作；以 MINI-S003 與 docs/adr/spring-boot.md 為準。Android 僅採 Jetpack Compose，不導入 KMP。

跨專案任務、里程碑與資料權威依本 Repo 快照 docs/quality/portfolio-management.md；採 L0／L1／L2 閱讀，先取得本次任務所需資訊，不載入整個工作空間。

## UI 元件與圖示規範

依共用工程規範 docs/design/ui-components.md（0.9.0 起；本專案快照同步前以該 Repo 為準）。制定日期：2026-12-15；任務：MINI-S061。現況盤點見 docs/design/ui-inventory.md。

本專案採用的技術組合：

| 範圍 | 技術組合 |
| --- | --- |
| 後端 | `server/` Spring Boot；`backend/` 僅為保留的 Ktor 試作 |
| 網頁 | `server/src/main/resources/static` 靜態 HTML／CSS／JavaScript，無前端框架；以瀏覽器原生 `dialog`、`details`、`select` 與各種 `input` 類型處理互動與無障礙，不自刻原生元素已有的行為 |
| 網頁圖示 | Lucide，自帶 `lucide-static` SVG |
| 字型 | 自帶 Inter、Fraunces；Fraunces 僅用於 MiniMarket 品牌字，不連外部字型服務 |
| Android | Jetpack Compose、Material 3 元件；圖示庫待決定，不得自行選定 |

重點摘要：

- 圖示全站統一使用 Lucide；禁止自行繪製 SVG、Emoji 或文字符號模擬圖示（品牌 Logo 例外）。
- 色彩、字級、間距、圓角、陰影與深淺色模式以 `--ac-*` 設計變數為唯一來源；共用元件集中管理，業務頁面優先重用。
- 新增任何套件或字型資產前需本人核准，並先確認相容性、維護狀態、授權與大小。
- 顧客店面以購物流程為優先；店長後台以操作效率、清晰度與一致性為優先，避免全面卡片化、漸層背景、大圓角與重陰影。

過渡規則：現有自繪 SVG、文字符號圖示與自刻樣式依 ui-inventory.md 的批次逐步遷移，遷移前不得新增同類寫法；遷移不得改變既有交易、權限與 API 行為。設計畫板「AgentCraft 七個產品設計提案」僅為視覺參考，不得直接搬用其 HTML。
