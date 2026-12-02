---
navigation:
  title: 灵气与光环部件
  position: 40
  parent: modern-index.md
  icon: thaumicenergistics_modern:vis_emitter
item_ids:
- thaumicenergistics_modern:vis_emitter
- thaumicenergistics_modern:vis_collector
- thaumicenergistics_modern:vis_receiver
---

# 灵气与光环部件

<GameScene zoom="6" background="transparent">
  <ImportStructure src="../assets/assemblies/vis_parts.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

三个线缆部件负责搬运灵气。贴上线缆，用网络工具打开。

## 释放器

<ItemLink id="thaumicenergistics_modern:vis_emitter" /> 在区块灵气低于设定百分比时从网络取灵气补上，补到设定值为止。

## 汲取器

<ItemLink id="thaumicenergistics_modern:vis_collector" /> 把高于设定百分比的那部分灵气抽进网络。

两者都需要网络里有灵气元件，否则灵气无处安放，部件闲置。

## 接收器

<ItemLink id="thaumicenergistics_modern:vis_receiver" /> 贴在魔力中继器的接触面上，把中继器的灵气抽进网络。没有界面，不需要红石，网络供电即开始。

接收器每 30 秒结算一次，单次最多汲取 2 Vis。每个要素抽完至少留 1 点，抽空会让节点熄灭。

## 灵气按区块计

部件只读写自己贴着的那一个区块，同一区块上的两个部件读到同一个值。

更快的版本在[拓展灵气部件](vis-aura-extended.md)。
