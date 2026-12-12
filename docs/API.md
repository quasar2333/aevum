# Aevum API 1 · 模组接入

Minecraft Java 1.20.1 · Forge 47.4.10 · Java 17 · Aevum 0.14.0

[使用手册](Guide.zh-CN.md) · [Java example](../examples/TimeSpell.java) · [Server API](../src/main/java/dev/aevum/api/AevumApi.java) · [Presets](../src/main/java/dev/aevum/api/Visuals.java)

## 三行接入

已有记录区时，可以只改变表现，再暂停原时间线。`level` 为当前 `ServerLevel`。从服务端主线程调用。

```java
AevumApi.current(level).ifPresent(field -> {
    field.visuals(Visuals.NONE);
    field.pause(false);
});
```

若只想创建一个无提示音、无特效的新时停区域，用 `AevumApi.freeze(level, center, 12, Visuals.NONE)`。返回空值表示未建立新区域。已有时域会保留。想回到事件发生前，需要在事件发生前用 `record` 记录。切换特效不会重新锚定。

## Add the dependency

Place the release file `aevum-forge-1.20.1-0.14.0.jar` in your project's `libs/`. Use the real mod as a dependency in ForgeGradle 6. Keep Aevum as a separate install on both sides. The package includes the API.

```groovy
repositories {
    flatDir { dirs 'libs' }
}
dependencies {
    implementation fg.deobf('dev.aevum:aevum-forge-1.20.1:0.14.0')
}
```

In `META-INF/mods.toml` replace `yourmod` with the mod ID of the consumer.

```toml
[[dependencies.yourmod]]
modId="aevum"
mandatory=true
versionRange="[0.14.0,0.15.0)"
ordering="AFTER"
side="BOTH"
```

For optional support, set `mandatory=false` and keep all Aevum references in a separate integration class loaded only after `ModList.get().isLoaded("aevum")`. Clients joining an Aevum server still need the same Aevum release. Wire protocol 4 ships in 0.14.0.

## Own a timeline

```java
import dev.aevum.api.AevumApi;
import dev.aevum.api.Visuals;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

// In trusted server code, hold onto this handle between events.
Optional<AevumApi.Session> field = AevumApi.record(level, center, 24, Visuals.NONE);
```

Call these operations at **different times**. For example, let the server record a few seconds, call `pause()`, wait for the front to arrive, then call `rewind`. A [complete example](../examples/TimeSpell.java) shows which object to store.

| Call | Behaviour |
| --- | --- |
| `AevumApi.record(level, center, radius, visuals)` | Open a sphere at normal speed. The default is `Conflict.KEEP`. The six-argument overload accepts a nullable owner UUID and a conflict policy. |
| `AevumApi.freeze(level, center, radius, visuals)` | Open a new sphere already frozen. An optional fifth argument sets the owner UUID. No earlier history exists. |
| `AevumApi.current(level)` | Return a handle to the active timeline, even if created by another caller. |
| `AevumApi.global(level, all, visuals, owner, policy)` | `false` selects this dimension. `true` links all currently loaded dimensions. `KEEP` rejects the whole request if any target is busy. |
| `field.active()`, `field.state()`, `field.contains(pos)` | Check validity, read a snapshot or test the actual reach of the advancing wave. |
| `field.pause()`, `field.pause(false)` | Pause with an 18-server-tick wave or immediately. Global time stops immediately. |
| `field.rate(0.25f)`, `field.resume()` | Forward rates range from 0.0625 to 8. Resume runs at 1×. |
| `field.rewind(100, 2)` | Schedule up to 100 simulation ticks at double speed. Returns the scheduled count. Zero means no history. Rewind consumes history and ends paused. |
| `field.visuals(new Visuals(Visuals.Style.TINT, 0.6f, false))` | Update presentation without clearing recorded ticks. |
| `field.observer(uuid)`, `field.observer(null)` | Allow one free camera/player or remove that exemption. Inventory and XP remain part of the timeline. |
| `field.close()` | End this field and discard history. Safe even after replacement. |

Perform every session call on the server thread. Validate sender permissions, dimension, position and costs before accepting a request from a client. A session is a control handle. Its owner UUID is metadata and does not grant or enforce permission.

- Opening a field returns `Optional.empty()` on conflicts, invalid centers or missing chunks required by a small sphere. Invalid radii, speeds and intensities throw `IllegalArgumentException`. Access on the wrong thread or using an expired session for control throws `IllegalStateException`.
- One timeline per dimension. `Conflict.REPLACE` explicitly discards existing history. Replacing a member of an all-dimension group with a local field ends that group. Keep the original handle for cleanup so a delayed callback cannot clear a newer spell.
- `state()` contains scope, center, radius, reached distance, time, rate, history, remaining rewind ticks, owner, observer and visuals. Prefer `scope()` over any interpretation of negative global radii. Global reach is infinite. Negative rates indicate rewind.
- Spheres accept radii 2–512. Above 48 blocks the field streams loaded chunks. Each dimension retains up to 1,200 ticks, limited by memory, chunk continuity and boundary protection. Linked dimensions rewind only through their shared available history.
- Use a server tick listener or another scheduler that still runs when the field is frozen. A frozen block entity cannot count down its own release.

## Presentation

| Java | Command | Effect |
| --- | --- | --- |
| `Visuals.FULL` | `full` | Boundary, grading, optical effects and motion cues |
| `Visuals.SHELL` | `shell` | The boundary of a local field |
| `Visuals.TINT` | `tint` | Colour grading without a shell |
| `Visuals.NONE` | `none` | No Aevum field overlay or transition chime |

Intensity is finite and ranges from 0 to 1. The third argument sets the transition chime independently. `new Visuals(Visuals.Style.NONE, 0f, true)` gives an audio-only cue. Clients can hide field effects locally. These settings leave simulation, world animation clocks and the user's camera playback mode intact.

For a custom visual, choose `NONE` and render your effect with `dev.aevum.TimeAccess.visualTime(level, x, y, z, partialTick)` on the client game thread. `TimeAccess.rate(level, pos)` reports 1 outside the active volume, 0 when frozen and a negative value during rewind. A renderer with its own stateful particles still needs to retain its state if it cannot evaluate an earlier time directly.

Use `TimeAccess.writable(level, pos)` before changing cached state. Wrap a whole inventory, energy or fluid transfer in `TimeAccess.transfer(serverLevel, from, to, transaction)` or `TimeAccess.transfer(entity, container, transaction)`. If it returns false, leave both ends untouched and retry later. Save reversible data in entity or block-entity NBT. External databases, private simulation threads and payments require separate handling.

## Commands

Run as a single-player owner or a source with permission level 2. In functions and command blocks omit the initial slash. Coordinates use Minecraft block position syntax. A local center defaults to the command source.

| Syntax | Action |
| --- | --- |
| `/aevum field <style> <radius> [x y z]` | Replace any existing field and begin recording. |
| `/aevum freeze <style> <radius> [x y z]` | Create a frozen field only if the dimension is free. |
| `/aevum world <style>`, `/aevum all <style>` | Start fresh recording in this dimension or all dimensions. |
| `/aevum effects <style> [intensity] [sound]` | Change presentation. Sound is `true` or `false`. |
| `/aevum stop [wave\|instant]` | Pause the existing field. The default is a wave. |
| `/aevum speed <rate>`, `/aevum play` | Set a forward rate or return to 1×. |
| `/aevum rewind [seconds] [speed]` | 0.05–60 simulated seconds, integer speed 1–8. Defaults to 5 seconds at 1×. Java takes ticks. |
| `/aevum observer <player>`, `/aevum observer clear` | Set or clear the observer. |
| `/aevum status`, `/aevum clear` | Inspect the current field or end it and erase its history. |

Existing shortcuts remain available. See the [Chinese command guide](Guide.zh-CN.md) for `give`, `anchor`, `global`, `island` and `free`.
