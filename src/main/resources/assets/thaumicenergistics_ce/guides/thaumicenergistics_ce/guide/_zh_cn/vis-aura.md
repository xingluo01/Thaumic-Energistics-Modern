---
navigation:
  title: 灵气与光环部件
  position: 40
  parent: thaumicenergistics_ce:modern-index.md
  icon: thaumicenergistics_modern:vis_emitter
item_ids:
- thaumicenergistics_modern:vis_emitter
- thaumicenergistics_modern:vis_collector
- thaumicenergistics_modern:vis_receiver
---

# 灵气与光环部件

三个线缆部件负责灵气的进出。贴上任意线缆，用网络工具打开。

## 释放器与汲取器

<ItemLink id="thaumicenergistics_modern:vis_emitter" /> 盯着周围的灵气，读数低于你设的百分比就从网络取灵气补上。<ItemLink id="thaumicenergistics_modern:vis_collector" /> 反过来，灵气高过阈值的那部分抽进网络。

两个搭在一起，要么把一块地压在某个水平，要么挡住一个长得太满的节点，免得它溢出成咒波。两者沿用 ME 发信器的界面，但去掉了红石、合成与模糊那几个在这里没意义的开关，能调的只有百分比。网络里没有灵气元件就无处可搬，部件会一直闲着。

## 接收器

<ItemLink id="thaumicenergistics_modern:vis_receiver" /> 直接从魔力中继器取灵气。贴在中继器的接触面上，它能给多少 centivis 就按 100 centivis = 1 vis 折进网络。没有界面，不需要红石，网络供电后自己开始搬。

## 注意

灵气按区块计，部件只作用在自己贴着的那一块，同一区块上的两个部件读到同一个数。这里没有无中生有：释放器与汲取器搬的是已经存在的灵气，接收器只是把中继器里的灵气搬进网络。部件看着不动时，先去网络里确认有没有灵气元件、驱动器里还有没有位置。

更快的版本在[拓展灵气部件](vis-aura-extended.md)。
