---
navigation:
  title: 靈氣存儲
  position: 30
  parent: modern-index.md
  icon: thaumicenergistics_modern:vis_storage_cell_1k
item_ids:
- thaumicenergistics_modern:vis_storage_cell_1k
- thaumicenergistics_modern:vis_storage_component_1k
- thaumicenergistics_modern:vis_storage_housing
---

# 靈氣存儲

靈氣介面能把光環抽進網路，但沒有元件就沒地方放。<ItemLink id="thaumicenergistics_modern:vis_storage_cell_1k" /> 存靈氣的方式和物品元件存物品一樣：一種類型、一個讀數，網路把它當普通庫存看。

## 能存多少

一個字節裝 1 Vis：元件內部按 centivis 計數，1 Vis 折 25 centivis，而一個字節正好 25 centivis。所以 1k 元件裝 1 016 Vis，每一檔都跑滿自己的字節數。靈氣只有一種 key，一個類型就夠，類型上限永遠碰不到。十檔從 1k 排到 256M；大檔的意義是讓八頁裝配室和終端共用一份存儲，而不是插一排介面。

## 在網路裡

元件放進驅動器或 ME 箱，終端裡就會和物品一起顯示靈氣。凡是向網路要靈氣的都會從這裡扣：靈氣連接卡、釋放器、支付成本的拓展奧術裝配室。

## 與 ME 元件一樣的手勢

這就是 ME 存儲元件，所以手勢也一樣。

- 元件為空時手持它 shift+右鍵，外殼與組件會一起拆回來。
- 和更高檔的組件一起合成即可升級，裡面的東西保留，低檔組件退回。
- 三個升級卡槽，和流體元件一樣：反向卡、均分卡、虛空卡。這裡只有虛空卡會改變行為——元件滿後多出來的靈氣被丟棄。模糊卡插不進去，靈氣沒有耐久和 NBT 可供比較。
- 分區在這裡沒有意義。只有一種靈氣 key，白名單只有一項可放，而它預設就是放行的。

## 組件與元件

<ItemLink id="thaumicenergistics_modern:vis_storage_component_1k" /> 是內層骨架，外面套一枚 <ItemLink id="thaumicenergistics_modern:vis_storage_housing" />，由石英玻璃、紅石、神秘錠與黃銅做成。外殼是個獨立部件：做好的外殼加組件拼出的元件，與把材料直接擺在合成格裡做出的元件耗材完全相同。組件是研究門檻，用它做出的元件與它解鎖於同一條研究。4k 以上每檔都以低一檔的組件為中心，並且要計算處理器。

完整表格在[存儲檔位](vis-storage-tiers.md)。
