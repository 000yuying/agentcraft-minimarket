# MINI-S005 本機登入邊界

`admin/Accounts` 擁有 store_accounts，提供 CLI 建立及 Spring Security 使用者載入；帳號採區分大小寫的 ASCII 使用者名稱／email。資料庫主鍵處理同時建立的重複帳號，密碼使用既有 Spring Security BCrypt（成本 12）；至少 12 字元、UTF-8 最多 72 位元組，拒絕超長避免截斷。沒有預設帳號、註冊 API 或密碼重設功能。

`AccountCommand` 由 Spring Boot 4 bootJar 內的 `PropertiesLauncher` 搭配 `-Dloader.main` 載入，是獨立命令列入口，以 `account-cli` profile 與 `WebApplicationType.NONE` 啟動相同應用與 Migration，關閉後離開。互動模式使用 Console.readPassword 隱藏並確認密碼；stdin 模式只讀一行密碼，不再確認，帳號與角色透過參數提供。Node 包裝僅轉換本機專用 PostgreSQL 的環境設定，不讀寫密碼檔。JVM 雜湊 API 接受 String，因此無法保證所有暫存記憶體可立即抹除；可變輸入陣列在完成／失敗時清除。

CLI 排除 `StoreSecurity`；獨立的 `PasswordConfiguration` 仍提供 `Accounts` 所需的 PasswordEncoder，不依賴 HttpSecurity，也不啟動 HTTP。已實測以 bootJar 建帳成功，過程不啟動 HTTP。

`StoreSecurity` 管理 Session、角色授權、登入限流與 CSRF。只排除原訪客寫入 API 的 CSRF，後台所有表單使用 Spring Security Token；Session Cookie 為 HttpOnly、SameSite=Lax，閒置 30 分鐘逾時。預覽僅綁定 loopback HTTP；若未來發布，必須另外配置 HTTPS 與 Secure Cookie。本輪不發布。

限流採不信任轉送標頭的來源 IP；15 分鐘視窗內第五次登入失敗後禁止再嘗試，成功清除計數。程序記憶體最多保留一萬個 IP，滿額時新來源暫停，逾期自動清除。限制為單程序且重啟會重設；本機工具無多節點需求。

`AdminController` 讀取商品與全部訂單摘要；不提供訪客訂單查詢 UUID 以外的新公開資料入口。MANAGER 可設定非負整數庫存，STAFF 唯讀；權限在 SecurityFilterChain 強制檢查。直接更新 products 是此小型單體的後台管理責任，與下單同樣由 PostgreSQL 資料列鎖協調；不修改訂單交易邏輯。商品與訂單既有權威仍為 orders 模組；沒有外部服務呼叫及新增依賴。

測試分為不連資料庫的 AccountTests（輸入與限流；JdbcTemplate mock 僅確認寫入雜湊）及真正 PostgreSQL／HTTP 的 AdminIntegrationTests。後者僅允許既有專用測試資料庫，會建立合成帳號與商品；不可對正式資料執行。完整證據及未驗證事項見任務紀錄。

匿名請求依 servletPath 決定處理方式：`/api/` 開頭回 403，其餘導向 `/login`，不依賴 Accept 標頭。登入成功由 successHandler 清除限流並導向 `/admin`。

`OpenApiContractTests` 不需資料庫，透過 MVC 自動掃描的 handlerMethods 與 `postman/specs/minimarket.json` 雙向核對 JSON API 路徑及方法；以 ResponseBody 語意及明確 text/html 宣告區別網頁，排除內建 /error。Actuator 使用獨立 mapping，不在此契約範圍。實測結果見任務紀錄。
