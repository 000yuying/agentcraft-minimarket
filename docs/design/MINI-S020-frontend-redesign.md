# MINI-S020 前端改版規格：小店首頁與 CIS 套用

這份規格給實作工程師（含 AI Agent）、審查者與本人驗收使用。內容說明這次 MiniMarket 前端要改成什麼樣子、哪些不能動、要改哪些檔案，以及怎麼驗收。

- 任務：MINI-S020；分支：`feat/MINI-S020-frontend-redesign`；基準：`origin/develop`（d5362c5）。
- 設計來源（已由本人在畫板核准）：`docs/design/hifi/` 內的
  - `MiniMarket.dc.html`：小店購物網站首頁（淺色）；`MiniMarketDark.dc.html` 只是用 `mode="dark"` 包裝同一份畫板。
  - `MiniMarketCIS1.dc.html`～`MiniMarketCIS4.dc.html`：已定案的 CIS（Corporate Identity System，企業識別系統）：品牌核心與標誌、色彩與字體、應用範例、錯誤用法。
- 畫板檔是 HTML 樣板，`{{t.xxx}}` 是色彩 token，底部 `class Component` 的 `renderVals()` 有淺色與深色兩組值和示範資料。畫板內 `/_blob/...` 的圖片連結在 Repo 中不會顯示，對應的商品照片就是 `server/src/main/resources/static/products/` 內同名商品的 WebP（見「版面」一節的對照）。
- 畫板載入 Google Fonts 只是為了畫板預覽；實作**不得**載入任何外部字型或 CDN。

## 1. 目標與使用情境

**目標**：把目前「左側分類＋商品格」的工具型購物頁，改成有個性的巷口小店首頁；套用定案的 CIS（遮陽棚標誌、陶土紅色系、Fraunces 字標），同時保留全部既有購物、下單、查單與後台功能。

**使用情境**

1. 第一次來的訪客：看到公告列與首屏，知道這是賣茶、咖啡豆與日常雜貨的小店，按「開始逛逛 →」看到店長推薦。
2. 熟客：從頁首分類直接跳到想買的類別，加入購物車後打開抽屜調整數量並建立訂單。
3. 下過單的顧客：捲到「不用註冊，也查得到訂單」，貼上訂單識別碼查進度。
4. 店長／店員：登入後台時看到同一套標誌與配色，操作方式不變。

## 2. 範圍與「這次不做」

**範圍**

- `tokens.css` 換成 CIS 配色（淺色預設＋深色），補缺少的 token；沿用 `--ac-*` 命名。
- 新增手動切換深淺色（淺色／深色／跟隨系統），購物頁與後台共用。
- 購物首頁（`index.html`、`store.css`、`store.js`）依畫板重排：公告列、頁首、Hero、服務特色帶、店長推薦、常備商品、全部商品（含搜尋與分類篩選）、查訂單、頁尾。
- 新標誌（遮陽棚圖形＋ Fraunces 字標）套用到購物頁、後台側欄、登入頁與分頁圖示（favicon）。
- 後台（`admin.css`、`AdminController.kt` 內的標誌字串）只換 token 與標誌，不改版面與功能。
- 更新受影響的測試（瀏覽器流程測試、圖片測試），補首頁區塊與主題切換的測試。

**這次不做**

- 不改任何 API 路徑、請求或回應格式（`/api/products`、`/api/cart/quote`、`/api/orders`、`/api/orders/{id}`、`/api/demo`、後台表單）。
- 不新增「手機末三碼」查單、會員、付款、宅配或 LINE 串接。畫板查單區的「訂單編號＋手機末三碼」與三段進度條是示意；實作沿用既有「訂單識別碼」查詢（見第 9 節差異）。
- 不新增商品資料欄位（例如店長短評）到資料庫；短評放在前端對照表（見 6.5）。
- 不改後台版面、圖表、權限與資料流程；不改 Android、Ktor 試作。
- 不下載或內嵌任何字型檔；不新增 npm 套件。
- 不放真實地址、電話、帳號等個資；頁尾一律用佔位文字。

## 3. 品牌

### 3.1 名稱與標語

- 產品名稱：**MiniMarket**（維持英文，不加中文類別）。
- 標語：**巷口的茶與日常雜貨**。
- `<title>`：首頁「MiniMarket｜巷口的茶與日常雜貨」；後台維持「{頁名}－MiniMarket 店家後台」。

### 3.2 標誌（遮陽棚圖形）

條紋遮陽棚＋分兩格的櫥窗，48×48 製圖格線（CIS1）。全彩版 SVG（淺色）：

```html
<svg width="46" height="46" viewBox="0 0 48 48" aria-hidden="true"><rect x="4" y="5" width="40" height="5" rx="2.5" fill="#2B231D"/><path d="M6 10h9v9H6zM24 10h9v9h-9z" fill="#A63F2A"/><path d="M15 10h9v9h-9zM33 10h9v9h-9z" fill="#F2C7B6"/><path d="M6 19a4.5 4.5 0 0 0 9 0zM24 19a4.5 4.5 0 0 0 9 0z" fill="#A63F2A"/><path d="M15 19a4.5 4.5 0 0 0 9 0zM33 19a4.5 4.5 0 0 0 9 0z" fill="#F2C7B6"/><rect x="10" y="28" width="28" height="15" rx="2" fill="none" stroke="#2B231D" stroke-width="2.5"/><path d="M24 28v15" stroke="#2B231D" stroke-width="2.5"/></svg>
```

實作時顏色改用 token，讓深色模式自動換色（CIS3 深色版：棚架與櫥窗 `#F3EADD`、條紋 `#EE8A6E`／`#5A2A20`）：

| 部位 | 淺色 | 深色 | 實作 |
| --- | --- | --- | --- |
| 棚架、櫥窗線 | 墨褐 `#2B231D` | `#F3EADD` | `fill/stroke: var(--ac-text)` |
| 條紋 1、3 段 | 陶土紅 `#A63F2A` | `#EE8A6E` | `var(--ac-brand)` |
| 條紋 2、4 段 | 蜜桃粉 `#F2C7B6` | `#5A2A20` | `var(--ac-blush)` |

在 inline SVG 內用 `style="fill:var(--ac-brand)"` 或 class（例如 `.mark-ink`、`.mark-brand`、`.mark-blush`）寫在 CSS；不要寫死色碼。

**簡化版（16px 以下，CIS1）**：合併條紋、加粗線條。

```html
<svg viewBox="0 0 48 48" aria-hidden="true"><rect x="4" y="5" width="40" height="7" rx="3" fill="#2B231D"/><path d="M6 12h36v9H6z" fill="#A63F2A"/><rect x="10" y="27" width="28" height="16" rx="2" fill="none" stroke="#2B231D" stroke-width="4"/></svg>
```

**分頁圖示** `static/favicon.svg`（CIS3「數位圖示：陶土紅底反白」）：

```html
<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 48 48"><rect width="48" height="48" rx="10" fill="#A63F2A"/><rect x="4" y="5" width="40" height="7" rx="3" fill="#FAF6EF"/><path d="M6 12h36v9H6z" fill="#F2C7B6"/><rect x="10" y="27" width="28" height="16" rx="2" fill="none" stroke="#FAF6EF" stroke-width="4"/></svg>
```

**最小尺寸與安全空間**

- 全彩圖形最小 32px；16～31px 用簡化版；字標最小寬 96px。
- 四周至少留 x，x＝標誌高度的一半。
- 錯誤用法（CIS4）：不拉長壓扁、不換標準色以外顏色、不加陰影外框特效、不用其他字體重打字標、不旋轉、不把全彩版放在陶土紅底上（主色底改用米白反白版）。

### 3.3 字標（Fraunces 600）

Fraunces 只用在字標 MiniMarket。為了不下載字型，**字標已外框化成 SVG**：`server/src/main/resources/static/brand/minimarket-wordmark.svg`（Fraunces 600，SIL OFL 1.1 授權，字距 -0.03em，路徑填色 `currentColor`，約 8KB，本任務第一個 Commit 已提交）。

做法（擇一，購物頁與後台一致）：

- **建議**：CSS 遮罩，顏色跟著文字色走，深色模式自動變色：

  ```css
  .wordmark{display:inline-block;inline-size:var(--ac-wordmark-w);aspect-ratio:10773/1513;background:currentColor;
    -webkit-mask:url(/brand/minimarket-wordmark.svg) center/contain no-repeat;mask:url(/brand/minimarket-wordmark.svg) center/contain no-repeat;forced-color-adjust:none}
  ```

  HTML：`<span class="wordmark" role="img" aria-label="MiniMarket"></span>`。高對比模式（forced-colors）下若遮罩不顯示，需有 `@media (forced-colors: active)` 後備：隱藏遮罩、顯示文字 MiniMarket。
- 後備字型堆疊（只在無法使用 SVG 時）：`font: 600 1em Fraunces, "Iowan Old Style", Georgia, serif; letter-spacing:-0.03em`。本機沒有 Fraunces 時會用 Georgia 等襯線字，不下載。

頁首字標寬 `--ac-wordmark-w: 150px`（約等於畫板 28px 字級），手機 120px；頁尾 120px；後台登入頁 150px；後台側欄只放圖形不放字標（寬度 72px 放不下）。

## 4. 色彩 token

沿用 `--ac-*`，只換值、補缺。取代 `docs/design/brand.md` 原記錄的青藍 `#0A6E8F`（目前 develop 實際是 MINI-S017 的 `#943F2D` 暫用值，一併取代）。

### 4.1 淺色（預設）

| Token | 值 | 來源／用途 |
| --- | --- | --- |
| `--ac-page` | `#FAF6EF` | 米白，頁面大面積底（畫板 `bg`） |
| `--ac-bg` | `#FFFFFF` | 卡片、抽屜、輸入框底（畫板 `card`） |
| `--ac-surface` | `#F0E8DA` | 柔底：服務特色帶、查單區、hover（畫板 `soft`） |
| `--ac-border` | `#E2D6C3` | 一般分隔線、卡片框（畫板 `line`） |
| `--ac-border-soft` | `#ECE3D4` | 較淡分隔線（新值） |
| `--ac-border-strong` | `#8C7A67` | 輸入框、次要按鈕外框（調整：畫板 `line` 對比不足 3:1，見 4.3） |
| `--ac-text` | `#2B231D` | 墨褐，正文、棚架 |
| `--ac-muted` | `#6B5D4F` | 次要文字 |
| `--ac-brand` | `#A63F2A` | 陶土紅：主要按鈕、標誌條紋、強調小標 |
| `--ac-brand-strong` | `#8A3322` | 主要按鈕 hover、淡底上的品牌字（新值） |
| `--ac-brand-soft` | `#F7E3DA` | 選中分類底（新值） |
| `--ac-on-brand` | `#FFFFFF` | 主要按鈕字 |
| `--ac-ink` | `#2B231D` | **新增**：公告列、購物車按鈕、查詢按鈕、「已加入」按鈕底 |
| `--ac-on-ink` | `#FAF6EF` | **新增**：墨褐底上的字 |
| `--ac-blush` | `#F2C7B6` | **新增**：蜜桃粉，標誌條紋、標籤底 |
| `--ac-kraft` | `#E3D3B8` | **新增**：牛皮紙，分隔裝飾 |
| `--ac-leaf` | `#5E7151` | **新增**：茶葉綠，「新品」等好消息的實心底（白字） |
| `--ac-art-bg` | `#E3D3B8` | 商品圖底（牛皮紙） |
| `--ac-success` / `-soft` | `#4E5F43` / `#E9EEE4` | 已完成、營業中（調整：茶葉綠加深，見 4.3） |
| `--ac-warning` / `-soft` | `#8A5A00` / `#FBF1DC` | 剩 N 件、備貨中（與畫板 `warnFg/warnBg` 相同） |
| `--ac-danger` / `-soft` | `#B3261E` / `#FBE7E7` | 售完、錯誤（調整：與陶土紅拉開色相） |
| `--ac-info` / `-soft` | `#1F6AB0` / `#E4EEF8` | 新訂單（沿用） |
| `--ac-focus` | `#2B231D` | 焦點框（改為墨褐，與暖色系一致） |
| `--ac-disabled-bg` / `-text` | `#ECE4D7` / `#6B5D4F` | 停用 |
| `--ac-chart-rest` | `#C9BBA6` | 後台圖表未完成長條 |
| `--ac-backdrop` | `#2B231D80` | 抽屜遮罩 |

### 4.2 深色

| Token | 值 | 備註 |
| --- | --- | --- |
| `--ac-page` | `#18140F` | 畫板 `bg` |
| `--ac-bg` | `#221C16` | 畫板 `card` |
| `--ac-surface` | `#262019` | 畫板 `soft` |
| `--ac-border` / `-soft` / `-strong` | `#3A3027` / `#2E261F` / `#7D6E5E` | `line` 與調整後的外框 |
| `--ac-text` / `--ac-muted` | `#F3EADD` / `#BBAA95` | 畫板 `ink` / `muted` |
| `--ac-brand` / `-strong` / `-soft` | `#EE8A6E` / `#F4A68F` / `#3A2119` | 品牌調亮一階 |
| `--ac-on-brand` | `#2A0E06` | 畫板 `onBrand` |
| `--ac-ink` / `--ac-on-ink` | `#F3EADD` / `#18140F` | 深色時「墨褐按鈕」反轉為米色 |
| `--ac-blush` | `#5A2A20` | 畫板深色 `blush` |
| `--ac-kraft` / `--ac-art-bg` | `#3A3027` / `#2E261F` | |
| `--ac-leaf` | `#A3B88F` | 深色好消息色 |
| `--ac-success` / `-soft` | `#A3B88F` / `#232B1D` | |
| `--ac-warning` / `-soft` | `#F0C068` / `#3A2C12` | 畫板 `warnFg/warnBg` |
| `--ac-danger` / `-soft` | `#FF7B72` / `#3A1E1E` | 沿用 |
| `--ac-info` / `-soft` | `#6CB6FF` / `#16283B` | 沿用 |
| `--ac-focus` | `#F3EADD` | |
| `--ac-disabled-bg` / `-text` | `#2E261F` / `#BBAA95` | |
| `--ac-chart-rest` | `#4E4237` | |
| `--ac-backdrop` | `#000000A6` | |

### 4.3 對比度實算

以 WCAG 2.x sRGB 相對亮度公式，用 Python 實際計算（指令與腳本見 `docs/ai/MINI-S020.md`）。一般文字門檻 4.5:1；非文字元件（輸入框線、焦點框）門檻 3:1。

| 組合 | 前景 | 背景 | 對比度 |
| --- | --- | --- | --- |
| 淺 文字／頁面底 | #2B231D | #FAF6EF | 14.32:1 |
| 淺 文字／卡片 | #2B231D | #FFFFFF | 15.43:1 |
| 淺 文字／柔底 | #2B231D | #F0E8DA | 12.68:1 |
| 淺 次要文字／頁面底 | #6B5D4F | #FAF6EF | 5.90:1 |
| 淺 次要文字／柔底 | #6B5D4F | #F0E8DA | 5.22:1 |
| 淺 次要文字／卡片 | #6B5D4F | #FFFFFF | 6.36:1 |
| 淺 品牌／頁面底 | #A63F2A | #FAF6EF | 5.79:1 |
| 淺 品牌／卡片 | #A63F2A | #FFFFFF | 6.24:1 |
| 淺 品牌／柔底 | #A63F2A | #F0E8DA | 5.13:1 |
| 淺 白字／品牌（主要按鈕） | #FFFFFF | #A63F2A | 6.24:1 |
| 淺 白字／品牌深階（hover） | #FFFFFF | #8A3322 | 8.15:1 |
| 淺 品牌深階／品牌淡底（選中分類） | #8A3322 | #F7E3DA | 6.58:1 |
| 淺 品牌深階／蜜桃粉 | #8A3322 | #F2C7B6 | 5.28:1 |
| 淺 墨褐／蜜桃粉（標籤） | #2B231D | #F2C7B6 | 10.01:1 |
| 淺 墨褐／牛皮紙 | #2B231D | #E3D3B8 | 10.49:1 |
| 淺 米白字／墨褐（公告列、深按鈕） | #FAF6EF | #2B231D | 14.32:1 |
| 淺 白字／茶葉綠（新品標籤） | #FFFFFF | #5E7151 | 5.31:1 |
| 淺 success／淡底 | #4E5F43 | #E9EEE4 | 5.86:1 |
| 淺 warning／淡底 | #8A5A00 | #FBF1DC | 5.28:1 |
| 淺 danger／淡底 | #B3261E | #FBE7E7 | 5.51:1 |
| 淺 danger／卡片 | #B3261E | #FFFFFF | 6.54:1 |
| 淺 info／淡底 | #1F6AB0 | #E4EEF8 | 4.77:1 |
| 淺 停用字／停用底 | #6B5D4F | #ECE4D7 | 5.04:1 |
| 淺 輸入框線／卡片（非文字） | #8C7A67 | #FFFFFF | 4.12:1 |
| 淺 輸入框線／頁面底（非文字） | #8C7A67 | #FAF6EF | 3.83:1 |
| 淺 焦點框／頁面底（非文字） | #2B231D | #FAF6EF | 14.32:1 |
| 深 文字／頁面底 | #F3EADD | #18140F | 15.38:1 |
| 深 文字／卡片 | #F3EADD | #221C16 | 14.15:1 |
| 深 文字／柔底 | #F3EADD | #262019 | 13.53:1 |
| 深 次要文字／頁面底 | #BBAA95 | #18140F | 8.11:1 |
| 深 次要文字／卡片 | #BBAA95 | #221C16 | 7.46:1 |
| 深 次要文字／柔底 | #BBAA95 | #262019 | 7.13:1 |
| 深 品牌／頁面底 | #EE8A6E | #18140F | 7.41:1 |
| 深 品牌／卡片 | #EE8A6E | #221C16 | 6.82:1 |
| 深 品牌字／品牌（主要按鈕） | #2A0E06 | #EE8A6E | 7.30:1 |
| 深 品牌字／品牌深階（hover） | #2A0E06 | #F4A68F | 9.19:1 |
| 深 品牌深階／品牌淡底 | #F4A68F | #3A2119 | 7.58:1 |
| 深 反轉字／米色按鈕 | #18140F | #F3EADD | 15.38:1 |
| 深 文字／蜜桃暗 | #F3EADD | #5A2A20 | 9.86:1 |
| 深 success／淡底 | #A3B88F | #232B1D | 6.84:1 |
| 深 warning／淡底 | #F0C068 | #3A2C12 | 8.03:1 |
| 深 danger／淡底 | #FF7B72 | #3A1E1E | 6.02:1 |
| 深 info／淡底 | #6CB6FF | #16283B | 6.98:1 |
| 深 停用字／停用底 | #BBAA95 | #2E261F | 6.58:1 |
| 深 輸入框線／卡片（非文字） | #7D6E5E | #221C16 | 3.42:1 |
| 深 焦點框／頁面底（非文字） | #F3EADD | #18140F | 15.38:1 |

**和畫板不同、為對比度調整的地方**

- 輸入框外框：畫板用 `line` `#E2D6C3`（對白底約 1.4:1），不足非文字 3:1；輸入框與次要按鈕外框改用 `--ac-border-strong`（淺 `#8C7A67`、深 `#7D6E5E`）。卡片與裝飾分隔線仍用 `#E2D6C3`。
- 已完成／營業中綠色：畫板 `ok` 是 `#1B7A4B`，CIS2 規定好消息用茶葉綠；`#5E7151` 放在淡綠底上對比偏低，改用加深的 `#4E5F43`（5.86:1）；實心「新品」標籤才用 `#5E7151` 配白字（5.31:1）。
- 危險色：舊值 `#C42B2B` 和陶土紅太接近，改為 `#B3261E`，且售完一律加文字。

### 4.4 深淺模式與切換

- **預設淺色**。沒有使用者選擇時一律淺色（不依系統自動變深）。
- 頁首提供切換按鈕，三種狀態循環：淺色 → 深色 → 跟隨系統（依 `prefers-color-scheme`）。選擇存在 `localStorage` 的 `mini-theme`（`light`／`dark`／`system`），無法存取時只在當次頁面生效、不報錯。
- 實作：`<html data-theme="light|dark|system">`。`tokens.css` 寫法：`:root{淺色}`、`:root[data-theme=dark]{深色}`、`@media (prefers-color-scheme:dark){:root[data-theme=system]{深色}}`。深色值會重複兩次，加註解說明原因；`color-scheme` 也隨之設定（淺 `light`、深 `dark`）。
- 新增 `static/theme.js`（一般 script，放在 `<head>` 中、早於 CSS 套用前執行，避免閃爍）：讀取設定並設定 `data-theme`；綁定頁面上所有 `[data-theme-toggle]` 按鈕。購物頁與後台（含登入頁）都載入。
- 切換按鈕：44×44px，圖示＋可見文字或 `aria-label`，例如 `aria-label="切換顯示模式，目前：淺色"`；切換後更新 label，並在 `#feedback`（購物頁）或 `aria-live` 區告知。
- 後台的切換按鈕放在頁首 `head-actions`（使用者名稱左側）與登入卡片右上角。

## 5. 字體

| 用途 | 字體 | 規格 |
| --- | --- | --- |
| 字標 MiniMarket | Fraunces 600（外框化 SVG） | 只用於字標，見 3.3 |
| 中文標題、內文 | 本機字體堆疊 `"Noto Sans TC","PingFang TC","Microsoft JhengHei",system-ui,sans-serif`（沿用 `--ac-font`，移除 `Taipei Sans TC`） | 標題 700、內文 400；不下載字型 |
| 價格、數字 | 沿用 `--ac-font` ＋ `font-variant-numeric: tabular-nums`（`.num`） | 畫板用 Inter 600；本 Repo 不下載字型，故不用 Inter，價格 `font-weight:600` |

字級（CIS2，桌面）：大標 52/1.3 700、區塊標題 34/1.3 700、次區塊 28–30/1.3 700、內文 16–17/1.8 400、說明 13/1.6。新增 token：`--ac-f28:28px; --ac-f34:34px; --ac-f52:52px`。手機：大標 34px、區塊標題 26px。小標（例如「開店第 12 年」「STAFF PICKS」）14px、700、字距 0.12em、品牌色。

## 6. 版面、尺寸與元件（購物首頁）

整頁不再使用外框卡片包住；內容區最大寬 `--ac-content: 1240px`，左右內距 32px（平板 24px、手機 16px）。斷點沿用 640／1024px。由上到下：

### 6.1 公告列

- 墨褐底（`--ac-ink`）米白字（`--ac-on-ink`），13px，置中，上下 9px，字距 0.04em。
- 文案：「今天 15:00 前下單，當天出貨　·　宅配滿 $800 免運　·　到店自取不收運費」。手機可換行。
- 既有示範橫幅（`demo.js` 插入的 `.demo-banner`）保留，放在公告列上方；改用 `--ac-ink`／`--ac-on-ink` 以外的顏色區隔，建議 `--ac-warning-soft` 底＋`--ac-text` 字，避免兩條墨褐列連在一起。

### 6.2 頁首（header）

- 一列 flex wrap：標誌（46px 圖形＋字標＋標語 12px `--ac-muted` 字距 0.3em，整組連結回 `/`）、分類導覽、右側操作。上下 22px，間距 20px 36px。
- **分類導覽**：由商品資料產生（全部商品＋各分類，含飲品），15px；目前選取者 `--ac-text` 700 並加 `aria-current="true"`，其餘 `--ac-muted`。點擊＝設定分類篩選並捲到「全部商品」區。每個項目觸控高度至少 44px。手機改為頁首下方可橫向捲動的一列。
- **右側操作**（`margin-left:auto`）：
  - 主題切換鈕（44px 圓形外框）。
  - 「查訂單」：44px 高膠囊外框按鈕（`--ac-border`），放大鏡圖示，連到 `#lookup`。
  - 「購物車」：44px 高膠囊、`--ac-ink` 底 `--ac-on-ink` 字、700，提袋圖示＋「購物車 {件數} · {金額}」。可及名稱必須以「購物車 」開頭（既有測試依此找按鈕）。保留 `data-count`、`data-cart-total`。
- **搜尋**：從頁首移到「全部商品」區的標題列（6.6），保留 `#search-form`、`#search` 與「搜尋」按鈕。

### 6.3 Hero

- 兩欄 flex wrap，間距 48px，上 12px 下 56px：
  - 左（flex 1 1 420px，直向間距 22px）：小標「開店第 12 年 · 每週二、五進新貨」；H1「好茶、好豆子，<br>和每天的小東西。」52px；說明 17/1.9 `--ac-muted` 最大寬 480px：「我們是巷子裡的小雜貨店。架上每一樣東西店長都自己用過，網路下單後可以宅配，也可以下班順路來店裡拿。」
  - 行動列：**單一主要按鈕**「開始逛逛 →」（52px 高、圓角 26px、內距 0 30px、`--ac-brand` 底 `--ac-on-brand` 字、16px 700，連到 `#picks`）＋旁邊說明「今天營業到 20:00，可到店自取」（14px `--ac-muted`，前方 8px `--ac-success` 圓點，圓點 `aria-hidden`）。**不要**放第二顆按鈕。
  - 右（flex 1 1 520px）：5 欄 × 2 列（各 200px）圖片拼貼，間距 12px、圓角 20px、`object-fit:cover`：大圖跨 3 欄 2 列＝`/products/ethiopia-beans.webp`（衣索比亞咖啡豆），右上跨 2 欄＝`/products/jasmine.webp`（茉莉綠茶），右下跨 2 欄＝`/products/sesame-oil.webp`（純芝麻油）。為裝飾性圖片，`alt=""`（文字已說明）；首屏圖片不要 `loading=lazy`，加 `width/height`。
- 手機：圖片拼貼列高改 120px，置於文字下方。
- 這三張是固定的店面意象照，不隨庫存變動。舊版「本週主打／快沒貨了／最低價」動態推算區（`#promo`）移除。

### 6.4 服務特色帶

- 全寬 `--ac-surface` 底；內層 grid `repeat(auto-fit, minmax(220px,1fr))`，間距 24px，上下 28px。
- 每項：44px 圓形 `--ac-bg` 底、`--ac-brand` 字的單字記號（18px 700，`aria-hidden`）＋標題 16px 700＋說明 14/1.6 `--ac-muted`。
- 四項文案（依實際功能調整過，見第 9 節）：
  1. 免：免註冊下單｜不用註冊會員，下單後拿到訂單識別碼，隨時查進度。
  2. 取：到店自取｜下單後店長會備貨，下班順路來店裡拿。
  3. 運：滿 $800 免運｜15:00 前下單當天出貨，隔天送達。
  4. 問：問店長｜不知道怎麼挑？到店或打電話問，店長親自回答。

### 6.5 店長推薦（`#picks`）

- 區塊上 64px 下 24px，直向間距 28px。標題列：小標「STAFF PICKS」＋H2「店長這週在喝的」34px；右側文字連結「全部 {N} 樣商品 →」（N＝`/api/products` 筆數，連到 `#catalog`，底線 1px）。
- 卡片 grid `repeat(auto-fill, minmax(250px,1fr))`，間距 36px 24px。每張卡：
  - 正方形圖（圓角 18px、`--ac-art-bg` 底、hover 時圖片放大 1.04，`prefers-reduced-motion` 時不放大）。
  - 左上庫存標籤：庫存 ≤5 且 >0 顯示「剩 N 件」（warning 色），0 顯示「已售完」（danger 色）。
  - 右下浮動按鈕：44px 高膠囊。未加入時 `--ac-bg` 底、`--ac-text` 字「+ 加入」；已在購物車時 `--ac-ink` 底 `--ac-on-ink` 字「✓ 已加入 {數量}」。售完時停用並顯示「已售完」。
  - 名稱 17px 700 與價格（600、`.num`）同列兩端對齊。
  - 店長短評：15/1.7 `--ac-muted`，前後加「」。
- 推薦清單與短評寫在 `store.js` 的前端對照表，以商品圖片路徑（`illustration`）對應，只顯示 API 有回傳的商品，缺商品時略過該卡；四項全缺時整區隱藏：

  | illustration | 短評 |
  | --- | --- |
  | `/products/ethiopia-beans.webp` | 淺焙，有柑橘和花香。我早上都手沖這支。 |
  | `/products/oolong.webp` | 辦公室回沖三次還很香，最好入門的一包。 |
  | `/products/jasmine.webp` | 花香很乾淨，冰鎮後加一點蜂蜜剛好。 |
  | `/products/oriental.webp` | 天然的蜜香，送長輩不會失手。 |

- 按鈕可及名稱：`將{商品名}加入購物車`（與商品格相同格式；同一商品在頁面出現多次時，測試以 `.first()` 或限定區塊定位）。已加入時名稱改為 `將{商品名}再加一件到購物車，目前 {數量} 件`。

### 6.6 常備商品

- H2「廚房裡的老朋友」28px；grid `repeat(auto-fill, minmax(250px,1fr))`，間距 24px。
- 橫式卡：內距 12px、圓角 18px、`--ac-bg` 底、`--ac-border` 框；84px 正方形縮圖（圓角 12px）＋名稱 16px 700＋價格 15px `--ac-muted`；右側 44px 圓形「+」按鈕（外框 `--ac-border-strong`，可及名稱 `將{商品名}加入購物車`）；售完時按鈕停用並顯示「售完」標籤。
- 清單：`/products/soy-sauce.webp`、`/products/sesame-oil.webp`、`/products/sea-salt.webp`、`/products/nuts.webp`（同樣以前端對照表、缺商品略過）。

### 6.7 全部商品（`#catalog`）

畫板沒有畫這一區，但既有功能必須保留：

- 標題列：H2「全部商品」（或分類名、搜尋結果標題，沿用 `#list-title` 邏輯）＋「共 N 項」＋搜尋表單（右側，最小寬 280px，手機滿版）。
- 分類膠囊列（沿用 `#categories`、`aria-pressed`）：橫向捲動、44px 高、選中 `--ac-brand-soft` 底 `--ac-brand-strong` 字。頁首分類導覽與這列同步。
- 商品格沿用 `#products`、`.product`、`.art img` 結構與 `card()` 邏輯，外觀改為與店長推薦卡一致的風格（圓角 18px、無框或 `--ac-border-soft` 細框），保留分類、名稱、價格、庫存、標籤與「加入購物車」按鈕（44px）。
- 載入骨架、載入失敗「重試」、搜尋無結果空狀態全部保留。

### 6.8 查訂單（`#lookup`）

- 全寬 `--ac-surface` 底；內層兩欄 flex wrap，間距 40px，上下 56px。
  - 左：H2「不用註冊，也查得到訂單」30px；說明 16/1.8：「下單後會拿到一組訂單識別碼，貼上就能看到店長備貨到哪一步。」
  - 右：`--ac-bg` 卡片、內距 24px、圓角 20px：標籤「訂單識別碼」＋輸入框（44px、圓角 12px、`--ac-border-strong` 框、等寬字）＋「查詢」按鈕（44px、膠囊、`--ac-ink` 底）。
  - 查到後在卡片內顯示既有 `renderOrder` 結果，並加三段進度：`✓ 已下單` → `● 備貨中` → `可取貨`；依狀態 NEW／PREPARING／COMPLETED 點亮（NEW：第一段完成；PREPARING：第二段進行中 warning 色；COMPLETED：三段完成 success 色，文字「✓ 可取貨」）。進度用文字＋符號，不只靠顏色；整組以 `<ol aria-label="訂單進度">` 呈現。
- **改為首頁固定區塊**：移除舊的 `#lookup` 單獨頁面模式（`showLookupPage`、`.lookup-page*`）。網址帶 `#lookup` 時捲到此區並聚焦輸入框。保留 `#lookup-form`、`#order-id`、`#lookup-message`、`#lookup-result` 與 `mini-last-order` 自動帶入。

### 6.9 頁尾（`#visit`）

- grid `repeat(auto-fit, minmax(220px,1fr))`，間距 32px，14/1.9 `--ac-muted`，上 48px 下 56px。
- 四欄：字標＋標語｜「來店裡」[店家地址]、週二至週日 10:00–20:00，週一公休｜「取貨與運送」到店自取免運費、宅配滿 $800 免運，未滿酌收 $80｜「有問題找店長」電話 [店家電話]、LINE 官方帳號 [帳號]。
- 方括號內為**佔位文字**，不得換成任何真實資料。
- 下方一列保留既有連結與說明：「店家後台」（`/admin`）與 `<details>`「關於此示範」（文案不變：本機示範商店，不提供付款與配送……）。

### 6.10 購物車抽屜與成功對話框

結構、流程、文案與 id 全部沿用；只套新 token：抽屜 `--ac-bg` 底、標題字 20px 700、主要按鈕「建立訂單」陶土紅、數量按鈕 44px、遮罩 `--ac-backdrop`。

### 6.11 後台與登入頁

- `admin.css`：只改用新 token（多數已用 `--ac-*`，自動換色）；側欄底改 `--ac-bg`、選中項 `--ac-brand-soft`／`--ac-brand-strong`；頁面底 `--ac-page`。
- `AdminController.kt` 的 `logo` 字串換成 3.2 的遮陽棚圖形（色彩用 class，由 `admin.css` 指定 token）；側欄 24px 時用簡化版（因小於 32px）。登入頁標題區：48px 全彩圖形＋字標（`.wordmark`）＋「店家後台」文字，`<h1>` 的可及名稱維持「MiniMarket 店家後台」（後台測試與螢幕報讀依此）。
- `page()` 的 `<head>` 加入 `<link rel=icon href=/favicon.svg type=image/svg+xml>` 與 `<script src=/theme.js></script>`。
- 不改任何表單欄位、路由、權限與 CSRF。

### 6.12 靜態檔存取權限

`StoreSecurity.kt` 的 `permitAll` 清單需加入新檔：`/theme.js`、`/favicon.svg`、`/brand/**`；否則未登入時會被導向登入頁。不放寬其他路徑。

## 7. 互動與狀態

| 狀態 | 行為 |
| --- | --- |
| 載入中 | 超過 300ms 顯示商品骨架與「商品載入中…」（沿用）；店長推薦與常備商品區在資料到前顯示同尺寸骨架（`aria-hidden`），不顯示假資料。 |
| 載入失敗／離線 | 全部商品區顯示錯誤與「重試」（沿用）；推薦與常備區隱藏；Hero、特色帶、查單區照常可見。 |
| 空 | 搜尋無結果沿用空狀態文案；購物車空沿用文案。 |
| 售完 | 推薦卡、常備卡、商品格的按鈕都停用並顯示「已售完」／「售完」，圖片降低不透明度。 |
| 庫存不足 | 剩 ≤5 件顯示 warning 標籤；數量不得超過庫存（沿用）。 |
| 處理中（busy） | 下單時所有加入按鈕停用（沿用 `busy`），包含推薦與常備區。 |
| 已加入 | 推薦卡按鈕顯示「✓ 已加入 N」，購物車按鈕件數與金額即時更新。 |
| 圖片失敗 | 沿用 `image()`／`guardImages()` 分類備援圖示與「商品圖片準備中」，推薦與常備卡也使用同一函式。 |
| 主題 | 切換立即生效、重整後保留；`localStorage` 不可用時不報錯。 |
| 查單 | 格式錯誤、查詢中、找不到、成功四種訊息沿用。 |

動畫：按鈕按下縮放 0.97、圖片 hover 放大 1.04，皆 ≤0.4s；`@media (prefers-reduced-motion: reduce)` 時全部取消。

## 8. 無障礙

- 鍵盤：所有按鈕、連結、分類、主題切換都可 Tab 到達；焦點框 2px `--ac-focus`、offset 2px，深淺色皆清楚。
- 跳到主要內容連結（「跳到商品」，連到 `#picks` 或 `main`）放在頁面最前，聚焦時才顯示。
- 地標：`<header>`、`<nav aria-label="商品分類">`（頁首）、`<main>`、`<footer>`；每個區塊用 `aria-labelledby` 指到其標題；頁面只有一個 `<h1>`（Hero 標語），其餘為 `<h2>`／`<h3>`。原「全部商品」`<h1>` 改為 `<h2>`。
- 觸控目標至少 44×44px（含頁首分類、常備卡「+」、主題切換、推薦卡按鈕）。
- 圖片：裝飾圖 `alt=""`；商品圖沿用既有規則。標誌 SVG `aria-hidden`，由連結的 `aria-label="MiniMarket 首頁"` 或字標 `role="img"` 提供名稱。
- 狀態不只靠顏色：庫存、訂單進度都有文字或符號。
- 動態訊息沿用 `#feedback`、`role="status"`、`aria-live`。
- 390px 寬無橫向捲軸；文字放大 200% 不重疊。

## 9. 和畫板不同的地方（實作必須照本節）

1. **查訂單**：畫板是「訂單編號 A1027＋手機末三碼」；既有 API 只有訂單識別碼（UUID），不收手機。實作沿用訂單識別碼，文案改為「下單後會拿到一組訂單識別碼……」，不新增手機欄位。進度條依真實訂單狀態顯示，不顯示畫板的示範時間。
2. **特色帶「免註冊下單」「問店長」文案**：畫板提到「留手機」「LINE 傳訊息」，目前沒有這些功能，已改為 6.4 的文案。
3. **全部商品區、搜尋**：畫板沒有，為保留既有搜尋與分類功能而新增 6.7。
4. **頁首分類**：畫板沒有「飲品」；實作依商品資料動態產生，會包含飲品。
5. **字型**：畫板從 Google Fonts 載入 Fraunces、Inter、Noto Sans TC；實作不下載字型——字標用外框化 SVG，內文用本機字體堆疊，價格不用 Inter。
6. **色彩調整**：輸入框外框、成功綠、危險紅，見 4.3。
7. **主題切換**：畫板以屬性切換深淺，實作新增頁首三段切換鈕。
8. **舊主打區**：MINI-S006 的「本週主打／快沒貨了／最低價」動態推算區移除，由固定 Hero 與店長推薦取代。

## 10. 對應要修改的現有檔案

| 檔案 | 修改 |
| --- | --- |
| `server/src/main/resources/static/tokens.css` | 4 節全部 token、`data-theme` 三態、字級 token、`--ac-content:1240px`、`--ac-wordmark-w`、`.wordmark`、`prefers-reduced-motion` |
| `server/src/main/resources/static/index.html` | 依第 6 節重排；`<head>` 加 favicon、`theme.js`、新 title |
| `server/src/main/resources/static/store.css` | 首頁各區塊樣式、響應式；移除 `.promo`、`.hero`（舊）、`.tips`、`.lookup-page*` |
| `server/src/main/resources/static/store.js` | 推薦／常備對照表與渲染、頁首分類同步、已加入狀態、查單進度、移除 `renderPromo` 與 `showLookupPage`；API 呼叫、購物車、報價、下單、冪等鍵、查單邏輯不變 |
| `server/src/main/resources/static/theme.js`（新增） | 主題讀取、套用與切換 |
| `server/src/main/resources/static/favicon.svg`（新增） | 3.2 分頁圖示 |
| `server/src/main/resources/static/brand/minimarket-wordmark.svg` | 字標（已提交，勿改） |
| `server/src/main/resources/static/demo.css` | 示範橫幅改色（6.1） |
| `server/src/main/resources/static/admin.css` | 套新 token、標誌 class、主題切換鈕、登入頁字標 |
| `server/src/main/kotlin/tw/agentcraft/minimarket/admin/AdminController.kt` | 只改 `logo` 字串、`page()` head、登入頁品牌區與主題切換鈕；其餘不動 |
| `server/src/main/kotlin/tw/agentcraft/minimarket/orders/StoreSecurity.kt` | `permitAll` 加 `/theme.js`、`/favicon.svg`、`/brand/**` |
| `scripts/test-store-browser.mjs` | 首屏不再一定看得到 `#products` 商品圖：改為先捲到 `#catalog` 再檢查圖片；購物流程同前；新增首頁區塊、單一主要按鈕、主題切換與 390px 無橫向捲軸檢查 |
| `scripts/test-product-images.mjs` | 若 `store.js` 切片位置改變需同步；圖片函式行為不變 |
| `scripts/test-theme.mjs`（新增，可選） | 以 Node 測試 `theme.js` 的設定讀寫與 `localStorage` 失敗處理（不需瀏覽器） |
| `package.json` | 若新增測試，補對應 script；不新增依賴 |

## 11. 驗收條件

- [ ] 首頁依序有公告列、頁首、Hero、服務特色帶、店長推薦、常備商品、全部商品、查訂單、頁尾。
- [ ] Hero 只有一顆主要按鈕「開始逛逛 →」，旁邊是營業與自取說明。
- [ ] 頁首使用遮陽棚標誌＋ Fraunces 外框化字標＋標語「巷口的茶與日常雜貨」；沒有載入任何外部字型或 CDN。
- [ ] 店長推薦四張卡有店長短評、庫存標籤與「+ 加入／✓ 已加入 N」按鈕；缺商品時略過。
- [ ] 常備商品四張橫式卡可加入購物車。
- [ ] 分類篩選、搜尋、加入購物車、調數量、報價、建立訂單、複製識別碼、重整後查單全部可用（`npm run test:browser` 390／1280px 通過）。
- [ ] 後台登入、訂單、商品庫存功能不變，顯示新標誌與配色（`test-admin-browser.mjs` 通過，若有環境）。
- [ ] 預設淺色；切換鈕可切到深色與跟隨系統，重整後保留；後台與登入頁也套用。
- [ ] 所有 token 值與第 4 節一致；`--ac-*` 命名沿用。
- [ ] 頁尾地址、電話、LINE 為佔位文字，沒有任何真實個資。
- [ ] 觸控目標 ≥44px、焦點框可見、390px 無橫向捲軸、`prefers-reduced-motion` 取消動畫。
- [ ] API 路徑與資料格式未改；`./server/gradlew -p server test -PunitOnly`（或可執行的 Gradle 測試）與 Node 測試通過。
- [ ] `git diff --check` 通過；沒有憑證、個資或私人路徑。
