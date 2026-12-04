# Create Easy Belts

A **Minecraft 1.21.1 (NeoForge)** addon for **Create 6.0** that lets you place Mechanical Belts—and the Shafts supporting them—in two clicks, including 90° turns.

## Features

- **Two-Click Belt & Shaft Placement**: Hold Create's **Mechanical Belt** (`create:belt_connector`), right-click where you want the belt to start, and right-click where you want it to end. The mod automatically places properly oriented **Shafts** and connects them with **Mechanical Belts**.
- **90° Turns**: Click two diagonally offset points on the same Y level to place an L-shaped two-belt turn. The first belt stops one block before the corner and the second belt occupies the corner so items flow smoothly from start to finish.
- **Straight & 45° Sloped Belts**: Supports horizontal straight belts and 45° sloped belts, respecting Create's `maxBeltLength` config.
- **Vanilla Compatible**: Clicking an existing Shaft with no active Easy Belt selection still uses Create's standard shaft-to-shaft belt linking. Existing matching shafts along endpoints are reused automatically.
- **Survival Mode Support**: Validates obstructions and consumes the exact number of Shafts and Mechanical Belts required from your inventory (no partial placement on failure).
- **Live Wireframe Preview**: Highlights the start position (cyan) and previews the planned shafts and belt segments (green when valid, red when obstructed or missing items).
- **Quick Cancel**: Sneak + Right-Click in the air (or switch away from the Mechanical Belt) to clear the active selection.

## Usage

1. Hold a **Mechanical Belt** (and **Shafts** in Survival mode).
2. **Right-click** a block to set the start position.
3. Aim at the destination and **right-click** to place the shafts and belt(s).
4. *(Optional)* **Sneak + Right-click** in the air to cancel your selection.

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
