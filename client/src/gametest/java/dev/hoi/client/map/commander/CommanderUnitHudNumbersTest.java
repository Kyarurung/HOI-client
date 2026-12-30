package dev.hoi.client.map.commander;

import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.map.commander.CommanderUnitHud.CommanderHudBox;
import dev.hoi.client.ui.UiTextOutlineDigitsTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.*;
import javax.imageio.ImageIO;

final class CommanderUnitHudNumbersTest {
    private static final int BACKDROP=0xFFFF00FF;
    private CommanderUnitHudNumbersTest() {}
    static List<String> run(ClientGameTestContext context,String name,boolean hover) {
        var failures=new ArrayList<String>();
        context.setScreen(CommanderTestBackdrop::new);context.getInput().setCursorPos(1,1);context.waitTicks(2);
        context.runOnClient(client->{CommanderUnitHud.reset();CommanderUnitHud.accept(CommanderUnitHudChecks.fixture(client));});context.waitTicks(3);
        var boxes=context.computeOnClient(client->CommanderUnitHud.boxes());
        int pixels=context.computeOnClient(client->client.getWindow().getGuiScale());
        var font=context.computeOnClient(client->{try(var in=client.getResourceManager().getResourceOrThrow(Identifier.parse("minecraft:textures/font/ascii.png")).open()){return ImageIO.read(in);}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}});
        var image=read(context.takeScreenshot("hoi-unit-hud-numbers-"+name));
        if(boxes.size()!=6)failures.add("expected 6 counters, found "+boxes.size());
        for(var box:boxes) {
            var counter=box.counter();String label=counter.key()+" ";
            extent(image,box,boxes,pixels).forEach(text->failures.add(label+text));
            if(counter.navy()) {
                number(image,font,box,pixels,Integer.toString(counter.capitals()),33,3,64,17,edge(59,.5*box.scale()*pixels)).forEach(text->failures.add(label+"capitals "+text));
                number(image,font,box,pixels,Integer.toString(counter.count()-counter.capitals()),33,18,64,32,edge(64,.5*box.scale()*pixels)).forEach(text->failures.add(label+"escorts "+text));
            } else number(image,font,box,pixels,Integer.toString(counter.count()),34,6,57,20,edge(57,.5*box.scale()*pixels)).forEach(text->failures.add(label+text));
        }
        context.runOnClient(client->boxes.forEach(box->pointer(box).forEach(text->failures.add(box.counter().key()+" "+text))));
        if(hover) {
            var army=boxes.stream().filter(box->!box.counter().navy()&&!box.counter().air()).toList();
            var first=army.getFirst();var last=army.getLast();
            int right=(last.x()+last.width())*pixels,bottom=(last.y()+last.height())*pixels-1;
            for(int[] corner:new int[][]{{first.x()*pixels,first.y()*pixels,-1},{right-1,bottom,1}}) {
                int inside=covered(context,corner[0],corner[1]),outside=covered(context,corner[0]+corner[2],corner[1]);
                if(inside<outside+2000)failures.add("hover starts exactly at the drawn corner: "+inside+" against "+outside);
            }
        }
        context.setScreen(()->null);context.waitTicks(2);
        return failures.stream().map(text->name+": "+text).toList();
    }
    static List<String> number(BufferedImage image,BufferedImage font,CommanderHudBox box,int pixels,String value,int left,int top,int right,int bottom,int clear) {
        var failures=new ArrayList<String>();
        double dots=.5*box.scale()*pixels;var shape=shape(font,value);int columns=shape[0].length;
        int size=Math.max(1,(int)(21*dots/Math.max(17,columns)));
        int x0=Integer.MAX_VALUE,y0=Integer.MAX_VALUE,x1=-1,y1=-1,wrong=0;
        for(int y=edge(top,dots);y<edge(bottom,dots);y++)for(int x=edge(left,dots);x<clear;x++) {
            if(white(image.getRGB(box.x()*pixels+x,box.y()*pixels+y))){x0=Math.min(x0,x);y0=Math.min(y0,y);x1=Math.max(x1,x+1);y1=Math.max(y1,y+1);}
        }
        boolean whole=x1-x0==columns*size&&y1-y0==7*size;
        for(int y=0;whole&&y<7*size;y++)for(int x=0;x<columns*size;x++)whole&=white(image.getRGB(box.x()*pixels+x0+x,box.y()*pixels+y0+y))==shape[y/size][x/size];
        if(!whole)failures.add("\""+value+"\" is not drawn with whole "+size+" pixel font dots: "+(x1-x0)+"x"+(y1-y0));
        for(int y=edge(top,dots);y<edge(bottom,dots);y++)for(int x=edge(left,dots);x<clear;x++) {
            int rgb=image.getRGB(box.x()*pixels+x,box.y()*pixels+y);
            double strength=outline(shape,size,x-x0,y-y0);
            if(strength==1?high(rgb)>4:strength>0?white(rgb)||high(rgb)<=4:!white(rgb)&&high(rgb)-low(rgb)<=4)wrong++;
        }
        if(wrong>0)failures.add("\""+value+"\" has "+wrong+" pixels that break its one pixel black edge");
        int above=y0-edge(top,dots),below=edge(bottom,dots)-y1,before=x0-edge(left,dots),after=edge(right,dots)-x1;
        if(Math.abs(above-below)>1||Math.abs(before-after)>1)failures.add("\""+value+"\" is not centred: above "+above+", below "+below+", left "+before+", right "+after);
        if(21*dots>=columns&&(x0<edge(left+1,dots)||x1>edge(right-1,dots)||y0<edge(top+1,dots)||y1>edge(bottom-1,dots)))failures.add("\""+value+"\" leaves the inside of its cell");
        return failures;
    }
    private static List<String> extent(BufferedImage image,CommanderHudBox box,List<CommanderHudBox> boxes,int pixels) {
        var failures=new ArrayList<String>();
        boolean navy=box.counter().navy();double dots=.5*box.scale()*pixels,width=(navy?74:66)*dots,height=(navy?36:27)*dots;
        int ox=box.x()*pixels,oy=box.y()*pixels,x=ox+(int)width/2,y=oy+(int)height/2;
        while(drawn(image,x,oy+(int)height/2))x++;
        if(Math.abs(x-ox-width)>=1||box.width()*pixels<width||box.width()*pixels-width>pixels)failures.add("is "+(x-ox)+" pixels wide in a "+box.width()*pixels+" pixel box");
        if(boxes.stream().noneMatch(other->other.x()==box.x()&&other.y()==box.y()+box.height())) {
            while(drawn(image,ox+(int)width/2,y))y++;
            if(Math.abs(y-oy-height)>=1||box.height()*pixels<height||box.height()*pixels-height>pixels+dots)failures.add("is "+(y-oy)+" pixels high in a "+box.height()*pixels+" pixel box");
        }
        return failures;
    }
    private static List<String> pointer(CommanderHudBox box) {
        var failures=new ArrayList<String>();String key=box.counter().key();
        double left=box.x(),top=box.y(),right=left+box.width(),bottom=top+box.height();
        for(double[] corner:new double[][]{{left,top},{right-.01,top},{left,bottom-.01},{right-.01,bottom-.01}}) {
            if(!CommanderUnitHud.selectAt(corner[0],corner[1])||!CommanderUnitHud.selected().equals(key))failures.add("click misses the corner "+Arrays.toString(corner));
            CommanderUnitHud.selectArea(corner[0],corner[1],corner[0]+.005,corner[1]+.005);
            if(!CommanderUnitHud.selectedKeys().equals(Set.of(key)))failures.add("drag misses the corner "+Arrays.toString(corner));
        }
        for(double[] outside:new double[][]{{left-.01,top},{right,top},{left,top-.01},{left,bottom}}) {
            CommanderUnitHud.selectAt(outside[0],outside[1]);
            if(CommanderUnitHud.selected().equals(key))failures.add("click reaches outside "+Arrays.toString(outside));
        }
        CommanderUnitHud.selectArea(0,0,.01,.01);
        return failures;
    }
    private static int covered(ClientGameTestContext context,int x,int y) {
        context.getInput().setCursorPos(x,y);context.waitTicks(3);
        var image=read(context.takeScreenshot("hoi-unit-hud-hover-"+x+"-"+y));int count=0;
        for(int row=0;row<image.getHeight();row++)for(int column=0;column<image.getWidth();column++)if(drawn(image,column,row))count++;
        return count;
    }
    static boolean[][] shape(BufferedImage font,String value) {
        var columns=new ArrayList<boolean[]>();
        for(char symbol:value.toCharArray())for(int x=0;x<6;x++) {
            var column=new boolean[7];
            for(int y=0;y<7;y++)column[y]=font.getRGB(symbol%16*8+x,symbol/16*8+y)>>>24!=0;
            columns.add(column);
        }
        var shape=new boolean[7][columns.size()-1];
        for(int y=0;y<7;y++)for(int x=0;x<columns.size()-1;x++)shape[y][x]=columns.get(x)[y];
        return shape;
    }
    static double outline(boolean[][] shape,int size,int x,int y) {
        if(lit(shape,size,x,y))return 0;
        double open=1;
        for(int first=0;first<shape[0].length;first+=6) {
            int from=first*size,to=from+5*size;
            open*=1-UiTextOutlineDigitsTest.edge((column,row)->column>=from&&column<to&&lit(shape,size,column,row),x,y);
        }
        return 1-open;
    }
    static boolean lit(boolean[][] shape,int size,int x,int y){return x>=0&&y>=0&&x<shape[0].length*size&&y<shape.length*size&&shape[y/size][x/size];}
    static int edge(int dot,double dots){return (int)Math.ceil(dot*dots-.5);}
    static int high(int rgb){return Math.max(rgb>>16&255,Math.max(rgb>>8&255,rgb&255));}
    private static int low(int rgb){return Math.min(rgb>>16&255,Math.min(rgb>>8&255,rgb&255));}
    static boolean white(int rgb){return low(rgb)>=250;}
    private static boolean drawn(BufferedImage image,int x,int y) {
        int rgb=image.getRGB(x,y);
        return Math.abs((rgb>>16&255)-(BACKDROP>>16&255))>3||Math.abs((rgb>>8&255)-(BACKDROP>>8&255))>3||Math.abs((rgb&255)-(BACKDROP&255))>3;
    }
    static BufferedImage read(Path path){try{return ImageIO.read(path.toFile());}catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}}
    static final class CommanderTestBackdrop extends Screen implements InputSidebarMovement.InputMovementScreen {
        private static boolean registered;
        CommanderTestBackdrop() {
            super(Component.literal("HUD 숫자 검사"));
            if(!registered)HudElementRegistry.attachElementBefore(Identifier.parse("hoi:supply_hub"),Identifier.parse("hoi:test_unit_backdrop"),(g,delta)->{if(Minecraft.getInstance().gui.screen() instanceof CommanderTestBackdrop)g.fill(0,0,g.guiWidth(),g.guiHeight(),BACKDROP);});
            registered=true;
        }
        @Override public boolean allowsMovement(){return true;}
        @Override public int unitHudLeft(){return 0;}
        @Override public boolean isPauseScreen(){return false;}
        @Override public boolean isInGameUi(){return true;}
        @Override public void extractBackground(GuiGraphicsExtractor g,int x,int y,float delta){}
    }
}
