---
navigation:
  title: Части vis и ауры
  position: 40
  parent: modern-index.md
  icon: thaumicenergistics_modern:vis_emitter
item_ids:
- thaumicenergistics_modern:vis_emitter
- thaumicenergistics_modern:vis_collector
- thaumicenergistics_modern:vis_receiver
---

# Части vis и ауры

<GameScene zoom="6" background="transparent">
  <ImportStructure src="../assets/assemblies/vis_parts.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

Три кабельные части водят vis в обе стороны. Прикрепите часть к кабелю и откройте сетевым инструментом.

## Излучатель

<ItemLink id="thaumicenergistics_modern:vis_emitter" /> следит за местной аурой и берёт vis из сети, когда показатель опускается ниже заданного процента.

## Сборщик

<ItemLink id="thaumicenergistics_modern:vis_collector" /> работает наоборот: всё, что аура держит выше порога, уходит в сеть.

В сети нужна ячейка vis, иначе переносить некуда и часть простаивает.

## Приёмник

<ItemLink id="thaumicenergistics_modern:vis_receiver" /> берёт vis прямо из магического реле. Прикрепите его к контактной стороне, и он сольёт vis в сеть. Ни интерфейса, ни редстоуна: работает, как только сеть получает питание.

Приёмник считает раз в тридцать секунд и берёт не больше двух vis за раз. Каждый аспект оставляет после себя пункт: вытянуть узел до нуля - и он погаснет навсегда.

## Аура считается по чанкам

Часть действует только на свой чанк: две части в одном чанке читают одно значение.

Более быстрые версии - в [Расширенных частях vis](vis-aura-extended.md).
