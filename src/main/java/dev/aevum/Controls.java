package dev.aevum;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.*;
import java.util.Locale;
import dev.aevum.api.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.arguments.EntityArgument;
import java.util.function.ToIntFunction;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import static net.minecraft.commands.Commands.*;

final class Controls {
    static void register(CommandDispatcher<CommandSourceStack> d){
        d.register(literal("aevum").requires(s->s.hasPermission(2) || s.getEntity() instanceof ServerPlayer p
                && s.getServer().isSingleplayerOwner(p.getGameProfile()))
            .executes(c->status(c.getSource()))
            .then(literal("give").executes(c->{
                var p=c.getSource().getPlayerOrException();
                if(!p.getInventory().contains(new net.minecraft.world.item.ItemStack(Aevum.DIAL.get()))){
                    if(!p.addItem(new net.minecraft.world.item.ItemStack(Aevum.DIAL.get())))return tell(c.getSource(),"背包已满");
                }
                return tell(c.getSource(),"手持水晶时计，右键展开投影");
            }))
            .then(literal("status").executes(c->status(c.getSource())))
            .then(literal("island").executes(c->{
                var s=c.getSource();
                if(s.getLevel().dimension()!=net.minecraft.world.level.Level.END){
                    s.sendFailure(Component.literal("主岛预设需要身处末地"));return 0;
                }
                return anchor(s,Sphere.ISLAND,Sphere.PODIUM);
            }))
            .then(literal("global").executes(c->global(c.getSource(),false))
                .then(literal("all").executes(c->global(c.getSource(),true))))
            .then(literal("anchor").executes(c->anchor(c.getSource(),12,null))
                .then(argument("radius",IntegerArgumentType.integer(2,Zone.MAX_RADIUS))
                    .executes(c->anchor(c.getSource(),IntegerArgumentType.getInteger(c,"radius"),null))
                    .then(argument("center",BlockPosArgument.blockPos()).executes(c->anchor(c.getSource(),
                        IntegerArgumentType.getInteger(c,"radius"),BlockPosArgument.getLoadedBlockPos(c,"center"))))))
            .then(literal("stop").executes(c->rate(c.getSource(),0))
                .then(literal("wave").executes(c->rate(c.getSource(),0)))
                .then(literal("instant").executes(c->active(c.getSource(),z->{
                    session(c.getSource()).pause(false);
                    return tell(c.getSource(),"立即静止");
                }))))
            .then(styled("effects")).then(styled("field")).then(styled("freeze"))
            .then(styled("world")).then(styled("all"))
            .then(literal("observer").then(literal("clear").executes(c->observer(c.getSource(),null)))
                .then(argument("player",EntityArgument.player()).executes(c->observer(c.getSource(),
                        EntityArgument.getPlayer(c,"player").getUUID()))))
            .then(literal("play").executes(c->rate(c.getSource(),1)))
            .then(literal("speed").then(argument("rate",FloatArgumentType.floatArg(.0625f,8f))
                .executes(c->rate(c.getSource(),FloatArgumentType.getFloat(c,"rate")))))
            .then(literal("rewind").executes(c->rewind(c.getSource(),5,1))
                .then(argument("seconds",FloatArgumentType.floatArg(.05f,60))
                    .executes(c->rewind(c.getSource(),FloatArgumentType.getFloat(c,"seconds"),1))
                    .then(argument("speed",IntegerArgumentType.integer(1,8)).executes(c->rewind(c.getSource(),
                        FloatArgumentType.getFloat(c,"seconds"),IntegerArgumentType.getInteger(c,"speed"))))))
            .then(literal("free").then(argument("enabled",BoolArgumentType.bool()).executes(c->{
                var p=c.getSource().getPlayerOrException();
                return observer(c.getSource(),BoolArgumentType.getBool(c,"enabled")?p.getUUID():null);
            })))
            .then(literal("clear").executes(c->{
                Zone.clear(c.getSource().getLevel());
                return tell(c.getSource(),"已解除时域并清空历史");
            })));
    }
    private static AevumApi.Session session(CommandSourceStack s){
        return AevumApi.current(s.getLevel()).orElseThrow();
    }
    private static int observer(CommandSourceStack s,java.util.UUID id){
        return active(s,z->{
            session(s).observer(id);
            return tell(s,id==null?"跟随区域时间":"自由观察，倒流仍会恢复背包和经验");
        });
    }
    private static LiteralArgumentBuilder<CommandSourceStack> styled(String op){
        var tree=literal(op);
        for(var style:Visuals.Style.values()){
            var preset=Visuals.preset(style);
            var node=literal(style.name().toLowerCase(Locale.ROOT));
            switch(op){
                case "effects" -> node.executes(c->effects(c.getSource(),preset))
                    .then(argument("intensity",FloatArgumentType.floatArg(0,1))
                        .executes(c->effects(c.getSource(),new Visuals(style,
                            FloatArgumentType.getFloat(c,"intensity"),preset.sound())))
                        .then(argument("sound",BoolArgumentType.bool()).executes(c->effects(c.getSource(),
                            new Visuals(style,FloatArgumentType.getFloat(c,"intensity"),BoolArgumentType.getBool(c,"sound"))))));
                case "world","all" -> node.executes(c->global(c.getSource(),op.equals("all"),preset));
                default -> node.then(argument("radius",IntegerArgumentType.integer(2,Zone.MAX_RADIUS))
                    .executes(c->anchor(c.getSource(),IntegerArgumentType.getInteger(c,"radius"),
                        null,preset,op.equals("freeze")))
                    .then(argument("center",BlockPosArgument.blockPos()).executes(c->anchor(c.getSource(),
                        IntegerArgumentType.getInteger(c,"radius"),BlockPosArgument.getLoadedBlockPos(c,"center"),
                        preset,op.equals("freeze")))));
            }
            tree.then(node);
        }
        return tree;
    }
    static int effects(CommandSourceStack s,Visuals value){
        return active(s,z->{
            session(s).visuals(value);
            return tell(s,"光效 "+value.style()+" · "+value.intensity()+" · 提示音 "+(value.sound()?"开":"关"));
        });
    }
    static int global(CommandSourceStack s,boolean all){return global(s,all,Visuals.FULL);}
    static int global(CommandSourceStack s,boolean all,Visuals value){
        AevumApi.global(s.getLevel(),all,value,s.getEntity()==null?null:s.getEntity().getUUID(),AevumApi.Conflict.REPLACE);
        return tell(s,all?"∞  所有维度开始同步记录":"∞  当前维度开始记录");
    }
    static int anchor(CommandSourceStack s,int radius,BlockPos center){
        return anchor(s,radius,center,Visuals.FULL,false);
    }
    static int anchor(CommandSourceStack s,int radius,BlockPos center,Visuals visuals,boolean freeze) {
        BlockPos pos=center==null?BlockPos.containing(s.getPosition()):center;
        if(freeze && AevumApi.current(s.getLevel()).isPresent()){
            s.sendFailure(Component.literal("已有时域。用 /aevum stop instant 保留记录并立即静止"));
            return 0;
        }
        var owner=s.getEntity()==null?null:s.getEntity().getUUID();
        var field=freeze?AevumApi.freeze(s.getLevel(),pos,radius,visuals,owner)
            :AevumApi.record(s.getLevel(),pos,radius,visuals,owner,AevumApi.Conflict.REPLACE);
        if(field.isEmpty()){s.sendFailure(Component.literal("请检查球心高度和区块加载范围"));return 0;}
        return tell(s,(freeze?"立即静止":"开始记录")+" · "+pos.toShortString()+" · 半径 "+radius+" 格");
    }
    static int active(CommandSourceStack s,ToIntFunction<Zone> action){
        var z=Zone.get(s.getLevel());
        if(z==null) {s.sendFailure(Component.literal("手持时计，右键选区，或输入 /aevum anchor 12"));return 0;}
        return action.applyAsInt(z);
    }
    static int rate(CommandSourceStack s,float rate) {
        return active(s,z->{
            if(rate==0)session(s).pause();else session(s).rate(rate);
            return tell(s,rate==0?(z.area.global()?"全局静止":"静止波展开"):rate==1?"恢复正常流速":rate+" ×");
        });
    }
    static int rewind(CommandSourceStack s,float seconds,int speed){
        return active(s,z->{
            int n=session(s).rewind(Math.round(seconds*20),speed);
            if(n<=0){s.sendFailure(Component.literal("暂无可用历史，先恢复运行并在区域内活动"));return 0;}
            return tell(s,"回溯 "+n+" 刻 · "+speed+" × · 完成后静止");
        });
    }
    static int status(CommandSourceStack s){
        return active(s,z->tell(s,String.format(Locale.ROOT,"%s · %s× · 历史 %.2f 秒 · 跨界保护 %d 次 · %s %.2f · 提示音 %s",
            z.area.global()?(z.area.radius()==Sphere.ALL?"∞ 所有维度":"∞ 当前维度"):"球心 "+z.area.center().toShortString()+" · 半径 "+z.area.radius(),z.clock.rate,z.available()/20f,z.boundaryCuts,z.visuals().style(),z.visuals().intensity(),z.visuals().sound()?"开":"关")));
    }
    static int tell(CommandSourceStack s,String value) {
        s.sendSuccess(()->Component.literal("§b时域 §7· §f"+value),false);
        return 1;
    }
}
