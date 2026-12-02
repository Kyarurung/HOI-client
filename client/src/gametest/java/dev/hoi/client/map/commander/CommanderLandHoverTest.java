package dev.hoi.client.map.commander;

import com.google.gson.*;
import dev.hoi.client.map.naval.NavalSeaHover;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.world.phys.Vec3;

public final class CommanderLandHoverTest {
    private CommanderLandHoverTest() {}
    public static void run(ClientGameTestContext game,View source,int[] size)throws java.io.IOException{
        var file=Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),"kor-land-hover.json");var json=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        String unit=json.get("unit").getAsString(),text=json.get("text").getAsString(),suffix=size[0]+"x"+size[1]+"-gui2";var queries=new ArrayList<SeaHover>();
        if(!text.startsWith("§e현재 선택된 £divisions:§r\n")||!text.contains("\n사단(이)가 §e이곳으로 이동§r하게 명령하려면 §a우클릭§r하십시오"))throw new AssertionError("Server land hover fixture must hold the original selection and click lines: "+text);
        try{
            game.runOnClient(client->{CommanderHud.accept(new View(source.country(),client.level.dimension().identifier().toString(),Mode.ARMY,source.cards(),source.wings()));CommanderPanels.showWings(List.of());CommanderUnitHud.selectDivisions(List.of(unit),false);NavalSeaHover.reset();NavalSeaHover.queryObserver=q->{queries.add(q);NavalSeaHover.accept(new SeaHoverTooltip(q.sequence(),"LAND",text));};});
            game.setScreen(MapCursor::new);game.getInput().setCursorPos(size[0]*.70,size[1]*.42);game.waitTicks(6);
            game.runOnClient(client->{if(queries.isEmpty())throw new AssertionError("Selected divisions must request the land hover");if(!NavalSeaHover.text().equals(text)||!CommanderHud.renderedTooltip().equals(text))throw new AssertionError("Exact server land hover must render");var box=CommanderHud.tooltipBounds();if(box==null||box.x()<0||box.y()<0||box.x()+box.width()>size[0]/2||box.y()+box.height()>size[1]/2||Math.abs(box.x()-size[0]*.35)>box.width()+24||Math.abs(box.y()-size[1]*.21)>box.height()+24)throw new AssertionError("Land hover must stay next to the cursor inside the screen");});
            var screenshot=game.takeScreenshot("hoi-land-hover-"+suffix);var bounds=game.computeOnClient(client->CommanderHud.tooltipBounds());Files.writeString(screenshot.resolveSibling(screenshot.getFileName()+".json"),new Gson().toJson(Map.of("tooltip",text,"unit",unit,"province",json.get("province").getAsString(),"x",bounds.x()*2,"y",bounds.y()*2,"width",bounds.width()*2,"height",bounds.height()*2,"responseInjected",true)));
            game.runOnClient(client->{NavalSeaHover.queryObserver=queries::add;NavalSeaHover.reset();NavalSeaHover.point(new Ray(0,-1,0),Vec3.ZERO,"land");NavalSeaHover.tick();var latest=queries.getLast();
                for(String invalid:List.of("sea-1","","AIR_BASE/123","AIR_REGION/456")){NavalSeaHover.accept(new SeaHoverTooltip(latest.sequence(),invalid,text));if(!NavalSeaHover.text().isEmpty())throw new AssertionError("Division selection must ignore a non-land response: "+invalid);}
                NavalSeaHover.point(new Ray(.1,-Math.sqrt(.99),0),Vec3.ZERO,"land");NavalSeaHover.accept(new SeaHoverTooltip(latest.sequence(),"LAND",text));if(!NavalSeaHover.text().isEmpty())throw new AssertionError("Moved cursor must reject the stale land hover");
                for(int n=0;n<4;n++)NavalSeaHover.tick();latest=queries.getLast();NavalSeaHover.accept(new SeaHoverTooltip(latest.sequence(),"LAND",text));if(!NavalSeaHover.text().equals(text))throw new AssertionError("Latest land hover must be accepted");
                CommanderUnitHud.clearSelection();NavalSeaHover.tick();if(!NavalSeaHover.text().isEmpty())throw new AssertionError("Deselection must clear the land hover");});
            game.waitTicks(3);game.runOnClient(client->{if(CommanderHud.renderedTooltip().equals(text))throw new AssertionError("Cleared land hover must not render");});game.takeScreenshot("hoi-land-hover-cleared-"+suffix);
        }finally{game.runOnClient(client->{NavalSeaHover.queryObserver=null;NavalSeaHover.reset();CommanderUnitHud.clearSelection();CommanderHud.accept(new View(source.country(),client.level.dimension().identifier().toString(),Mode.AIR,source.cards(),source.wings()));});game.setScreen(MapCursor::new);}
    }
}
