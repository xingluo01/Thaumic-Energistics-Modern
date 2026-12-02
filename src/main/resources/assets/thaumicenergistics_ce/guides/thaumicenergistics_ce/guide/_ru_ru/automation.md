---
navigation:
  title: Автоматизация эссенции и магического создания
  position: 50
  parent: thaumicenergistics_ce:index.md
  icon: thaumicenergistics_ce:alchemy_provider
item_ids:
- thaumicenergistics_ce:alchemy_provider
- thaumicenergistics_ce:arcane_assembler
- thaumicenergistics_ce:knowledge_core
- thaumicenergistics_modern:arcane_encoding_terminal
---

# Автоматизация эссенции и магического создания

Сначала решите, какую часть процесса должна взять на себя МЭ-сеть.

- [Перенос эссенции через МЭ-шины](thaumicenergistics_ce:essentia-buses.md)
- [Автоматизация наполнения](thaumicenergistics_ce:infusion-automation.md)
- [Шаблоны дистилляции](thaumicenergistics_ce:distillation-patterns.md)

## Алхимия

<ItemLink id="thaumicenergistics_ce:alchemy_provider" /> подаёт эссенцию по запросу соседнего совместимого устройства. При смене рецепта не нужно перенастраивать фильтр экспорта. Если подача остановилась, проверьте запас запрошенного аспекта в терминале.

## Наблюдение за наполнением

<ItemLink id="thaumicenergistics_ce:occult_monitor" /> только читает показания. Присядьте и щёлкните по нему с предметом в руке, чтобы включить автоматическое наполнение: монитор запомнит вас и сам запустит матрицу, когда подставки и эссенция готовы, а рецепт открыт в ваших исследованиях. Недостающую эссенцию он сначала закажет, если для неё есть шаблон.

## Магическая сборка

Закодируйте рецепт на <ItemLink id="thaumicenergistics_modern:arcane_encoding_terminal" />: разложите ингредиенты как на магическом верстаке, проверьте предпросмотр и нажмите кнопку кодирования — шаблон запишется в ядро знаний. Перенесите ядро в <ItemLink id="thaumicenergistics_ce:arcane_assembler" />, наладьте подачу предметов и vis, затем запустите задание.

Когда одного задания за раз мало, <ItemLink id="thaumicenergistics_modern:extended_arcane_assembler" /> ведёт восемь заданий параллельно в одном блоке — см. [Расширенный арканный сборщик](thaumicenergistics_ce:extended-arcane-assembler.md).


## Vis

- [Хранение vis](thaumicenergistics_ce:vis-storage.md) складывает ауру в сеть как запас, из которого берёт остальная система.
- [Части vis и ауры](thaumicenergistics_ce:vis-aura.md) переносят vis между чанком и сетью и превращают первостихии обратно в vis.
