package dev.hoi.client.map.commander;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.protocol.commander.CommanderBattlePayloads;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.hud.*;
import dev.hoi.protocol.menu.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.resources.Identifier;

final class CommanderDivisionStateTest {
    private CommanderDivisionStateTest() {}
    private static final Map<String,String> RECALL=Map.of("recall","이 사단은 소환 중입니다. 소환까지 남은 일수: 6","recall_blocked","§c모든 의용군이 유효한 보급 연결을 확보한 경우에만 의용군을 소환할 수 있습니다§r");
    private record Row(Member member,double left,double top,double unit) {}
    private static String recalled(String json) {
        var root=JsonParser.parseString(json).getAsJsonObject();var left=new HashSet<>(RECALL.keySet());
        for(var card:root.getAsJsonArray("cards")){
            var panel=card.getAsJsonObject().getAsJsonObject("panel");if(panel==null)continue;
            var rows=panel.getAsJsonArray("members").asList().stream().map(m->m.getAsJsonObject().getAsJsonObject("data")).filter(Objects::nonNull).toList();
            if(rows.stream().allMatch(data->data.getAsJsonArray("combats").isEmpty()))continue;
            for(var data:rows){String key=data.getAsJsonArray("combats").isEmpty()?"recall":"recall_blocked";if(left.remove(key))data.getAsJsonObject("tooltips").addProperty(key,RECALL.get(key));}
        }
        if(!left.isEmpty())throw new AssertionError("The source army needs a division in battle and one out of battle");return root.toString();
    }
    static void run(ClientGameTestContext game,MenuView menu) {
        View source;try{source=new Snapshot(recalled(Files.readString(Path.of(Objects.requireNonNull(System.getenv("HOI_COMMANDER_PREVIEW"),"Authoritative commander fixtures are required"),"kor-army-division-states.json")))).view();}catch(IOException error){throw new java.io.UncheckedIOException(error);}
        var army=source.cards().stream().filter(c->c.role()==Mode.ASSIGN_ARMY&&c.panel()!=null&&c.panel().members().stream().anyMatch(m->!m.data().combats().isEmpty())).findFirst().orElseThrow();
        var requests=new ArrayList<CommanderBattlePayloads.Request>();int previous=game.computeOnClient(c->c.options.guiScale().get());
        try{for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})){
            game.getInput().resizeWindow(size[0],size[1]);String suffix="-"+size[0]+"x"+size[1]+"-gui2";
            game.runOnClient(c->{c.options.guiScale().set(2);ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));CommanderBattleHud.reset();CommanderHud.reset();CommanderUnitHud.reset();CommanderBattleHud.requestObserver=requests::add;CommanderHud.accept(new View("KOR",c.level.dimension().identifier().toString(),Mode.ARMY,source.cards(),source.wings(),true,source.theaters()));CommanderPanels.select(army.id(),false);});
            game.setScreen(MapCursor::new);var seen=new HashSet<String>();var checked=new HashSet<String>();
            for(int page=1;seen.size()<10;page++){
                game.getInput().setCursorPos(size[0]-30,size[1]/2.);game.waitTicks(3);
                var rows=game.computeOnClient(c->{
                    var shown=army.panel().members().stream().map(m->{var name=CommanderPanels.hits().stream().filter(h->h.tip().contains("§Y"+m.name()+"§!\n")).findFirst().orElse(null);return name==null?null:new Row(m,(name.x()-7*name.h()/33)*2,name.y()*2,name.h()*2/33);}).filter(Objects::nonNull).toList();
                    for(var row:shown){
                        var data=row.member().data();boolean dug=Set.of("IDLE","TRAINING").contains(data.activity())&&data.entrenchment()>0;
                        if(at(row,"division_movement")!=Set.of("MOVING","ATTACKING","REDEPLOYING").contains(data.activity())||at(row,"division_entrenchment/"+row.member().id())!=dug||at(row,"division_combat")==data.combats().isEmpty())throw new AssertionError("Row controls must follow the state "+data.activity()+": "+row.member().name());
                    }
                    return shown;
                });
                if(rows.stream().filter(row->seen.add(row.member().id())).count()==0||size[0]==2560&&rows.size()!=10)throw new AssertionError("The army must list its ten divisions: "+rows.size()+" of "+seen.size());
                var image=game.takeScreenshot("hoi-army-division-states"+(page==1?"":"-"+page)+suffix);if(size[0]==2560)pixels(game,image,rows);
                for(String state:List.of("MOVING","REDEPLOYING","ATTACKING"))for(boolean fighting:List.of(false,true)){
                    var row=rows.stream().filter(r->r.member().data().activity().equals(state)&&r.member().data().combats().isEmpty()!=fighting).findFirst().orElse(null);if(row==null||!checked.add(state+fighting))continue;
                    hover(game,row,164,17,row.member().data().tooltips().get("movement"),"hoi-army-division-"+state.toLowerCase(Locale.ROOT)+(fighting?"-battle":"")+suffix);
                }
                for(String key:RECALL.keySet()){
                    var row=rows.stream().filter(r->r.member().data().tooltips().containsKey(key)).findFirst().orElse(null);if(row==null||!checked.add(key))continue;
                    hover(game,row,433+46*row.member().data().combats().size(),9,RECALL.get(key),"hoi-army-division-"+key+suffix);
                }
                var fighter=rows.stream().filter(r->!r.member().data().combats().isEmpty()).findFirst().orElse(null);
                if(fighter!=null&&checked.add("combat")){
                    var combat=fighter.member().data().combats().getFirst();
                    hover(game,fighter,442,16,combat.tooltip(),"hoi-army-division-combat"+suffix);
                    game.runOnClient(c->{
                        var before=CommanderUnitHud.selectedKeys();double x=(fighter.left()+442*fighter.unit())/2,y=(fighter.top()+16*fighter.unit())/2;requests.clear();
                        CommanderHud.clickAt(x,y,InputConstants.MOUSE_BUTTON_RIGHT,false);if(!requests.isEmpty())throw new AssertionError("Right click must not open a battle");
                        if(!CommanderHud.clickAt(x,y,InputConstants.MOUSE_BUTTON_LEFT,false)||requests.size()!=1||requests.getFirst().action()!=CommanderBattlePayloads.Action.OPEN||requests.getFirst().kind()!=CommanderBattlePayloads.Kind.LAND||!requests.getFirst().id().equals(combat.battle()))throw new AssertionError("The battle picture must open its land battle: "+requests);
                        CommanderHud.clickAt(x,y,InputConstants.MOUSE_BUTTON_LEFT,false);if(requests.size()!=1)throw new AssertionError("An open battle must not be requested twice: "+requests);
                        if(!CommanderUnitHud.selectedKeys().equals(before))throw new AssertionError("Opening a battle must keep the selected divisions");CommanderBattleHud.reset();
                    });
                }
                var first=rows.getFirst();game.runOnClient(c->CommanderPanels.scrollAt((first.left()+200*first.unit())/2,(first.top()+16*first.unit())/2,-1));
            }
            if(checked.size()!=7)throw new AssertionError("Every division state must be hovered: "+checked);
        }}finally{game.runOnClient(c->{CommanderBattleHud.reset();CommanderBattleHud.requestObserver=null;CommanderHud.reset();CommanderUnitHud.reset();c.options.guiScale().set(previous);});game.setScreen(()->null);}
    }
    private static boolean at(Row row,String icon) {return CommanderPanels.hits().stream().anyMatch(h->h.icon().equals(icon)&&Math.abs(h.y()*2-row.top())<=5*row.unit());}
    private static void hover(ClientGameTestContext game,Row row,int x,int y,String tooltip,String name) {
        game.getInput().setCursorPos(row.left()+x*row.unit(),row.top()+y*row.unit());game.waitTicks(3);String text=UiCommandLabels.withoutShortcuts(tooltip);
        game.runOnClient(c->{if(text.isEmpty()||!CommanderHud.renderedTooltip().equals(TooltipDelay.summary(text)))throw new AssertionError("Tooltip differs for "+name+": "+CommanderHud.renderedTooltip());});
        if(TooltipDelay.delayed(text)){game.waitTicks(25);game.runOnClient(c->{if(!CommanderHud.renderedTooltip().equals(TooltipDelay.full(text)))throw new AssertionError("Long hover must add the arrival time for "+name+": "+CommanderHud.renderedTooltip());});}
        game.takeScreenshot(name);
    }
    private static void pixels(ClientGameTestContext game,Path screenshot,List<Row> rows) {
        try(var image=NativeImage.read(Files.newInputStream(screenshot))) {
            for(var row:rows) {
                var data=row.member().data();int march=List.of("MOVING","ATTACKING","REDEPLOYING").indexOf(data.activity()),x=(int)Math.round(row.left()),y=(int)Math.round(row.top());
                if(march>=0)same(game,image,"commander/commands/unitlist_movement_icon/frame_"+march,x+153,y+4,0,0,22,26);
                boolean dug=march<0&&data.entrenchment()>0;if(dug)same(game,image,"commander/commands/unitlist_dig_in_icon/frame_0",x+154,y+4,0,0,22,26);
                int bar=0;for(int px=x+176;px<x+182;px++)for(int py=y+2;py<y+30;py++)if(image.getPixel(px,py)!=image.getPixel(x+183,py))bar++;
                if(bar>84!=dug)throw new AssertionError("Only an entrenched division shows its entrenchment bar: "+data.activity()+" "+bar);
                for(String key:RECALL.keySet())if(data.tooltips().containsKey(key)){int from=key.equals("recall")?0:53;same(game,image,"decision/ui/timer",x+420+46*data.combats().size()-from,y-5,from,0,from+26,28);}
                for(int n=0;n<data.combats().size();n++) {
                    var combat=data.combats().get(n);int left=x+421+46*n,filled=(int)Math.round(40*combat.progress());
                    same(game,image,"commander/commands/land_unit_combat_icon/frame_"+(combat.attacking()?0:1),left,y,0,0,42,25);
                    same(game,image,"commander/commands/land_unit_combat_progressbar/fill/frame_0",left+1,y+25,0,0,filled,5);same(game,image,"commander/commands/land_unit_combat_progressbar/background/frame_0",left+1,y+25,filled,0,40,5);
                }
            }
        }catch(IOException error){throw new AssertionError(error);}
    }
    private static void same(ClientGameTestContext game,NativeImage image,String asset,int x,int y,int fromX,int fromY,int toX,int toY) {
        int[] result=game.computeOnClient(client->{
            try(var stream=client.getResourceManager().getResource(Identifier.parse("hoi:textures/gui/"+asset+".png")).orElseThrow().open();var source=NativeImage.read(stream)) {
                int opaque=0,wrong=0;for(int px=fromX;px<toX;px++)for(int py=fromY;py<toY;py++)if(source.getPixel(px,py)>>>24==255){opaque++;int a=source.getPixel(px,py),b=image.getPixel(x+px,y+py);if(Math.abs((a>>16&255)-(b>>16&255))>2||Math.abs((a>>8&255)-(b>>8&255))>2||Math.abs((a&255)-(b&255))>2)wrong++;}
                return new int[]{opaque,wrong};
            }catch(IOException error){throw new AssertionError(error);}
        });
        if(toX>fromX&&result[0]==0||result[1]>0)throw new AssertionError("Source pixels must be drawn at their original place: "+asset+" at "+x+","+y+" "+Arrays.toString(result));
    }
}
