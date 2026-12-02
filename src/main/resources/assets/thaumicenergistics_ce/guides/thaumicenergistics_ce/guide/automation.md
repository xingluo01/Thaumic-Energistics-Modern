---
navigation:
  title: Essentia and Arcane Automation
  position: 50
  parent: thaumicenergistics_ce:index.md
  icon: thaumicenergistics_ce:alchemy_provider
item_ids:
- thaumicenergistics_ce:alchemy_provider
- thaumicenergistics_ce:arcane_assembler
- thaumicenergistics_ce:knowledge_core
- thaumicenergistics_modern:arcane_encoding_terminal
---

# Essentia and Arcane Automation

Start with the part of the process you want the network to take over.

- [Moving Essentia with ME Buses](thaumicenergistics_ce:essentia-buses.md) explains how to import, export, or expose a container's stock.
- [Infusion Automation](thaumicenergistics_ce:infusion-automation.md) builds an ME-fed altar and adds a completion signal.
- [Distillation Patterns](thaumicenergistics_ce:distillation-patterns.md) records the outputs of a distillation setup for ME processing.

## Alchemy

An <ItemLink id="thaumicenergistics_ce:alchemy_provider" /> supplies the essentia requested by adjacent compatible alchemical equipment. Unlike an export bus, it follows the equipment's requests as recipes change. If a request stalls, check the matching aspect in the network first.

## Infusion Watching

An <ItemLink id="thaumicenergistics_ce:occult_monitor" /> only reads. Sneak and right-click it with an item in hand to turn on auto infusion: the monitor remembers you, and once the pedestals and essentia are in place and your research has unlocked the recipe, it starts the rune matrix for you. Missing essentia is ordered first if the network has a pattern for it.

## Arcane Assembly

Encode the recipe at an <ItemLink id="thaumicenergistics_modern:arcane_encoding_terminal" />. Lay out the ingredients as you would at the arcane workbench, check the preview, then press encode to write the pattern into the Knowledge Core. Bring the core to an <ItemLink id="thaumicenergistics_ce:arcane_assembler" /> and arrange the item and Vis supply before submitting a job.

When one job at a time is not enough, an <ItemLink id="thaumicenergistics_modern:extended_arcane_assembler" /> runs eight of them side by side out of a single block; see [Extended Arcane Assembler](thaumicenergistics_ce:extended-arcane-assembler.md).


## Vis

- [Vis Storage](thaumicenergistics_ce:vis-storage.md) keeps aura in the network as a stock the rest of the system can draw on.
- [Vis and Aura Parts](thaumicenergistics_ce:vis-aura.md) moves vis between a chunk and the network, and converts primals back into vis.
