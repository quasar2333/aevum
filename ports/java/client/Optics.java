package dev.aevum.client;

import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.resource.ResourceHandle;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.buffers.GpuBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import dev.aevum.mixin.client.*;
import dev.aevum.*;
import java.nio.*;
import java.util.*;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Native frame graph attachments. A mod-owned surface is imported for one
 * invocation only. No resource manager entry can outlive the render target. */
public final class Optics {
    private static final ResourceLocation AUX=id("face"), NEXT=id("adjacent");
    private static final ByteBuffer values=ByteBuffer.allocateDirect(128).order(ByteOrder.nativeOrder());
    private static final Set<String> broken=new HashSet<>();
    private static ResourceLocation id(String path){return ResourceLocation.fromNamespaceAndPath("aevum",path);}
    static RenderTarget main(){return Minecraft.getInstance().getMainRenderTarget();}
    static TextureTarget texture(int w,int h){return new TextureTarget("Aevum",w,h,false);}
    static TextureTarget scene(int w,int h){return new TextureTarget("Aevum local scene",w,h,true);}
    static void upload(RenderTarget dst,NativeImage pixels){
        var encoder=RenderSystem.getDevice().createCommandEncoder();
        encoder.writeToTexture(dst.getColorTexture(),pixels);
    }
    public static final class Surface implements AutoCloseable {
        final TextureTarget target;
        final NativeImage pixels;
        Surface(int w,int h){
            pixels=new NativeImage(w,h,false);
            target=texture(w,h);
        }
        void write(int[] argb){
            int w=pixels.getWidth(),h=pixels.getHeight();
            for(int j=0,k=0;j<h;j++)for(int i=0;i<w;i++,k++)pixels.setPixel(i,j,argb[k]);
            upload(target,pixels);
        }
        void film(byte[] bgr){
            int w=pixels.getWidth(),h=pixels.getHeight();
            if(bgr.length!=w*h*3)throw new IllegalArgumentException("Film size changed");
            for(int j=0,k=0;j<h;j++)for(int i=0;i<w;i++,k+=3)
                pixels.setPixel(i,j,0xff000000|((bgr[k+2]&255)<<16)|((bgr[k+1]&255)<<8)|(bgr[k]&255));
            upload(target,pixels);
        }
        @Override public void close(){pixels.close();target.destroyBuffers();}
    }
    private static final class Attachments implements PostChain.TargetBundle {
        final Map<ResourceLocation,ResourceHandle<RenderTarget>> targets=new HashMap<>();
        public void replace(ResourceLocation name,ResourceHandle<RenderTarget> handle){targets.put(name,handle);}
        public ResourceHandle<RenderTarget> get(ResourceLocation name){return targets.get(name);}
    }
    static boolean available(String path){return !broken.contains(path);}
    static void draw(String path,RenderTarget aux,RenderTarget next,Matrix4f inv,Vector4f center,
                     Vector4f phase,Vector4f motion,Vector4f info){
        if(broken.contains(path))return;
        try {
            var mc=Minecraft.getInstance();
            var target=main();
            if(target.width<1||target.height<1)return;
            var graph=new FrameGraphBuilder();
            var bindings=new Attachments();
            bindings.replace(PostChain.MAIN_TARGET_ID,graph.importExternal("aevum/main",target));
            if(aux!=null)bindings.replace(AUX,graph.importExternal("aevum/aux",aux));
            if(next!=null)bindings.replace(NEXT,graph.importExternal("aevum/next",next));
            var chain=mc.getShaderManager().getPostChain(id(path),Set.copyOf(bindings.targets.keySet()));
            if(chain==null)throw new IllegalStateException("Missing post effect "+path);
            // Uniform adapter
            values.clear();
            inv.get(0,values);center.get(64,values);phase.get(80,values);motion.get(96,values);info.get(112,values);
            for(var pass:((ChainAccess)chain).aevum$passes()){
                var uniforms=((PassAccess)pass).aevum$uniforms();
                var gpu=uniforms.get("Field");
                if(gpu==null)continue;
                var device=RenderSystem.getDevice();
                if((gpu.usage()&GpuBuffer.USAGE_COPY_DST)==0){
                    var dynamic=device.createBuffer(()->"Aevum optics",GpuBuffer.USAGE_UNIFORM|GpuBuffer.USAGE_COPY_DST,128);
                    uniforms.put("Field",dynamic);
                    gpu.close();gpu=dynamic;
                }
                var encoder=device.createCommandEncoder();
                encoder.writeToBuffer(gpu.slice(),values.duplicate());
            }
            chain.addToFrame(graph,target.width,target.height,bindings);
            // Execute once
            graph.execute(((RenderAccess)mc.gameRenderer).aevum$pool());
        } catch(RuntimeException ex){
            broken.add(path);Aevum.LOG.error("Aevum post effect failed: "+path,ex);
        }
    }
    static void project(RenderTarget face,Vector4f hand,Vector4f design,Vector4f motion){
        var screen=main();
        draw(face==null?"hand":"dial",face,null,new Matrix4f(),hand,design,motion,new Vector4f(screen.width,screen.height,0,0));
    }
    static void film(Surface a,Surface b,float fraction,double cursor,float x,float y,float amount){
        var screen=main();
        draw("film",a.target,b.target,new Matrix4f(),new Vector4f((float)(cursor%12000)/20,x,y,amount),
            new Vector4f(amount,FieldMotion.elapsed(),FieldMotion.mode(),FieldMotion.pulse()),
            new Vector4f(fraction,a.target.width,a.target.height,0),new Vector4f(screen.width,screen.height,0,0));
    }
    static void reset(){broken.clear();Engraving.reset();}
}
