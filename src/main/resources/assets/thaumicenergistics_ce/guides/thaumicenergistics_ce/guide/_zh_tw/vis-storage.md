---
navigation:
  title: 靈氣存儲
  position: 30
  parent: thaumicenergistics_ce:modern-index.md
  icon: thaumicenergistics_modern:vis_storage_cell_1k
item_ids:
- thaumicenergistics_modern:vis_storage_cell_1k
- thaumicenergistics_modern:vis_storage_component_1k
---

# 靈氣存儲

靈氣介面能把環境靈氣抽進網絡，可沒有元件就沒地方存。<ItemLink id="thaumicenergistics_modern:vis_storage_cell_1k" /> 存靈氣的樣子和物品元件存物品一樣：一種類型、一個讀數，網絡把它當普通庫存看待。

## 元件存什麼

每個字節折 25 centivis，1 vis 是 100 centivis，所以 1k 元件大約裝 256 vis。靈氣只有一種 key，一個類型就夠，永遠碰不到類型上限。十檔從 1k 排到 256M；大檔的意義是讓八頁裝配室和終端共用一份緩衝，而不是插一排介面。

## 組件與元件

<ItemLink id="thaumicenergistics_modern:vis_storage_component_1k" /> 是裡面的結晶格，外面那層仍是 AE 元件的外殼：石英玻璃、紅石與神秘錠。組件就是研究門檻——組件和用它的元件由同一條研究解鎖，每一檔點名自己的處理器；往上每一檔，組件中心還嵌著上一檔的組件。

## 怎麼用

元件插進 ME 驅動器後，靈氣會和物品一起出現在終端裡，任何向網絡要靈氣的東西都能取到：魔力訪問卡、釋放器，或者拓展奧術裝配室結算一筆帳。它沒有單獨的介面，也沒有分區面板——元件按設計只存一種類型，你沒東西可分。

完整表格在[存儲檔位](vis-storage-tiers.md)。
