package dev.aevum.client;

import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.aevum.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.*;

/**
 * Secondary, renderer-independent track. Only visible world fragments inside
 * the sphere are retained. Each frame carries the camera's real transform and
 * a radial depth per texel. This works even after an effect's owner disappears.
 */
public final class SceneMemory {
    static ShaderInstance store,project;
    private static final Clock C=Clock.CLIENT;
    private static final int CAP=80*1024*1024;
    private static final NavigableMap<Long,Shot> past=new TreeMap<>();
    private static final ThreadPoolExecutor worker=new ThreadPoolExecutor(1,1,15,TimeUnit.SECONDS,
        new ArrayBlockingQueue<>(2),r->{Thread t=new Thread(r,"Aevum-scene-encoder");t.setDaemon(true);return t;},
        new ThreadPoolExecutor.DiscardPolicy());
    static {worker.allowCoreThreadTimeOut(true);}
    record View(Vec3 eye,Matrix4f inv,Matrix4f matrix){
        View(Vec3 eye,Matrix4f inv){this(eye,new Matrix4f(inv),new Matrix4f(inv).invert());}
    }
    record Shot(View view,byte[] encoded){}
    private static TextureTarget still,small,result;
    private static View frozen,settling;
    private static int steady;
    private static boolean same(View v,Vec3 eye,Matrix4f inv){
        return v!=null&&eye.distanceToSqr(v.eye)<1e-8&&v.inv.equals(inv,1e-5f);
    }
    // A renderer with its own terrain program may expose previously hidden
    // surfaces as a free observer turns. Retain historical overlap and seed
    // only the newly visible pixels once the new viewpoint is stationary.
    private static void extend(RenderTarget main,Vec3 eye,Matrix4f inv,Vec3 center){
        if(Terrain.drawn||C.rate!=0||same(frozen,eye,inv))return;
        if(!same(settling,eye,inv)){settling=new View(eye,inv);steady=0;return;}
        if(++steady<3)return;
        configure(store,main,inv,center);
        store.setSampler("Scene",result.getColorTextureId());
        FieldRender.drawQuad(store,still);
        frozen=settling;settling=null;
    }
    private static Shot uploaded;
    private static int generation,bytes;
    private static boolean disabled;
    private static long last=Long.MIN_VALUE;
    private static byte[] unpacked;
    private static java.nio.ByteBuffer staging;
    private static float oldRate=1;
    static synchronized int count(){return past.size();}
    static synchronized void clear(){
        generation++;worker.getQueue().clear();past.clear();bytes=0;last=Long.MIN_VALUE;
        if(still!=null)still.destroyBuffers();
        if(small!=null)small.destroyBuffers();
        if(result!=null)result.destroyBuffers();
        if(staging!=null){org.lwjgl.system.MemoryUtil.memFree(staging);staging=null;}
        still=small=result=null;frozen=settling=null;unpacked=null;uploaded=null;oldRate=1;
    }
    static synchronized void branch(long tick){
        generation++;worker.getQueue().clear();last=Long.MIN_VALUE;
        while(!past.isEmpty()&&past.lastKey()>tick)bytes-=past.pollLastEntry().getValue().encoded.length;
    }
    private static void encode(int gen,long tick,View view,byte[] data){
        Deflater def=new Deflater(1);
        byte[] buffer=new byte[data.length+8192];
        int n;
        try{def.setInput(data);def.finish();n=def.deflate(buffer);if(!def.finished())return;}
        finally{def.end();}
        synchronized(SceneMemory.class){
            if(generation!=gen)return;
            var old=past.put(tick,new Shot(view,Arrays.copyOf(buffer,n)));
            if(old!=null)bytes-=old.encoded.length;
            bytes+=n;
            while(!past.isEmpty()&&(past.size()>1200||bytes>CAP||tick-past.firstKey()>1200))
                bytes-=past.pollFirstEntry().getValue().encoded.length;
        }
    }
    private static synchronized Shot lookup(){
        var e=past.floorEntry(C.ticks);
        return e==null || C.ticks-e.getKey()>8?null:e.getValue();
    }
    private static boolean upload(Shot shot) throws DataFormatException{
        if(uploaded==shot)return true;
        var inf=new Inflater();
        try{
            inf.setInput(shot.encoded);
            if(inf.inflate(unpacked)!=unpacked.length||!inf.finished())return false;
        }finally{inf.end();}
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);RenderSystem.bindTexture(small.getColorTextureId());
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH,0);GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT,4);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS,0);GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS,0);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D,0,0,0,small.width,small.height,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,staging.clear().put(unpacked).flip());
        uploaded=shot;return true;
    }
    private static void configure(ShaderInstance shader,RenderTarget target,Matrix4f inv,Vec3 center){
        shader.setSampler("Scene",target.getColorTextureId());shader.setSampler("Depth",target.getDepthTextureId());
        shader.safeGetUniform("InvPV").set(inv);
        shader.safeGetUniform("Sphere").set((float)center.x,(float)center.y,(float)center.z,(float)C.area.radius());
    }
    private static TextureTarget target(int w,int h){
        var t=new TextureTarget(w,h,false,Minecraft.ON_OSX);t.setFilterMode(GL11.GL_LINEAR);return t;
    }
    static void present(RenderTarget main){
        if(result==null)return;
        org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_READ_FRAMEBUFFER,result.frameBufferId);
        org.lwjgl.opengl.GL30.glBindFramebuffer(org.lwjgl.opengl.GL30.GL_DRAW_FRAMEBUFFER,main.frameBufferId);
        org.lwjgl.opengl.GL30.glBlitFramebuffer(0,0,result.width,result.height,0,0,
            main.width,main.height,GL11.GL_COLOR_BUFFER_BIT,GL11.GL_NEAREST);
        main.bindWrite(true);
    }
    static int sample(RenderTarget main,Matrix4f inv,Vec3 eye,Vec3 center){
        int live=main.getColorTextureId();
        // The camera and scene now have independent 3D histories. A coarse
        // depth capture projected over them produces shimmer on thin edges.
        if(Terrain.drawn&&EyeHistory.subject())return live;
        if(C.spreading()||disabled||store==null||project==null)return live;
        if(C.area.streaming()&&(C.global()||Terrain.drawn||C.rate!=0)){
            frozen=settling=null;return live;
        }
        if(result!=null&&(main.width!=result.width||main.height!=result.height))clear();
        if(C.rate!=oldRate){oldRate=C.rate;frozen=settling=null;last=Long.MIN_VALUE;}
        if(C.rate>0){
            if(last==C.ticks||worker.getQueue().remainingCapacity()==0)return live;
            // The full viewpoint track already handles screens and hands.
            if(Replay.mode!=1 && (Replay.mode==2||center.length()<C.area.radius()))return live;
        }
        ShaderInstance prev=RenderSystem.getShader();
        try{
            RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableBlend();RenderSystem.disableCull();
            int w=main.width,h=main.height;
            if(result==null)result=target(w,h);
            if(C.rate>0){
                if(small==null){
                    double factor=Math.min(1.,Math.min(960./w,540./h));
                    small=target(Math.max(2,(int)(w*factor)),Math.max(2,(int)(h*factor)));
                    unpacked=new byte[small.width*small.height*4];
                    staging=org.lwjgl.system.MemoryUtil.memAlloc(unpacked.length);
                }
                configure(store,main,inv,center);
                FieldRender.drawQuad(store,small);uploaded=null;
                GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH,0);GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT,4);
                byte[] raw=new byte[unpacked.length];
                GL11.glReadPixels(0,0,small.width,small.height,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,staging.clear());
                staging.rewind().get(raw);
                long tick=C.ticks;last=tick;int gen=generation;View view=new View(eye,inv);
                worker.execute(()->encode(gen,tick,view,raw));return live;
            }
            View camera;TextureTarget texture;
            if(C.reversing()){
                var shot=lookup();
                if(shot==null || small==null || !upload(shot))return live;
                camera=shot.view;texture=small;
            }else{
                if(frozen==null){
                    if(still==null)still=target(w,h);
                    configure(store,main,inv,center);
                    FieldRender.drawQuad(store,still);
                    frozen=new View(eye,inv);
                }
                camera=frozen;texture=still;
            }
            Vec3 shift=eye.subtract(camera.eye);
            if(shift.length()>Math.max(6.,C.area.radius()*1.5)){
                if(C.rate==0&&!Terrain.drawn)frozen=null;
                return live;
            }
            configure(project,main,inv,center);
            project.setSampler("Past",texture.getColorTextureId());
            project.safeGetUniform("OldPV").set(camera.matrix);project.safeGetUniform("OldInv").set(camera.inv);
            project.safeGetUniform("Offset").set((float)shift.x,(float)shift.y,(float)shift.z,C.rate==0?1f:0f);
            FieldRender.drawQuad(project,result);
            extend(main,eye,inv,center);
            return result.getColorTextureId();
        } catch(Exception error) {
            disabled=true;Aevum.LOG.warn("Scene history disabled, continuing with animation tracks",error);clear();return live;
        } finally {
            main.bindWrite(true);RenderSystem.setShader(()->prev);RenderSystem.enableCull();
            RenderSystem.depthMask(true);RenderSystem.enableDepthTest();RenderSystem.defaultBlendFunc();
        }
    }
}
