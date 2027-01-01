package dev.hoi.client.map.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.commander.CommanderOrderPayloads.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class CommanderOrderContextTest {
    private CommanderOrderContextTest() {}
    private static String dimension(Minecraft client){return client.level.dimension().identifier().toString();}
    private static MouseButtonEvent right(double x,double y){return new MouseButtonEvent(x,y,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT,0));}
    private static void show(Minecraft client,View source,Card army,Context context){
        CommanderHud.accept(new View(source.country(),dimension(client),source.branch(),source.cards(),source.wings()));CommanderOrders.accept(context);CommanderPanels.select(army.id(),false);CommanderOrders.selectionChanged();
    }
    private static void answer(List<Check> queries){var query=queries.getLast();CommanderAvailability.accept(new Assessment(query.token(),query.revision(),query.sequence(),query.request(),Map.of("LAND/FRONT",new Decision(true,true,""))));}
    private static CommanderPanels.Hit front(String tooltip){return CommanderPanels.hits().stream().filter(hit->hit.tip().startsWith(tooltip)).findFirst().orElseThrow(()->new AssertionError("Missing front button"));}
    private static void hover(ClientGameTestContext game,String tooltip){var hit=game.computeOnClient(client->front(tooltip));game.getInput().setCursorPos((hit.x()+hit.w()/2.)*2,(hit.y()+hit.h()/2.)*2);game.waitTicks(2);}
    public static void run(ClientGameTestContext game,MenuView menu,Consumer<String> command) {
        String directory=System.getenv("HOI_COMMANDER_PREVIEW");if(directory==null)throw new IllegalStateException("Authoritative commander fixtures are required");
        View source;try{source=new Snapshot(Files.readString(Path.of(directory,"kor-command-panel-army.json"))).view();}catch(java.io.IOException error){throw new java.io.UncheckedIOException(error);}
        var army=source.cards().stream().filter(card->card.role()==Mode.ASSIGN_ARMY&&card.panel()!=null&&!card.panel().members().isEmpty()&&card.panel().controls().stream().anyMatch(control->control.id().equals("FRONT"))).findFirst().orElseThrow();
        String tooltip=UiCommandLabels.withoutShortcuts(army.panel().controls().stream().filter(control->control.id().equals("FRONT")).findFirst().orElseThrow().tooltip());
        var queries=new ArrayList<Check>();var selections=new ArrayList<Selection>();var commands=new ArrayList<Command>();var issued=new Context[1];var renewed=new Context[1];
        try {
            command.accept("gamemode spectator @a");game.getInput().resizeWindow(1280,720);
            game.runOnClient(client->{
                client.options.guiScale().set(2);client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);client.player.setXRot(60);client.player.setYRot(0);ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));CommanderOrders.reset();CommanderHud.reset();CommanderUnitHud.reset();CommanderHud.requestObserver=null;
                CommanderAvailability.queryObserver=queries::add;CommanderOrders.selectionObserver=selections::add;CommanderOrders.commandObserver=commands::add;
                issued[0]=new Context(UUID.randomUUID().toString(),10,"KOR",dimension(client),"");show(client,source,army,issued[0]);answer(queries);
                if(!CommanderOrders.valid()||!CommanderAvailability.reason("LAND/FRONT").isEmpty())throw new AssertionError("The issued context answers the front button before the map changes");
            });
            command.accept("execute in minecraft:the_nether run tp @a 0 128 0");game.waitFor(client->client.level!=null&&dimension(client).equals("minecraft:the_nether"));game.waitTicks(2);
            game.runOnClient(client->{if(CommanderOrders.currentContext()!=null)throw new AssertionError("A dimension change discards the client order context");});
            command.accept("execute in minecraft:overworld run tp @a 0 128 0");game.waitFor(client->client.level!=null&&dimension(client).equals(issued[0].dimension()));game.waitTicks(2);
            game.runOnClient(client->{
                show(client,source,army,issued[0]);int sent=commands.size();
                if(CommanderOrders.valid()||!CommanderAvailability.reason("LAND/FRONT").equals(CommanderAvailability.BLOCKED)||CommanderOrders.map(List.of(new Ray(0,-1,0)))||commands.size()!=sent)throw new AssertionError("The discarded token keeps every order waiting and drops right-click moves");
            });
            game.setScreen(MapCursor::new);game.waitTicks(2);hover(game,tooltip);
            game.runOnClient(client->{if(front(tooltip).tip().contains(CommanderAvailability.BLOCKED))throw new AssertionError("The front tooltip keeps only the original text while waiting");});
            game.takeScreenshot("hoi-order-context-discarded-token-gui2");
            game.runOnClient(client->{
                renewed[0]=new Context(UUID.randomUUID().toString(),0,"KOR",dimension(client),"");CommanderOrders.accept(renewed[0]);CommanderOrders.selectionChanged();
                if(!CommanderOrders.valid()||!selections.getLast().token().equals(renewed[0].token())||!queries.getLast().token().equals(renewed[0].token()))throw new AssertionError("A fresh context republishes the selection and asks again");
                answer(queries);if(!CommanderAvailability.reason("LAND/FRONT").isEmpty())throw new AssertionError("The fresh context answers the front button");
            });
            hover(game,tooltip);game.takeScreenshot("hoi-order-context-fresh-token-gui2");
            game.runOnClient(client->{
                var hit=front(tooltip);int sent=commands.size();CommanderPanels.click(hit.x()+hit.w()/2.,hit.y()+hit.h()/2.);
                if(commands.size()!=sent+1||!commands.getLast().action().equals("LAND/FRONT")||!commands.getLast().token().equals(renewed[0].token()))throw new AssertionError("The front button sends with the fresh token");
                CommanderOrders.accept(new Context(renewed[0].token(),1,"KOR",renewed[0].dimension(),"LAND/FRONT"));answer(queries);
                if(!CommanderOrders.drawsPlanLine()||!CommanderAvailability.reason("LAND/FRONT").isEmpty())throw new AssertionError("The acknowledged front order starts line drawing with an answered check");
            });
            game.getInput().setCursorPos(1280*.78,720*.48);game.waitTicks(2);game.takeScreenshot("hoi-order-context-front-drawing-gui2");
            game.runOnClient(client->{
                CommanderOrders.accept(new Context(renewed[0].token(),2,"KOR",renewed[0].dimension(),""));String unit=army.panel().members().getFirst().id();CommanderUnitHud.selectDivisions(List.of(unit),false);CommanderOrders.selectionChanged();
                var screen=client.gui.screen();double x=screen.width*.78,y=screen.height*.48;int sent=commands.size();screen.mouseClicked(right(x,y),false);screen.mouseReleased(right(x,y));
                if(commands.size()!=sent+1||!commands.getLast().action().startsWith("MAP")||!commands.getLast().token().equals(renewed[0].token())||!commands.getLast().selection().equals(List.of("unit/"+unit)))throw new AssertionError("A right click moves the selected division with the fresh token");
            });
            game.waitTicks(2);game.takeScreenshot("hoi-order-context-right-click-move-gui2");
        } finally {
            game.runOnClient(client->{CommanderAvailability.queryObserver=null;CommanderOrders.selectionObserver=null;CommanderOrders.commandObserver=null;CommanderOrders.reset();CommanderHud.reset();CommanderUnitHud.reset();});game.setScreen(()->null);
        }
    }
}
