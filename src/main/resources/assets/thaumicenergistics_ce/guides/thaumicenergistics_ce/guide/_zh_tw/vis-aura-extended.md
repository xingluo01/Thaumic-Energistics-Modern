---
navigation:
  title: 拓展靈氣部件
  position: 45
  parent: thaumicenergistics_ce:modern-index.md
  icon: thaumicenergistics_modern:extended_vis_emitter
item_ids:
- thaumicenergistics_modern:extended_vis_emitter
- thaumicenergistics_modern:extended_vis_collector
- thaumaturge:arcane_workbench_charger
---

# 拓展靈氣部件

<ItemLink id="thaumicenergistics_modern:extended_vis_emitter" /> 與 <ItemLink id="thaumicenergistics_modern:extended_vis_collector" /> 用的是與普通版同一套閾值，只改了兩處。

## 改了什麼

- 比對從二十刻提到五刻，一秒裡幹四倍的活。
- 作用範圍從腳下那一塊擴到以自身為中心的九個區塊。

九個區塊各自比對自己的基準靈氣量，所以架在林地和沙漠交界處時，兩邊分開補齊，不取平均。未載入的區塊直接跳過，不會為了搬運把它強行載入。

## 代價

兩者的配方都在普通版旁邊加一枚 <ItemLink id="thaumaturge:arcane_workbench_charger" />，再壓一枚處理器。那臺充能器在方塊形態下餵的是工作臺，裝進部件之後餵的就是網路裡的靈氣。
