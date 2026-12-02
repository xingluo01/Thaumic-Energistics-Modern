---
navigation:
  title: Vis and Aura Parts
  position: 70
  parent: thaumicenergistics_ce:automation.md
  icon: thaumicenergistics_modern:vis_emitter
item_ids:
- thaumicenergistics_modern:vis_emitter
- thaumicenergistics_modern:vis_collector
- thaumicenergistics_modern:vis_receiver
- thaumicenergistics_modern:vis_storage_cell_1k
---

# Vis and Aura Parts

Three cable parts bring vis into the network and send it back out: two trade with the aura of the chunk they sit in, one drains a vis relay. All three are ordinary cable parts: attach one to any cable of the network and open it with the network tool.

## Emitter and Collector

The <ItemLink id="thaumicenergistics_modern:vis_emitter" /> watches the local aura and, when the reading drops under the percentage it is set to, pulls vis out of the network storage to top it back up. The <ItemLink id="thaumicenergistics_modern:vis_collector" /> faces the other way: whatever the aura holds above its threshold is drained into the network. Together they hold a chunk at a level, or keep an overgrown node from spilling into stray flux.

Both use the interface of an ME level emitter, without the redstone, crafting or fuzzy switches that have no meaning here. The percentage is the only setting that matters, and the part is inactive while the network has no vis cell to move vis into or out of.

## Receiver

The <ItemLink id="thaumicenergistics_modern:vis_receiver" /> takes vis straight out of a vis relay. Attach it to the face of a relay and it drains whatever centivis the relay can give - one hundred centivis to one vis - into the network. There is no interface and no redstone; it starts working as soon as the network is powered.

## Notes

Aura levels are per chunk, so a part only ever acts on the chunk it is attached in - two parts on the same chunk share the same reading. Nothing here generates vis from nothing: the emitter and the collector move what already exists, and the receiver only carries a relay's vis into the network. If a part seems idle, check the network first for a vis cell and a drive with room.
