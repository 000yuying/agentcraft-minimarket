---
task: MINI-S014
branch: feat/MINI-S014-public-demo
status: review
updated: 2026-12-12
completed:
  - 示範設定、GET /api/demo、--reset-demo 交易式重置（24 項商品、40 筆範例訂單、兩帳號）
  - TRUSTED_PROXIES 真實訪客 IP、下單與寫入每 IP 限流、登入失敗鎖定
  - 前端示範提示、角色帶入帳密、頁首查訂單入口
  - release.yml 手動部署（與 FlowERP 相同的 Secret 與流程）
remaining:
  - Infrastructure 新增主機設定檔、部署腳本允許 minimarket、重置排程（INFRA-S010）
  - 主機實際部署與 Cloudflare 路由（本人操作）
verification:
  passed:
    - Gradle 全部測試（外部 PostgreSQL 51 項；Testcontainers 模式 53 項含 17 項依設計略過）
    - Node 測試（設定 3 項、示範 UI 2 項）、規範檢查、git diff --check
    - Docker 映像建置與啟動健康檢查；容器內 --reset-demo；/api/demo 與商品 API
  not_run:
    - 瀏覽器測試（併入本機預覽人工驗收）
    - GitHub CI 與實際 Cloudflare Tunnel 流量
blockers: []
next_action: 本人看過本機預覽後推送開 PR；INFRA-S010 完成後部署
---

# MINI-S014：公開示範模式與部署流程

## 規劃 AI 技術驗收與修正（2026-12-12）

Codex 沙箱無法下載 Gradle 依賴、也讀不到 FlowERP 參考檔（派工說明給的是主目錄路徑，主目錄不在 develop）。規劃 AI 在沙箱外驗收並修正：

- **重置資料**：原本只建 2 項合成商品、零訂單，後台沒有內容可看。改為讀取 `server/src/main/resources/demo/catalog.json`（與本機 `seed:demo` 共用），建立 24 項商品與 40 筆範例訂單（不扣庫存）。
- **登入頁 Session**：尚未登入的 Session（登入頁的 CSRF）沒有世代標記，被當成過期 Session 回 401，示範帳號無法登入。改為只讓「已標記且過期」的 Session 失效。
- **登入失敗鎖定**：維持原本導回 `/login?error`，不改成 429（表單登入，429 會變成空白頁）。
- **限流數值可設定**：`minimarket.throttle.orders-per-minute`（預設 10）、`writes-per-minute`（預設 60），整合測試調高，避免同一 IP 的測試互相影響。
- **Migration 數量測試**：改為讀取 migration 檔案數，不寫死。
- **部署**：`release.yml` 的 deploy job 改為與 FlowERP 相同（Cloudflare Access 服務 Token 加 SSH 強制指令，Secret 名稱相同）；主機設定檔移到 Infrastructure（`deploy/server/minimarket/compose.yaml`），不放在產品 Repo。
- 實測：容器啟動約 4 秒，閒置記憶體約 300 MiB。

以下為 Codex 的原始交接，部分內容已被上述修正取代。

## 實際修改

- `server/.../demo/Demo.kt`：示範設定、`GET /api/demo` 與交易式重置；`MiniMarketApplication.kt` 提供 `--reset-demo` 非互動入口，CLI 不啟動 HTTP。
- `server/.../demo/TrustedForwarding.kt`：驗證 IP／CIDR、剝除原始代理標頭、由右往左取第一個不可信 IP，再交給 Spring `ForwardedHeaderFilter(false)`；關閉 Boot 自動 forwarded 處理，避免二次採信。
- `server/.../demo/WriteThrottle.kt`、`admin/LoginThrottle.kt`、`orders/StoreSecurity.kt`：下單 10 次／分鐘、其他受保護寫入 60 次／分鐘、既有登入失敗鎖定回 429；均使用 Spring 處理後的 `remoteAddr`。
- `server/.../demo/DemoSessions.kt`、`V6__demo_generation.sql`、`OrderService.kt`：共用 PostgreSQL advisory transaction lock（140014）；下單與 Session 請求持共享鎖，重置持獨占鎖。資料庫世代使跨容器舊 Session／CSRF token 不再能使用。新增 Migration，未修改舊版 Migration。
- `static/demo.js`、`demo.css`、`index.html`、`store.js`、`store.css`、`AdminController.kt`：啟動載入示範資訊，頂端提示、雙角色能力說明與點選帶入帳密；欄位維持 password 型別。前端 API 失敗、逾時、404、格式錯誤均回復一般模式；沿用現有配色。頁首與頁尾「查訂單」直接開啟 `/#lookup` 查詢頁。
- `deploy/server/compose.yaml`：僅 app、外部 `db_net`／`web_net`、資料庫主機 `postgres`、無 ports，保留 768 MiB；`MINIMARKET_IMAGE`＋`MINIMARKET_TAG` 可切換 GHCR 或本機映像。本機 Compose 保留 postgres 服務，補示範環境變數。
- `.github/workflows/release.yml`：新增手動 target none／dev／prod，image 輸出短 SHA，deploy job 透過 environment 的 Secret 用 SSH 執行 `minimarket <短 SHA>`。**FlowERP 指定參考檔無法讀取，目前 Secret 名稱為暫定，尚未完成「與 FlowERP 相同」的驗收。**
- `postman/specs/minimarket.json`、README、進度與本交接：補示範 API、429、操作及限制；新增前後端測試。

## 設計決定與限制

公開示範使用新的 `MINIMARKET_*` 設定，不改舊 `MINI_DEMO_PASSWORD` 與 `--seed-demo` 的正式環境拒絕規則。新重置可在 production profile 使用，但必須通過示範模式、實際 `current_database()` 含獨立 demo 段落（以 `_`／`-` 分隔）、合格密碼三項閘門。重置資料為兩項合成商品、總庫存 200、零訂單、兩帳號；每次 bcrypt 雜湊不同，業務資料與登入結果一致。資料庫世代是安全控制，不隨業務資料回復舊值。

目前沒有獨立 token／伺服器購物車資料表；刪除訂單明細並使既有 Session 及其 CSRF token 失效。訪客瀏覽器的本機購物車無法由 CLI 清除，結帳仍會重新查價與驗庫存。限流為單一 app 的記憶體固定視窗，最多 10,000 組計數，容量用盡時拒絕新來源；重啟清除，不能用於多副本的全域限流。限流不因示範模式關閉而停用。

重置是主機外部排程，每小時執行容器命令；`MINIMARKET_DEMO_RESET_MINUTES` 僅顯示。CLI 使用與 app 相同映像與連線，交易鎖可跨容器協調，不使用 JVM 鎖。共享鎖涵蓋登入與已存在 Session 的請求，避免登入／後台寫入跨過重置邊界。現行 HTTP 流程為同步，未加入非同步寫入。

已查證 [Spring forwarded headers 文件](https://docs.spring.io/spring-framework/reference/web/webmvc/filters.html#filters-forwarded-headers) 與 [ForwardedHeaderFilter API](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/web/filter/ForwardedHeaderFilter.html)：Spring 會包裝請求並反映 remote address、scheme 等資訊，但不能自行辨識可信來源，因此須先清理代理標頭。另對照 [Tomcat Remote IP Valve](https://tomcat.apache.org/tomcat-11.0-doc/config/valve.html#Remote_IP_Valve)：預設信任私人網段不適合直接套用本案。此實作在 Spring filter 前驗證明確 IP／CIDR；空清單不信任任何代理，禁止 `*`、主機名稱與不合法 CIDR，保留右側可信鏈後的第一個訪客，忽略其左側偽造值，正規化 IPv6，清掉其餘 Forwarded／X-Forwarded 標頭。部署仍須實測 Cloudflare／cloudflared 的實際 XFF 鏈與來源位址，不能把程式測試當成主機網路驗收。

**記憶體未實測**：本輪依指定不執行 Docker，無法填入真實 RSS／容器使用量。768 MiB 為既有上限，並非本輪量測結果。規劃 AI 應記錄映像 SHA、主機容量、啟動／閒置／訪客負載／重置並行時的 `docker stats --no-stream`、OOM 與健康狀態；重置額外啟動一個同上限的 JVM 容器，主機須保留相應餘裕。

## 實際指令與結果

| 指令 | 結果 |
| --- | --- |
| `git status --short --branch` | 起始工作目錄乾淨，分支正確，追蹤 origin/develop |
| `node --test scripts/test-demo-ui.mjs scripts/test-local-env.mjs scripts/test-demo-account.mjs` | 8 項通過，0 失敗；含前端 API 故障回復、no-store 及舊建帳安全檢查 |
| `node --check server/src/main/resources/static/store.js`（另含 login.js、demo.js） | 通過 JavaScript 語法檢查 |
| `node scripts/check-standard.mjs` | 工程規範引用 0.2.1 一致 |
| `node workspace-packages/engineering-standard/scripts/check.mjs` | 內容與格式檢查通過，不代表全部架構或靜態分析通過 |
| `JAVA_HOME=… GRADLE_USER_HOME=/private/tmp/minimarket-s014-gradle ./server/gradlew -p server test -PunitOnly bootJar --console=plain` | Gradle 9.9.3 下載於 `services.gradle.org` 發生 `UnknownHostException`，未進入編譯；依指示停止嘗試。JAVA_HOME 使用已安裝的 Temurin 21 |
| OpenAPI JSON 結構檢查 | 新增 `/api/demo` 與下單 429 定義存在，JSON 可解析；非完整 OpenAPI lint |
| `git diff --stat`、`git diff --check` | 已先看差異統計；差異格式檢查通過，交接前再執行一次 |
| Portal 全域摘要同步 | 已準備僅修改 MiniMarket summary 的腳本；沙箱外寫入請求回覆 `approval request failed`，未成功執行 |

前端為原生 HTML／CSS／JavaScript，沒有獨立 bundler 或 npm build 指令；靜態資產由 `bootJar` 打包，因此前端資產語法已驗證，完整包裝建置仍隨 Gradle 受阻。最初前端測試曾因 CommonJS 載入 ESM 失敗，已改成 ESM 模組及測試並重跑通過。

## 已寫但未執行的後端測試

`DemoTests` 涵蓋 `/api/demo` 開關與 no-store、無效密碼為 null、三種閘門拒絕、代理無效值拒絕、兩訪客 IP 分開計數、左側偽造 IP／Forwarded 無效、不可信直連忽略標頭、下單第 11 次 429、受保護寫入第 61 次拒絕。

`DemoResetIntegrationTests` 使用可清空的 `minimarket_demo_test`，重置後下單、建立額外帳號，再重置比較商品／庫存／明細／帳號，兩帳號透過真實 Spring Security 登入，最後驗證重置使舊 Session 失效；另有雙連線測試，讓下單交易持鎖、確認重置等待，提交後再核對訂單歸零及庫存恢復。測試密碼為測試專用假值，不是部署帳密。設定 `MINI_DEMO_TEST_DATABASE_URL`、`MINI_TEST_DATABASE_USERNAME`、`MINI_TEST_DATABASE_PASSWORD` 後，於規劃 AI 環境執行 `./server/gradlew -p server test --tests '*DemoResetIntegrationTests'`。

## 未執行與下一步

- PostgreSQL 整合、重置與下單並行／回滾實測、Playwright、Docker 映像建置、GitHub CI：依分工不執行；交由規劃 AI。後端單元測試亦須在依賴可用環境先編譯及執行。
- Tunnel 真實 HTTPS、兩真實訪客 IP、偽造 XFF、每小時排程、共用 PostgreSQL 網路、映像健康與記憶體量測：尚未部署，待主機驗證。
- FlowERP 的 `docs/ai/ERP-S011.md` 與 release deploy job：指定根目錄不存在，已詢問目前路徑。暫定 `DEPLOY_HOST`、`DEPLOY_USER`、`DEPLOY_SSH_KEY`、`DEPLOY_PORT`；**啟用部署前必須核對，不宣稱相同**。
- Portal 全域進度未同步，請在有權限的環境將 MINI-S014 的實作、上述測試與阻礙補入 `workspace-management/state.json` 的 MiniMarket 摘要，保留既有歷史與人工驗收狀態。

## 待本人決定

功能方向已依指定實作，無新增產品決策。仍需提供可讀 FlowERP 參考位置，部署時選定域名／Tunnel 來源位址、專用示範資料庫與主機排程工作目錄；GitHub environment 核准規則由本人設定。人工驗收、合併與發布尚未授權。

## 建議 Commit 訊息（未執行）

```text
feat(MINI-S014): 加入公開示範重置、訪客限流與主機部署流程

原因：公開示範允許訪客直接下單，需保護庫存寫入並定期恢復資料。

修改：加入示範 API 與雙角色登入帶入、交易重置與 Session 世代、可信代理及 IP 限流、查訂單入口、共用資料庫 Compose 與手動部署 job。

測試：Node 8 項、JavaScript 語法與兩項規範檢查通過；Gradle 下載受 DNS 阻擋，後端編譯及整合、瀏覽器、Docker、CI 與記憶體驗證待補；FlowERP 部署慣例尚待核對。
```
