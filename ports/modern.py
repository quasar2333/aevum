from sdk import root
def build_client(p,f,edit,patch,template):
    keep=set('VisualState ParticleMemory FieldMotion ParticleAccess SheetAccess QuadAccess ParticleMix ItemAccess SoundMix SoundAccess WorldMix BookMix DamageViewMix'.split())
    for folder in ('client','mixin/client'):
        for file in (p/folder).glob('*.java'):
            if file.stem not in keep:file.unlink()
    for name in ('ClientTime','Dial','Lens','EyeHistory'):
        template('client/'+name)
    for name in ('Projection','Keyboard','ClientLoop','AtlasGate','CameraEffects','ViewMix','ParticleClock','EntityClock'):
        template('mixin/client/'+name)
    edit('client/FieldMotion','FieldRender.expired();','')
    patch('mixin/client/ParticleMix',r'    @Redirect\(method="render.*','}\n')
    patch('mixin/client/BookMix',r'    @ModifyVariable.*','}\n')
    if f>=56:
        edit('mixin/client/SoundMix','tickNonPaused','tickInGameSound','SoundInstance sound,CallbackInfo ci','SoundInstance sound,org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<SoundEngine.PlayResult> ci','spatial(sound))ci.cancel()','spatial(sound))ci.setReturnValue(SoundEngine.PlayResult.NOT_STARTED)')
    if f>=59:
        edit('mixin/client/ParticleClock','method="render"','method="extract"')
        edit('mixin/client/Keyboard','long window,int key,int scan,int action,int mods','long window,int action,net.minecraft.client.input.KeyEvent key','(mods&15)','(key.modifiers()&15)','Dial.key(key)','Dial.key(key.key())')
        template('mixin/client/ParticleGroupMix')
        patch('mixin/client/ParticleMix',r'    @Redirect\(method="tickParticle".*','}\n')
        edit('mixin/client/SheetAccess','TextureSheetParticle','SingleQuadParticle')
        # Colour and roll now belong to the quad subclass. VisualState snapshots
        # these fields together with the other mod-specific animation channels.
        patch('mixin/client/ParticleAccess',r'    @Accessor\("(rCol|gCol|bCol|alpha|roll|oRoll)"\)[^\n]+\n','')
        patch('client/ParticleMemory',r'            appearance\[k\]=a.*?\n            appearance\[k\+5\]', '            appearance[k+5]')
        patch('client/ParticleMemory',r' +(?:a.aevum\$oldRoll|a.aevum\$alpha|p.setColor)\([^\n]+\n','\n')
    if f>=61:
        edit('client/EyeHistory','camera.getPosition()', 'camera.position()', 'camera.getYRot()', 'camera.yRot()', 'camera.getXRot()', 'camera.xRot()')
        edit('client/ClientTime','.location()', '.identifier()')
        edit('client/FieldMotion','.getPosition()', '.position()')
    if f>=62:
        edit('mixin/client/ViewMix','method="setup"','method="alignWithEntity"')
        for n in ('client/Lens',):
            edit(n,'GuiGraphics','GuiGraphicsExtractor','g.drawString(', 'g.text(')
    if f>=65:
        edit('client/EyeHistory','.getMainCamera()', '.mainCamera()')
        for n in ('client/ClientTime',):
            edit(n,'mc.screen','mc.gui.screen()')
        edit('client/FieldMotion','.getMainCamera()', '.mainCamera()')
    if f>=66:
        edit('client/ClientTime','l.oAttackAnim=l.attackAnim=p.swing();','''var swing=(dev.aevum.mixin.SwingAccess)((dev.aevum.mixin.LivingAccess)l).aevum$swing();
            swing.aevum$value(p.swing());swing.aevum$old(p.swing());''')
    template('mixin/client/RenderAccess')
    if f!=55:template('mixin/client/ChainAccess')
    if f>=56:template('mixin/client/PassAccess')
    if f>=61:
        edit('client/Lens','camera.getPosition()', 'camera.position()')
    if f>=62:
        patch('mixin/client/RenderAccess',r'    @Invoker.*?;\n','')
        patch('client/Lens',r'Matrix4f pv=.*?conjugate\(\)\);','Matrix4f pv=camera.getViewRotationProjectionMatrix(new Matrix4f());')
    if f>=65:
        edit('client/Lens','mc.getMainRenderTarget()','renderer.mainRenderTarget()','renderer.getMainCamera()','renderer.mainCamera()')
    if f>=66:
        edit('mixin/client/PassAccess','com.mojang.blaze3d.buffers.GpuBuffer','com.mojang.renderpearl.api.buffers.GpuBuffer')
    if f>=67:edit('mixin/client/SoundMix','Mth.clamp','Math.clamp')
    from projection import prepare
    prepare(p,f,edit,patch,template)
    from dual import add
    add(p,f,edit,patch,template)
    from models import attach
    attach(p,f,edit,patch,template)
    from crystal import mesh
    mesh(p,f,edit,patch,template)
    from models import observers
    observers(p,f,edit,patch,template)
