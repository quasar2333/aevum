# Aevum 0.15.0-alpha.1 · verification record

2026-12-12 · macOS arm64 · Forge userdev · [Reproduction](../ports/README.md)

| Minecraft | Forge | Java | GameTest | Client launch and resource check |
| --- | --- | --- | --- | --- |
| 1.21.1 | 52.1.21 | 21 | 1/1 | Chronometer registered, veil shader ready |
| 1.21.11 | 61.2.5 | 21 | 1/1 | Chronometer registered, two-pass post chain loaded |
| 26.4 | 67.0.4 | 25 | 1/1 | Chronometer registered, two-pass post chain loaded |

Each row ran one combined scenario. The GameTest copy contained the release payload plus only `dev/aevum/TimeTests.class` and `data/aevum/structure/lab.nbt`. All three logs ended with `All 1 required tests passed`.

- During a local pause an item in the sphere stayed at age zero. An item outside advanced normally. Pending block and fluid ticks retained their delays.
- Eight ticks at 0.25× advanced the local entity twice. Three ticks at 4× advanced it twelve more times. Both pending updates completed.
- Rewind restored a removed item, undid a new spawn and a block edit, restored the original five named emeralds with their component data, and left the exterior item running.
- The Java API then froze and resumed the whole test dimension and released the session.
- A survival-mode test player used the vanilla crafting and enchantment menus. Rewind checked XP level, enchantment seed, lapis, tool count, enchantment, damage and custom name, log/plank counts, ender chest and closed menu state.

The client smoke checks used the unmodified JAR and a separate development probe at the main menu. The probe waited for client loading to finish, checked registration and the shader, and on the newer two versions invoked the post chain twice. They used local cached development assets with no authenticated Realms session. Online services were outside the test. No Aevum shader, data pack or item-loading errors remained. These checks do not measure image quality, frame times, in-world camera smoothness, third-party shader packs, or multiplayer synchronization.

All 21 new artifacts were built independently. The linker performed 5,151 target checks in total. The payload verifier checked the archives and 17 distinct shader sources with glslangValidator. Eighteen ports received build-time checks only. The separate 1.20.1 artifact retains its original release and test record.
