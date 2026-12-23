# Create: Cogs to Cosmos Ships

A small pilotable spaceship for the Create: Cogs to Cosmos modpack (NeoForge 1.21.1). It is meant to replace
Ad Astra's rockets as the main way to travel between planets; Ad Astra's rockets stay in the pack as they are.

Mod id `ctcships`, package `com.cogstocosmos.ships`. Requires Ad Astra (compiled against it from the Modrinth maven).

## Ship models

| Ship | Forward speed multiplier | Default speed | Cargo slots |
| --- | ---: | ---: | ---: |
| Kingfisher | 115% | 23 m/s | 18 |
| Kestrel | 100% | 20 m/s | 27 |
| Iron Whale | 85% | 17 m/s | 36 |

The multiplier applies to the configured forward speed, reverse and horizontal autopilot cruise.
Older Kingfishers show a withdrawal-only third row if it contains cargo. Empty it and reopen the menu to hide it.
Update both server and clients together because the cargo menu packet has changed.

All three ships share fuel and upgrade rules. Run `python tools/kestrel.py` to regenerate models and check dock clearance.

## Shipyard

The shipyard builds ships. The separate Ship Dock installs upgrades. Existing ships remain usable.
There are no crafting-table recipes for complete ships. Start with a Shipyard Controller (`ctcships:shipyard`),
81 Dock Plating, 38 Gantry Frames (`ctcships:yard_frame`), four Ad Astra steel blocks and two sea lanterns.
Place the controller facing the middle of the near edge. Its arrow points into the yard.

```
Top view, floor below gantry          Elevation across rows 2 and 8
.........  row 9
C===L===C  row 8                      FFFFLFFFF   y+5
|.......|                             F.......F   y+4
|.......|                             F.......F   y+3
|.......|                             F.......F   y+2
|.......|                             C.......C   y+1
|.......|                             #########   floor
C===L===C  row 2
.........  row 1
    ^      controller
```

All 81 floor cells are plating, including the corners. C marks a steel foot with frames above it.
F, = and | are frames. L marks a sea lantern. Leave the central seven lanes clear four blocks high.
Click ? to see the layout. The status line points to the first missing block in world coordinates.

Craft reusable plans with paper above and below the model material and blue dye on its left and right.

| Ship | Blueprint ID | Model material | Hull panels per ship |
| --- | --- | --- | ---: |
| Kestrel | `ctcships:ship_blueprint` | Copper ingot | 4 |
| Kingfisher | `ctcships:kingfisher_blueprint` | Oxidized copper block | 3 |
| Iron Whale | `ctcships:ironwhale_blueprint` | Barrel | 8 |

Every ship is assembled from the mod's own parts (`ModRegistries.SHIP_PARTS`, slot order of the yard): 1 cockpit,
2 wings, 1 landing gear, 2 engines, 1 avionics and the hull panels of the table above. The parts are made at a
crafting table from vanilla items only; `python tools/ship_parts.py` writes their textures, models, recipes and names.

| Part | ID | Recipe (shaped) |
| --- | --- | --- |
| Hull panel (x4) | `ship_hull_panel` | `III / CCC / III`: iron ingot, copper ingot |
| Wing | `ship_wing` | `PP_ / IPP`: hull panel, iron ingot |
| Cockpit | `ship_cockpit` | `GGG / GRG / PPP`: glass, redstone, hull panel |
| Engine | `ship_engine` | `PIP / RFR / P_P`: hull panel, iron ingot, redstone, blast furnace |
| Landing gear | `ship_landing_gear` | `PPP / I_I / I_I`: hull panel, iron ingot |
| Avionics | `ship_avionics` | `GRG / RCR / PPP`: gold ingot, redstone, compass, hull panel |

Insert the blueprint first. Shift-click parts or follow the six slot hints. Press Build for a 400-tick job.
The gantry and the screen show the assembly. The menu may be closed. The controller chunk must tick.
Damage to the structure pauses the job. Repair it to resume or cancel to unlock the input stacks.
Parts are consumed once on completion. Collect the ship item from the output and place it normally.
Breaking the controller drops its inventory. Generate yard assets with `python tools/shipyard_assets.py`.

To run the isolated NeoForge GameTest with the local Ad Astra dependencies in `run/mods`, use
`gradlew.bat --offline -I tools/yard-test.gradle runYardTest`. The test loads the same structure as Ponder
and runs in `build/yard-run`. Check the Minecraft test report for a passed test.

## Status

| Phase | Content | State |
| --- | --- | --- |
| 1 | Ship item and entity, six-axis flight with hover, third-person camera, cargo + fuel tank GUI, 3D model | done |
| 2 | F: climb to the atmosphere edge, Ad Astra planet selection, travel with the ship | done |
| 3 | Dock multiblock, upgrade items and installation, dock search key, recipes | done |
| 4 | Upgrade effects: launch thrusters (tiers 1-4, Ad Astra fuel cost), life support | done |

## Controls

| Key | Action |
| --- | --- |
| Right-click the ship | Board (one seat) |
| Shift + right-click the ship | Open cargo and fuel |
| Shift + attack an empty ship | Pick it up; the item keeps cargo and fuel |
| Mouse | Pitch and yaw about the ship's own axes (loops and inverted flight are possible) |
| Q / E (`key.ctcships.roll_left/right`) | Roll; while piloting they do not drop items or open the player inventory |
| W | Throttle up: speed builds along the nose (about 2.5 s to top speed) |
| S | Brake, then reverse slowly |
| A / D | Strafe along the wings |
| X (`key.ctcships.descend`) | Hold: brake, come level and sink straight down |
| V (`key.ctcships.leave`) | Leave the ship |
| I (`key.ctcships.inventory`) | Open cargo and fuel from the seat |
| J (`key.ctcships.find_dock`) | Dock list: docks close by and on the ship's coordinate cards; choosing one starts the dock autopilot |
| F (`key.ctcships.travel`) | Launch to space; again during the climb: cancel; at the top: reopen the planet selection |

Boarding switches to the third-person view behind the ship. F5 (the vanilla perspective key) switches to first
person: the camera then sits just above the canopy (`ShipEntity.cockpitEye`, an eye point measured on each model,
set by `mixin/client/CameraMixin`) and turns and rolls with the hull, so the nose stays in view and the model is not
in the way; the hand is not drawn. The ship remembers the view you last flew in.

There is no climb/descend key: point the nose up to climb. Space and Shift do nothing in the ship (Shift does not
dismount). With no key held the ship coasts to a stop and hovers. Flying uses no fuel, on any planet: only a launch to space does. An empty ship in
the air (the pilot left) comes level and sinks until it stands on the ground.

Flight feel (all in `ShipEntity`, speeds in the `flight` config section):

- Throttle inertia (`thrustAcceleration`, `coastDeceleration`, `brakeDeceleration`) and drift: the velocity
  follows the nose with a lag (`grip`).
- The ship banks into mouse turns (`banking`) and eases out of that lean after the turn. Roll set with the roll
  keys stays while flying; the wings level gently only after the ship has stood still, untouched, for
  `autoLevelDelay` ticks (`autoLevel`, 0 keeps any roll). Roll has a little spin-up. Roll and levelling run once per rendered frame
  (`steerFrame`), not per tick, so they are smooth.
- Visual only: lean into sideways movement, a slow bob and sway while hovering, cyan exhaust from the two
  nozzles, a wider field of view at speed, and a rushing-air loop for the pilot (vanilla elytra sound for now).
- The flight HUD shows heading, attitude, speed, vertical speed, Y, clearance, fuel and occupied cargo slots.
  AGL measures up to 64 blocks straight down from the centre against collidable blocks. A dash means no hit.
  During dock approach the target frame turns green within 0.5 horizontal blocks. The time estimate uses
  current closing speed. Inside 32 blocks the readout switches to horizontal offset and signed height above the pad.
  Update the client and server together for the new synced cargo count and dock name.

Orientation: a quaternion (ship space: nose +Z, up +Y, left +X) that the pilot's client changes and sends to the
server every tick (`ShipOrientationPayload`); the server shares it through synced entity data.

## Travel between planets

1. F launches (a launch thruster must be installed): the ship pays the launch fuel (Ad Astra's rocket cost: `launchFuelCost` 3000 mB, or
   `launchEfficientFuelCost` 1000 mB for fluids tagged `ad_astra:efficient_fuel`; free in creative) and the
   autopilot climbs straight up. F again cancels the climb; the fuel is not refunded.
2. At Ad Astra's `atmosphereLeave` height (600) the ship stops and Ad Astra's own planet selection opens. Closing
   it leaves the ship hovering there; F opens it again, without paying again, until the ship drops 40 blocks.
3. Picking a planet moves the ship, its cargo and the pilot to the same x/z on that planet at height 600; the
   autopilot descends to 60 blocks above the ground and hands the controls back. Picking a space station or
   orbit arrives hovering, without the descent. Dimensions listed in `travel.arrivalPoints`
   (`"dimension,x,z"`, default: the landing pad of the pack's space station in `cogstocosmos:space`) are
   entered above that point instead of above the launch x/z.

How it hooks into Ad Astra (`compat/AdAstraTravel`, `mixin/adastra/ModUtilsMixin`): Ad Astra's planet selection
only accepts its own `Rocket`. Two injections into `ModUtils` let a ship pilot through: `canTeleportToPlanet`
asks `ShipEntity.canTravelTo`, and `land` calls `ShipEntity.travelTo` instead of spawning a lander. The ship has
tier is its launch thruster's, see the upgrades below. Without the life support upgrade the pilot needs a space
suit like anywhere else on the planet.

## Ship dock and upgrades

The dock is a multiblock: a **Ship Dock Console** (`ctcships:ship_dock`) and a 9x9 clipped pad of **Dock Plating**
(`ctcships:dock_plating`) on the console's level. The pad touches the console with the middle of one edge, on the
side the player faced when placing the console (the block's `facing`). The console's top lights up while the pad
is complete (`formed`, checked once a second by `dock/DockBlockEntity`).

Use 73 plating blocks. Each # is one plate, each P is two stacked plates. C is the console.
Extra blocks outside the pattern are allowed. Expand older pads and reselect the new landing centre.

```
  #####
 P#####P
#########
#########
#########
#########
#########
 P#####P
  #####
    C
```

Right-clicking the console of a complete dock opens the dock GUI (`dock/DockMenu`): the five upgrade slots of
the ship standing on the pad (or hovering up to 3 blocks above it), one per upgrade kind.

Drag an upgrade onto the highlighted socket on the 3D hull, or Shift-click it from your inventory.
Gold sockets are empty, green ones are occupied, and red indicates a locked tank or an incompatible drop.
With an empty cursor, hold Space and move the mouse to inspect the ship from other angles. Release Space
to restore the mounting view. Model-space anchors in `dock/DockLayout` project to the same slots on both sides.

Dock plating has connected textures without any extra mod: `dock/PlatingBlock` keeps one `connected` flag per
side, and the blockstate is a multipart of the plate plus a hazard-striped border piece for every side that
has no plating next to it (inner corners get no corner piece). Putting an upgrade item in its slot installs
it, taking it out removes it. With no ship on the pad the slots accept nothing. The GUI closes when the ship
leaves the pad.

| Slot | Items | Effect |
| --- | --- | --- |
| Thruster | `launch_thruster_tier_1` .. `_4` | Needed to launch at all (F); the planet selection lists, and the server accepts, planets up to that tier (Ad Astra: Moon 1, Mars 2, Venus and Mercury 3, Glacio 4) |
| Life support | `life_support` | People aboard take no oxygen, temperature or acid rain damage from Ad Astra: no space suit needed while seated |
| Navigation | `navigation_system` | Coordinate cards for remote docks |
| Fuel tank | `fuel_tank_tier_1` .. `_4` | +50% of base capacity per tier |
| Fuel efficiency | `fuel_efficiency_tier_1` .. `_4` | −10% launch fuel per tier |

Upgrades are stored in the ship (`Upgrades` in the entity data and in the ship item's `ship_data`), so they stay
when the ship is picked up, and drop when it is destroyed. Clients get them as bits of synced entity data (`ShipEntity.thrusterTier/hasLifeSupport/hasNavigation`); the HUD shows thruster tier, life support and navigation icons, dim when missing.

How the effects hook in: the thruster tier replaces the rocket tier in Ad Astra's `PlanetsMenu` (`mixin/adastra/PlanetsMenuMixin`) and is checked again in `ShipEntity.canTravelTo`; life support cancels Ad Astra's oxygen, temperature and acid rain ticks through `AdAstraEvents` listeners (`AdAstraTravel.registerLifeSupport`). Creative mode skips the launch fuel but not the upgrades.

A fourth slot takes the `navigation_system`: with it the ship GUI shows three slots for coordinate cards next to
the fuel bar.

### Owners, public and private docks

- A ship belongs to the player who first placed it. The owner stays in the ship item (`Owner` in the ship data,
  shown in the tooltip), so picking the ship up and placing it again does not change it. Only the owner, or an
  operator, can board it, open it or pick it up (sneak + attack, or the Pick up button in the ship GUI, which
  also puts down anyone aboard). Summoned ships
  have no owner and are free.
- A dock belongs to the player who placed the console. Docks are private by default: only the owner can open the
  console and find the dock in lists. The owner switches public/private with the button in the dock GUI (or P).
  A console item renamed in an anvil names the dock. Consoles placed by commands have no owner and are open.

### Dock list, coordinate cards and the dock autopilot

Every complete dock is listed per dimension in `dock/DockSavedData` (console position, pad, owner, public,
name; saved with the world), so docks can be listed and flown to without loading their chunks.

- **Coordinate card** (`coordinate_card`): using it lists the docks the player may use within `dock.scanRadius`
  (32 blocks = 2 chunks) and saves the chosen one on the card (`card_target` component).
- **J in a ship** lists the docks within the same radius, plus, with a navigation system, the docks on the cards
  in the ship (any distance, any planet). Click a line or press its number.
- **Close by** (same dimension, up to `dock.directRange` = 128 blocks): the autopilot flies there in three legs:
  straight up to above the highest block under the path (3 blocks to each side), level to above the pad,
  straight down onto it. If a leg makes no progress for two seconds (a roof over the ship or over the pad) the
  autopilot switches off and says so; the pilot takes over. W, S or the descend key switch it off at any time.
- **Farther, or on another planet**: through space, under the launch rules (thruster installed, launch fuel,
  thruster tier for another planet): climb to `atmosphereLeave`, jump to the same height above the dock,
  descend onto the pad. From the top of a normal launch (READY TO JUMP) a card dock can be chosen without
  paying again.

Code: `dock/DockNavigation` (lists and checks, server), `network/DockListPayload` / `DockSelectPayload`,
`client/DockSelectScreen`, `ShipEntity.flyToDock` and `flyToDockTick` (the autopilot runs on the pilot's client,
like all ship movement; the server only sets the mode and the target).

Recipes (`data/ctcships/recipe`, shaped crafting from Ad Astra parts) for the dock blocks and the
upgrades are placeholders meant to be replaced by the pack's own progression. They, the block and item textures,
models, loot tables and the lang entries of this section are written by `tools/make_placeholder_assets.py`.

## Ponder scenes

With Ponder installed (it comes with Create; optional dependency) the ship, the dock blocks, the upgrades and the
coordinate card have Ponder scenes, listed under the Spaceships tag: assembling a ship, flying, building a dock, installing
upgrades, and the dock autopilot. `client/ShipsPonder` holds the storyboards and uses only Ponder's own API, so
the mod still runs without Create. `python tools/make_ponder.py` writes the two schematics
(`assets/ctcships/ponder/*.nbt`) and the `ctcships.ponder.*` lang entries, and checks that the English texts match
the ones in `ShipsPonder`. To look at a scene in the dev client: Create's jar in `run/mods/`, then
`/ponder ctcships:<item>` (an item id, not a scene id).

## Fused structures

A complete shipyard or ship dock fuses into one structure, the way Oritech's machines take their cores in. The
console checks once a second; when every block is in place, the blocks become invisible, solid
`ctcships:structure_part` blocks (`structure/StructurePartBlock`, no item) that remember what they replaced, and
the console draws the whole structure as one model (`client/YardRenderer`, `client/DockRenderer`, boxes from
`client/StructureBoxes`). The console's `formed` block state drives a 50-tick forming animation on the client:
the yard's legs grow, its rails close and the crane rolls in; the dock's guide pylons rise and its running lights
come on around the pad. A fused yard keeps its crane parked and runs guide lights down the hall; a fused dock
circles its edge lights.

Breaking any part drops the block it replaced and turns the rest back into ordinary blocks, as does breaking the
console; putting the block back fuses the structure again. Docks and yards built before this version fuse on their
own when their chunk loads.

## Fuel

The ship hovers and flies everywhere without an upgrade and without burning fuel (the anti-gravity engine of
0.2.0 and 0.3.0 is gone; one installed in an old ship disappears when the ship loads, the other upgrades stay).
Fuel is only spent on a launch to space; creative pilots do not pay it. Capacity and efficiency each take one independent module. To remove the tank, first use up
any fuel above base capacity. Craft the next tier with the previous module in the centre.

| Tier | Capacity at base 6000 mB | Launch at base 3000 mB |
| --- | ---: | ---: |
| None | 6000 | 3000 |
| I | 9000 | 2700 |
| II | 12000 | 2400 |
| III | 15000 | 2100 |
| IV | 18000 | 1800 |


The tank (6000 mB, `fuel.capacity` in `config/ctcships-common.toml`) accepts every fluid in Ad Astra's
`ad_astra:tier_1..4_rocket_fuel` tags. Put a filled container (bucket, tank item) into the left fuel slot;
the empty container comes out in the right slot.

## Config

`config/ctcships-client.toml` under `[flightHud]` controls `scale` (0.65 to 1.5), panel `opacity` (0 to 1),
`compact` and `warningSounds`. Narrow windows use compact mode automatically. The warning chime plays
on critical descent or missing life support in space with a four-second cooldown.

`config/ctcships-common.toml`: fuel capacity, flight speeds, acceleration, the dock ranges (`dock` section).

## Development

- Build: `.\gradlew build` (Java 21: `JAVA_HOME="C:/Program Files/Eclipse Adoptium/jdk-21.0.9.10-hotspot"`).
- Dev client: `.\gradlew runClient` (`-PquickPlay=<world>` to load a world). Put Ad Astra and its dependencies
  (resourcefullib, resourcefulconfig, common-storage-lib) into `run/mods/`, plus `ctcdebug.jar` for the debug
  bridge, which listens on port 25600 here so it does not clash with the Prism instance.
- `tools/send-keys.ps1` posts key presses to the dev client window only (for flight tests). Mouse movement cannot be
  sent that way; to test steering, temporarily feed `ShipEntity.turn` from arrow keys.
- Run `python tools/kestrel.py` from this directory with NumPy and Pillow to regenerate the current ship, ship textures and preview after any placeholder generation. For importing other models, `tools/convert_model.py <bbmodel> <png>`
  turns the Blockbench model (cubes with any rotation, plus mesh elements) into `models/entity/ship.mesh`, copies
  the texture, writes the glow map (bright cyan texels, full-bright at night) and draws the item icon; `client/ShipMesh` loads it (`ShipMesh.SCALE`, about 8 blocks long) and
  `ShipRenderer` draws it. The `.bbmodel` source is not in this repo.
- Test in the pack: `.\gradlew installToPack`, then `packwiz refresh` in `modpack/`.
