"""Port the existing instrument, typed engraving and local film buffer.
The renderer owns the textures, not the input handlers."""
from sdk import root

def prepare(p,f,edit,patch,template):
    for name in ('Hologram','Engraving','Replay'):
        src=root.parent/'src/main/java/dev/aevum/client'/(name+'.java')
        (p/'client'/src.name).write_text(src.read_text())
    for name in ('MouseMix','MouseAccess','HandMix'):
        template('mixin/client/'+name)
    template('client/Optics')
    if f>=59:
        edit('mixin/client/MouseMix','onPress','onButton','int button,int action,int modifiers','net.minecraft.client.input.MouseButtonInfo button,int action','Dial.button(button,action)','Dial.button(button.button(),action)')
        edit('mixin/client/HandMix','MultiBufferSource out','SubmitNodeCollector out')
    if f>=65:edit('mixin/client/HandMix','renderArmWithItem','submitArmWithItem','renderHandsWithItems','submitHandsWithItems')
    if f>=66:edit('mixin/client/HandMix','ItemInHandRenderer.class','FirstPersonHandsAndItemsRenderer.class','AbstractClientPlayer p','net.minecraft.client.renderer.state.level.PlayerRenderState p,net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState state')
    h='client/Hologram'
    edit(h,'import net.minecraft.Util;','','import org.lwjgl.opengl.GL11;','','import net.minecraftforge.client.event.*;','','import net.minecraft.client.gui.GuiGraphics;','','Util.getMillis()','(System.nanoTime()/1000000L)',
        '    private TextureTarget blur;','','ClientTime.PANEL.matches(key,scan)','key==86||key==256','ClientTime.frames','ClientTime.history',
        'GuiGraphics g,int mx,int my,float partial','int mx,int my','        if(blur!=null){blur.destroyBuffers();blur=null;}','')
    patch(h,r'        if\(!held\(\)\)\{.*?active=new Hologram\(\);','        if(!held())return;\n        active=new Hologram();')
    patch(h,r'    static void project\(.*?    static final Clock C=', '    static final Clock C=')
    patch(h,r'        var main=minecraft.getMainRenderTarget.*?        long now=', '''        if(art==null)art=new Engraving(1600,900);
        long now=''')
    patch(h,r'        g.flush\(\);.*', '''        Optics.project(art.surface.target,new org.joml.Vector4f(0,0,0,0),
            new org.joml.Vector4f(aperture,speed,timer,C.rate),
            new org.joml.Vector4f(yaw,pitch,time,1-(float)Math.exp(-7*time)));
    }
}
''')
    patch(h,r'    public void removed\(\)\{.*?\n    }','''    public void removed(){
        if(art!=null){art.close();art=null;}
    }''')
    a='client/Engraving'
    patch(a,r'import net.minecraft.client.\*;.*?import org.lwjgl.opengl.\*;','')
    edit(a,'private final DynamicTexture surface;','final Optics.Surface surface;',
         'surface=new DynamicTexture(w,h,true);\n        surface.setFilter(true,false);','surface=new Optics.Surface(w,h);')
    patch(a,r'        RenderSystem.activeTexture.*?    @Override public void close', '''        surface.write(data);
    }
    @Override public void close''')
    patch(a,r'    static final ResourceLocation badge=[^\n]*\n','')
    edit(a,'static void hud(GuiGraphics screen)','static void hud()', 'var mc=Minecraft.getInstance();','var mc=net.minecraft.client.Minecraft.getInstance();',
         'mc.getTextureManager().register(badge,hud.surface);','', 'ClientTime.frames','ClientTime.history')
    patch(a,r'        RenderSystem.enableBlend\(\);.*', '''        var target=Optics.main();
        Optics.draw("badge",hud.surface.target,null,new org.joml.Matrix4f(),new org.joml.Vector4f(),new org.joml.Vector4f(),
            new org.joml.Vector4f(),new org.joml.Vector4f(target.width,target.height,(float)mc.getWindow().getGuiScale(),0));
    }
    static void reset(){if(hud!=null){hud.close();hud=null;}previous="";}
}
''')
    a='client/ClientTime'
    legacy=(root.parent/'src/main/java/dev/aevum/client/ClientTime.java').read_text()
    helpers=legacy[legacy.index('    static String name()'):legacy.index('    public static class Hooks')]
    edit(a,'    static int history;', '''    static int history;
    static boolean effects=true;
    static boolean visibleFX(){return effects&&style.visible();}
    static void command(String op){
        var p=Minecraft.getInstance().player;
        if(p!=null)p.connection.sendCommand("aevum "+op);
    }
'''+helpers,'Dial.open=false;', 'Hologram.hide();',
        'EyeHistory.clear();','EyeHistory.clear();Replay.clear();',
        '        C.area=area.at','        Replay.sync(s.rate()<0,s.time());\n        C.area=area.at')
    edit('client/Lens','!ClientTime.style.visible()','!ClientTime.visibleFX()')
    edit('client/EyeHistory','    static void advance(){ticks++;}','''    static void advance(){ticks++;}
    private static final ViewTrack film=new ViewTrack();
    static double cursor(){
        float part=Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
        return c.reversing()?film.reverse(ticks+(double)part,c.ticks,-c.rate,part):c.ticks;
    }''','track.reset();','track.reset();film.reset();')
    a='client/Replay'
    patch(a,r'import net.minecraft.client.renderer.ShaderInstance;.*?import org.lwjgl.system.MemoryUtil;', '''import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Screenshot;
import java.util.concurrent.atomic.AtomicInteger;''')
    patch(a,r'    static void register\(.*?    static synchronized void clear', '    static synchronized void clear')
    patch(a,r'    private static ByteBuffer pixels;.*?    private static int epoch;', '''    private static final AtomicInteger pending=new AtomicInteger();
    private static volatile int epoch;''')
    edit(a,'private static TextureTarget small,second;', 'private static Optics.Surface small,second;',
         'small.destroyBuffers();','small.close();','second.destroyBuffers();','second.close();',
         'if(pixels!=null){MemoryUtil.memFree(pixels);pixels=null;}','',
         'encoder.getQueue().clear();','', '|| shader==null','',
         'new ThreadPoolExecutor.DiscardPolicy()', 'new ThreadPoolExecutor.AbortPolicy()')
    patch(a,r'    private static void capture\(.*?    private static CompletableFuture', '''    private static void capture(Minecraft mc,double time,long now) {
        if(now-lastCapture<15_500_000L || pending.get()>=3)return;
        lastCapture=now;
        var main=Optics.main();
        double scale=Math.min(1,Math.min(1152./main.width,648./main.height));
        int w=Math.max(4,((int)(main.width*scale))&~3),h=Math.max(2,((int)(main.height*scale))&~1);
        if(small==null||small.target.width!=w||small.target.height!=h){
            clear();
            small=new Optics.Surface(w,h);
            second=new Optics.Surface(w,h);
        }
        boolean cursor=mc.screen instanceof AbstractContainerScreen<?>;
        var input=(dev.aevum.mixin.client.MouseAccess)mc.mouseHandler;
        float x=cursor?(float)(input.aevum$x()/mc.getWindow().getScreenWidth()):-1;
        float y=cursor?(float)(1-input.aevum$y()/mc.getWindow().getScreenHeight()):-1;
        int gen=epoch;
        pending.incrementAndGet();
        java.util.function.Consumer<NativeImage> accept=source->{
            try{
                encoder.execute(()->{
                    try(source){
                        if(gen!=epoch)return;
                        try(var resized=new NativeImage(w,h,false)){
                            source.resizeSubRectTo(0,0,source.getWidth(),source.getHeight(),resized);
                            var image=new BufferedImage(w,h,BufferedImage.TYPE_3BYTE_BGR);
                            byte[] data=((DataBufferByte)image.getRaster().getDataBuffer()).getData();
                            for(int j=h-1,k=0;j>=0;j--)for(int i=0;i<w;i++){
                                int color=resized.getPixel(i,j);
                                data[k++]=(byte)color;data[k++]=(byte)(color>>8);data[k++]=(byte)(color>>16);
                            }
                            if(gen==epoch)encode(gen,time,image,x,y);
                        }
                    }finally{pending.decrementAndGet();}
                });
            }catch(RejectedExecutionException busy){source.close();pending.decrementAndGet();}
        };
        try{Screenshot.takeScreenshot(main,accept);}
        catch(RuntimeException ex){pending.decrementAndGet();throw ex;}
    }
    private static CompletableFuture''')
    if f<=54:edit(a,'Screenshot.takeScreenshot(main,accept);','accept.accept(Screenshot.takeScreenshot(main));')
    patch(a,r'    private static void upload\(.*?    private static void play', '''    private static void upload(Shot frame,Optics.Surface slot){
        slot.film(decode(frame).join());
    }
    private static void play''')
    patch(a,r'        if\(second==null\).*?        if\(shown==b','        if(shown==b')
    patch(a,r'        shader.setSampler.*?    static boolean showing\(','''        Optics.film(small,b==a?small:second,blend,head,frame.mx,frame.my,
            ClientTime.visibleFX()&&ClientTime.style.style()!=dev.aevum.api.Visuals.Style.SHELL?ClientTime.style.intensity():0);
    }
    static boolean showing(''')
    # Read the last completed frame. The encoder may still be empty on a quick pause.
    edit(a,'private static void play(Minecraft mc)', 'private static synchronized void play(Minecraft mc)')
    # PostChain bindings and GPU uploads.
    a='client/Optics'
    if f<56:
        edit(a,'import com.mojang.blaze3d.buffers.GpuBuffer;','')
        if f==55:
            u='''chain.addToFrame(graph,target.width,target.height,bindings,pass->{
                pass.setUniform("InvPV",inv);
                pass.setUniform("Sphere",center.x,center.y,center.z,center.w);
                pass.setUniform("Phase",phase.x,phase.y,phase.z,phase.w);
                pass.setUniform("Motion",motion.x,motion.y,motion.z,motion.w);
                pass.setUniform("Info",info.x,info.y,info.z,info.w);
            });'''
        else:
            u='''for(var pass:((ChainAccess)chain).aevum$passes()){
                var shader=pass.getShader();
                if(shader.getUniform("InvPV")!=null)shader.getUniform("InvPV").set(inv);
                if(shader.getUniform("Sphere")!=null)shader.getUniform("Sphere").set(center.x,center.y,center.z,center.w);
                if(shader.getUniform("Phase")!=null)shader.getUniform("Phase").set(phase.x,phase.y,phase.z,phase.w);
                if(shader.getUniform("Motion")!=null)shader.getUniform("Motion").set(motion.x,motion.y,motion.z,motion.w);
                if(shader.getUniform("Info")!=null)shader.getUniform("Info").set(info.x,info.y,info.z,info.w);
            }
            chain.addToFrame(graph,target.width,target.height,bindings);'''
            edit(a,'new TextureTarget("Aevum",w,h,false)','new TextureTarget(w,h,false)',
                 'new TextureTarget("Aevum local scene",w,h,true)','new TextureTarget(w,h,true)',
                 'graph.execute(((RenderAccess)mc.gameRenderer).aevum$pool());',
                 '''try{graph.execute(((RenderAccess)mc.gameRenderer).aevum$pool());}
            finally{target.bindWrite(true);RenderSystem.depthMask(true);RenderSystem.enableDepthTest();}''')
            patch(a,r'        var encoder=.*?pixels\);','''        int previous=org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_TEXTURE_BINDING_2D);
        RenderSystem.bindTexture(dst.getColorTextureId());
        try{pixels.upload(0,0,0,false);}finally{RenderSystem.bindTexture(previous);}''')
        patch(a,r'// Uniform adapter.*?// Execute once',u)
    if f>=61:edit(a,'ResourceLocation','Identifier')
    if f>=65:
        edit('client/Dial','mc.options.hideGui','mc.gui.hud.isHidden()')
        for n in ('Hologram','Replay','Dial'):
            edit('client/'+n,'minecraft.screen','minecraft.gui.screen()','mc.screen','mc.gui.screen()','mc.getOverlay()', 'mc.gui.overlay()')
        edit(a,'.getMainRenderTarget()', '.gameRenderer.mainRenderTarget()', 'encoder.writeToTexture(dst.getColorTexture(),pixels);','encoder.writeToTexture(dst.getColorTexture(),pixels);encoder.submit();','values.duplicate());','values.duplicate());encoder.submit();')
        if f==65:edit(a,'w,h,false);}', 'w,h,false,com.mojang.blaze3d.GpuFormat.RGBA8_UNORM);}')
    if f>=66:edit(a,'com.mojang.blaze3d.buffers.GpuBuffer','com.mojang.renderpearl.api.buffers.GpuBuffer','w,h,false);}', 'w,h,com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM,null);}')
    if f==65:edit(a,'w,h,true);}', 'w,h,true,com.mojang.blaze3d.GpuFormat.RGBA8_UNORM);}')
    if f>=66:edit(a,'w,h,true);}', 'w,h,com.mojang.renderpearl.api.GpuFormat.RGBA8_UNORM,main().getDepthTexture().getFormat());}')
    if f>=67:edit(a,'dst.getColorTexture(),pixels);','dst.getColorTexture(),pixels.getPixelBytes(),0,0,0,0,pixels.getWidth(),pixels.getHeight());')
    edit('client/ClientTime','String.format(Locale.ROOT','String.format(java.util.Locale.ROOT')
    edit('client/Hologram','import org.lwjgl.glfw.GLFW;','','GLFW.GLFW_KEY_LEFT','263','GLFW.GLFW_KEY_RIGHT','262','GLFW.GLFW_KEY_ENTER','257')
    if f>=67:edit('client/Hologram','SoundEvents.AMETHYST_BLOCK_HIT','SoundEvents.AMETHYST_BLOCK_CHIME')
    template('client/HandHistory')
    edit('client/ClientTime','EyeHistory.clear();','EyeHistory.clear();HandHistory.clear();',
         'EyeHistory.branch(s.time());','EyeHistory.branch(s.time());HandHistory.branch(s.time());')
    # Intercept the draw call only. The nested call runs the other mods' hooks
    # and the vanilla arm renderer with the sampled, interpolated pose.
    hand=p/'mixin/client/HandMix.java'
    code=hand.read_text()
    args=code.split('private void aevum$hand(')[1].split(',CallbackInfo ci')[0]
    method='submitArmWithItem' if f>=65 else 'renderArmWithItem'
    who='p,state' if f>=66 else 'p'
    code=code.replace('    @Inject(method=',f'''    @org.spongepowered.asm.mixin.Unique private boolean aevum$playing;
    @org.spongepowered.asm.mixin.Shadow private void {method}({args}){{throw new AssertionError();}}
    @Inject(method=''')
    code=code.replace('        if(Dial.hand(stack,hand,height))ci.cancel();',f'''        if(aevum$playing)return;
        var frame=dev.aevum.client.HandHistory.sample(hand,part,pitch,swing,height,stack);
        if(frame==null){{if(Dial.hand(stack,hand,height))ci.cancel();return;}}
        ci.cancel();
        if(Dial.hand(frame.item(),hand,frame.equip()))return;
        aevum$playing=true;
        try{{{method}({who},part,frame.pitch(),hand,frame.swing(),frame.item(),frame.equip(),pose,out,light);}}
        finally{{aevum$playing=false;}}''')
    hand.write_text(code)
