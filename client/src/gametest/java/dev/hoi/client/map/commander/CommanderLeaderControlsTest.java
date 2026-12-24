package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.*;

public final class CommanderLeaderControlsTest {
    private CommanderLeaderControlsTest() {}
    public static void run(ClientGameTestContext game,MenuView menu) {
        String directory=Objects.requireNonNull(System.getenv("HOI_COMMANDER_PREVIEW"));
        try {
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720}))for(String branch:List.of("army-assigned","army-group-assigned","army-advisor","navy")){
                var source=new Snapshot(Files.readString(Path.of(directory,"kor-command-panel-"+(branch.equals("navy")?"navy-ten-forces":branch)+".json"))).view();
                Mode role=branch.equals("navy")?Mode.NAVY_FLEET:branch.equals("army-group-assigned")?Mode.ARMY_GROUP:Mode.ASSIGN_ARMY;
                var card=source.cards().stream().filter(c->c.role()==role&&c.panel()!=null&&c.panel().leader()!=null).findFirst().orElseThrow();
                var sent=new ArrayList<Open>();game.getInput().resizeWindow(size[0],size[1]);
                game.runOnClient(client->{client.options.guiScale().set(2);ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));CommanderHud.reset();CommanderUnitHud.reset();CommanderHud.accept(new View(source.country(),client.level.dimension().identifier().toString(),source.branch(),source.cards(),source.wings(),source.running(),source.theaters(),source.armyTheaters()));CommanderHud.requestObserver=sent::add;CommanderPanels.select(card.id(),false);});
                game.setScreen(MapCursor::new);game.getInput().setCursorPos(size[0]-5,80);game.waitTicks(3);
                game.takeScreenshot("hoi-leader-controls-"+branch+"-"+size[0]+"x"+size[1]+"-gui2");
                for(String id:List.of("LEADER_TRAITS","LEADER_ADVISOR")){
                    var control=card.panel().controls().stream().filter(c->c.id().equals(id)).findFirst().orElseThrow();
                    for(boolean panel:List.of(false,true)){
                        if(panel&&source.branch()==Mode.ARMY&&card.panel().divisionIds().isEmpty()){
                            game.runOnClient(client->{if(!CommanderUnitHud.selectedKeys().isEmpty()||CommanderPanels.hits().stream().anyMatch(h->Set.of("army_portrait","army_leader_details","army_leader_advisor").contains(h.icon())))throw new AssertionError("Zero-division army selection must keep the panel closed and expose no portrait or leader-control hits");});
                            continue;
                        }
                        String expectedTooltip=panel&&id.equals("LEADER_TRAITS")?dev.hoi.client.ui.UiCommandLabels.text("OPEN_LEADER_DETAILS",""):control.tooltip();
                        var point=game.computeOnClient(client->{
                            if(panel){var hit=CommanderPanels.hits().stream().filter(h->h.icon().equals((branch.equals("navy")?"navy":"army")+(id.equals("LEADER_TRAITS")?"_leader_details":"_leader_advisor"))).findFirst().orElseThrow();if(!hit.tip().equals(expectedTooltip))throw new AssertionError("Panel control must preserve source tooltip");if(!branch.equals("navy")){var portrait=CommanderPanels.hits().stream().filter(h->h.icon().equals("army_portrait")).findFirst().orElseThrow();var u=CommanderLayout.units(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());float unit=u.scale()*.5f;boolean details=id.equals("LEADER_TRAITS");if(Math.abs(hit.x()-portrait.x()-(details?-5:29)*unit)>.01||Math.abs(hit.y()-portrait.y()-49*unit)>.01||Math.abs(hit.h()-(details?25:28)*unit)>.01)throw new AssertionError("Panel leader controls must keep the source offset from the portrait: "+hit);}return new int[]{(int)(hit.x()+hit.w()/2),(int)(hit.y()+hit.h()/2)};}
                            var portrait=CommanderHud.boxes().stream().filter(b->b.request()!=null&&b.request().target().equals(card.id())).findFirst().orElseThrow();
                            var hit=CommanderHud.boxes().stream().filter(b->b.action()!=null&&b.tip().equals(control.tooltip())&&b.x()>=portrait.x()&&b.x()<portrait.x()+portrait.width()).findFirst().orElseThrow();if(!branch.equals("navy")){boolean group=card.role()==Mode.ARMY_GROUP;var u=CommanderLayout.units(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());int left=portrait.x()+u.size(group?5:4.5),bottom=portrait.y()+u.size(group?6:5)+u.size(group?42.5:41.5),right=left+u.size(group?35:30.5);if(hit.y()+hit.height()!=bottom||(id.equals("LEADER_TRAITS")?hit.x()!=left:hit.x()+hit.width()!=right))throw new AssertionError("Card leader controls must align with the portrait bottom corners");}return new int[]{hit.x()+hit.width()/2,hit.y()+hit.height()/2};
                        });
                        game.getInput().setCursorPos(point[0]*2,point[1]*2);game.waitTicks(3);
                        game.runOnClient(client->{if(!CommanderHud.renderedTooltip().equals(TooltipDelay.summary(expectedTooltip)))throw new AssertionError("Control must retain hover even when disabled");sent.clear();click(client.gui.screen(),point,InputConstants.MOUSE_BUTTON_RIGHT);if(!sent.isEmpty())throw new AssertionError("Right-click must not appoint an advisor");click(client.gui.screen(),point,InputConstants.MOUSE_BUTTON_LEFT);var expected=control.enabled()?List.of(control.request()):List.<Open>of();if(!sent.equals(expected))throw new AssertionError("Portrait control must send only its authoritative request: "+sent);});
                        game.takeScreenshot("hoi-leader-control-"+branch+"-"+id+"-"+(panel?"panel":"card")+"-"+size[0]+"x"+size[1]+"-gui2");
                    }
                }
            }
        }catch(java.io.IOException error){throw new java.io.UncheckedIOException(error);}
        finally{game.runOnClient(client->{CommanderHud.requestObserver=null;CommanderHud.reset();CommanderUnitHud.reset();});game.setScreen(()->null);}
    }
    public static void runHeadquartersDeployment(ClientGameTestContext game,MenuView menu) {
        headquartersTooltip(game,menu,"kor-command-panel-hq-deploying.json","DEPLOYING","deploy_hq_button","deploying-source");
        headquartersTooltip(game,menu,"kor-command-panel-army-group-hq.json","DEPLOYED","hq_withdraw","withdraw");
    }
    private static void headquartersTooltip(ClientGameTestContext game,MenuView menu,String fixture,String state,String icon,String name) {
        try{
            var source=new Snapshot(Files.readString(Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),fixture))).view();var card=source.cards().stream().filter(c->c.panel()!=null&&c.panel().headquarters()!=null&&c.panel().headquarters().state().equals(state)).findFirst().orElseThrow();
            String tip=icon.equals("hq_withdraw")?card.panel().controls().stream().filter(c->c.id().equals("HQ_WITHDRAW")).findFirst().orElseThrow().tooltip():card.panel().headquarters().tooltip();
            if(tip.lines().anyMatch(line->line.matches("[A-Z_]+"))||state.equals("DEPLOYING")&&card.panel().headquarters().days()==null)throw new AssertionError("HQ tooltips must carry the source text and server days: "+tip);
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})){
                game.getInput().resizeWindow(size[0],size[1]);game.runOnClient(client->{client.options.guiScale().set(2);ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));CommanderHud.reset();CommanderUnitHud.reset();CommanderHud.accept(new View(source.country(),client.level.dimension().identifier().toString(),source.branch(),source.cards(),source.wings()));CommanderPanels.select(card.id(),false);});game.setScreen(MapCursor::new);game.waitTicks(3);
                var hit=game.computeOnClient(c->CommanderPanels.hits().stream().filter(h->h.icon().equals(icon)).findFirst().orElseThrow());if(!hit.tip().equals(tip))throw new AssertionError("The HQ row must keep the server tooltip: "+icon);game.getInput().setCursorPos((hit.x()+hit.w()/2.)*2,(hit.y()+hit.h()/2.)*2);game.waitTicks(3);game.takeScreenshot("hoi-headquarters-"+name+"-"+size[0]+"x"+size[1]+"-gui2");
            }
        }catch(java.io.IOException error){throw new java.io.UncheckedIOException(error);}finally{game.runOnClient(c->{CommanderHud.reset();CommanderUnitHud.reset();});game.setScreen(()->null);}
    }
    private static void click(net.minecraft.client.gui.screens.Screen screen,int[] point,int button){var event=new MouseButtonEvent(point[0],point[1],new MouseButtonInfo(button,0));screen.mouseClicked(event,false);screen.mouseReleased(event);}
}
