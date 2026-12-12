package dev.aevum;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stat;
import net.minecraftforge.event.entity.player.AdvancementEvent.AdvancementProgressEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Journal awards rather than resubmitting the rewards of an advancement on seek. */
public final class Progress {
    record Grant(ResourceLocation id,String criterion){}
    private final Map<Stat<?>,Integer> counters=new HashMap<>();
    private final List<Grant> grants=new ArrayList<>();
    private static Progress journal(ServerPlayer p){
        var z=Zone.get(p.level());
        if(z==null||!p.serverLevel().getServer().isSameThread()||z.restoring||z.history.isEmpty()||!z.area.contains(p))return null;
        var f=z.history.getLast();
        if(!f.bodies.containsKey(p.getUUID()))return null;
        f.bytes+=72;z.weight+=72;
        return f.progress.computeIfAbsent(p.getUUID(),key->new Progress());
    }
    public static void stat(ServerPlayer p,Stat<?> key,int before){
        var log=journal(p);
        if(log!=null)log.counters.putIfAbsent(key,before);
    }
    @SubscribeEvent public void earned(AdvancementProgressEvent event){
        if(event.getProgressType()!=AdvancementProgressEvent.ProgressType.GRANT || !(event.getEntity() instanceof ServerPlayer p))return;
        var log=journal(p);
        if(log!=null)log.grants.add(new Grant(event.getAdvancement().getId(),event.getCriterionName()));
    }
    void undo(ServerPlayer p){
        for(var change:counters.entrySet()){
            var stat=change.getKey();
            int difference=change.getValue()-p.getStats().getValue(stat);
            p.getStats().setValue(p,stat,change.getValue());
            if(difference!=0)p.getScoreboard().forAllObjectives(stat,p.getScoreboardName(),s->s.setScore(s.getScore()+difference));
        }
        if(!grants.isEmpty()){
            var server=p.serverLevel().getServer();
            for(var g:grants){
                var a=server.getAdvancements().getAdvancement(g.id());
                if(a!=null)p.getAdvancements().revoke(a,g.criterion());
            }
            if(p.connection!=null)p.getAdvancements().flushDirty(p);
        }
    }
}
