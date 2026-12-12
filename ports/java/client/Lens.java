package dev.aevum.client;

import dev.aevum.*;
import dev.aevum.mixin.client.*;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.pipeline.TextureTarget;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;

/** Compose the field before the first-person pass clears world depth. */
public final class Lens {
    private static TextureTarget prior;
    private static boolean hasPrior;
    static void clear(){
        if(prior!=null){prior.destroyBuffers();prior=null;}
        hasPrior=false;
    }
    public static void render(){
        if(FieldMotion.shell()==null||!ClientTime.visibleFX()||Replay.showing()){clear();return;}
        draw();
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
        var delta=field.origin().subtract(camera.getPosition());
        var c=Clock.CLIENT;
        float front=!FieldMotion.retiring()&&c.rate==0&&c.wave>=0&&!field.global()?FieldMotion.radius(c,0):-1;
        var style=ClientTime.style;
        float mode=switch(style.style()){case SHELL->1f;case TINT->2f;default->0f;};
        var inv=pv.invert();
        var center=new Vector4f((float)delta.x,(float)delta.y,(float)delta.z,field.global()?8192f:field.radius());
        float intro=FieldMotion.elapsed();
        if(front>=0&&delta.length()<field.radius())
            intro=Math.max(0,intro-(float)(1-Math.pow(1-delta.length()/field.radius(),1/1.65))*.90f);
        double stamp=c.reversing()?EyeHistory.cursor():c.stillTime()+c.remainder+part*c.rate;
        var phase=new Vector4f(FieldMotion.opacity()*style.intensity(),intro,FieldMotion.mode(),(float)(stamp%240000)*.05f);
        var motion=new Vector4f(FieldMotion.age(),FieldMotion.previous(),front,FieldMotion.pulse());
        var info=new Vector4f(target.width,target.height,mode,0);
        int w=target.width,h=target.height;
        if(!inv.isFinite())return;
        if(mode!=0||!Optics.available("radiance")){
            clear();Optics.draw("time",null,null,inv,center,phase,motion,info);return;
        }
        boolean menu=Hologram.active!=null;
        boolean inside=field.global()||delta.length()<field.radius();
        boolean trail=!menu&&!FieldMotion.retiring()&&!ClientTime.frozen()&&(c.rate>1||c.reversing());
        if(prior==null||prior.width!=w||prior.height!=h){
            clear();prior=Optics.texture(w,h);
        }
        info.w=(inside?1:0)+(menu?2:0)+(trail&&hasPrior?4:0);
        Optics.draw("radiance",prior,null,inv,center,phase,motion,info);
        if(trail)LocalPass.copy(target,prior,false);
        hasPrior=trail;
    }
}
