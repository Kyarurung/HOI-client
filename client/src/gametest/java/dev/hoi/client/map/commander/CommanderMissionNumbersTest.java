package dev.hoi.client.map.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.diplomacy.DiplomacySourceViews;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiNativeFont;
import dev.hoi.client.ui.UiNativeFontChecks;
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
            var placed=game.computeOnClient(client->CommanderBattleMarkers.placed());
            if(placed.size()!=6)failures.add(name+": expected 6 mission icons, found "+placed.size());
            for(var icon:placed) {
                var marker=icon.marker();boolean air=marker.kind()==Kind.AIR_MISSION;String label=name+": "+marker.id();
                if(icon.s()*2!=1) {failures.add(label+" is not drawn dot by dot: "+icon.s()*2);continue;}
                int x=Math.round(icon.x()*2),y=Math.round(icon.y()*2),efficiency=marker.mission().efficiency();
                number(game,image,x,y,marker.value(),air?9:7,35,48).forEach(text->failures.add(label+" count "+text));
                if(efficiency>=0)number(game,image,x,y,efficiency+"%",7,47,60).forEach(text->failures.add(label+" efficiency "+text));
            }
        }
        game.setScreen(()->null);game.runOnClient(client->CommanderBattleMarkers.accept(null));
        return failures;
    }
    private static Marker air(String value,double side) {return CommanderBattleTest.marker(Kind.AIR_MISSION,"air/"+value,side,2,0,0,value,Tone.BALANCED,false,0,"").withMission(new MissionStatus(-1,false,false,List.of()));}
    private static Marker naval(String value,int frame,int efficiency,double side) {return CommanderBattleTest.marker(Kind.MISSION,ART.get(frame),side,2,0,0,value,Tone.BALANCED,false,frame,"").withMission(new MissionStatus(efficiency,false,false,List.of()));}
    private static List<String> number(ClientGameTestContext game,BufferedImage image,int x,int y,String value,int left,int top,int bottom) {
        var failures=new ArrayList<String>();var face=value.length()==5?UiNativeFont.VCR02_10:UiNativeFont.VCR02_14;var text=UiNativeFontChecks.image(game,face,value.replace("§R","").replace("§!",""),value.contains("§R")?0xFFDE5646:0xFFFFFFFF);
        int[] found=UiNativeFontChecks.find(image,text,x+left,y+top,x+39,y+bottom,Integer.MAX_VALUE);
        if(found[2]>0)failures.add("\""+value+"\" has "+found[2]+" pixels that differ from the original "+face);
        int above=found[1]-y-top,below=y+bottom-found[1]-text.getHeight(),before=found[0]-x-left,after=x+39-found[0]-text.getWidth();
        if(Math.abs(above-below)>1||Math.abs(before-after)>1)failures.add("\""+value+"\" is not centred: above "+above+", below "+below+", left "+before+", right "+after);
        return failures;
    }
}
