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
            var position=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();return node!=null?new int[]{screen.x((node.terrain()?502:180)+105*node.column()),screen.y(63+27.5*node.row())}:new int[]{screen.x(target.equals("experience")?70:target.equals("skill")?50:target.equals("ability")?71:80),screen.y(target.equals("experience")?76:target.equals("skill")?50:target.equals("ability")?60:365)};});
            context.getInput().setCursorPos(position[0]*2,position[1]*2);context.waitTicks(3);
            context.runOnClient(client->{if(((CommanderTraits)client.gui.screen()).tooltipBounds()==null)throw new AssertionError("Leader source tooltip must be reachable: "+target);});
            context.takeScreenshot("hoi-trait-"+target+"-"+name+"-"+resolution[0]+"x"+resolution[1]+"-gui2");
            if(node==null&&!target.equals("ability"))continue;
            int summary=context.computeOnClient(client->((CommanderTraits)client.gui.screen()).tooltipBounds().height());try {context.waitFor(client->((CommanderTraits)client.gui.screen()).tooltipBounds().height()>summary,200);}
            catch(AssertionError error) {throw new AssertionError("Trait window descriptions must follow after the original delay: "+target,error);}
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
            var node=tile.traitNode();var position=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();return new int[]{screen.x((node.terrain()?502:180)+105*node.column()),screen.y(63+27.5*node.row())};});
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
    private static java.awt.image.BufferedImage tree(ClientGameTestContext context,DialogView view,java.util.function.UnaryOperator<DialogView.Tile> change,String shot) throws java.io.IOException {
        var tiles=view.tiles().stream().map(t->t.traitNode()==null?t:change.apply(t)).filter(Objects::nonNull).toList();
        var shown=new DialogView(view.token(),view.revision(),view.kind(),view.title(),view.subtitle(),view.body(),view.flag(),view.image(),view.sound(),tiles,view.choices(),view.presentation(),view.remainingDays());
        context.setScreen(()->new CommanderTraits(shown,null,action->{}));context.waitTicks(3);return javax.imageio.ImageIO.read(context.takeScreenshot(shot).toFile());
    }
    private static DialogView.Tile alone(DialogView.Tile tile,String icon) {
        var n=tile.traitNode();
        return new DialogView.Tile(tile.section(),tile.name(),tile.value(),icon,tile.detail(),tile.gauge(),tile.overlay(),tile.leader(),new DialogView.TraitNode(n.row(),n.column(),n.terrain(),List.of(),List.of(),n.owned(),n.assignable(),n.available(),n.kind(),n.needed(),n.bonuses(),n.effects()));
    }
    private static int[] changed(java.awt.image.BufferedImage before,java.awt.image.BufferedImage after,int left,int top,int right,int bottom,int step) {
        int[] box={right,bottom,left,top};
        for(int y=top;y<bottom;y++)for(int x=left;x<right;x++) {
            int a=before.getRGB(x,y),b=after.getRGB(x,y),difference=0;for(int shift=0;shift<24;shift+=8)difference=Math.max(difference,Math.abs((a>>shift&255)-(b>>shift&255)));
            if(difference>step) {box[0]=Math.min(box[0],x);box[1]=Math.min(box[1],y);box[2]=Math.max(box[2],x+1);box[3]=Math.max(box[3],y+1);}
        }
        return box;
    }
    private static void medals(ClientGameTestContext context,DialogView view,String name) throws java.io.IOException {
        context.getInput().setCursorPos(5,5);
        var empty=tree(context,view,tile->null,"hoi-trait-centre-empty-"+name);
        var rings=tree(context,view,tile->alone(tile,""),"hoi-trait-centre-rings-"+name);
        var medals=tree(context,view,tile->alone(tile,tile.icon()),"hoi-trait-centre-medals-"+name);
        int[] cell=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();return new int[]{screen.x(19.5)-screen.x(0),screen.x(15)-screen.x(0)};});
        var states=new TreeSet<String>();var off=new ArrayList<String>();int seen=0;
        for(var tile:view.tiles()) {
            var node=tile.traitNode();if(node==null||tile.icon().isEmpty()||!context.computeOnClient(client->((CommanderTraits)client.gui.screen()).visible(node)))continue;
            int[] at=context.computeOnClient(client->{var screen=(CommanderTraits)client.gui.screen();return new int[]{screen.x((node.terrain()?469:147)+105*node.column())*2,screen.y(55+27.5*node.row())*2};});
            int size=cell[0]*2;int[] ring=changed(empty,rings,at[0]-4,at[1]-4,at[0]+cell[1]*2,at[1]+size+4,2),medal=changed(rings,medals,at[0]-4,at[1]-4,at[0]+size-4,at[1]+size+4,6);
            if(ring[2]<=ring[0]||medal[2]<=medal[0])throw new AssertionError("The circle and the medal must both be drawn: "+name+" "+tile.section());
            String state=node.owned()?"picked":node.available()?"pickable":"disabled";states.add(state);seen++;
            if(ring[0]!=at[0]+1+(state.equals("disabled")?1:0))throw new AssertionError("Only the frame of a trait that cannot be chosen starts one pixel to the right: "+name+" "+tile.section()+" "+state+" "+ring[0]+" "+at[0]);
            double radius=(ring[3]-ring[1])/2.0,x=(medal[0]+medal[2])/2.0-ring[0]-radius,y=(medal[1]+medal[3])/2.0-ring[1]-radius;
            if(Math.abs(x)>1||Math.abs(y)>1)off.add(tile.section()+"/"+state+" "+x+","+y);
        }
        if(!off.isEmpty())throw new AssertionError("Every medal must sit in the middle of its circle: "+name+" "+off);
        if(seen<20||name.contains("marshal")&&states.size()!=3)throw new AssertionError("The medal check must see the whole tree and its three states: "+name+" "+seen+" "+states);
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
            for(int[] resolution:List.of(new int[]{1280,720},new int[]{2560,1440}))for(String name:List.of("kor-marshal-trait-owned","kor-jeon-trait-tree","kor-navy-trait-tree")) {context.getInput().resizeWindow(resolution[0],resolution[1]);var view=source(directory,name).issued(UUID.randomUUID().toString(),0);context.setScreen(()->new CommanderTraits(view,null,a->{}));context.waitTicks(3);if(name.equals("kor-navy-trait-tree"))context.runOnClient(client->{var screen=(CommanderTraits)client.gui.screen();var node=view.tiles().stream().filter(t->t.section().equals("torpedo_bomber")).findFirst().orElseThrow().traitNode();if(!screen.visible(node))throw new AssertionError("Admiral bomber trait must be visible before scrolling");for(var rows:Map.of("cruiser_captain",List.of("§e구축함§r","  £naval_speed_modifier_texticon  해군 속도: §a+10%§r","  £offence_modifier_texticon  해군 피해: §a+10.00%§r","§e호위함§r","  £naval_speed_modifier_texticon  해군 속도: §a+10%§r","  £offence_modifier_texticon  해군 피해: §a+10.00%§r"),"fleet_protector",List.of("£screening_efficiency_modifier_texticon  은닉 효율: §a+20.0%§r")).entrySet())if(!view.tiles().stream().filter(t->t.section().equals(rows.getKey())).findFirst().orElseThrow().traitNode().effects().equals(rows.getValue()))throw new AssertionError("Owned trait rows must list only its effects: "+rows.getKey());});context.getInput().setCursorPos(resolution[0]-5,80);context.waitTicks(2);var photo=context.takeScreenshot("hoi-commander-"+name+"-"+resolution[0]+"x"+resolution[1]+"-gui2");headerLines(context,photo);if(view.tiles().stream().anyMatch(t->t.section().equals("preferred-tactic-info")))tacticLines(context,photo);hoverTracking(context,view,name,resolution);leaderTooltips(context,view,name,resolution);medals(context,view,name+"-"+resolution[0]+"x"+resolution[1]+"-gui2");}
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
