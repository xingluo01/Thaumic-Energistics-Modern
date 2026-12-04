---
navigation:
  title: Ancient Alchemical Furnace Interface
  position: 20
  parent: modern-index.md
  icon: thaumicenergistics_modern:alchemical_furnace_interface
item_ids:
- thaumicenergistics_modern:alchemical_furnace_interface
- thaumaturge:advanced_alchemical_furnace
- ae2:pattern_provider
- ae2:import_bus
---

# Ancient Alchemical Furnace Interface

The <ItemLink id="thaumicenergistics_modern:alchemical_furnace_interface" /> takes over the loading side of an <ItemLink id="thaumaturge:advanced_alchemical_furnace" />. A pattern provider pushes raw materials into the interface and each stack goes straight into the furnace chamber. Nothing is dropped on the ground, so nothing lands outside the narrow intake.

The interface has no screen and no buffer. It only takes items in. The essentia produced by the furnace still leaves through the four horizontal nozzles, and an import bus with an essentia access card returns it to the network.

## Requirements

- The furnace must be fully assembled: a three-by-three, two-layer structure with the controller at the centre of the lower layer. See the Thaumaturge entry for the exact blocks.
- The furnace needs its primal reserves. It draws ignis, aqua and perditio from nearby aura sources or relays within eight blocks every five ticks. Without a supply it will not smelt.
- The research entry Mouth to Mouth must be unlocked.

## Placement

1. Build and light the ancient alchemical furnace. Confirm it is assembled — the controller shows its lit state while processing.
2. Put the interface in the empty block directly above the controller. That is the centre of the upper layer. The other eight columns of the three-by-three footprint are structure blocks and must stay as they are.
3. Attach a pattern provider to the interface. The only exposed face of that centre column is the top one, so mount the provider there and point it down into the interface.
4. Put an import bus on a cable next to one of the four nozzles, facing the nozzle. Fit it with an essentia access card. Only the face a nozzle points outward accepts essentia, so the bus must sit on that side.

## Usage example

This is a one-item job: turn raw materials into essentia, then put that essentia back into the same ME network.

1. Encode a processing pattern whose inputs are the raw materials you want smelted and whose output is the essentia they produce. Distillation patterns are described in [Distillation Patterns](distillation-patterns.md).
2. Put the pattern in the provider on top of the interface. Request one batch from the terminal.
3. The provider pushes the materials down into the interface. Each item is checked against the furnace's single-slot limit before it is accepted; a batch larger than that limit is returned rather than lost.
4. The furnace consumes its primal reserves and adds the item's aspects to its tank. Watch the controller's lit state to see the cycle.
5. The import bus on the nozzle draws the essentia into the network. Check the essentia terminal to confirm the aspect arrived.

## When it stalls

- **Nothing is consumed**: the furnace may not be assembled, its input slot may still be occupied, or the material may have no aspects in the aspect index. Check the controller first.
- **Items stay in the provider**: the material exceeded the furnace's per-item point limit, or the input slot was busy when the provider pushed it. The interface refuses rather than storing a stack it cannot hand over.
- **No essentia reaches the network**: check the bus's access card and that it faces the outward side of a nozzle. A bus on the controller side or on a corner sees nothing.
- **The furnace never starts**: check the aura or relay supply for ignis, aqua and perditio. The interface does not supply primal energy.
