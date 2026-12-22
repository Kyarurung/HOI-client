package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.scene.SceneRenderer;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.protocol.commander.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.menu.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class CommanderFallbackRenderTest {
    private CommanderFallbackRenderTest() {}
    public static void run(ClientGameTestContext game,MenuView menu,java.util.function.Consumer<String> serverCommand){
        CommanderHudPayloads.View source;
        try{source=new CommanderHudPayloads.Snapshot(Files.readString(Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),"kor-command-panel-army.json"))).view();}
        catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
        var card=source.cards().stream().filter(c->c.role()==CommanderHudPayloads.Mode.ASSIGN_ARMY&&c.panel()!=null&&c.panel().armyColor()!=null).findFirst().orElseThrow(()->new AssertionError("Actual army fixture must supply an army colour"));
        String army=card.id();int color=card.panel().armyColor();
        serverCommand.accept("fill -14 63 0 14 63 32 minecraft:stone");
        serverCommand.accept("gamemode spectator @a");serverCommand.accept("tp @a 0 72 0 0 35");
        game.waitTicks(10);
        var area=new ArrayList<MapAtlasScene.Box>();for(int z=2;z<=30;z++)area.add(new MapAtlasScene.Box(-12,64.03f,z,25,.015f,1,0,MapAtlasScene.Material.PLAN_AREA));
        var assigned=new CommanderHudPayloads.PlanPresentation("hoi:plan/fallback",army,"FALLBACK",true,"BALANCED",3,"",List.of(point(-8,10),point(-3,12),point(2,11),point(7,14)),List.of());
        var unassigned=new CommanderHudPayloads.PlanPresentation("hoi:plan/fallback_empty",army,"FALLBACK",true,"BALANCED",0,"",List.of(point(-6,18),point(0,19),point(6,17)),List.of());
        var offensive=new CommanderHudPayloads.PlanPresentation("hoi:plan/offensive",army,"OFFENSIVE",true,"BALANCED",3,"",List.of(point(-8,22),point(8,22)),List.of());
        try{
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})){
                game.getInput().resizeWindow(size[0],size[1]);var token=UUID.randomUUID().toString();var commands=new ArrayList<CommanderOrderPayloads.Command>();String[] dimension=new String[1];
                game.runOnClient(client->{
                    client.options.guiScale().set(2);CommanderHud.reset();AgencyHud.reset();SceneRenderer.clear();
                    ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));
                    CommanderOrders.selectionObserver=p->{};CommanderOrders.commandObserver=commands::add;
                    dimension[0]=client.level.dimension().identifier().toString();
                    CommanderHud.accept(new CommanderHudPayloads.View("KOR",dimension[0],CommanderHudPayloads.Mode.ARMY,source.cards(),source.wings()));
                    CommanderPanels.select(army,false);
                    CommanderOrders.accept(new CommanderOrderPayloads.Context(token,10,"KOR",dimension[0],"LAND/FALLBACK"));
                });
                game.setScreen(MapCursor::new);game.waitTicks(5);
                String suffix=size[0]+"x"+size[1]+"-gui2";var none=read(game.takeScreenshot("hoi-fallback-none-"+suffix));
                game.runOnClient(client->SceneRenderer.receivePlans("KOR",new MapAtlasScene.Page(UUID.randomUUID(),dimension[0],0,1,area),List.of(),List.of(),List.of()));game.waitTicks(3);
                game.runOnClient(client->{if(SceneRenderer.visibleTileCount()==0)throw new AssertionError("Fallback tool must stripe the drawable area");if(!Objects.equals(CommanderPanels.selectedArmyColor(),color))throw new AssertionError("Stripes take the pending army colour");});
                var tool=read(game.takeScreenshot("hoi-fallback-tool-"+suffix));
                int[] cover=cover(none,tool,color);if(cover[0]<size[0]*size[1]/20||cover[1]>cover[0]/100)throw new AssertionError("Stripes let the ground show through at the original half alpha: "+cover[1]+"/"+cover[0]);
                double[] start=game.computeOnClient(client->new double[]{client.gui.screen().width*.3,client.gui.screen().height*.62});
                game.runOnClient(client->{var screen=client.gui.screen();if(!screen.mouseClicked(right(start[0],start[1]),false))throw new AssertionError("Right press starts the fallback line");for(int i=1;i<=10;i++)screen.mouseDragged(right(start[0]+i*14,start[1]-i*(i%2==0?2:4)),14,-3);});
                game.waitTicks(2);var drawing=read(game.takeScreenshot("hoi-fallback-drawing-"+suffix));
                int green=0;for(int y=0;y<drawing.getHeight();y++)for(int x=0;x<drawing.getWidth();x++)if((drawing.getRGB(x,y)&0xffffff)==0x6BCE50)green++;
                if(green<40)throw new AssertionError("Dragging must show the original green virtual line preview: "+green);
                game.runOnClient(client->{var screen=client.gui.screen();int before=commands.size();screen.mouseReleased(right(start[0]+140,start[1]-30));if(commands.size()!=before+1||!commands.getLast().action().equals("MAP")||commands.getLast().rays().size()<2)throw new AssertionError("Releasing the drag sends the drawn rays once");});
                game.runOnClient(client->{CommanderOrders.accept(new CommanderOrderPayloads.Context(token,11,"KOR",dimension[0],""));SceneRenderer.receivePlans("KOR",new MapAtlasScene.Page(UUID.randomUUID(),dimension[0],0,1,List.of()),List.of(),List.of(),List.of(assigned,unassigned,offensive));});
                game.waitTicks(3);
                game.runOnClient(client->{if(SceneRenderer.visibleTileCount()!=2)throw new AssertionError("Only saved fallback lines draw the original X pattern: "+SceneRenderer.visibleTileCount());if(CommanderFallbackOverlay.texture(true)==null||CommanderFallbackOverlay.texture(false)==null)throw new AssertionError("Assigned and unassigned original masks must load");});
                var saved=read(game.takeScreenshot("hoi-fallback-saved-"+suffix));
                int striped=changed(none,tool),lined=changed(none,saved);
                if(striped<size[0]*size[1]/20||lined<size[0]*size[1]/4000||lined>striped/3)throw new AssertionError("Stripes cover the area while drawing and only the X lines remain afterwards: "+striped+"/"+lined);
                game.setScreen(()->null);
            }
        }finally{game.runOnClient(client->{CommanderOrders.commandObserver=null;CommanderOrders.selectionObserver=null;CommanderHud.reset();SceneRenderer.clear();});}
    }
    private static CommanderHudPayloads.PlanPoint point(float x,float z){return new CommanderHudPayloads.PlanPoint(x,64.2f,z);}
    private static MouseButtonEvent right(double x,double y){return new MouseButtonEvent(x,y,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT,0));}
    private static BufferedImage read(Path path){try{return javax.imageio.ImageIO.read(path.toFile());}catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}}
    private static int[] cover(BufferedImage before,BufferedImage after,int color){
        int blended=0,opaque=0;
        for(int y=before.getHeight()/4;y<before.getHeight();y++)for(int x=0;x<before.getWidth();x++){
            int a=before.getRGB(x,y),b=after.getRGB(x,y),shift=16;
            for(int s:new int[]{8,0})if(Math.abs((color>>s&255)-(a>>s&255))>Math.abs((color>>shift&255)-(a>>shift&255)))shift=s;
            int span=(color>>shift&255)-(a>>shift&255);if(Math.abs(span)<60)continue;
            double alpha=((b>>shift&255)-(a>>shift&255))/(double)span;if(alpha>.1){blended++;if(alpha>.6)opaque++;}
        }
        return new int[]{blended,opaque};
    }
    private static int changed(BufferedImage before,BufferedImage after){
        int count=0;
        for(int y=before.getHeight()/4;y<before.getHeight();y++)for(int x=0;x<before.getWidth();x++){int a=before.getRGB(x,y),b=after.getRGB(x,y);if(Math.abs((a>>16&255)-(b>>16&255))+Math.abs((a>>8&255)-(b>>8&255))+Math.abs((a&255)-(b&255))>30)count++;}
        return count;
    }
}
