package dev.aevum.api;

import dev.aevum.Sphere;
import dev.aevum.Zone;
import java.lang.ref.WeakReference;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Aevum server controls. Call on the owning server thread, including close().
 * Each dimension has a single timeline. Sessions never mutate a successor.
 * Keep this API on trusted server code paths. Check player permissions before
 * passing requests from clients. Times and history lengths are in game ticks.
 */
public final class AevumApi {
    public static final int API_VERSION = 1;
    public static final int MAX_RADIUS = Zone.MAX_RADIUS;
    public static final int MAX_HISTORY = Zone.MAX_FRAMES;

    private AevumApi() {}

    public enum Scope { LOCAL, DIMENSION, ALL }
    public enum Conflict { KEEP, REPLACE }

    public record State(Scope scope, BlockPos center, int radius, double reached,
                        long time, float rate, int history, int remaining,
                        UUID owner, UUID observer, Visuals visuals) {}

    private static void check(ServerLevel level) {
        if (!Objects.requireNonNull(level, "level").getServer().isSameThread())
            throw new IllegalStateException("Aevum requires the server thread");
    }

    /** A control handle for an existing field, regardless of who opened it. */
    public static Optional<Session> current(ServerLevel level) {
        check(level);
        return Optional.ofNullable(Zone.get(level)).map(Session::new);
    }

    /** Record a sphere. Leave existing history intact if the dimension is in use. */
    public static Optional<Session> record(ServerLevel level, BlockPos center, int radius, Visuals visuals) {
        return record(level, center, radius, visuals, null, Conflict.KEEP);
    }

    /** Record a sphere with optional owner metadata. REPLACE discards the old timeline. */
    public static Optional<Session> record(ServerLevel level, BlockPos center, int radius,
                                            Visuals visuals, UUID owner, Conflict conflict) {
        return start(level, center, radius, visuals, owner, conflict, false);
    }

    private static Optional<Session> start(ServerLevel level, BlockPos center, int radius,
                                           Visuals visuals, UUID owner, Conflict conflict, boolean frozen) {
        check(level);
        Objects.requireNonNull(visuals, "visuals");
        Objects.requireNonNull(conflict, "conflict");
        BlockPos origin = Objects.requireNonNull(center, "center").immutable();
        if (radius < 2 || radius > MAX_RADIUS)
            throw new IllegalArgumentException("radius must be in [2," + MAX_RADIUS + "]");
        if (level.isOutsideBuildHeight(origin) || Math.abs((long)origin.getX()) >= 30000000L
                || Math.abs((long)origin.getZ()) >= 30000000L) return Optional.empty();
        if (conflict == Conflict.KEEP && Zone.get(level) != null) return Optional.empty();
        return Optional.ofNullable(Zone.open(level, new Sphere(origin, radius), owner, visuals, frozen)).map(Session::new);
    }

    /** Immediately freeze a free sphere without replacing an existing timeline. */
    public static Optional<Session> freeze(ServerLevel level, BlockPos center, int radius, Visuals visuals) {
        return freeze(level, center, radius, visuals, null);
    }

    /** Set optional owner metadata and send the frozen state as a single transition. */
    public static Optional<Session> freeze(ServerLevel level, BlockPos center, int radius,
                                          Visuals visuals, UUID owner) {
        return start(level, center, radius, visuals, owner, Conflict.KEEP, true);
    }

    /** Start synchronized recording in the current dimension or in all loaded dimensions. */
    public static Optional<Session> global(ServerLevel level, boolean all, Visuals visuals,
                                            UUID owner, Conflict conflict) {
        check(level);
        Objects.requireNonNull(visuals, "visuals");
        Objects.requireNonNull(conflict, "conflict");
        Iterable<ServerLevel> levels = all ? level.getServer().getAllLevels() : java.util.List.of(level);
        if (conflict == Conflict.KEEP)
            for (var world : levels) if (Zone.get(world) != null) return Optional.empty();
        var sphere = new Sphere(BlockPos.ZERO, all ? Sphere.ALL : Sphere.WORLD);
        for (var world : levels) Zone.open(world, sphere, owner, visuals);
        return current(level);
    }

    /** A session is valid until replaced, cleared or unloaded. Closing a stale handle is harmless. */
    public static final class Session implements AutoCloseable {
        private final WeakReference<Zone> ref;
        private Session(Zone field) { ref = new WeakReference<>(field); }

        public boolean active() {
            var z = ref.get();
            if (z == null) return false;
            check(z.level);
            return Zone.get(z.level) == z;
        }

        private Zone field() {
            var z = ref.get();
            if (z == null || !active()) throw new IllegalStateException("Aevum session has ended");
            return z;
        }

        public State state() {
            var z = field();
            var c = z.clock;
            var a = z.area;
            var scope = !a.global() ? Scope.LOCAL : a.radius() == Sphere.ALL ? Scope.ALL : Scope.DIMENSION;
            return new State(scope, a.center(), a.radius(), c.area.reach(), c.stillTime(), c.rate,
                    z.available(), z.remainingTicks(), z.owner, c.free, z.visuals());
        }

        /** True once the advancing front has reached this block. */
        public boolean contains(BlockPos pos) { return field().clock.area.contains(pos); }

        public void visuals(Visuals value) {
            Objects.requireNonNull(value, "visuals");
            for (var z : field().group()) z.visuals(value);
        }

        /** Pass null to remove the free observer. Inventory and XP still participate. */
        public void observer(UUID id) {
            for (var z : field().group()) {
                z.clock.free = id;
                z.sync();
            }
        }

        /** Pause via an 18-tick spatial wave, or immediately when wave is false. */
        public void pause(boolean wave) {
            for (var z : field().group()) z.pause(wave);
        }

        public void pause() { pause(true); }
        public void resume() { rate(1f); }

        public void rate(float speed) {
            if (!Float.isFinite(speed) || speed < .0625f || speed > 8)
                throw new IllegalArgumentException("rate must be in [0.0625,8], use pause() for zero");
            for (var z : field().group()) z.setRate(speed);
        }

        /** Return the number of scheduled ticks. Zero leaves the field unchanged. */
        public int rewind(int ticks, int speed) {
            if (ticks < 1 || speed < 1 || speed > 8)
                throw new IllegalArgumentException("positive ticks and rewind speed in [1,8] required");
            var z = field();
            int count = Math.min(ticks, z.available());
            if (count > 0) for (var other : z.group()) other.rewind(count, speed);
            return count;
        }

        @Override public void close() {
            var z = ref.get();
            if (z != null && active()) Zone.clear(z.level);
        }
    }
}
