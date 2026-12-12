package dev.aevum;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.entity.PartEntity;

/**
 * State immediately before a local tick. Block mutations append the first
 * before-image to that tick. Other objects use their complete save payload,
 * so no recipe list, machine list or per-event inverse is needed.
 */
final class Frame {
    final long time;
    final Agenda agenda;
    final Map<BlockPos,BlockState> undo = new LinkedHashMap<>();
    final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<MachineTable> machines =
        new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>(2);
    private long attached;
    long release(){
        long out=bytes-attached;
        for(var table:machines.values())out+=table.release();
        return out;
    }
    final Map<UUID,Body> bodies = new HashMap<>();
    final Map<UUID,Progress> progress = new HashMap<>();
    final Set<UUID> born = new HashSet<>();
    final Schedules timers;
    final Sky sky;
    final FightTrack.State fight;
    final Set<Long> left=new HashSet<>();
    final it.unimi.dsi.fastutil.longs.LongOpenHashSet loaded;
    long bytes;

    Frame(Zone z) {
        time=z.clock.ticks;
        timers=Schedules.read(z);
        agenda=Agenda.read(z,false);
        sky=z.area.global()?Sky.read(z.level):null;
        var arena=(FightTrack)z.level.getDragonFight();
        fight=arena!=null&&z.area.coversFight(arena.aevum$origin())?arena.aevum$capture():null;
        var prev=z.history.peekLast();
        var recent=prev==null?null:prev.loaded;
        if(!z.area.streaming())loaded=null;
        else if(recent!=null&&recent.size()==z.chunks.size()&&allLoaded(z,recent))loaded=recent;
        else{
            loaded=new it.unimi.dsi.fastutil.longs.LongOpenHashSet(z.chunks.size());
            for(var chunk:z.chunks)loaded.add(chunk.getPos().toLong());
        }
        bytes=512+agenda.weight()+(timers==null?0:80L*timers.entries.size())+(fight!=null?640:0)+(loaded!=null?24L*z.chunks.size():0);
        for(var chunk:z.chunks){
            if(chunk.getBlockEntities().isEmpty())continue;
            long key=chunk.getPos().toLong();
            var table=MachineTable.capture(chunk,z.area,prev==null?null:prev.machines.get(key));
            if(table!=null){machines.put(key,table);bytes+=56;}
        }
        for(Entity e:members(z)) {
            Body b=Body.capture(e);
            bodies.put(b.id(),b);
            bytes+=b.weight();
        }
        for(var table:machines.values())attached+=table.retain();
        bytes+=attached;
    }
    private static boolean allLoaded(Zone z,it.unimi.dsi.fastutil.longs.LongOpenHashSet prior){
        for(var c:z.chunks)if(!prior.contains(c.getPos().toLong()))return false;
        return true;
    }
    static List<Entity> members(Zone z) {
        if(z.area.streaming()){
            List<Entity> all=new ArrayList<>();
            for(Entity e:z.level.getAllEntities())
                if(!e.isRemoved()&&!(e instanceof PartEntity<?>)&&z.area.contains(e))all.add(e);
            return all;
        }
        return z.level.getEntities((Entity)null,z.area.box(),e-> !e.isRemoved() &&
            !(e instanceof PartEntity<?>) && z.area.contains(e));
    }
    final Boundary.Journal fence=new Boundary.Journal();
    void contacts(Zone z) {
        int previous=fence.committed.size();
        for(Entity e:members(z)){
            UUID id=e.getUUID();
            if(!bodies.containsKey(id) && !born.contains(id))fence.committed.add(id);
        }
        for(Body b:bodies.values()){
            Entity e=z.level.getEntity(b.id());
            if((e==null && b.player()!=null)||(e!=null&&!z.area.contains(e)))fence.committed.add(b.id());
        }
        for(UUID id:born){
            var e=z.level.getEntity(id);
            if(e!=null&&!z.area.contains(e))fence.committed.add(id);
        }
        z.boundaryCuts+=fence.committed.size()-previous;
    }
    boolean usable(ServerLevel w,BlockPos p){
        if(loaded==null)return true;
        long key=net.minecraft.world.level.ChunkPos.asLong(p);
        return loaded.contains(key)&&!left.contains(key)&&w.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4)!=null;
    }
    void restore(Zone z) {
        ServerLevel w=z.level;
        if(loaded!=null){
            for(Body b:bodies.values())if(!usable(w,b.block()))fence.committed.add(b.id());
            for(var p:undo.keySet())if(!usable(w,p))fence.committed.add(p);
            for(var table:machines.values()){
                var positions=table.entries.keySet();
                if(!usable(w,positions.iterator().next()))fence.committed.addAll(positions);
            }
        }
        fence.resolve();
        var skip=fence.committed;
        var present=members(z);
        for(Entity e:present) if(e instanceof ServerPlayer p&&!skip.contains(e.getUUID())) PlayerState.close(p);
        for(Entity e:present) {
            if(!(e instanceof ServerPlayer) && !skip.contains(e.getUUID()) && !bodies.containsKey(e.getUUID())) e.discard();
        }
        // Deferred block updates are restored below. Avoid dropping contents,
        // re-running placement logic, or powering neighbors in reverse.
        for(var entry:undo.entrySet()) {
            BlockPos p=entry.getKey();
            if(skip.contains(p))continue;
            BlockState before=entry.getValue(), current=w.getBlockState(p);
            if(current==before) continue;
            if(current.hasBlockEntity() && current.getBlock()!=before.getBlock()) w.removeBlockEntity(p);
            w.setBlock(p,before,2|16|32);
        }
        for(var table:machines.values())for(var entry:table.entries.entrySet()) {
            BlockPos p=entry.getKey();
            if(skip.contains(p))continue;
            BlockEntity be=w.getBlockEntity(p);
            if(be!=null&&!be.isRemoved()&&!undo.containsKey(p)&&Binary.same(be.saveWithFullMetadata(),entry.getValue()))continue;
            var tag=Binary.decode(entry.getValue());
            var st=w.getBlockState(p);
            if(be==null) {
                be=BlockEntity.loadStatic(p,st,tag);
                if(be!=null) w.setBlockEntity(be);
            } else be.load(tag);
            if(be!=null) {
                be.setChanged();
                w.sendBlockUpdated(p,st,st,2);
            }
        }
        for(Body b:bodies.values()) if(!skip.contains(b.id())) b.restore(w);
        for(Body b:bodies.values()) if(b.mount()!=null && !skip.contains(b.id()) && !skip.contains(b.mount())) {
            Entity e=w.getEntity(b.id()), vehicle=w.getEntity(b.mount());
            if(e!=null && vehicle!=null && e.getVehicle()!=vehicle && bodies.containsKey(b.mount()))
                e.startRiding(vehicle,true);
        }
        for(Body b:bodies.values())if(b.mind()!=null&&!skip.contains(b.id())&&w.getEntity(b.id()) instanceof Mob mob)
            b.mind().restore(w,mob);
        for(var e:progress.entrySet())if(!skip.contains(e.getKey())&&w.getEntity(e.getKey()) instanceof ServerPlayer p)
            e.getValue().undo(p);
        if(fight!=null&&(fight.id()==null||!skip.contains(fight.id()))&&w.getDragonFight()!=null)
            ((FightTrack)w.getDragonFight()).aevum$restore(fight);
        if(sky!=null)sky.restore(w);
        if(timers!=null)timers.apply(w,0);
        var live=Agenda.read(z,true);
        if(loaded!=null)for(var queue:List.of(agenda,live)){
            for(var t:queue.blocks)if(!usable(w,t.pos()))skip.add(t.pos());
            for(var t:queue.fluids)if(!usable(w,t.pos()))skip.add(t.pos());
            for(var t:queue.events)if(!usable(w,t.pos()))skip.add(t.pos());
        }
        if(!skip.isEmpty())agenda.preserve(live,skip);
        agenda.restore(w,0);
        z.clock.ticks=time;
    }
}
