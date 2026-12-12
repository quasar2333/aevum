package dev.aevum.mixin;

import dev.aevum.FightTrack;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.boss.enderdragon.*;
import net.minecraft.world.level.dimension.end.*;
import org.spongepowered.asm.mixin.*;

@Mixin(EndDragonFight.class)
abstract class FightMix implements FightTrack {
    @Shadow @Final private BlockPos origin;
    @Shadow @Final private ServerLevel level;
    @Shadow @Final private ServerBossEvent dragonEvent;
    @Shadow @Final private ObjectArrayList<Integer> gateways;
    @Shadow private int ticksSinceDragonSeen;
    @Shadow private int crystalsAlive;
    @Shadow private int ticksSinceCrystalsScanned;
    @Shadow private boolean dragonKilled;
    @Shadow private boolean previouslyKilled;
    @Shadow private UUID dragonUUID;
    @Shadow private boolean needsStateScanning;
    @Shadow private BlockPos portalLocation;
    @Shadow private DragonRespawnAnimation respawnStage;
    @Shadow private int respawnTime;
    @Shadow private List<EndCrystal> respawnCrystals;
    public BlockPos aevum$origin(){return origin;}
    public State aevum$capture(){
        var ids=new ArrayList<UUID>();
        if(respawnCrystals!=null)for(var e:respawnCrystals)ids.add(e.getUUID());
        return new State(dragonUUID,dragonKilled,previouslyKilled,needsStateScanning,portalLocation,
            List.copyOf(gateways),ticksSinceDragonSeen,crystalsAlive,ticksSinceCrystalsScanned,
            respawnStage,respawnTime,ids,dragonEvent.isVisible(),dragonEvent.getProgress(),dragonEvent.getName().copy());
    }
    public void aevum$restore(State s){
        dragonUUID=s.id();dragonKilled=s.dead();previouslyKilled=s.previous();needsStateScanning=s.scan();
        portalLocation=s.portal();gateways.clear();gateways.addAll(s.gateways());
        crystalsAlive=s.count();ticksSinceDragonSeen=s.seen();ticksSinceCrystalsScanned=s.scanned();
        respawnStage=s.phase();respawnTime=s.respawn();respawnCrystals=null;
        if(!s.crystals().isEmpty()){
            respawnCrystals=new ArrayList<>();
            for(var id:s.crystals())if(level.getEntity(id) instanceof EndCrystal c)respawnCrystals.add(c);
            if(respawnCrystals.size()!=s.crystals().size()){respawnCrystals=null;respawnStage=null;respawnTime=0;}
        }
        dragonEvent.setName(s.name());dragonEvent.setProgress(s.progress());dragonEvent.setVisible(s.shown());
        if(dragonUUID!=null&&level.getEntity(dragonUUID) instanceof EnderDragon d){
            d.setDragonFight((EndDragonFight)(Object)this);
            d.setFightOrigin(origin);
        }
    }
}
