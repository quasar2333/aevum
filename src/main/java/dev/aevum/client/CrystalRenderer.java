package dev.aevum.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Axis;
import dev.aevum.*;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraftforge.client.event.RenderHandEvent;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** The handheld projector and its enlarged image use one optical shader.
 * Batched item renders also have a view-independent metal and glass mesh. */
public final class CrystalRenderer extends BlockEntityWithoutLevelRenderer {
    private static final ResourceLocation WHITE=ResourceLocation.fromNamespaceAndPath("aevum","crystal_light");
    static boolean loaded;
    static Matrix4f cut;
    static float phase;
    private static final int MILK=0xf2fbff,PEARL=0xb1ddfe,BLUE=0x416080;
    static final float TAU=(float)(Math.PI*2);
    public CrystalRenderer(){super(Minecraft.getInstance().getBlockEntityRenderDispatcher(),Minecraft.getInstance().getEntityModels());}
    static void hand(RenderHandEvent e){
        if(!e.getItemStack().is(Aevum.DIAL.get()))return;
        var player=Minecraft.getInstance().player;
        if(player==null)return;
        boolean right=(e.getHand()==net.minecraft.world.InteractionHand.MAIN_HAND)==(player.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT);
        int side=right?1:-1;
        e.setCanceled(true);
        float t=(Util.getMillis()%600000)/1000f;
        float f=Hologram.openAmount();
        float scale=.197f-.067f*f;
        PoseStack m=e.getPoseStack();
        m.pushPose();
        m.translate(side*(.55+.245*f),-.241-.141*f-.58*e.getEquipProgress()+Math.sin(t*1.7)*.010,-.90);
        m.scale(scale,scale,scale);
        cut=new Matrix4f(RenderSystem.getProjectionMatrix()).mul(m.last().pose());
        phase=t;
        m.popPose();
    }
    @Override public void renderByItem(ItemStack stack,ItemDisplayContext mode,PoseStack m,MultiBufferSource out,int light,int overlay){
        if(!loaded){
            var tex=new DynamicTexture(2,2,true);tex.getPixels().fillRect(0,0,2,2,-1);tex.upload();
            Minecraft.getInstance().getTextureManager().register(WHITE,tex);loaded=true;
        }
        var v=out.getBuffer(RenderType.entityTranslucentEmissive(WHITE,false));
        float t=(Util.getMillis()%600000)/1000f;
        m.pushPose();
        m.translate(.5,.5+Math.sin(t*1.75)*.012,.5);
        m.scale(.435f,.435f,.435f);
        int tint=Clock.CLIENT.area==null?PEARL:ClientTime.color();
        int rings=mode==ItemDisplayContext.GUI?12:18;
        for(int j=0;j<rings;j++){
            float lat0=(j/(float)rings-.5f)*TAU*.5f,lat1=lat0+TAU/(2*rings);
            for(int i=0;i<rings*2;i++){
                float a=i*TAU/(2*rings)+t*.31f,b=a+TAU/(2*rings);
                float gleam=(float)Math.max(0,Math.cos(a*2+lat0*5+t*.47f));
                int col=gleam>.91f?MILK:j>rings/2?PEARL:tint;
                int opacity=45+(int)(gleam*gleam*61);
                sphere(m,v,a,lat0,col,opacity);sphere(m,v,b,lat0,col,opacity);
                sphere(m,v,b,lat1,col,opacity);sphere(m,v,a,lat1,col,opacity);
            }
        }
        ring(m,v,.99f,.055f,6,9,t*.09f,120,BLUE);
        ring(m,v,1.054f,.015f,6,9,t*.09f,64,MILK);
        ring(m,v,.92f,.027f,33,14,-t*.14f,72,MILK);
        ring(m,v,.82f,.021f,-48,26+t*17,t*.21f,64,PEARL);
        ring(m,v,.73f,.036f,65,-32+t*14,-t*.19f,64,MILK);
        ring(m,v,.60f,.015f,-72,54,t*.17f,48,tint);
        m.popPose();
    }
    private static void ring(PoseStack m,VertexConsumer v,float r,float size,float pitch,float yaw,float spin,int count,int color){
        m.pushPose();m.mulPose(Axis.YP.rotationDegrees(yaw));m.mulPose(Axis.XP.rotationDegrees(pitch));
        for(int j=0;j<count;j++){
            float a=j*TAU/count+spin,b=a+TAU/count;
            int col=j%8==0?MILK:color;
            ribbon(m,v,a,b,r-size,r+size,0,0,col,225);
            ribbon(m,v,a,b,r+size,r+size,-.018f,.018f,PEARL,204);
            if(count==120 && j%2==0)ribbon(m,v,a,a+.019f,r-size*.21f,r+size+(j%10==0?.054f:0),.024f,.024f,MILK,255);
        }
        m.popPose();
    }
    private static void sphere(PoseStack m,VertexConsumer v,float a,float lat,int color,int alpha){
        float r=.49f*(float)Math.cos(lat);
        vertex(m,v,(float)Math.cos(a)*r,(float)Math.sin(lat)*.49f,(float)Math.sin(a)*r,color,alpha);
    }
    private static void ribbon(PoseStack m,VertexConsumer v,float a,float b,float r,float s,float z,float h,int col,int alpha){
        float ax=(float)Math.cos(a),ay=(float)Math.sin(a),bx=(float)Math.cos(b),by=(float)Math.sin(b);
        vertex(m,v,ax*r,ay*r,z,col,alpha);vertex(m,v,ax*s,ay*s,h,col,alpha);
        vertex(m,v,bx*s,by*s,h,col,alpha);vertex(m,v,bx*r,by*r,z,col,alpha);
    }
    private static void vertex(PoseStack m,VertexConsumer v,float x,float y,float z,int c,int alpha){
        v.vertex(m.last().pose(),x,y,z).color(c>>16&255,c>>8&255,c&255,alpha)
            .uv(.5f,.5f).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
            .normal(m.last().normal(),0,1,0).endVertex();
    }
}
