package dev.hoi.client.map.commander;

import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.map.MapModeHudTest;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudFrameChecks;
import dev.hoi.protocol.commander.CommanderHudPayloads;
import dev.hoi.protocol.map.MapModePayloads;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

final class CommanderVanillaHudTest {
    private static <T> T onServer(ClientGameTestContext game,net.minecraft.server.MinecraftServer server,java.util.function.Supplier<T> action){var pending=server.submit(action);game.waitFor(client->pending.isDone());return pending.join();}
    private static void onServer(ClientGameTestContext game,net.minecraft.server.MinecraftServer server,Runnable action){onServer(game,server,()->{action.run();return true;});}
    private static void hidden(ClientGameTestContext game,boolean cards,String message){
        if(game.computeOnClient(client->CommanderHud.arrived())!=cards||!HudFrameChecks.vanilla(game).isEmpty())throw new AssertionError(message+": "+HudFrameChecks.vanilla(game));
    }
    static void run(ClientGameTestContext game,int[] size,CommanderHudPayloads.View source){
        var server=game.computeOnClient(client->client.getSingleplayerServer());
        var player=onServer(game,server,()->server.getPlayerList().getPlayers().getFirst());
        var dimension=onServer(game,server,()->player.level().dimension());
        var position=onServer(game,server,player::position);
        var gameMode=onServer(game,server,()->player.gameMode.getGameModeForPlayer());
        try{
            game.runOnClient(client->{CommanderHud.accept(new CommanderHudPayloads.View(source.country(),client.level.dimension().identifier().toString(),source.branch(),source.cards(),source.wings(),true));CommanderPanels.select("A",false);});game.setScreen(()->null);game.waitTicks(3);
            if(game.computeOnClient(client->MapModeHud.atlas()))throw new AssertionError("The ordinary world must not be a map");
            hidden(game,true,"Running ordinary-world cards must hide the vanilla HUD");
            game.takeScreenshot("hoi-army-outside-map-hud-hidden-"+size[0]+"x"+size[1]+"-gui2");
            for(Boolean running:new Boolean[]{false,null,true}){
                game.runOnClient(client->CommanderHud.accept(new CommanderHudPayloads.View(source.country(),client.level.dimension().identifier().toString(),source.branch(),source.cards(),source.wings(),running)));game.waitTicks(2);
                game.runOnClient(client->{var u=CommanderLayout.units(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());if(CommanderLayout.cardsBottom(u)!=u.height())throw new AssertionError("Running/paused/legacy HUD visibility and card position must change together");});
                hidden(game,true,"Running/paused/legacy cards must hide the vanilla HUD");
                game.takeScreenshot("hoi-army-outside-map-"+(running==null?"legacy":running?"resumed":"paused")+"-"+size[0]+"x"+size[1]+"-gui2");
            }
            game.runOnClient(client->CommanderHud.reset());game.waitTicks(2);
            hidden(game,false,"A HOI server must keep the vanilla HUD hidden without a map or cards");
            game.takeScreenshot("hoi-army-outside-map-hud-hidden-without-cards-"+size[0]+"x"+size[1]+"-gui2");
            onServer(game,server,()->HudFrameChecks.server(false));game.waitTicks(3);
            if(!HudFrameChecks.vanilla(game).contains(HudFrameChecks.HOTBAR))throw new AssertionError("A server without HOI channels must show the hotbar");
            game.takeScreenshot("hoi-army-other-server-hotbar-"+size[0]+"x"+size[1]+"-gui2");
            onServer(game,server,()->HudFrameChecks.server(true));game.waitTicks(3);
            hidden(game,false,"A HOI server must hide the vanilla HUD again");
            onServer(game,server,()->{
                var map=server.getLevel(ResourceKey.create(Registries.DIMENSION,Identifier.parse("hoi:atlas_army_test")));if(map==null)throw new AssertionError("Synthetic army atlas test dimension must load");
                player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);player.teleportTo(map,0,80,0,Set.of(),0,0,false);
            });
            game.waitFor(client->MapModeHud.atlas()&&!(client.gui.screen() instanceof LevelLoadingScreen));
            hidden(game,false,"Atlas vanilla HUD and messages must stay hidden before commander snapshot arrival");
            game.runOnClient(client->{client.gui.hud.setOverlayMessage(Component.literal("Atlas actionbar probe"),false);});
            game.runOnClient(client->{MapModeHud.accept(new MapModePayloads.State(true));CommanderHud.accept(new CommanderHudPayloads.View(source.country(),client.level.dimension().identifier().toString(),source.branch(),source.cards(),source.wings(),true));CommanderPanels.select("A",false);});game.setScreen(MapCursor::new);game.waitTicks(3);
            game.runOnClient(client->{
                var board=client.level.getScoreboard();var objective=board.addObjective("hoi_map_preview",net.minecraft.world.scores.criteria.ObjectiveCriteria.DUMMY,Component.literal("The Fire Rises"),net.minecraft.world.scores.criteria.ObjectiveCriteria.RenderType.INTEGER,false,net.minecraft.network.chat.numbers.BlankFormat.INSTANCE);
                var names=List.of("날짜: 2022년 12월 31일 23시","게임 속도: X10","Kiruy, 대한민국");for(int i=0;i<names.size();i++){var score=board.getOrCreatePlayerScore(net.minecraft.world.scores.ScoreHolder.forNameOnly("map_row_"+i),objective);score.set(names.size()-i);score.display(Component.literal(names.get(i)));}board.setDisplayObjective(net.minecraft.world.scores.DisplaySlot.SIDEBAR,objective);
                int width=client.getWindow().getGuiScaledWidth(),height=client.getWindow().getGuiScaledHeight();float[] bar=MapModeHudTest.bounds(width,height);
                if(bar[1]<0||bar[1]+bar[3]>height||bar[0]+bar[2]<width)throw new AssertionError("Map mode bar must anchor to the bottom-right corner");
                if(CommanderHud.boxes().stream().anyMatch(b->bar[0]<b.x()+b.width()&&bar[0]+bar[2]>b.x()&&bar[1]<b.y()+b.height()&&bar[1]+bar[3]>b.y()))throw new AssertionError("Map mode bar must not overlap card controls");
                if(source.cards().stream().filter(c->c.id().equals("A")).anyMatch(c->c.panel()==null||!c.panel().commandCaption().equals("전투 계획")))throw new AssertionError("Map fixture must preserve the authoritative command caption at both resolutions");
            });game.waitTicks(2);
            game.takeScreenshot("hoi-army-map-mode-bar-"+size[0]+"x"+size[1]+"-gui2");
            for(Boolean running:new Boolean[]{false,null,true}){
                game.runOnClient(client->CommanderHud.accept(new CommanderHudPayloads.View(source.country(),client.level.dimension().identifier().toString(),source.branch(),source.cards(),source.wings(),running)));game.waitTicks(2);
                hidden(game,true,"Campaign HUD must stay hidden while paused or before start");
                game.runOnClient(client->{var board=client.level.getScoreboard();var objective=board.getObjective("hoi_map_preview");board.getOrCreatePlayerScore(net.minecraft.world.scores.ScoreHolder.forNameOnly("map_row_1"),objective).display(Component.literal("게임 속도: ").append(dev.hoi.protocol.ProtocolCampaignStyle.speed(Boolean.TRUE.equals(running)?"X10":"PAUSED")));});
                game.takeScreenshot("hoi-army-map-"+(running==null?"legacy":running?"resumed":"paused")+"-"+size[0]+"x"+size[1]+"-gui2");
            }
            dev.hoi.client.screen.dialog.DialogEventFrameTest.showHudFixture(game);game.waitTicks(2);hidden(game,true,"Event windows must keep the campaign vanilla HUD hidden");game.takeScreenshot("hoi-map-event-vanilla-hud-hidden-"+size[0]+"x"+size[1]+"-gui2");
            game.setScreen(()->null);game.waitTicks(2);game.takeScreenshot("hoi-map-vanilla-hud-hidden-"+size[0]+"x"+size[1]+"-gui2");
        }finally{
            game.runOnClient(client->{client.gui.hud.setOverlayMessage(Component.empty(),false);var board=client.level.getScoreboard();var objective=board.getObjective("hoi_map_preview");if(objective!=null)board.removeObjective(objective);MapModeHud.reset();});
            onServer(game,server,()->{player.setGameMode(gameMode);player.teleportTo(server.getLevel(dimension),position.x,position.y,position.z,Set.of(),0,0,false);});
            game.waitFor(client->!MapModeHud.atlas()&&!(client.gui.screen() instanceof LevelLoadingScreen));game.setScreen(MapCursor::new);
        }
    }
}
