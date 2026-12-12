package dev.aevum;

import dev.aevum.api.*;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.*;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.gametest.*;

@GameTestHolder("aevum")
@PrefixGameTestTemplate(false)
public final class TimeTests {
    private static ItemEntity drop(ServerLevel w,BlockPos pos,Item item){
        var e=new ItemEntity(w,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,new ItemStack(item));
        e.setNoGravity(true);e.setDeltaMovement(0,0,0);e.setNeverPickUp();w.addFreshEntity(e);
        return e;
    }
    @GameTest(template="lab",timeoutTicks=160)
    public static void timeline(GameTestHelper h) {
        var w=h.getLevel();
        var c=h.absolutePos(new BlockPos(7,3,7));
        var in=drop(w,c,Items.APPLE);
        var out=drop(w,c.east(6),Items.BREAD);
        var box=c.west();
        w.setBlock(box,Blocks.CHEST.defaultBlockState(),3);
        var chest=(ChestBlockEntity)w.getBlockEntity(box);
        chest.setItem(0,new ItemStack(Items.EMERALD,5));
        var z=Zone.open(w,new Sphere(c,4),null);
        h.assertTrue(z!=null,"lost chunk");
        z.setRate(0);
        w.scheduleTick(c,Blocks.STONE,10);
        w.scheduleTick(c,Fluids.WATER,10);
        h.runAfterDelay(6,()->{
            h.assertTrue(in.tickCount==0,"inside did not stop: "+in.tickCount);
            h.assertTrue(out.tickCount>=5,"outside stopped: "+out.tickCount);
            h.assertTrue(Agenda.read(z,false).blocks.stream().anyMatch(t->t.pos().equals(c)&&t.triggerTick()==10),"block time did not stop");
            h.assertTrue(Agenda.read(z,false).fluids.stream().anyMatch(t->t.pos().equals(c)&&t.triggerTick()==10),"fluid time did not stop");
            z.setRate(.25f);
        });
        h.runAfterDelay(14,()->{
            h.assertTrue(in.tickCount==2,"quarter speed: "+in.tickCount);
            z.setRate(4f);
        });
        h.runAfterDelay(17,()->{
            h.assertTrue(in.tickCount==14,"4x step: "+in.tickCount);
            h.assertTrue(out.tickCount<20,"outside accelerated");
            h.assertTrue(!w.getBlockTicks().hasScheduledTick(c,Blocks.STONE),"pending block update failed");
            h.assertTrue(!w.getFluidTicks().hasScheduledTick(c,Fluids.WATER),"pending fluid update failed");
            z.setRate(1);
            w.setBlock(c.north(),Blocks.GOLD_BLOCK.defaultBlockState(),3);
            chest.setItem(0,new ItemStack(Items.DIAMOND,7));
            in.discard();
            drop(w,c.south(),Items.CARROT);
        });
        h.runAfterDelay(19,()->{
            z.rewind(4,1);
        });
        h.runAfterDelay(24,()->{
            h.assertTrue(z.clock.rate==0,"rewind did not stop");
            h.assertTrue(w.getBlockState(c.north()).isAir(),"block undo");
            h.assertTrue(((ChestBlockEntity)w.getBlockEntity(box)).getItem(0).is(Items.EMERALD),"chest undo");
            h.assertTrue(w.getEntity(in.getUUID()) instanceof ItemEntity,"resurrection");
            h.assertTrue(Frame.members(z).stream().noneMatch(e->e instanceof ItemEntity i&&i.getItem().is(Items.CARROT)),"birth undo");
            h.assertTrue(out.tickCount>20,"outside rewound");
            Zone.clear(w);
            h.succeed();
        });
    }
    @GameTest(template="lab",batch="players",timeoutTicks=120)
    public static void transactions(GameTestHelper h) {
        var w=h.getLevel();
        var c=h.absolutePos(new BlockPos(7,3,7));
        w.setBlock(c.below(),Blocks.STONE.defaultBlockState(),3);
        w.setBlock(c.west(),Blocks.CRAFTING_TABLE.defaultBlockState(),3);
        w.setBlock(c.east(),Blocks.ENCHANTING_TABLE.defaultBlockState(),3);
        ServerPlayer p=new net.minecraftforge.common.util.FakePlayer(w,
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"AevumTest"));
        p.moveTo(c.getX()+.5,c.getY(),c.getZ()+.5,0,0);
        p.setNoGravity(true);
        w.addNewPlayer(p);
        p.giveExperienceLevels(30);
        p.onEnchantmentPerformed(ItemStack.EMPTY,0);
        var inv=p.getInventory();
        var stack=new ItemStack(Items.DIAMOND_PICKAXE);
        stack.setHoverName(net.minecraft.network.chat.Component.literal("初始工具"));
        stack.setDamageValue(13);
        inv.setItem(0,stack);
        inv.setItem(1,new ItemStack(Items.LAPIS_LAZULI,9));
        inv.setItem(2,new ItemStack(Items.OAK_LOG,3));
        p.getEnderChestInventory().setItem(2,new ItemStack(Items.AMETHYST_SHARD,5));
        int seed=p.getEnchantmentSeed();
        var zone=Zone.open(w,new Sphere(c,4),null);
        h.runAfterDelay(3,()->{
            var table=new CraftingMenu(5,inv,ContainerLevelAccess.create(w,c.west()));
            p.containerMenu=table;
            table.getSlot(1).set(inv.removeItem(2,1));
            table.clicked(0,0,ClickType.PICKUP,p);
            h.assertTrue(table.getCarried().is(Items.OAK_PLANKS),"vanilla recipe did not run");
            p.closeContainer();
            var ench=new EnchantmentMenu(6,inv,ContainerLevelAccess.create(w,c.east()));
            p.containerMenu=ench;
            ench.getSlot(0).set(inv.removeItem(0,1));
            ench.getSlot(1).set(inv.removeItem(1,9));
            h.assertTrue(ench.clickMenuButton(p,0)&&ench.getSlot(0).getItem().isEnchanted(),"vanilla enchant did not run");
            h.assertTrue(p.experienceLevel<30 && ench.getGoldCount()<9,"costs not applied");
            p.getEnderChestInventory().clearContent();
        });
        h.runAfterDelay(5,()->{
            h.assertTrue(zone.rewind(4,2)==4,"history missing");
        });
        h.runAfterDelay(8,()->{
            h.assertTrue(p.experienceLevel==30 && seed==p.getEnchantmentSeed(),"XP/seed mismatch");
            h.assertTrue(inv.countItem(Items.OAK_LOG)==3 && inv.countItem(Items.OAK_PLANKS)==0,"craft duplication");
            h.assertTrue(inv.countItem(Items.LAPIS_LAZULI)==9,"lapis mismatch");
            h.assertTrue(inv.countItem(Items.DIAMOND_PICKAXE)==1 && !inv.getItem(0).isEnchanted(),"enchant duplication");
            h.assertTrue(inv.getItem(0).getDamageValue()==13 && inv.getItem(0).hasCustomHoverName(),"component mismatch");
            h.assertTrue(p.getEnderChestInventory().countItem(Items.AMETHYST_SHARD)==5,"ender chest mismatch");
            h.assertTrue(p.containerMenu==p.inventoryMenu,"dangling menu");
            Zone.clear(w);
            w.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);
            h.succeed();
        });
    }
    @GameTest(template="lab",batch="boundary",timeoutTicks=120)
    public static void crossing(GameTestHelper h) {
        var w=h.getLevel();
        var c=h.absolutePos(new BlockPos(7,3,7));
        var e=drop(w,c,Items.DIAMOND);
        var z=Zone.open(w,new Sphere(c,3),null);
        h.runAfterDelay(4,()->e.moveTo(e.getX()+5,e.getY(),e.getZ()));
        h.runAfterDelay(7,()->{
            h.assertTrue(z.frames()>=6&&z.boundaryCuts==1,"crossing must preserve independent history");
            z.rewind(40,4);
        });
        h.runAfterDelay(10,()->{
            h.assertTrue(!e.isRemoved()&&Frame.members(z).isEmpty(),"cross-boundary duplication");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="golem",timeoutTicks=100)
    public static void assembly(GameTestHelper h){
        var w=h.getLevel();
        var c=h.absolutePos(new BlockPos(7,3,7));
        for(int i=-3;i<=3;i++)for(int j=-3;j<=3;j++)w.setBlock(c.offset(i,-2,j),Blocks.STONE.defaultBlockState(),3);
        var supports=java.util.List.of(c,c.west(),c.east(),c.below());
        for(var pos:supports)w.setBlock(pos,Blocks.IRON_BLOCK.defaultBlockState(),3);
        var z=Zone.open(w,new Sphere(c,6),null);
        h.runAfterDelay(3,()->w.setBlock(c.above(),Blocks.CARVED_PUMPKIN.defaultBlockState(),3));
        h.runAfterDelay(5,()->{
            h.assertTrue(Frame.members(z).stream().anyMatch(e->e.getType()==EntityType.IRON_GOLEM),"assembly did not spawn");
            h.assertTrue(supports.stream().allMatch(p->w.getBlockState(p).isAir()),"structure was not consumed");
            z.rewind(4,1);
        });
        h.runAfterDelay(10,()->{
            h.assertTrue(Zone.get(w)==z&&z.clock.locked(),"rewind aborted");
            h.assertTrue(Frame.members(z).stream().noneMatch(e->e.getType()==EntityType.IRON_GOLEM),"golem left behind");
            h.assertTrue(supports.stream().allMatch(p->w.getBlockState(p).is(Blocks.IRON_BLOCK)),"iron missing");
            h.assertTrue(w.getBlockState(c.above()).isAir(),"carved pumpkin was placed too early");
            Zone.clear(w);
            h.succeed();
        });
    }
    @GameTest(template="lab",batch="motion",timeoutTicks=100)
    public static void projectile(GameTestHelper h){
        var w=h.getLevel();
        var c=h.absolutePos(new BlockPos(7,3,7));
        var s=new net.minecraft.world.entity.projectile.Snowball(w,c.getX()+.5,c.getY()+.5,c.getZ()+.5);
        s.setNoGravity(true);s.setDeltaMovement(.18,0,0);w.addFreshEntity(s);
        var z=Zone.open(w,new Sphere(c,6),null);
        var positions=new java.util.ArrayList<net.minecraft.world.phys.Vec3>();
        for(int i=1;i<=6;i++)h.runAfterDelay(i,()->positions.add(s.position()));
        h.runAfterDelay(7,()->z.setRate(0));
        h.runAfterDelay(16,()->{
            h.assertTrue(s.tickCount==7&&s.getX()>positions.get(5).x,"ballistic clock continued");
            z.rewind(5,1);
        });
        for(int i=0;i<5;i++){
            int frame=i;
            h.runAfterDelay(17+i,()->h.assertTrue(s.position().distanceTo(positions.get(5-frame))<.00001,"reverse trajectory mismatch "+frame));
        }
        h.runAfterDelay(22,()->{Zone.clear(w);h.succeed();});
    }
    @GameTest(template="lab",batch="explosion",timeoutTicks=110)
    public static void explosion(GameTestHelper h){
        var w=h.getLevel();
        var c=h.absolutePos(new BlockPos(7,4,7));
        w.setBlock(c.below(),Blocks.GLASS.defaultBlockState(),3);
        var t=new net.minecraft.world.entity.item.PrimedTnt(w,c.getX()+.5,c.getY()+.2,c.getZ()+.5,null);
        t.setNoGravity(true);t.setDeltaMovement(0,0,0);t.setFuse(7);w.addFreshEntity(t);
        var z=Zone.open(w,new Sphere(c,7),null);
        h.runAfterDelay(4,()->z.setRate(0));
        h.runAfterDelay(15,()->{
            h.assertTrue(t.getFuse()==3&&t.isAlive(),"fuse continued in stasis");
            z.setRate(1);
        });
        h.runAfterDelay(20,()->{
            h.assertTrue(w.getEntity(t.getUUID())==null&&w.getBlockState(c.below()).isAir(),"no blast");
            z.rewind(5,1);
        });
        h.runAfterDelay(26,()->{
            var old=w.getEntity(t.getUUID());
            h.assertTrue(old instanceof net.minecraft.world.entity.item.PrimedTnt primed&&primed.getFuse()==3,"fuse/UUID restoration");
            h.assertTrue(w.getBlockState(c.below()).is(Blocks.GLASS),"blast damage left behind");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="kiln",timeoutTicks=140)
    public static void fireAndFurnace(GameTestHelper h){
        var w=h.getLevel();
        var c=h.absolutePos(new BlockPos(7,3,7));
        w.setBlock(c.below(),Blocks.NETHERRACK.defaultBlockState(),3);
        w.setBlock(c,Blocks.FIRE.defaultBlockState(),3);
        w.setBlock(c.east(3),Blocks.FURNACE.defaultBlockState(),3);
        var furnace=(FurnaceBlockEntity)w.getBlockEntity(c.east(3));
        furnace.setItem(0,new ItemStack(Items.RAW_IRON));furnace.setItem(1,new ItemStack(Items.COAL));
        var z=Zone.open(w,new Sphere(c,5),null);
        z.setRate(0);
        long delay=Agenda.read(z,false).blocks.stream().filter(t->t.pos().equals(c)).findFirst().orElseThrow().triggerTick();
        h.runAfterDelay(45,()->{
            h.assertTrue(w.getBlockState(c).is(Blocks.FIRE),"fire disappeared");
            h.assertTrue(Agenda.read(z,false).blocks.stream().anyMatch(t->t.pos().equals(c)&&t.triggerTick()==delay),"fire scheduler advanced");
            h.assertTrue(furnace.getItem(1).is(Items.COAL),"fuel used during hold");
            z.setRate(4);
        });
        h.runAfterDelay(55,()->{
            int cooked=furnace.saveWithoutMetadata().getShort("CookTime");
            h.assertTrue(cooked==40,"furnace expected 40 ticks, got "+cooked);
            z.rewind(40,4);
        });
        h.runAfterDelay(66,()->{
            h.assertTrue(furnace.getItem(1).is(Items.COAL)&&furnace.saveWithoutMetadata().getShort("CookTime")==0,"fuel/cook time");
            h.assertTrue(Agenda.read(z,false).blocks.stream().anyMatch(t->t.pos().equals(c)&&t.triggerTick()==delay),"fire delay after rewind");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="piston",timeoutTicks=100)
    public static void mechanicalBoundary(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,3,7));
        var piston=c.west(5);
        w.setBlock(piston,Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING,net.minecraft.core.Direction.EAST),3);
        w.setBlock(c.west(4),Blocks.COPPER_BLOCK.defaultBlockState(),3);
        var z=Zone.open(w,new Sphere(c,3),null);
        z.setRate(0);w.setBlock(piston.west(),Blocks.REDSTONE_BLOCK.defaultBlockState(),3);
        h.runAfterDelay(8,()->{
            h.assertTrue(w.getBlockState(c.west(4)).is(Blocks.COPPER_BLOCK) && w.getBlockState(c.west(3)).isAir(),"half-applied piston");
            z.setRate(1);
        });
        h.runAfterDelay(16,()->{
            h.assertTrue(w.getBlockState(c.west(3)).is(Blocks.COPPER_BLOCK),"piston failed to resume");
            z.rewind(8,4);
        });
        h.runAfterDelay(20,()->{
            h.assertTrue(w.getBlockState(c.west(3)).is(Blocks.COPPER_BLOCK),"committed move lost");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="entry",timeoutTicks=80)
    public static void highSpeedEntry(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,3,7));
        var e=drop(w,c.west(6),Items.QUARTZ);
        var z=Zone.open(w,new Sphere(c,3),null);z.setRate(0);
        e.setDeltaMovement(11,0,0);
        h.runAfterDelay(4,()->{
            h.assertTrue(z.area.contains(e)&&e.tickCount==1 && Math.abs(c.getX()-2.5-e.getX())<.01,"tunnelled or failed to freeze: "+e.position());
            z.setRate(1);
        });
        h.runAfterDelay(6,()->{
            h.assertTrue(e.getX()>c.getX()+3,"incoming motion lost");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="partial",timeoutTicks=90)
    public static void partialExplosion(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,4,7));
        var a=c.east(3);var b=c.east(4);
        w.setBlock(a,Blocks.GLASS.defaultBlockState(),3);w.setBlock(b,Blocks.GLASS.defaultBlockState(),3);
        var z=Zone.open(w,new Sphere(c,3),null);
        h.runAfterDelay(3,()->w.explode(null,a.getX()+1,a.getY()+1.1,a.getZ()+.5,3.0f,Level.ExplosionInteraction.TNT));
        h.runAfterDelay(5,()->{
            h.assertTrue(w.getBlockState(a).isAir()&&w.getBlockState(b).isAir(),"fixture did not straddle blast");
            z.rewind(5,2);
        });
        h.runAfterDelay(10,()->{
            h.assertTrue(w.getBlockState(a).is(Blocks.GLASS)&&w.getBlockState(b).isAir(),"partial recovery crossed the surface");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="flow",timeoutTicks=90)
    public static void hopper(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,4,7));
        w.setBlock(c.below(3),Blocks.CHEST.defaultBlockState(),3);
        w.setBlock(c.below(4),Blocks.HOPPER.defaultBlockState(),3);
        var chest=(ChestBlockEntity)w.getBlockEntity(c.below(3));
        var hopper=(HopperBlockEntity)w.getBlockEntity(c.below(4));
        // Reusing a saved lab must not seed this run with the previous emerald.
        hopper.clearContent();chest.clearContent();
        for(var old:w.getEntitiesOfClass(ItemEntity.class,new net.minecraft.world.phys.AABB(c.below(3)).inflate(1)))old.discard();
        chest.setItem(0,new ItemStack(Items.EMERALD));
        var z=Zone.open(w,new Sphere(c,3),null);z.setRate(0);
        h.runAfterDelay(12,()->{
            h.assertTrue(hopper.isEmpty()&&chest.countItem(Items.EMERALD)==1,
                "cross-boundary extraction in stasis, chest "+chest.countItem(Items.EMERALD)+", hopper "+hopper.countItem(Items.EMERALD));
            z.setRate(1);
        });
        h.runAfterDelay(21,()->{
            h.assertTrue(!hopper.isEmpty()&&chest.isEmpty(),"hopper did not transfer");
            z.rewind(9,3);
        });
        h.runAfterDelay(26,()->{
            h.assertTrue(hopper.countItem(Items.EMERALD)==1&&chest.isEmpty(),"export duplicated by rewind");
            hopper.clearContent();
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="external",timeoutTicks=120)
    public static void exportedCraft(GameTestHelper h) {
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,3,7));
        var table=c.west();var marker=c.south();
        w.setBlock(table,Blocks.CRAFTING_TABLE.defaultBlockState(),3);
        w.setBlock(c.north(),Blocks.CHEST.defaultBlockState(),3);
        var chest=(ChestBlockEntity)w.getBlockEntity(c.north());
        chest.setItem(0,new ItemStack(Items.OAK_LOG));
        ServerPlayer p=new net.minecraftforge.common.util.FakePlayer(w,new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"AevumExport"));
        p.moveTo(c.getX()+.5,c.getY(),c.getZ()+.5,0,0);p.setNoGravity(true);w.addNewPlayer(p);
        var z=Zone.open(w,new Sphere(c,4),null);
        h.runAfterDelay(2,()->{
            w.setBlock(marker,Blocks.DIAMOND_BLOCK.defaultBlockState(),3);
            p.containerMenu=ChestMenu.threeRows(1,p.getInventory(),chest);
        });
        h.runAfterDelay(4,()->{
            var m=p.containerMenu;
            m.clicked(0,0,ClickType.QUICK_MOVE,p);
            h.assertTrue(chest.isEmpty()&&p.getInventory().countItem(Items.OAK_LOG)==1,"extraction failed");
        });
        h.runAfterDelay(6,()->{
            p.closeContainer();
            var m=new CraftingMenu(2,p.getInventory(),ContainerLevelAccess.create(w,table));
            p.containerMenu=m;
            int slot=p.getInventory().findSlotMatchingItem(new ItemStack(Items.OAK_LOG));
            m.getSlot(1).set(p.getInventory().removeItem(slot,1));
            m.clicked(0,0,ClickType.PICKUP,p);
            p.closeContainer();
            h.assertTrue(p.getInventory().countItem(Items.OAK_PLANKS)==4,"craft failed");
        });
        h.runAfterDelay(8,()->p.moveTo(c.getX()+6.5,c.getY(),c.getZ()+.5,0,0));
        h.runAfterDelay(10,()->z.rewind(10,2));
        h.runAfterDelay(17,()->{
            h.assertTrue(w.getBlockState(marker).isAir(),"unrelated history was lost");
            h.assertTrue(chest.isEmpty()&&p.getInventory().countItem(Items.OAK_PLANKS)==4&&!z.area.contains(p),"external craft duplicated or player pulled inside");
            Zone.clear(w);w.removePlayerImmediately(p,Entity.RemovalReason.DISCARDED);h.succeed();
        });
    }
    @GameTest(template="lab",batch="shield",timeoutTicks=90)
    public static void frozenExplosion(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,4,7));
        var a=c.east(3);var b=c.east(4);
        w.setBlock(a,Blocks.OAK_PLANKS.defaultBlockState(),3);
        w.setBlock(b,Blocks.GLASS.defaultBlockState(),3);
        var z=Zone.open(w,new Sphere(c,3),null);z.setRate(0);
        h.runAfterDelay(3,()->{
            w.explode(null,a.getX()+1.13,a.getY()+1.12,a.getZ()+.5,3.0f,Level.ExplosionInteraction.TNT);
            h.assertTrue(!w.destroyBlock(a,true),"destroy bypassed locked zone");
        });
        h.runAfterDelay(6,()->{
            h.assertTrue(w.getBlockState(a).is(Blocks.OAK_PLANKS)&&w.getBlockState(b).isAir(),"damage escaped shield");
            h.assertTrue(w.getEntitiesOfClass(ItemEntity.class,z.area.box().inflate(3),i->i.getItem().is(Items.OAK_PLANKS)).isEmpty(),"phantom drop");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="escape",timeoutTicks=90)
    public static void escapedAssembly(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,3,7));
        for(int i=-5;i<=5;i++)for(int j=-2;j<=2;j++)w.setBlock(c.offset(i,-2,j),Blocks.STONE.defaultBlockState(),3);
        var supports=java.util.List.of(c,c.west(),c.east(),c.below());
        for(var pos:supports)w.setBlock(pos,Blocks.IRON_BLOCK.defaultBlockState(),3);
        var z=Zone.open(w,new Sphere(c,3),null);
        // A previous run may have saved its escaped golem outside the lab.
        // Assert both identity and uniqueness for this run, then clean it up.
        var before=w.getEntitiesOfClass(Mob.class,z.area.box().inflate(3),i->i.getType()==EntityType.IRON_GOLEM)
            .stream().map(Entity::getUUID).collect(java.util.stream.Collectors.toSet());
        var created=new java.util.concurrent.atomic.AtomicReference<java.util.UUID>();
        h.runAfterDelay(3,()->w.setBlock(c.above(),Blocks.CARVED_PUMPKIN.defaultBlockState(),3));
        h.runAfterDelay(5,()->{
            var e=Frame.members(z).stream().filter(i->i.getType()==EntityType.IRON_GOLEM&&!before.contains(i.getUUID())).findFirst().orElseThrow();
            created.set(e.getUUID());
            ((Mob)e).setNoAi(true);e.moveTo(c.getX()+5.5,c.getY()-1,c.getZ()+.5);
        });
        h.runAfterDelay(7,()->z.rewind(7,2));
        h.runAfterDelay(13,()->{
            h.assertTrue(supports.stream().allMatch(p->w.getBlockState(p).isAir()),"materials cloned for escaped golem");
            var result=w.getEntitiesOfClass(Mob.class,z.area.box().inflate(3),
                i->i.getType()==EntityType.IRON_GOLEM&&!before.contains(i.getUUID()));
            h.assertTrue(result.size()==1&&result.get(0).getUUID().equals(created.get()),"escaped golem changed or repeated, count "+result.size());
            result.get(0).discard();
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="propagation",timeoutTicks=80)
    public static void propagation(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,4,7));
        var a=drop(w,c,Items.EMERALD);var b=drop(w,c.east(5),Items.APPLE);var d=drop(w,c.west(7),Items.BREAD);
        var z=Zone.open(w,new Sphere(c,6),null);z.spread();
        w.scheduleTick(c.east(5),Blocks.STONE,45);
        h.runAfterDelay(5,()->{
            h.assertTrue(a.tickCount==0&&b.tickCount==5&&d.tickCount==5,"wave reached outer entity early");
            h.assertTrue(!z.clock.area.contains(b)&&z.clock.area.contains(a),"radius mismatch");
            h.assertTrue(Agenda.read(z,false).blocks.stream().anyMatch(t->t.pos().equals(c.east(5))&&t.triggerTick()==40),"outer scheduler frozen early");
        });
        h.runAfterDelay(24,()->{
            h.assertTrue(z.clock.wave==Clock.WAVE && z.clock.area.contains(b),"incomplete expansion");
            h.assertTrue(a.tickCount==0&&b.tickCount>5&&b.tickCount<18&&d.tickCount==24,"spatial hold ages "+a.tickCount+"/"+b.tickCount+"/"+d.tickCount);
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="mind",timeoutTicks=90)
    public static void navigation(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,4,7));
        for(int i=-5;i<=5;i++)for(int j=-2;j<=2;j++)w.setBlock(c.offset(i,-1,j),Blocks.STONE.defaultBlockState(),3);
        Mob a=EntityType.COW.create(w),b=EntityType.SHEEP.create(w);
        a.moveTo(c.getX()+.5,c.getY(),c.getZ()+.5);b.moveTo(c.getX()+4.5,c.getY(),c.getZ()+.5);
        w.addFreshEntity(a);w.addFreshEntity(b);
        var z=Zone.open(w,new Sphere(c,6),null);
        h.runAfterDelay(2,()->{
            a.setTarget(b);
            h.assertTrue(a.getNavigation().moveTo(b,1),"missing path");
            z.setRate(0);
        });
        h.runAfterDelay(7,()->{
            h.assertTrue(a.tickCount==2&&a.getTarget()==b&&!a.getNavigation().isDone(),"AI progressed in hold");
            z.setRate(1);
        });
        h.runAfterDelay(8,()->{a.setTarget(null);a.getNavigation().stop();b.discard();});
        h.runAfterDelay(10,()->z.rewind(3,1));
        h.runAfterDelay(15,()->{
            h.assertTrue(a.getTarget()!=null&&a.getTarget()==w.getEntity(b.getUUID()),"target reference not restored");
            h.assertTrue(a.getNavigation().getPath()!=null&&!a.getNavigation().isDone(),"path not restored");
            h.assertTrue(a.getNavigation().getPath().getTarget().equals(c.east(4)),"wrong destination");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="integration",timeoutTicks=80)
    public static void externalTransfer(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,4,7));
        var from=c.west(2);var to=c.west(5);
        w.setBlock(from,Blocks.CHEST.defaultBlockState(),3);
        w.setBlock(to,Blocks.CHEST.defaultBlockState(),3);
        var in=(ChestBlockEntity)w.getBlockEntity(from);var out=(ChestBlockEntity)w.getBlockEntity(to);
        in.setItem(0,new ItemStack(Items.DIAMOND,3));
        var z=Zone.open(w,new Sphere(c,3),null);z.setRate(0);
        Runnable action=()->out.setItem(0,in.removeItemNoUpdate(0));
        h.runAfterDelay(3,()->{
            h.assertTrue(!TimeAccess.transfer(w,from,to,action)&&out.isEmpty(),"cached write crossed hold");
            z.setRate(1);
        });
        h.runAfterDelay(6,()->h.assertTrue(TimeAccess.transfer(w,from,to,action),"legal export refused"));
        h.runAfterDelay(8,()->z.rewind(6,2));
        h.runAfterDelay(13,()->{
            h.assertTrue(in.isEmpty()&&out.countItem(Items.DIAMOND)==3,"cached export duplicated");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="global",timeoutTicks=90)
    public static void globalClock(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,3,7));
        var lamp=c.east();var power=lamp.above();
        w.setBlock(lamp,Blocks.REDSTONE_LAMP.defaultBlockState(),3);
        w.setBlock(power,Blocks.REDSTONE_BLOCK.defaultBlockState(),3);
        var tnt=new net.minecraft.world.entity.item.PrimedTnt(w,c.getX()+.5,c.getY(),c.getZ()+.5,null);
        tnt.setNoGravity(true);tnt.setDeltaMovement(0,0,0);tnt.setFuse(56);w.addFreshEntity(tnt);
        var z=Zone.open(w,new Sphere(new BlockPos(10_000_000,0,-9_000_000),Sphere.WORLD),null);
        long[] day={0};
        h.runAfterDelay(4,()->{
            w.setBlock(power,Blocks.AIR.defaultBlockState(),3);
            day[0]=w.getDayTime();z.spread();
        });
        h.runAfterDelay(17,()->{
            h.assertTrue(tnt.getFuse()==52 && w.getDayTime()==day[0],"TNT or sky moved");
            h.assertTrue(w.getBlockState(lamp).getValue(RedstoneLampBlock.LIT),"redstone delay expired");
            h.assertTrue(!w.setBlock(c,Blocks.GOLD_BLOCK.defaultBlockState(),3),"unbounded write");
            z.setRate(1);
        });
        h.runAfterDelay(24,()->{
            h.assertTrue(!w.getBlockState(lamp).getValue(RedstoneLampBlock.LIT),"lamp failed to resume");
            h.assertTrue(z.rewind(10,2)==10,"short global history");
        });
        h.runAfterDelay(32,()->{
            h.assertTrue(w.getBlockState(power).is(Blocks.REDSTONE_BLOCK)&&w.getBlockState(lamp).getValue(RedstoneLampBlock.LIT),"lost redstone power");
            h.assertTrue(tnt.getFuse()>=54,"lost synced fuse");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="large",timeoutTicks=70)
    public static void islandRadius(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,3,7));
        var a=drop(w,c,Items.APPLE);var b=drop(w,c.east(5),Items.DIAMOND);
        var z=Zone.open(w,new Sphere(c.west(126),Sphere.ISLAND),null);
        h.assertTrue(z!=null&&z.area.contains(a)&&!z.area.contains(b),"wrong finite radius");
        h.runAfterDelay(3,()->{a.discard();w.setBlock(c.below(),Blocks.GOLD_BLOCK.defaultBlockState(),2);z.setRate(0);});
        h.runAfterDelay(10,()->{
            h.assertTrue(b.tickCount==10,"outer zone was stopped");
            h.assertTrue(z.rewind(10,1)==3,"lost sparse history");
        });
        h.runAfterDelay(15,()->{
            h.assertTrue(w.getEntity(a.getUUID())!=null&&!w.getBlockState(c.below()).is(Blocks.GOLD_BLOCK),"missing restore at radius 126");
            h.assertTrue(b.tickCount==15,"outer zone rewound");
            Zone.clear(w);h.succeed();
        });
    }
    @GameTest(template="lab",batch="wither",timeoutTicks=100)
    public static void witherRitual(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,4,7));
        for(var pos:java.util.List.of(c.below(),c,c.west(),c.east()))w.setBlock(pos,Blocks.SOUL_SAND.defaultBlockState(),3);
        var head=c.above();
        for(var pos:java.util.List.of(head.west(),head.east()))w.setBlock(pos,Blocks.WITHER_SKELETON_SKULL.defaultBlockState(),3);
        var z=Zone.open(w,new Sphere(c,7),null);int[] clock={0};
        java.util.function.Supplier<net.minecraft.world.entity.boss.wither.WitherBoss> lookup=()->
            w.getEntitiesOfClass(net.minecraft.world.entity.boss.wither.WitherBoss.class,z.area.box()).stream().findFirst().orElse(null);
        h.runAfterDelay(4,()->{
            w.setBlock(head,Blocks.WITHER_SKELETON_SKULL.defaultBlockState(),3);
            WitherSkullBlock.checkSpawn(w,head,(SkullBlockEntity)w.getBlockEntity(head));
            h.assertTrue(lookup.get()!=null&&w.getBlockState(c).isAir(),"summoning failed");
        });
        h.runAfterDelay(10,()->{clock[0]=lookup.get().getInvulnerableTicks();z.setRate(0);});
        h.runAfterDelay(18,()->{
            h.assertTrue(clock[0]>0&&lookup.get().getInvulnerableTicks()==clock[0],"formation advanced while held");
            z.rewind(4,1);
        });
        h.runAfterDelay(24,()->{
            h.assertTrue(lookup.get().getInvulnerableTicks()>clock[0],"wither countdown did not reverse");
            z.rewind(6,1);
        });
        h.runAfterDelay(33,()->{
            h.assertTrue(lookup.get()==null&&w.getBlockState(c).is(Blocks.SOUL_SAND)&&w.getBlockState(head).isAir()
                &&w.getBlockState(head.west()).is(Blocks.WITHER_SKELETON_SKULL),"wither assembly did not unwind");
            Zone.clear(w);h.succeed();
        });
    }

    @GameTest(template="lab",batch="timers",timeoutTicks=100)
    public static void scheduledFunctions(GameTestHelper h){
        var w=h.getLevel();
        var q=((net.minecraft.world.level.storage.ServerLevelData)w.getLevelData()).getScheduledEvents();
        var z=Zone.open(w,new Sphere(BlockPos.ZERO,Sphere.ALL),null);
        var fired=new java.util.ArrayList<String>();
        for(String label:java.util.List.of("one","two"))
            q.schedule("aevum:test_"+label,w.getGameTime()+8,(srv,queue,time)->fired.add(label));
        h.runAfterDelay(3,z::spread);
        h.runAfterDelay(16,()->{
            h.assertTrue(fired.isEmpty(),"scheduled functions ran during global hold");
            z.setRate(1);
        });
        h.runAfterDelay(19,()->h.assertTrue(fired.isEmpty(),"timer lost remaining delay"));
        h.runAfterDelay(24,()->{
            h.assertTrue(fired.equals(java.util.List.of("one","two")),"wrong order after resume");
            h.assertTrue(z.rewind(7,1)==7,"timer rewind history missing");
        });
        h.runAfterDelay(34,()->{
            h.assertTrue(fired.size()==2,"callback executed while rewinding");
            h.assertTrue(q.getEventsIds().contains("aevum:test_one"),"timer not restored");
            z.setRate(1);
        });
        h.runAfterDelay(43,()->{
            h.assertTrue(fired.equals(java.util.List.of("one","two","one","two")),"future branch lost callbacks");
            Zone.clear(w);h.succeed();
        });
    }

    @GameTest(template="lab",batch="outsideevents",timeoutTicks=80)
    public static void externalEvents(GameTestHelper h){
        var w=h.getLevel();var c=h.absolutePos(new BlockPos(7,4,7));
        Mob inner=EntityType.COW.create(w),outer=EntityType.COW.create(w);
        var marker=c.east(3);
        w.setBlock(marker,Blocks.GLASS.defaultBlockState(),3);
        for(var mob:java.util.List.of(inner,outer)){
            mob.setNoAi(true);mob.setNoGravity(true);mob.setHealth(4);
            mob.setPos(c.getX()+.5+(mob==outer?6:0),c.getY()+.5,c.getZ()+.5);
            w.addFreshEntity(mob);
        }
        var z=Zone.open(w,new Sphere(c,2),null);
        h.runAfterDelay(3,()->{
            z.setRate(0);
            var before=inner.getDeltaMovement();
            for(var mob:java.util.List.of(inner,outer)){
                mob.heal(2);
                mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED,100));
                mob.knockback(1.2,1,0);
            }
            h.assertTrue(inner.getHealth()==4&&inner.getActiveEffects().isEmpty()&&before.equals(inner.getDeltaMovement()),"external change entered hold");
            h.assertTrue(outer.getHealth()==6&&!outer.getActiveEffects().isEmpty(),"unrelated body frozen");
            w.explode(null,c.getX()+2.4,c.getY()+.5,c.getZ()+.5,3f,Level.ExplosionInteraction.TNT);
            h.assertTrue(w.getBlockState(marker).is(Blocks.GLASS),"blast originated in stopped space");
            z.setRate(1);
            inner.heal(2);
            h.assertTrue(inner.getHealth()==6,"healing failed to resume");
        });
        h.runAfterDelay(7,()->{Zone.clear(w);h.succeed();});
    }

    @GameTest(template="lab",batch="history_storage")
    public static void sharedHistory(GameTestHelper h){
        var w=h.getLevel();
        var pos=h.absolutePos(new BlockPos(6,3,6));
        var second=(pos.getX()&15)==15?pos.west(2):pos.east();
        w.setBlock(pos,Blocks.BARREL.defaultBlockState(),3);
        w.setBlock(second,Blocks.BARREL.defaultBlockState(),3);
        var first=(BarrelBlockEntity)w.getBlockEntity(pos);
        first.setItem(0,new ItemStack(Items.EMERALD,5));
        var chunk=w.getChunkAt(pos);
        var area=new Sphere(pos,4);
        var a=MachineTable.capture(chunk,area,null);
        var b=MachineTable.capture(chunk,area,a);
        h.assertTrue(a==b&&a.entries.size()==2,"identical records should share their storage");
        h.assertTrue(a.retain()==a.bytes&&b.retain()==0,"same bytes billed twice");
        h.assertTrue(a.release()==0,"trimming one owner freed a live record");
        // A machine can change its inventory without calling setChanged().
        first.getItem(0).shrink(2);
        var c=MachineTable.capture(chunk,area,b);
        h.assertTrue(c!=b&&c.entries.get(pos)!=b.entries.get(pos),"a silent mutation was missed");
        h.assertTrue(c.entries.get(second)==b.entries.get(second),"unchanged neighbor was copied");
        first.load(Binary.decode(b.entries.get(pos)));
        h.assertTrue(first.getItem(0).getCount()==5,"snapshot aliases live inventory");
        w.removeBlock(second,false);
        var d=MachineTable.capture(chunk,area,b);
        h.assertTrue(d.entries.size()==1&&d.entries.containsKey(pos),"removed machine survived");
        h.assertTrue(b.release()==b.bytes,"last reference was not released");
        h.succeed();
    }

    @GameTest(template="lab",batch="camera_track")
    public static void playbackClock(GameTestHelper h){
        for(int speed:new int[]{1,2,4,8}){
            var clock=new ViewTrack();
            double prev=0;
            for(int i=0;i<1200;i++){
                double local=(i+.13)/3;
                double t=clock.reverse(local,4800-(i/3)*speed,speed,local%1);
                if(i>0)h.assertTrue(Math.abs((prev-t)-speed/3.)<1e-8,"reverse frame cadence");
                prev=t;
            }
            clock.reset();
            prev=Double.POSITIVE_INFINITY;
            for(int i=0;i<120;i++){
                double local=(i+.6)/4;
                long server=250-(i/4-(i%12<4?1:0))*speed;
                double t=clock.reverse(local,server,speed,local%1);
                h.assertTrue(t<prev,"a delayed packet stalled or reversed the camera");
                prev=t;
            }
        }
        var aim=new ViewTrack.Aim();
        for(int i=0;i<12;i++)aim.append(i/3.,i<6?179:-179,(float)(i/3),0);
        for(int i=1;i<10;i++){
            var at=aim.sample(i/3.);
            h.assertTrue(Math.abs(at.pitch()-(i-1)/3.)<1e-5,"20 Hz angular step");
            h.assertTrue(Math.abs(at.yaw())>=179,"yaw took the long arc");
        }
        aim.truncate(1.5);
        aim.append(2,179,0,0);
        h.assertTrue(aim.sample(2).pitch()==0,"future leaked into a branch");
        h.succeed();
    }

    @GameTest(template="lab",batch="api_lifecycle",timeoutTicks=90)
    public static void publicSession(GameTestHelper h){
        var w=h.getLevel();
        var pos=h.absolutePos(new BlockPos(6,3,6));
        var entity=drop(w,pos,Items.EMERALD);
        var outside=drop(w,pos.east(6),Items.APPLE);
        var first=AevumApi.freeze(w,pos,4,Visuals.NONE).orElseThrow();
        h.assertTrue(first.state().rate()==0&&first.contains(pos)&&!first.contains(pos.east(5)),"immediate stop");
        h.assertTrue(first.rewind(20,1)==0,"empty history");
        h.assertTrue(AevumApi.record(w,pos,4,Visuals.FULL).isEmpty(),"overwrote existing history");
        h.runAfterDelay(5,()->{
            h.assertTrue(entity.tickCount==0&&outside.tickCount>0,"spatial freeze");
            first.resume();
            first.visuals(Visuals.SHELL);
        });
        h.runAfterDelay(11,()->{
            int n=first.state().history();
            h.assertTrue(n>0&&entity.tickCount>0,"resume");
            h.assertTrue(AevumApi.freeze(w,pos,4,Visuals.NONE).isEmpty()&&first.state().history()==n,
                "duplicate freeze erased existing history");
            first.visuals(new Visuals(Visuals.Style.TINT,.6f,false));
            h.assertTrue(first.state().history()==n,"visual change lost history");
            h.assertTrue(first.rewind(1200,2)==n,"history clamp");
        });
        h.runAfterDelay(18,()->{
            h.assertTrue(first.state().rate()==0&&first.state().history()==0,"rewind did not end");
            var replacement=AevumApi.record(w,pos,4,Visuals.FULL,null,AevumApi.Conflict.REPLACE).orElseThrow();
            first.close();
            h.assertTrue(!first.active()&&replacement.active(),"stale close");
            try{first.resume();h.fail("stale session mutated field");}catch(IllegalStateException expected){}
            replacement.close();
            h.succeed();
        });
    }

    @GameTest(template="lab",batch="api_network")
    public static void presentationPackets(GameTestHelper h){
        for(var style:Visuals.Style.values()) {
            var v=new Visuals(style,.375f,style==Visuals.Style.TINT);
            var s=new Network.State(h.getLevel().dimension().location(),new BlockPos(-10,80,100),
                320,-1,917L,.125f,204,124,0,java.util.UUID.randomUUID(),-1,v);
            var buf=new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
            try{
                s.write(buf);
                h.assertTrue(Network.State.read(buf).equals(s)&&buf.readableBytes()==0,"wire roundtrip "+style);
            }finally{buf.release();}
        }
        for(float n:new float[]{Float.NaN,Float.NEGATIVE_INFINITY,1.5f,-.5f}){
            try{new Visuals(Visuals.Style.FULL,n,true); h.fail("bad intensity");}
            catch(IllegalArgumentException expected){}
        }
        h.succeed();
    }

    @GameTest(template="lab",batch="api_commands")
    public static void commandParity(GameTestHelper h){
        var w=h.getLevel();
        var pos=h.absolutePos(new BlockPos(6,3,6));
        var src=w.getServer().createCommandSourceStack().withLevel(w)
            .withPosition(net.minecraft.world.phys.Vec3.atCenterOf(pos)).withSuppressedOutput();
        var dispatch=w.getServer().getCommands().getDispatcher();
        try{
            for(String cmd:new String[]{"freeze none 4","effects tint 0.4 false","play","speed 0.25",
                    "speed 2","stop wave","stop instant","observer clear","status"}){
                int result=dispatch.execute("aevum "+cmd,src);
                h.assertTrue(result==1,"command "+cmd);
                var live=AevumApi.current(w).orElseThrow().state();
                if(cmd.equals("freeze none 4"))h.assertTrue(live.visuals().equals(Visuals.NONE)&&live.rate()==0,"silent stop");
                if(cmd.startsWith("effects"))h.assertTrue(live.visuals().equals(new Visuals(Visuals.Style.TINT,.4f,false)),"style");
                if(cmd.equals("stop instant"))h.assertTrue(live.reached()==4&&live.rate()==0,"instant");
            }
            var first=AevumApi.current(w).orElseThrow();
            var before=first.state();
            h.assertTrue(dispatch.execute("aevum freeze full 3",src)==0,"duplicate freeze was accepted");
            h.assertTrue(first.active() && before.equals(first.state()),"duplicate freeze replaced a field");
            h.assertTrue(dispatch.execute("aevum clear",src)==1,"clear");
            h.assertTrue(AevumApi.current(w).isEmpty(),"left field behind");
            h.assertTrue(dispatch.execute("aevum freeze full 4",src.withPermission(0))==0,"unprivileged command");
        }catch(com.mojang.brigadier.exceptions.CommandSyntaxException e){
            if(Zone.get(w)!=null||!e.getInput().equals("aevum freeze full 4"))h.fail(e.getMessage());
        }finally{Zone.clear(w);}
        h.succeed();
    }

    @GameTest(template="lab",batch="api_group")
    public static void sharedControls(GameTestHelper h){
        var w=h.getLevel();
        var f=AevumApi.global(w,true,Visuals.NONE,null,AevumApi.Conflict.KEEP).orElseThrow();
        var id=java.util.UUID.randomUUID();
        f.observer(id);f.visuals(Visuals.SHELL);f.pause(false);
        for(var level:w.getServer().getAllLevels()){
            var v=AevumApi.current(level).orElseThrow().state();
            h.assertTrue(v.scope()==AevumApi.Scope.ALL&&id.equals(v.observer())&&v.rate()==0&&v.visuals().equals(Visuals.SHELL),"dimension mismatch");
        }
        f.close();
        for(var level:w.getServer().getAllLevels())h.assertTrue(AevumApi.current(level).isEmpty(),"incomplete group clear");
        h.succeed();
    }

}
