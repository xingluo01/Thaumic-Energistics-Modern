---
navigation:
  title: Vis and Aura Parts
  position: 40
  parent: thaumicenergistics_ce:modern-index.md
  icon: thaumicenergistics_modern:vis_emitter
item_ids:
- thaumicenergistics_modern:vis_emitter
- thaumicenergistics_modern:vis_collector
- thaumicenergistics_modern:vis_receiver
---

# Vis and Aura Parts

Three cable parts carry vis both ways. Attach one to a cable and open it with the network tool.

## Emitter and Collector

The <ItemLink id="thaumicenergistics_modern:vis_emitter" /> watches the local aura and pulls vis out of your storage when the reading drops under its percentage. The <ItemLink id="thaumicenergistics_modern:vis_collector" /> faces the other way: whatever the aura holds above its threshold goes into the network.

Together they hold a chunk at a level, or keep an overgrown node from spilling into stray flux. Both use the ME level emitter interface without the redstone, crafting or fuzzy switches, which mean nothing here. The percentage is the only setting that matters. With no vis cell in the network there is nowhere to move vis, so the part sits idle.

## Receiver

The <ItemLink id="thaumicenergistics_modern:vis_receiver" /> takes vis straight out of a vis relay. Attach it to the contact face and it drains whatever centivis the relay can give, one hundred to a vis. No interface and no redstone; it starts as soon as the network is powered.

## Notes

Aura is counted per chunk, so a part acts on the chunk it is attached in and two parts there read the same number. Nothing here makes vis out of nothing - the emitter and the collector move what exists, and the receiver only carries a relay's vis into the network. If a part looks idle, check the network for a vis cell and a drive with room.

The faster versions are in [Extended Vis Parts](vis-aura-extended.md).
