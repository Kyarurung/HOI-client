package dev.hoi.client.screen.commander;

import dev.hoi.client.ui.UiTextLines;
import dev.hoi.protocol.dialog.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import java.nio.file.*;
import java.util.*;

public final class CommanderTraitTreeTest {
    private CommanderTraitTreeTest() {}
    private static DialogView source(String directory,String name) throws java.io.IOException {return new DialogPayloads.Show(Files.readString(Path.of(directory,name+".json")),true).view();}
    public static void overlay(ClientGameTestContext context,String name) throws java.io.IOException {
        var tree=source(System.getenv("HOI_COMMANDER_PREVIEW"),name).issued(UUID.randomUUID().toString(),0);
        var parent=context.computeOnClient(client->client.gui.screen());context.setScreen(()->new CommanderTraits(tree,parent,a->{}));context.waitTicks(2);
    }
    private static void hoverTracking(ClientGameTestContext context,DialogView view,String name,int[] resolution) {
        var node=view.tiles().stream().filter(t->t.traitNode()!=null&&!t.traitNode().terrain()&&t.traitNode().column()==0&&t.traitNode().row()>=0).findFirst().orElseThrow().traitNode();
        var cursor=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();return new int[]{screen.x(180),screen.y(63+27.5*node.row())};});
        dev.hoi.client.ui.tooltip.Tooltips.ScrolledTooltip previous=null;
        for(int step=0;step<2;step++) {
            context.getInput().setCursorPos((cursor[0]+step*6)*2,cursor[1]*2);context.waitTicks(3);
            var bounds=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();var tip=screen.tooltipBounds();if(tip==null||tip.x()<dev.hoi.client.ui.tooltip.Tooltips.PADDING||tip.y()<dev.hoi.client.ui.tooltip.Tooltips.PADDING||tip.x()+tip.width()+dev.hoi.client.ui.tooltip.Tooltips.PADDING>screen.width||tip.y()+tip.height()+dev.hoi.client.ui.tooltip.Tooltips.PADDING>screen.height)throw new AssertionError("Trait tooltip must fit viewport");return tip;});
            if(previous!=null&&bounds.x()-previous.x()!=6)throw new AssertionError("Trait tooltip must follow cursor within the node");previous=bounds;
            context.takeScreenshot("hoi-trait-cursor-"+step+"-"+name+"-"+resolution[0]+"x"+resolution[1]+"-gui2");
        }
        context.getInput().setCursorPos(resolution[0]-5,80);context.waitTicks(2);
    }
    private static void leaderTooltips(ClientGameTestContext context,DialogView view,String name,int[] resolution) {
        var hero=view.tiles().stream().filter(t->t.section().equals("leader")).findFirst().orElseThrow();
        if(hero.gauge()==null||hero.gauge().tooltip().isBlank())throw new AssertionError("Reviewed source must include the authoritative experience gauge and tooltip");
        for(String target:List.of("experience","skill","ability","fortress_buster","offensive_doctrine","adaptable","preferred")){
            var node=view.tiles().stream().filter(t->t.section().equals(target)).map(DialogView.Tile::traitNode).filter(Objects::nonNull).findFirst().orElse(null);
            if(List.of("fortress_buster","offensive_doctrine","adaptable").contains(target)&&(node==null||!context.computeOnClient(client->((CommanderTraits)client.gui.screen()).visible(node)))||target.equals("preferred")&&view.tiles().stream().noneMatch(t->t.section().equals("preferred-tactic-info")))continue;
            var position=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();return node!=null?new int[]{screen.x((node.terrain()?502.5:180)+104*node.column()),screen.y(63+27.5*node.row())}:new int[]{screen.x(target.equals("experience")?70:target.equals("skill")?50:target.equals("ability")?71:80),screen.y(target.equals("experience")?76:target.equals("skill")?50:target.equals("ability")?60:365)};});
            context.getInput().setCursorPos(position[0]*2,position[1]*2);context.waitTicks(3);
            context.runOnClient(client->{if(((CommanderTraits)client.gui.screen()).tooltipBounds()==null)throw new AssertionError("Leader source tooltip must be reachable: "+target);});
            context.takeScreenshot("hoi-trait-"+target+"-"+name+"-"+resolution[0]+"x"+resolution[1]+"-gui2");
            if(node==null&&!target.equals("ability"))continue;
            int summary=context.computeOnClient(client->((CommanderTraits)client.gui.screen()).tooltipBounds().height());context.waitTicks(32);
            context.runOnClient(client->{if(((CommanderTraits)client.gui.screen()).tooltipBounds().height()<=summary)throw new AssertionError("Trait window descriptions must follow after the original delay: "+target);});
            context.takeScreenshot("hoi-trait-"+target+"-late-"+name+"-"+resolution[0]+"x"+resolution[1]+"-gui2");
        }
        context.getInput().setCursorPos(resolution[0]-5,80);context.waitTicks(2);
    }
    private static void leftList(ClientGameTestContext context,String name,DialogView view) {
        context.setScreen(()->new CommanderTraits(view,null,action->{}));context.waitTicks(3);
        for(int row=0;row<30;row++) {
            int step=row;var position=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();return new int[]{screen.x(step%2==0?30:90),screen.y(90+step*8)};});
            context.getInput().setCursorPos(position[0]*2,position[1]*2);context.waitTicks(1);
            context.runOnClient(client->{if(((CommanderTraits)client.gui.screen()).tooltipBounds()!=null)throw new AssertionError("The original left list has no tooltip: "+name+" row "+step);});
            if(row==1)context.takeScreenshot("hoi-trait-left-list-"+name+"-gui2");
        }
    }
    private static void loneWolf(ClientGameTestContext context,DialogView tree,DialogView question) {
        var sent=new ArrayList<DialogPayloads.Action>();context.setScreen(()->new CommanderTraits(tree,null,sent::add));context.waitTicks(3);
        var position=context.computeOnClient(client->{var button=((CommanderTraits)client.gui.screen()).choiceButton("lone_wolf");if(button==null||!button.active)throw new AssertionError("Lone wolf must be on sale like any other trait");return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2};});
        context.getInput().setCursorPos(position[0]*2,position[1]*2);context.waitTicks(3);context.takeScreenshot("hoi-trait-lone-wolf-gui2");context.waitTicks(32);context.takeScreenshot("hoi-trait-lone-wolf-late-gui2");
        context.runOnClient(client->{((CommanderTraits)client.gui.screen()).mouseClicked(new net.minecraft.client.input.MouseButtonEvent(position[0],position[1],new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);if(sent.size()!=1||!sent.getFirst().choice().equals("lone_wolf"))throw new AssertionError("Lone wolf must send its issued choice: "+sent);});
        context.setScreen(()->{var behind=new CommanderTraits(tree,null,action->{});var window=net.minecraft.client.Minecraft.getInstance().getWindow();behind.init(window.getGuiScaledWidth(),window.getGuiScaledHeight());var screen=new CommanderConfirmation(question,(shown,choice)->{});screen.backdrop(behind);return screen;});
        context.getInput().setCursorPos(5,5);context.waitTicks(3);context.runOnClient(client->{if(!((CommanderConfirmation)client.gui.screen()).choiceButton("confirm").active)throw new AssertionError("The lone wolf purchase must be confirmable");});context.takeScreenshot("hoi-trait-lone-wolf-confirm-gui2");
    }
    private static void states(ClientGameTestContext context,DialogView view) {
        var owned=view.tiles().stream().filter(t->t.traitNode()!=null&&t.traitNode().owned()).map(DialogView.Tile::section).toList();
        var states=new LinkedHashMap<String,java.util.function.Predicate<DialogView.TraitNode>>();
        states.put("owned",n->n.owned()&&n.assignable());states.put("available",n->n.available());
        states.put("exclusive",n->n.assignable()&&!n.owned()&&!Collections.disjoint(n.exclusive(),owned));
        states.put("parents",n->n.assignable()&&!n.owned()&&!n.available()&&!n.parents().isEmpty()&&Collections.disjoint(n.parents(),owned)&&Collections.disjoint(n.exclusive(),owned));
        states.forEach((state,matches)->{
            var tile=view.tiles().stream().filter(t->t.traitNode()!=null&&matches.test(t.traitNode())&&context.computeOnClient(client->((CommanderTraits)client.gui.screen()).visible(t.traitNode()))).findFirst().orElseThrow(()->new AssertionError("No visible trait is "+state));
            String reason=state.equals("exclusive")?"상호 배타적인 특성이 이미 사용 중입니다.":state.equals("parents")?"상위 특성":state.equals("available")?"£command_power":"";
            if(!tile.detail().contains(reason)||reason.isEmpty()&&(tile.detail().contains("§c")||tile.detail().contains("£command_power")))throw new AssertionError("The trait must carry the original text for "+state+": "+tile.detail());
            var node=tile.traitNode();var position=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();return new int[]{screen.x((node.terrain()?502.5:180)+104*node.column()),screen.y(63+27.5*node.row())};});
            context.getInput().setCursorPos(position[0]*2,position[1]*2);context.waitTicks(3);
            context.runOnClient(client->{if(((CommanderTraits)client.gui.screen()).tooltipBounds()==null)throw new AssertionError("The tooltip must open for "+state);});
            context.takeScreenshot("hoi-trait-state-"+state+"-"+tile.section()+"-gui2");
        });
    }
    private static void unpaid(ClientGameTestContext context,DialogView tree,DialogView question) {
        var sent=new ArrayList<String>();
        context.setScreen(()->{var behind=new CommanderTraits(tree,null,action->{});var window=net.minecraft.client.Minecraft.getInstance().getWindow();behind.init(window.getGuiScaledWidth(),window.getGuiScaledHeight());var screen=new CommanderConfirmation(question,(shown,choice)->sent.add(choice));screen.backdrop(behind);return screen;});
        context.getInput().setCursorPos(5,5);context.waitTicks(3);context.takeScreenshot("hoi-trait-confirm-unpaid-gui2");
        context.runOnClient(client->{
            var screen=(CommanderConfirmation)client.gui.screen();var button=screen.choiceButton("confirm");
            if(button==null||button.active||!screen.choiceButton("cancel").active)throw new AssertionError("The original shows the confirm button switched off without the command power");
            screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(button.getX()+5,button.getY()+5,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0)),false);
            screen.keyPressed(new net.minecraft.client.input.KeyEvent(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN,0,0));
            if(!sent.isEmpty())throw new AssertionError("A switched off confirm button must send nothing: "+sent);
            screen.onClose();if(!sent.equals(List.of("cancel")))throw new AssertionError("Closing must cancel once: "+sent);
        });
    }
    private static void headerLines(ClientGameTestContext context,Path photo) {
        var area=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();int gui=client.getWindow().getGuiScale();return new int[]{screen.x(62.5)*gui,screen.y(26)*gui,screen.x(137)*gui,screen.y(52)*gui};});
        UiTextLines.separated(photo,area[0],area[1],area[2],area[3],250,2);
    }
    private static void tacticLines(ClientGameTestContext context,Path photo) {
        var area=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();int gui=client.getWindow().getGuiScale();return new int[]{screen.x(65)*gui,screen.y(341)*gui,screen.x(90)*gui,screen.y(383)*gui};});
        var rows=UiTextLines.rows(photo,area[0],area[1],area[2],area[3],250);
        if(rows.size()!=3)throw new AssertionError("The preferred tactic title, name and skill lines must stay apart in "+photo.getFileName()+": "+rows.stream().map(Arrays::toString).toList());
    }
    public static void run(ClientGameTestContext context) {
        String directory=System.getenv("HOI_COMMANDER_PREVIEW");if(directory==null)return;
        try {
            var tree=source(directory,"kor-marshal-trait-tree").issued(UUID.randomUUID().toString(),4);var sent=new ArrayList<DialogPayloads.Action>();
            context.getInput().resizeWindow(2560,1440);context.runOnClient(client->client.options.guiScale().set(2));context.setScreen(()->new CommanderTraits(tree,null,sent::add));context.waitTicks(3);
            var position=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();var button=screen.choiceButton("fast_planner");if(button==null||!button.active)throw new AssertionError("Server-issued trait purchase must be clickable");return new int[]{button.getX()+button.getWidth()/2,button.getY()+button.getHeight()/2};});
            context.getInput().setCursorPos(2500,1400);context.waitTicks(3);context.takeScreenshot("hoi-commander-trait-tree-marshal-gui2");
            context.getInput().setCursorPos(position[0]*2,position[1]*2);context.waitTicks(3);context.takeScreenshot("hoi-commander-trait-tree-native-tooltip-gui2");
            context.runOnClient(client->{var screen=(CommanderTraits)client.gui.screen();var click=new net.minecraft.client.input.MouseButtonEvent(position[0],position[1],new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));screen.mouseClicked(click,false);screen.mouseClicked(click,true);if(!sent.equals(List.of(new DialogPayloads.Action(tree.token(),4,"fast_planner"))))throw new AssertionError("Trait must send one issued token/revision/choice");screen.update(tree.issued(tree.token(),3));screen.mouseClicked(click,false);if(sent.size()!=1)throw new AssertionError("Stale trait reply must not unlock pending purchase");screen.update(tree.issued(tree.token(),5));if(!screen.choiceButton("fast_planner").active)throw new AssertionError("Authoritative rejection must unlock purchase");});
            for(int[] resolution:List.of(new int[]{1280,720},new int[]{2560,1440}))for(String name:List.of("kor-marshal-trait-owned","kor-jeon-trait-tree","kor-navy-trait-tree")) {context.getInput().resizeWindow(resolution[0],resolution[1]);var view=source(directory,name).issued(UUID.randomUUID().toString(),0);context.setScreen(()->new CommanderTraits(view,null,a->{}));context.waitTicks(3);if(name.equals("kor-navy-trait-tree"))context.runOnClient(client->{var screen=(CommanderTraits)client.gui.screen();var node=view.tiles().stream().filter(t->t.section().equals("torpedo_bomber")).findFirst().orElseThrow().traitNode();if(!screen.visible(node))throw new AssertionError("Admiral bomber trait must be visible before scrolling");for(var rows:Map.of("cruiser_captain",List.of("§e구축함§r","  £naval_speed_modifier_texticon  해군 속도: §a+10%§r","  £offence_modifier_texticon  해군 피해: §a+10.00%§r","§e호위함§r","  £naval_speed_modifier_texticon  해군 속도: §a+10%§r","  £offence_modifier_texticon  해군 피해: §a+10.00%§r"),"fleet_protector",List.of("£screening_efficiency_modifier_texticon  은닉 효율: §a+20.0%§r")).entrySet())if(!view.tiles().stream().filter(t->t.section().equals(rows.getKey())).findFirst().orElseThrow().traitNode().effects().equals(rows.getValue()))throw new AssertionError("Owned trait rows must list only its effects: "+rows.getKey());});context.getInput().setCursorPos(resolution[0]-5,80);context.waitTicks(2);var photo=context.takeScreenshot("hoi-commander-"+name+"-"+resolution[0]+"x"+resolution[1]+"-gui2");headerLines(context,photo);if(view.tiles().stream().anyMatch(t->t.section().equals("preferred-tactic-info")))tacticLines(context,photo);hoverTracking(context,view,name,resolution);leaderTooltips(context,view,name,resolution);}
            context.runOnClient(client->{var screen=(CommanderTraits)client.gui.screen();int x=screen.width/2,y=screen.height/2;if(!screen.mouseScrolled(x,y,0,-20))throw new AssertionError("Overflowing regular tree must accept independent scroll");});context.waitTicks(3);context.takeScreenshot("hoi-commander-trait-regular-scroll-gui2");
            context.getInput().resizeWindow(854,480);context.setScreen(()->new CommanderTraits(tree,null,a->{}));context.waitTicks(3);headerLines(context,context.takeScreenshot("hoi-commander-trait-tree-small-window"));
            context.getInput().resizeWindow(2560,1440);
            var owned=source(directory,"kor-marshal-trait-owned").issued(UUID.randomUUID().toString(),0);leftList(context,"owned",owned);states(context,owned);
            unpaid(context,tree,source(directory,"kor-marshal-trait-unpaid").issued(UUID.randomUUID().toString(),0));
            loneWolf(context,source(directory,"kor-lone-wolf-tree").issued(UUID.randomUUID().toString(),0),source(directory,"kor-lone-wolf-confirm").issued(UUID.randomUUID().toString(),0));leftList(context,"advisor-roles",source(directory,"kor-advisor-roles"));
            for(String name:List.of("kor-advisor-row-trait-tree","kor-no-trait-tree","kor-skill-above-ten-tree"))leftList(context,name,source(directory,name).issued(UUID.randomUUID().toString(),0));
            CommanderAdvisorTest.run(context,directory);
        } catch(java.io.IOException error){throw new AssertionError("Server trait tree fixtures unavailable",error);}
    }
}
