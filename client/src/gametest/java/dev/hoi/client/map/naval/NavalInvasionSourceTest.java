package dev.hoi.client.map.naval;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.map.commander.CommanderOrders;
import dev.hoi.client.map.commander.CommanderPanels;
import dev.hoi.client.map.scene.SceneTransportModelTest;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.commander.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;

public final class NavalInvasionSourceTest {
    private NavalInvasionSourceTest() {}
    public static String fill(String key,Map<String,String> values){
        String text=UiCommandLabels.text(key,"");if(text.isEmpty())throw new AssertionError("Missing source label "+key);
        for(var entry:values.entrySet())text=text.replaceAll("\\$"+entry.getKey()+"(\\|[^$]*)?\\$",java.util.regex.Matcher.quoteReplacement(entry.getValue()));
        return text;
    }
    public static String colors(String text){return dev.hoi.client.ui.tooltip.TooltipText.outerColors(text).replace("§Y","§e").replace("§G","§a").replace("§R","§c").replace("§!","§r");}
    public static void run(ClientGameTestContext game,MenuView menu,Consumer<String> serverCommand){
        CommanderHudPayloads.View source;
        try{source=new CommanderHudPayloads.Snapshot(java.nio.file.Files.readString(java.nio.file.Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),"kor-command-panel-army-invasion.json"))).view();}
        catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
        String army=source.cards().stream().filter(c->c.role()==CommanderHudPayloads.Mode.ASSIGN_ARMY&&c.panel()!=null).findFirst().orElseThrow().id();
        int scale=game.computeOnClient(client->client.options.guiScale().get());
        SceneTransportModelTest.atlas(game,serverCommand);
        serverCommand.accept("gamemode spectator @a");serverCommand.accept("time set noon");serverCommand.accept("weather clear");
        serverCommand.accept("tp @a 33 81.2 44.8 180 60");game.waitTicks(10);
        String main=fill("NAVAL_INVASION_LACK_PREPARATION",Map.of("VAL","§R2§!","NEED","§Y21§!"))+"\n\n"+UiCommandLabels.text("NAVAL_INVASION_CANT_TRANSFER","")+"\n"+UiCommandLabels.text("NAVAL_INVASION_CAN_NOT_TRANSFER_THROUGH_TITLE","")
                +fill("NAVAL_INVASION_CAN_NOT_TRANSFER_THROUGH",Map.of("NAME","§Y동해§!","NEEDED","§Y386§!","SUP","§R0§!"))+"\n\n"+fill("UNITS_VIEW_BTN_EXECUTE_TOOLTIP",Map.of("ACTION",UiCommandLabels.text("UNITS_VIEW_BTN_EXECUTE_TOOLTIP_PLAY","")));
        String value=fill("PLAN_VALUE_TITLE",Map.of("VAL","§G70%§!"))+"\n"+UiCommandLabels.text("PLAN_VALUE_ADVANTAGE","")+"\n\n"+fill("PLAN_VALUE_ENEMY_ARMY_INFERIORITY",Map.of("VAL","§G80%§!"))+"\n"+fill("PLAN_VALUE_STILL_PLANNING",Map.of("VAL","§R-10%§!"));
        String detail=ProtocolTooltip.delayed(colors(main),"\n--------------\n",colors(value));
        String label=fill("MAP_ARROWS_LOCALIZATION",Map.of("ORDERNAME","후쿠오카 - ","DIVISIONS",fill("MAP_ARROWS_DIVISIONS_COUNT",Map.of("DIV","2")),"GROUP","1 군"));
        String hint="§Y2§!개 사단이 배정됩니다.",dominance=fill("NAVAL_DOMINANCE_CURRENT_VALUE",Map.of("RATIO","§G0.00%§!","CURRENT","§Y0§!"))+"\n\n"+fill("NAVAL_DOMINANCE_BASE",Map.of("VALUE","§Y0§!"));
        String sea=ProtocolTooltip.delayed(colors(dominance+"\n"+fill("NAVAL_DOMINANCE_CONVOY_RAIDING_DESC",Map.of("VALUE","§R-365§!")).stripLeading()),"\n\n",colors(fill("SEAZONE_MINIMUM_DOMINANCE",Map.of("VALUE","§Y386§!"))+"\n\n"+UiCommandLabels.text("NAVAL_DOMINANCE_RATIO_HEADER","")+"\n"+fill("NAVAL_DOMINANCE_RATIO",Map.of("TAG","§Y[PRC.GetFlag] 중화인민공화국§!","VALUE","§Y247.69§!"))));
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
            game.runOnClient(client->{var box=CommanderHud.boxes().stream().filter(b->b.request()!=null&&b.request().mode()==CommanderHudPayloads.Mode.ASSIGN_ARMY&&b.request().target().equals(army)).findFirst().orElseThrow();if(!CommanderHud.clickAt(box.x()+box.width()/2.,box.y()+box.height()/2.)||CommanderPanels.commandSelection().isEmpty())throw new AssertionError("The army portrait selects the army that draws the invasion");if(!UiCommandLabels.text("CLICK_TO_ASSIGN","").equals("클릭하여 할당"))throw new AssertionError("The empty commander portrait uses the vanilla Korean CLICK_TO_ASSIGN text");});
            game.waitTicks(5);game.takeScreenshot("hoi-invasion-source-selected-2560-gui2");
            game.runOnClient(client->step(client,token,11,"LAND/INVASION",hint,"",List.of()));
            game.getInput().setCursorPos(2240,400);sea(game,queries,"hoi:tfr/region/177",sea);game.waitTicks(2);
            game.runOnClient(client->{if(!CommanderOrders.toolbarHint().equals(hint)||!CommanderOrders.operation().isEmpty())throw new AssertionError("The invasion tool shows the assigned division hint");});
            game.takeScreenshot("hoi-invasion-source-tool-2560-gui2");
            long before=game.computeOnClient(client->queries.getLast().sequence());
            game.runOnClient(client->step(client,token,12,"LAND/INVASION/TARGET","","",List.of()));
            game.waitTicks(40);
            game.runOnClient(client->{if(!CommanderOrders.toolbarHint().isEmpty()||!CommanderOrders.operation().isEmpty()||!NavalSeaHover.text().equals(sea))throw new AssertionError("Choosing the target clears the bar and keeps the sea tooltip");});
            game.runOnClient(client->{NavalSeaHover.accept(new CommanderHudPayloads.SeaHoverTooltip(before,"hoi:tfr/region/177",hint));if(!NavalSeaHover.text().equals(sea))throw new AssertionError("A late reply for the previous tool must be ignored");});
            game.takeScreenshot("hoi-invasion-source-target-2560-gui2");
            game.runOnClient(client->step(client,token,13,"LAND/INVASION/MORE","","후쿠오카",List.of(plan(army,detail,label,true))));
            game.getInput().setCursorPos(1800,300);sea(game,queries,"hoi:tfr/region/177",colors(dominance));game.waitTicks(2);
            game.runOnClient(client->{if(!CommanderOrders.operation().equals("후쿠오카")||NavalInvasionOrders.plans().size()!=1||NavalInvasionOverlay.color(NavalInvasionOrders.plans().getFirst())!=0x6633ff33)throw new AssertionError("The edited draft is named after its target and drawn in the virtual plan colour");});
            game.takeScreenshot("hoi-invasion-source-draft-2560-gui2");
            game.runOnClient(client->{step(client,token,14,"","","",List.of(plan(army,detail,label,false)));CommanderHud.closeSelection();});
            game.getInput().setCursorPos(2500,760);game.waitTicks(10);
            game.takeScreenshot("hoi-invasion-source-panel-2560-gui2");
            int[] hover=game.computeOnClient(client->{
                if(!CommanderPanels.commandSelection().isEmpty())throw new AssertionError("The issued plan is reviewed with the army deselected");
                var drawn=new StringBuilder();for(var glyph:NavalInvasionOverlay.glyphs())glyph.text().accept((index,style,code)->{drawn.appendCodePoint(code);return true;});
                if(!drawn.toString().equals(label))throw new AssertionError("The Busan arrow carries the original label: "+drawn);
                var hits=NavalInvasionOverlay.hits().stream().filter(h->h.id().equals("plan_busan")).toList();
                if(hits.size()<4)throw new AssertionError("The Busan to Fukuoka arrow must be visible");
                var hit=hits.get(hits.size()*3/4);double x=0,y=0;for(int i=0;i<4;i++){x+=hit.corners()[i*2]/4;y+=hit.corners()[i*2+1]/4;}
                if(!NavalInvasionOverlay.tooltip(x,y).equals(detail))throw new AssertionError("The arrow keeps the server tooltip");
                return new int[]{(int)Math.round(x*2),(int)Math.round(y*2)};
            });
            game.getInput().setCursorPos(hover[0],hover[1]);game.waitTicks(3);
            game.takeScreenshot("hoi-invasion-source-arrow-2560-gui2");
            game.waitTicks(40);
            game.takeScreenshot("hoi-invasion-source-value-2560-gui2");
            game.setScreen(()->null);
        }finally{game.runOnClient(client->{NavalSeaHover.queryObserver=null;NavalSeaHover.reset();CommanderHud.reset();CommanderOrders.commandObserver=null;CommanderOrders.selectionObserver=null;ClientCampaignHud.accept(HudPayloads.State.HIDDEN);dev.hoi.client.map.scene.SceneRenderer.clear();client.options.guiScale().set(scale);});}
    }
    private static String dimension(Minecraft client){return client.level.dimension().identifier().toString();}
    private static CommanderNavalInvasion.Plan plan(String army,String detail,String label,boolean editing){return new CommanderNavalInvasion.Plan("plan_busan",army,"a".repeat(64),"DRAFT",new CommanderNavalInvasion.Point(28.5,33.5),new CommanderNavalInvasion.Point(33.5,42.5),List.of(CommanderNavalInvasion.Action.RESERVE),false,detail,List.of(),label,"2개 사단",editing);}
    private static void step(Minecraft client,String token,long revision,String pending,String hint,String operation,List<CommanderNavalInvasion.Plan> plans){
        CommanderOrders.accept(new CommanderOrderPayloads.Context(token,revision,"KOR",dimension(client),pending,hint,operation));
        NavalInvasionOrders.accept(new CommanderNavalInvasion.View(token,revision,"KOR",dimension(client),plans));
    }
    public static void sea(ClientGameTestContext game,List<CommanderHudPayloads.SeaHover> queries,String region,String text){
        game.runOnClient(client->queries.clear());
        for(int tick=0;tick<40;tick++){game.waitTicks(1);if(game.computeOnClient(client->{if(queries.isEmpty())return false;NavalSeaHover.accept(new CommanderHudPayloads.SeaHoverTooltip(queries.getLast().sequence(),region,text));return NavalSeaHover.text().equals(text);}))return;}
        throw new AssertionError("Drawing shows the server tooltip under the cursor");
    }
}
