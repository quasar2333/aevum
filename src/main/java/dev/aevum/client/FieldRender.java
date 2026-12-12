package dev.aevum.client;

import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import dev.aevum.Clock;
import java.io.IOException;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.*;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL30;

/** World depth, thin-film surface, separable light diffusion, then temporal composite. */
public final class FieldRender {
    private static ShaderInstance veil, diffusion, finish, orrery;
    private static TextureTarget lens;
    private static TextureTarget field,glowX,glowY,previous;
    private static boolean hadFrame,wasFilm;
    static void resetTrail(){hadFrame=false;}
    private static final Matrix4f inverse=new Matrix4f();
    public static void view(Matrix4f view, Matrix4f proj) {
        Terrain.drawn=false;
        if(FieldMotion.shell()!=null){
            inverse.set(proj).mul(view);
            FieldMotion.view(inverse);
            inverse.invert();
        }
    }
    static void register(RegisterShadersEvent e) throws IOException {
        e.registerShader(new ShaderInstance(e.getResourceProvider(),
            ResourceLocation.fromNamespaceAndPath("aevum","terrain"),DefaultVertexFormat.BLOCK),s->Terrain.shader=s);
        e.registerShader(post(e,"snapshot"),s->SceneMemory.store=s);
        e.registerShader(post(e,"fringe"),s->LocalPass.fringe=s);
        e.registerShader(post(e,"split"),s->LocalPass.split=s);
        e.registerShader(post(e,"project"),s->SceneMemory.project=s);
        e.registerShader(post(e,"orrery"),s->orrery=s);
        e.registerShader(post(e,"veil"),s->veil=s);
        e.registerShader(post(e,"diffusion"),s->diffusion=s);
        e.registerShader(post(e,"finish"),s->finish=s);
    }
    private static ShaderInstance post(RegisterShadersEvent e,String name) throws IOException {
        return new ShaderInstance(e.getResourceProvider(),ResourceLocation.fromNamespaceAndPath("aevum",name),
            DefaultVertexFormat.POSITION_TEX);
    }
    private static void dispose(){
        if(field!=null){field.destroyBuffers();glowX.destroyBuffers();glowY.destroyBuffers();previous.destroyBuffers();}
        field=glowX=glowY=previous=null;hadFrame=false;
    }
    static void expired(){dispose();}
    static void release(){if(!FieldMotion.retiring())dispose();hadFrame=false;LocalPass.close();Terrain.reset();if(lens!=null){lens.destroyBuffers();lens=null;}CrystalRenderer.cut=null;}
    private static TextureTarget make(int w,int h){
        var buffer=new TextureTarget(Math.max(1,w),Math.max(1,h),false,Minecraft.ON_OSX);
        buffer.setFilterMode(GL30.GL_LINEAR);
        return buffer;
    }
    static void drawQuad(ShaderInstance shader,RenderTarget to){
        to.bindWrite(true);
        RenderSystem.setShader(()->shader);
        var b=Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.POSITION_TEX);
        b.vertex(-1,-1,0).uv(0,0).endVertex();b.vertex(1,-1,0).uv(1,0).endVertex();
        b.vertex(1,1,0).uv(1,1).endVertex();b.vertex(-1,1,0).uv(0,1).endVertex();
        BufferUploader.drawWithShader(b.end());
    }
    static void crystal(){
        var matrix=CrystalRenderer.cut;
        CrystalRenderer.cut=null;
        if(matrix==null || orrery==null || !Hologram.held())return;
        var target=Minecraft.getInstance().getMainRenderTarget();
        if(lens==null||lens.width!=target.width||lens.height!=target.height){
            if(lens!=null)lens.destroyBuffers();
            lens=make(target.width,target.height);
        }

        var prev=RenderSystem.getShader();
        try{
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,target.frameBufferId);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,lens.frameBufferId);
            GL30.glBlitFramebuffer(0,0,target.width,target.height,0,0,lens.width,lens.height,GL30.GL_COLOR_BUFFER_BIT,GL30.GL_NEAREST);
            RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableBlend();RenderSystem.disableCull();
            var center=matrix.transform(new org.joml.Vector4f(0,0,0,1));
            var rim=matrix.transform(new org.joml.Vector4f(0,1,0,1));
            float t=CrystalRenderer.phase;
            float radius=Math.abs(rim.y/rim.w-center.y/center.w)*target.height*.5f;
            if(radius<1||!Float.isFinite(radius))return;
            orrery.setSampler("Scene",lens.getColorTextureId());orrery.setSampler("Face",lens.getColorTextureId());
            orrery.safeGetUniform("Pixels").set((float)target.width,(float)target.height);
            orrery.safeGetUniform("Hand").set(.5f+.5f*center.x/center.w,.5f+.5f*center.y/center.w,radius,1f);
            orrery.safeGetUniform("Motion").set(.11f,.19f,t,1f);
            orrery.safeGetUniform("Design").set(Clock.CLIENT.area==null?.3f:Clock.CLIENT.global()?1f:Math.min(1f,Clock.CLIENT.area.radius()/48f),1f,.39f,Clock.CLIENT.rate);
            drawQuad(orrery,target);
        }finally{
            target.bindWrite(true);RenderSystem.setShader(()->prev);RenderSystem.enableCull();
            RenderSystem.depthMask(true);RenderSystem.enableDepthTest();RenderSystem.defaultBlendFunc();
        }
    }
    static void dial(TextureTarget scene,int face,float mx,float my,float t,float open,float radius,float speed,float rewind) {
        var target=Minecraft.getInstance().getMainRenderTarget();
        var prev=RenderSystem.getShader();
        try{
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,target.frameBufferId);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,scene.frameBufferId);
            GL30.glBlitFramebuffer(0,0,target.width,target.height,0,0,scene.width,scene.height,GL30.GL_COLOR_BUFFER_BIT,GL30.GL_LINEAR);
            RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableBlend();RenderSystem.disableCull();
            orrery.setSampler("Scene",scene.getColorTextureId());orrery.setSampler("Face",face);
            orrery.safeGetUniform("Pixels").set((float)target.width,(float)target.height);
            orrery.safeGetUniform("Hand").set(0f,0f,0f,0f);
            orrery.safeGetUniform("Motion").set(mx,my,t,open);
            orrery.safeGetUniform("Design").set(radius,speed,rewind,Clock.CLIENT.rate);
            drawQuad(orrery,target);
        }finally{
            target.bindWrite(true);RenderSystem.setShader(()->prev);RenderSystem.enableCull();
            RenderSystem.depthMask(true);RenderSystem.enableDepthTest();RenderSystem.defaultBlendFunc();
        }
    }
    static void draw(RenderLevelStageEvent e) {
        var mc=Minecraft.getInstance();
        var target=mc.getMainRenderTarget();var clock=Clock.CLIENT;
        if(veil==null || target.getDepthTextureId()<0 || !inverse.isFinite())return;
        var sphere=FieldMotion.shell();
        if(sphere==null)return;
        boolean fading=FieldMotion.retiring();
        var v=sphere.global()?net.minecraft.world.phys.Vec3.ZERO:sphere.origin().subtract(e.getCamera().getPosition());
        if(!sphere.global()&&v.length()>sphere.radius()+mc.options.getEffectiveRenderDistance()*24)return;
        if(!fading&&LocalPass.active())LocalPass.combine(target,inverse,v);
        if(!sphere.global()&&!FieldMotion.visible()) {hadFrame=false;return;}
        int layer=fading||sphere.global()||LocalPass.active()?target.getColorTextureId():SceneMemory.sample(target,inverse,e.getCamera().getPosition(),v);
        if(!ClientTime.visibleFX()){
            if(layer!=target.getColorTextureId())SceneMemory.present(target);
            return;
        }
        veil.setSampler("Scene",layer);veil.setSampler("Depth",target.getDepthTextureId());
        veil.safeGetUniform("InvPV").set(inverse);
        veil.safeGetUniform("Sphere").set((float)v.x,(float)v.y,(float)v.z,sphere.global()?8192f:(float)sphere.radius());
        float front=!fading&&clock.rate==0&&clock.wave>=0&&!sphere.global()?FieldMotion.radius(clock,0):-1;
        veil.safeGetUniform("Motion").set(FieldMotion.age(),FieldMotion.previous(),front,FieldMotion.pulse());
        veil.safeGetUniform("Style").set(switch(ClientTime.style.style()){
            case SHELL -> 1f;
            case TINT -> 2f;
            default -> 0f;
        });
        compose(veil,e.getPartialTick(),sphere.global()||v.length()<sphere.radius(),false,false);
    }
    static void compose(ShaderInstance base,float part,boolean inside,boolean film,boolean menu) {
        var target=Minecraft.getInstance().getMainRenderTarget();
        int w=target.width,h=target.height;
        if(w<=0||h<=0||finish==null||diffusion==null)return;
        if(field==null||field.width!=w||field.height!=h) {
            dispose();
            field=make(w,h);glowX=make(w/3,h/3);glowY=make(w/3,h/3);previous=make(w/2,h/2);
        }
        var clock=Clock.CLIENT;
        float mode=FieldMotion.mode();
        float intro=FieldMotion.elapsed();
        if(clock.rate==0 && clock.wave>=0 && !film){
            double eyeRange=clock.area.origin().distanceTo(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
            if(eyeRange<clock.area.radius()){
                float lag=(float)(1-Math.pow(1-eyeRange/clock.area.radius(),1/1.65))*.90f;
                intro=Math.max(0,intro-lag);
            }
        }
        float time=(float)((ClientTime.visualTicks(part))%240000)/20f;
        var prev=RenderSystem.getShader();
        boolean fx=ClientTime.fullFX();
        float strength=ClientTime.visibleFX()?FieldMotion.opacity()*ClientTime.style.intensity():0;
        float amount=fx?strength:0;
        boolean trail=fx && !film && !FieldMotion.retiring() && !EyeHistory.subject() && (clock.reversing()||clock.rate>1);
        boolean usePrev=hadFrame && wasFilm==film;
        try{
            RenderSystem.disableDepthTest();RenderSystem.depthMask(false);RenderSystem.disableBlend();RenderSystem.disableCull();
            base.safeGetUniform("Phase").set(strength,intro,mode,time);
            base.safeGetUniform("Pixels").set((float)w,(float)h);
            drawQuad(base,field);
            if(!fx){
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,field.frameBufferId);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,target.frameBufferId);
                GL30.glBlitFramebuffer(0,0,w,h,0,0,w,h,GL30.GL_COLOR_BUFFER_BIT,GL30.GL_NEAREST);
                hadFrame=false;
                return;
            }
            diffusion.setSampler("InputTex",field.getColorTextureId());
            diffusion.safeGetUniform("Direction").set(2.5f/w,0f);
            drawQuad(diffusion,glowX);
            diffusion.setSampler("InputTex",glowX.getColorTextureId());
            diffusion.safeGetUniform("Direction").set(0f,2.5f/h);
            drawQuad(diffusion,glowY);
            finish.setSampler("Source",field.getColorTextureId());
            finish.setSampler("Light",glowY.getColorTextureId());
            finish.setSampler("Previous",previous.getColorTextureId());
            finish.safeGetUniform("Phase").set(FieldMotion.previous(),intro,mode,time);
            finish.safeGetUniform("Pixels").set((float)w,(float)h);
            finish.safeGetUniform("Look").set(inside?1f:0f,menu?1f:0f,amount,trail&&usePrev&&!menu?1f:0f);
            drawQuad(finish,target);
            if(trail){
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER,target.frameBufferId);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER,previous.frameBufferId);
                GL30.glBlitFramebuffer(0,0,w,h,0,0,previous.width,previous.height,GL30.GL_COLOR_BUFFER_BIT,GL30.GL_LINEAR);
            }
            hadFrame=trail;wasFilm=film;
        }finally{
            target.bindWrite(true);RenderSystem.setShader(()->prev);RenderSystem.enableCull();
            RenderSystem.depthMask(true);RenderSystem.enableDepthTest();RenderSystem.defaultBlendFunc();
        }
    }

}
