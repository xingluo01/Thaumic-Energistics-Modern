---
navigation:
  title: 网络扫描器
  position: 85
  parent: modern-index.md
  icon: thaumicenergistics_modern:network_scanner
item_ids:
- thaumicenergistics_modern:network_scanner
---

# 网络扫描器

<ItemLink id="thaumicenergistics_modern:network_scanner" /> 用一枚魔导透镜把网络里的东西挨个看一遍，看到的知识直接记进放置它的那位玩家身上。

## 透镜

扫描器只有一个槽，只收 <ItemLink id="thaumaturge:thaumometer" />。手持透镜右键放进去，空手潜行右键取回来。挖掉方块时透镜会掉出来，不会丢在基座里。

## 它做什么

每一秒从网络里随机抽 64 种物品，按你手握透镜时的同一套判定逐个解析。已经认得的种类不再解析，直接进已扫描名单，不产生知识；还要等某个未掌握组件的，留在名单外，之后重新抽到再试。

## 绑定

谁放下这个方块，知识就记给谁。想换人，挖了重放。绑定者不在线时扫描器什么都不做，连没连网都一样。

## 供电

需要频道，待机 64 AE/t；透镜转起来时略高一点。
