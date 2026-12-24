package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;

final class CommanderGroupHeadquartersTest {
    private CommanderGroupHeadquartersTest() {}
    static void run(ClientGameTestContext game,MenuView menu){
        View source;try{source=new Snapshot(Files.readString(Path.of(Objects.requireNonNull(System.getenv("HOI_COMMANDER_PREVIEW"),"Authoritative commander fixtures are required"),"kor-command-panel-army-group-hq.json"))).view();}catch(java.io.IOException error){throw new java.io.UncheckedIOException(error);}
        var group=source.cards().stream().filter(c->c.role()==Mode.ARMY_GROUP&&c.panel()!=null&&!CommanderPanels.headquarterIds(c,source.cards()).isEmpty()).findFirst().orElseThrow(()->new AssertionError("The fixture must contain a group with a deployed HQ"));
        var hq=group.panel().members().getFirst();var armies=source.cards().stream().filter(c->c.role()==Mode.ASSIGN_ARMY&&c.panel()!=null&&c.panel().parent().equals(group.id())).toList();
        var divisions=new HashSet<String>();armies.forEach(c->c.panel().divisionIds().forEach(id->divisions.add("unit/"+id)));
        var owner=armies.stream().filter(c->c.id().equals(hq.data().attachedArmy())).findFirst().orElseThrow(()->new AssertionError("The HQ row must name its army"));
        if(!CommanderPanels.headquarterIds(group,source.cards()).equals(Set.of(hq.id()))||divisions.contains("unit/"+hq.id())||!hq.data().orderWarning().isEmpty())throw new AssertionError("The fixture group must carry exactly one deployed HQ outside its armies without an order warning");
        var requests=new ArrayList<Open>();int previous=game.computeOnClient(c->c.options.guiScale().get());
        try{for(int[] size:List.of(new int[]{2560,1440},new int[]{2560,1369},new int[]{1280,720})){
            game.getInput().resizeWindow(size[0],size[1]);
            game.runOnClient(c->{c.options.guiScale().set(2);ClientCampaignHud.accept(HudPayloads.State.of(source.country(),menu.hud()));CommanderHud.reset();CommanderUnitHud.reset();CommanderHud.accept(new View(source.country(),c.level.dimension().identifier().toString(),source.branch(),source.cards(),source.wings(),true,source.theaters()));requests.clear();CommanderHud.requestObserver=requests::add;CommanderPanels.select(group.id(),false);});
            game.setScreen(MapCursor::new);game.getInput().setCursorPos(size[0]-30,90);game.waitTicks(2);
            game.runOnClient(c->{
                if(!CommanderUnitHud.selectedKeys().equals(divisions))throw new AssertionError("Selecting the group must keep its HQ out of the division selection: "+CommanderUnitHud.selectedKeys());
                if(!CommanderHud.divisionCountLabel(group).equals(Integer.toString(divisions.size())))throw new AssertionError("The group badge counts divisions without HQs");
                var hqRow=row(hq);var first=row(owner.panel().members().getFirst());var shown=rows();
                if((size[0]==2560?shown.size()!=divisions.size()+1:shown.size()<2)||!shown.getFirst().equals(hqRow))throw new AssertionError("The group list shows its HQ first above its army's divisions: "+shown.stream().map(h->h.icon()+"@"+h.y()+"/"+h.w()+":"+h.tip().replace('\n','|').substring(0,Math.min(60,h.tip().length()))).toList());
                if(hqRow.y()>=first.y()||hqRow.x()!=first.x()||hqRow.w()!=first.w()||hqRow.h()!=first.h())throw new AssertionError("The HQ row keeps the existing row shape and leads its army");
                if(c.options.guiScale().get()!=2||c.getWindow().getGuiScale()!=2)throw new AssertionError("Layout baseline requires actual GUI scale 2");
            });
            seam(game,game.takeScreenshot("hoi-army-group-hq-row-"+size[0]+"x"+size[1]+"-gui2"),5,7);
            game.runOnClient(c->{click(row(hq),InputConstants.MOUSE_BUTTON_LEFT);if(!CommanderUnitHud.selectedKeys().equals(Set.of("unit/"+hq.id()))||!requests.isEmpty())throw new AssertionError("Left-clicking the HQ row selects only that HQ without a request");});
            game.waitTicks(2);
            game.runOnClient(c->groupList(hq,owner,group,size[0]));
            var gson=new com.google.gson.Gson();var json=gson.toJsonTree(hq).getAsJsonObject();json.getAsJsonObject("data").addProperty("attachedArmy","");var detail=gson.fromJson(json,Member.class);
            game.runOnClient(c->CommanderPanels.acceptDivisionDetails(List.of(detail)));game.waitTicks(2);
            game.runOnClient(c->{groupList(hq,owner,group,size[0]);click(row(hq),InputConstants.MOUSE_BUTTON_RIGHT);if(requests.size()!=1||!requests.getFirst().target().equals("FOCUS_UNIT")||!requests.getFirst().selection().equals(List.of("unit/"+hq.id())))throw new AssertionError("Right-clicking the HQ row focuses it: "+requests);requests.clear();});
            game.takeScreenshot("hoi-army-group-hq-selected-"+size[0]+"x"+size[1]+"-gui2");
            game.runOnClient(c->CommanderPanels.select(owner.id(),false));game.waitTicks(2);
            game.runOnClient(c->{if(CommanderPanels.hits().stream().anyMatch(h->h.gesture()!=null&&h.tip().contains("\n\n§Y"+hq.name()+"§!\n"))||rows().size()!=owner.panel().divisionIds().size())throw new AssertionError("The army list stays without its HQ row");});
            seam(game,game.takeScreenshot("hoi-army-without-hq-row-"+size[0]+"x"+size[1]+"-gui2"),3,7);
        }}finally{game.runOnClient(c->{CommanderHud.requestObserver=null;CommanderHud.reset();CommanderUnitHud.reset();c.options.guiScale().set(previous);});game.setScreen(()->null);}
    }
    private static void groupList(Member hq,Card owner,Card group,int width){var shown=rows();if(!CommanderUnitHud.selectedKeys().equals(Set.of("unit/"+hq.id()))||CommanderPanels.hits().stream().noneMatch(h->h.icon().equals("army_group_disband"))||shown.isEmpty()||!shown.getFirst().equals(row(hq))||shown.stream().noneMatch(h->h.equals(row(owner.panel().members().getFirst())))||width==2560&&shown.size()!=group.panel().divisionIds().size())throw new AssertionError("The selected HQ keeps its whole group list instead of the unassigned list: "+shown.size());}
    private static void seam(ClientGameTestContext game,Path screenshot,int from,int to){
        int[] list=game.computeOnClient(c->{var first=rows().getFirst();double unit=first.h()/33;return new int[]{(int)Math.round((first.x()-7*unit)*2),(int)Math.round((first.y()-60*unit)*2)};});
        try(var image=NativeImage.read(Files.newInputStream(screenshot))){
            for(int y=list[1]+from-1;y<list[1]+to;y++)for(int x=list[0]+12;x<list[0]+414;x++){int color=image.getPixel(x,y)&0xffffff;if(y<list[1]+from?x<list[0]+380&&Math.max(Math.max(color>>16,color>>8&255),color&255)>18:color!=(image.getPixel(x,list[1]+from)&0xffffff)||x<list[0]+380&&color!=0x101012)throw new AssertionError("The list backdrop must reach the header without a gap: "+(x-list[0])+","+(y-list[1])+" "+Integer.toHexString(color)+" in "+screenshot.getFileName());}
        }catch(java.io.IOException error){throw new java.io.UncheckedIOException(error);}
    }
    private static List<CommanderPanels.Hit> rows(){var c=net.minecraft.client.Minecraft.getInstance();var u=CommanderLayout.units(c.getWindow().getGuiScaledWidth(),c.getWindow().getGuiScaledHeight());return CommanderPanels.hits().stream().filter(h->h.gesture()!=null&&h.w()>u.size(100)&&h.tip().contains("\n\n§Y")).sorted(Comparator.comparingDouble(CommanderPanels.Hit::y)).toList();}
    private static CommanderPanels.Hit row(Member member){return rows().stream().filter(h->h.tip().contains("\n\n§Y"+member.name()+"§!\n")).findFirst().orElseThrow(()->new AssertionError("Missing list row: "+member.name()));}
    private static void click(CommanderPanels.Hit hit,int button){var screen=net.minecraft.client.Minecraft.getInstance().gui.screen();var event=new MouseButtonEvent(hit.x()+hit.w()/2.,hit.y()+hit.h()/2.,new MouseButtonInfo(button,0));if(!screen.mouseClicked(event,false))throw new AssertionError("A list row must consume actual screen input");screen.mouseReleased(event);}
}
