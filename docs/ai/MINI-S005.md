# MINI-S005：本機店家後台登入

日期：2026-12-07。分支 feat/MINI-S005-local-login，基底 MINI-S004 387e5b1。
範圍：PostgreSQL 帳號、互動建立帳號、Session 登入登出、店長／店員後台與測試。實作與技術驗收完成，已建立本機 Commit；未人工驗收、未推送、未合併、未發布。

## 實作與本輪修正

已提供本機建帳、登入登出、店長調整庫存及店員唯讀後台。帳號使用 V3 store_accounts 與 BCrypt(12)，無預設帳密；CLI 支援隱藏輸入／確認及 --password-stdin。Session 為 HttpOnly／SameSite，後台表單有 CSRF，同來源 IP 五次登入失敗後暫停十五分鐘；程序重啟清除 Session 與限流。測試僅使用合成帳密。

匿名請求現在明確以 servletPath 分流：`/api/` 開頭回 403，其餘導向 `/login`，不論 Accept 標頭。訪客 API 與原 CSRF 例外保留；移除被 successHandler 取代的 defaultSuccessUrl，登入成功仍清除限流並導向後台。

`MiniMarketApplicationTests` 的成功 Migration 預期由 2 改成 3，原因是本任務新增 V3；不是放寬檢查或排除失敗測試。Docker／Testcontainers 路徑已實測通過（見下方）。

新增一般單元測試 `OpenApiContractTests`：MVC 切片自動掃描控制器，以 mock 隔離 OrderService 與 JdbcTemplate，不載入資料庫。讀取原位置 `postman/specs/minimarket.json`，檢查 OpenAPI 3.1 與 paths 物件；從 RequestMappingHandlerMapping 取得 ResponseBody（含 RestController）的非 HTML 路由，排除內建 /error 與網頁／表單，正規化路徑參數及大寫方法，雙向列出規格與實作差異。Actuator 使用獨立 mapping，不屬此測試範圍。未新增 Gradle 依賴，使用已鎖定 Jackson 3。根 README 已補位置與測試名稱；鎖檔新增 api.openapi 宣告，兩項規範檢查仍通過。server/README.md 未修改。

帳號包裝腳本維持 `PropertiesLauncher` 搭配 `-Dloader.main=tw.agentcraft.minimarket.admin.AccountCommand`。檢查現有 bootJar，包含載入器、AccountCommand 與 PasswordConfiguration；入口以 account-cli profile、WebApplicationType.NONE 啟動，StoreSecurity 排除後仍有獨立 PasswordEncoder 供 Accounts 使用。實測建帳成功且未啟動 HTTP（見下方）。

## 技術驗收實際結果（2026-12-07，派工者 Claude 執行）

環境：Java 21（Temurin 21.0.6）、Gradle 離線快取、PostgreSQL 18.3（本機 Docker 容器，port 5440）。資料庫使用 MiniMarket 自己的 `agentcraft_mini_s004_test`／`agentcraft_mini_s004_preview`，並建立 MiniMarket 專用登入角色 `minimarket` 取得這兩個資料庫的擁有權；未使用其他產品的資料庫或帳號。連線密碼只存在本機環境變數，未寫入 Repo。

第一次跑 `npm run test:orders` 時 AdminIntegrationTests 有 4 項失敗：沒有 `Accept: text/html` 標頭的匿名 `/admin` 回 403 而非導向登入（瀏覽器會正常導向，但 curl／程式用戶端不會）。修正 StoreSecurity 的未登入處理後重跑全部通過。

| 指令 | 結果 |
| --- | --- |
| `./server/gradlew -p server --offline test -PunitOnly build --no-daemon` | 通過，20 項（AccountTests 8、CartQuoteTests 8、PricingTests 3、OpenApiContractTests 1） |
| `npm run test:orders`（`MINI_DATABASE_URL` 指向專用測試庫） | 通過，32 項；含 AdminIntegrationTests 8、GuestOrderTests 4 |
| `TESTCONTAINERS_RYUK_DISABLED=true ./server/gradlew -p server --offline test build --no-daemon` | 通過；MiniMarketApplicationTests 2 項（含 3 筆 Migration 斷言），外部資料庫類別依設計略過 |
| 契約測試反向驗證：暫時刪除規格的 `/api/products` 並加入不存在的 `/api/ghost` | 測試如預期失敗，列出「實作有、規格無：GET /api/products」「規格有、實作無：GET /api/ghost」；規格已還原 |

本機預覽實測（`npm run dev:store` 後以 curl 操作，合成帳號 manager@test.com／staff@test.com，密碼由環境變數傳入）：

- 建帳腳本 `--password-stdin`：店長、店員建立成功，結束碼 0，資料表只存 BCrypt 雜湊；重複帳號「帳號已存在」、短密碼及命令列 `--password` 參數均被拒，結束碼 1。
- 2026-12-07 修正：建帳參數解析抽成 `AccountArgs`，`--password-stdin` 放最前、中間、最後皆生效，另支援 `--key=value`；缺值時明確報錯（不再把 `--password-stdin` 吞成帳號或角色），stdin 模式缺帳號／角色時不改走終端提問。新增 `AccountArgsTests`（4 項）；以 `agentcraft_mini_s004_test` 實測三種位置皆建立成功（結束碼 0）、`--role --password-stdin` 失敗（結束碼 1），臨時帳號已刪除。全部 38 項測試通過（含資料庫整合測試）。
- 未登入 `/admin` 302 導向 `/login`；未登入私有 API 403；訪客 `/api/products` 200。
- 店長登入 302 至 `/admin`，看到庫存調整表單；調整庫存 302 並寫入資料庫；負數 400、不存在商品 404、缺 CSRF 403。
- 店員登入看到「店員（唯讀）」、沒有調整按鈕；帶有效 CSRF 偽造調整仍回 403。
- 登出導向 `/login?logout`，舊 Session Cookie 再存取 `/admin` 被導向登入；Session Cookie 為 HttpOnly、SameSite=Lax。
- 錯誤密碼與不存在帳號都導向同一個通用錯誤訊息；同 IP 五次失敗後，正確密碼也被暫停。
- 實測後已刪除兩個合成帳號、還原示範商品庫存並停止預覽（同時清除限流）。

其他：`node --check scripts/*.mjs`、`sh -n scripts/create-account.sh`、兩項工程規範檢查及 `git diff --check` 通過（Codex 執行）。

## 未完成與限制

1. 人工驗收（瀏覽器實際操作後台）未執行；`npm run test:browser` 與 Postman 集合 HTTP 執行本輪未跑。
2. 限流與 Session 存於單一程序記憶體，重啟即清除；未來發布需 HTTPS 與 Secure Cookie。
3. Portal workspace-management 全域進度由派工者另行同步；本 Commit 未推送、未開 PR。
