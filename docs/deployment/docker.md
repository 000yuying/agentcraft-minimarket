# MINI-S009：正式環境容器設定

已於 2026-12-09 在本機實測（Docker，arm64）：映像 281MB；PostgreSQL 18 健康檢查通過後 Flyway 套用 5 個 migration；`/actuator/health`、`/`、`/api/products` 回 200；管理頁未登入轉至 `/login`；Session Cookie 帶 `Secure; HttpOnly; SameSite=Lax`；容器以 uid 10001 執行，啟動後記憶體約 273MiB／768MiB。部署主機為 x86，CI 建置時需指定 `--platform linux/amd64`。

## 映像與執行方式

多階段 Dockerfile 使用 JDK 21 與 `server/gradlew` 建置 bootJar，最終僅複製 JAR 至 eclipse-temurin 21 JRE Alpine，以 UID／GID 10001 執行。選擇 Alpine 是為了使用 shell／wget 檢查健康，比 distroless 多出基礎工具，但不必另寫 Java 健康檢查程式。基底標籤尚未鎖定 digest，正式建置應記錄實際 digest 並定期更新。

購物頁的 HTML、CSS、JavaScript、商品圖片已在 `server/src/main/resources/static`，後台由 Controller 產生 HTML；Gradle 會將靜態資產與 Migration 包入 JAR，不需要 Node 建置。容器不執行 `scripts/dev-store.mjs`。

映像預設啟用 production profile，監聽 `0.0.0.0`，沿用 application.properties 的 APP_PORT 設定（預設 8140）。EXPOSE 僅為中繼資料；Compose 同步主機與容器埠，主機只發布 loopback。健康檢查呼叫既有 `/actuator/health`，包含資料庫健康貢獻者，但不能替代購物及登入驗收。

Compose 限制 app 記憶體 768MB。JAVA_TOOL_OPTIONS 設定初始 heap 為容器記憶體 20%、最大 60%（約 461MiB），剩餘供 metaspace、code cache、執行緒與原生記憶體使用；OOM 時結束程序讓 restart policy 重啟。這是 4GB 主機共存的起始設定，並非負載測試結果；仍須量測尖峰、控制 PostgreSQL 與其他容器用量，避免全機耗盡記憶體。

production profile 隱藏錯誤訊息、例外名稱、binding errors、堆疊與預設 Whitelabel 頁，僅開放 health actuator，Session Cookie 為 Secure，原有 HttpOnly／SameSite=Lax 保留。現行程式沒有獨立的開發頁面或 Swagger／H2 Console；購物、登入及後台是產品頁，保留使用。伺服器日誌仍須限制存取。

## 環境變數

| 名稱 | 用途 |
| --- | --- |
| APP_PORT | 應用程式監聽與 loopback 發布埠 |
| POSTGRES_DB | 本機驗證 PostgreSQL 初始化資料庫名稱 |
| POSTGRES_USER | 本機驗證 PostgreSQL 初始化帳號 |
| POSTGRES_PASSWORD | 本機驗證資料庫密碼，也供 app 連線使用 |
| DATABASE_URL | JDBC PostgreSQL 連線位置；本機 Compose 由資料庫名稱組成，正式改指向共用資料庫 |
| DATABASE_USERNAME | 應用程式專用資料庫帳號；本機 Compose 由初始化帳號帶入 |
| DATABASE_PASSWORD | 應用程式資料庫密碼；本機 Compose 由初始化密碼帶入 |
| SPRING_PROFILES_ACTIVE | 啟用 production 正式設定 |
| JAVA_TOOL_OPTIONS | JVM 容器記憶體比例與 OOM 行為；映像提供預設，可於正式配置調整 |

所有祕密只填入不受版本控制的 `deploy/.env`；範本留空，密碼以 `openssl rand -hex 32` 產生。Compose 不讀取根目錄開發用 .env。Compose 插值仍會優先取用 shell 的同名環境變數，執行前須清除同名變數，避免蓋過指定環境檔；不要分享含祕密的 config 展開結果。不要將環境檔 COPY 到映像。

## 本機驗證（由 Claude 在沙箱外執行）

從 Repo 根目錄執行，需 Docker Engine、Compose v2 及首次下載依賴的網路。先複製範本，自行填入專用資料庫名稱、帳號與新產生的密碼。

```sh
cp deploy/.env.example deploy/.env
chmod 600 deploy/.env
# 編輯完成後：僅檢查格式，不輸出祕密
docker compose --env-file deploy/.env -f deploy/compose.yaml config --quiet
docker compose --env-file deploy/.env -f deploy/compose.yaml build --pull
docker compose --env-file deploy/.env -f deploy/compose.yaml up -d
docker compose --env-file deploy/.env -f deploy/compose.yaml ps
docker compose --env-file deploy/.env -f deploy/compose.yaml logs app
curl --fail http://127.0.0.1:8140/actuator/health
curl --fail http://127.0.0.1:8140/
curl --fail http://127.0.0.1:8140/store.js
curl --fail http://127.0.0.1:8140/products/oolong.webp
curl -i http://127.0.0.1:8140/does-not-exist
docker compose --env-file deploy/.env -f deploy/compose.yaml exec app id
docker compose --env-file deploy/.env -f deploy/compose.yaml exec app sh -c 'echo "$JAVA_TOOL_OPTIONS"'
docker compose --env-file deploy/.env -f deploy/compose.yaml exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB" -c "SELECT version, success FROM flyway_schema_history ORDER BY installed_rank" -c "SELECT count(*) FROM products"'
./server/gradlew -p server --offline test
```

確認兩個容器 healthy、app UID 非零、PostgreSQL 沒有發布埠、app 只綁 loopback、Migration V1～V5 成功、空白新庫商品數為零、錯誤回應沒有堆疊。自訂 APP_PORT 時同步調整 curl URL，重建 app 後再確認健康。重新啟動應不重複套用 Migration。首次 Gradle 無快取時需移除 `--offline` 下載依賴，再重跑指定離線測試。

本機 HTTP 可驗證健康與靜態頁；Secure Cookie 的登入流程須透過 HTTPS Tunnel 驗證，保持正式設定不變。透過 HTTPS 檢查登入頁回應的 Set-Cookie 具有 Secure、HttpOnly、SameSite=Lax，再以自建帳號驗證 CSRF、登入登出與角色操作。映像含既有建帳入口，可互動執行（不把密碼放參數）：

```sh
docker compose --env-file deploy/.env -f deploy/compose.yaml run --rm --no-deps --entrypoint java app -Dloader.main=tw.agentcraft.minimarket.admin.AccountCommand -cp /app/app.jar org.springframework.boot.loader.launch.PropertiesLauncher
```

停止保留資料：`docker compose --env-file deploy/.env -f deploy/compose.yaml down`。只有確認為可拋棄驗證庫後才加 `--volumes`，這會刪除資料。

## Migration 與示範資料

現有 Spring Boot Flyway starter 與 classpath `db/migration` 會在啟動時自動遷移，production 明確保持 enabled；失敗時 app 不應就緒，無須額外 migrate 服務。Migration 沒有插入展示商品／訂單（V5 只更新既有圖片路徑）。正式映像不包含 seed 腳本，也不會因商品為空而自動 seed。

示範資料只在可拋棄的本機預覽庫手動執行：先依 README 啟動本機預覽、由秘密環境設定符合腳本白名單的 MINI_DATABASE_URL，再執行 `npm run seed:demo`。腳本會刪除並重建商品與訂單，保留帳號；不可對正式庫執行或移除白名單限制。容器驗證庫預設維持空白。

更新前先備份並驗證可還原性。多實例啟動雖由 Flyway 資料庫鎖協調，仍須安排單一版本先完成 migration，再啟動其他實例，確認新舊程式對 schema 相容。回復舊映像不會回復 schema；不可手改已套用的 SQL 或任意 clean／repair，需使用向前修正遷移或經演練的備份還原。

## 正式環境改接共用 PostgreSQL

本機 postgres 只用於驗證；POSTGRES_USER 為初始化管理帳號，不是正式最低權限範本。正式配置移除 postgres 服務、volume 與 app 的 depends_on，由管理者預建 MiniMarket 獨立資料庫與專用帳號，授予自身 schema 的連線、DDL（供啟動 migration）及產品 DML 權限，不授予其他專案或全機管理權限。改以受控 Docker 網路連接共用 PostgreSQL 18，從 deploy/.env 帶入 DATABASE_URL／DATABASE_USERNAME／DATABASE_PASSWORD；不得使用容器內 localhost 指向別的容器。資料庫不發布主機埠。PostgreSQL 18 的本機 volume 掛載點為 `/var/lib/postgresql`，初始化值僅對空 volume 有效，改 .env 不會變更既有帳密。

伺服器配置移除 build，改為私人 GHCR 的固定版本 image（建議 digest），只 pull 後啟動；本任務未修改 CI 或推送映像。cloudflared 若在主機執行，origin 指向 loopback app 埠；若為容器，加入可達 app 的網路並指向 app 服務埠，不要使用其容器自身的 127.0.0.1。對外使用 HTTPS，保留 Host 與 X-Forwarded-Proto，主機不開 80／443。production 信任 forwarded headers，因此 origin 僅能由受信任代理存取，不可直接暴露公網。

## 已知限制

Session 與登入限流仍在單一程序記憶體內，重啟失效，未驗證多實例或負載。健康檢查失敗只標為 unhealthy，Docker restart policy 不會因此自動重啟仍存活的程序，須由維運監控處理。映像、記憶體適足性、HTTPS Cookie 與 PostgreSQL 18 實際相容性均待沙箱外驗證；不宣稱可直接營運完整電商。備份、共用資料庫部署、Tunnel、GHCR 權限與 CI 建置屬後續工作。
