---
navigation:
  title: Vis Storage
  position: 30
  parent: modern-index.md
  icon: thaumicenergistics_modern:vis_storage_cell_1k
item_ids:
- thaumicenergistics_modern:vis_storage_cell_1k
- thaumicenergistics_modern:vis_storage_component_1k
- thaumicenergistics_modern:vis_storage_housing
---

# Vis Storage

A vis interface can pull aura into the network, but without a cell there is nowhere to keep it. A <ItemLink id="thaumicenergistics_modern:vis_storage_cell_1k" /> holds vis the way an item cell holds items: one type, one reading, seen by the network as ordinary stock.

## What a Cell Holds

Each byte holds one vis: the cell counts in centivis at 25 per vis, and one byte is worth 25 centivis. So a 1k cell holds 1 016 vis, and every tier runs to its byte count. There is only one vis key, so a single type is enough and the type limit never comes up. Ten tiers run from 1k to 256M; the large ones exist so eight assembler pages and a terminal can share a single cell instead of a row of interfaces.

## In the Network

Put the cell in a drive or a chest and vis appears in your terminal beside items. Anything that asks the network for vis draws from it: a vis connection card, an emitter, an extended arcane assembler paying its cost.

## Same Hands as an ME Cell

The cell is an ME storage cell, so it takes the same handling.

- Shift-right-click with an empty cell in hand to take the housing and the component back out.
- Craft it together with a higher-tier component to upgrade it. What is inside stays, and the lower component comes back.
- Three upgrade slots, same cards as a fluid cell: inverter, equal distribution and void. Only the void card changes anything here - it drops the surplus once the cell is full. The fuzzy card is not accepted, because vis has no damage or NBT to compare.
- Partitioning does nothing here. There is one vis key, so a whitelist has only one entry to allow and it is allowed by default.

## Components and Cells

A <ItemLink id="thaumicenergistics_modern:vis_storage_component_1k" /> is the inner lattice. Around it sits a <ItemLink id="thaumicenergistics_modern:vis_storage_housing" />, built from quartz glass, redstone, thaumium and brass. The housing is a part of its own: a finished housing plus a component makes the cell with exactly the same eight parts as the cell recipe spreads on the grid, so neither route is cheaper. The component is the research gate, and the cell built from it unlocks on the same entry. Every tier from 4k up centres on the previous tier's component and asks for a calculation processor.

The full table sits in [Storage Tiers](vis-storage-tiers.md).
