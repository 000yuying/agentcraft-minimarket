# MINI-S061 現有 UI 盤點

日期：2026-12-15。重新盤點基準：HEAD 與本機 develop 同為 `0472581bd4a920bef622ea457225503ef58d7d94`，已包含前端改版及 MINI-S060 基礎元件。未 fetch、未連外；不推定遠端狀態。本文取代舊版盤點，位置與結論均重新核對目前程式。僅原始碼檢視，未啟動網站或進行視覺、鍵盤、輔助技術驗收。

MINI-S025 更新：購物車現採 `cart-drawer.js`／`cart-drawer.css`，手機為全螢幕面板，固定標題與底部操作、品項獨立捲動，新增單筆移除復原。以下其餘盤點保留原基準，並非目前驗收結果。

## 範圍與技術現況

正式後端是 `server/` Spring Boot；網頁為靜態 HTML／CSS／JS，後台 HTML 由控制器產生。`package.json` 僅列 Playwright 開發依賴，無 UI 套件或 Lucide；共用 `tokens.css`、`ui.css`、`ui.js` 與展示頁已存在，但共用元件仍為自行撰寫，不能視為成熟套件已導入。業務頁尚未引用 ui.css／ui.js，存在兩套平行樣式與模態協調。未見 Android 專案與自帶字型檔；Android 指定 Jetpack Compose／Material 3，圖示庫待決定。保留的 Ktor 試作不列正式頁面。

下表 S = `server/src/main/resources/static/`；A = `server/src/main/kotlin/tw/agentcraft/minimarket/admin/AdminController.kt`。行號皆相對本次基準，並非本機路徑。

## 頁面、流程與第 10 條品質初評

| 頁面／來源 | 用途與主要流程 | 目前呈現方式及品質評估 |
| --- | --- | --- |
| `/`，S `index.html:6`、`:8`、`:10`、`:12`；`store.js:62`、`:78` | 推薦／常備商品 → 搜尋或分類 → 加入購物車 | Hero 拼圖、服務帶、推薦商品卡、常備橫列、商品格線。適合購物，但 Hero 及重複商品區可能推低首屏購物效率；圖片 18～20px 圓角、膠囊按鈕與加入鈕陰影需實際檢視，不能直接認定成熟品質 |
| `/#lookup`，S `index.html:17`、`store.js:130` | 貼識別碼 → 查詢 → 狀態進度與品項 | 單張查詢表單卡、進度清單、品項清單；工作流程明確，卡片 20px 圓角待統一，須驗證錯誤、焦點與窄版 |
| 購物車與成功狀態，S `index.html:20`、`:31`、`store.js:94`、`:124`、`:140` | 增減／移除 → 報價 → 建立訂單 → 複製識別碼 | 原生 dialog，側抽屜／手機底部面板、清單與成功彈窗；符合購物工作流程，須驗證長內容、底部結帳可達性與模態切換 |
| `/login`（含 error／logout），A:59 | 輸入帳密或帶入示範帳號 → 登入 | 單欄表單、一張 16px 圓角輕陰影卡；結構合理，需測錯誤／忙碌與返回頁面狀態 |
| `/admin`、`/admin/orders`，A:153、163、166 | 摘要／補貨／14 天統計 → 篩選／分頁 → 推進訂單狀態 | 四張摘要卡、圖表卡與表格區；主要工作採 table，符合效率方向，但上方摘要佔比、卡片密度與手機隱藏表頭須驗收。側欄原分色漸層被檔尾背景覆寫，不能只憑早期宣告判定畫面仍有漸層 |
| `/admin/products`，A:169 | 查庫存 → 店長修改 → 送出；店員唯讀 | table、逐列表單與 number input，適合效率操作；窄版橫捲、欄位標籤與操作可達性待測 |
| 404，S `error/404.html:12` | 辨識不存在頁面 → 回首頁 | 共用店面 Hero 文字與主要連結，未堆疊卡片；不同於展示頁 404 樣本，實際錯誤派送及主題待測 |
| 示範模式，各業務頁，S `demo.js:10`、`demo.css:1` | 閱讀重置提示；登入帶入角色帳密 | 橫幅與原生按鈕清單；無額外陰影，需測手機高度及長文換行 |
| `/ui-kit.html`、`?sample=light/dark`，S `ui-kit.html:4`、`ui-kit.js:8` | 切換／並列淺深展示 → 操作 dialog、抽屜、復原 → 狀態矩陣 | iframe、元件清單、格線樣本與多張狀態卡；大量卡片為展示目的，不應照搬到後台。按鈕 22～26px 圓角、狀態卡 14px、浮層 16px、抽屜陰影與骨架漸層仍需統一。500／離線僅樣本，不是正式錯誤頁 |

展示頁與 ui.css／ui.js／ui-kit.js 未列於 `StoreSecurity.kt:35` 公開清單，落入 authenticated；登入者仍可存取，未限制僅開發／示範環境。不可把匿名受限視為已完成環境隔離。本輪不修改後端。

## 自行實作的基礎元件與遷移對象

本專案網頁以原生語意元素為標準，並非要求另裝框架。下列自刻樣式、狀態與行為均列入遷移／整併範圍；已採原生元素者保留瀏覽器行為，只整併樣式及必要業務協調。不得以現有 ui 元件已合併為由排除。

| 位置（檔案:行號） | 現況 → 指定標準對應 | 難度／風險 |
| --- | --- | --- |
| S `tokens.css:128`、`:129`、`:135`、`:141`；`ui.css:2`、`:11`、`:15`、`:18`、`:22` | 兩套自刻按鈕、標籤、輸入、篩選／分頁外觀 → 共用原生 button、input、nav + a；分類保留 aria-pressed，導覽保留 aria-current | 中；選取、焦點、停用、載入與長文字，避免直接全站覆寫 |
| S `ui-kit.js:14`～`:17`、`:49`～`:50` | 自組狀態矩陣與選取切換 → 展示原生控制項狀態；實際面板若需要再定義語意，勿只切外觀 | 中；展示不接業務，需驗證鍵盤與可及名稱 |
| S `index.html:20`、`:31`、`store.js:124`；`ui-kit.js:20`、`ui.js:2`、`ui.css:30` | 自刻抽屜外觀、開關／焦點還原 → 保留 dialog、showModal、form method=dialog，統一協調 | 中至高；Esc、關閉焦點、結帳成功切換與手機捲動 |
| S `store.js:98`、`store.css:28` | button + span 數量步進 → 評估 input type=number（min／max／step）搭配共用加減按鈕 | 高；庫存、整數、報價競態、保存與忙碌鎖定，不能只改標記 |
| A:134、146、150、175；S `admin.css:36` | 自組篩選／分頁與表格表單 → 保留原生 nav／a、table、form、number input | 高；URL 參數、頁界、權限、CSRF、庫存範圍與導向 |
| S `store.js:89`、`:109`、`:154`、`login.js:5`；A:67、71 | 自組載入、通知、錯誤 → 共用 role=status／alert、aria-live／busy，等待可評估 progress | 中；播報、重試、重複送出與購物車保留 |
| S `ui.js:7`、`ui-kit.js:21`、`ui.css:36` | 自刻 8 秒復原提示與事件 → 原生狀態區 + button，集中必要計時；原生無完整 toast 對應 | 中；聚焦暫停、計時清除、焦點返回；目前只示範，未接實際移除 |
| S `store.js:67`、`:76`；`ui-kit.js:18`、`:19`、`:22`；`ui.css:27`、`:34`、`:37`、`:38` | 商品卡、頁首、側欄、狀態、骨架皆自組 → 共用 article／header／nav 與狀態區；非每個區塊都需卡片 | 中；與真實商品資料、空／缺貨／失敗狀態分開驗證 |
| S `index.html:19`；A:55 | details／summary → 保留原生 | 低；鍵盤及展開可達性 |
| A:104～123 | 自繪長條圖 → 保留資料視覺化，評估可見 table 替代 | 中；日期、數字、空資料與圖文一致，不應換成 Icon |

未見自刻日期選擇器或下拉選單；未來優先 input type=date、select。Android 尚無可盤點元件，未來使用 Material 3 Button、TextField、AlertDialog 等，圖示庫待決定。

## 圖示位置與 Lucide 建議

以下為所有非品牌圖示產生處；動態重用與狀態矩陣複製沿用同一來源，不逐份重列。名稱僅候選，本輪不連外查版本或下載，後續核對指定 lucide-static 是否提供該名稱。圖示仍須保留按鈕可及名稱及必要文字。

| 位置 | 現有圖示 → Lucide 候選 |
| --- | --- |
| S `index.html:6`、`:15` | 查單搜尋、自繪購物袋、搜尋 SVG → Search／ShoppingBag／Search |
| S `index.html:8`、`:10`；`store.js:66` | CTA 與全部商品 → → ArrowRight |
| S `index.html:9` | 圓底「免／取／運／問」文字模擬圖示 → UserRoundCheck／Store／Truck／MessageCircle |
| S `store.js:20`～`:25` | 茶葉／咖啡／零食／飲品／調味料／日用品自繪路徑 → Leaf／Coffee／Cookie／CupSoda／Milk／SoapDispenserDroplet（後兩者須確認語意與資產名稱） |
| S `store.js:28`、`:29` | 通用箱體備援與分類 SVG 輸出 → Package；用於商品、購物車與訂單縮圖，保留圖片準備中文字 |
| S `store.js:60` | + 加入／單獨 +／✓ 已加入 → Plus／Check |
| S `store.js:98` | －／＋ 數量操作 → Minus／Plus，或原生 number 步進 |
| S `store.js:130`、`:134` | ●／✓ 狀態；✓／●／○ 進度 → Circle／CircleCheck／Circle，保留狀態文字 |
| S `theme.js:5`～`:16`；A:37 | 三態太陽／月亮／螢幕自繪 SVG；後台初始 ☼ → Sun／Moon／Monitor；首頁、後台、登入、404 共用 |
| A:33、67、71、98～100 | ●／✓ 狀態與摘要、✓ 登出、⚠ 登入失敗 → Circle／CircleCheck／TriangleAlert；純裝飾點可移除 |
| A:39～42 | 訂單／商品／店面／登出 SVG → ClipboardList／Package／Store／LogOut |
| A:147、148、159、173 | ‹／› 分頁、↻ 更新、□ 缺圖 → ChevronLeft／ChevronRight／RefreshCw／ImageOff |
| S `ui-kit.js:5`（使用處 :14、:19、:20、:22，矩陣 :27） | menu／search／bag／close／page／error／offline 自繪 SVG → Menu／Search／ShoppingBag／X／FileQuestion／CircleAlert／WifiOff |
| S `ui-kit.js:18` | ＋ 加入 → Plus |
| S `login.js:8`、`admin.css:81`；`ui.css:50` | CSS 邊框旋轉等待（補充列管） → LoaderCircle；保留減少動態及載入文字 |
| S `store.css:8` | 營業狀態 CSS 圓點 → Circle 或移除純裝飾點，保留文字 |

⚠ 是可能以 Emoji 呈現的 Unicode 警示；未見其他獨立 Emoji 圖示。品牌例外：S `index.html:6`、`favicon.svg:1`、`brand/minimarket-wordmark.svg:1`、A:35～36 為 Logo／字標，保留。字標已外框化，不等於已自帶 Fraunces 字型檔。A:116～123 的 SVG 是資料圖表，不是圖示。數量乘號 ×、空值 —、訂單 #、分隔 ·／・、範圍短橫及一般標點是文案，不列替換。

## 字型與設計變數缺口

- S `tokens.css:3`、`:36`、`:37` 採系統 serif／中文 sans／monospace，無 @font-face 或 Inter／Fraunces 字型檔，也未見外部字型服務。品牌使用外框字標；後續自帶 Inter、Fraunces（僅品牌）與 OFL 授權，保留中文 fallback，測換行與字寬。
- 色票集中於 tokens.css 淺／深／系統模式，變數內色碼為合法來源。業務／展示 CSS 的主要色彩已引用 --ac-*；但 `store.css:10` 加入鈕陰影的 rgba 黑色及陰影幾何仍硬編。品牌 favicon 色碼屬品牌資產例外，需與品牌來源保持一致。

| 位置 | 未走 --ac-* 的數值 | 遷移建議 |
| --- | --- | --- |
| S `store.css:2`～`:15` | 大量 padding／gap／尺寸；字級 12～30px，手機 h1 34px／h2 26px；按鈕 999px、圖片 18／20px、查詢卡 20px、搜尋 12px 圓角；加入鈕 0 6px 18px -8px rgba(0,0,0,.5) | 逐規則對照既有字級、間距與圓角 token，缺項集中定義；陰影移至唯一來源 |
| S `store.css:23`、`:24`、`:46` | 縮圖 padding 2px、Icon 16px、手機抽屜 16px 圓角 | 統一縮圖／Icon／抽屜規格 |
| S `ui.css:2`～`:43` | 字級 12／14／15／17／28px、圓角 6／12／14／16／20／22／24／26px、觸控 44／48／52px、各種間距；hover 內框陰影 0 0 0 2px | 即使共用仍屬硬編；改引用現有或核准新增 token，避免建立平行設計來源 |
| S `ui.css:50`、`:55`、`:59`、`:64`、`:69`、`:70` | spinner 18px／50%、字級 14／20px、Icon 24／32px、圓底 72px、動效 .8s | 集中 Icon、圓形、字級與動效 token；不能把圓形機械改成一般圓角 |
| S `tokens.css:135`、`:150` | tag padding 2px；主題鈕 44px／50% | token 檔的共用規則也應使用 token，而非視同變數定義豁免 |
| S `admin.css:81`、`:121`、`:124` | spinner 50%／.8s；品牌圖 48px、間距 16／12px、caption 20px | 統一尺寸、文字與動效；保留品牌幾何 |
| S `theme.js:16`、`index.html:6`；A:39～42、116～117 | SVG 顯示尺寸 18／20 等、圖表 rx=3 | 顯示尺寸／圖表圓角集中；資產 viewBox 與路徑座標屬幾何，不必強行 token 化 |

ui.css 抽屜陰影已用 --ac-drawer-shadow；骨架使用 token 色的 repeating-linear-gradient（:38），屬狀態表達，不等於裝飾背景可任意套用。tokens.css 原生 dialog 與登入卡陰影已走變數。currentColor／transparent／inherit、零值、百分比、sr-only 1px 慣例不是任意色碼問題。媒體條件 640／641／1024px 不能直接用 CSS var，需一致性檢查管理。字重、行高與動效亦有直接數值，後續一併集中，不能宣稱已完全 token 化。

## 建議分批工單與先決條件

以下為待登記建議，不新增正式編號，不代表核准套件或程式修改。

| 順序 | 先決條件與交付 | 業務風險與特別測試 |
| --- | --- | --- |
| 1 現況基準及展示存取 | 以目前指定測試為基準；備妥專用資料與瀏覽器；另案確認展示環境存取規則 | 展示頁不能只用前端隱藏；測匿名／登入／正式與示範環境，建立雙主題、手機／桌面及雙角色基準 |
| 2 圖示／字型與 tokens | 本人核准資產／套件；確認框架相容、維護、文件、授權、大小及無重複依賴；自帶 Lucide／字型與授權 | 先遷移共用展示及 theme 圖示，再覆蓋店面／後台；測替代文字、載入失敗、換行、對比與三態主題 |
| 3 整併共用原生元件 | 批次 1、2 完成；將 ui.css／ui.js 與既有 btn／input／dialog 的重複來源整併；同步展示矩陣 | 中風險；原生鍵盤、焦點、Esc、通知、停用／載入；不直接把展示假互動接上業務 |
| 4 店面與查單 | 共用規格穩定；依購物流程檢討首頁資訊層級與商品密度 | 高，會影響交易；數量／庫存、報價競態、冪等重送、保存與失敗重試、成功憑證複製、hash 焦點、圖片備援、手機抽屜 |
| 5 後台效率 | 雙角色及足夠分頁資料；確認摘要／圖表與表格工作順序 | 高，會影響業務；篩選分頁參數、狀態順序、CSRF、店長寫入／店員唯讀及偽造請求拒絕、庫存範圍、日期統計與窄版表頭關聯 |
| 6 Android | 建立專案、本人決定圖示庫後另立工單 | Material 3 與集中主題；原生購物及權限流程另測，網頁通過不代表 Android 通過 |

各批需鍵盤、輔助技術、深淺色、手機及相關完整流程驗收。此次僅文件盤點，尚未遷移、未人工驗收。
