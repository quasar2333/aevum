package dev.aevum;

import dev.aevum.mixin.*;
import java.util.*;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.Entity;

/** Snapshot the data parameters registered by vanilla or an installed mod,
 * including transitions back to defaults. Use each serializer's copy contract.
 * Calling set marks genuine changes dirty for the vanilla tracking channel. */
final class Tracked {
    private Tracked(){}
    static List<SynchedEntityData.DataValue<?>> save(Entity e){
        var list=e.getEntityData().getNonDefaultValues();
        return list==null?List.of():list;
    }
    static void restore(Entity e,List<SynchedEntityData.DataValue<?>> saved){
        var tracker=e.getEntityData();
        var fields=((TrackedAccess)tracker).aevum$fields();
        for(var item:fields.values()){
            var key=item.getAccessor();
            SynchedEntityData.DataValue<?> match=null;
            for(var entry:saved)if(entry.id()==key.getId()){match=entry;break;}
            if(match==null){
                if(!item.isSetToDefault())write(tracker,key,((InitialAccess)item).aevum$default());
            }else if(key.getSerializer()==match.serializer())write(tracker,key,match.value());
        }
    }
    @SuppressWarnings("unchecked")
    private static <T> void write(SynchedEntityData data,EntityDataAccessor<T> key,Object v){
        if(!Objects.equals(data.get(key),v))data.set(key,key.getSerializer().copy((T)v));
    }
}
