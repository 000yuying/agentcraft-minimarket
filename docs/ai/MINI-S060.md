# MINI-S060 基礎元件與配色交接

2026-12-15；分支 `feat/MINI-S060-ui-foundation`，起點 `0e00af0`。狀態：待 Code Review；有存取限制與畫面驗證缺口，尚未畫面驗收。未 commit、push、merge 或部署。原有未追蹤 `docs/design/foundation.md` 保留未修改。無 `.codegraph/`，未使用 CodeGraph。

## 修改範圍

- `server/src/main/resources/static/tokens.css`：修正與補齊淺／深／系統色票。
- 同目錄 `ui.css`：共用按鈕、篩選、底線分頁、標籤、輸入、商品卡、抽屜、dialog、頁首、側欄、復原、狀態與骨架樣式。僅使用 CSS 色彩變數。
- 同目錄 `ui.js`：原生模態開啟／關閉焦點復原；復原提示 8 秒、聚焦時停止倒數。
- 同目錄 `ui-kit.html`、`ui-kit.js`：淺深色各一份 iframe 展示；按鈕各尺寸／LINE／圖示與一般、hover、focus、停用、載入樣本，輸入錯誤、狀態頁與商品卡，dialog／抽屜實際操作。
- `scripts/test-ui.mjs`：Node 內建測試，涵蓋色彩對比、主題一致性、元件色碼約束、模態焦點與復原事件。
- `package.json`：新測試加入既有 `test:redesign`。
- `docs/progress.md` 與本交接文件。

既有頁面零替換；後端、業務邏輯、依賴與 lockfile 均未改。店面與後台後續可共用 `ui.css`，本輪未引入以免影響既有畫面。以派工規格中的設計值實作，沒有複製設計稿程式碼，也沒有讀取原始設計稿。

## Tokens 新增／修正（淺色 / 深色）

右欄除下列刻意差異外，採 `docs/design/foundation.md` 配色表值；新增字級、圓角、陰影採該規格元件表。`—` 表示原本無該變數；深色未覆寫者繼承淺色。

| Token | 修改前 | 本輪值（設計稿依據或差異見下） |
| --- | --- | --- |
| `--ac-line-green` | — / — | #06C755 / #06C755 |
| `--ac-on-line` | — / — | #2A0E06 / #2A0E06 |
| `--ac-heading` | — / — | ui-serif,Georgia,"Noto Serif TC",serif / ui-serif,Georgia,"Noto Serif TC",serif |
| `--ac-drawer-shadow` | — / — | -20px 0 50px -20px rgba(0,0,0,.4) / -20px 0 50px -20px rgba(0,0,0,.4) |
| `--ac-f17` | — / — | 17px / 17px |
| `--ac-f26` | — / — | 26px / 26px |
| `--ac-r6` | — / — | 6px / 6px |
| `--ac-r14` | — / — | 14px / 14px |
| `--ac-blush-bg` | — / — | #FBE9E1 / #3A231B |
| `--ac-on-kraft` | — / — | #2B231D / #F3EADD |
| `--ac-selected` | — / — | #FBEFE9 / #2E1F18 |
| `--ac-side` | — / — | #F5EFE4 / #1D1813 |
| `--ac-panel` | — / — | #2B231D / #221C16 |
| `--ac-panel-text` | — / — | #FAF6EF / #F3EADD |
| `--ac-skeleton` | — / — | #ECE3D4 / #2A231C |
| `--ac-skeleton-alt` | — / — | #F4EEE3 / #221C16 |
| `--ac-kraft` | #E3D3B8 / #3A3027 | #E3D3B8 / #3A2E22 |
| `--ac-leaf` | #5E7151 / #A3B88F | #5E7151 / #4F6044 |
| `--ac-art-bg` | #E3D3B8 / #2E261F | #E3D3B8 / #3A2E22 |
| `--ac-success` | #4E5F43 / #A3B88F | #4A5A40 / #A9BC97 |
| `--ac-success-soft` | #E9EEE4 / #232B1D | #E6EBDF / #26301F |
| `--ac-danger-soft` | #FBE7E7 / #3A1E1E | #FBEAE4 / #3A1E16 |
| `--ac-focus` | #2B231D / #F3EADD | #2B231D / #6CB6FF |
| `--ac-disabled-bg` | #ECE4D7 / #2E261F | #EFE8DC / #262019 |
| `--ac-disabled-text` | #6B5D4F / #BBAA95 | #716454 / #9C8E7C |
| `--ac-backdrop` | #2B231D80 / #000000A6 | rgba(43,35,29,.45) / rgba(0,0,0,.6) |

深色 `data-theme=system` 同步相同變數，測試逐項比對。既有 `page/bg` 保留對應設計稿 `bg/card`；`success/success-soft` 對應 `ok/okBg`，`leaf` 對應 `tea`。不另建同義別名，無必須改名建議。

## 刻意差異與待本人決定

1. 焦點：淺色沿用 `#2B231D`；深色修為稿 `#6CB6FF`。淺色未採稿藍色是規格要求的對比修正，待本人確認。
2. LINE：保留稿 `#06C755`，白字對比不足，改用 `--ac-on-line:#2A0E06` 深字並明列 LINE 字樣；待本人確認替代方向。
3. 淺色停用文字：稿 `#7A6D5E` 在稿底 `#EFE8DC` 只有 4.129:1；改為 `#716454`，以遵守本任務所有文字 4.5:1。深色維持稿 `#9C8E7C`。首次測試失敗後修正，未隱藏失敗。
4. 篩選直接採高 44px（稿 40px），以滿足觸控；元件最小寬度 44px。主要按鈕 52、小 44、次要 48；圖示 44×44。
5. 不下載字型，標題採 ui-serif / Georgia / Noto Serif TC 系統近似，內文保留原有本機清單，展示數字設定 tnum。與 Fraunces／Inter 設計稿有差異。
6. 錯誤前景沿用 `#B3261E`／`#FF7B72`（稿未指定）；hover 採品牌內框，未將沒有定義的 hover 色當成設計稿值。
7. 新增 `--ac-drawer-shadow` 與稿一致；未改既有 `--ac-drawer:420px`，新抽屜元件使用規格 460px，避免影響既有頁面。

## 存取與展示缺口

`StoreSecurity.kt` 第 35～36 行只對列出的靜態檔 permitAll，新 `/ui-kit.html`、`/ui-kit.js`、`/ui.js`、`/ui.css` 均落入 authenticated：匿名不會直接公開，但正式環境登入者仍可能存取，**尚未符合「只在開發／示範」的嚴格限制**。為遵守不改後端，本輪不改 Security。建議後續由本人核准後，在 Security 對這四條路徑依開發 profile／demo 設定判斷，其他環境 denyAll；不要使用前端隱藏作為安全限制。開發可使用靜態伺服器預覽，正式 Spring Boot 則需登入。此頁未加入任何既有導航。

所有元件類型已有基礎實作，複合元件另列一般、hover、focus、停用、錯誤與載入中的靜態矩陣。尚未做：抽屜拖曳手勢、動態分頁面板切換（目前只切換選取樣式，規格未要求實際面板業務）。拖曳把手僅視覺提示，關閉可按鍵盤 Escape 或按鈕；頁首、側欄與狀態建議動作為展示用途。標籤與骨架是非互動元素，不給 hover／disabled 行為。展示頁不接真實購物、搜尋、查單與後台資料。

原生 dialog 預期提供模態焦點限制與 Escape，關閉復原觸發者焦點；本輪單元測試驗證呼叫與還原，未以瀏覽器確認原生行為。不可將 Node 替身測試視為完整鍵盤、手機或無障礙驗收。

## 實際測試輸出

- 首次 `node --test scripts/test-ui.mjs`：tests 4、pass 3、fail 1，停用文字對比 4.129254982391542；修色後納入指定測試重跑。
- `npm run test:redesign && npm run test:theme`：前者 tests 13、pass 13、fail 0；後者 tests 5、pass 5、fail 0，exit 0。
- `node --test scripts/test-demo-ui.mjs scripts/test-product-images.mjs`：tests 6、pass 6、fail 0，exit 0。
- `npm run test:config`：tests 3、pass 3、fail 0，exit 0（雖非介面元件測試，屬既有前端網址前置設定）。
- `npm run test:browser`：exit 1；`Error [ERR_MODULE_NOT_FOUND]: Cannot find package 'playwright'`。工作樹沒有安裝既有依賴，未新增套件；未進入瀏覽器與 API 操作。此腳本亦需要正在執行且有商品資料的服務。
- `node scripts/check-standard.mjs`：工程規範引用 0.2.1：一致。
- `node workspace-packages/engineering-standard/scripts/check.mjs`：工程規範 0.2.1：內容與格式檢查通過。僅規範引用檢查。
- 新增 `ui.js`、`ui-kit.js` 的 `node --check` 通過；`git diff --check` 通過。
- package.json 無前端 build/typecheck；test:orders 與 test:postman 需要後端資料服務，本輪未執行。無後端修改，未執行 Gradle。

**尚未畫面驗收**：缺 Playwright 依賴，未開瀏覽器、未截圖、未執行 axe，未宣稱全部文字場景／實際螢幕鍵盤驗收通過；色彩測試僅涵蓋列出的主要文字組合。

Portal 全域進度不在本工作樹可寫範圍，本輪未同步；請接手者依本文件同步 MINI-S060 為待 Code Review 並保留上述缺口，勿標為已完成或待部署。


## 初驗修正（2026-12-15）

保留工作樹既有未提交基礎元件改動，在原分支修改；唯讀參考 MiniMarket、MMCategory、MMCartDrawer、MMCartDrawerMobile、MMStatesSystem、MMStatesError 的層級與狀態，未搬 HTML 或行內樣式。

逐項做法：

1. 按鈕（含 LINE、圖示與新增品牌變體）載入時保留原文與可及名稱，以絕對定位轉圈取代可見原文，不改 padding／尺寸；輸入框加虛線框及關聯的「載入中，請稍候」status。`prefers-reduced-motion:reduce` 停止旋轉，保留靜態提示。展示各按鈕狀態使用相同文字，便於比對尺寸。
2. 商品加入鈕移到圖片區右下角的小膠囊，保留 44px 觸控高度、缺貨停用與商品可及名稱。
3. 抽屜補標題列、SVG 關閉鈕與小計；內容獨立捲動，底部區域不縮小，主要按鈕整列寬，補手機安全區。原生 dialog、Escape 與焦點復原邏輯保留。
4. 五種狀態改用圓底線條 SVG（購物袋、搜尋、文件、錯誤、離線）；搜尋無結果補綠茶／烏龍茶／茶包建議膠囊，僅展示不接真實搜尋。
5. 深色／系統深色 `--ac-skeleton` 改為 `#514235`，`--ac-skeleton-alt` 改為 `#3A3027`（原 `#2A231C`／`#221C16`）。提高與深色卡片 `#221C16` 的明度差，避免骨架與底色融合；淺色維持原值。深底本身已很暗，因此採較亮的棕色以加強可見性，而非繼續降低明度。
6. 新增 `ui-button--brand`，引用品牌紅及品牌上文字變數，展示全部狀態，套用「開始逛逛」與「前往結帳」。色彩組合加入 4.5:1 測試。
7. 頁首漢堡、搜尋及購物袋均改為 24px SVG；搜尋不再用小字元。狀態 SVG 為 32px，皆隱藏於輔助科技，按鈕保留 aria-label。
8. 小螢幕欄寬可縮至容器寬、頁首允許換行；保留淺深色 iframe 展示。所有元件色彩均引用 `--ac-*`，不新增套件、外部字型或圖片，不改後端。

本輪實際測試：

- `npm run test:redesign && npm run test:theme`：`tests 14 / pass 14 / fail 0`；`tests 5 / pass 5 / fail 0`，exit 0。
- `node --test scripts/test-demo-ui.mjs scripts/test-product-images.mjs`：`tests 6 / pass 6 / fail 0`，exit 0。
- `npm run test:config`：`tests 3 / pass 3 / fail 0`，exit 0。
- `node scripts/check-standard.mjs`：`工程規範引用 0.2.1：一致。`
- `node workspace-packages/engineering-standard/scripts/check.mjs`：`工程規範 0.2.1：內容與格式檢查通過。`
- 新增不需資料庫的 `node scripts/test-ui-browser.mjs`，預設使用已安裝 Playwright，也可用 `MINI_PLAYWRIGHT_MODULE` 指定既有模組。涵蓋淺深色 × 1440／390px、水平溢位、六種按鈕切換載入尺寸、減少動態、輸入提示、長內容抽屜底部及 Tab／Escape／關閉焦點復原。
- 借用工作空間既有 Playwright 執行上述腳本：exit 1，`Error: listen EPERM: operation not permitted 127.0.0.1`。沙箱外執行申請遭自動核准流程拒絕：`approval request failed`，未提供進一步原因；未進入瀏覽器斷言，不能視為通過。未安裝套件。
- JavaScript 語法與差異空白檢查結果見下方最終核對。

未做／限制：次要修正均已實作；1440／390px 真實畫面、旋轉外觀及鍵盤測試因執行權限未驗證，尚待人工初驗。沒有執行需資料庫的既有商店 browser／orders／postman 流程，也未跑後端測試；未處理先前已記錄的展示頁環境存取限制，因本工單禁止修改後端。Portal 全域進度位於本工作樹外，超出可寫範圍未同步，請接手者以本段同步索引。未 commit、push、切換分支、合併或發布。

最終核對：`node --check` 檢查 `ui-kit.js`、`ui.js`、`scripts/test-ui-browser.mjs` 均 exit 0；`git diff --check` exit 0、無輸出。既有未提交檔案均保留，`docs/design/foundation.md` 未修改。

## 圖示與字型修正（2026-12-15）

依本人最新決定，取代上述「不下載字型、系統襯線及自繪圖示」做法。唯讀參考設計畫板 AgentCraft 七個產品設計提案的 MiniMarket、MMCartDrawer、MMStatesSystem、MMStatesError，未搬設計稿 HTML。

- 新增 Lucide 原始圖形 sprite 與 `icons/icon.js`，元件、店面搜尋／購物袋、商品加入／分類備援、數量、進度、關閉、服務與主題切換改用同一組資源。圖示使用 1.8 線寬、round 端點／接合、currentColor、aria-hidden；品牌圖案保留。`ui.js` 重新匯出 icon，店面改用 module 載入獨立圖示 helper，避免匿名店面依賴受保護的展示頁程式。
- 自帶 Inter、Fraunces 與共通規則的 JetBrains Mono latin 可變字型、完整授權，`@font-face` 使用 Fontsource 各套件 latin unicode-range、100–900、swap。Inter 為介面起始字型、中文使用系統字；Fraunces 僅套用 MiniMarket 品牌字；識別碼使用 JetBrains Mono。第三方版本、來源與授權見 `docs/third-party-licenses.md`。
- 標題改無襯線，狀態標題為 20px／700；404、500 為 Inter 800 品牌紅大字。頁首 hover／focus 矩陣只示範第一顆圖示按鈕，停用圖示只退色，不加圓框。品牌按鈕 hover 使用 brand-strong，狀態按鈕固定 44px，輸入提示定位於欄位下方，避免載入欄位上移。
- 唯一後端變更：`StoreSecurity.kt` 的既有 permitAll 靜態資源清單加入 `/fonts/**` 與 `/icons/**`，僅允許匿名讀取靜態字型與圖示。API、交易及業務設定未改。
- 範圍限制：`AdminController.kt` 產生的後台 SVG 與登出勾號仍保留，因本輪明定不得修改後端（僅例外允許靜態資源 Security）；不能宣稱整個後台已全面替換。既有展示頁存取環境限制亦未調整。

實際驗證：

- 首次 redesign 因測試以 classic script 執行新 module 而失敗；調整測試注入實際 icon helper 後，兩個仍期待舊符號的斷言失敗，更新為檢查 Lucide 與原狀態文字後通過。
- `npm run test:redesign && npm run test:theme`：16／16、5／5 通過。新增禁用符號、自繪 path、sprite 名稱、線條設定、授權、WOFF2 檔頭、字型路徑／宣告與 Security 公開路徑檢查。
- `npm run test:config`：3／3 通過；`node --test scripts/test-demo-ui.mjs scripts/test-product-images.mjs`：6／6 通過。
- `node scripts/check-standard.mjs` 與 `node workspace-packages/engineering-standard/scripts/check.mjs` 通過，僅代表規範引用一致。
- `node scripts/test-ui-browser.mjs`：exit 1，缺少已列依賴 Playwright（ERR_MODULE_NOT_FOUND），未安裝套件、未連外網，未執行畫面／鍵盤斷言；測試靜態伺服器已補字型與 sprite MIME／路徑。
- 未執行需要資料庫的 orders／postman／商店 browser 或 Gradle 測試；Security 僅做來源檢查，未驗證 Spring 實際 HTTP 回應。畫面與匿名靜態資源仍待人工驗收。

未切分支、commit、push、merge 或發布。Portal 全域索引超出本工作樹可寫範圍，未同步；接手者請依本段更新，維持待 Code Review，勿標示已畫面驗收。
