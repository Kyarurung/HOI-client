package dev.hoi.client.screen.commander;

import dev.hoi.client.screen.ScreenMenu;
import dev.hoi.protocol.dialog.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.components.AbstractWidget;
import java.nio.file.*;
import java.util.*;

public final class CommanderSourceTest {
    private CommanderSourceTest() {}
    public static void run(ClientGameTestContext context) {
        CommanderRosterTest.run(context);
        CommanderAdmiralSourceTest.run(context);
        CommanderTraitTreeTest.run(context);
        String directory=System.getenv("HOI_COMMANDER_PREVIEW");if(directory==null)return;
        try {
            var quote=new DialogPayloads.Show(Files.readString(Path.of(directory,"kor-army-appointment.json")),true).view();
            var menu=new MenuPayloads.OpenScreen(Files.readString(Path.of(directory,"kor-appointment-menu.json"))).view();
            if(quote.kind()!=DialogView.Kind.COMMANDER||quote.choices().isEmpty())throw new AssertionError("Server appointment quote is required");
            var sent=new ArrayList<DialogPayloads.Action>();var issued=quote.issued(UUID.randomUUID().toString(),3);
            context.getInput().resizeWindow(2560,1440);context.runOnClient(client->client.options.guiScale().set(2));
            context.runOnClient(client->dev.hoi.client.ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud())));
            context.setScreen(()->new ScreenMenu(menu,MenuTab.OFFICER_CORPS,()->{}));context.waitTicks(2);
            var parent=context.computeOnClient(client->client.gui.screen());
            context.setScreen(()->new CommanderRoster(issued,parent,sent::add));
            context.runOnClient(client->{
                for(String asset:List.of("panel","army","navy","marshal","attack","defense","planning","logistics","maneuver","coordination"))if(client.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/commander/ui/"+asset+".png")).isEmpty())throw new AssertionError("Missing source commander frame "+asset);
                long candidates=client.gui.screen().children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).filter(c->issued.tiles().stream().anyMatch(t->t.name().equals(c.getMessage().getString()))).filter(c->c.getHeight()==47).count();
                if(candidates!=4)throw new AssertionError("Roster must retain four complete rows above the footer: "+candidates);
                var screen=(CommanderRoster)client.gui.screen();var reached=new HashSet<String>();
                for(int step=0;step<issued.tiles().size();step++){
                    var visible=screen.children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).filter(c->issued.tiles().stream().anyMatch(t->t.name().equals(c.getMessage().getString()))).toList();
                    visible.forEach(c->reached.add(c.getMessage().getString()));
                    var row=visible.getFirst();screen.mouseScrolled(row.getX()+1,row.getY()+1,0,-1);
                }
                for(var tile:issued.tiles())if(tile.leader()!=null&&!reached.contains(tile.name()))throw new AssertionError("Scrolling must reach server candidate "+tile.name());
                var row=screen.children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).filter(c->reached.contains(c.getMessage().getString())).findFirst().orElseThrow();
                screen.mouseScrolled(row.getX()+1,row.getY()+1,0,issued.tiles().size());
            });
            context.getInput().setCursorPos(2400,1300);context.waitTicks(3);context.takeScreenshot("hoi-commander-army-appointment-gui2");
            if(issued.tiles().stream().anyMatch(t->!t.section().equals("remove")&&t.leader()==null))throw new AssertionError("Native rows require server supplied role, skills and capacity");
            String selected=issued.choices().getFirst().id();String name=issued.tiles().stream().filter(t->t.section().equals(selected)).findFirst().orElseThrow().name();
            context.runOnClient(client->{
                var screen=(CommanderRoster)client.gui.screen();
                var search=screen.children().stream().filter(c->c instanceof net.minecraft.client.gui.components.EditBox).map(c->(net.minecraft.client.gui.components.EditBox)c).findFirst().orElseThrow();
                search.setValue(name);
                if(screen.children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).noneMatch(c->c.getMessage().getString().equals(name)))throw new AssertionError("Native search must retain the named server candidate");
                search=screen.children().stream().filter(c->c instanceof net.minecraft.client.gui.components.EditBox).map(c->(net.minecraft.client.gui.components.EditBox)c).findFirst().orElseThrow();search.setValue("");
            });
            var position=context.computeOnClient(client->{
                var button=client.gui.screen().children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c)
                        .filter(c->c.getMessage().getString().equals(name)).findFirst().orElseThrow();
                return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2};
            });
            context.getInput().setCursorPos(position[0]*2,position[1]*2);context.waitTicks(3);context.takeScreenshot("hoi-commander-army-candidate-tooltip-gui2");
            context.runOnClient(client->{
                var screen=(CommanderRoster)client.gui.screen();
                var click=new net.minecraft.client.input.MouseButtonEvent(position[0],position[1],new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
                screen.mouseClicked(click,false);screen.mouseClicked(click,true);
                if(sent.size()!=1||!sent.getFirst().equals(new DialogPayloads.Action(issued.token(),3,selected)))throw new AssertionError("Commander click must send one issued choice");
                screen.update(issued.issued(issued.token(),2));screen.mouseClicked(click,false);
                if(sent.size()!=1)throw new AssertionError("Old reply unlocked a pending commander choice");
                screen.update(issued.issued(issued.token(),4));
                if(screen.children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).filter(c->c.getMessage().getString().equals(name)).noneMatch(c->c.active))throw new AssertionError("Authoritative refresh must unlock a rejected choice");
            });
            context.runOnClient(client->{
                var screen=(CommanderRoster)client.gui.screen();
                screen.children().stream().filter(c->c instanceof net.minecraft.client.gui.components.EditBox).map(c->(net.minecraft.client.gui.components.EditBox)c).findFirst().orElseThrow().setValue("전동진");
            });
            var biographyPosition=context.computeOnClient(client->{
                var button=client.gui.screen().children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).filter(c->c.getMessage().getString().equals("전동진")).findFirst().orElseThrow();
                return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2};
            });
            context.getInput().setCursorPos(biographyPosition[0]*2,biographyPosition[1]*2);context.waitTicks(3);context.takeScreenshot("hoi-commander-jeon-source-biography-gui2");
            var jeonTile=issued.tiles().stream().filter(t->t.name().equals("전동진")).findFirst().orElseThrow();
            if(jeonTile.leader().abilityTooltips().size()!=4||!jeonTile.leader().abilityTooltips().get(2).contains("최대 계획: §a+8.0%§r"))throw new AssertionError("Server supplied current planning breakdown required");
            var abilityPosition=context.computeOnClient(client->{
                var button=client.gui.screen().children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).filter(c->c.getMessage().getString().equals("전동진")).findFirst().orElseThrow();
                return new int[]{button.getX()+156+2*13+6,button.getY()+10};
            });
            context.getInput().setCursorPos(abilityPosition[0]*2,abilityPosition[1]*2);context.waitTicks(3);context.takeScreenshot("hoi-commander-jeon-planning-breakdown-gui2");
            if(jeonTile.leader().traitDetails().stream().noneMatch(t->t.name().equals("직업장교")&&t.icon().equals("commander/traits/tfrkp/career_officer")&&t.tooltip().contains("평생을 장교로 헌신")))throw new AssertionError("Original career trait icon and individual description required");
            var careerTraitPosition=context.computeOnClient(client->{
                var traits=jeonTile.leader().traitDetails();var button=client.gui.screen().children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).filter(c->c.getMessage().getString().equals(jeonTile.name())).findFirst().orElseThrow();
                int index=java.util.stream.IntStream.range(0,traits.size()).filter(i->traits.get(i).name().equals("직업장교")).findFirst().orElseThrow();
                for(var trait:traits)if(!trait.icon().isEmpty()&&client.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+trait.icon()+".png")).isEmpty())throw new AssertionError("Missing declared source trait texture "+trait.icon());
                int x=dev.hoi.client.ui.country.CountryFlagStack.left(index,traits.size(),button.getX()+65,94,12),visibleWidth=dev.hoi.client.ui.country.CountryFlagStack.visibleWidth(index,traits.size(),button.getX()+65,94,12);
                return new int[]{x+visibleWidth/2,button.getY()+36};
            });
            context.getInput().setCursorPos(careerTraitPosition[0]*2,careerTraitPosition[1]*2);context.waitTicks(3);context.takeScreenshot("hoi-commander-career-trait-source-tooltip-gui2");
            var promotion=new DialogPayloads.Show(Files.readString(Path.of(directory,"kor-marshal-discount.json")),true).view().issued(UUID.randomUUID().toString(),7);
            if(!promotion.tiles().getFirst().value().isEmpty()||!promotion.body().contains("이 지휘관을 진급시키려면 §c30.00§r ")||!promotion.choices().getFirst().id().equals("promote")||!CommanderConfirmation.matches(promotion))throw new AssertionError("Source career-officer marshal quote must be30");
            var promotionSent=new ArrayList<String>();
            var question=context.computeOnClient(client->{var modal=new CommanderConfirmation(promotion,(v,id)->promotionSent.add(v.token()+"/"+v.revision()+"/"+id));modal.backdrop(client.gui.screen());return modal;});
            context.setScreen(()->question);context.runOnClient(client->question.backdrop().init(question.width,question.height));context.waitTicks(2);
            var promotionPosition=context.computeOnClient(client->{
                var button=question.choiceButton("promote");
                if(button==null||!button.active)throw new AssertionError("Discount promotion must expose the server-issued confirmation button");
                return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2};
            });
            context.getInput().setCursorPos(promotionPosition[0]*2,promotionPosition[1]*2);context.waitTicks(3);context.takeScreenshot("hoi-commander-marshal-discount-quote-gui2");
            context.runOnClient(client->{
                var click=new net.minecraft.client.input.MouseButtonEvent(promotionPosition[0],promotionPosition[1],new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
                question.mouseClicked(click,false);question.mouseClicked(click,true);
                if(!promotionSent.equals(List.of(promotion.token()+"/7/promote")))throw new AssertionError("Marshal discount click must send one server-issued promotion: "+promotionSent);
            });
            var selectedView=new DialogPayloads.Show(Files.readString(Path.of(directory,"kor-army-selected.json")),true).view();
            if(selectedView.tiles().stream().noneMatch(t->t.leader()!=null&&t.leader().assigned())||selectedView.choices().stream().noneMatch(c->c.id().equals("remove")))throw new AssertionError("Selected server fixture must contain appointment and removal");
            var selectedMenu=new MenuPayloads.OpenScreen(Files.readString(Path.of(directory,"kor-selected-menu.json"))).view();
            context.runOnClient(client->dev.hoi.client.ClientCampaignHud.accept(HudPayloads.State.of("KOR",selectedMenu.hud())));
            context.setScreen(()->new ScreenMenu(selectedMenu,MenuTab.OFFICER_CORPS,()->{}));context.waitTicks(2);
            var selectedParent=context.computeOnClient(client->client.gui.screen());
            context.setScreen(()->new CommanderRoster(selectedView.issued(UUID.randomUUID().toString(),0),selectedParent,a->{}));
            context.getInput().setCursorPos(2400,1300);context.waitTicks(3);context.takeScreenshot("hoi-commander-army-selected-gui2");
        } catch(java.io.IOException error){throw new AssertionError("Commander server fixtures unavailable",error);}
    }
}
