package dev.hoi.client.map.air;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.map.commander.CommanderOrders;
import dev.hoi.client.map.commander.CommanderPanels;
import dev.hoi.client.map.naval.NavalInvasionSourceTest;
import dev.hoi.client.map.naval.NavalSeaHover;
import dev.hoi.client.map.scene.SceneTransportModelTest;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.commander.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

public final class AirParadropSourceTest {
    private AirParadropSourceTest() {}
    public static void run(ClientGameTestContext game,MenuView menu,Consumer<String> serverCommand){
        CommanderHudPayloads.View source;
        try{source=new CommanderHudPayloads.Snapshot(java.nio.file.Files.readString(java.nio.file.Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),"kor-command-panel-army-assigned.json"))).view();}
        catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
        String army=source.cards().stream().filter(c->c.role()==CommanderHudPayloads.Mode.ASSIGN_ARMY&&c.panel()!=null).findFirst().orElseThrow().id();
        int scale=game.computeOnClient(client->client.options.guiScale().get());
        SceneTransportModelTest.atlas(game,serverCommand);
        serverCommand.accept("gamemode spectator @a");serverCommand.accept("time set noon");serverCommand.accept("weather clear");
        serverCommand.accept("tp @a 21.5 85.4 52 180 60");game.waitTicks(10);
        String label="타이중 - 3개 공수사단 - 9 군 - 수송기 50기",detail="§c공수 작전 준비 완료까지 앞으로 §c3§r/§e7§r일",hint="§Y3§!개 사단이 배정됩니다.";
        String drop="§e공수 강하§r\n§e공수 출발 지점§r을 지정하려면 §a클릭§r하십시오.\n§#B0B0B0반드시 공군기지 및 수송기가 존재하는 지역을 선택해야 합니다.§r\n설정 중이던 명령을 삭제하고 취소하려면 §aESC§r";
        String target=ProtocolTooltip.delayed(dominance("0.00%","0"),"\n\n",NavalInvasionSourceTest.colors(NavalInvasionSourceTest.fill("SEAZONE_MINIMUM_DOMINANCE",Map.of("VALUE","§Y386§!")))),patrol=dominance("76.86%","427");
        var queries=new ArrayList<CommanderHudPayloads.SeaHover>();
        try{
            game.getInput().resizeWindow(2560,1440);var token=UUID.randomUUID().toString();
            game.runOnClient(client->{
                client.options.guiScale().set(2);CommanderHud.reset();AgencyHud.reset();
                ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));
                CommanderOrders.selectionObserver=p->{};CommanderOrders.commandObserver=p->{};NavalSeaHover.queryObserver=queries::add;
                CommanderHud.accept(new CommanderHudPayloads.View("KOR",dimension(client),CommanderHudPayloads.Mode.ARMY,source.cards(),source.wings()));
                step(client,token,10,"","","",List.of());
            });
            game.setScreen(MapCursor::new);game.getInput().setCursorPos(1400,560);game.waitTicks(5);
            game.runOnClient(client->{var box=CommanderHud.boxes().stream().filter(b->b.request()!=null&&b.request().mode()==CommanderHudPayloads.Mode.ASSIGN_ARMY&&b.request().target().equals(army)).findFirst().orElseThrow();if(!CommanderHud.clickAt(box.x()+box.width()/2.,box.y()+box.height()/2.)||CommanderPanels.commandSelection().isEmpty())throw new AssertionError("The army portrait selects the army that draws the paradrop");});
            game.runOnClient(client->step(client,token,11,"LAND/PARADROP",hint,"",List.of()));
            game.getInput().setCursorPos(1110,615);NavalInvasionSourceTest.sea(game,queries,"PARADROP",drop);game.waitTicks(2);
            game.runOnClient(client->{if(!CommanderOrders.toolbarHint().equals(hint)||!CommanderOrders.operation().isEmpty())throw new AssertionError("The paradrop tool shows the assigned division hint");});
            game.takeScreenshot("hoi-paradrop-source-tool-2560-gui2");
            game.runOnClient(client->step(client,token,12,"LAND/PARADROP/TARGET","","",List.of()));
            game.getInput().setCursorPos(1890,860);NavalInvasionSourceTest.sea(game,queries,"hoi:tfr/region/177",target);game.waitTicks(40);
            game.runOnClient(client->{if(!CommanderOrders.toolbarHint().isEmpty()||!CommanderOrders.operation().isEmpty()||!NavalSeaHover.text().equals(target))throw new AssertionError("Choosing the airbase clears the bar and the sea keeps its tooltip");});
            game.takeScreenshot("hoi-paradrop-source-target-2560-gui2");
            game.runOnClient(client->step(client,token,13,"LAND/PARADROP/MORE","","타이중",List.of(plan(army,label,detail,true))));
            game.getInput().setCursorPos(1720,830);NavalInvasionSourceTest.sea(game,queries,"hoi:tfr/region/177",patrol);game.waitTicks(2);
            game.runOnClient(client->{if(!CommanderOrders.operation().equals("타이중")||AirParadropOverlay.plans().size()!=1||AirParadropOverlay.color(AirParadropOverlay.plans().getFirst())!=0xff33ff33)throw new AssertionError("The drawn paradrop is named after its target and drawn in the virtual plan colour");});
            game.takeScreenshot("hoi-paradrop-source-more-2560-gui2");
            game.runOnClient(client->{step(client,token,14,"","","",List.of(plan(army,label,detail,false)));CommanderHud.closeSelection();});
            serverCommand.accept("tp @a 21.5 92.8 56.2 180 60");game.getInput().setCursorPos(2500,760);game.waitTicks(10);
            game.runOnClient(client->{
                drawnLabel("3개 사단");
                if(AirParadropOverlay.color(AirParadropOverlay.plans().getFirst())==0xff33ff33)throw new AssertionError("A closed paradrop tool returns the plan to its army colour");
            });
            game.takeScreenshot("hoi-paradrop-source-2560-gui2");
            serverCommand.accept("tp @a 23.5 76 43 180 60");game.waitTicks(10);
            game.runOnClient(client->drawnLabel(label));
            game.takeScreenshot("hoi-paradrop-source-near-2560-gui2");
            game.setScreen(()->null);
        }finally{game.runOnClient(client->{NavalSeaHover.queryObserver=null;NavalSeaHover.reset();CommanderHud.reset();AirParadropOverlay.reset();CommanderOrders.commandObserver=null;CommanderOrders.selectionObserver=null;ClientCampaignHud.accept(HudPayloads.State.HIDDEN);dev.hoi.client.map.scene.SceneRenderer.clear();client.options.guiScale().set(scale);});}
    }
    private static void drawnLabel(String expected){
        var drawn=new StringBuilder();for(var glyph:AirParadropOverlay.labels)glyph.text().accept((index,style,code)->{drawn.appendCodePoint(code);return true;});
        if(!drawn.toString().equals(expected)||AirParadropOverlay.hits.size()<4)throw new AssertionError("The source-sized paradrop arc must carry the longest label that fits it: "+drawn);
    }
    private static String dominance(String ratio,String value){return NavalInvasionSourceTest.colors(NavalInvasionSourceTest.fill("NAVAL_DOMINANCE_CURRENT_VALUE",Map.of("RATIO","§G"+ratio+"§!","CURRENT","§Y"+value+"§!"))+"\n\n"+NavalInvasionSourceTest.fill("NAVAL_DOMINANCE_BASE",Map.of("VALUE","§Y"+value+"§!")));}
    private static String dimension(Minecraft client){return client.level.dimension().identifier().toString();}
    private static CommanderParadrop.Plan plan(String army,String label,String detail,boolean editing){return new CommanderParadrop.Plan("plan_drop",army,label,"3개 사단",new CommanderParadrop.Point(20,30),new CommanderParadrop.Point(28.1,35.6),false,false,detail,editing);}
    private static void step(Minecraft client,String token,long revision,String pending,String hint,String operation,List<CommanderParadrop.Plan> plans){
        CommanderOrders.accept(new CommanderOrderPayloads.Context(token,revision,"KOR",dimension(client),pending,hint,operation));
        AirParadropOverlay.accept(new CommanderParadrop.View(token,revision,"KOR",dimension(client),plans));
    }
}
