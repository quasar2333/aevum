package dev.aevum.client;

import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.aevum.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Evaluate the same camera twice. The client still runs one world tick.
 * The saved local colour is used only where the depth ray hits the field. */
public final class LocalPass {
    private static final Clock c=Clock.CLIENT;
    private static final Set<TextureAtlas> atlases=Collections.newSetFromMap(new WeakHashMap<>());
    private static final NavigableMap<Long,Lighting> history=new TreeMap<>();
    private static boolean inside,failed,firstPerson;
    private static int serial,exposure,generation,mode;
    private static TextureTarget inner;
    private static float seconds;
    private static int frame;
    private static Lighting local;
    private static long last=Long.MIN_VALUE;
    private static Object pipeline;
    public static void pulse(Object current){pipeline=current;}
    private static void releaseHistory(){
        if(pipeline!=null)TemporalBuffers.clear();
        pipeline=null;last=Long.MIN_VALUE;local=null;
    }
    private static Runnable relight,restore;
    private record Lighting(long day,float rain,float storm,float seconds,int frame){}
    public static int serial(){return serial;}
    public static int exposure(){return exposure;}
    public static int generation(){return generation;}
    public static int mode(){return mode;}
    public static boolean inside(){return inside;}
    public static boolean eyePass(){return firstPerson;}
    // Vanilla draws fire and held objects after both world passes. Keep
    // their animated textures on the wearer's clock until the hand flush.
    public static void beginEye(){
        var player=Minecraft.getInstance().player;
        if(!active()||c.rate==1||firstPerson||player==null||!c.area.contains(player))return;
        firstPerson=true;
        try{animate(1);}
        catch(RuntimeException e){endEye();throw e;}
    }
    public static void endEye(){
        if(firstPerson){firstPerson=false;animate(2);}
    }
    public static boolean active(){return c.area!=null&&!c.global()&&!failed;}
    public static void track(TextureAtlas a){if(mode==0)atlases.add(a);}
    public static float seconds(float raw){if(inside)return local.seconds;seconds=raw;return raw;}
    public static int frame(int raw){if(inside)return local.frame;frame=raw;return raw;}
    public static void lights(Runnable before,Runnable after){relight=before;restore=after;}
    static void clear(){
        endEye();++generation;history.clear();releaseHistory();Lens.clear();Optics.reset();relight=restore=null;failed=false;
        if(inner!=null){inner.destroyBuffers();inner=null;}
    }
    static void branch(long key){history.tailMap(key,false).clear();}
    private static void animate(int phase){
        mode=phase;
        try{for(var atlas:atlases)atlas.cycleAnimationFrames();}
        finally{mode=0;}
    }
    static void copy(RenderTarget from,RenderTarget to,boolean depth){
        if(depth)to.copyDepthFrom(from);
        var encoder=RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(from.getColorTexture(),to.getColorTexture(),0,0,0,0,0,from.width,from.height);
    }
    // Sample discrete simulation ticks and interpolate continuous clock
    // uniforms without blending two unrelated render frames or camera poses.
    private static Lighting exposureAt(long key){
        var lo=history.floorEntry(key);
        if(lo==null)return history.firstEntry().getValue();
        var a=lo.getValue();
        if(!c.reversing())return a;
        double cursor=EyeHistory.cursor();
        lo=history.floorEntry((long)Math.floor(cursor));
        if(lo==null)return history.firstEntry().getValue();
        a=lo.getValue();
        var hi=history.higherEntry(lo.getKey());
        if(hi==null||hi.getKey()-lo.getKey()>2)return a;
        var b=hi.getValue();
        float f=(float)((cursor-lo.getKey())/(hi.getKey()-lo.getKey()));
        float dt=b.seconds-a.seconds;
        if(dt< -1800)dt+=3600;
        if(dt<0||dt>.5f)return a;
        return new Lighting(a.day,a.rain+(b.rain-a.rain)*f,a.storm+(b.storm-a.storm)*f,
            (a.seconds+dt*f)%3600,f<.5f?a.frame:b.frame);
    }
    public static void draw(net.minecraft.client.renderer.LevelRenderer renderer,Runnable render){
        endEye();++exposure;++serial;
        var mc=Minecraft.getInstance();
        var w=mc.level;
        if(w==null||inside||c.area==null||failed||!Optics.available("local")){render.run();return;}
        // Extracted sky state
        if(c.global()){render.run();return;}
        var eye=mc.gameRenderer.getMainCamera().getPosition();
        var d=c.area.origin().subtract(eye);
        var key=c.stillTime();
        if(history.isEmpty()||c.rate==1){
            local=new Lighting(w.getDayTime(),w.getRainLevel(1),w.getThunderLevel(1),seconds,frame);
        }else if(c.locked())local=exposureAt(key);
        else{
            long dt=last==Long.MIN_VALUE?0:Math.max(0,key-last);
            local=new Lighting(local.day+dt,w.getRainLevel(1),w.getThunderLevel(1),
                (local.seconds+dt*.05f)%3600,(int)((local.frame+dt)%720720));
        }
        last=key;
        if(!c.locked()||history.isEmpty()){
            history.putIfAbsent(key,local);
            while(history.size()>Zone.MAX_FRAMES+1)history.pollFirstEntry();
        }
        if(c.rate==1||c.area.reach()<=0||Replay.showing()||d.length()>c.area.radius()+mc.options.getEffectiveRenderDistance()*24){
            render.run();return;
        }

        var screen=Optics.main();
        boolean ready=false;
        if(screen.width<=0||screen.height<=0){render.run();return;}
        try{
            if(inner==null||inner.width!=screen.width||inner.height!=screen.height){
                if(inner!=null)inner.destroyBuffers();
                inner=Optics.scene(screen.width,screen.height);
            }
            inside=true;
            Clock.viewTick=key;Clock.viewDay=local.day;Clock.viewRain=local.rain;Clock.viewThunder=local.storm;
            Clock.viewThread=Thread.currentThread();
            if(pipeline!=null){
                TemporalBuffers.view(eye,Lens.projection(),new Matrix4f());
                TemporalBuffers.enter(pipeline);
            }
            animate(1);
            if(relight!=null)relight.run();
            // Draw the local sky
            render.run();
            copy(screen,inner,true);
            ready=true;
        }catch(RuntimeException ex){
            failed=true;
            Aevum.LOG.error("Aevum local render pass failed",ex);
        }finally{
            inside=false;Clock.viewThread=null;++serial;
            if(pipeline!=null)TemporalBuffers.leave();
            try{animate(2);}finally{if(restore!=null)restore.run();}
        }
        render.run();
        if(ready){
            Matrix4f inv=Lens.projection();
            if(!inv.isFinite())return;
            Optics.draw("local",inner,null,inv.invert(),new Vector4f((float)d.x,(float)d.y,(float)d.z,(float)c.area.reach()),
                new Vector4f(),new Vector4f(),new Vector4f(screen.width,screen.height,0,0));
        }
    }
}
