## v2.1
- Added the Ender Linker, a block that takes an Ender Card and joins pipe networks on the same frequency, across any distance and dimension(configurable)
- Added Ender Cards. A blank card gets a random frequency when first put in a linker, craft a set card with blank cards to copy it
- Ender Cards can be used by their owner, and with FTB Teams installed, the owner's team
- Added PneumaticCraft compat to transfer pressure once a second, with the Basic, Advanced and Reinforced Pressure Upgrades(5, 10 and 20 bar)
- Pressure is split evenly between targets, only flows from high to low, and never goes past a target's danger pressure
- Added pressure filtering on insert filters, right-click a filter slot with a pressure upgrade, gauge or tube to set a max pressure
- Fixed pipes not extracting from Create's Hose Pulley, and other blocks that only show their fluid when drained
- Fixed Split Evenly giving everything to the first target when the source held less than the upgrade's transfer rate

## v2.0
- GUI overhaul
- Added a new distribution mode: Split Evenly

## v1.2
- Added Mekanism compat to transfer chemicals and heat
- Added Ars Nouveau compat to transfer source
- Changed the look of the upgrade textures
- Added the ability to add a filter for energy
- Added precise filtering for amounts(middle-click on a filter)
- Changed how filtering fluids, and similar contents works. To filter them, You now have to right-click a bucket, or tank. This also works for an Ars source jar, and items that hold energy.

## v1.1
- Added support for Powah to allow Energizing Rods to be placed on pipes
- Added fluid_upgrade_compat and energy_upgrade_compat item tags, so packs can make their own items work as type upgrades
- Pipe networks are now cached, and only rebuild when something in them changes
- Sides that keep failing now sleep longer each time, and wake early when something next to them changes
- Faster transfers, especially with large or full inventories
- Added the /omnipipes command (stats, networks, network <pos>) for admins and moderators to diagnose pipe performance
- Config: retriesBeforePausing and extractRecheckDelay were replaced by maxSleepTicks

## v1.0
- 1.21.1 port
- EMI standalone dragging support
- Dragging from REI works as intended
