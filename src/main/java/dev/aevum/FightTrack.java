package dev.aevum;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.dimension.end.DragonRespawnAnimation;

/** Detached metadata of the End encounter. Crystal references are resolved
 * after restoring all entities. The original boss bar retains its listeners. */
public interface FightTrack {
    record State(UUID id,boolean dead,boolean previous,boolean scan,BlockPos portal,List<Integer> gateways,
                 int seen,int count,int scanned,DragonRespawnAnimation phase,int respawn,List<UUID> crystals,
                 boolean shown,float progress,Component name){}
    BlockPos aevum$origin();
    State aevum$capture();
    void aevum$restore(State state);
}
