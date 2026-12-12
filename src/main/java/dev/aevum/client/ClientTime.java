package dev.aevum.client;

import dev.aevum.*;
import dev.aevum.api.Visuals;
import dev.aevum.mixin.LivingAccess;
import java.io.IOException;
import java.util.*;
import net.minecraft.Util;
import net.minecraft.client.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(value=Dist.CLIENT,modid="aevum",bus=Mod.EventBusSubscriber.Bus.MOD)
public final class ClientTime {
    static final KeyMapping PANEL=new KeyMapping("key.aevum.panel",GLFW.GLFW_KEY_V,"key.categories.aevum");
    static final KeyMapping PAUSE=new KeyMapping("key.aevum.pause",GLFW.GLFW_KEY_B,"key.categories.aevum");
    static final KeyMapping BACK=new KeyMapping("key.aevum.back",GLFW.GLFW_KEY_N,"key.categories.aevum");
    static final Clock C=Clock.CLIENT;
    static ClientLevel world;
    static int frames, remaining, cuts;
    static boolean effects=true;
    static Visuals style=Visuals.FULL;
    static boolean visibleFX(){return effects&&style.visible();}
    static boolean fullFX(){return visibleFX()&&style.style()==Visuals.Style.FULL;}
    public static long atlasTime;
    public static long atlasOffset;

    @SubscribeEvent public static void setup(FMLClientSetupEvent e){
        e.enqueueWork(()->{
            Clock.animations=VisualState::tick;
            Network.stateSink=ClientTime::receive;
            Network.poseSink=ClientTime::pose;
            MinecraftForge.EVENT_BUS.register(new Hooks());
        });
    }
    @SubscribeEvent public static void keys(RegisterKeyMappingsEvent e) {
        e.register(PANEL);e.register(PAUSE);e.register(BACK);
    }
    @SubscribeEvent public static void shaders(RegisterShadersEvent e) throws IOException {
        FieldRender.register(e);
        Replay.register(e);
    }
    @SubscribeEvent public static void stitch(TextureStitchEvent.Post e) {
        if(e.getAtlas().location().equals(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS)) {
            atlasTime=0;atlasOffset=-C.ticks;
            AtlasClock.reset();Terrain.reset();
        }
    }
    static void reset(){reset(false);}
    static void reset(boolean dissolve){
        if(dissolve&&visibleFX()&&C.area!=null)FieldMotion.retire(C.area,C.rate);
        else FieldMotion.clear();
        Hologram.hide();C.area=null;C.wave=-1;C.free=null;C.steps=1;C.rate=1;C.remainder=0;frames=remaining=cuts=0;
        ParticleMemory.clear();EffectTrack.clear();ModelHistory.clear();VisualState.clear();RenderClock.clear();EyeHistory.clear();
        FieldRender.release();
        Terrain.clearLighting();SceneMemory.clear();
        Replay.clear();
    }
    static void receive(Network.State s) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.level==null || !mc.level.dimension().location().equals(s.dim())) return;
        if(world!=mc.level){reset();world=mc.level;}
        if(s.radius()==0){if(C.area!=null)reset(true);return;}
        if(!style.equals(s.visuals()))FieldRender.resetTrail();
        style=s.visuals();
        Sphere next=new Sphere(s.center(),s.radius());
        boolean fresh=C.area==null||!C.area.center().equals(next.center())||next.radius()!=C.area.radius();
        if(fresh) {atlasOffset=atlasTime-s.time();ParticleMemory.clear();EffectTrack.clear();ModelHistory.clear();VisualState.clear();RenderClock.clear();EyeHistory.clear();}
        if(fresh || s.rate()!=C.rate) {
            FieldMotion.change(fresh,C.rate,s.rate(),s.wave());
            if(mc.player!=null&&style.sound()) {
                var sound=s.rate()<0?SoundEvents.AMETHYST_BLOCK_RESONATE:SoundEvents.AMETHYST_BLOCK_CHIME;
                mc.player.playSound(sound,.5f,s.rate()==0?.55f:s.rate()<0?.8f:1.3f);
            }
        }
        if(fresh || s.history()==0 && frames>0 && s.rate()>0) {ParticleMemory.clear();EffectTrack.clear();ModelHistory.clear();VisualState.clear();RenderClock.clear();EyeHistory.clear();Replay.clear();Terrain.clearLighting();SceneMemory.clear();}
        if(C.reversing() && s.rate()>=0) {EffectTrack.branch(s.time());VisualState.branch(s.time());RenderClock.branch(s.time());EyeHistory.branch(s.time());ModelHistory.branch(s.time());SceneMemory.branch(s.time());}
        if(!C.reversing()&&s.rate()<0)EffectTrack.startReverse(s.time());
        Replay.sync(s.rate()<0,s.time());
        frames=s.history();remaining=s.remaining();cuts=s.cuts();
        C.wave=s.wave();C.area=next.at(C.wave);C.free=s.free();C.rate=s.rate();
        C.ticks=s.time();C.remainder=s.partial();
        if(fresh){RenderClock.clear();EyeHistory.clear();}
        if(C.locked()) C.steps=0;
        if(C.global())mc.level.setGameTime(C.ticks);
    }
    static void pose(Network.Pose p) {
        var mc=Minecraft.getInstance();
        if(mc.level==null || mc.level!=world) return;
        Entity e=mc.level.getEntity(p.id());
        if(e==null||C.observer(e)) return;
        double x=e.getX(),y=e.getY(),z=e.getZ();
        float yaw=e.getYRot(),pitch=e.getXRot();
        e.moveTo(p.x(),p.y(),p.z(),p.yaw(),p.pitch());
        e.setOldPosAndRot(); e.tickCount=p.age();
        if(C.reversing() && e.distanceToSqr(x,y,z)<64){
            e.xo=e.xOld=x;e.yo=e.yOld=y;e.zo=e.zOld=z;e.xRotO=pitch;
            e.yRotO=p.yaw()+net.minecraft.util.Mth.wrapDegrees(yaw-p.yaw());
        }
        p.motion().apply(e);
        if(e instanceof dev.aevum.mixin.client.ItemAccess item)item.aevum$itemAge(p.itemAge());
        if(e instanceof LivingEntity l) {
            ((LivingAccess)l).aevum$lerp(0);((LivingAccess)l).aevum$headLerp(0);
            l.yHeadRotO=C.reversing()?l.yHeadRot:p.head();l.yHeadRot=p.head();
            l.yBodyRotO=C.reversing()?l.yBodyRot:p.body();l.yBodyRot=p.body();
            l.oAttackAnim=l.attackAnim=p.swing();l.hurtTime=p.hurt();l.deathTime=p.death();
        }
    }
    public static boolean frozen(){
        var p=Minecraft.getInstance().player;
        return p!=null && C.locked() && C.includes(p);
    }
    public static float partial(float partial) {
        if(C.locked())return 1f;
        if(C.rate>=1)return partial;
        return (float)Math.min(1,C.remainder+partial*C.rate);
    }
    public static double visualTicks(float partial) {
        if(C.reversing())return EyeHistory.cursor()+atlasOffset;
        return C.stillTime()+atlasOffset+C.remainder+partial*C.rate;
    }
    static void command(String args) {
        Minecraft mc=Minecraft.getInstance();
        if(mc.player!=null) mc.player.connection.sendCommand("aevum "+args);
    }
    static String name(){
        if(C.rate==0) return "静止";
        if(C.rate<0) return "倒流";
        if(C.rate==1) return "记录";
        return C.rate<1?"减速":"加速";
    }
    static int color() {
        if(C.rate==0)return 0xFFF6D680;
        if(C.rate<0)return 0xFFE2A8FF;
        if(C.rate>1)return 0xFFFF966F;
        return 0xFF7EEBDD;
    }
    static String fmt(float value){return String.format(Locale.ROOT,"%.1f",value);}
    public static class Hooks {
        @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.HIGHEST) public void tick(TickEvent.ClientTickEvent e) {
            Minecraft mc=Minecraft.getInstance();
            if(e.phase==TickEvent.Phase.START) {
                if(world!=mc.level){reset();world=mc.level;}
                if(world!=null&&!mc.isPaused())FieldMotion.tick();
                if(world!=null && !mc.isPaused() && C.area!=null) {
                    EyeHistory.advance();
                    int n=C.advance();
                    C.ticks+=n;
                }
            } else if(mc.player!=null && mc.screen==null) {
                if(PANEL.consumeClick()) Hologram.toggle();
                if(Hologram.active!=null&&!Hologram.held())Hologram.hide();
                while(PAUSE.consumeClick()) command(C.area==null?"anchor 12":C.locked()?"play":"stop");
                while(BACK.consumeClick()) command("rewind 5 1");
            }
        }
        @SubscribeEvent public void lock(InputEvent.InteractionKeyMappingTriggered e){
            if(e.isUseItem() && Hologram.held() && Minecraft.getInstance().screen==null){
                e.setCanceled(true);e.setSwingHand(false);Minecraft.getInstance().options.keyUse.setDown(false);Hologram.toggle();return;
            }
            if(frozen()||Hologram.active!=null){e.setCanceled(true);e.setSwingHand(false);}
        }
        @SubscribeEvent public void input(InputEvent.MouseButton.Pre e){Hologram.input(e);}
        @SubscribeEvent public void scroll(InputEvent.MouseScrollingEvent e){Hologram.scroll(e);}
        // The boss fog in an End fight otherwise masks every block beyond
        // 96 m, including the entire island for an exterior observer. Keep
        // water, darkness, blindness and other mods' fog overrides intact.
        @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOW)
        public void outside(ViewportEvent.RenderFog e){
            var mc=Minecraft.getInstance();
            if(C.area==null||C.global()||C.area.radius()<96||mc.level==null||mc.player==null
                ||mc.level.dimension()!=net.minecraft.world.level.Level.END||!C.observer(mc.player)
                ||e.getType()!=net.minecraft.world.level.material.FogType.NONE||!mc.gui.getBossOverlay().shouldCreateWorldFog()
                ||mc.player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS)
                ||mc.player.hasEffect(net.minecraft.world.effect.MobEffects.DARKNESS))return;
            float limit=mc.options.getEffectiveRenderDistance()*16f;
            if(Math.abs(e.getFarPlaneDistance()-Math.min(192f,limit)*.5f)>.05f
                ||Math.abs(e.getNearPlaneDistance()-limit*.05f)>.05f)return;
            double distance=e.getCamera().getPosition().distanceTo(C.area.origin());
            float f=(float)net.minecraft.util.Mth.clamp((distance-C.area.radius()+12)/12,0.,1.);
            f=f*f*(3-2*f);
            if(f<=0)return;
            boolean sky=e.getMode()==net.minecraft.client.renderer.FogRenderer.FogMode.FOG_SKY;
            e.setNearPlaneDistance(net.minecraft.util.Mth.lerp(f,e.getNearPlaneDistance(),sky?0:limit-64f));
            e.setFarPlaneDistance(net.minecraft.util.Mth.lerp(f,e.getFarPlaneDistance(),limit));
            e.setCanceled(true);
        }
        @SubscribeEvent public void hand(RenderHandEvent e){CrystalRenderer.hand(e);}
        @SubscribeEvent public void key(InputEvent.Key e){
            if(Hologram.active!=null && e.getAction()==GLFW.GLFW_PRESS && !PANEL.matches(e.getKey(),e.getScanCode()))
                Hologram.active.keyPressed(e.getKey(),e.getScanCode(),e.getModifiers());
        }
        @SubscribeEvent public void noMenu(ScreenEvent.Opening e){
            if(Hologram.active!=null){
                if(e.getNewScreen() instanceof net.minecraft.client.gui.screens.PauseScreen)e.setCanceled(true);
                Hologram.hide();
            }
            if(frozen() && e.getNewScreen() instanceof AbstractContainerScreen<?>) e.setCanceled(true);
        }
        @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST) public void scene(RenderLevelStageEvent e) {
            if(e.getStage()==RenderLevelStageEvent.Stage.AFTER_LEVEL && FieldMotion.shell()!=null && !Replay.showing()
                && (effects||LocalPass.active()||(!Terrain.drawn&&!C.global())))
                FieldRender.draw(e);
        }
        @SubscribeEvent public void hud(RenderGuiEvent.Post e) {
            e.getGuiGraphics().flush();FieldRender.crystal();
            Minecraft mc=Minecraft.getInstance();
            if(Hologram.active!=null){
                Hologram.project(e.getGuiGraphics(),mc.getFrameTime());return;
            }
            if(!Hologram.held()||C.area==null||mc.options.hideGui||mc.screen!=null||mc.options.renderDebug) return;
            Engraving.hud(e.getGuiGraphics());
        }
    }
}
