package dev.aevum;

import dev.aevum.mixin.ServerAccess;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.ticks.*;

/**
 * Only touch entries whose block centers lie within the sphere, even in a
 * partially covered chunk. Times in a frame are remaining delays, never
 * absolute world dates. Re-insertion goes through the vanilla scheduler.
 */
final class Agenda {
    final List<ScheduledTick<Block>> blocks = new ArrayList<>();
    final List<ScheduledTick<Fluid>> fluids = new ArrayList<>();
    final List<BlockEventData> events = new ArrayList<>();
    static long now(ServerLevel w) { return w.getLevelData().getGameTime(); }
    static <T> ScheduledTick<T> offset(ScheduledTick<T> t, long amount) {
        return new ScheduledTick<>(t.type(),t.pos(),t.triggerTick()+amount,t.priority(),t.subTickOrder());
    }
    private static <T> void collect(TickContainerAccess<T> source, Sphere s, long time,
                                    List<ScheduledTick<T>> out, boolean take) {
        if (!(source instanceof LevelChunkTicks<T> q) || q.count()==0) return;
        q.getAll().filter(t -> s.contains(t.pos())).forEach(t -> out.add(offset(t,-time)));
        if(take) q.removeIf(t -> s.contains(t.pos()));
    }
    static Agenda read(Zone z,boolean take){return read(z,take,z.area);}
    private static Agenda read(Zone z, boolean take, Sphere s) {
        Agenda a=new Agenda();
        long time=now(z.level);
        for(LevelChunk c:z.chunks) {
            collect(c.getBlockTicks(),s,time,a.blocks,take);
            collect(c.getFluidTicks(),s,time,a.fluids,take);
        }
        var set=((ServerAccess)z.level).aevum$events();
        for(BlockEventData e:set) if(s.contains(e.pos())) a.events.add(e);
        if(take) set.removeIf(e->s.contains(e.pos()));
        return a;
    }
    long weight() { return 160L+96L*(blocks.size()+fluids.size()+events.size()); }
    void preserve(Agenda live,Set<Object> skip) {
        blocks.removeIf(t->skip.contains(t.pos())); fluids.removeIf(t->skip.contains(t.pos()));
        events.removeIf(t->skip.contains(t.pos()));
        for(var t:live.blocks)if(skip.contains(t.pos()))blocks.add(t);
        for(var t:live.fluids)if(skip.contains(t.pos()))fluids.add(t);
        for(var t:live.events)if(skip.contains(t.pos()))events.add(t);
    }
    void restore(ServerLevel w, int shift) {
        long base=now(w)+shift;
        blocks.forEach(t -> w.getBlockTicks().schedule(offset(t,base)));
        fluids.forEach(t -> w.getFluidTicks().schedule(offset(t,base)));
        ((ServerAccess)w).aevum$events().addAll(events);
    }
    static void postpone(Zone z) {
        Schedules.step(z,true);
        Agenda a=read(z,true,z.clock.area);
        // A zero-delay update may have been scheduled after this tick's drain.
        long time=now(z.level);
        for(var t:a.blocks) z.level.getBlockTicks().schedule(offset(t,time+Math.max(1L,2L-t.triggerTick())));
        for(var t:a.fluids) z.level.getFluidTicks().schedule(offset(t,time+Math.max(1L,2L-t.triggerTick())));
        ((ServerAccess)z.level).aevum$events().addAll(a.events);
    }
    private static <T> void step(ServerLevel w, List<ScheduledTick<T>> work, LevelTicks<T> scheduler,
                                  BiConsumer<BlockPos,T> run) {
        long time=now(w);
        ArrayList<ScheduledTick<T>> due=new ArrayList<>();
        for(var t:work) {
            boolean active=w.shouldTickBlocksAt(t.pos());
            if(active && t.triggerTick()<=1 && due.size()<65536) due.add(t);
            else scheduler.schedule(offset(t, time-(active?1:0)));
        }
        due.sort(ScheduledTick.DRAIN_ORDER);
        for(var t:due) run.accept(t.pos(),t.type());
    }
    static void extra(Zone z) {
        Schedules.step(z,false);
        var w=z.level;
        Agenda a=read(z,true);
        ((ServerAccess)w).aevum$events().addAll(a.events);
        step(w,a.blocks,w.getBlockTicks(),(p,b)->{
            var st=w.getBlockState(p);
            if(st.is(b)) st.tick(w,p,w.random);
        });
        step(w,a.fluids,w.getFluidTicks(),(p,f)->{
            var fs=w.getFluidState(p);
            if(fs.getType()==f) fs.tick(w,p);
        });
    }
    static void events(Zone z) {
        var w=z.level;
        ServerAccess hooks=(ServerAccess)w;
        var set=hooks.aevum$events();
        if(set.isEmpty()) return;
        var local=new ArrayList<BlockEventData>();
        for(var e:set) if(z.area.contains(e.pos()) && w.shouldTickBlocksAt(e.pos())) local.add(e);
        for(var e:local) {
            if(set.remove(e) && hooks.aevum$fire(e))
                w.getServer().getPlayerList().broadcast(null,e.pos().getX(),e.pos().getY(),e.pos().getZ(),
                    64,w.dimension(),new ClientboundBlockEventPacket(e.pos(),e.block(),e.paramA(),e.paramB()));
        }
    }
}
