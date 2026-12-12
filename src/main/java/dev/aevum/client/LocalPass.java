package dev.aevum.client;

import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.aevum.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.renderer.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;

/** Two evaluations of the live world with a shared camera. No old view or
 * screen-space reprojection is involved. Only the render thread sees the
 * alternate clock. Never tick the level, player, or network a second time. */
public final class LocalPass {
    private static final Clock C=Clock.CLIENT;
    private static final boolean enabled=!Boolean.getBoolean("aevum.disableShaderPass");
    private static final boolean trace=Boolean.getBoolean("aevum.traceShaderPass");
    static ShaderInstance split,fringe;
    private static TextureTarget inner,mixed,neighbors;
    private static boolean seen,active,inside,ready;
    private static int serial,draws,exposure;
    private static float localSeconds,liveSeconds;
    private static int localFrame,liveFrame;
    private static long day,tick,last=Long.MIN_VALUE;
    public interface SkyClock {int aevum$skyTick(int value);}
    private record Time(long day,long tick,float partial,float seconds,int frame,int sky,float rain,float thunder){}
    private static boolean initial;
    static boolean initial(){return initial;}
    private static final NavigableMap<Long,Time> history=new TreeMap<>();
    private static Time chosen;
    private static Object pipeline;
    public static void pulse(Object current){
        pipeline=current;seen=true;
    }
    public static boolean inside(){return inside;}
    public static boolean active(){return active;}
    static String readout(){return chosen+" outside="+liveSeconds+" frame="+liveFrame;}
    public static int exposure(){return exposure;}
    public static int serial(){return serial;}
    public static float seconds(float raw){
        if(inside)return localSeconds;
        liveSeconds=raw;return raw;
    }
    public static int frame(int raw){
        if(inside)return localFrame;
        liveFrame=raw;return raw;
    }
    static void clear(){
        TemporalBuffers.clear();history.clear();last=Long.MIN_VALUE;chosen=null;ready=false;active=false;
    }
    static void branch(long t){history.tailMap(t,false).clear();last=Long.MIN_VALUE;}
    static void close(){
        clear();pipeline=null;seen=false;
        if(inner!=null)inner.destroyBuffers();
        if(mixed!=null)mixed.destroyBuffers();
        if(neighbors!=null)neighbors.destroyBuffers();
        inner=mixed=neighbors=null;
    }
    // Neighboring shader clocks are actual exposures. Interpolate continuous
    // uniforms on their wrapping intervals and leave frame IDs discrete.
    private static Time exposureAt(double cursor){
        var lo=history.floorEntry((long)Math.floor(cursor));
        if(lo==null)return history.firstEntry().getValue();
        Time a=lo.getValue();
        var hi=history.higherEntry(lo.getKey());
        if(hi==null||hi.getKey()-lo.getKey()>2)return a;
        Time b=hi.getValue();
        double f=(cursor-lo.getKey())/(hi.getKey()-lo.getKey());
        double delta=b.seconds-a.seconds;
        if(delta < -1800)delta+=3600;
        if(delta<0||delta>.5)return a;
        int frames=b.frame-a.frame;
        if(frames< -360360)frames+=720720;
        int frame=(a.frame+(int)Math.round(Math.max(0,frames)*f))%720720;
        double advance=f*(b.tick-a.tick+b.partial-a.partial)+a.partial;
        int shift=(int)Math.floor(advance);
        if(shift<0||shift>2)return a;
        float q=(float)(advance-shift);
        return new Time(a.day+(b.day>a.day?shift:0),a.tick+shift,q,
            (float)((a.seconds+delta*f)%3600),frame,a.sky+shift,
            (float)(a.rain+f*(b.rain-a.rain)),(float)(a.thunder+f*(b.thunder-a.thunder)));
    }
    private static void select(float partial){
        var level=Minecraft.getInstance().level;
        long key=C.stillTime();
        initial=!history.containsKey(key);
        if(C.rate==1||history.isEmpty()){
            chosen=new Time(level.getDayTime(),level.getGameTime(),partial,liveSeconds,liveFrame,
                Minecraft.getInstance().levelRenderer.getTicks(),level.getRainLevel(partial),level.getThunderLevel(partial));
        }else if(C.locked()){
            if(C.reversing())chosen=exposureAt(EyeHistory.cursor());
            else{
                var e=history.floorEntry(key);
                chosen=(e==null?history.firstEntry():e).getValue();
            }
        }else{
            long steps=last==Long.MIN_VALUE?0:Math.max(0,key-last);
            float q=(float)Math.min(1,C.remainder+partial*Math.min(1,C.rate));
            chosen=new Time(chosen.day+steps,chosen.tick+steps,q,
                (float)((chosen.seconds+(steps+q-chosen.partial)*.05+3600)%3600),(chosen.frame+(int)steps)%720720,
                chosen.sky+(int)steps,level.getRainLevel(partial),level.getThunderLevel(partial));
        }
        if(!C.locked()||history.isEmpty()){
            // More than one render or clock correction can share a simulation tick.
            // Keep the first complete exposure; later camera draws cannot overwrite it.
            history.putIfAbsent(key,chosen);
            while(history.size()>Zone.MAX_FRAMES+1)history.pollFirstEntry();
        }
        last=key;day=chosen.day;tick=chosen.tick;localSeconds=chosen.seconds;localFrame=chosen.frame;
    }
    public static void before(PoseStack pose,float partial,long nanos,boolean outline,Camera camera,
                              GameRenderer renderer,LightTexture lights,Matrix4f projection){
        if(inside)return;
        ++serial;++exposure;
        ready=false;
        active=seen&&enabled&&fringe!=null&&split!=null&&C.area!=null&&!C.global();
        if(!seen)pipeline=null;
        seen=false;
        if(!active || C.rate==1)TemporalBuffers.clear();
        if(!active)return;
        var mc=Minecraft.getInstance();
        var target=mc.getMainRenderTarget();
        if(target.width<1||target.height<1||target.getDepthTextureId()<0)return;
        select(partial);
        Terrain.recordLight(C);
        if(C.rate==1 || !FieldMotion.visible() || C.area.reach()<=0 || Replay.showing()
            || C.area.origin().distanceTo(camera.getPosition())>C.area.radius()+mc.options.getEffectiveRenderDistance()*24)return;
        if(inner==null||inner.width!=target.width||inner.height!=target.height){
            if(inner!=null){inner.destroyBuffers();mixed.destroyBuffers();neighbors.destroyBuffers();}
            neighbors=new TextureTarget(Math.max(1,target.width/16),Math.max(1,target.height/16),false,Minecraft.ON_OSX);
            neighbors.setFilterMode(GL30.GL_LINEAR);
            inner=new TextureTarget(target.width,target.height,true,Minecraft.ON_OSX);
            mixed=new TextureTarget(target.width,target.height,false,Minecraft.ON_OSX);
            target.bindWrite(true);
        }
        var copy=new PoseStack();
        copy.last().pose().set(pose.last().pose());copy.last().normal().set(pose.last().normal());
        mc.getProfiler().push("aevum_local_world");
        long worldDay=mc.level.getDayTime();
        int sky=((SkyClock)mc.levelRenderer).aevum$skyTick(chosen.sky);
        inside=true;Clock.viewDay=day;Clock.viewTick=tick;
        Clock.viewRain=chosen.rain;Clock.viewThunder=chosen.thunder;Clock.viewThread=Thread.currentThread();
        try{
            TemporalBuffers.view(camera.getPosition(),pose.last().pose(),projection);
            TemporalBuffers.enter(pipeline);
            AtlasClock.present(true);
            mc.levelRenderer.renderLevel(copy,chosen.partial,nanos,outline,camera,renderer,lights,new Matrix4f(projection));
            copy(target,inner,GL30.GL_COLOR_BUFFER_BIT|GL30.GL_DEPTH_BUFFER_BIT);
            ready=true;
            if(trace&&++draws%20==1)Aevum.LOG.info("Aevum dual t={} day={}/{} frame={}/{} time={}/{} n={} sprites={}",
                C.stillTime(),day,worldDay,localFrame,liveFrame,localSeconds,liveSeconds,history.size(),AtlasClock.count());
        }finally{
            Clock.viewThread=null;inside=false;++serial;
            ((SkyClock)mc.levelRenderer).aevum$skyTick(sky);
            TemporalBuffers.leave();
            AtlasClock.present(false);
            target.bindWrite(true);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL30.GL_LEQUAL);
            RenderSystem.colorMask(true,true,true,true);
            RenderSystem.enableCull();RenderSystem.disableBlend();
            RenderSystem.activeTexture(GL30.GL_TEXTURE0);
            RenderSystem.clear(GL30.GL_DEPTH_BUFFER_BIT,Minecraft.ON_OSX);
            renderer.resetProjectionMatrix(projection);
            mc.getProfiler().pop();
        }
    }
    private static void copy(RenderTarget src,RenderTarget dst,int bits){
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,src.frameBufferId);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,dst.frameBufferId);
        GL30.glBlitFramebuffer(0,0,src.width,src.height,0,0,dst.width,dst.height,bits,GL30.GL_NEAREST);
    }
    static void combine(RenderTarget main,Matrix4f inverse,Vec3 v){
        if(C.rate==1&&chosen!=null){
            chosen=new Time(chosen.day,chosen.tick,chosen.partial,liveSeconds,liveFrame,chosen.sky,chosen.rain,chosen.thunder);
            if(initial){
                history.put(C.stillTime(),chosen);
                AtlasClock.expose(C.stillTime());
            }
        }
        if(!ready||inside)return;
        ready=false;
        var prev=RenderSystem.getShader();
        try{
            RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableBlend();RenderSystem.disableCull();
            float radius=FieldMotion.radius(C,net.minecraft.Util.getMillis());
            fringe.setSampler("LocalDepth",inner.getDepthTextureId());
            fringe.safeGetUniform("InvPV").set(inverse);
            fringe.safeGetUniform("Sphere").set((float)v.x,(float)v.y,(float)v.z,radius);
            FieldRender.drawQuad(fringe,neighbors);
            split.setSampler("Fringe",neighbors.getColorTextureId());
            split.setSampler("Scene",main.getColorTextureId());
            split.setSampler("Depth",main.getDepthTextureId());
            split.setSampler("LocalScene",inner.getColorTextureId());
            split.setSampler("LocalDepth",inner.getDepthTextureId());
            split.safeGetUniform("InvPV").set(inverse);
            split.safeGetUniform("Sphere").set((float)v.x,(float)v.y,(float)v.z,FieldMotion.radius(C,net.minecraft.Util.getMillis()));
            FieldRender.drawQuad(split,mixed);
            copy(mixed,main,GL30.GL_COLOR_BUFFER_BIT);
        }finally{
            main.bindWrite(true);RenderSystem.setShader(()->prev);RenderSystem.enableCull();
            RenderSystem.depthMask(true);RenderSystem.enableDepthTest();RenderSystem.defaultBlendFunc();
        }
    }
}
