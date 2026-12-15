# MINI-S061 UI 元件與圖示規範及現況盤點

日期：2026-12-15。狀態：文件已整理，待本人審查；未完成產品 UI 遷移或人工驗收。

## 範圍與基準

- 沿用既有 `feat/MINI-S061-ui-guidelines`，未切分支。本輪於已移到最新 develop（含 MINI-S060 基礎元件與 ui-kit 展示頁）的分支上續作，基準 HEAD 為 `0472581`。
- 本人提供的 MINI-S061 為本次唯一任務編號。已閱讀 README、進度與相關任務。
- AGENTS.md 的「UI 元件與圖示規範」改為精簡版：引用共用工程規範 docs/design/ui-components.md（0.9.0 起）、本專案技術組合表（Spring Boot、原生元素、Lucide、Inter／Fraunces、Compose／Material 3，Android 圖示庫待決定）、四條重點摘要與過渡規則；不貼全文，不動既有段落。
- [UI 盤點](../design/ui-inventory.md) 依目前程式（含 ui.css／ui.js／ui-kit 與 `AdminController.kt` 以字串產生的後台 HTML）核對改寫，附檔案:行號，涵蓋頁面、自刻元件、圖示、字型與 token 缺口、分批遷移順序。
- 抽查行號（後台 33～42、55～71、98～123、134～175；店面 store.js、theme.js、ui.js、ui-kit.js、login.js、各 CSS）與目前程式相符。
- 更新本專案進度。沒有修改程式、套件、快照或鎖檔，未安裝套件、未連外。

## 驗證結果

| 命令 | 實際結果 |
| --- | --- |
| `npm run test:redesign` | 14 項全部通過 |
| `npm run test:theme` | 5 項全部通過 |
| `npm run test:config` | 3 項全部通過 |
| `node scripts/check-standard.mjs` | 工程規範引用 0.2.1 一致 |
| `node workspace-packages/engineering-standard/scripts/check.mjs` | 內容與格式檢查通過 |
| `git diff --check` | 通過 |

上一輪因分支在舊版 develop 而缺腳本的失敗紀錄已作廢。未執行 Gradle、資料庫、瀏覽器、Android 或視覺驗收；網頁無獨立前端 build。

## 交接與限制

- 現有頁面主要已採原生元素，應保留其行為及既有業務契約；下一步依盤點的批次建議另立工單，批次 1 先處理展示頁存取限制。
- Lucide、Inter 與 Fraunces 是規範指定方向，尚未導入；新增前仍需本人核准資產／套件。Android 圖示庫待本人決定。
- 本次只讀程式，品質評估不是實際視覺、無障礙或成熟產品驗收；設計畫板未取得且依禁止連外要求未查閱。
- Portal workspace-management 不在本次專案可寫範圍，未同步全域進度；待接手者依本紀錄同步「規範與盤點文件已交付、尚未遷移」，不得登記成 UI 改版完成。
- 未 commit、push、合併、發布或部署。

## 追加修正

- 本人 2026-12-15 追加決定：規範本文只放共用規範，專案不重複。AGENTS.md 段落縮為一句引用加本專案技術選擇，移除重點摘要、技術組合表與過渡規則重述。
