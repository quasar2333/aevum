package example;

import dev.aevum.api.AevumApi;
import dev.aevum.api.Visuals;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * One spell owned by trusted server logic. Keep the returned object between
 * events. Call stop, rewind and release in separate server ticks.
 */
public final class TimeSpell {
    private final AevumApi.Session field;
    private TimeSpell(AevumApi.Session field) { this.field = field; }

    public static Optional<TimeSpell> cast(ServerLevel level, BlockPos center) {
        // Silent recording. If the dimension is busy, leave it alone.
        return AevumApi.record(level, center, 12, Visuals.NONE).map(TimeSpell::new);
    }

    public boolean stop() {
        if (!field.active()) return false;
        field.visuals(new Visuals(Visuals.Style.SHELL, 0.65f, false));
        field.pause(true);
        return true;
    }

    public int rewind() {
        if (!field.active() || field.state().history() == 0) return 0;
        field.visuals(Visuals.TINT);
        return field.rewind(100, 1);
    }

    public boolean ready() {
        return field.active() && field.state().remaining() == 0;
    }

    public void release() {
        field.close();
    }
}
