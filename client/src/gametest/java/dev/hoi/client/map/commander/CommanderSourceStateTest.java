package dev.hoi.client.map.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.dialog.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

final class CommanderSourceStateTest {
    static void run(ClientGameTestContext game,MenuView menu,Path directory) throws java.io.IOException {
        var source=new Snapshot(Files.readString(directory.resolve("kor-command-panel-army-trait-skills.json"))).view();
        var active=new Snapshot(Files.readString(directory.resolve("kor-command-panel-army-probing-active.json"))).view();
        int previous=game.computeOnClient(c->c.options.guiScale().get());
        try {
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})) {
                game.getInput().resizeWindow(size[0],size[1]);
                game.runOnClient(c->{c.options.guiScale().set(2);ClientCampaignHud.accept(HudPayloads.State.of(source.country(),menu.hud()));});
                game.setScreen(MapCursor::new);
                for(String id:List.of("mil_1","mil_3","mil_4","mil_2")) {
                    var card=source.cards().stream().filter(c->c.id().equals(id)).findFirst().orElseThrow();
                    game.runOnClient(c->{CommanderHud.reset();CommanderUnitHud.reset();CommanderHud.accept(new View(source.country(),c.level.dimension().identifier().toString(),source.branch(),source.cards(),source.wings(),true,source.theaters()));CommanderPanels.select(id,false);});
                    game.waitTicks(2);
                    var skills=game.computeOnClient(c->CommanderPanels.hits().stream().filter(h->h.icon().startsWith("ability_")).toList());
                    if(!skills.stream().map(h->h.icon().substring(8)).toList().equals(card.panel().abilities().stream().limit(4).toList()))throw new AssertionError("Rendered skills must retain at most four source skills including the three basics: "+id);
                    if(id.equals("mil_1")&&!card.panel().abilities().equals(List.of("force_attack","last_stand","staff_office_plan","probing_attack")))throw new AssertionError("Army must retain its first acquired trait skill after the three basics");
                    if(id.equals("mil_3")&&!card.panel().abilities().equals(List.of("force_attack","last_stand","staff_office_plan","glider_planes")))throw new AssertionError("The first acquired paratrooper skill must occupy the fourth slot");
                    var traits=game.computeOnClient(c->CommanderPanels.hits().stream().filter(h->h.icon().equals("army_trait")).toList());
                    if(!traits.stream().map(CommanderPanels.Hit::tip).toList().equals(card.panel().leader().traitDetails().stream().map(DialogView.LeaderTrait::tooltip).toList()))throw new AssertionError("Source trait tooltip changed: "+id);
                    if(id.equals("mil_4")&&!card.panel().abilities().equals(List.of("force_attack","last_stand","staff_office_plan","extra_suplies")))throw new AssertionError("Group must exclude general trait skills");
                    if(id.equals("mil_2")&&(card.panel().leader().traitDetails().stream().filter(t->Boolean.FALSE.equals(t.active())).count()!=3||card.panel().abilities().contains("extra_suplies")))throw new AssertionError("Directly commanding marshal must have inactive marshal traits and no marshal skill");
                    var image=capture(game,size,id);
                    var pixels=javax.imageio.ImageIO.read(image.toFile());
                    for(int n=0;n<traits.size();n++) {
                        var hit=traits.get(n);boolean inactive=Boolean.FALSE.equals(card.panel().leader().traitDetails().get(n).active());int red=0;
                        for(int y=(int)(hit.y()*2);y<(hit.y()+hit.h())*2;y++)for(int x=(int)(hit.x()*2);x<(hit.x()+hit.w())*2;x++){int rgb=pixels.getRGB(x,y),r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;if(r>40&&r>g*1.7&&r>b*1.7)red++;}
                        if(inactive&&red<30)throw new AssertionError("Source inactive medal is missing its red mask: "+id+" "+n+" "+red);
                    }
                    for(var detail:card.panel().abilityDetails()) {
                        if(!card.panel().abilities().stream().limit(4).toList().contains(detail.id()))continue;
                        var hit=skills.stream().filter(h->h.icon().equals("ability_"+detail.id())).findFirst().orElseThrow();
                        if(!hit.tip().equals(detail.tooltip()))throw new AssertionError("Source skill tooltip changed: "+detail.id());
                        if(!Set.of("glider_planes","faster_naval_invasion_planning").contains(detail.id()))continue;
                        if(!detail.enabled()||!Boolean.TRUE.equals(detail.affordable()))throw new AssertionError("Paratrooper and invasion skills must be usable in the source fixture");
                        boolean colored=false;for(int y=(int)((hit.y()+3)*2);y<(hit.y()+hit.h()-3)*2&&!colored;y++)for(int x=(int)((hit.x()+3)*2);x<(hit.x()+hit.w()-3)*2&&!colored;x++){int rgb=pixels.getRGB(x,y),r=rgb>>16&255,g=rgb>>8&255,b=rgb&255;colored=Math.max(r,Math.max(g,b))-Math.min(r,Math.min(g,b))>4;}
                        if(!colored)throw new AssertionError("Usable source skill must keep its colors");
                    }
                    if(id.equals("mil_2")) {
                        var hit=traits.get(1);game.getInput().setCursorPos((hit.x()+hit.w()/2.)*2,(hit.y()+hit.h()/2.)*2);game.waitTicks(3);
                        game.runOnClient(c->{if(!CommanderHud.renderedTooltip().equals(TooltipDelay.summary(hit.tip())))throw new AssertionError("Inactive source hover lost the warning");});
                        game.waitTicks(32);
                        game.runOnClient(c->{if(!CommanderHud.renderedTooltip().equals(TooltipDelay.full(hit.tip())))throw new AssertionError("Long hover must add the trait description");});
                        game.takeScreenshot("hoi-commander-source-inactive-tooltip-"+size[0]+"x"+size[1]+"-gui2");
                    }
                    game.runOnClient(c->{String tip=CommanderHud.cardTooltip(card);if(!tip.endsWith(card.tooltip())||tip.contains("\n\n\n")||!card.tooltip().startsWith("\n")||!card.tooltip().split("\n",-1)[1].startsWith("기술:"))throw new AssertionError("Card must preserve exactly one blank separator before authoritative skill text");});
                }
                game.runOnClient(c->{CommanderHud.reset();CommanderUnitHud.reset();CommanderHud.accept(new View(active.country(),c.level.dimension().identifier().toString(),active.branch(),active.cards(),active.wings(),true,active.theaters()));CommanderPanels.select("mil_1",false);});
                game.waitTicks(2);
                var activePanel=active.cards().stream().filter(c->c.id().equals("mil_1")).findFirst().orElseThrow().panel();
                var probing=activePanel.abilityDetails().stream().filter(a->a.id().equals("probing_attack")).findFirst().orElseThrow();
                if(!activePanel.abilities().stream().limit(4).toList().contains(probing.id())) {
                    game.runOnClient(c->{if(CommanderPanels.hits().stream().anyMatch(h->h.icon().equals("ability_probing_attack")))throw new AssertionError("Active skills outside the first four must stay hidden");});
                    continue;
                }
                var hit=game.computeOnClient(c->CommanderPanels.hits().stream().filter(h->h.icon().equals("ability_probing_attack")).findFirst().orElseThrow());
                if(!probing.enabled()||!hit.tip().equals(probing.tooltip())||!hit.tip().replaceAll("§.","").startsWith("취소: 탐색 공격"))throw new AssertionError("Active source skill must retain its cancel title");
                game.getInput().setCursorPos((hit.x()+hit.w()/2.)*2,(hit.y()+hit.h()/2.)*2);game.waitTicks(3);
                game.runOnClient(c->{if(!CommanderHud.renderedTooltip().equals(TooltipDelay.summary(probing.tooltip())))throw new AssertionError("Source cancel tooltip changed");});
                game.waitTicks(32);
                game.runOnClient(c->{if(!CommanderHud.renderedTooltip().equals(TooltipDelay.full(probing.tooltip())))throw new AssertionError("Long hover must add the cancel description");});
                game.takeScreenshot("hoi-commander-source-probing-active-"+size[0]+"x"+size[1]+"-gui2");
            }
        } finally {game.runOnClient(c->{CommanderHud.reset();CommanderUnitHud.reset();c.options.guiScale().set(previous);});}
    }
    private static Path capture(ClientGameTestContext game,int[] size,String id) {
        game.getInput().setCursorPos(size[0]/2.,size[1]/2.);game.waitTicks(2);
        return game.takeScreenshot("hoi-commander-source-"+id+"-"+size[0]+"x"+size[1]+"-gui2");
    }
}
