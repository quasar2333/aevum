package dev.aevum.client;

import dev.aevum.Aevum;
import net.minecraft.client.Minecraft;
import java.lang.reflect.*;
import java.util.*;
import static org.lwjgl.opengl.GL30.*;

/**
 * Oculus carries selected colortex images across frames (TAA, reflections,
 * bloom). Give each world pass its own previous frame on the GPU. These
 * images never become the output of the split shader. The pack decides
 * which attachments survive, and the original texture IDs remain intact.
 */
final class TemporalBuffers {
    private static final long LIMIT=256L<<20;
    private static final boolean enabled=!Boolean.getBoolean("aevum.sharedTemporal");
    private static final List<Pair> planes=new ArrayList<>();
    private static Object owner;
    private static int width,height;
    private static boolean swapped;
    private static final org.joml.Matrix4f oldView=new org.joml.Matrix4f(),oldProjection=new org.joml.Matrix4f();
    private static net.minecraft.world.phys.Vec3 eye;
    private static int stable;
    // A stopped simulation should not keep accumulating jittered TAA history.
    // Keep rendering both passes. Only the inner feedback stops accumulating
    // after it has settled, and any view or projection change restarts it.
    static void view(net.minecraft.world.phys.Vec3 pos,org.joml.Matrix4f view,org.joml.Matrix4f projection){
        var c=dev.aevum.Clock.CLIENT;
        if(c.rate==0&&!c.spreading()&&pos.equals(eye)&&oldView.equals(view)&&oldProjection.equals(projection))stable++;
        else stable=0;
        oldView.set(view);oldProjection.set(projection);eye=pos;
    }
    private static Object field(Object parent,String name) throws ReflectiveOperationException{
        Field f=parent.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(parent);
    }
    private record Pair(int w,int h,int live,int snapshot,int local,int liveFB,int outerFB,int localFB){
        static int attach(int texture){
            int id=glGenFramebuffers();
            glBindFramebuffer(GL_FRAMEBUFFER,id);
            glFramebufferTexture2D(GL_FRAMEBUFFER,GL_COLOR_ATTACHMENT0,GL_TEXTURE_2D,texture,0);
            if(glCheckFramebufferStatus(GL_FRAMEBUFFER)==GL_FRAMEBUFFER_COMPLETE)return id;
            glDeleteFramebuffers(id);return 0;
        }
        static int blank(int w,int h,int format){
            int id=glGenTextures();
            glBindTexture(GL_TEXTURE_2D,id);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_NEAREST);
            glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_NEAREST);
            glTexImage2D(GL_TEXTURE_2D,0,format,w,h,0,GL_RGBA,GL_FLOAT,0L);
            return id;
        }
        static Pair make(int t,int w,int h,int format){
            int a=blank(w,h,format),b=blank(w,h,format);
            var p=new Pair(w,h,t,a,b,attach(t),attach(a),attach(b));
            if(p.liveFB==0||p.outerFB==0||p.localFB==0){p.free();return null;}
            p.blit(p.liveFB,p.localFB);
            return p;
        }
        void blit(int from,int to){
            glBindFramebuffer(GL_READ_FRAMEBUFFER,from);
            glBindFramebuffer(GL_DRAW_FRAMEBUFFER,to);
            glBlitFramebuffer(0,0,w,h,0,0,w,h,GL_COLOR_BUFFER_BIT,GL_NEAREST);
        }
        void enter(){blit(liveFB,outerFB);blit(localFB,liveFB);}
        void leave(){if(stable<6)blit(liveFB,localFB);blit(outerFB,liveFB);}
        void free(){
            glDeleteFramebuffers(liveFB);glDeleteFramebuffers(outerFB);glDeleteFramebuffers(localFB);
            glDeleteTextures(snapshot);glDeleteTextures(local);
        }
    }
    private static void init(Object pipeline,int w,int h){
        clear();owner=pipeline;width=w;height=h;
        int old=glGetInteger(GL_TEXTURE_BINDING_2D);
        try{
            Object targets=field(pipeline,"renderTargets");
            Map<?,?> settings=(Map<?,?>)field(targets,"targetSettingsMap");
            Method get=targets.getClass().getMethod("get",int.class);
            int count=(int)targets.getClass().getMethod("getRenderTargetCount").invoke(targets);
            long bytes=0;
            for(int i=0;i<count;i++){
                Object s=settings.get(i);
                if(s==null||(boolean)s.getClass().getMethod("shouldClear").invoke(s))continue;
                Object t=get.invoke(targets,i);
                if(t==null)continue;
                int id=(int)t.getClass().getMethod("getMainTexture").invoke(t);
                glBindTexture(GL_TEXTURE_2D,id);
                int type=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_RED_TYPE);
                if(type==GL_INT||type==GL_UNSIGNED_INT||type==GL_NONE)continue;
                int x=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_WIDTH);
                int y=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_HEIGHT);
                int f=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_INTERNAL_FORMAT);
                int b=glGetTexLevelParameteri(GL_TEXTURE_2D,0,GL_TEXTURE_RED_SIZE);
                long cost=2L*x*y*(b>16?16:b>8?8:4);
                if(x<1||y<1||cost+bytes>LIMIT)continue;
                var p=Pair.make(id,x,y,f);
                if(p!=null){planes.add(p);bytes+=cost;}
            }
            Aevum.LOG.info("Aevum isolated {} persistent color targets (budgeted {} MiB)",planes.size(),bytes>>20);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError e){
            for(var p:planes)p.free();
            planes.clear();
            Aevum.LOG.warn("Shader pipeline exposes no compatible color history, retaining shared history",e);
        }finally{glBindTexture(GL_TEXTURE_2D,old);}
    }
    static void enter(Object pipeline){
        if(!enabled||pipeline==null||swapped)return;
        var target=Minecraft.getInstance().getMainRenderTarget();
        if(owner!=pipeline||width!=target.width||height!=target.height)init(pipeline,target.width,target.height);
        for(var p:planes)p.enter();
        swapped=true;
        target.bindWrite(true);
    }
    static void leave(){
        if(!swapped)return;
        for(var p:planes)p.leave();
        swapped=false;
    }
    static void clear(){
        leave();stable=0;eye=null;
        for(var p:planes)p.free();
        planes.clear();owner=null;
    }
}
