"""Adapt the shared sphere and six engraved rings to the current item renderer."""
from sdk import root

def mesh(p,f,edit,patch,template):
    src=(root.parent/'src/main/java/dev/aevum/client/CrystalRenderer.java').read_text()
    geometry=src[src.index('        int tint='):src.index('        v.vertex(')]
    geometry=geometry.replace('m.mulPose(Axis.YP.rotationDegrees(yaw));m.mulPose(Axis.XP.rotationDegrees(pitch));',
        'm.mulPose(new Matrix4f().rotationY((float)Math.toRadians(yaw)).rotateX((float)Math.toRadians(pitch)));')
    template('client/Glass')
    edit('client/Glass','        // Original geometry',geometry.rstrip())
    if f>=61:
        edit('client/Glass','ResourceLocation','Identifier','RenderType.entity','net.minecraft.client.renderer.rendertype.RenderTypes.entity')
    if f==53:
        template('mixin/client/DirectCrystal')
    else:
        template('mixin/client/ItemProjection')
        template('mixin/client/CrystalKey')
        if f==54:edit('mixin/client/CrystalKey','Level level','boolean left,Level level')
        if f>=59:
            edit('mixin/client/CrystalKey','LivingEntity','ItemOwner')
            edit('mixin/client/ItemProjection','method="render"', 'method="submit"',
                 'MultiBufferSource buffer,int light,int overlay,','SubmitNodeCollector buffer,int light,int overlay,int outline,')
            edit('client/Glass','MultiBufferSource buffer','SubmitNodeCollector buffer',
                 'draw(mode,m,buffer.getBuffer(type),time);','''buffer.order(0).submitCustomGeometry(m,type,(pose,vertices)->{
            var stack=new PoseStack();
            stack.mulPose(pose.pose());
            draw(mode,stack,vertices,time);
        });''')
