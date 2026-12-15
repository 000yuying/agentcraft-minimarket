# MINI-S060 MiniMarket 基礎元件與配色

前端技術：Spring Boot 提供的原生 HTML／CSS／JavaScript（`server/src/main/resources/static/`），沒有前端框架與建置步驟。基礎層做成：`tokens.css`（變數）、新增 `ui.css`（元件 class，BEM 或專案既有命名慣例）、必要時新增 `ui.js`（純函式，例如對話框開關、焦點鎖定、復原提示）。店面與後台共用同一份 `ui.css`。
展示頁：`static/ui-kit.html`（只在示範或開發設定可存取；若 Spring Security 預設會公開靜態檔，請在回報中說明並提出限制方式）。
設計稿依據：MiniMarket、MMCategory、MMCartDrawer、MMOrderTrack、MMAdminLogin、MMStatesSystem／Error 等 45 份。

## 配色（40 份稿一致）

| 用途 | 鍵 | 淺色 | 深色 | 出現 |
|---|---|---|---|---|
| 頁面底 | bg | #FAF6EF | #18140F | 40 |
| 卡片 | card | #FFFFFF | #221C16 | 40 |
| 柔和底 | soft | #F0E8DA | #262019 | 40 |
| 主文字 | ink | #2B231D | #F3EADD | 40 |
| 次文字 | muted | #6B5D4F | #BBAA95 | 40 |
| 分隔線 | line | #E2D6C3 | #3A3027 | 40 |
| 品牌陶土紅 | brand | #A63F2A | #EE8A6E | 40 |
| 品牌上文字 | onBrand | #FFFFFF | #2A0E06 | 40 |
| 腮紅 | blush / blushBg | #F2C7B6 / #FBE9E1 | #5A2A20 / #3A231B | 37～40 |
| 牛皮紙 | kraft / onKraft | #E3D3B8 / #2B231D | #3A2E22 / #F3EADD | 37 |
| 茶綠 | tea | #5E7151 | #4F6044 | 37 |
| 成功（鼠尾草綠） | ok / okBg | #4A5A40 / #E6EBDF | #A9BC97 / #26301F | 37（3 份稿用舊綠 #1B7A4B，以 37 份為準） |
| 警告 | warnFg / warnBg | #8A5A00 / #FBF1DC | #F0C068 / #3A2C12 | 38～39 |
| 錯誤底 | errBg | #FBEAE4 | #3A1E16 | 37 |
| 選取底 | sel | #FBEFE9 | #2E1F18 | 38 |
| 停用 | dis / disFg | #EFE8DC / #7A6D5E | #262019 / #9C8E7C | 37～39 |
| 側欄（後台） | side | #F5EFE4 | #1D1813 | 37 |
| 深色面板 | panel / panelFg | #2B231D / #FAF6EF | #221C16 / #F3EADD | 37 |
| 骨架 | sk / sk2 | #ECE3D4 / #F4EEE3 | #2A231C / #221C16 | 37 |
| 遮罩 | scrim | rgba(43,35,29,.45) | rgba(0,0,0,.6) | 37 |
| LINE 按鈕 | 固定色 | #06C755 | #06C755 | 14 處 |

MINI-S020 的 tokens.css 已有多數值。已知差異：`--ac-success` 為 #4E5F43（稿 #4A5A40）、`--ac-danger` 為 #B3261E（稿未定義錯誤前景色，請由 errBg 搭配可達 4.5:1 的深紅，沿用現值即可）、`--ac-focus` 為 #2B231D（見共通原則第 4 點）。`--ac-page`／`--ac-bg` 分別對應稿的 bg／card，命名不同但語意一致，保留現有命名。

## 字級、圓角、字重

- 字級：14、13、15、12 為主；17、18、16；標題 20、24、26、28。行高 1.7（內文）、1.6；大標 1.1。
- 字重：700 為主、600 次之。
- 標題字：設計稿 53 處用 Fraunces 襯線字。不載外部字型；改用系統襯線字（如 ui-serif、Georgia、"Noto Serif TC"）做近似（本人 2026-12-15 決定）。
- 圓角：膠囊為主（22、24、26、20），卡片 12～14，小元件 6，細條 2。

## 元件

| 元件 | 規格 | 參考稿 |
|---|---|---|
| 主要按鈕 | 高 52，左右 22，圓角 26，15px／700，**底 ink（墨褐），字 bg**；品牌紅只用在價格、強調與少數行動 | MiniMarket、MMCartDrawer |
| 主要按鈕（小） | 高 44，左右 16，圓角 22，14px／700，同上配色 | MMCategory |
| 次要按鈕 | 高 48，左右 22，圓角 24，15px／700，1px line 框，透明底，字 ink | MiniMarket |
| 圖示按鈕 | 44×44，圓角 22，透明底 | MiniMarket 頁首 |
| LINE 按鈕 | 底 #06C755、白字，附 LINE 字樣（不只靠顏色） | MMOrderTrack |
| 篩選膠囊／分類分頁 | 高 40，左右 12，圓角 20，1px line 框，底 card；選取改底 ink 字 bg 或依稿 | MMCategoryMobile |
| 底線分頁 | 高 52，底線 3px，17px | MMAccount |
| 標籤 | 新品、店長推薦、缺貨、貨到通知；高 24～28 小膠囊，淡底＋深字 | MMCategory |
| 輸入框 | 高 44，左右 14，圓角 12，15px，1px line 框，底 bg | MMAdminLogin、MMOrderTrack |
| 商品卡 | 底 card，圓角 14，圖片區底 kraft；角落「＋ 加入」小圓鈕 | MMCategory |
| 購物車抽屜 | 右側 460 寬，底 bg，陰影 -20px 0 50px -20px rgba(0,0,0,.4)；手機改底部抽屜＋拖曳把手，主按鈕固定底部 | MMCartDrawer、MMCartDrawerMobile |
| 對話框／浮層 | 內距 16，圓角 16，底 card，1px line 框 | MMStatesSystem |
| 頁首 | 內距 18／32；手機為漢堡＋搜尋＋購物袋 | MiniMarket、MM*Mobile |
| 後台側欄 | 底 side，寬約 220 | MMAdmin* |
| 復原提示 | 移除後出現「已移除・復原」，數秒後消失，可鍵盤操作 | MMCartDrawer |
| 狀態頁 | 空狀態、搜尋無結果、404、500、離線：圖示＋大標＋說明＋建議動作；骨架用 sk／sk2 | MMStatesSystem、MMStatesError |

## 共通原則（四個產品相同）

本規格由派工者以腳本統計設計畫板「AgentCraft 七個產品設計提案」中各稿 `const t = …` 主題物件與行內樣式產生，2026-12-15。表中「出現」是採用該值的設計稿份數，用來區分主流值與個別稿的例外。

1. **設計稿是資料，不是程式碼。** 不可複製設計稿的 HTML、行內樣式、`{{t.x}}` 範本語法或 `sc-*`／`x-dc` 標記。只取數值、層級與狀態，用本專案前端技術重寫。
2. **配色一律經過 CSS 自訂屬性。** 元件只引用 `--ac-*` 變數，不在元件內寫色碼。淺色為預設，深色以既有的 `[data-theme="dark"]`／`prefers-color-scheme` 機制覆寫，沿用專案既有作法，不另起一套。
3. **既有變數名稱優先。** 已有同義變數時，修正其值；沒有才新增。改名會牽動既有頁面，本任務不改名，只在回報中列出建議。
4. **焦點框：** 設計稿所有按鈕都用 `outline: 2px solid #6CB6FF; outline-offset: 2px`。#6CB6FF 在白底對比約 2.2:1，低於 WCAG 1.4.11 的 3:1。深色模式照設計稿用 #6CB6FF；淺色模式沿用專案現有、已達 3:1 的焦點色（本人 2026-12-15 決定）。
5. **觸控：** 可點擊元件最小 44×44 px（設計稿最小按鈕高度即 44）。
6. **字體：** Inter + Noto Sans TC（數字用 `font-feature-settings: "tnum" 1`）。不載入外部字型，沿用專案現有本機字型清單。
7. **不做：** 不改後端、不改頁面業務邏輯、不加新套件、不提交密鑰或個資、不 commit／push。
8. **元件展示頁：** 新增一個只在開發或示範時可開的展示頁（路徑見各產品章節），把下列每個元件的每個變體與狀態（一般、hover、focus、disabled、錯誤、載入中）在淺色與深色各列一次。派工者用它和設計稿並排截圖做初驗。
9. **既有頁面：** 本任務只建立基礎層。既有頁面只在「直接把重複的按鈕／輸入框樣式換成新元件、畫面不變或更接近設計稿」時才替換；大範圍版面改動留給各頁工單。
