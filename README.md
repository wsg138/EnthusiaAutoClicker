# Enthusia AutoClicker

Enthusia provides **two related autoclicker options** in this repository:

1. an optional Java client mod with configurable left/right clicking, hold modes, food handling, durability protection, and other client features; and
2. the **server-side `/autoclick` feature used on Enthusia SMP**, which works for both Java and Bedrock players without requiring a client mod.

The client mod is client-only and rate-limited. It drives Minecraft's normal attack/use key mappings and client item-use path instead of constructing packet objects itself.

## Supported Client-Mod Builds

| Minecraft | Fabric | Quilt | Forge | NeoForge | Java |
|---|---:|---:|---:|---:|---:|
| 1.20 | Yes | Fabric JAR | Yes | No | 17 |
| 1.20.1 | Yes | Fabric JAR | Yes | No | 17 |
| 1.20.2–1.20.4 | Yes | Fabric JAR | Yes | No | 17 |
| 1.20.5 | Yes | Fabric JAR | No | No | 21 |
| 1.20.6 | Yes | Fabric JAR | Yes | No | 21 |
| 1.21–1.21.11 | Exact version | Fabric JAR | Exact version, except 1.21.2 | Exact version | 21 |
| 26.1–26.1.2 | Yes | Fabric JAR | Exact version | Exact version | 25 |
| 26.2 | Yes | Fabric JAR | Yes | Yes | 25 |
| 26.3 | Yes | Fabric JAR | Yes | Yes | 25 |

Use the precise game version and loader listed in the release upload matrix. Minecraft 1.21 patch versions need distinct builds because game APIs changed throughout the series. Forge never released a Minecraft 1.21.2 loader; use Fabric or NeoForge on that version. Certain NeoForge versions have only beta loader releases.

The same Fabric JAR is used on compatible Quilt installations. Quilt compatibility depends on the loader and Fabric API versions; consult the release verification matrix before tagging a file for Quilt.

Minecraft 1.20 uses four compatibility bands: 1.20, 1.20.1, 1.20.2–1.20.4, and 1.20.5–1.20.6. Forge supports 1.20.6, not 1.20.5. Earlier 26.1 Forge and NeoForge have separate exact builds.

See [the compatibility build instructions](docs/compatibility-builds.md) for the additional exact targets beyond the base Gradle releaseJars task.

## Client-Mod Usage

1. Install the Fabric, Forge, or NeoForge JAR matching the client. Quilt users install the matching Fabric JAR.
2. Open Minecraft's Controls screen and assign the **Start/Stop** key.
3. Press `O` by default to open the settings screen. Fabric users can also open it from Mod Menu.
4. Enable the left and right autoclickers independently.
5. Choose **Click** for interval-based input or **Hold** to keep that mouse action pressed.
6. Enter intervals as ticks. Set **Stop after** to `0` for an unlimited run.
7. Optionally enable **Eat offhand food** under the left clicker. When the configured hunger threshold is reached, left clicking pauses while food in the offhand is eaten.

The **Extras** tab includes:

- A durability guard that disables the entire autoclicker before the main-hand item breaks.
- Optional armor-stand eating after 10 seconds of continuous autoclicker use.
- Automatic offhand food restocking from the player inventory.
- An optional shutdown when hungry and no usable offhand food remains.

Click intervals support decimal tick values and cannot be configured below 12.5 ticks (625 milliseconds).

## Client-Mod Safety Behavior

- Pause in menus defaults to enabled; a cooperating server can require or disable this setting. Vanilla GUI input handling still applies.
- Synthetic held inputs are released when paused or disabled.
- One-shot clicks are queued through Minecraft's normal key mapping click path.
- Left-click input is suppressed while the player is actively using an item.
- All automated mouse actions pause while the crosshair targets another player.
- Offhand food mode pauses both clickers while vanilla completes the eating action.
- Food mode only uses items marked as both food and consumable in the offhand.
- Armor-stand eating never changes entity hitboxes and cannot activate during the first 10 seconds.
- Restocking uses Minecraft's player-inventory click handler, merges matching stackable food, and never replaces a non-food offhand item.
- Inventory scans are limited to once per second while the relevant automation is enabled.
- The autoclicker disables on world exit, and GUI time does not count toward the armor-stand delay.
- A newly started right-click hold or right click takes priority over left click for that tick.
- The mod sends a private server-plugin handshake using version-specific custom payload encoders.
- The mod does not run without a loaded player, level, and client game mode.

This behavior is intended to avoid malformed or impossible protocol sequences. A client-only mod cannot securely prove that it is the only automation installed; enforcing server rules still belongs on the server side.

## Enthusia SMP Server AutoClicker

The `server-plugin/` directory contains the Paper plugin behind Enthusia SMP's `/autoclick` command.

**The client mod is not required to use this feature.** The server autoclicker works for Java and Geyser/Floodgate Bedrock players because it performs attacks using the server-side player entity.

Basic usage:

```text
/autoclick                 # toggle normal cooldown-based attacks
/autoclick <ticks>         # fixed attempt interval
/autoclick off             # stop
/autoclick status          # show current mode
```

With the distributed defaults, it is a stationary mob-farming aid: players may move only a small distance from their activation point, PvP combat stops the session, menus and teleports stop it, players are excluded as targets, passive and tamed animals are allowed, and terrain collision prevents attacking mobs through walls. Existing server configurations are preserved. Actual attacks use Paper's normal player attack path, so enchantments, durability, sweeping, and cooldown-scaled damage behave normally.

See **[`server-plugin/README.md`](server-plugin/README.md)** for the exact current Enthusia settings, targeting rules, stop conditions, Java/Bedrock behavior, fixed-interval examples, and staff-only client-mod detection command.

## Build

Java 25 is required to run the complete multi-version build. Gradle selects Java 17 and Java 21 toolchains for the older nested builds, downloading a missing toolchain on the first build when necessary. The `1.20`, `1.20.1`, and `1.20.2-1.20.4` artifacts target Java 17 bytecode, the `1.20.5-1.20.6`, `1.21.1` and `1.21.11` artifacts target Java 21, and the `26.1.x`, `26.2` and `26.3` artifacts require Java 25.

```powershell
.\gradlew.bat build
```

Output JARs:

- `versions/1.20/fabric/build/libs/EnthusiaAutoClicker-1.20-Fabric.jar`
- `versions/1.20/forge/build/libs/EnthusiaAutoClicker-1.20-Forge.jar`
- `versions/1.20.x/fabric/build/libs/EnthusiaAutoClicker-1.20.1-Fabric.jar`
- `versions/1.20.x/forge/build/libs/EnthusiaAutoClicker-1.20.1-Forge.jar`
- `versions/1.20.2-1.20.4/fabric/build/libs/EnthusiaAutoClicker-1.20.2-1.20.4-Fabric.jar`
- `versions/1.20.2-1.20.4/forge/build/libs/EnthusiaAutoClicker-1.20.2-1.20.4-Forge.jar`
- `versions/1.20.5-1.20.6/fabric/build/libs/EnthusiaAutoClicker-1.20.5-1.20.6-Fabric.jar`
- `versions/1.20.5-1.20.6/forge/build/libs/EnthusiaAutoClicker-1.20.5-1.20.6-Forge.jar`
- `versions/1.21.1/fabric/build/libs/EnthusiaAutoClicker-1.21.1-Fabric.jar`
- `versions/1.21.1/forge/build/libs/EnthusiaAutoClicker-1.21.1-Forge.jar`
- `versions/1.21.1/neoforge/build/libs/EnthusiaAutoClicker-1.21.1-NeoForge.jar`
- `versions/1.21.x/fabric/build/libs/EnthusiaAutoClicker-1.21.11-Fabric.jar`
- `versions/26.x/fabric/build/libs/EnthusiaAutoClicker-26.1.x-Fabric.jar`
- `versions/26.2/fabric/build/libs/EnthusiaAutoClicker-26.2-Fabric.jar`
- `versions/1.21.x/forge/build/libs/EnthusiaAutoClicker-1.21.11-Forge.jar`
- `versions/1.21.x/neoforge/build/libs/EnthusiaAutoClicker-1.21.11-NeoForge.jar`
- `versions/26.x/forge/build/libs/EnthusiaAutoClicker-26.1.x-Forge.jar`
- `versions/26.x/neoforge/build/libs/EnthusiaAutoClicker-26.1.x-NeoForge.jar`
- `versions/26.2/forge/build/libs/EnthusiaAutoClicker-26.2-Forge.jar`
- `versions/26.2/neoforge/build/libs/EnthusiaAutoClicker-26.2-NeoForge.jar`
- `versions/26.3/fabric/build/libs/EnthusiaAutoClicker-26.3-Fabric.jar`
- `versions/26.3/forge/build/libs/EnthusiaAutoClicker-26.3-Forge.jar`
- `versions/26.3/neoforge/build/libs/EnthusiaAutoClicker-26.3-NeoForge.jar`

To build just the 26.3 clients with Java 25: `.\gradlew.bat -p versions/26.3 build`. On Linux/macOS use `./gradlew -p versions/26.3 build`.

To build and collect only the publishable runtime JARs in one place:

```powershell
.\gradlew.bat releaseJars
```

The files are copied to the ignored `release-jars/` directory.

## Client-Mod Configuration

Client settings are stored in `config/enthusia-autoclicker.properties`. Writes use a temporary file and an atomic replacement when the filesystem supports it.

### Server policies and upgrade notes (1.3.5)

Existing releases remain available. Your config and key bindings are retained when updating the same Minecraft instance. The 26.3 settings screen has separate left-click, right-click, extras and general pages. Version 1.3.4 adds the Enthusia brand gradient, clearer wrapped tooltips and removes the persistent server-policy banner; restrictions remain enforced. Pause on focus loss is optional and defaults to off; the new config key is additive.

A server running EnthusiaServerAutoClicker 1.1.1 can disable automated armor stand attacks using `allow-armor-stand-hitting: false`. The compatible 1.3.5 client pauses automated left attacks while targeting an armor stand. Ordinary manual attacks are not intentionally blocked. A server without the new policy does not impose that restriction. This is not permission to violate a server's rules. Old client builds and unrelated clickers do not enforce this protocol; it is not an anti-cheat mechanism.

The plugin also advertises automatic eating and armor-stand eating permissions, and independent pause-on-focus-loss and pause-in-menus policies (player-choice, required, disabled). Players retain their saved preferences; servers without the plugin do not override them.

Keep the old releases accessible and upload each 26.3 loader separately with the correct dependencies.
