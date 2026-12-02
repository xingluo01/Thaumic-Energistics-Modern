---
navigation:
  title: Extended Arcane Assembler
  position: 40
  parent: thaumicenergistics_ce:automation.md
  icon: thaumicenergistics_modern:extended_arcane_assembler
item_ids:
- thaumicenergistics_modern:extended_arcane_assembler
- thaumicenergistics_ce:arcane_pattern
---

# Extended Arcane Assembler

The <ItemLink id="thaumicenergistics_modern:extended_arcane_assembler" /> is an assembler that only runs arcane recipes. The pattern has to be an arcane crafting pattern written at an encoding terminal; an ordinary crafting pattern is refused outright.

## One Line per Page

Eight sets of crafting cells sit inside a single block, and the arrows in the top-left corner turn the page. Every page has its own nine cells, pattern slot and result slot, and turning the page only changes the set you can see; pages out of sight keep working, so one machine runs eight jobs at once. The four garments and the wand are shared by all eight pages.

## The Six Primal Cells

Three cells flank each side of the grid: wind, fire and water down the left column, earth, order and entropy down the right. They only show how much of each primal this job will spend and refuse anything placed by hand — the real bill is kept inside the wand. A primal crystal counts as two vis, and the base vis is split evenly across the six aspects.

## Garments and Wand

The four cells above take helmet, chestplate, leggings and boots by body part; the item does not have to carry a vis discount. Discounts add up piece by piece, the same way worn armour is counted, and gear without a discount simply counts as 0%. The wand slot does three jobs at once: it buffers the primal aspects and vis owed for this job, it supplies the multiplier from the cap and the focus, and it applies its own discount. The multiplier never drops below one tenth. The upgrade column on the right has six card slots shared by acceleration cards and the Vis Connection Card: up to five of the former, one of the latter.

## Payment and Failure

The Vis Connection Card is a key, not a switch. Sneak-use it on a vis interface first, and the interface must be set to output and actually connected to the network; the card then remembers that spot, and only then does it let a page draw vis from it, spending exactly what the page is short of. This is the same card and the same rule as in the arcane crafting terminal, and a card that was never bound to an interface draws nothing in either place, leaving only what the wand already holds. Without a vis interface, a vis storage cell in the network can fill in. Unlike the old behaviour of reserving the whole bill up front, vis is now drawn at one moment only: when the result is about to appear, the shortfall is topped up and the whole bill is settled in one go. If the wand cannot hold the whole bill, or enough vis cannot be drawn, that page simply waits where it is; it never starts work it cannot pay for. If a job is abandoned halfway, the material in the cells and the buffer returns to the network first, and whatever does not fit is dropped at the machine's feet.

## Feeding and Speed

Put a pattern into a page's pattern slot and that page pulls the ingredients out of the network by itself. If the whole set cannot be gathered at once, nothing at all is placed and it tries again shortly; results and container remainders return to the network instead of clogging the cells. With a pattern provider attached it also takes jobs the way a molecular assembler does, arcane patterns only, queued across the eight pages. A page without a pattern has its crafting and primal cells faded to a pale backdrop, the same disabled-slot look a molecular assembler uses. With no acceleration cards it makes one item every ten ticks, the same as a molecular assembler; five cards bring it to one item per tick, at five times the energy.
