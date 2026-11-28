---
navigation:
  title: Arcane Encoding
  position: 45
  parent: thaumicenergistics_ce:index.md
  icon: thaumicenergistics_modern:wireless_arcane_encoding_terminal
item_ids:
- thaumicenergistics_modern:arcane_encoding_terminal
- thaumicenergistics_modern:wireless_arcane_encoding_terminal
- thaumicenergistics_ce:knowledge_core
---

# Arcane Encoding

The <ItemLink id="thaumicenergistics_modern:arcane_encoding_terminal" /> is a variant of the pattern encoding terminal: same interface, except the nine slots take an arcane workbench arrangement and the result is an arcane recipe rather than a crafting table recipe. The grid only records the arrangement; it does not craft.

## The UI

- Nine-slot grid, the big arrow and the mode button at the top left sit where they do on the pattern encoding terminal.
- The slot on the right changes with the mode: a core slot in knowledge core mode, "blank pattern in, arcane crafting pattern out" in standard mode.

## Encoding

1. Arrange the materials; the preview beside the arrow shows the result and the Vis it will record.
2. If the recipe takes a tag or a filled container, turn on the substitution buttons.
3. Press the encode button. Recipes you have not researched are refused.

Put an encoded pattern back into the slot to edit it. Pressing encode with an empty grid deletes: in knowledge core mode the selected entry goes, in standard mode the arcane crafting pattern turns back into a blank pattern.

## The Two Modes

- **Knowledge Core Encoding**: patterns go into the knowledge core, whose 3 x 7 panel expands on the right.
- **Standard Encoding**: patterns go onto arcane crafting patterns, the same flow as the pattern encoding terminal, with blanks topped back up to four from the network.

The wireless version is the same terminal in a handheld shell; on a cable it draws from that network, while the wireless one needs an access point or a quantum bridge card. Pressing `+` on an arcane recipe in JEI fills the grid.
