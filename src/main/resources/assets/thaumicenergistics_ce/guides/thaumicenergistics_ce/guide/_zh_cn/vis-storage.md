---
navigation:
  title: 灵气存储
  position: 30
  parent: thaumicenergistics_ce:modern-index.md
  icon: thaumicenergistics_modern:vis_storage_cell_1k
item_ids:
- thaumicenergistics_modern:vis_storage_cell_1k
- thaumicenergistics_modern:vis_storage_component_1k
---

# 灵气存储

灵气接口能把环境灵气抽进网络，可没有元件就没地方存。<ItemLink id="thaumicenergistics_modern:vis_storage_cell_1k" /> 存灵气的样子和物品元件存物品一样：一种类型、一个读数，网络把它当普通库存看待。

## 元件存什么

每个字节折 25 centivis，1 vis 是 100 centivis，所以 1k 元件大约装 256 vis。灵气只有一种 key，一个类型就够，永远碰不到类型上限。十档从 1k 排到 256M；大档的意义是让八页装配室和终端共用一份缓冲，而不是插一排接口。

## 组件与元件

<ItemLink id="thaumicenergistics_modern:vis_storage_component_1k" /> 是里面的结晶格，外面那层仍是 AE 元件的外壳：石英玻璃、红石与神秘锭。组件就是研究门槛——组件和用它的元件由同一条研究解锁，每一档点名自己的处理器；往上每一档，组件中心还嵌着上一档的组件。

## 怎么用

元件插进 ME 驱动器后，灵气会和物品一起出现在终端里，任何向网络要灵气的东西都能取到：魔力访问卡、释放器，或者拓展奥术装配室结算一笔账。它没有单独的界面，也没有分区面板——元件按设计只存一种类型，你没东西可分。

完整表格在[存储档位](vis-storage-tiers.md)。
