"""Generate version-specific Java from the shared timeline, its mixins and explicit adapters."""
import re
from sdk import root,versions

def events(s,cls):
    # Forge EventBus 7 carries cancellation in the listener return value.
    s=s.replace('import net.minecraftforge.eventbus.api.SubscribeEvent;','').replace('net.minecraftforge.eventbus.api.Event.Result','net.minecraftforge.common.util.Result')
    listeners=[]
    def method(m):
        name,t,arg,block=m.groups()
        end=block.rindex('}')
        body=block[:end]
        cancel='.setCanceled(true)' in body
        kind='boolean' if cancel else 'void'
        if cancel:
            body=body.replace('return;','return false;').replace(arg+'.setCanceled(true);return false;', 'return true;').replace(arg+'.setCanceled(true);','return true;')
            body=body.replace('if(!event.isCancelable()) return false;','')
            body=body.rstrip()+'\n        return false;\n    '
        types=[t] if name!='use' or cls!='Aevum' else ['PlayerInteractEvent.'+x for x in ['RightClickItem','RightClickBlock','LeftClickBlock','EntityInteractSpecific']]
        for ty in types:
            listeners.append(f'        {ty}.BUS.addListener(this::{name});')
        return 'public '+kind+' '+name+'('+t+' '+arg+'){'+body+'}'+block[end+1:]
    s=re.sub(r'@SubscribeEvent(?:\(.*?\))?\s+public void (\w+)\(([\w.]+) (\w+)\)\s*\{(.*?)(?=\n    (?:@|public |private |static |/\*)|\n\})',method,s,flags=re.S)
    return s.rstrip()[:-1]+'    void listen(){\n'+'\n'.join(listeners)+'\n    }\n}\n'
def adapt(v,p):
    f=int(versions[v]['forge'].split('.')[0])
    def edit(name,*changes):
        path=p/(name+'.java')
        s=path.read_text()
        for a,b in zip(changes[::2],changes[1::2]):
            s=s.replace(a,b)
        path.write_text(s)
    def patch(name,pattern,replacement):
        file=p/(name+'.java')
        file.write_text(re.sub(pattern,replacement,file.read_text(),flags=re.S))
    def template(path):
        (p/(path+'.java')).write_text((root/'java'/(path+'.java')).read_text())
    # Avoid depending on Forge's application of a particular creative-tab AT.
    edit('Aevum','event.getTabKey()==CreativeModeTabs.TOOLS_AND_UTILITIES','event.getTabKey().location().toString().equals("minecraft:tools_and_utilities")')
    if f>=56:
        edit('Aevum','public Aevum()','public Aevum(FMLJavaModLoadingContext context)','FMLJavaModLoadingContext.get().getModEventBus()','context.getModBusGroup()','bus.addListener(Aevum::creative);','net.minecraftforge.event.BuildCreativeModeTabContentsEvent.BUS.addListener(Aevum::creative);','MinecraftForge.EVENT_BUS.register(this);','listen();','MinecraftForge.EVENT_BUS.register(new Boundary());','new Boundary().listen();','MinecraftForge.EVENT_BUS.register(new Progress());','new Progress().listen();')
        for cls in ('Aevum','Boundary','Progress'):
            path=p/(cls+'.java')
            path.write_text(events(path.read_text(),cls))
    if f>=62:edit('Boundary','PlayerInteractEvent.EntityInteract ','PlayerInteractEvent.EntityInteractSpecific ','PlayerInteractEvent.EntityInteract.BUS','PlayerInteractEvent.EntityInteractSpecific.BUS')
    if f>48: edit('Boundary','e.getExplosion().getPosition()','e.getExplosion().center()')
    if f>=53: edit('Boundary','neighborChanged(pos,state.getBlock(),pos)','neighborChanged(pos,state.getBlock(),null)')
    edit('Progress','event.getAdvancement().getId()','event.getAdvancement().id()','getAdvancements().getAdvancement(g.id())','getAdvancements().get(g.id())')
    if f>=49:edit('Progress','stat,p.getScoreboardName(),s->s.setScore(s.getScore()+difference)','stat,p,s->s.add(difference)')
    if f>=55:edit('Progress','flushDirty(p)','flushDirty(p,false)')
    if f>=56:edit('Progress','p.getScoreboard().','p.level().getScoreboard().')
    # Server->client only. Binding the direction is essential on a public server.
    edit('Network','import net.minecraftforge.network.simple.SimpleChannel;','')
    patch('Network',r'CHANNEL=NetworkRegistry.*?;', 'CHANNEL=ChannelBuilder.named("aevum:clock").networkProtocolVersion(5).simpleChannel();')
    patch('Network',r'CHANNEL.send\(PacketDistributor.DIMENSION.with\(([\w.]+)::dimension\),(.*?)\);',r'CHANNEL.send(\2,PacketDistributor.DIMENSION.with(\1.dimension()));')
    edit('Network','CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(()->e),new Pose(e))','CHANNEL.send(new Pose(e),PacketDistributor.TRACKING_ENTITY_AND_SELF.with(e))')
    # Keep the model a normal item on the data-driven renderer.
    patch('Chronometer',r'    @Override public void appendHoverText.*','}\n')
    edit('Chronometer','import net.minecraftforge.client.extensions.common.IClientItemExtensions;','')
    if f>=53:edit('Chronometer','new Properties()','new Properties().setId(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ITEM,net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aevum","chronometer")))')
    if f>=50:
        edit('Zone','holder.getFullChunk()','level.getChunkSource().getChunkNow(pos.x,pos.z)')
        edit('Tracked','fields.values()','fields','var key=item.getAccessor();','if(item==null)continue;\n            var key=item.getAccessor();','key.getId()','key.id()','key.getSerializer()','key.serializer()')
        edit('mixin/TrackedAccess','Int2ObjectMap<SynchedEntityData.DataItem<?>>','SynchedEntityData.DataItem<?>[]')
        edit('mixin/WorldEventMix','(GameEvent event,','(net.minecraft.core.Holder<GameEvent> event,')
        edit('MachineTable','be.saveWithFullMetadata()','be.saveWithFullMetadata(chunk.getLevel().registryAccess())')
        edit('Frame','be.saveWithFullMetadata()','be.saveWithFullMetadata(w.registryAccess())','BlockEntity.loadStatic(p,st,tag)','BlockEntity.loadStatic(p,st,tag,w.registryAccess())','be.load(tag)','be.loadWithComponents(tag,w.registryAccess())')
        edit('PlayerState','saveItem(extra,','saveItem(p,extra,','saveItem(List','saveItem(ServerPlayer p,List','Binary.encode(stack.save(new CompoundTag()))','Binary.encode((CompoundTag)ItemStack.CODEC.encodeStart(p.registryAccess().createSerializationContext(NbtOps.INSTANCE),stack).getOrThrow())','ItemStack.of(Binary.decode(b))','ItemStack.CODEC.parse(p.registryAccess().createSerializationContext(NbtOps.INSTANCE),Binary.decode(b)).getOrThrow()','p.getId(),effect)','p.getId(),effect,false)')
    if f>=53:
        edit('Body','type.create(w)','type.create(w,EntitySpawnReason.LOAD)')
        edit('MotionTrack','w.getHeadXRot(0),w.getHeadYRot(0),w.getHeadXRot(1),w.getHeadYRot(1)','w.getHeadXRots()[0],w.getHeadYRots()[0],w.getHeadXRots()[1],w.getHeadYRots()[1]','a[2]=d.posPointer','a[2]=0','for(double[] sample:d.positions)for(double f:sample)a[k++]=(float)f;', '''for(int j=63;j>=0;j--){
                var sample=d.flightHistory.get(j);
                a[k++]=(float)sample.y();a[k++]=sample.yRot();
            }''','d.posPointer=(int)shape[2];','','for(double[] sample:d.positions)for(int j=0;j<3;j++)sample[j]=shape[k++];','for(int j=0;j<64;j++)d.flightHistory.record(shape[k++],shape[k++]);','197+3','133+3')
        for n in ('PlayerState','mixin/CooldownAccess'):
            edit(n,'Map<Item,Object>','Map<net.minecraft.resources.ResourceLocation,Object>','for(Item item:old)','for(var item:old)')
        edit('PlayerState','ClientboundSetCarriedItemPacket','ClientboundSetHeldSlotPacket','new RecipeBook()','new net.minecraft.stats.ServerRecipeBook((key,output)->{})')
        edit('Agenda','fs.tick(w,p)','fs.tick(w,p,w.getBlockState(p))')
        edit('mixin/ServerMixin','FluidState;randomTick(Lnet/minecraft/world/level/Level;', 'FluidState;randomTick(Lnet/minecraft/server/level/ServerLevel;', 'FluidState state,Level w','FluidState state,ServerLevel w')
    if f>=55:
        edit('MotionTrack','tag.putUUID("AeFocus",d.nearestCrystal.getUUID())','tag.putString("AeFocus",d.nearestCrystal.getUUID().toString())','tag.hasUUID("AeFocus")','tag.contains("AeFocus")','tag.getUUID("AeFocus")','java.util.UUID.fromString(tag.getString("AeFocus").orElseThrow())')
        for n in ('Body','MotionTrack'):
            patch(n,r'tag.get(Int|Long|Float|Boolean|IntArray)\("Ae\w+"\)',lambda m:m[0]+'.orElseThrow()')
        edit('mixin/ServerMixin','Raids;tick()V','Raids;tick(Lnet/minecraft/server/level/ServerLevel;)V','Raids raids){','Raids raids,ServerLevel level){','raids.tick();','raids.tick(level);')
        edit('PlayerState','p.getInventory().selected','p.getInventory().getSelectedSlot()','tag.getCompound("recipeBook")','tag.getCompoundOrEmpty("recipeBook")')
        edit('mixin/ChunkMixin','boolean moving, CallbackInfoReturnable','int flags, CallbackInfoReturnable')
        patch('mixin/ChunkMixin',r'    @Redirect.*?private void aevum\$remove.*?\n    }', '''    @Redirect(method="setBlockState",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/block/state/BlockState;affectNeighborsAfterRemoval(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Z)V"))
    private void aevum$remove(BlockState state,net.minecraft.server.level.ServerLevel w,BlockPos p,boolean moving){
        if(!Zone.restoring(w))Boundary.during(p,()->state.affectNeighborsAfterRemoval(w,p,moving));
    }''')
    if f>=56:
        # The ValueInput codec restores registry-bound components and capabilities.
        edit('Body','e.saveWithoutId(new CompoundTag())','save(e)','e.load(tag);','e.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,w.registryAccess(),tag));','    static Body capture', '''    private static CompoundTag save(Entity e){
        var output=net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING,e.registryAccess());
        e.saveWithoutId(output);
        return output.buildResult();
    }
    static Body capture''')
        patch('PlayerState',r'boolean changed=.*?else tag.remove\("recipeBook"\);','''boolean changed=true;
        p.getRecipeBook().copyOverData(new net.minecraft.stats.ServerRecipeBook((key,output)->{}));''')
    if f>=59:
        edit('Body','e.hasImpulse','e.needsSync')
        edit('Frame','e.startRiding(vehicle,true)','e.startRiding(vehicle,true,false)')
        edit('Controls','p.getGameProfile()','p.nameAndId()')
    if f>=61:
        edit('Controls','s.hasPermission(2)','net.minecraft.commands.Commands.<CommandSourceStack>hasPermission(LEVEL_GAMEMASTERS).test(s)')
        edit('Zone','getInt(GameRules.RULE_RANDOMTICKING)','get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED)')
        edit('Network','getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)','get(net.minecraft.world.level.gamerules.GameRules.ADVANCE_TIME)')
    if f>=62:
        for n in ('FightTrack','mixin/FightMix','mixin/ServerMixin'):
            edit(n,'EndDragonFight','EnderDragonFight','DragonRespawnAnimation','DragonRespawnStage')
        edit('mixin/FightMix','ObjectArrayList<Integer> gateways','List<Integer> gateways','previouslyKilled','hasPreviouslyKilledDragon','portalLocation','exitPortalLocation','crystalsAlive','aliveCrystals','List<EndCrystal>','List<net.minecraft.world.entity.EntityReference<EndCrystal>>','respawnCrystals.add(c)','respawnCrystals.add(net.minecraft.world.entity.EntityReference.of(c))','@Shadow @Final private Server','@Shadow private Server','@Shadow @Final private BlockPos','@Shadow private BlockPos','dragonUUID=s.id();','((EnderDragonFight)(Object)this).setDirty();dragonUUID=s.id();')
        edit('mixin/MotionMixin','isAddedToWorld','isAddedToLevel')
        edit('Sky','(ServerLevelData)w.getLevelData()','w.getWeatherData()','w.getDayTime()','w.getOverworldClockTime()','w.setDayTime(day);','')
        patch('mixin/ServerMixin',r'    @Redirect\(method="tickTime".*?\n    }','')
        patch('Network',r'new net.minecraft.network.protocol.game.ClientboundSetTimePacket\(.*?\)\)\);','z.level.clockManager().createFullSyncPacket());')
    for file in p.rglob('*.java'):
        s=file.read_text()
        if f>=56:
            s=s.replace('.serverLevel()', '.level()')
            s=re.sub(r'\.isClientSide\b(?!\()', '.isClientSide()',s)
        if f>=61:s=s.replace('ResourceLocation','Identifier').replace('.location()', '.identifier()')
        if f>=62:s=s.replace('level.random','level.getRandom()').replace('w.random','w.getRandom()')
        file.write_text(s)
    if f>=49:
        template('mixin/BlastMixin')
        if f<=52:
            edit('mixin/BlastMixin','import net.minecraft.world.level.ServerExplosion;','','ServerExplosion.class','Explosion.class','interactWithBlocks','finalizeExplosion','net.minecraft.server.level.ServerLevel','net.minecraft.world.level.Level','net/minecraft/server/level/ServerLevel','net/minecraft/world/level/Level','ServerLevel level','Level level')
    if 56<=f<=58:edit('Aevum','BuildCreativeModeTabContentsEvent.BUS','BuildCreativeModeTabContentsEvent.getBus(bus)')
    if f>=56:
        edit('Boundary','return true;z.deferred.add(e.getPos().immutable());','z.deferred.add(e.getPos().immutable());return true;')
        edit('Frame','be.loadWithComponents(tag,w.registryAccess())','be.loadWithComponents(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING,w.registryAccess(),tag))')
    if f in [59,60]:
        edit('Body','e.needsSync','e.hasImpulse')
        edit('Controls','p.nameAndId()','p.getGameProfile()')
    if f>=61:
        # getGameTime moved to the interface as a default method.
        src=(p/'mixin/LevelMixin.java').read_text()
        a=src.index('    @Inject(method="getGameTime"')
        b=src.index('    @Inject(method="getBlockEntity"')
        (p/'mixin/AccessorTime.java').write_text(src.split('@Mixin(')[0]+'''@Mixin(net.minecraft.world.level.LevelAccessor.class)
interface AccessorTime {
'''+src[a:b].replace('private void','public default void').replace('if(((Level)(Object)this).isClientSide()', 'if((Object)this instanceof Level w&&w.isClientSide()')+'}\n')
        (p/'mixin/LevelMixin.java').write_text(src[:a]+src[b:])
    if f>=62:
        template('mixin/WorldClocks')
        edit('Sky','record Sky(long day,','record Sky(net.minecraft.world.clock.PackedClockStates clocks,long day,','return new Sky(w.getOverworldClockTime(),','return new Sky(w==w.getServer().overworld()?w.clockManager().packState():null,w.getOverworldClockTime(),','d.setClearWeatherTime(clear);','''if(clocks!=null){
                var manager=w.clockManager();
                clocks.clocks().forEach((key,value)->manager.getInstance(key).loadFrom(value));
                manager.setDirty();
            }
            d.setClearWeatherTime(clear);''')
        for n in ('Boundary','Zone','Frame'):edit(n,'.getPos().toLong()','.getPos().pack()','ChunkPos.asLong(p)','ChunkPos.pack(p)')
        edit('Zone','pos.x,pos.z','pos.x(),pos.z()','p.displayClientMessage','p.sendSystemMessage')
        edit('Schedules','((ServerLevelData)w.getLevelData()).getScheduledEvents()','w.getServer().getScheduledEvents()','e->e.sequentialId','e->e.sequentialId()','new Entry(e.id,e.triggerTime-time,e.callback)','new Entry(e.id(),e.triggerTime()-time,e.callback())')
        edit('Body','e.getTags()','e.entityTags()')
    if f>=66:
        template('mixin/SwingAccess')
        edit('mixin/LivingAccess','public interface LivingAccess {','public interface LivingAccess {\n    @Accessor("swingState") LivingEntity.SwingState aevum$swing();')
        edit('Body','e.invulnerableTime,','e.getInvulnerableTime(),','e.invulnerableTime=immunity;','e.setInvulnerableTime(immunity);','living.swingTime','((dev.aevum.mixin.SwingAccess)((LivingAccess)living).aevum$swing()).aevum$age()','living.swinging','living.isSwinging()','living.attackAnim','living.getSwingAnimation(1)','MotionTrack visual,','MotionTrack visual, LivingEntity.SwingDescription gesture,','MotionTrack.capture(e),Tracked.save(e)','MotionTrack.capture(e),e instanceof LivingEntity l?l.getCurrentSwing():null,Tracked.save(e)')
        patch('Body',r'l.swingTime=.*?l.hurtTime=', '''var swing=(dev.aevum.mixin.SwingAccess)((LivingAccess)l).aevum$swing();
            swing.aevum$age(tag.getInt("AeSwing").orElseThrow());
            swing.aevum$current(gesture);
            float anim=tag.getFloat("AeAttack").orElseThrow();
            swing.aevum$value(anim);swing.aevum$old(anim);
            l.hurtTime=''')
        edit('PlayerState','Binary.decode(b)).getOrThrow(),false)','Binary.decode(b)).getOrThrow(),false,net.minecraft.util.Prediction.SERVER_ONLY)')
        edit('Network','l.attackAnim','l.getSwingAnimation(1)')
    if f>=67:edit('Controls','(LEVEL_GAMEMASTERS)','(net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS)')
    if f in (59,60):edit('Controls','p.getGameProfile()','p.nameAndId()')
    if 62<=f<66:
        template('mixin/ClockStore')
        template('mixin/ClockStateAccess')
        edit('Sky','manager.getInstance(key).loadFrom(value)','((dev.aevum.mixin.ClockStateAccess)((dev.aevum.mixin.ClockStore)manager).aevum$map().get(key)).aevum$restore(value)')
    patch('mixin/LivingAccess',r'    @Accessor\("lerp[^\n]+\n','')
    if f>=55:edit('mixin/WorldEventMix','aevum$level(Player p','aevum$level(net.minecraft.world.entity.Entity p')
    if f>=59:
        edit('mixin/ChunkMapAccess','@Invoker("getChunks") Iterable<ChunkHolder> aevum$holders();','@org.spongepowered.asm.mixin.gen.Accessor("visibleChunkMap") it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap<ChunkHolder> aevum$holders();')
        for n in ('Zone','mixin/ChunkTickMix'):edit(n,'.aevum$holders()','.aevum$holders().values()')
    if f>=66:edit('mixin/ConnectionMixin','"handleAnimate"','"handleAttack"')
    if f>=67:
        for key,cls in [('Integer','Integer'),('Float','Float'),('Bool','Boolean')]:
            edit('Controls',key+'ArgumentType.', 'net.minecraft.commands.arguments.'+cls+'Argument.')
    if f>=67:
        patch('Controls',r'\.requires\(s->net\.minecraft\.commands.*?p\.nameAndId\(\)\)\)', '.requires(hasPermission(net.minecraft.commands.CommandPermissionLevels.LEVEL_GAMEMASTERS))')
    if f<=52:
        def original(n):
            (p/(n+'.java')).write_text((root.parent/'src/main/java/dev/aevum'/(n+'.java')).read_text())
        original('Chronometer')
        original('mixin/LivingAccess')
        if f==48 or v=="1.20.3":
            for file in (p/'client').glob('*.java'):
                file.write_text(file.read_text().replace('ResourceLocation.fromNamespaceAndPath(', 'new ResourceLocation('))
        edit('client/Hologram','getScrollDelta()','getDeltaY()')
        edit('client/ClientTime','mc.options.renderDebug','mc.getDebugOverlay().showDebugScreen()')
        edit('mixin/client/SceneMix','"renderChunkLayer"','"renderSectionLayer"')
        if f>=50:
            edit('Chronometer','ItemStack stack,Level level','ItemStack stack,Item.TooltipContext level')
            edit('client/CrystalRenderer','m.last().normal(),0,1,0','m.last(),0,1,0')
            edit('client/ClientTime','@SubscribeEvent public void hud(RenderGuiEvent.Post e)','public static void hud(net.minecraft.client.gui.GuiGraphics g)','e.getGuiGraphics()','g')
            delta='net.minecraft.client.DeltaTracker' if f>=51 else 'float'
            edit('mixin/client/GuiMix','abstract class GuiMix {',f'''abstract class GuiMix {{
    @Inject(method="render",at=@At("RETURN"))
    private void aevum$display(net.minecraft.client.gui.GuiGraphics g,{delta} partial, CallbackInfo ci){{
        dev.aevum.client.ClientTime.Hooks.hud(g);
    }}''')
            edit('mixin/client/SceneMix','RenderType layer, PoseStack stack, double x,double y,double z,Matrix4f proj','RenderType layer,double x,double y,double z,Matrix4f view,Matrix4f proj')
            edit('mixin/client/ParticleMix','render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;','render(')
            edit('client/LocalPass','copy,chosen.partial,nanos,outline,camera,renderer,lights,new Matrix4f(projection)',('new DeltaTracker(){ public float getGameTimeDeltaPartialTick(boolean paused){return chosen.partial;} public float getGameTimeDeltaTicks(){return 0;} public float getRealtimeDeltaTicks(){return 0;} }' if f>=51 else 'chosen.partial,nanos')+',outline,camera,renderer,lights,copy.last().pose(),new Matrix4f(projection)')
            primary='Lnet/minecraft/client/DeltaTracker;' if f>=51 else 'FJ'
            args='net.minecraft.client.DeltaTracker dt' if f>=51 else 'float partial,long nanos'
            start='float partial=dt.getGameTimeDeltaPartialTick(false);long nanos=System.nanoTime();' if f>=51 else ''
            end='''if(!RenderClock.world()||dev.aevum.Clock.CLIENT.reversing())return dt;
        return net.minecraft.client.DeltaTracker.ONE;''' if f>=51 else 'return RenderClock.world()&&!dev.aevum.Clock.CLIENT.reversing()?1f:partial;'
            patch('mixin/client/FinalFrameMix',r'    @ModifyArg\(index=1.*?\n    }',f'''    @ModifyArg(index=0,method="renderLevel",at=@At(value="INVOKE",target="Lnet/minecraft/client/renderer/LevelRenderer;renderLevel({primary}ZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"))
    private {delta} aevum$level({args},boolean outline,Camera camera,GameRenderer renderer,LightTexture lights,Matrix4f view,Matrix4f projection){{
        {start}
        FieldRender.view(view,projection);
        PoseStack pose=new PoseStack();
        pose.last().pose().set(view);
        LocalPass.before(pose,partial,nanos,outline,camera,renderer,lights,projection);
        {end}
    }}''')
        if f>=51:
            for file in (p/'client').glob('*.java'):
                file.write_text(file.read_text().replace('.getFrameTime()', '.getTimer().getGameTimeDeltaPartialTick(false)'))
            edit('mixin/client/FinalFrameMix','float partial,long nanos,boolean world,CallbackInfo ci){','net.minecraft.client.DeltaTracker dt,boolean world,CallbackInfo ci){\n        float partial=dt.getGameTimeDeltaPartialTick(false);')
            edit('client/CrystalRenderer','v.vertex(','v.addVertex(',').color(',').setColor(','.uv(','.setUv(','.uv2(','.setLight(','.overlayCoords(','.setOverlay(','.normal(m.last(),0,1,0).endVertex()', '.setNormal(m.last(),0,1,0)')
            edit('client/FieldRender','getInstance().getBuilder();\n        b.begin(', 'getInstance().begin(','b.vertex(', 'b.addVertex(',').uv(',').setUv(',').endVertex();',');','b.end()', 'b.buildOrThrow()')
    else:
        from modern import build_client
        build_client(p,f,edit,patch,template)
    if 51<=f<=52:edit('mixin/client/ModelPartMix',';IIFFFF)V',';III)V')
