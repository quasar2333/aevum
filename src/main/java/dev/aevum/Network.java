package dev.aevum;

import dev.aevum.api.Visuals;

import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraftforge.network.*;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Network {
    private static final SimpleChannel CHANNEL=NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath("aevum","clock"),()->"4","4"::equals,"4"::equals);
    public static Consumer<State> stateSink=s->{};
    public static Consumer<Pose> poseSink=p->{};
    static void init() {
        CHANNEL.messageBuilder(State.class,0,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(State::write).decoder(State::read)
            .consumerMainThread((m,c)->stateSink.accept(m)).add();
        CHANNEL.messageBuilder(Pose.class,1,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Pose::write).decoder(Pose::read)
            .consumerMainThread((m,c)->poseSink.accept(m)).add();
    }
    public record State(ResourceLocation dim, BlockPos center,int radius,float rate,long time,
                        float partial,int history,int remaining,int cuts,UUID free,int wave,Visuals visuals) {
        void write(FriendlyByteBuf b) {
            b.writeResourceLocation(dim); b.writeBlockPos(center); b.writeVarInt(radius); b.writeFloat(rate);
            b.writeLong(time); b.writeFloat(partial); b.writeVarInt(history); b.writeVarInt(remaining);
            b.writeVarInt(cuts); b.writeInt(wave); b.writeBoolean(free!=null); if(free!=null)b.writeUUID(free);
            b.writeEnum(visuals.style());b.writeFloat(visuals.intensity());b.writeBoolean(visuals.sound());
        }
        static State read(FriendlyByteBuf b) {
            return readState(b);
        }
        private static State readState(FriendlyByteBuf b){
            var dim=b.readResourceLocation();var center=b.readBlockPos();int radius=b.readVarInt();
            float rate=b.readFloat();long time=b.readLong();float part=b.readFloat();
            int count=b.readVarInt(),remaining=b.readVarInt(),cuts=b.readVarInt(),wave=b.readInt();
            return new State(dim,center,radius,rate,time,part,count,remaining,cuts,b.readBoolean()?b.readUUID():null,wave,
                new Visuals(b.readEnum(Visuals.Style.class),b.readFloat(),b.readBoolean()));
        }
    }
    public record Pose(int id, double x,double y,double z,float yaw,float pitch,float head,float body,
                       int age,float swing,int hurt,int death,int itemAge,MotionTrack motion) {
        Pose(Entity e) {
            this(e.getId(),e.getX(),e.getY(),e.getZ(),e.getYRot(),e.getXRot(),e.getYHeadRot(),
                 e instanceof LivingEntity l?l.yBodyRot:e.getYRot(),e.tickCount,
                 e instanceof LivingEntity l?l.attackAnim:0,e instanceof LivingEntity l?l.hurtTime:0,
                 e instanceof LivingEntity l?l.deathTime:0,e instanceof net.minecraft.world.entity.item.ItemEntity i?i.getAge():0,MotionTrack.capture(e));
        }
        void write(FriendlyByteBuf b) {
            b.writeVarInt(id);b.writeDouble(x);b.writeDouble(y);b.writeDouble(z);
            b.writeFloat(yaw);b.writeFloat(pitch);b.writeFloat(head);b.writeFloat(body);
            b.writeVarInt(age);b.writeFloat(swing);b.writeVarInt(hurt);b.writeVarInt(death);b.writeVarInt(itemAge);motion.write(b);
        }
        static Pose read(FriendlyByteBuf b) {
            return new Pose(b.readVarInt(),b.readDouble(),b.readDouble(),b.readDouble(),b.readFloat(),
                b.readFloat(),b.readFloat(),b.readFloat(),b.readVarInt(),b.readFloat(),b.readVarInt(),b.readVarInt(),b.readVarInt(),MotionTrack.read(b));
        }
    }
    static void sync(Zone z) {
        if(z.level.players().isEmpty())return;
        Clock c=z.clock;
        if(c.global()){
            var sky=Sky.read(z.level);
            for(var p:z.level.players())if(p.connection!=null){
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTimePacket(
                    c.ticks,sky.day(),z.level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)));
                if(c.reversing()){
                    p.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(
                        net.minecraft.network.protocol.game.ClientboundGameEventPacket.RAIN_LEVEL_CHANGE,sky.rain()));
                    p.connection.send(new net.minecraft.network.protocol.game.ClientboundGameEventPacket(
                        net.minecraft.network.protocol.game.ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE,sky.rain()>0?sky.thunder()/sky.rain():0));
                }
            }
        }
        CHANNEL.send(PacketDistributor.DIMENSION.with(z.level::dimension),new State(z.level.dimension().location(),
            z.area.center(),z.area.radius(),c.rate,c.ticks,(float)c.remainder,z.available(),z.remaining,z.boundaryCuts,c.free,c.wave,z.visuals()));
    }
    static void clear(ServerLevel w) {
        if(!w.players().isEmpty()) CHANNEL.send(PacketDistributor.DIMENSION.with(w::dimension),
            new State(w.dimension().location(),BlockPos.ZERO,0,1,0,0,0,0,0,null,-1,Visuals.NONE));
    }
    static void arrived(Zone z,Sphere prior){
        if(z.level.players().isEmpty())return;
        for(Entity e:Frame.members(z))if(z.clock.includes(e)&&!prior.contains(e))
            CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->e),new Pose(e));
    }
    static void poses(Zone z) {
        if(z.level.players().isEmpty())return;
        for(Entity e:Frame.members(z)) if(z.clock.includes(e))CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->e),new Pose(e));
    }
}
