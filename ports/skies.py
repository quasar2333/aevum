"""Use the actual level render state on extraction-based clients."""
from sdk import root

def skies(p,f,edit,patch,template):
    old=root.parent/'src/main/java/dev/aevum'
    key='client/TemporalBuffers'
    src=(old/(key+'.java')).read_text()
    (p/(key+'.java')).write_text(src)
    # Only the optional Iris GL pipeline has persistent GL attachments.
    # Restore both bindings before returning to Minecraft's GPU backend.
    edit(key,'var target=Minecraft.getInstance().getMainRenderTarget();','''try{org.lwjgl.opengl.GL.getCapabilities();}catch(IllegalStateException|LinkageError noGL){return;}
        int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING),write=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        var target=Optics.main();
        try{''','target.bindWrite(true);','''}finally{
            glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,write);
        }''','        for(var p:planes)p.leave();','''        int read=glGetInteger(GL_READ_FRAMEBUFFER_BINDING),write=glGetInteger(GL_DRAW_FRAMEBUFFER_BINDING);
        try{for(var p:planes)p.leave();}
        finally{
            glBindFramebuffer(GL_READ_FRAMEBUFFER,read);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,write);
        }''')
    if f>=62:
        path='mixin/client/SolarMix.java'
        (p/path).write_text((old/path).read_text().replace('ClientLevel.ClientLevelData.class','net.minecraft.world.level.Level.class').replace('getDayTime','getOverworldClockTime'))
    if f<59:return
    template('mixin/client/SkyAccess')
    template('client/SkyHistory')
    if f<62:
        for name in ('mixin/client/SkyAccess','client/SkyHistory'):
            edit(name,'renderer.state.level.','renderer.state.')
    if f<61:
        edit('client/SkyHistory','s.moonAngle,s.starAngle','s.timeOfDay,0','s.moonAngle=moon;s.starAngle=star;','s.timeOfDay=moon;',
             'state.gameTime','0L','0L=gameTime;','')
    edit('client/LocalPass','releaseHistory();Lens.clear();','releaseHistory();SkyHistory.clear();Lens.clear();',
         'history.tailMap(key,false).clear();','SkyHistory.branch(key);history.tailMap(key,false).clear();',
         '// Extracted sky state','''var sky=((dev.aevum.mixin.client.SkyAccess)renderer).aevum$sky();
        var live=SkyHistory.capture(sky);
        if(c.global()&&c.locked()){
            try{SkyHistory.apply(sky);render.run();}finally{live.write(sky);}
            return;
        }''','// Draw the local sky\n            render.run();','try{SkyHistory.apply(sky);render.run();}finally{live.write(sky);}')
