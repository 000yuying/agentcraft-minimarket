---
ticket: MINI-S064
title: 第三輪 Lucide 圖示與自帶字型收尾
branch: feat/MINI-S064-lucide-fonts
status: 待人工初驗與 Code Review（未 commit、未 push）
based_on: MINI-S060（上一輪未提交修改，已完整驗收並修正）
backend_change: StoreSecurity.kt 放行 /fonts/**、/icons/**；AdminController.kt 僅替換圖示與符號（業務邏輯、API 未動）
chinese_font: 本輪不加（等套件核准）；字型堆疊已無 Taipei Sans TC
third_party: docs/third-party-licenses.md
not_done: 中文字型、手機版後台表格水平捲動（既有）、ui-kit 在 Spring 下的 iframe 限制
---

# MINI-S064 第三輪 Lucide 圖示與自帶字型

接續 [MINI-S060 紀錄](MINI-S060.md)。上一輪未經初驗，本輪逐項驗收後修正下列問題。

## 驗收發現並修正的問題

1. `icons/icons.svg` 不是良構 XML：每個 symbol 內殘留巢狀 `<svg>` 開頭卻無結尾，外部 sprite 可能整份解析失敗。已用腳本重新產生，並加測試檢查結構與引用。
2. `store.js` 以 module 載入後，原測試只切片執行，未發現我修改時的語法錯誤；本輪改後以 `node --check` 與真實瀏覽器確認。
3. 首頁服務特色、「開始逛逛 →」、「全部 N 樣商品 →」在設計稿無圖示（為純文字），上一輪新增了圖示，已還原為原本的單字徽章與文字箭頭。
4. 「+ 加入」在設計稿是純文字，改回文字；「✓ 已加入」設計稿為勾號字元，改 Lucide check（16px）。
5. 商品圖缺漏備援原為六種分類圖示，設計稿無對應，改單一 Lucide image-off。
6. 訂單進度的 ✓／●／○ 改為節點圓圈：完成為實心圓加 check（12px），進行中為空心圓加 CSS 圓點，未到為空心圓，不再用符號或額外圖示。
7. 店長後台（Kotlin 產生）：自繪 SVG 側欄圖示、「☼」「✓」「⚠」「● 」「↻」「‹ ›」「□」均處理。
8. ui-kit 的 404、500 狀態在設計稿沒有圓形底圖示，只有大字代碼，已移除圖示；500 的重試按鈕依設計稿加 rotate-cw 16px。
9. `scripts/test-ui-browser.mjs` 有兩個既有缺陷（移除 aria-busy 後 locator 失配；原生 dialog Tab 循環會短暫落到 body），已修正斷言而不放寬「焦點不落到背後頁面」的意圖。

## 圖示對照表

| 位置 | Lucide 名稱 | 尺寸 |
| --- | --- | --- |
| 店面頁首「查訂單」、搜尋按鈕 | search | 18 |
| 店面購物車按鈕 | shopping-bag | 18 |
| 購物車抽屜關閉 | x | 20 |
| 購物車數量減／加 | minus／plus | 16 |
| 商品卡「已加入 N」 | check | 16 |
| 訂單進度完成節點 | check | 12（20 圓內） |
| 複製訂單識別碼按鈕 | copy | 16 |
| 商品圖缺漏備援 | image-off | 16／48 |
| 主題切換（店面、後台、登入） | sun／moon／monitor | 18 |
| 後台側欄 訂單／商品庫存／回購物頁／登出 | clipboard-list／package／store／log-out | 20 |
| 後台登入失敗提示 | triangle-alert | 18（設計稿同） |
| 後台已登出提示 | check | 18 |
| 後台商品縮圖缺漏 | image-off | 20 |
| ui-kit 頁首／圖示按鈕 | menu／search／shopping-bag／x | 18 |
| ui-kit 狀態頁（空、無結果、離線）圓形底 | shopping-bag／search／wifi-off | 28 |
| ui-kit 500 重試 | rotate-cw | 16 |

改成純文字：開始逛逛 →、全部 N 樣商品 →、+ 加入、服務特色單字徽章（免／取／運／問）、訂單狀態標籤（新訂單／備貨中／已完成）、後台統計說明（原「● 」）、重新整理按鈕（原「↻」）、分頁「上一頁／下一頁」（原「‹ ›」）。
移除：ui-kit 404、500 的圖示與圓形底（設計稿只有大字代碼）、店面分類備援的六種分類圖示。

Sprite 共 20 個圖示，不含未使用者；授權、版本見 `docs/third-party-licenses.md`。三款字型皆有用到（Inter 介面、JetBrains Mono 識別碼、Fraunces 僅 MiniMarket 字標）。

## 驗證指令與實際結果

- `npm ci`：依鎖定檔安裝 playwright 1.65.2，未新增套件。
- `npm run test:redesign`：16／16 通過；`npm run test:theme`：5／5；`npm run test:config`：3／3；`node --test scripts/test-product-images.mjs scripts/test-demo-ui.mjs`：6／6。
- `node scripts/test-ui-browser.mjs`：1440／390 各淺色深色 4 組全部 PASS（無水平溢位、載入尺寸、減少動態、抽屜 Tab／Escape／焦點歸還）。
- `./server/gradlew -p server --offline test -PunitOnly`：成功；`./server/gradlew -p server --offline test`（完整，Testcontainers 使用 Docker）：成功。
- `node scripts/check-standard.mjs` 與 `node workspace-packages/engineering-standard/scripts/check.mjs`：通過（僅代表規範引用一致）。
- 真實畫面：另以本機 Docker 的 PostgreSQL 容器啟動 Spring Boot（jar，靜態檔指向原始碼目錄），灌入示範資料後以 Playwright 截圖；完成後容器與程序已關閉。
- 字型：店面與後台 `document.fonts` 的 Inter、JetBrains Mono、Fraunces 皆 loaded；字標為 Fraunces，內文為 Inter 加系統中文；網路無字型或圖示 404。唯一 404 是示範模式關閉時的 `/api/demo`（預期）。
- ui-kit：Spring 對所有頁面加 `X-Frame-Options: DENY`，展示頁的 iframe 在 Spring 下為空白（既有限制，未改後端）。因此 ui-kit 改用靜態檔伺服器開啟驗收；兩個 iframe 內 Inter／Fraunces 已載入、無符號殘留、載入按鈕 `animation-name: ui-spin`（會轉動）、對話框 Esc 關閉且焦點回到觸發按鈕；圖示實測尺寸與上表一致。

## 截圖檢查結論

通過：店面首頁、商品列表、已加入狀態、購物車抽屜、建立訂單與查詢（進度節點）、店長登入（含錯誤）、後台訂單、後台商品庫存、ui-kit，皆在 1440×1000 與 390×900 的淺色與深色截取。無文字符號、Emoji、自繪圖示殘留（原始碼與頁面文字皆以程式掃描；品牌 Logo 為例外）；圖示與文字垂直置中。目視逐張細看者：店面全頁（桌機淺色）、購物車（桌機深色）、後台訂單（桌機淺色）、查詢結果、後台登入失敗（手機深色）、後台商品（手機淺色）、ui-kit 深色全頁；其餘截圖已由程式檢查圖示尺寸與字型但未逐張目視。

## 未完成與限制

- 中文字型（思源黑體）未加，等核准。
- Spring 下 ui-kit 的 iframe 因 `X-Frame-Options: DENY` 無法顯示，需另行決定（例如展示頁專用 frame 政策）。
- 手機版後台表格仍需水平捲動（既有版面，未動）。
- Portal 全域進度超出本工作樹可寫範圍，未同步。
- 未 commit、push、切換分支或開 PR。
