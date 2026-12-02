---
navigation:
  title: 灵气与光环部件
  position: 70
  parent: thaumicenergistics_ce:automation.md
  icon: thaumicenergistics_modern:vis_emitter
item_ids:
- thaumicenergistics_modern:vis_emitter
- thaumicenergistics_modern:vis_collector
- thaumicenergistics_modern:vis_receiver
- thaumicenergistics_modern:vis_storage_cell_1k
---

# 灵气与光环部件

三个线缆部件把灵气接进网络，也送得回去：两个与所在区块的灵气交换，一个从中继器里抽。<ItemLink id="thaumicenergistics_modern:vis_emitter" /> 盯着周围的灵气，读数低于设定的百分比就从网络里取灵气补上；<ItemLink id="thaumicenergistics_modern:vis_collector" /> 反过来，灵气高过阈值的那部分会被抽进网络。两个部件一起，要么把一块地维持在某个水平，要么挡住一个长得太满的灵气节点，免得它溢出成咒波。

## 界面

释放器与汲取器沿用 ME 发信器的界面，但去掉了红石、合成与模糊那几个在这里没有意义的开关。真正需要调的只有百分比。网络里没有可存灵气的元件时，部件会闲着——它没有地方搬运。

## 接收器

<ItemLink id="thaumicenergistics_modern:vis_receiver" /> 直接从魔力中继器取灵气。把它贴在中继器的接触面上，中继器能给多少 centivis，它就按 100 centivis = 1 vis 折进网络。没有界面，也不需要红石，网络供电之后自己开始搬。

## 注意

灵气按区块计，部件只作用在自己贴着的那一块，同一区块上的两个部件读到的是同一个数。这里没有无中生有：释放器与汲取器搬的是已经存在的灵气，接收器只是把中继器里的灵气搬进网络。部件看起来不动时，先去网络里确认有没有灵气元件，以及驱动器里还有没有位置。
