package dev.aevum;

import dev.aevum.mixin.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.pathfinder.*;

/** Runtime references are stored as IDs, never retained world objects.
 * Restore these links only after every entity in the frame exists again. */
record Mind(UUID target,UUID attack,Activity activity,boolean aggressive,int idle,
            Path path,double speed,boolean pending,int age,int last,BlockPos destination) {
    private static UUID id(LivingEntity e){return e==null?null:e.getUUID();}
    static Mind capture(Mob mob){
        var nav=mob.getNavigation();
        var state=(NavAccess)nav;
        var brain=mob.getBrain();
        var memory=brain.getMemoryInternal(MemoryModuleType.ATTACK_TARGET);
        return new Mind(id(mob.getTarget()),memory==null?null:id(memory.orElse(null)),
            brain.getActiveNonCoreActivity().orElse(null),mob.isAggressive(),mob.getNoActionTime(),
            copy(nav.getPath()),state.aevum$speed(),state.aevum$recompute(),state.aevum$age(),state.aevum$last(),nav.getTargetPos());
    }
    private static Path copy(Path path){
        if(path==null)return null;
        var nodes=new ArrayList<Node>();
        for(int i=0;i<path.getNodeCount();i++){
            Node n=path.getNode(i);
            var v=new Node(n.x,n.y,n.z);
            v.type=n.type;v.costMalus=n.costMalus;v.walkedDistance=n.walkedDistance;
            nodes.add(v);
        }
        var result=new Path(nodes,path.getTarget(),path.canReach());
        result.setNextNodeIndex(path.getNextNodeIndex());
        return result;
    }
    int weight(){return 128+(path==null?0:96+path.getNodeCount()*120);}
    private static LivingEntity find(ServerLevel w,UUID id){
        return id!=null&&w.getEntity(id) instanceof LivingEntity e&&e.isAlive()?e:null;
    }
    void restore(ServerLevel w,Mob mob){
        ((FocusAccess)mob).aevum$target(find(w,target));
        mob.setAggressive(aggressive);mob.setNoActionTime(idle);
        var brain=mob.getBrain();
        var follow=find(w,attack);
        if(follow!=null)brain.setMemory(MemoryModuleType.ATTACK_TARGET,follow);
        else brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        if(activity!=null&&!brain.isActive(activity))brain.setActiveActivityIfPossible(activity);
        var nav=mob.getNavigation();
        var state=(NavAccess)nav;
        state.aevum$path(path);state.aevum$destination(destination);nav.setSpeedModifier(speed);
        state.aevum$recompute(pending);state.aevum$age(age);state.aevum$last(last);
        if(path!=null&&!path.isDone()){
            var n=path.getNextEntityPos(mob);
            mob.getMoveControl().setWantedPosition(n.x,n.y,n.z,speed);
        }else if(mob.getMoveControl().hasWanted()){
            mob.getMoveControl().setWantedPosition(mob.getX(),mob.getY(),mob.getZ(),0);
        }
    }
}
