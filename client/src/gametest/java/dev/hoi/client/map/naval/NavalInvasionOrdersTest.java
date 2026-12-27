package dev.hoi.client.map.naval;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.map.commander.CommanderOrders;
import dev.hoi.client.map.commander.CommanderPanels;
import dev.hoi.client.map.commander.CommanderUnitHover;
import dev.hoi.client.map.commander.CommanderUnitHud;
import dev.hoi.client.map.scene.SceneArrowMesh;
import dev.hoi.protocol.commander.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import dev.hoi.protocol.unit.UnitHud;
import dev.hoi.protocol.unit.UnitHudHover;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

public final class NavalInvasionOrdersTest {
    private static String army;
    private static final String READY="§c상륙 작전 준비 완료까지 앞으로 §c2§r/§e21§r 일.",EXECUTE="§a클릭§r하여 §e전체 작전§r의 실행을 §e활성화§r하십시오.\n§aShift + 클릭§r 후 §e원하는 명령을 클릭§r하여 실행을 전환하십시오.",VALUE="§a계획 예상값: 70%§r",LABEL="후쿠오카 - 2개 사단 - 1 군",BRIEF="2개 사단";
    private static final String DETAIL=READY+"\n\n"+EXECUTE+dev.hoi.protocol.ProtocolTooltip.DELAYED+"\n\n"+VALUE;
    private NavalInvasionOrdersTest() {}
    private static CommanderNavalInvasion.Plan plan(String id,String phase,boolean ready,double x,CommanderNavalInvasion.Point... landings){
        var actions=switch(phase){case "DRAFT"->List.of(CommanderNavalInvasion.Action.RESERVE);case "RESERVED"->List.of(CommanderNavalInvasion.Action.LAUNCH,CommanderNavalInvasion.Action.UNRESERVE);default->List.of(CommanderNavalInvasion.Action.ABORT);};
        return new CommanderNavalInvasion.Plan(id,army,"a".repeat(64),phase,new CommanderNavalInvasion.Point(x,8),new CommanderNavalInvasion.Point(x+3,18),actions,ready,DETAIL,List.of(landings),LABEL,BRIEF,false);
    }
    private static boolean arrow(double x,double y){return NavalInvasionOverlay.hits().stream().anyMatch(hit->hit.contains(x,y));}
    private static void icon(ClientGameTestContext game,String token,List<CommanderOrderPayloads.Command> commands){
        game.runOnClient(client->{
            String dimension=client.level.dimension().identifier().toString();commands.clear();
            CommanderOrders.accept(new CommanderOrderPayloads.Context(token,14,"KOR",dimension,""));
            NavalInvasionOrders.accept(new CommanderNavalInvasion.View(token,14,"KOR",dimension,List.of(plan("plan_first","DRAFT",false,-4))));
            var path=NavalInvasionOverlay.extract().getFirst().path();var at=path.at(path.length()/2);
            CommanderUnitHover.queryObserver=request->CommanderUnitHover.accept(new UnitHudHover.Tooltip(request.sequence(),"§e대한민국§r의 보병사단 §e2§r개",""));
            CommanderUnitHud.accept(new UnitHud.Snapshot(dimension,List.of(new UnitHud.Counter("own","KOR","infantry",2,at[0],SceneArrowMesh.surface(at[0],at[2])-3.1,at[2],.5,1,0,UnitHud.Status.IDLE).withAllegiance(UnitHud.Allegiance.OURS))));
        });
        game.waitTicks(3);
        double[] point=game.computeOnClient(client->{
            var box=CommanderUnitHud.boxes().getFirst();var inside=new ArrayList<double[]>();
            for(int y=box.y();y<box.y()+box.height();y++)for(int x=box.x();x<box.x()+box.width();x++)if(arrow(x,y)&&arrow(x+1,y)&&arrow(x,y+1)&&arrow(x+1,y+1))inside.add(new double[]{x,y});
            if(inside.isEmpty())throw new AssertionError("The counter must lie over the arrow: "+box);return inside.get(inside.size()/2);
        });
        game.getInput().setCursorPos(point[0]*2,point[1]*2);game.waitTicks(6);game.takeScreenshot("hoi-invasion-map-under-counter");
        game.runOnClient(client->{
            var failures=new ArrayList<String>();if(!CommanderHud.renderedTooltip().isEmpty())failures.add("the arrow under the counter shows a second tooltip: "+CommanderHud.renderedTooltip());
            NavalInvasionOrders.begin(List.of(army),false);if(!arrow(point[0],point[1])||!NavalInvasionOrders.targeting())throw new AssertionError("The arrow must lie under the mouse and the execute tool must be on before the click");
            var click=new MouseButtonEvent(point[0],point[1],new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));client.gui.screen().mouseClicked(click,false);client.gui.screen().mouseReleased(click);
            if(!commands.isEmpty())failures.add("a click on the counter executes the landing below it: "+commands);
            if(!CommanderPanels.commandSelection().equals(List.of("own|infantry")))failures.add("a click on the counter does not select it: "+CommanderPanels.commandSelection());
            CommanderUnitHud.reset();CommanderUnitHover.queryObserver=null;CommanderUnitHover.reset();
            if(!failures.isEmpty())throw new AssertionError("Invasion arrow below a counter: "+String.join("; ",failures));
        });
    }
    private static void card(ClientGameTestContext game,java.util.function.Consumer<String> serverCommand){
        serverCommand.accept("tp @a -3 72 8 0 35");game.waitTicks(10);
        int[] point=game.computeOnClient(client->{
            var inside=new ArrayList<int[]>();
            for(int y=0;y<client.getWindow().getGuiScaledHeight();y++)for(int x=0;x<client.getWindow().getGuiScaledWidth();x++)if(arrow(x,y)&&CommanderHud.covers(x,y))inside.add(new int[]{x,y});
            if(inside.isEmpty())throw new AssertionError("The commander cards must lie over the arrow");return inside.get(inside.size()/2);
        });
        game.getInput().setCursorPos(point[0]*2,point[1]*2);game.waitTicks(6);game.takeScreenshot("hoi-invasion-map-under-card");
        game.runOnClient(client->{
            if(!NavalInvasionOverlay.tooltip(point[0],point[1]).isEmpty()||CommanderHud.renderedTooltip().contains(LABEL))throw new AssertionError("The arrow behind a commander card shows its tooltip: "+CommanderHud.renderedTooltip());
        });
        serverCommand.accept("tp @a 0 72 0 0 35");game.waitTicks(10);
    }
    public static void run(ClientGameTestContext game,MenuView menu,java.util.function.Consumer<String> serverCommand){
        CommanderHudPayloads.View source;
        try{source=new CommanderHudPayloads.Snapshot(java.nio.file.Files.readString(java.nio.file.Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),"kor-command-panel-army.json"))).view();}
        catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
        army=source.cards().stream().filter(c->c.role()==CommanderHudPayloads.Mode.ASSIGN_ARMY&&c.panel()!=null).findFirst().orElseThrow().id();
        serverCommand.accept("fill -10 63 0 10 63 25 minecraft:stone");
        serverCommand.accept("gamemode spectator @a");serverCommand.accept("tp @a 0 72 0 0 35");
        game.waitTicks(10);
        int scale=game.computeOnClient(client->client.options.guiScale().get());
        boolean before="1".equals(System.getenv("HOI_CAPTURE_BEFORE"));
        try{
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})){
                game.getInput().resizeWindow(size[0],size[1]);var commands=new ArrayList<CommanderOrderPayloads.Command>();var token=UUID.randomUUID().toString();
                game.runOnClient(client->{
                    client.options.guiScale().set(2);CommanderHud.reset();AgencyHud.reset();
                    ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));
                    CommanderOrders.selectionObserver=p->{};CommanderOrders.commandObserver=commands::add;
                    String dimension=client.level.dimension().identifier().toString();
                    CommanderHud.accept(new CommanderHudPayloads.View("KOR",dimension,CommanderHudPayloads.Mode.ARMY,source.cards(),source.wings()));
                    CommanderOrders.accept(new CommanderOrderPayloads.Context(token,10,"KOR",dimension,""));
                    NavalInvasionOrders.accept(new CommanderNavalInvasion.View(token,10,"KOR",dimension,List.of(plan("plan_first","DRAFT",false,-4,new CommanderNavalInvasion.Point(-7,18)),plan("plan_second","DRAFT",false,4))));
                });
                game.setScreen(MapCursor::new);game.waitTicks(5);
                if(!before)game.runOnClient(client->{if(NavalInvasionOverlay.texture()==null||NavalInvasionOverlay.hits().isEmpty())throw new AssertionError("Original invasion arrow must render before input");
                    var ends=NavalInvasionOverlay.extract().stream().filter(m->m.plan().id().equals("plan_first")).map(m->{var v=m.tile().vertices();double main=Double.MAX_VALUE,extra=Double.MAX_VALUE;for(int i=0;i<v.length;i+=8){main=Math.min(main,Math.hypot(v[i]+1,v[i+2]-18));extra=Math.min(extra,Math.hypot(v[i]+7,v[i+2]-18));}return main<1.5?"main":extra<1.5?"extra":"none";}).sorted().toList();
                    if(!ends.equals(List.of("extra","main")))throw new AssertionError("Every landing point of a plan gets its own arrow from the departure port: "+ends);
                    var drawn=new StringBuilder();for(var glyph:NavalInvasionOverlay.glyphs())glyph.text().accept((index,style,code)->{drawn.appendCodePoint(code);return true;});
                    if(!List.of(LABEL+LABEL,LABEL+BRIEF,BRIEF+LABEL,BRIEF+BRIEF).contains(drawn.toString()))throw new AssertionError("Only the main arrow of each plan carries the original label along its curve: "+drawn);
                    var hit=NavalInvasionOverlay.hits().stream().filter(h->h.id().equals("plan_first")).filter(h->h.corners()[1]>70&&h.corners()[1]<client.getWindow().getGuiScaledHeight()-120).findFirst().orElseThrow();
                    double x=0,y=0;for(int i=0;i<4;i++){x+=hit.corners()[i*2]/4;y+=hit.corners()[i*2+1]/4;}
                    if(!NavalInvasionOverlay.tooltip(x,y).equals(DETAIL))throw new AssertionError("The arrow shows the server readiness, execute and delayed plan value text");});
                game.takeScreenshot("hoi-invasion-map-synthetic-"+size[0]+"-gui2");
                if(before){game.setScreen(()->null);continue;}
                game.getInput().holdKey(InputConstants.KEY_LSHIFT);game.waitTicks(2);
                try{game.runOnClient(client->{
                    var button=CommanderHud.boxes().stream().filter(b->b.request()!=null&&b.request().mode()==CommanderHudPayloads.Mode.ARMY_TOOLBAR&&b.request().target().equals("ACTIVATE")&&b.request().selection().equals(List.of(army))).findFirst().orElseThrow();
                    CommanderHud.clickAt(button.x()+button.width()/2.,button.y()+button.height()/2.,InputConstants.MOUSE_BUTTON_RIGHT,false);
                    if(NavalInvasionOrders.targeting()||!commands.isEmpty())throw new AssertionError("Right click execute must not activate plans");
                    CommanderHud.clickAt(button.x()+button.width()/2.,button.y()+button.height()/2.,InputConstants.MOUSE_BUTTON_LEFT,false);
                    if(!NavalInvasionOrders.targeting()||!commands.isEmpty())throw new AssertionError("Shift execute must target a plan without launching all armies");
                });}finally{game.getInput().releaseKey(InputConstants.KEY_LSHIFT);}
                game.runOnClient(client->{
                    if(!NavalInvasionOrders.targeting())throw new AssertionError("Plan targeting did not survive Shift release");
                    var hit=NavalInvasionOverlay.hits().stream().filter(h->h.id().equals("plan_first")).filter(h->h.corners()[1]>70&&h.corners()[1]<client.getWindow().getGuiScaledHeight()-120).findFirst().orElseThrow();
                    double x=0,y=0;for(int i=0;i<4;i++){x+=hit.corners()[i*2]/4;y+=hit.corners()[i*2+1]/4;}
                    if(!NavalInvasionOverlay.tooltip(x,y).equals(READY+"\n\n"+dev.hoi.client.ui.UiCommandLabels.text("UNITS_VIEW_BTN_EXECUTE_POINT_OUT","")+dev.hoi.protocol.ProtocolTooltip.DELAYED+"\n\n"+VALUE))throw new AssertionError("Targeting replaces the execute lines with the original point-out line");
                    var click=new MouseButtonEvent(x,y,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));
                    client.gui.screen().mouseClicked(click,false);client.gui.screen().mouseReleased(click);
                    NavalInvasionOrders.execute("plan_first");
                    if(commands.size()!=1||!commands.getFirst().action().equals("INVASION/RESERVE")||!commands.getFirst().selection().equals(List.of("plan_first","a".repeat(64))))throw new AssertionError("Arrow must send the one issued plan exactly once: "+commands);
                    String dimension=client.level.dimension().identifier().toString();
                    CommanderOrders.accept(new CommanderOrderPayloads.Context(token,11,"KOR",dimension,""));
                    if(!NavalInvasionOrders.plans().isEmpty())throw new AssertionError("Old invasion revision survived acknowledgement");
                    NavalInvasionOrders.accept(new CommanderNavalInvasion.View(token,10,"KOR",dimension,List.of(plan("plan_first","DRAFT",false,-4))));
                    if(!NavalInvasionOrders.plans().isEmpty())throw new AssertionError("Stale snapshot reopened execution");
                    NavalInvasionOrders.accept(new CommanderNavalInvasion.View(token,11,"KOR",dimension,List.of(plan("plan_first","RESERVED",false,-4))));
                    NavalInvasionOrders.begin(List.of(army),false);
                    if(NavalInvasionOrders.execute("plan_first")||commands.size()!=1)throw new AssertionError("Unready launch must not send");
                    NavalInvasionOverlay.click(x,y,InputConstants.MOUSE_BUTTON_RIGHT);
                    if(NavalInvasionOrders.targeting()||commands.size()!=1)throw new AssertionError("Right click must cancel targeting only");
                    NavalInvasionOrders.begin(List.of(army),true);NavalInvasionOrders.execute("plan_first");
                    if(commands.size()!=2||!commands.getLast().action().equals("INVASION/UNRESERVE"))throw new AssertionError("Stop reserved plan must unreserve exactly that plan");
                    CommanderOrders.accept(new CommanderOrderPayloads.Context(token,12,"KOR",dimension,""));
                    NavalInvasionOrders.accept(new CommanderNavalInvasion.View(token,12,"KOR",dimension,List.of(plan("plan_first","RESERVED",true,-4))));
                    NavalInvasionOrders.begin(List.of(army),false);NavalInvasionOrders.execute("plan_first");
                    if(commands.size()!=3||!commands.getLast().action().equals("INVASION/LAUNCH"))throw new AssertionError("Ready plan must send its issued launch once");
                    CommanderOrders.accept(new CommanderOrderPayloads.Context(token,13,"KOR",dimension,""));
                    NavalInvasionOrders.accept(new CommanderNavalInvasion.View(token,13,"KOR",dimension,List.of(plan("plan_first","TRANSIT",true,-4))));
                    NavalInvasionOrders.begin(List.of(army),true);NavalInvasionOrders.execute("plan_first");
                    if(commands.size()!=4||!commands.getLast().action().equals("INVASION/ABORT"))throw new AssertionError("Stop transit must abort exactly that plan");
                });
                if(size[0]==2560){icon(game,token,commands);card(game,serverCommand);}
                game.runOnClient(client->{
                    ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
                    if(!NavalInvasionOrders.plans().isEmpty()||NavalInvasionOrders.begin(List.of(army),false))throw new AssertionError("Country revocation retained private plans");
                });
                game.setScreen(()->null);
            }
        }finally{game.runOnClient(client->{CommanderHud.reset();CommanderOrders.commandObserver=null;CommanderOrders.selectionObserver=null;ClientCampaignHud.accept(HudPayloads.State.HIDDEN);client.options.guiScale().set(scale);});}
    }
}
