---
navigation:
  title: 灵气存储
  position: 60
  parent: thaumicenergistics_ce:automation.md
  icon: thaumicenergistics_modern:vis_storage_cell_1k
item_ids:
- thaumicenergistics_modern:vis_storage_cell_1k
- thaumicenergistics_modern:vis_storage_component_1k
- thaumicenergistics_modern:vis_storage_cell_256m
- thaumicenergistics_modern:vis_storage_component_256m
---

# 灵气存储

灵气接口能把环境里的灵气抽进网络，可没有元件就没有地方存它。<ItemLink id="thaumicenergistics_modern:vis_storage_cell_1k" /> 存灵气的样子和物品元件存物品一样：一种类型、一个读数，网络把它当成普通库存看待。

## 元件存什么

灵气元件每字节折 25 centivis，1 vis 是 100 centivis，所以 1k 元件大约装 256 vis。灵气只有一种 key，一个类型就够，永远不会碰到类型上限。十档从 1k 排到 256M；大档存在的意义是让八页装配室和终端共用一份缓冲，而不是插一排接口。

## 组件与元件

<ItemLink id="thaumicenergistics_modern:vis_storage_component_1k" /> 是里面的结晶格，外面那层外壳仍是 AE 元件的样子：石英玻璃、红石与神秘锭。组件是研究的门槛——组件与用它的元件由同一条研究解锁，每一档点名自己的处理器，1k 用逻辑处理器，1M 以上换成工程处理器。

## 怎么用

元件插进 ME 驱动器之后，灵气会和物品一起出现在终端里，任何向网络要灵气的东西都能取到：魔力访问卡、释放器，或者拓展奥术装配室结算一笔账。它没有单独的界面，也没有分区面板——灵气元件按设计只存一种类型，分区没有东西可分出。

## 档位

| 组件 | 容量 | 处理器 |
|---|---|---|
| 1k | 约 256 vis | 逻辑 |
| 4k | 约 1 024 vis | 逻辑 |
| 16k | 约 4 096 vis | 运算 |
| 64k | 约 16 384 vis | 运算 |
| 256k | 约 65 536 vis | 运算 |
| 1M | 约 262 144 vis | 工程 |
| 4M | 约 1 048 576 vis | 工程 |
| 16M | 约 4 194 304 vis | 工程 |
| 64M | 约 16 777 216 vis | 工程 |
| 256M | 约 67 108 864 vis | 工程 |
