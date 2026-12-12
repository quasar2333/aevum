package dev.aevum;

import dev.aevum.mixin.LivingAccess;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;

/** One row per UUID. Passengers are independent rows to avoid double spawning. */
record Body(UUID id, EntityType<?> type, UUID mount, int age, int immunity, Vec3 motion,
            byte[] data, PlayerState player,Mind mind, net.minecraft.core.BlockPos block, MotionTrack visual,
            List<net.minecraft.network.syncher.SynchedEntityData.DataValue<?>> fields) {
    static Body capture(Entity e) {
        var tag=e.saveWithoutId(new CompoundTag());
        tag.remove("Passengers");
        tag.remove("RootVehicle");
        if(e instanceof LivingEntity living) {
            tag.putFloat("AeHead",living.yHeadRot);
            tag.putFloat("AeBody",living.yBodyRot);
            tag.putInt("AeSwing",living.swingTime);
            tag.putBoolean("AeSwinging",living.swinging);
            tag.putFloat("AeAttack",living.attackAnim);
            tag.putInt("AeHurt",living.hurtTime);
            if(living.isUsingItem()){
                tag.putInt("AeUseTime",living.getUseItemRemainingTicks());
                tag.putBoolean("AeOffhand",living.getUsedItemHand()==InteractionHand.OFF_HAND);
            }
        }
        MotionTrack.saveInternal(e,tag);
        if(e instanceof ServerPlayer p)tag.putInt("AeXPDelay",p.takeXpDelay);
        return new Body(e.getUUID(),e.getType(),e.isPassenger()?e.getVehicle().getUUID():null,
            e.tickCount,e.invulnerableTime,e.getDeltaMovement(),Binary.encode(tag),
            e instanceof ServerPlayer p?PlayerState.save(p):null,e instanceof Mob m?Mind.capture(m):null,e.blockPosition().immutable(),MotionTrack.capture(e),Tracked.save(e));
    }
    long weight() {return 400L+visual.shape().length*4L+fields.size()*64L+data.length+(mind==null?0:mind.weight())+(player==null?0:player.weight());}
    Entity restore(ServerLevel w) {
        Entity e=w.getEntity(id);
        boolean spawn=e==null;
        if(spawn) {
            if(player!=null) return null;
            e=type.create(w);
            if(e==null) return null;
        }
        if(e.getType()!=type) return null;
        if(e.isPassenger()&&!Objects.equals(e.getVehicle().getUUID(),mount)) e.stopRiding();
        CompoundTag tag=Binary.decode(data);
        if(e instanceof LivingEntity l) {
            if(l.isUsingItem()) l.stopUsingItem();
            for(var effect:List.copyOf(l.getActiveEffectsMap().keySet())) l.removeEffect(effect);
            ((LivingAccess)l).aevum$dead(visual.health()<=0);
        }
        boolean recipes=e instanceof ServerPlayer p && PlayerState.before(p,tag);
        if(!tag.contains("CustomName")) e.setCustomName(null);
        if(!tag.contains("Tags")) e.getTags().clear();
        if(!tag.contains("ForgeData")) tag.put("ForgeData",new CompoundTag());
        boolean free=e instanceof ServerPlayer&&Zone.get(w).clock.observer(e);
        if(free){
            var current=e.saveWithoutId(new CompoundTag());
            for(String key:List.of("Pos","Rotation","Motion","FallDistance","OnGround","abilities"))
                if(current.contains(key))tag.put(key,current.get(key));
        }
        e.load(tag);
        Tracked.restore(e,fields);
        visual.apply(e);
        MotionTrack.loadInternal(e,tag);
        if(e instanceof ServerPlayer p)p.takeXpDelay=tag.getInt("AeXPDelay");
        if(!free)e.setDeltaMovement(motion);
        e.tickCount=age;
        e.invulnerableTime=immunity;
        e.hasImpulse=true;
        if(e instanceof LivingEntity l) {
            l.yBodyRotO=l.yBodyRot=tag.getFloat("AeBody");
            l.yHeadRotO=l.yHeadRot=tag.getFloat("AeHead");
            l.swingTime=tag.getInt("AeSwing");
            l.swinging=tag.getBoolean("AeSwinging");
            l.oAttackAnim=l.attackAnim=tag.getFloat("AeAttack");
            l.hurtTime=tag.getInt("AeHurt");
            if(tag.contains("AeUseTime")) {
                l.startUsingItem(tag.getBoolean("AeOffhand")?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);
                ((LivingAccess)l).aevum$useTime(tag.getInt("AeUseTime"));
            }
        }
        if(spawn && !w.addFreshEntity(e)) return null;
        if(player!=null && e instanceof ServerPlayer p) player.after(p,recipes);
        return e;
    }
}
