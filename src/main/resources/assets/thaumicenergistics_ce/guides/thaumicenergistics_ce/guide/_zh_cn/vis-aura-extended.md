---
navigation:
  title: 拓展灵气部件
  position: 45
  parent: thaumicenergistics_ce:modern-index.md
  icon: thaumicenergistics_modern:extended_vis_emitter
item_ids:
- thaumicenergistics_modern:extended_vis_emitter
- thaumicenergistics_modern:extended_vis_collector
- thaumaturge:arcane_workbench_charger
---

# 拓展灵气部件

<ItemLink id="thaumicenergistics_modern:extended_vis_emitter" /> 与 <ItemLink id="thaumicenergistics_modern:extended_vis_collector" /> 用的是与普通版同一套阈值，只改了两处。

## 改了什么

- 比对从二十刻提到五刻，一秒里干四倍的活。
- 作用范围从脚下那一块扩到以自身为中心的九个区块。

九个区块各自比对自己的基准灵气量，所以架在林地与沙漠交界处时，两边分开补齐，不取平均。未加载的区块直接跳过，不会为了搬运把它强行加载。

## 代价

两者的配方都在普通版旁边加一枚 <ItemLink id="thaumaturge:arcane_workbench_charger" />，再压一枚处理器。那台充能器在方块形态下喂的是工作台，装进部件之后喂的就是网络里的灵气。
