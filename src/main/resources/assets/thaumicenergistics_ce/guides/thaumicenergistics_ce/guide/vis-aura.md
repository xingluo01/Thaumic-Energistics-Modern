---
navigation:
  title: Vis and Aura Parts
  position: 40
  parent: modern-index.md
  icon: thaumicenergistics_modern:vis_emitter
item_ids:
- thaumicenergistics_modern:vis_emitter
- thaumicenergistics_modern:vis_collector
- thaumicenergistics_modern:vis_receiver
---

# Vis and Aura Parts

<GameScene zoom="6" background="transparent">
  <ImportStructure src="../assets/assemblies/vis_parts.snbt" />
  <IsometricCamera yaw="195" pitch="30" />
</GameScene>

Three cable parts move vis. Attach one to a cable and open it with the network tool.

## Emitter

<ItemLink id="thaumicenergistics_modern:vis_emitter" /> fills the chunk from the network when its aura falls below the percentage you set, and stops once the aura reaches it.

## Collector

<ItemLink id="thaumicenergistics_modern:vis_collector" /> pulls the aura above that percentage into the network.

Both need a vis cell in the network. Without one there is nowhere to put the vis and the part idles.

## Receiver

<ItemLink id="thaumicenergistics_modern:vis_receiver" /> attaches to the contact face of a vis relay and drains it into the network. No interface, no redstone: it runs while the network is powered.

The receiver settles every thirty seconds and takes at most two vis worth of node vis per settlement. Each aspect keeps a point behind: drain a node empty and it goes dark for good.

## Aura Is per Chunk

A part reads and acts on the chunk it is attached to. Two parts in the same chunk see the same number.

The faster versions are in [Extended Vis Parts](vis-aura-extended.md).
