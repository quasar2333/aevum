# Aevum 0.15.0-alpha.2 · verification record

2026-12-12 · macOS arm64 · Forge userdev · [Reproduction](../ports/README.md)

15 new JARs cover the available Forge releases from 1.21.3 through 26.4. They passed 4,180 injection and mapping checks. The archive scan verified 38 distinct shader sources with glslangValidator, metadata, JSON, recipes, bytecode levels, mixin membership, both depth inputs and the compositor passes. The six earlier ports and 1.20.1 retain their published hashes. All 21 ports passed the shared rendering feature inventory.

## World and server runs

The same three release payloads ran under Forge in a single-player flat world. A separate probe JAR supplied inputs and captured PNGs. The matching GameTest copy added only `dev/aevum/TimeTests.class` and `data/aevum/structure/lab.nbt`. All other entries were byte-identical to their corresponding release. Each server reported `All 1 required tests passed`.

| Minecraft | Forge | Java | GameTest | Poses in model history |
| --- | --- | --- | --- | --- |
| 1.21.4 | 54.1.22 | 21 | 1/1 | 1106 |
| 1.21.11 | 61.2.5 | 21 | 1/1 | 1092 |
| 26.4 | 67.0.4 | 25 | 1/1 | 1050 |

- The combined scenario checked local entity aging, pending block and fluid work, 0.25× and 4× rates, undo of spawning and removal, block and chest item components, the global pause API and a survival player's crafting and enchantment transaction. Checks included tool data, enchantment seed, XP, lapis, item counts and ender chest contents.
- A client probe established a 5-block field between two campfires and over a water strip. It switched to a front-facing camera, opened the dial, activated the local film buffer, placed a diamond block and paused. It disabled grading, cleared the held item and captured frames 210, 227, 235 and 249. The camera turned 16 degrees between 227 and 235 and returned by 249. Frame 285 sampled original-view playback at −1×. A second 10-block field tested first-person fire on a synchronized player with the visual fire flag enabled.
- The original-view buffer is opt-in. During world playback observers use live geometry and the server history. The optional buffer contains compressed in-game pixels, including visible chat, menus and held items.

## Frame comparisons

Each number is the percentage of pixels with a change greater than 2 in any 8-bit RGB channel, comparing the same crop across two 1300 × 784 PNGs. The coordinates are in `ports/measure_optics.py`. “Return” compares frame 210 to frame 249 after moving the camera. The first-person fire samples use frames 385/401 before stopping and 452/473 after stopping.

| Minecraft | Pair | Inside water | Outside water | Inside flame | Outside flame | Smoke and sky |
| --- | --- | --- | --- | --- | --- | --- |
| 1.21.4 | Hold | 0.000% | 32.217% | 0.000% | 48.481% | 0.000% |
| 1.21.4 | Return | 0.000% | 43.638% | 0.000% | 53.958% | 0.000% |
| 1.21.11 | Hold | 0.000% | 42.281% | 0.000% | 55.727% | 0.005% |
| 1.21.11 | Return | 0.000% | 31.845% | 0.000% | 61.360% | 0.317% |
| 26.4 | Hold | 0.000% | 39.416% | 0.000% | 51.886% | 0.037% |
| 26.4 | Return | 0.000% | 32.254% | 0.000% | 54.956% | 0.092% |

| Minecraft | First-person fire before pause | During pause |
| --- | --- | --- |
| 1.21.4 | 98.614% | 0.000% |
| 1.21.11 | 99.986% | 0.000% |
| 26.4 | 98.661% | 0.000% |

## Limits

These measurements cover specific crops and frames. Small differences remain in the mixed smoke/sky window. They do not prove all particles, highlights or shaders are static. The 1.21.4 log reported an OpenAL stop warning at shutdown after the client probe finished. The newer clients had no authenticated Realms session. None of these runs loaded an external shader pack. Native renderer differences, mod-specific clocks, temporal effects, multiplayer, boss fights, large destructive scenes, historical accuracy between ticks and frame-time parity with 1.20.1 still need comparison. Twelve new ports received build-time checks only.

[Earlier 1.21.1 and alpha.1 test record](https://github.com/quasar2333/aevum/blob/v0.15.0-alpha.1/docs/Ports-tests.md)
