# Create: Easy Building

A **Minecraft 1.21.1 (NeoForge)** addon for **Create 6.0** that brings Satisfactory-style rapid building to Survival: 2D `10×10` wall/floor Zooping with weighted hotbar palettes, one-click Toolbox-to-Hotbar radial loading, and two-click belts, auto-funnels, chute stacks, and fluid pipes.

*(Looking for the Engineer's Goggles throughput HUD & Production Rate Planner? Those have been split out into the companion mod **Create: Rate Planner**.)*

## Features

### 2D Plane Zooping (Up to 10×10)
- **Walls, Floors & Ceilings**: Hold any building block (stone, bricks, glass, girders, casings, stairs, slabs, etc.) with Easy Building toggled ON (`V`). Right-click to set the start block, aim along the floor or look upward into the air for a vertical wall (clamped to `10×10`), and right-click again—even in mid-air—to place the entire rectangle at once.
- **Hotbar Shuffle (`B`)**: Toggle **Hotbar Shuffle** (`B`) to randomly mix all building blocks in **Hotbar Slots 1–8** during 2D Zooping **and** automatically shuffle your selected hotbar slot across Slots 1–8 after every single block placed manually (duplicate slots weight block percentages, and Slot 9 is left untouched).
- **Normal Build Reach**: The first click uses normal vanilla reach; Zooping projects cleanly along the active 2D plane up to `10×10`.

### Toolbox Integration
- **Toolbox-to-Hotbar Radial Menu (`Hold G`)**: Hold `G` to open a radial menu of nearby Create **Toolboxes**. Selecting a Toolbox safely moves non-toolbox items to your main inventory and equips all 8 Toolbox compartments into **Hotbar Slots 1–8** using Create's native Toolbox linking.
- **Auto-Pull from Toolboxes**: Zooping, Belts, Chutes, and Pipes automatically count and pull required materials from nearby Create Toolboxes in addition to your inventory.

### Two-Click Logistics (Belts, Chutes & Fluid Pipes)
- **Mechanical Belts**: Auto-places shafts and straight, 45° sloped, slope-to-straight, 90° L-turning, 3D sloped-turn, and infinite-length chained belts, plus **Auto-Funnels** on containers and funnel-below targeting.
- **Chute Stacks**: Two-click vertical Chute columns.
- **Fluid Pipes**: Two-click straight, L-turn, and 3D Fluid Pipe runs with automatic Mechanical Pumps every 16 straight blocks.

### Controls
- `V` — Toggle Easy Building **ON / OFF (Vanilla)**
- `B` — Toggle **Hotbar Shuffle (Slots 1–8)**
- `G` *(Hold)* — Open **Toolbox-to-Hotbar Radial Menu**
- **Sneak + Right-Click Air** — Cancel active selection

## Building & Testing

Requires **JDK 21** (Gradle 8.10.2).

```bash
JAVA_HOME=$(/usr/libexec/java_home -v 21) ./gradlew test build --no-daemon
JAVA_HOME=$(/usr/libexec/java_home -v 21) ./gradlew runClient
```

## License

MIT — see [LICENSE](LICENSE).
