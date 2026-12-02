---
navigation:
  title: Extended Vis Parts
  position: 45
  parent: thaumicenergistics_ce:modern-index.md
  icon: thaumicenergistics_modern:extended_vis_emitter
item_ids:
- thaumicenergistics_modern:extended_vis_emitter
- thaumicenergistics_modern:extended_vis_collector
- thaumaturge:arcane_workbench_charger
---

# Extended Vis Parts

The <ItemLink id="thaumicenergistics_modern:extended_vis_emitter" /> and the <ItemLink id="thaumicenergistics_modern:extended_vis_collector" /> work on the same threshold as the ordinary parts, with two changes.

## What Changes

- They compare the aura every five ticks instead of twenty, so four times the work per second.
- They cover the nine chunks centred on the part: its own plus the eight neighbours.

Each of those nine chunks is balanced against its own base, so a part on the edge of a forest and a desert levels both sides rather than averaging them. Unloaded chunks are skipped instead of loaded on demand, so the part never drags terrain into memory.

## Cost

Both recipes add an <ItemLink id="thaumaturge:arcane_workbench_charger" /> beside the ordinary part plus one more processor. The charger is the same idea in block form: it feeds a workbench, and inside a part it feeds the network's aura instead.
