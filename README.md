# Create Easy Belts

A **Minecraft 1.21.1 (NeoForge)** addon for **Create 6.0** that brings Satisfactory-style two-click building to Create factories—auto-placing shafts, belts, funnels, chutes, and fluid pipes with a live particle preview and Create-native cost HUD.

## Features

### Two-Click Mechanical Belts
- **Auto-Shafts & Belts**: Hold Create's **Mechanical Belt** (`create:belt_connector`), right-click the start position, and right-click the end position. Properly oriented **Shafts** are placed automatically and connected with **Mechanical Belts**.
- **Infinite-Length Belt Chaining**: Paths longer than Create's `maxBeltLength` config (default 20 blocks) are automatically split into chained segments end-to-end.
- **90° Turns**: Click diagonally offset points on the same Y level to place an L-shaped two-belt turn where the second belt occupies the corner so items flow smoothly from start to finish.
- **Sloped & Slope-to-Straight Paths**: Supports 45° slopes (up or down), slope-then-straight transitions, and 3D sloped turns.
- **Auto-Funnels**: Right-clicking a horizontal face of a chest, barrel, depot, basin, or machine automatically places an **Andesite or Brass Funnel** (extracting at the start, inserting at the end) if available in your inventory.
- **Funnel-Below Targeting**: Right-clicking an existing Funnel with a Mechanical Belt targets the block directly below the funnel.
- **Vanilla Compatible**: Clicking an existing Shaft with no active selection uses Create's standard belt linking, and existing matching shafts at endpoints are reused.

### Two-Click Chute Stacks
- Hold **Chutes** (`create:chute`), **Sneak + Right-Click** the start block, then **Right-Click** vertically above or below to place a full vertical chute column in one action.

### Two-Click Fluid Pipes
- Hold **Fluid Pipes** (`create:fluid_pipe`), **Sneak + Right-Click** the start block, then **Right-Click** the destination to route straight, L-turn, or 3D pipe runs.
- Automatically inserts oriented **Mechanical Pumps** every 16 straight blocks when pumps are available in your inventory.

### Preview, Cost HUD & Controls
- **Continuous Particle Preview**: Shows a continuous vanilla dust particle line (cyan start, gold endpoints/pumps, green valid path, red invalid/obstructed).
- **Create-Style Cost HUD**: Displays required item counts above the hotbar using Create's `HOTSLOT` frames and `Can Connect ✔` / error status.
- **Survival Mode Safe**: Validates obstructions and inventory before placing (no partial placements), consuming exact item counts.
- **Quick Cancel**: **Sneak + Right-Click** in the air or switch away from the active item to clear your selection.

## Building & Testing

Requires **JDK 21** (Gradle 8.10.2).

```bash
# Run unit tests and build the mod jar
JAVA_HOME=$(/usr/libexec/java_home -v 21) ./gradlew test build

# Launch Minecraft client with Create for in-game testing
JAVA_HOME=$(/usr/libexec/java_home -v 21) ./gradlew runClient
```

The compiled mod jar is output to `build/libs/createeasybelts-0.1.0.jar`.

## License

MIT — see [LICENSE](LICENSE).
