# Aevum for Forge · port builds

The Gradle project at the repository root still builds the original 1.20.1 release. [选择游戏版本](../docs/Versions.zh-CN.md) lists the separate artifacts and renderer limitations.

## Build

Use Python 3.9 or later, curl and a JDK 25 installation. Set `JAVA_HOME` to that JDK. Run from the repository root. Each target downloads its own dependencies and compiles for the Java version declared by Minecraft. Keep several GB free for a complete matrix.

```sh
python3 ports/build.py 1.21.1 1.21.11 26.4
python3 ports/verify.py
```

Use `python3 ports/build.py --all` to build all ports. The default output directory is `ports/build/libs`. Each invocation writes a new `matrix.json` for just the requested targets. The verifier checks those JARs, including bytecode levels, hashes, mod metadata, JSON, mixin membership and release exclusions. If `glslangValidator` is on PATH, it also compiles every distinct GLSL source.

The build uses a dedicated scratch directory at `ports/build/cache`. To relocate it, set `AEVUM_CACHE` to an empty directory reserved for this build. Generated Java, intermediate classes and test worlds are disposable. Use one build process per cache. Delete the affected target directory before changing a pinned toolchain. Never put the cache in a Minecraft installation or publish it.

## How it works

1. `versions.json` pins the Mojang metadata and Forge installer digests. `sdk.py` checks downloads against the manifests and runs the Forge processors locally.
2. `adapt.py` starts with the complete shared Java source. It applies version-specific changes to registries, codecs, NBT, events, clocks and other vanilla integration points. `modern.py` selects the rendering hooks and post-processing backend. `java/` holds the replacement classes. The code generated under `<cache>/<mc>/dev/aevum` is useful when debugging a particular build.
3. `Names.java` provides a named compilation classpath for Forge 48 and 49. `Link.java` checks injection targets, method descriptors, fields and accessors against each patched game and maps SRG releases back to production names. Optional `@Pseudo` integrations require separate runtime tests.
4. `resources.py` generates the model, recipe, shader and pack layout. Only Aevum classes and resources go into a release. Avoid redistributing Minecraft, mappings, installer output, the SDK or test directories.

## GameTests

Build the three representative versions first. Set `JAVA21_HOME` to JDK 21 and keep `JAVA_HOME` on JDK 25. Run `python3 ports/gametest.py` for all three, or pass a single representative version. This procedure was exercised on macOS arm64.

The runner creates a temporary world and runs the Forge userdev GameTest target. `fixture.py` appends one test class and one structure to a copy of the release JAR. The combined scenario reuses timeline and transaction tests from the original test source. It exercises local tick gating, scheduled work, rewind, named item components, dimension-wide pause and resume via the Java API, crafting and enchanting with a mock server player. Launch logs remain in `<cache>/<mc>/test.log`. No game library or test helper is embedded in the published mod.

Runtime checks cover three releases. Link checks cannot validate the appearance of a scene, mod compatibility or a real multiplayer connection. See the [test record](../docs/Ports-tests.md) for the exact scope.
