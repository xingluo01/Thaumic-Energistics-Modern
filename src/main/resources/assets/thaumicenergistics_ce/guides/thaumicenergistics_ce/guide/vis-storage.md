---
navigation:
  title: Vis Storage
  position: 30
  parent: thaumicenergistics_ce:modern-index.md
  icon: thaumicenergistics_modern:vis_storage_cell_1k
item_ids:
- thaumicenergistics_modern:vis_storage_cell_1k
- thaumicenergistics_modern:vis_storage_component_1k
---

# Vis Storage

A vis interface can pull aura into the network, but without a cell there is nowhere to keep it. A <ItemLink id="thaumicenergistics_modern:vis_storage_cell_1k" /> holds vis the way an item cell holds items: one type, one reading, seen by the network as ordinary stock.

## What a Cell Holds

Each byte is worth 25 centivis and one vis is 100 centivis, so a 1k cell holds about 256 vis. There is only one vis key, so a single type is enough and the type limit never comes up. Ten tiers run from 1k to 256M; the large ones exist so eight assembler pages and a terminal can share one buffer instead of a row of interfaces.

## Components and Cells

A <ItemLink id="thaumicenergistics_modern:vis_storage_component_1k" /> is the inner lattice; around it sits the usual ME cell housing of quartz glass, redstone and thaumium. The component is the research gate - it and the cell that uses it unlock on the same entry, and each tier names its own processor. Higher tiers also nest the previous tier's component at their centre.

## Using It

Once the cell is in a drive, vis shows up in your terminal beside items and is drawn by anything that asks the network for vis: a vis connection card, an emitter, or an extended arcane assembler settling a bill. There is no separate interface and no partition screen. The cell holds a single type by design, so you would have nothing to partition.

The full table sits in [Storage Tiers](vis-storage-tiers.md).
