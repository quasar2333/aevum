package dev.aevum;

import com.mojang.logging.LogUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.*;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("aevum")
public final class Aevum {
    public static final Logger LOG=LogUtils.getLogger();
    public static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,"aevum");
    public static final RegistryObject<Item> DIAL=ITEMS.register("chronometer",Chronometer::new);
    public Aevum() {
        var bus=FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener(Aevum::creative);
        Network.init();
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new Boundary());
        MinecraftForge.EVENT_BUS.register(new Progress());
    }
    static void creative(net.minecraftforge.event.BuildCreativeModeTabContentsEvent event){
        if(event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES)event.accept(DIAL.get());
    }
    @SubscribeEvent public void commands(net.minecraftforge.event.RegisterCommandsEvent event){Controls.register(event.getDispatcher());}
    @SubscribeEvent public void unload(LevelEvent.Unload event){
        if(event.getLevel() instanceof ServerLevel w) Zone.forget(w);
    }
    @SubscribeEvent public void join(EntityJoinLevelEvent event){
        if(event.getLevel() instanceof ServerLevel w && w.getServer().isSameThread()) {
            Zone z=Zone.get(w);
            if(z!=null&&!event.loadedFromDisk()) z.born(event.getEntity());
        }
    }
    @SubscribeEvent public void spawn(net.minecraftforge.event.entity.living.MobSpawnEvent.PositionCheck event){
        if(event.getLevel() instanceof ServerLevel w){
            var c=Clock.get(w);
            if(c!=null&&c.locked()&&c.area.contains(event.getX(),event.getY(),event.getZ()))
                event.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
        }
    }
    @SubscribeEvent public void hurt(LivingAttackEvent event){
        var e=event.getEntity();
        var c=Clock.get(e.level());
        if(c!=null && c.locked() && c.includes(e)) event.setCanceled(true);
    }
    @SubscribeEvent public void use(PlayerInteractEvent event){
        if(!event.isCancelable()) return;
        Clock c=Clock.get(event.getLevel());
        if(c!=null && c.locked() && (c.includes(event.getEntity())||c.area.contains(event.getPos()))) event.setCanceled(true);
    }
}
