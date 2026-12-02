---
navigation:
  title: 靈氣與光環部件
  position: 40
  parent: modern-index.md
  icon: thaumicenergistics_modern:vis_emitter
item_ids:
- thaumicenergistics_modern:vis_emitter
- thaumicenergistics_modern:vis_collector
- thaumicenergistics_modern:vis_receiver
---

# 靈氣與光環部件

<GameScene zoom="6" background="transparent">
  <ImportStructure src="../assets/assemblies/vis_parts.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

三個線纜部件負責搬運靈氣。貼上線纜，用網路工具打開。

## 釋放器

<ItemLink id="thaumicenergistics_modern:vis_emitter" /> 在區塊靈氣低於設定百分比時從網路取靈氣補上，補到設定值為止。

## 汲取器

<ItemLink id="thaumicenergistics_modern:vis_collector" /> 把高於設定百分比的那部分靈氣抽進網路。

兩者都需要網路裡有靈氣元件，否則靈氣無處安放，部件閒置。

## 接收器

<ItemLink id="thaumicenergistics_modern:vis_receiver" /> 貼在魔力中繼器的接觸面上，把中繼器的靈氣抽進網路。沒有介面，不需要紅石，網路供電即開始。

接收器每 30 秒結算一次，單次最多汲取 2 Vis。每個要素抽完至少留 1 點，抽空會讓節點熄滅。

## 靈氣按區塊計

部件只讀寫自己貼著的那一個區塊，同一區塊上的兩個部件讀到同一個值。

更快的版本在[拓展靈氣部件](vis-aura-extended.md)。
