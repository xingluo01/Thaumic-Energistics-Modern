---
navigation:
  title: Расширенные части vis
  position: 45
  parent: thaumicenergistics_ce:modern-index.md
  icon: thaumicenergistics_modern:extended_vis_emitter
item_ids:
- thaumicenergistics_modern:extended_vis_emitter
- thaumicenergistics_modern:extended_vis_collector
- thaumaturge:arcane_workbench_charger
---

# Расширенные части vis

<ItemLink id="thaumicenergistics_modern:extended_vis_emitter" /> и <ItemLink id="thaumicenergistics_modern:extended_vis_collector" /> работают по тому же порогу, что обычные части, но с двумя отличиями.

## Что изменилось

- Аура сравнивается каждые пять тиков вместо двадцати, то есть вчетверо чаще.
- Зона действия - девять чанков вокруг части: свой и восемь соседних.

Каждый из девяти чанков выравнивается по своей базе, поэтому часть на границе леса и пустыни подтягивает обе стороны по отдельности, а не усредняет их. Незагруженные чанки пропускаются, а не подгружаются принудительно.

## Цена

В обоих рецептах рядом с обычной частью стоит <ItemLink id="thaumaturge:arcane_workbench_charger" /> и ещё один процессор. В виде блока этот зарядник питает верстак, а внутри части - ауру сети.
