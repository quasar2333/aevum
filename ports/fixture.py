"""Append the Aevum GameTest to a separate test copy of a built release."""
import os, re, subprocess, shutil, sys, zipfile
from sdk import cache, java, root, versions
from resources import release

def fixture(v):
    d=cache/v
    f=int(versions[v]['forge'].split('.')[0])
    if f<51: raise ValueError('The component fixture targets 1.21 and later.')
    src=root.parent/'src/gametest'
    s=(src/'java/dev/aevum/TimeTests.java').read_text()
    s=s[:s.index('    @GameTest(template="lab",batch="boundary"')]+'}\n'
    s=s.replace('@PrefixGameTestTemplate(false)','@GameTestDontPrefix')
    s=re.sub(r'    @GameTest\(template="lab",batch="players".*?\n','',s)
    s=re.sub(r'new net.minecraftforge.common.util.FakePlayer.*?;','h.makeMockServerPlayerInLevel();',s,flags=re.S)
    s=s.replace('w.addNewPlayer(p);','p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);')
    s=s.replace('stack.setHoverName(', 'stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,')
    s=s.replace('.hasCustomHoverName()', '.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)')
    if f>=62:s=s.replace('ClickType.PICKUP','ContainerInput.PICKUP')
    if f>=55:s=s.replace('p.moveTo(', 'p.snapTo(')
    if f>=55:
        s=s.replace('@GameTestHolder','@GameTestNamespace').replace('template="lab",timeoutTicks=','structure="aevum:lab",maxTicks=')
    else:s=s.replace('template="lab"','template="aevum:lab"')
    s=s.replace('chest.setItem(0,new ItemStack(Items.EMERALD,5));','''var original=new ItemStack(Items.EMERALD,5);
        var name=net.minecraft.network.chat.Component.literal("Aevum • 17");
        var key=net.minecraft.core.component.DataComponents.CUSTOM_NAME;
        original.set(key,name);
        chest.setItem(0,original);''')
    s=s.replace('            Zone.clear(w);\n            h.succeed();','''            var recovered=((ChestBlockEntity)w.getBlockEntity(box)).getItem(0);
            h.assertTrue(recovered.getCount()==5 && name.equals(recovered.get(key)),"component rollback");
            Zone.clear(w);
            var field=AevumApi.global(w,false,Visuals.NONE,null,AevumApi.Conflict.KEEP).orElseThrow();
            field.pause(false);
            int age=out.tickCount;
            h.runAfterDelay(4,()->{
                h.assertTrue(out.tickCount==age,"dimension pause");
                field.resume();
                h.runAfterDelay(3,()->{
                    h.assertTrue(out.tickCount>age,"dimension resume");
                    field.close();
                    h.assertTrue(!field.active(),"stale handle");
                    transactions(h);
                });
            });''')
    mod=root/'build/libs'/f'aevum-forge-{v}-{release}.jar'
    lab=d/'fixture'
    lab.mkdir(exist_ok=True)
    (lab/'TimeTests.java').write_text(s)
    subprocess.run([java.parent/'javac','-encoding','UTF-8','-proc:none','--release','21' if f<62 else '25',
                    '-cp',str(mod)+os.pathsep+(d/'classpath').read_text(),'-d',lab,lab/'TimeTests.java'],check=True)
    jar=d/'test/mods/aevum.jar'
    jar.parent.mkdir(exist_ok=True,parents=True)
    shutil.copyfile(mod,jar)
    with zipfile.ZipFile(jar,'a',zipfile.ZIP_DEFLATED) as w:
        w.write(src/'resources/data/aevum/structures/lab.nbt','data/aevum/structure/lab.nbt')
        w.write(lab/'dev/aevum/TimeTests.class','dev/aevum/TimeTests.class')

if __name__=='__main__':
    for version in sys.argv[1:]:fixture(version)
