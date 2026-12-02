---
navigation:
  title: Vis Storage
  position: 60
  parent: thaumicenergistics_ce:automation.md
  icon: thaumicenergistics_modern:vis_storage_cell_1k
item_ids:
- thaumicenergistics_modern:vis_storage_cell_1k
- thaumicenergistics_modern:vis_storage_component_1k
- thaumicenergistics_modern:vis_storage_cell_256m
- thaumicenergistics_modern:vis_storage_component_256m
---

# Vis Storage

A vis interface can pour aura into the network, but without a cell there is nowhere to keep it. A <ItemLink id="thaumicenergistics_modern:vis_storage_cell_1k" /> holds vis the way an item cell holds items: one type, one reading, and the network sees it as ordinary stock.

## What a Cell Holds

Each byte of a vis cell is worth 25 centivis, and one vis is 100 centivis, so a 1k cell holds about 256 vis. Only one vis key exists, so a single type is enough and no type limit is ever hit. Ten tiers run from 1k to 256M; the larger ones exist so that eight assembler pages and a terminal can share one buffer instead of a row of interfaces.

## Components and Cells

A <ItemLink id="thaumicenergistics_modern:vis_storage_component_1k" /> is the inner lattice; the housing around it is the usual ME cell shape of quartz glass, redstone and thaumium. The component is the research gate: the component and the cell that uses it are unlocked by the same entry, and each tier names its own processor, from logic at 1k to engineering at 1M and above.

## Using It

Once the cell sits in a drive, vis shows up in the terminal alongside items and is drawn by anything that asks the network for vis - a vis interface card, an emitter, or an extended arcane assembler settling a bill. There is no separate interface and no partition screen: the cell is single-type by design, so partitioning would have nothing to partition.

## Tiers

| Component | Capacity | Processor |
|---|---|---|
| 1k | about 256 vis | Logic |
| 4k | about 1 024 vis | Logic |
| 16k | about 4 096 vis | Calculation |
| 64k | about 16 384 vis | Calculation |
| 256k | about 65 536 vis | Calculation |
| 1M | about 262 144 vis | Engineering |
| 4M | about 1 048 576 vis | Engineering |
| 16M | about 4 194 304 vis | Engineering |
| 64M | about 16 777 216 vis | Engineering |
| 256M | about 67 108 864 vis | Engineering |
