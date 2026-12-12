package dev.aevum.client;

import com.mojang.blaze3d.vertex.*;
import dev.aevum.Clock;
import net.minecraft.client.renderer.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import org.joml.Matrix4f;

public final class Glass {
    public interface Key {void aevum$crystal(ItemDisplayContext mode);}
    private static final ResourceLocation WHITE=ResourceLocation.fromNamespaceAndPath("aevum","textures/misc/light.png");
    private static final int MILK=0xf2fbff,PEARL=0xb1ddfe,BLUE=0x416080;
    private static final float TAU=(float)(Math.PI*2);
    public static void render(ItemDisplayContext mode,PoseStack m,MultiBufferSource buffer){
        var type=RenderType.entityTranslucentEmissive(WHITE);
        float time=(System.nanoTime()%600000000000L)*1e-9f;
        draw(mode,m,buffer.getBuffer(type),time);
    }
    private static void draw(ItemDisplayContext mode,PoseStack m,VertexConsumer v,float t){
        m.pushPose();
        float size=.96f;
        switch(mode){
            case GROUND -> {size=.64f;m.translate(0f,.1875f,0f);}
            case THIRD_PERSON_RIGHT_HAND,THIRD_PERSON_LEFT_HAND -> {size=.72f;m.translate(0f,.375f,-.125f);}
            case GUI -> {size=.97f;m.mulPose(new Matrix4f().rotationXYZ(.17453f,.31416f,0f));}
            default -> {}
        }
        m.translate(0f,(float)Math.sin(t*1.75)*.012f*size,0f);
        size*=.435f;m.scale(size,size,size);
        // Original geometry
        v.addVertex(m.last().pose(),x,y,z).setColor(c>>16&255,c>>8&255,c&255,alpha)
            .setUv(.5f,.5f).setOverlay(655360).setLight(15728880).setNormal(m.last(),0,1,0);
    }
}
