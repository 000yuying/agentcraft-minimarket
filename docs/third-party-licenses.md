# 第三方圖示與字型授權

本機靜態資源隨專案提供，執行時不連線字型服務；本次未新增 npm 套件。

| 名稱 | 版本（來源套件） | 授權 | 來源 |
| --- | --- | --- | --- |
| Lucide | lucide-static 1.92.0 | ISC | https://lucide.dev ／ https://www.npmjs.com/package/lucide-static |
| Inter | @fontsource-variable/inter 5.3.2 | OFL 1.1 | https://fontsource.org/fonts/inter |
| JetBrains Mono | @fontsource-variable/jetbrains-mono 5.3.1 | OFL 1.1 | https://fontsource.org/fonts/jetbrains-mono |
| Fraunces | @fontsource-variable/fraunces 5.3.2 | OFL 1.1 | https://fontsource.org/fonts/fraunces |

Lucide 原始圖形合併至 `server/src/main/resources/static/icons/icons.svg`，授權全文位於同目錄 `LICENSE`。目前收錄 menu、search、shopping-bag、x、plus、minus、check、sun、moon、monitor、wifi-off、image-off、rotate-cw、copy、chart-no-axes-column、package、clipboard-list、log-out、triangle-alert、store 共 20 個，僅用於設計畫板 AgentCraft 七個產品設計提案有圖示的位置（或原本即有圖示的功能位置），以原始圖形呈現，統一 1.8 線寬、圓端點及 currentColor。

三款字型的 latin 可變字重檔及各自 `*-LICENSE` 位於 `server/src/main/resources/static/fonts/`；CSS 使用 Fontsource latin unicode-range，中文沿用系統字型。Inter 為介面與數字字型，JetBrains Mono 用於等寬識別碼，Fraunces 僅用於 MiniMarket 品牌字。
