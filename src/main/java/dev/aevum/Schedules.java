package dev.aevum;

import dev.aevum.mixin.ScheduleAccess;
import java.util.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.timers.*;

/** Server timers have no spatial owner. The all-dimensions field owns the
 * queue once, in the overworld. Retain callbacks by reference (a serialized
 * callback may drop a mod's data) and preserve order for equal deadlines. */
final class Schedules {
    record Entry(String id,long delay,TimerCallback<MinecraftServer> callback){}
    final List<Entry> entries;
    private static TimerQueue<MinecraftServer> queue(ServerLevel w){
        return ((ServerLevelData)w.getLevelData()).getScheduledEvents();
    }
    static Schedules read(Zone z){
        if(z.area.radius()!=Sphere.ALL || z.level!=z.level.getServer().overworld())return null;
        return new Schedules(z.level);
    }
    private Schedules(ServerLevel w){
        var source=((ScheduleAccess)queue(w)).aevum$queue();
        long time=Agenda.now(w);
        entries=source.stream().sorted(Comparator.comparing(e->e.sequentialId))
            .map(e->new Entry(e.id,e.triggerTime-time,e.callback)).toList();
    }
    void apply(ServerLevel w,int offset){
        var q=queue(w);
        if(entries.isEmpty()&&q.getEventsIds().isEmpty())return;
        for(String id:List.copyOf(q.getEventsIds()))q.remove(id);
        long base=Agenda.now(w)+offset;
        for(var e:entries)q.schedule(e.id,base+e.delay,e.callback);
    }
    static void step(Zone z,boolean hold){
        Schedules saved=read(z);
        if(saved==null||saved.entries.isEmpty())return;
        saved.apply(z.level,hold?1:-1);
        if(!hold)queue(z.level).tick(z.level.getServer(),Agenda.now(z.level));
    }
}
