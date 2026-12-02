---
navigation:
  title: 源质与奥术自动化
  position: 50
  parent: thaumicenergistics_ce:index.md
  icon: thaumicenergistics_ce:alchemy_provider
item_ids:
- thaumicenergistics_ce:alchemy_provider
- thaumicenergistics_ce:arcane_assembler
- thaumicenergistics_ce:knowledge_core
- thaumicenergistics_modern:arcane_encoding_terminal
---

# 源质与奥术自动化

先决定要让网络接手哪一个步骤。

- [用 ME 总线输送源质](thaumicenergistics_ce:essentia-buses.md)介绍如何存入、取出或开放容器库存。
- [自动化注魔](thaumicenergistics_ce:infusion-automation.md)从给祭坛接上 ME 供料开始，再接入注魔完成信号。
- [蒸馏样板](thaumicenergistics_ce:distillation-patterns.md)介绍怎样把蒸馏产出写入处理样板。

## 炼金

<ItemLink id="thaumicenergistics_ce:alchemy_provider" /> 按相邻炼金设备的请求供给源质。它能随配方调整供料，无需像输出总线那样逐项设定。设备卡在某项请求时，先去源质终端核对该要素的库存。

## 注魔观测

<ItemLink id="thaumicenergistics_ce:occult_monitor" /> 只负责读数。手持物品潜行右击可开启自动注魔：观测器会记住你，等台座与源质齐备、且你在研究里解锁了该配方，它便替你启动符文矩阵；缺的源质若网络里有样板，会先下单补齐再启动。

## 奥术装配

在 <ItemLink id="thaumicenergistics_modern:arcane_encoding_terminal" /> 上编码配方：像在奥术工作台上一样摆放材料，确认产物预览无误后按下编码按钮，样板就写进知识核心。把核心带到 <ItemLink id="thaumicenergistics_ce:arcane_assembler" />，安排好物品和 Vis 的供给，再提交合成任务。

一次只跑一单不够用时，<ItemLink id="thaumicenergistics_modern:extended_arcane_assembler" /> 能在同一个方块里并排跑八单，见[拓展奥术装配室](thaumicenergistics_ce:extended-arcane-assembler.md)。


## 灵气

- [灵气存储](thaumicenergistics_ce:vis-storage.md)：把环境灵气收进网络，当成一份可支取的库存。
- [灵气与光环部件](thaumicenergistics_ce:vis-aura.md)：在区块与网络之间搬运灵气，并把元始折回灵气。
