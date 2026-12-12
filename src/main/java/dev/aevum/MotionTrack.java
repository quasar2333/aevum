package dev.aevum;

import dev.aevum.mixin.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.boss.enderdragon.*;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.nbt.CompoundTag;

/** Renderer inputs not persisted by Entity.saveWithoutId or vanilla movement packets.
 * Applied on server and every tracking client, independent of the camera track. */
public record MotionTrack(float walk,float speed,float previous,float health,int counter,float[] shape) {
    private static final float[] NONE={};
    public static MotionTrack read(FriendlyByteBuf b){
        float walk=b.readFloat(),speed=b.readFloat(),prev=b.readFloat(),hp=b.readFloat();
        int clock=b.readVarInt(),n=b.readUnsignedByte();
        float[] a=n==0?NONE:new float[n];
        for(int i=0;i<n;i++)a[i]=b.readFloat();
        return new MotionTrack(walk,speed,prev,hp,clock,a);
    }
    public void write(FriendlyByteBuf b){
        b.writeFloat(walk);b.writeFloat(speed);b.writeFloat(previous);b.writeFloat(health);
        b.writeVarInt(counter);b.writeByte(shape.length);
        for(float f:shape)b.writeFloat(f);
    }
    static MotionTrack capture(Entity e){
        int t=0;float[] a=NONE;
        if(e instanceof EnderDragon d){
            t=d.dragonDeathTime;
            a=new float[197+3*d.getSubEntities().length];
            a[0]=d.flapTime;a[1]=d.oFlapTime;a[2]=d.posPointer;a[3]=d.yRotA;a[4]=d.inWall?1:0;
            int k=5;
            for(double[] sample:d.positions)for(double f:sample)a[k++]=(float)f;
            for(var part:d.getSubEntities()){
                a[k++]=(float)(part.getX()-d.getX());a[k++]=(float)(part.getY()-d.getY());a[k++]=(float)(part.getZ()-d.getZ());
            }
        }else if(e instanceof EndCrystal c)t=c.time;
        else if(e instanceof PrimedTnt bomb)t=bomb.getFuse();
        else if(e instanceof WitherBoss w){
            t=w.getInvulnerableTicks();
            a=new float[]{w.getHeadXRot(0),w.getHeadYRot(0),w.getHeadXRot(1),w.getHeadYRot(1)};
        }
        if(e instanceof LivingEntity l){
            var anim=l.walkAnimation;
            return new MotionTrack(anim.position(),anim.speed(),anim.speed(0),l.getHealth(),t,a);
        }
        return new MotionTrack(0,0,0,0,t,a);
    }
    static void saveInternal(Entity e,CompoundTag tag){
        if(e instanceof EnderDragon d){
            tag.putLong("AeOrigin",d.getFightOrigin().asLong());
            if(d.nearestCrystal!=null)tag.putUUID("AeFocus",d.nearestCrystal.getUUID());
        }else if(e instanceof WitherAccess a){
            tag.putIntArray("AeNext",a.aevum$next());tag.putIntArray("AeIdle",a.aevum$idle());
            tag.putInt("AeDelay",a.aevum$delay());
        }
    }
    static void loadInternal(Entity e,CompoundTag tag){
        if(e instanceof EnderDragon d){
            d.setFightOrigin(net.minecraft.core.BlockPos.of(tag.getLong("AeOrigin")));
            d.nearestCrystal=tag.hasUUID("AeFocus")&&((net.minecraft.server.level.ServerLevel)e.level())
                .getEntity(tag.getUUID("AeFocus")) instanceof EndCrystal c?c:null;
        }else if(e instanceof WitherAccess a){
            System.arraycopy(tag.getIntArray("AeNext"),0,a.aevum$next(),0,2);
            System.arraycopy(tag.getIntArray("AeIdle"),0,a.aevum$idle(),0,2);
            a.aevum$delay(tag.getInt("AeDelay"));
        }
    }
    public void apply(Entity e){
        if(e instanceof LivingEntity l){
            var anim=(WalkAccess)l.walkAnimation;
            anim.aevum$position(walk);anim.aevum$speed(speed);anim.aevum$old(previous);
            if(e.level().isClientSide)l.setHealth(health);
        }
        if(e instanceof EnderDragon d && shape.length==197+3*d.getSubEntities().length){
            d.dragonDeathTime=counter;d.flapTime=shape[0];d.oFlapTime=shape[1];
            d.posPointer=(int)shape[2];d.yRotA=shape[3];d.inWall=shape[4]!=0;
            int k=5;
            for(double[] sample:d.positions)for(int j=0;j<3;j++)sample[j]=shape[k++];
            for(var part:d.getSubEntities()){
                part.setPos(d.getX()+shape[k++],d.getY()+shape[k++],d.getZ()+shape[k++]);
                part.setOldPosAndRot();
            }
        }else if(e instanceof EndCrystal c)c.time=counter;
        else if(e instanceof PrimedTnt bomb)bomb.setFuse(counter);
        else if(e instanceof WitherBoss w && shape.length==4){
            w.setInvulnerableTicks(counter);
            var a=(WitherAccess)w;
            for(int j=0;j<2;j++){a.aevum$x()[j]=shape[2*j];a.aevum$y()[j]=shape[2*j+1];}
            if(!e.level().isClientSide)a.aevum$bar().setProgress(counter>0?1-counter/220f:health/w.getMaxHealth());
        }
    }
}
