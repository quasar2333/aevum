package dev.aevum.client;

import com.mojang.blaze3d.systems.RenderSystem;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.opengl.*;

/** High resolution typesetting for the instrument. All art is drawn at runtime. */
final class Engraving implements AutoCloseable {
    static final int GOLD=0xd2e7ff, PALE=0xf1faff, ICE=0x8ce6ec, WHITE=0xe2f1f6, GRAY=0x91acbc, LINE=0x344959;
    static final String SERIF=choose(false,"Baskerville","Georgia","Bodoni MT","DejaVu Serif","Serif");
    static final String FACE=choose(true,"PingFang SC","Microsoft YaHei UI","Microsoft YaHei","Noto Sans CJK SC","WenQuanYi Micro Hei","Heiti SC","Dialog");
    static final String TITLE=choose(true,"Songti SC","STSong","SimSun","Noto Serif CJK SC",FACE);
    static final boolean han=new Font(FACE,0,18).canDisplay('域');
    static final String LITE=choose(false,"Avenir Next","Segoe UI","SansSerif");
    static String tr(String cn,String en){return han?cn:en;}
    private static String choose(boolean chinese,String... fonts){
        for(String f:fonts){
            var font=new Font(f,0,24);
            if((f.equals("Dialog")||!font.getFamily().equals("Dialog"))&&(!chinese||font.canDisplay('域')))return f;
        }
        return "Dialog";
    }
    private final BufferedImage img;
    private final int[] data;
    private final DynamicTexture surface;
    Graphics2D g;
    Engraving(int w,int h){
        img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        data=((DataBufferInt)img.getRaster().getDataBuffer()).getData();
        surface=new DynamicTexture(w,h,true);
        surface.setFilter(true,false);
    }
    void start(){
        Arrays.fill(data,0);
        g=img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING,RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
    }
    void upload(){
        g.dispose();g=null;
        RenderSystem.activeTexture(GL13.GL_TEXTURE0);surface.bind();
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT,4);GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH,0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS,0);GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS,0);
        GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D,0,0,0,img.getWidth(),img.getHeight(),GL12.GL_BGRA,GL12.GL_UNSIGNED_INT_8_8_8_8_REV,data);
    }
    int texture(){return surface.getId();}
    @Override public void close(){surface.close();img.flush();}
    void stroke(float w,int col){g.setStroke(new BasicStroke(w,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.setColor(new Color(col));}
    void line(double x,double y,double u,double v,float w,int color){
        stroke(w,color);g.draw(new Line2D.Double(x,y,u,v));
    }
    void diamond(int x,int y,int w,int h,int color,boolean solid){
        var p=new Polygon(new int[]{x,x+w,x,x-w},new int[]{y-h,y,y+h,y},4);
        stroke(1.5f,color);if(solid)g.fill(p);else g.draw(p);
    }
    void rect(int x,int y,int w,int h,int color,float thickness){
        int r=7;
        var p=new Polygon(new int[]{x+r,x+w-r,x+w,x+w,x+w-r,x+r,x,x},new int[]{y,y,y+r,y+h-r,y+h,y+h,y+h-r,y+r},8);
        if(thickness==0){g.setColor(new Color(color,true));g.fill(p);}
        else {stroke(thickness,color);g.draw(p);}
    }
    void circle(int x,int y,int r,int col,float size){
        stroke(size,col);g.draw(new Ellipse2D.Float(x-r,y-r,2*r,2*r));
    }
    void text(String s,String face,int size,int x,int y,int col,float align){
        var f=new Font(face,Font.PLAIN,size);
        g.setFont(f);g.setColor(new Color(col));
        var bounds=f.getStringBounds(s,g.getFontRenderContext());
        g.drawString(s,x-(float)bounds.getWidth()*align,(float)y);
    }
    void label(String s,int size,int x,int y,int col){text(s,FACE,size,x,y,col,0);}
    void center(String s,int size,int x,int y,int col){text(s,FACE,size,x,y,col,.5f);}
    void detail(String s,int x,int y,int col){text(s,LITE,15,x,y,col,0);}
    void emblem(int x,int y,int r,int col){
        circle(x,y,r,col,1.4f);
        diamond(x,y,r*2/3,r+7,col,false);
        g.rotate(Math.PI*.5,x,y);diamond(x,y,r/4,r+6,col,false);g.rotate(-Math.PI*.5,x,y);
        diamond(x,y,r/4,r*3/5,col,true);
    }
    static final ResourceLocation badge=ResourceLocation.fromNamespaceAndPath("aevum","dial_hud");
    static Engraving hud;
    static String previous="";
    static void hud(GuiGraphics screen){
        var mc=Minecraft.getInstance();
        if(hud==null){
            hud=new Engraving(536,114);mc.getTextureManager().register(badge,hud.surface);
        }
        var c=ClientTime.C;
        String value=ClientTime.fmt(ClientTime.frames/20f);
        String state=tr(ClientTime.name(),c.rate<0?"REWIND":c.rate==0?"HOLD":c.rate==1?"REC":"RATE");
        int accent=ClientTime.color();
        String key=state+c.rate+"/"+value+"/"+c.area.radius();
        if(!previous.equals(key)){
            var a=hud;
            a.start();
            a.g.setPaint(new GradientPaint(9,0,new Color(0xed071424,true),527,0,new Color(0xa0091524,true)));
            a.g.fillPolygon(new int[]{3,28,508,533,508,28},new int[]{57,6,6,57,108,108},6);
            a.line(36,6,500,6,2,GOLD);a.line(36,108,500,108,1.5f,LINE);
            a.emblem(65,57,31,accent);a.circle(65,57,42,LINE,1.4f);
            a.label(state,33,130,49,accent);
            a.text((c.global()?"∞":"R "+c.area.radius())+"    /    "+(c.rate==0?"0":Math.abs(c.rate))+"×",LITE,23,131,87,WHITE,0);
            a.text(value+" s",SERIF,46,481,72,PALE,1);
            a.line(36,108,36+464*Math.min(1,ClientTime.frames/1200f),108,3,accent);
            a.upload();previous=key;
        }
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        screen.blit(badge,7,7,134,29,0,0,536,114,536,114);
        RenderSystem.disableBlend();
    }
}
