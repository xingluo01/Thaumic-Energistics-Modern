---
navigation:
  title: 靈氣與光環部件
  position: 70
  parent: thaumicenergistics_ce:automation.md
  icon: thaumicenergistics_modern:vis_emitter
item_ids:
- thaumicenergistics_modern:vis_emitter
- thaumicenergistics_modern:vis_collector
- thaumicenergistics_modern:vis_receiver
- thaumicenergistics_modern:vis_storage_cell_1k
---

# 靈氣與光環部件

三個線纜部件把靈氣接進網絡，也送得回去：兩個與所在區塊的靈氣交換，一個從中繼器裡抽。<ItemLink id="thaumicenergistics_modern:vis_emitter" /> 盯著周圍的靈氣，讀數低於設定的百分比就從網絡裡取靈氣補上；<ItemLink id="thaumicenergistics_modern:vis_collector" /> 反過來，靈氣高過閾值的那部分會被抽進網絡。兩個部件一起，要么把一塊地維持在某個水平，要么擋住一個長得太滿的靈氣節點，免得它溢出成咒波。

## 介面

釋放器與汲取器沿用 ME 發信器的介面，但去掉了紅石、合成與模糊那幾個在這裡沒有意義的開關。真正需要調的只有百分比。網絡裡沒有可存靈氣的元件時，部件會閒著——它沒有地方搬運。

## 接收器

<ItemLink id="thaumicenergistics_modern:vis_receiver" /> 直接從魔力中繼器取靈氣。把它貼在中繼器的接觸面上，中繼器能給多少 centivis，它就按 100 centivis = 1 vis 折進網絡。沒有介面，也不需要紅石，網絡供電之後自己開始搬。

## 注意

靈氣按區塊計，部件只作用在自己貼著的那一塊，同一區塊上的兩個部件讀到的是同一個數。這裡沒有無中生有：釋放器與汲取器搬的是已經存在的靈氣，接收器只是把中繼器裡的靈氣搬進網絡。部件看起來不動時，先去網絡裡確認有沒有靈氣元件，以及驅動器裡還有沒有位置。
