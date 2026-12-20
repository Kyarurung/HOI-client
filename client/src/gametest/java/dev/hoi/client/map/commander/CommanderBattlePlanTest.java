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
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

final class CommanderBattlePlanTest {
    private CommanderBattlePlanTest() {}
    private static Map<String,Decision> decisions=Map.of();
    private static void answer(List<Check> queries){var query=queries.getLast();CommanderAvailability.accept(new Assessment(query.token(),query.revision(),query.sequence(),query.request(),decisions));}
    private static void ack(Context issued,long revision,String pending,List<Check> queries){CommanderOrders.accept(new Context(issued.token(),revision,issued.country(),issued.dimension(),pending));answer(queries);}
    private static CommanderPanels.Hit control(Card army,String id){String tip=UiCommandLabels.withoutShortcuts(army.panel().controls().stream().filter(c->c.id().equals(id)).findFirst().orElseThrow().tooltip());return CommanderPanels.hits().stream().filter(h->h.tip().startsWith(tip)).findFirst().orElseThrow(()->new AssertionError("Missing battle plan control "+id));}
    private static CommanderPanels.Hit icon(String icon){return CommanderPanels.hits().stream().filter(h->icon.equals(h.icon())).findFirst().orElseThrow(()->new AssertionError("Missing battle plan button "+icon));}
    private static CommanderPanels.Hit deleteButton(){return tip(UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER","명령 삭제"));}
    private static CommanderPanels.Hit tip(String prefix){return CommanderPanels.hits().stream().filter(h->h.tip().startsWith(prefix)).findFirst().orElseThrow(()->new AssertionError("Missing battle plan tooltip "+prefix));}
    private static void shoot(ClientGameTestContext game,CommanderPanels.Hit hit,String name){game.getInput().setCursorPos((hit.x()+hit.w()/2.)*2,(hit.y()+hit.h()/2.)*2);game.waitTicks(2);game.takeScreenshot("hoi-battleplan-"+name+"-gui2");}
    private static void map(ClientGameTestContext game,String name){game.getInput().setCursorPos(1280*.78,720*.48);game.waitTicks(2);game.takeScreenshot("hoi-battleplan-"+name+"-gui2");}
    private static void click(CommanderPanels.Hit hit){CommanderPanels.click(hit.x()+hit.w()/2.,hit.y()+hit.h()/2.,InputConstants.MOUSE_BUTTON_LEFT,false);}
    private static void border(net.minecraft.client.Minecraft client){var screen=client.gui.screen();var left=new net.minecraft.client.input.MouseButtonEvent(screen.width*.78,screen.height*.48,new net.minecraft.client.input.MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0));screen.mouseClicked(left,false);screen.mouseReleased(left);}
    private static void sent(List<Command> commands,int before,String action){if(commands.size()!=before+1||!commands.getLast().action().equals(action))throw new AssertionError("The button sends "+action+" once, got "+commands.subList(before,commands.size()).stream().map(Command::action).toList());}
    static void run(ClientGameTestContext game,MenuView menu,String directory)throws java.io.IOException {
        var source=new Snapshot(Files.readString(Path.of(directory,"kor-command-panel-army-assigned.json"))).view();var army=source.cards().stream().filter(c->c.role()==Mode.ASSIGN_ARMY&&c.panel()!=null&&!c.panel().members().isEmpty()&&c.panel().controls().stream().anyMatch(control->control.id().equals("FRONT"))).findFirst().orElseThrow();
        var planned=new Snapshot(Files.readString(Path.of(directory,"kor-command-panel-area.json"))).view();var executing=planned.cards().stream().filter(c->c.panel()!=null&&c.panel().controls().stream().anyMatch(control->control.id().equals("ACTIVATE")&&control.enabled())).findFirst().orElseThrow();
        var queries=new ArrayList<Check>();var commands=new ArrayList<Command>();var issued=new Context[1];long[] revision={10};
        String frontFirst=UiCommandLabels.text("UNITS_VIEW_BTN_DRAW_OFFENCE_FRONT_LINE_FIRST",""),noOrders=UiCommandLabels.text("UNITS_VIEW_BTN_UNASSIGN_NO_ORDERS",""),unassign=UiCommandLabels.text("UNITS_VIEW_BTN_UNITS_UNASSIGN","");
        if(frontFirst.isEmpty()||noOrders.isEmpty()||unassign.isEmpty())throw new AssertionError("Original battle plan reasons must come from the pack labels");
        String nothing=UiCommandLabels.text("UNITS_VIEW_BTN_DELTE_NOTHING",""),pointOut=UiCommandLabels.text("UNITS_VIEW_BTN_EXECUTE_POINT_OUT","");
        var blocked=new HashMap<String,Decision>(Map.of("LAND/FRONT",new Decision(true,true,""),"LAND/OFFENSIVE",new Decision(false,false,frontFirst),"ARMY/UNASSIGN_UNITS",new Decision(false,false,noOrders),"LAND/DELETE_PLAN",new Decision(true,true,""),"LAND/ASSIGN_UNITS",new Decision(true,true,""),"LAND/AREA_DEFENSE",new Decision(true,true,""),"ARMY/ACTIVATE",new Decision(true,false,""),"ARMY/REMOVE",new Decision(true,false,""),"ARMY/REMOVE_DROPS_AND_INVASIONS",new Decision(false,false,nothing),"LAND/EXECUTE_PLAN",new Decision(true,true,"")));
        String deleteTip=String.join("\n",UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER",""),"",UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER_CLICK",""),"",UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER_RIGHT_CLICK",""),"",UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER_SHIFT_RIGHT_CLICK",""));
        if(nothing.isEmpty()||pointOut.isEmpty()||deleteTip.contains("\n\n\n"))throw new AssertionError("Original delete and execute texts must come from the pack labels");
        try {
            game.getInput().resizeWindow(1280,720);decisions=Map.copyOf(blocked);
            game.runOnClient(client->{
                client.options.guiScale().set(2);ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));CommanderOrders.reset();CommanderHud.reset();CommanderUnitHud.reset();CommanderHud.requestObserver=null;CommanderAvailability.queryObserver=queries::add;CommanderOrders.selectionObserver=selection->{};CommanderOrders.commandObserver=commands::add;
                CommanderHud.accept(new View(source.country(),client.level.dimension().identifier().toString(),source.branch(),source.cards(),source.wings(),source.running(),source.theaters(),source.armyTheaters()));issued[0]=new Context(UUID.randomUUID().toString(),revision[0],"KOR",client.level.dimension().identifier().toString(),"");CommanderOrders.accept(issued[0]);CommanderPanels.select(army.id(),false);CommanderOrders.selectionChanged();answer(queries);
            });
            game.setScreen(MapCursor::new);game.waitTicks(2);
            var offensive=game.computeOnClient(client->control(army,"OFFENSIVE"));
            game.runOnClient(client->{var hit=control(army,"OFFENSIVE");if(!hit.tip().endsWith("\n"+frontFirst))throw new AssertionError("An army without a front shows the original front-first reason one line below");int before=commands.size();click(hit);if(commands.size()!=before)throw new AssertionError("The offensive button stays shut without a front");});
            shoot(game,offensive,"offensive-front-first");
            var unassignHit=game.computeOnClient(client->icon("bpt_order_unassign_units_btn"));
            game.runOnClient(client->{if(!icon("bpt_order_unassign_units_btn").tip().equals(unassign+"\n"+noOrders))throw new AssertionError("The unassign button uses the original battle plan tooltip and reason");});
            shoot(game,unassignHit,"unassign-no-orders");
            game.runOnClient(client->{int before=commands.size();click(control(army,"FRONT"));sent(commands,before,"LAND/FRONT");ack(issued[0],++revision[0],"LAND/FRONT",queries);if(!CommanderOrders.drawsPlanLine())throw new AssertionError("The front button starts drawing");});
            map(game,"front-drawing");
            game.getInput().holdKey(InputConstants.KEY_LSHIFT);
            try{game.waitTicks(1);game.runOnClient(client->{int before=commands.size();border(client);sent(commands,before,"MAP/SHIFT");ack(issued[0],++revision[0],"LAND/FRONT",queries);});}
            finally{game.getInput().releaseKey(InputConstants.KEY_LSHIFT);}
            game.waitTicks(1);game.runOnClient(client->{int before=commands.size();border(client);sent(commands,before,"MAP");});
            var open=new HashMap<>(blocked);open.put("LAND/OFFENSIVE",new Decision(true,true,""));decisions=Map.copyOf(open);
            game.runOnClient(client->{ack(issued[0],++revision[0],"",queries);int before=commands.size();click(control(army,"OFFENSIVE"));sent(commands,before,"LAND/OFFENSIVE");ack(issued[0],++revision[0],"LAND/OFFENSIVE/OBJECTIVE",queries);if(!CommanderOrders.drawsPlanLine())throw new AssertionError("An army with a front draws the objective line");});
            map(game,"offensive-objective");
            game.runOnClient(client->{ack(issued[0],++revision[0],"",queries);int before=commands.size();click(tip(UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER","명령 삭제")));sent(commands,before,"LAND/DELETE_PLAN");ack(issued[0],++revision[0],"LAND/DELETE_PLAN",queries);if(!CommanderOrders.pointMode())throw new AssertionError("Delete picks a plan on the map");});
            map(game,"delete-pick");
            game.runOnClient(client->{ack(issued[0],++revision[0],"",queries);int before=commands.size();click(icon("bpt_order_assign_units_btn"));sent(commands,before,"LAND/ASSIGN_UNITS");ack(issued[0],++revision[0],"LAND/ASSIGN_UNITS",queries);if(!CommanderOrders.pointMode())throw new AssertionError("Assign picks a front on the map");});
            map(game,"assign-pick");
            game.runOnClient(client->{ack(issued[0],++revision[0],"",queries);int before=commands.size();click(control(army,"AREA_DEFENSE"));sent(commands,before,"LAND/AREA_DEFENSE");ack(issued[0],++revision[0],"LAND/AREA_DEFENSE",queries);if(!CommanderOrders.drawsPlanLine())throw new AssertionError("Area defense picks states on the map");});
            map(game,"area-defense-pick");
            game.runOnClient(client->ack(issued[0],++revision[0],"",queries));game.waitTicks(2);
            game.runOnClient(client->{if(!deleteButton().tip().equals(deleteTip))throw new AssertionError("The delete button lists the original click lines: "+deleteButton().tip());});
            var deleteHit=game.computeOnClient(client->deleteButton());shoot(game,deleteHit,"delete-tooltip");
            game.getInput().holdKey(InputConstants.KEY_LSHIFT);
            try{game.waitTicks(1);game.runOnClient(client->{int before=commands.size();CommanderPanels.click(deleteHit.x()+deleteHit.w()/2.,deleteHit.y()+deleteHit.h()/2.,InputConstants.MOUSE_BUTTON_RIGHT,false);sent(commands,before,"ARMY/REMOVE_NOW");ack(issued[0],++revision[0],"",queries);});}
            finally{game.getInput().releaseKey(InputConstants.KEY_LSHIFT);}
            var special=new HashMap<>(open);special.put("ARMY/REMOVE_DROPS_AND_INVASIONS",new Decision(true,false,""));decisions=Map.copyOf(special);
            game.runOnClient(client->answer(queries));game.waitTicks(2);
            game.runOnClient(client->{if(!deleteButton().tip().equals(deleteTip+"\n\n"+UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER_ALT_RIGHT_CLICK","")))throw new AssertionError("Invasion or airborne orders add the original Alt line: "+deleteButton().tip());});
            game.getInput().holdKey(InputConstants.KEY_LALT);
            try{game.waitTicks(1);game.runOnClient(client->{int before=commands.size();CommanderPanels.click(deleteHit.x()+deleteHit.w()/2.,deleteHit.y()+deleteHit.h()/2.,InputConstants.MOUSE_BUTTON_RIGHT,false);sent(commands,before,"ARMY/REMOVE_DROPS_AND_INVASIONS");ack(issued[0],++revision[0],"",queries);});}
            finally{game.getInput().releaseKey(InputConstants.KEY_LALT);}
            var empty=new HashMap<>(open);empty.put("LAND/DELETE_PLAN",new Decision(false,false,nothing));empty.put("ARMY/REMOVE",new Decision(false,false,nothing));decisions=Map.copyOf(empty);
            game.runOnClient(client->answer(queries));game.waitTicks(2);
            game.runOnClient(client->{if(!deleteButton().tip().equals(deleteTip+"\n\n"+nothing))throw new AssertionError("Nothing to delete shows the original line after a blank line: "+deleteButton().tip());});
            shoot(game,deleteHit,"delete-nothing");decisions=Map.copyOf(open);
            game.runOnClient(client->{answer(queries);CommanderHud.accept(new View(planned.country(),client.level.dimension().identifier().toString(),planned.branch(),planned.cards(),planned.wings(),planned.running(),planned.theaters(),planned.armyTheaters()));CommanderPanels.select(executing.id(),false);CommanderOrders.selectionChanged();answer(queries);});
            game.waitTicks(2);
            game.runOnClient(client->{var box=CommanderHud.boxes().stream().filter(b->b.request()!=null&&b.request().target().equals("ACTIVATE")).findFirst().orElseThrow(()->new AssertionError("Missing green execute arrow"));int before=commands.size();CommanderHud.clickAt(box.x()+box.width()/2.,box.y()+box.height()/2.);sent(commands,before,"ARMY/ACTIVATE");if(!commands.getLast().selection().equals(List.of(executing.id())))throw new AssertionError("Execute sends the planned army");ack(issued[0],++revision[0],"",queries);});
            var arrow=game.computeOnClient(client->CommanderHud.boxes().stream().filter(b->b.request()!=null&&b.request().target().equals("ACTIVATE")).findFirst().orElseThrow());game.getInput().setCursorPos((arrow.x()+arrow.width()/2.)*2,(arrow.y()+arrow.height()/2.)*2);game.waitTicks(2);game.takeScreenshot("hoi-battleplan-execute-gui2");
            game.getInput().holdKey(InputConstants.KEY_LSHIFT);
            try{
                game.waitTicks(2);game.takeScreenshot("hoi-battleplan-execute-point-out-gui2");
                game.runOnClient(client->{var box=CommanderHud.boxes().stream().filter(b->b.request()!=null&&b.request().target().equals("ACTIVATE")).findFirst().orElseThrow(()->new AssertionError("Shift keeps the execute arrow clickable"));if(!box.tip().startsWith(pointOut))throw new AssertionError("Shift shows the original point-out text: "+box.tip());int before=commands.size();CommanderHud.clickAt(box.x()+box.width()/2.,box.y()+box.height()/2.);sent(commands,before,"LAND/EXECUTE_PLAN");ack(issued[0],++revision[0],"LAND/EXECUTE_PLAN",queries);if(!CommanderOrders.pointMode())throw new AssertionError("Shift+click picks orders on the map to toggle");});
            }finally{game.getInput().releaseKey(InputConstants.KEY_LSHIFT);}
            map(game,"execute-pick");
            var grouped=new Snapshot(Files.readString(Path.of(directory,"kor-command-panel-army-group-assigned.json"))).view();var groupCard=grouped.cards().stream().filter(c->c.role()==Mode.ARMY_GROUP&&c.panel()!=null).findFirst().orElseThrow();
            var member=grouped.cards().stream().filter(c->c.role()!=Mode.ARMY_GROUP&&c.panel()!=null&&groupCard.id().equals(c.panel().parent())).findFirst().orElseThrow();
            var gson=new com.google.gson.Gson();var json=gson.toJsonTree(groupCard).getAsJsonObject();
            String executeTip=executing.panel().controls().stream().filter(c->c.id().equals("ACTIVATE")).findFirst().orElseThrow().tooltip();
            json.getAsJsonObject("panel").getAsJsonArray("controls").add(gson.toJsonTree(new Control("ACTIVATE","commander/commands/execute_button_play_small_ag/frame_0",executeTip,true,new Open(Mode.ARMY_TOOLBAR,"ACTIVATE",List.of(member.id())))));
            var cards=new ArrayList<>(grouped.cards());cards.set(cards.indexOf(groupCard),gson.fromJson(json,Card.class));
            game.runOnClient(client->{ack(issued[0],++revision[0],"",queries);CommanderHud.accept(new View(grouped.country(),client.level.dimension().identifier().toString(),grouped.branch(),cards,grouped.wings(),grouped.running(),grouped.theaters(),grouped.armyTheaters()));CommanderPanels.select(groupCard.id(),false);CommanderOrders.selectionChanged();answer(queries);});
            game.waitTicks(2);
            var groupArrow=game.computeOnClient(client->CommanderHud.boxes().stream().filter(b->b.request()!=null&&b.request().target().equals("ACTIVATE")&&b.request().selection().equals(List.of(member.id()))).findFirst().orElseThrow(()->new AssertionError("The army group card shows the execute arrow for its armies")));
            game.runOnClient(client->{if(!groupArrow.tip().startsWith(executeTip))throw new AssertionError("The army group execute arrow shows the server execute tooltip: "+groupArrow.tip());int before=commands.size();CommanderHud.clickAt(groupArrow.x()+groupArrow.width()/2.,groupArrow.y()+groupArrow.height()/2.);sent(commands,before,"ARMY/ACTIVATE");if(!commands.getLast().selection().equals(List.of(member.id())))throw new AssertionError("The army group execute arrow sends its armies: "+commands.getLast().selection());ack(issued[0],++revision[0],"",queries);});
            game.getInput().setCursorPos((groupArrow.x()+groupArrow.width()/2.)*2,(groupArrow.y()+groupArrow.height()/2.)*2);game.waitTicks(2);game.takeScreenshot("hoi-battleplan-group-execute-gui2");
        } finally {
            decisions=Map.of();game.runOnClient(client->{CommanderAvailability.queryObserver=null;CommanderOrders.selectionObserver=null;CommanderOrders.commandObserver=null;CommanderOrders.reset();CommanderHud.reset();CommanderUnitHud.reset();});game.setScreen(()->null);
        }
    }
}
