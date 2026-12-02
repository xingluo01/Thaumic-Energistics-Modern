---
navigation:
  title: 靈氣與光環部件
  position: 40
  parent: thaumicenergistics_ce:modern-index.md
  icon: thaumicenergistics_modern:vis_emitter
item_ids:
- thaumicenergistics_modern:vis_emitter
- thaumicenergistics_modern:vis_collector
- thaumicenergistics_modern:vis_receiver
---

# 靈氣與光環部件

三個線纜部件負責靈氣的進出。貼上任意線纜，用網路工具打開。

## 釋放器與汲取器

<ItemLink id="thaumicenergistics_modern:vis_emitter" /> 盯著周圍的靈氣，讀數低於你設的百分比就從網路取靈氣補上。<ItemLink id="thaumicenergistics_modern:vis_collector" /> 反過來，靈氣高過閾值的那部分抽進網路。

兩個搭在一起，要麼把一塊地壓在某個水平，要麼擋住一個長得太滿的節點，免得它溢出成咒波。兩者沿用 ME 發信器的介面，但去掉了紅石、合成與模糊那幾個在這裡沒意義的開關，能調的只有百分比。網路裡沒有靈氣元件就無處可搬，部件會一直閒著。

## 接收器

<ItemLink id="thaumicenergistics_modern:vis_receiver" /> 直接從魔力中繼器取靈氣。貼在中繼器的接觸面上，它能給多少 centivis 就按 100 centivis = 1 vis 折進網路。沒有介面，不需要紅石，網路供電後自己開始搬。

## 注意

靈氣按區塊計，部件只作用在自己貼著的那一塊，同一區塊上的兩個部件讀到同一個數。這裡沒有無中生有：釋放器與汲取器搬的是已經存在的靈氣，接收器只是把中繼器裡的靈氣搬進網路。部件看著不動時，先去網路裡確認有沒有靈氣元件、驅動器裡還有沒有位置。

更快的版本在[拓展靈氣部件](vis-aura-extended.md)。
