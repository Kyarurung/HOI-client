package dev.hoi.client.map.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.diplomacy.DiplomacySourceViews;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.protocol.commander.CommanderBattlePayloads.*;
import dev.hoi.protocol.hud.HudPayloads;
import java.awt.image.BufferedImage;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class CommanderMissionNumbersTest {
    private static final List<String> ART=List.of("patrol","strike_force","convoy_raid","convoy_escort");
    private CommanderMissionNumbersTest() {}
    public static List<String> run(ClientGameTestContext game) {
        var failures=new ArrayList<String>();
        for(int[] size:List.of(new int[]{2560,1369},new int[]{2560,1440})) {
            String name=size[0]+"x"+size[1];
            game.getInput().resizeWindow(size[0],size[1]);
            game.runOnClient(client->{client.options.guiScale().set(2);ClientCampaignHud.accept(HudPayloads.State.of("KOR",DiplomacySourceViews.hud()));CommanderHud.reset();CommanderUnitHud.reset();});
            game.setScreen(MapCursor::new);game.getInput().setCursorPos(2,size[1]-3);game.waitTicks(3);
            game.runOnClient(client->CommanderBattleMarkers.accept(new Markers(client.level.dimension().identifier().toString(),List.of(air("84",-10),air("120",-6),naval("1/3",0,75,-2),naval("§R0/2§!",1,-1,2),naval("4/4",2,-1,6),naval("12/34",3,100,10)))));
            game.waitTicks(3);game.takeScreenshot("hoi-mission-numbers-map-"+name);
            game.setScreen(CommanderUnitHudNumbersTest.CommanderTestBackdrop::new);game.waitTicks(3);
            var image=CommanderUnitHudNumbersTest.read(game.takeScreenshot("hoi-mission-numbers-"+name));
            var font=CommanderUnitHudPicturesTest.texture(game,"minecraft:textures/font/ascii.png");
            var placed=game.computeOnClient(client->CommanderBattleMarkers.placed());
            if(placed.size()!=6)failures.add(name+": expected 6 mission icons, found "+placed.size());
            for(var icon:placed) {
                var marker=icon.marker();boolean air=marker.kind()==Kind.AIR_MISSION;String label=name+": "+marker.id();
                if(icon.s()*2!=1) {failures.add(label+" is not drawn dot by dot: "+icon.s()*2);continue;}
                int x=Math.round(icon.x()*2),y=Math.round(icon.y()*2),efficiency=marker.mission().efficiency();
                var art=new BufferedImage(64,64,BufferedImage.TYPE_INT_ARGB);var layers=art.createGraphics();
                layers.drawImage(art(game,air?"air_mission/background":"mission/"+ART.get(marker.frame())),0,0,null);
                if(efficiency>=0)layers.drawImage(art(game,"mission/efficiency_bg"),4,47,null);
                layers.dispose();
                number(image,font,art,x,y,marker.value().replace("§R","").replace("§!",""),air?9:7,35,48).forEach(text->failures.add(label+" count "+text));
                if(efficiency>=0)number(image,font,art,x,y,efficiency+"%",7,47,60).forEach(text->failures.add(label+" efficiency "+text));
            }
        }
        game.setScreen(()->null);game.runOnClient(client->CommanderBattleMarkers.accept(null));
        return failures;
    }
    private static Marker air(String value,double side) {return CommanderBattleTest.marker(Kind.AIR_MISSION,"air/"+value,side,2,0,0,value,Tone.BALANCED,false,0,"").withMission(new MissionStatus(-1,false,false,List.of()));}
    private static Marker naval(String value,int frame,int efficiency,double side) {return CommanderBattleTest.marker(Kind.MISSION,ART.get(frame),side,2,0,0,value,Tone.BALANCED,false,frame,"").withMission(new MissionStatus(efficiency,false,false,List.of()));}
    private static BufferedImage art(ClientGameTestContext game,String name) {return CommanderUnitHudPicturesTest.texture(game,"hoi:textures/gui/commander/battle/map/"+name+".png");}
    private static List<String> number(BufferedImage image,BufferedImage font,BufferedImage art,int x,int y,String value,int left,int top,int bottom) {
        var failures=new ArrayList<String>();var shape=CommanderUnitHudNumbersTest.shape(font,value);
        int rows=bottom-top-2,columns=37-left,x0=0,y0=0,wrong=Integer.MAX_VALUE;
        for(int startY=0;startY<=rows-shape.length;startY++)for(int startX=0;startX<=columns-shape[0].length;startX++) {
            int found=0;
            for(int row=0;row<rows;row++)for(int column=0;column<columns;column++) {
                int shown=image.getRGB(x+left+1+column,y+top+1+row),under=art.getRGB(left+1+column,top+1+row);
                boolean lit=CommanderUnitHudNumbersTest.lit(shape,1,column-startX,row-startY);
                if(lit?CommanderUnitHudNumbersTest.high(shown)<=4||!differs(shown,under,0):differs(shown,under,CommanderUnitHudNumbersTest.outline(shape,1,column-startX,row-startY)))found++;
            }
            if(found<wrong) {wrong=found;x0=startX;y0=startY;}
        }
        if(wrong>0)failures.add("\""+value+"\" has "+wrong+" pixels that are not its whole pixel font dots and their one pixel edge");
        int below=rows-y0-shape.length,after=columns-x0-shape[0].length;
        if(Math.abs(y0-below)>1||Math.abs(x0-after)>1)failures.add("\""+value+"\" is not centred: above "+y0+", below "+below+", left "+x0+", right "+after);
        return failures;
    }
    private static boolean differs(int shown,int art,double edge) {
        int alpha=art>>>24;
        for(int shift=0;shift<24;shift+=8)if(Math.abs((shown>>shift&255)-((art>>shift&255)*alpha+(0xFF00FF>>shift&255)*(255-alpha))/255*(1-edge))>4)return true;
        return false;
    }
}
