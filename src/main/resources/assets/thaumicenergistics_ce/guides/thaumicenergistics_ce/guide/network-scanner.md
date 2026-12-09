---
navigation:
  title: Network Scanner
  position: 85
  parent: modern-index.md
  icon: thaumicenergistics_modern:network_scanner
item_ids:
- thaumicenergistics_modern:network_scanner
---

# Network Scanner

The <ItemLink id="thaumicenergistics_modern:network_scanner" /> reads the items sitting in the ME network with a Thaumometer and writes what it learns straight into the knowledge of the player who placed it.

## The Lens

The scanner has one slot and accepts only a <ItemLink id="thaumaturge:thaumometer" />. Right-click the block with the lens in hand to put it in; sneak and right-click with an empty hand to take it back. Breaking the block drops the lens, so it is never lost inside the base.

## What It Does

Every second it draws 64 kinds of items out of the network at random and scans them exactly the way a Thaumometer in your hand would. A kind you already understand is not scanned again: it goes onto the scanned list and nothing is produced. Anything still waiting on a component you have not learned stays off the list and is retried later.

## Binding

The player who places the block is the one who learns. Break it and place it again to hand it to somebody else. While that player is offline the scanner idles, channel or not.

## Power

It needs a channel and draws 64 AE per tick while idle, a little more while the lens is spinning.
