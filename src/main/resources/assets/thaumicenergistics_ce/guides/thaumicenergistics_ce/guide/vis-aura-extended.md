---
navigation:
  title: Extended Vis Parts
  position: 45
  parent: modern-index.md
  icon: thaumicenergistics_modern:extended_vis_emitter
item_ids:
- thaumicenergistics_modern:extended_vis_emitter
- thaumicenergistics_modern:extended_vis_collector
---

# Extended Vis Parts

<ItemLink id="thaumicenergistics_modern:extended_vis_emitter" /> and <ItemLink id="thaumicenergistics_modern:extended_vis_collector" /> take the same percentage setting as the ordinary parts. Two things differ.

## Differences

- They read the aura every five ticks instead of twenty.
- They cover the nine chunks around the part: its own plus the eight neighbours. Each chunk is balanced against its own level, so a part on a forest-desert border levels both sides instead of averaging them.

Unloaded chunks are skipped, never loaded on demand.
