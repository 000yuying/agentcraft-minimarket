# MINI-S056 錯誤頁前端交接

用途：供派工者、審查者與本人核對實作、重跑測試及決定設計差異。2026-12-21；尚未完成瀏覽器與人工驗收。

## 開工核對

已讀 AGENTS.md、README、工程文件、專案進度、唯讀工單及設計稿 MMStatesError.dc.html／MMStatesErrorMobile.dc.html 的手機、電腦與 light／dark 定義。起始工作樹乾淨，分支為 feat/MINI-S056-error-pages-frontend，未發現 .codegraph。

原本只有使用 Hero 排版的 404；未提供 500、403、維護畫面。設計稿的「已收到通知」、購物車保存保證、固定維護期限、維護期間照常出貨、LINE 聯絡、店員可出貨／修改優惠碼等，與目前資料及唯讀店員權限不一致。不可照抄為事實。

Security 允許 ERROR 派送，但 /error/*.html 直接網址並未匿名開放；403 安全過濾器派送與維護切換仍需後端工單驗證，不以靜態檔存在宣稱整合成功。API JSON 錯誤仍由原契約處理。

## 修改

- static/error/404.html：品牌頁首、錯誤碼、回首頁與商品搜尋區連結。
- static/error/500.html：系統錯誤、GET 重新導覽、回首頁、停用 LINE。
- static/error/403.html：後台頁首、權限提示、回訂單與首頁、停用切換帳號。不推定目前角色。
- static/error/503.html：維護遮陽棚、GET 重試、回首頁；因無維護可用狀態，停用查單及 LINE，明列缺少期限等資料。503 為 Spring 慣用靜態錯誤頁檔名，不代表已啟用維護模式。
- 共用既有 tokens、品牌標誌、自帶字型及 theme.js，手機直排操作、淺深／系統主題；CSS 留在 HTML，避免新增未列公開白名單的資源而使匿名錯誤頁載入失敗。
- 重試為 GET 連結，不使用 reload 重送 POST，不自動重試下單，不改寫購物車。
- 未加依賴，未改 Kotlin、API、Portal，未 commit／push。

## 尚待本人決定（相關部分停止）

1. 稿中的通知、維護期限、出貨與購物車承諾：選項一維持明列資料缺漏的中性說明；選項二待後端提供狀態與保證後還原稿文案。建議一。
2. 403 切換帳號：選項一保留停用並說明；選項二另案定義登出與重新登入流程。建議一。
3. 圖示：現有 sprite 無稿中的鎖頭／扳手，暫以既有 Lucide 警告／商店圖示顯示；選項一沿用既有；選項二核准後補入相同 Lucide 鎖頭／扳手。建議二，尚未擴充圖示資產。
4. 維護入口及錯誤派送：選項一由後端工單接線後整合驗收；選項二先將本次交付限為靜態畫面審查。建議一。本次未實作後端接線，也未宣稱達成畫面一致的最終驗收。

## 測試紀錄

- `node --test scripts/test-error-pages.mjs`：6 項通過，涵蓋資源、無假造承諾、缺資料停用、GET 重試與直接預覽備援。
- `npm run test:redesign`：16 項通過；其中既有色票測試檢查淺深色文字對比。
- `npm run test:config`：3 項通過。
- `node scripts/check-standard.mjs` 與 `node workspace-packages/engineering-standard/scripts/check.mjs`：通過；僅代表規範引用一致。
- `node --check scripts/test-error-pages.mjs`、`node --check scripts/test-error-pages-browser.mjs`、`git diff --check`：通過。
- 型別檢查：專案為原生 JavaScript，無 typecheck 指令與 TypeScript 工具；未新增依賴，未執行型別檢查。語法檢查不能視為型別檢查。
- 單元／建置：執行下列 Gradle 指令，wrapper 因 services.gradle.org DNS 失敗，尚未編譯。沙箱外申請遭 approval request failed 拒絕，未重試下載。
- 瀏覽器：`node scripts/test-error-pages-browser.mjs` 在 listen 127.0.0.1 遭 EPERM，未進入 Chromium。腳本涵蓋四頁 × 390／1440 × 淺深，無水平溢位、44px、實際文字對比 4.5:1、鍵盤焦點、停用操作、主題切換及 JS 錯誤；未宣稱通過。

派工者在可監聽本機、已有 Playwright Chromium 與 Java 21 的環境重跑（不需資料庫的靜態畫面測試）：

```sh
node scripts/test-error-pages-browser.mjs
# 若瀏覽器另置快取，先設定 PLAYWRIGHT_BROWSERS_PATH 為既有路徑。
# 若沿用既有 Playwright 模組，設定 MINI_PLAYWRIGHT_MODULE 為該模組入口。
JAVA_HOME=/Library/Java/JavaVirtualMachines/temurin-21.jdk/Contents/Home GRADLE_USER_HOME=/private/tmp/agentcraft-gradle ./server/gradlew -p server --offline test bootJar -PunitOnly --no-daemon
```

Gradle 需已有 9.9.3 distribution 與鎖定依賴快取；缺快取時由派工者依環境取得。之後另以真實 Spring 驗證匿名 HTML 404／500、店員 403、API JSON 不變、維護啟閉與交易不重送。本腳本不替代上述整合驗證。尚未重跑資料庫整合、截圖或人工驗收。

差異已人工檢查新增頁面與腳本，未加入憑證、個資或環境值；無專用 secret 掃描工具，不宣稱完整敏感資料掃描。Portal 依使用者範圍限制未更新，由派工者同步。本任務仍待瀏覽器、建置、設計差異核准、Code Review 與人工驗收。


## 44×44px 操作範圍修正（2026-12-21）

依派工者真實 Chromium 第 30 行失敗回報，保留本工作樹所有未提交成果進行修正。四頁逐一檢查：頁首品牌連結、商店導覽（403 無導覽）、主題按鈕、主要與次要操作，以及停用按鈕；四頁目前均無頁尾或頁尾連結。原頁首導覽僅設 `min-height:44px`，未限制寬度，「查訂單」在 14px 字級可能不足 44px；本輪未能取得 Chromium 實測尺寸，不將此推估列為量測結果。

四頁各新增 `a,button` 規則，使用 inline-flex、至少 44px 寬高並禁止 flex 縮小，保留既有主要操作 48px／手機 52px 高度及手機隱藏導覽。規則適用整頁，包含未來置於頁尾的連結與按鈕。未改共用 tokens、後端或依賴。

瀏覽器測試仍檢查整份文件所有可見 `a,button`，包含停用按鈕；失敗訊息補上錯誤頁碼、視窗寬度、主題、標籤、元素文字、aria-label 與實際寬×高，空文字的主題按鈕亦可辨識。

本輪驗證：

- `node --test scripts/test-error-pages.mjs`：6 項通過。
- `node --check scripts/test-error-pages-browser.mjs`：通過。
- 兩項工程規範檢查與 `git diff --check`：通過。
- `node scripts/test-error-pages-browser.mjs`：修改前後均因監聽 `127.0.0.1` 遭 `EPERM`，未進入 Chromium。沙箱外執行申請遭自動審核拒絕（`approval request failed`）；仍需派工者在可監聽本機的環境重跑既有 16 組測試，不宣稱瀏覽器通過。

未 commit／push，未新增依賴。Portal 全域進度超出可寫範圍，本輪未同步，由派工者接手。

## 派工者驗收（2026-12-21）

Node 測試、瀏覽器檢查與建置通過。未驗證：部署環境實際觸發各錯誤碼。
