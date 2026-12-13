---
task: MINI-S018
branch: feat/MINI-S018-readme
status: review
updated: 2026-12-13
completed:
  - README 開頭、重要原則、「三、目前狀態與限制」與容器說明改為與公開示範站現況一致
  - 結尾的「公開示範模式」改寫為「四、公開示範站」（訪客試用＋精簡維運說明），後續章節順延為五～七
  - 移除過時內容：GitHub environment 核准、DEPLOY_* Secret 待核對、FlowERP 參考路徑不存在、主機絕對路徑與網路名稱
  - 技術組成表補上 release.yml；Flyway 版本由 V1～V5 更正為 V1～V6
remaining:
  - README 截圖拍攝於 MINI-S017 介面改版之前，本任務不重拍
verification:
  passed:
    - node scripts/check-standard.mjs
    - git diff --check
    - gitleaks（origin/develop..HEAD）
    - README 相對連結逐一確認檔案存在
  not_run:
    - 產品測試（本任務只改文件，未修改程式）
    - 實際連線示範站（網址不寫入文件）
blockers: []
next_action: 本人審查 PR 後決定是否合併
---

# MINI-S018：README 與公開示範站現況對齊

## 問題

README 開頭、「三、目前狀態與限制」與 Docker 說明寫「只在本機示範、尚未部署」，與結尾的「公開示範模式」矛盾。結尾段落也已過時：仍寫 GitHub environment 核准、`DEPLOY_HOST` 等 Secret 待核對、FlowERP 參考路徑不存在；實際 `.github/workflows/release.yml` 是手動 workflow_dispatch、沒有 environment 核准，以 `DEV_SSH_*` 與 `DEV_CF_ACCESS_*` 經 cloudflared access 連線。另外 Flyway 已有 `V6__demo_generation.sql`，README 仍寫 V1～V5。

## 修改

- 開頭與重要原則加入公開示範站，「三」改寫上線狀態與容器說明，註明截圖早於 MINI-S017。
- 「四、公開示範站」：訪客試用步驟（提示文字、示範帳號、角色權限）、每小時重置的影響、下單與登入限流；維運重點（示範模式開關、demo 資料庫名稱規則、`--reset-demo` 三個條件、`TRUSTED_PROXIES`、手動部署且限 develop）。主機路徑、網路名稱與排程細節改指向 Infrastructure 的部署文件，不列私人路徑、網域或 Secret 名稱與值。
- 技術組成表補上 `release.yml`；設計重點表 Flyway 改為 V1～V6。
- 對照依據：`server/src/main/resources/static/demo.js`、`server/src/main/kotlin/tw/agentcraft/minimarket/demo/`、`deploy/.env.example`、`server/src/main/resources/db/migration/`、`.github/workflows/release.yml`。

## 限制

- 截圖未重拍，顏色與部分版面可能和 MINI-S017 後的畫面不同。
- 示範站上線狀態依派工者提供的事實與程式碼判斷，本任務未實際連線確認。
- 舊段落中的主機操作細節（Compose 路徑、cron 範例、記憶體上限）已移出 README，需以 Infrastructure 部署文件為準。
