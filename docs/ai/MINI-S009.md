# MINI-S009：正式環境容器化

日期：2026-12-09。分支：feat/MINI-S009-docker。任務依使用者指定編號登記；開始時 Git 工作目錄乾淨。

## 交付

新增 JDK 21 wrapper bootJar 多階段建置、非 root JRE 21 Alpine 執行映像與動態埠健康檢查。既有靜態資產直接包入 JAR，不需要 Node。production profile 綁定全介面、隱藏預設錯誤細節、Secure Session Cookie，保留本機預覽方式。Compose 提供 PostgreSQL 18 私有驗證庫與 loopback app、768MB 記憶體上限；Flyway 啟動遷移，沒有自動 seed。部署文件記錄共用資料庫、Tunnel、GHCR、回復與多實例限制，含 Claude 沙箱外驗證命令。

未修改產品 Kotlin、HTTP 契約、Migration 或 CI；未執行 Docker、連網、commit、push、合併及部署。參考 FlowERP 的 Dockerfile、Compose 與文件，沒有修改其他 Repo。

## 實際驗證

| 指令 | 結果 |
| --- | --- |
| `./server/gradlew -p server --offline test` | 失敗：Gradle wrapper 的 zip.lck 建立遭 Operation not permitted；未進入編譯，不能宣稱測試通過。依任務沙箱限制不升權重跑。 |
| `node scripts/check-standard.mjs` | 通過，0.2.1 引用一致 |
| `node workspace-packages/engineering-standard/scripts/check.mjs` | 通過，內容與格式一致；不是完整架構／靜態分析驗證 |
| `git diff --check` | 通過 |
| `git check-ignore deploy/.env` | 確認祕密檔被忽略 |

Docker build、Compose 格式、容器健康、migration、非 root、記憶體限制、HTTPS Cookie 與實際登入均未執行，請 Claude 依 [部署文件](../deployment/docker.md) 在沙箱外驗證。沒有預填成功結果。

## 交接

Portal workspace-management 全域進度在可寫範圍外，且使用者禁止修改其他 Repo，因此未同步；請由 Claude／管理者在沙箱外依本紀錄更新 MINI-S009 索引，標示容器設定待驗證、Gradle 受阻、未部署，不能記為正式環境已完成。此為待人工同步事項，不捏造已更新。

建議 commit：`feat(MINI-S009): 新增正式環境容器設定與部署驗證說明`。提交前檢查完整差異及敏感資訊；依使用者要求本輪不 commit。人工確認後才可合併或發布。
