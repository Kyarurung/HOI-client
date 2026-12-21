package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.commander.CommanderOrderPayloads.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.KeyEvent;

final class CommanderInvasionPointsTest {
    private CommanderInvasionPointsTest() {}
    static void run(ClientGameTestContext game,MenuView menu,String directory)throws java.io.IOException {
        var source=new Snapshot(Files.readString(Path.of(directory,"kor-command-panel-area.json"))).view();var army=source.cards().stream().filter(c->c.panel()!=null&&c.panel().controls().stream().anyMatch(control->control.id().equals("AREA_STATES"))).findFirst().orElseThrow();
        var commands=new ArrayList<Command>();var context=new Context[1];game.getInput().resizeWindow(1280,720);
        game.runOnClient(client->{client.options.guiScale().set(2);CommanderOrders.reset();CommanderHud.reset();CommanderUnitHud.reset();ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));CommanderOrders.commandObserver=commands::add;CommanderOrders.selectionObserver=selection->{};CommanderHud.requestObserver=null;String dimension=client.level.dimension().identifier().toString();CommanderHud.accept(new View(source.country(),dimension,source.branch(),source.cards(),source.wings()));context[0]=new Context(UUID.randomUUID().toString(),0,"KOR",dimension,"");CommanderOrders.accept(context[0]);CommanderPanels.select(army.id(),false);});
        game.setScreen(MapCursor::new);game.waitTicks(2);
        game.runOnClient(client->{var screen=client.gui.screen();String token=context[0].token(),dimension=context[0].dimension();CommanderOrders.accept(new Context(token,1,"KOR",dimension,"LAND/INVASION/MORE"));
            if(!CommanderOrders.pointMode()||!CommanderOrders.targetTool()||!CommanderPanels.armyCommandVisible())throw new AssertionError("Extra landing points keep the map target tool of the selected army");
            screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN,0,0));var confirm=commands.getLast();
            if(!confirm.action().equals("CONFIRM")||!confirm.selection().isEmpty()||!confirm.rays().isEmpty()||client.gui.screen()!=screen)throw new AssertionError("Enter approves the drawn invasion without a modal: "+commands);
            CommanderOrders.accept(new Context(token,2,"KOR",dimension,"LAND/INVASION/MORE"));screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE,0,0));var discard=commands.getLast();
            if(!discard.action().equals("DISCARD")||!discard.selection().isEmpty()||!discard.rays().isEmpty()||client.gui.screen()!=screen)throw new AssertionError("Esc deletes the drawn invasion: "+commands);
            CommanderOrders.accept(new Context(token,3,"KOR",dimension,"LAND/INVASION/TARGET"));int sent=commands.size();screen.keyPressed(new KeyEvent(InputConstants.KEY_RETURN,0,0));
            if(commands.size()!=sent)throw new AssertionError("Enter has nothing to approve before the first coast");
            screen.keyPressed(new KeyEvent(InputConstants.KEY_ESCAPE,0,0));if(commands.size()!=sent+1||!commands.getLast().action().equals("CANCEL"))throw new AssertionError("Esc before the first coast only leaves the tool: "+commands);
            CommanderOrders.accept(new Context(token,4,"KOR",dimension,""));
        });
        game.setScreen(()->null);
    }
}
