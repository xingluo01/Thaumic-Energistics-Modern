---
navigation:
  title: 靈氣存儲
  position: 60
  parent: thaumicenergistics_ce:automation.md
  icon: thaumicenergistics_modern:vis_storage_cell_1k
item_ids:
- thaumicenergistics_modern:vis_storage_cell_1k
- thaumicenergistics_modern:vis_storage_component_1k
- thaumicenergistics_modern:vis_storage_cell_256m
- thaumicenergistics_modern:vis_storage_component_256m
---

# 靈氣存儲

靈氣介面能把環境裡的靈氣抽進網絡，可沒有元件就沒有地方存它。<ItemLink id="thaumicenergistics_modern:vis_storage_cell_1k" /> 存靈氣的樣子和物品元件存物品一樣：一種類型、一個讀數，網絡把它當成普通庫存看待。

## 元件存什麼

靈氣元件每字節折 25 centivis，1 vis 是 100 centivis，所以 1k 元件大約裝 256 vis。靈氣只有一種 key，一個類型就夠，永遠不會碰到類型上限。十檔從 1k 排到 256M；大檔存在的意義是讓八頁裝配室和終端共用一份緩衝，而不是插一排介面。

## 組件與元件

<ItemLink id="thaumicenergistics_modern:vis_storage_component_1k" /> 是裡面的結晶格，外面那層外殼仍是 AE 元件的樣子：石英玻璃、紅石與神秘錠。組件是研究的門檻——組件與用它的元件由同一條研究解鎖，每一檔點名自己的處理器，1k 用邏輯處理器，1M 以上換成工程處理器。

## 怎麼用

元件插進 ME 驅動器之後，靈氣會和物品一起出現在終端裡，任何向網絡要靈氣的東西都能取到：魔力訪問卡、釋放器，或者拓展奧術裝配室結算一筆賬。它沒有單獨的介面，也沒有分區面板——靈氣元件按設計只存一種類型，分區沒有東西可分出。

## 檔位

| 組件 | 容量 | 處理器 |
|---|---|---|
| 1k | 約 256 vis | 邏輯 |
| 4k | 約 1 024 vis | 邏輯 |
| 16k | 約 4 096 vis | 運算 |
| 64k | 約 16 384 vis | 運算 |
| 256k | 約 65 536 vis | 運算 |
| 1M | 約 262 144 vis | 工程 |
| 4M | 約 1 048 576 vis | 工程 |
| 16M | 約 4 194 304 vis | 工程 |
| 64M | 約 16 777 216 vis | 工程 |
| 256M | 約 67 108 864 vis | 工程 |
