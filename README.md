<img align="right" width="96" alt="Aevum crystal hourglass" src="src/main/resources/aevum.png">

# Aevum · 时域

**Local time control for Minecraft Java** · Forge · Experimental · MIT

[0.15.0-alpha.2 · 22 Forge targets](https://github.com/quasar2333/aevum/releases/tag/v0.15.0-alpha.2) · [版本选择与已知差异](docs/Versions.zh-CN.md) · [Build the ports](ports/README.md) · [Test record](docs/Ports-tests.md)

The original build is **1.20.1 · Forge 47.4.10 · Java 17**. The instructions, visuals and 0.14.0 test results below apply to that build. The new ports use separate JARs. The 1.21.3 through 26.4 ports now use the interactive chronometer, a depth-composited field renderer and optional original-view playback. See the version guide for the builds tested in a world, coverage limits and per-version download links.

[Download 0.14.0](https://github.com/quasar2333/aevum/releases/tag/v0.14.0) · [中文使用手册](docs/Guide.zh-CN.md) · [Commands and Java API](docs/API.md) · [Integration example](examples/TimeSpell.java)

Freeze a campfire while smoke from its neighbour keeps rising. Walk around the edge, rewind the last few seconds, then let the world carry on from the moment you chose.

[Watch the in-game demo · B 站实机演示](https://www.bilibili.com/video/BV16DyczAEA4/) · 00:23 双码头 · 01:00 双人末地龙战 · 01:45 城市回溯

The video combines test captures from 0.9–0.13. The 0.14.0 release adds the Java API and presentation controls.

![A frozen field under cherry trees, with campfires still burning on either side](docs/media/full.jpg)

## Try it in a disposable world

Install the same release JAR in `mods/` on the server and every client. No external shader pack is required. Replace previous Aevum JARs before launching. Some controls and command messages are in Chinese.

1. As the single-player owner or an operator with permission level 2, enter `/aevum give`. Hold the chronometer and right-click or press **V** to project its controls.
2. Stand beside a campfire and run `/aevum field full 12`. Give the field a few seconds to record. Place a block or drop an item.
3. Run `/aevum free true` to keep moving, then **B** to send a pause wave through the sphere. Walk outside to see the difference.
4. Press **N** to rewind up to five seconds. Playback ends paused. **B** resumes from that point. `/aevum clear` removes the field and its history.

For an immediate, silent freeze in an unused dimension, try `/aevum freeze none 12`. To pause an existing timeline, use `/aevum stop instant`. Use `/aevum effects tint 0.65 false` to change presentation without losing history.

| Local boundary | Colour only | Hidden |
| --- | --- | --- |
| ![Shell](docs/media/shell.jpg) | ![Tint](docs/media/tint.jpg) | ![None](docs/media/none.jpg) |
| `shell` | `tint` | `none` |

## What runs backwards?

The server restores recorded changes to blocks, entities, inventories, XP and scheduled updates. Clients track animation, particles and lighting. Live playback lets an observer change viewpoint. Optional original-view playback caches local game frames in memory, which can include menus and chat. It never captures the desktop.

- One active field per dimension. Use a 2–512 block sphere, an entire dimension, or all loaded dimensions. Forward speed is 1/16× to 8×. Rewind is 1× to 8×.
- History lives in memory for up to 1,200 simulated ticks per dimension. Memory limits, unloading and boundary crossings can shorten it. Once you rewind, the consumed future is gone.
- Carrying items out of a sphere can protect linked changes inside it to reduce duplication. A free observer's inventory and XP still participate.
- **Back up your world.** Rewind cannot guarantee recovery of third-party private state, external transactions, arbitrary shader buffers or disconnected players. Heavy scenes may run slowly.

| Slow motion | Live rewind |
| --- | --- |
| ![Slow motion](docs/media/slow.jpg) | ![Rewind](docs/media/rewind.jpg) |

## For mod authors

```java
// On the server thread, open a silent sphere if the dimension is available.
var field = AevumApi.freeze(level, center, 12, Visuals.NONE);
```

Retain the session to resume, change the rate, select a visual style, choose an observer or release the field. For time-aware renderers, sample `TimeAccess.visualTime` at the effect's position. See the [API guide](docs/API.md) for imports, permissions and lifecycle rules.

## Build and verify

Use JDK 17. The Gradle wrapper downloads its dependencies on first use. On Windows, use `gradlew.bat`.

```sh
./gradlew clean build
./gradlew runGameTestServer
./gradlew runClient
```

The reobfuscated release goes to `build/libs/`. The test source set and its structure are excluded from the release JAR.

0.14.0 passed 28 required Forge GameTests and a [two-client state comparison](docs/multiplayer.txt) in a local Forge development environment. The earlier 0.13.0 [city test](docs/meridian/README.md) includes recorded observations and a verifier. Run `python3 docs/meridian/verify.py` to recheck those observations, including the outside furnace, cloud ages and 328,630 tracked block positions. That check uses saved data from the earlier test.

## Credits

Aevum is an independent, AI-assisted project released under the [MIT License](LICENSE). The Gradle wrapper retains its own license. Minecraft, Forge, optional mods and shader packs belong to their respective authors and are distributed separately. This project is unaffiliated with Mojang or Microsoft.
