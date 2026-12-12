package dev.aevum;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/**
 * Optional integration for custom render clocks and out-of-band transfers.
 * Query on the owning game thread. The caller retains its original payload
 * in entity or block entity save data, not in this API.
 */
public final class TimeAccess {
    private TimeAccess(){}
    public static double visualTime(Level level,double x,double y,double z,float partial) {
        var clock=Clock.get(level);
        if(clock==null||!clock.area.contains(x,y,z))return level.getGameTime()+partial;
        if(clock.locked())return clock.stillTime()+partial*Math.min(0,clock.rate);
        return clock.ticks+clock.remainder+partial*clock.rate;
    }
    public static float rate(Level level,BlockPos pos){
        var c=Clock.get(level);
        return c!=null&&c.area.contains(pos)?c.rate:1;
    }
    public static boolean writable(Level level,BlockPos pos){
        var c=Clock.get(level);
        return (c==null||!c.skip(pos))&&!Zone.restoring(level);
    }
    /** Call on the server before mutating cached item/fluid/energy handlers.
     * If false leave both handlers untouched and retry on a later tick. */
    public static boolean transfer(ServerLevel level,BlockPos from,BlockPos to,Runnable transaction){
        if(!level.getServer().isSameThread())throw new IllegalStateException("Server thread required");
        if(!writable(level,from)||!writable(level,to))return false;
        var z=Zone.get(level);
        if(z!=null)Boundary.link(z,from.immutable(),to.immutable(),z.area.contains(from),z.area.contains(to));
        Boundary.during(from,transaction);
        return true;
    }
    public static boolean transfer(Entity entity,BlockPos container,Runnable transaction){
        if(!(entity.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return false;
        if(!writable(w,entity.blockPosition())||!writable(w,container))return false;
        Boundary.handle(entity,container);
        Boundary.during(container,transaction);
        return true;
    }
}
