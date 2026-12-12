package dev.aevum.client;

import dev.aevum.*;
import dev.aevum.mixin.client.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.buffers.GpuBuffer;
import java.nio.*;
import java.util.Set;
import org.joml.*;

/** One full-resolution pass and a copy. All targets and shaders are owned by
 * the game's resource pool. No GL handles or cached views survive a reload. */
public final class Lens {
    private static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath("aevum","time");
    private static final ByteBuffer values=ByteBuffer.allocateDirect(128).order(ByteOrder.nativeOrder());
    private static boolean failed;
    public static void render(){
        if(failed||FieldMotion.shell()==null||!ClientTime.style.visible())return;
        try{draw();}catch(RuntimeException ex){
            failed=true;
            Aevum.LOG.error("Cannot render the time field on this graphics backend",ex);
        }
    }
    private static void draw(){
        var mc=Minecraft.getInstance();
        var renderer=mc.gameRenderer;
        var access=(RenderAccess)renderer;
        var target=mc.getMainRenderTarget();
        if(target.width<1||target.height<1)return;
        float part=mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        FieldMotion.sample(part);
        var field=FieldMotion.shell();
        if(field==null)return;
        var camera=renderer.getMainCamera();
        Matrix4f pv=new Matrix4f(renderer.getProjectionMatrix(access.aevum$fov(camera,part,true)))
            .rotate(new Quaternionf(camera.rotation()).conjugate());
        FieldMotion.view(pv);
        if(!FieldMotion.visible())return;
        var chain=mc.getShaderManager().getPostChain(ID,Set.of(PostChain.MAIN_TARGET_ID));
        if(chain==null)return;
        var delta=field.origin().subtract(camera.getPosition());
        var c=Clock.CLIENT;
        float front=!FieldMotion.retiring()&&c.rate==0&&c.wave>=0&&!field.global()?FieldMotion.radius(c,0):-1;
        var style=ClientTime.style;
        float mode=switch(style.style()){case SHELL->1f;case TINT->2f;default->0f;};
        var inv=pv.invert();
        var center=new Vector4f((float)delta.x,(float)delta.y,(float)delta.z,field.global()?8192f:field.radius());
        var phase=new Vector4f(FieldMotion.opacity()*style.intensity(),FieldMotion.elapsed(),FieldMotion.mode(),(float)(c.ticks%240000)*.05f);
        var motion=new Vector4f(FieldMotion.age(),FieldMotion.previous(),front,FieldMotion.pulse());
        var info=new Vector4f(target.width,target.height,mode,0);
        // Config layout: four inverse-matrix columns followed by four vec4s.
        values.clear();
        inv.get(0,values);center.get(64,values);phase.get(80,values);
        motion.get(96,values);info.get(112,values);
        var pass=((ChainAccess)chain).aevum$passes().getFirst();
        var uniforms=((PassAccess)pass).aevum$uniforms();
        var device=RenderSystem.getDevice();
        var gpu=uniforms.get("Field");
        if((gpu.usage()&GpuBuffer.USAGE_COPY_DST)==0){
            // Allocate only once per post chain. The chain closes the replacement.
            var dynamic=device.createBuffer(()->"Aevum field",GpuBuffer.USAGE_UNIFORM|GpuBuffer.USAGE_COPY_DST,128);
            uniforms.put("Field",dynamic);
            gpu.close();gpu=dynamic;
        }
        var encoder=device.createCommandEncoder();
        encoder.writeToBuffer(gpu.slice(),values);
        chain.process(target,access.aevum$pool());
    }
}
