package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.screen.commander.CommanderConfirmation;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.industry.IndustryQueueDragTest;
import dev.hoi.client.screen.industry.IndustryScreen;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.commander.CommanderOrderPayloads;
import dev.hoi.protocol.commander.CommanderShipPayloads;
import dev.hoi.protocol.dialog.DialogPayloads;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.industry.IndustryPayloads;
import dev.hoi.protocol.industry.IndustryView;
import dev.hoi.protocol.menu.MenuTab;
import dev.hoi.protocol.menu.MenuView;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetTooltipHolder;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.*;

final class CommanderNavalRefitTest {
    private static final List<int[]> SIZES=List.of(new int[]{1920,1080},new int[]{2560,1440});
    private CommanderNavalRefitTest() {}
    private static CommanderPanels.Hit hit(String icon){return CommanderPanels.hits().stream().filter(h->h.icon().equals(icon)).findFirst().orElseThrow(()->new AssertionError("Missing naval control "+icon));}
    private static void click(Minecraft client,CommanderPanels.Hit h,int button){var event=new MouseButtonEvent(h.x()+h.w()/2.,h.y()+h.h()/2.,new MouseButtonInfo(button,0));if(!client.gui.screen().mouseClicked(event,false))throw new AssertionError("Naval input not consumed");client.gui.screen().mouseReleased(event);}
    private static MouseButtonEvent at(AbstractWidget widget,int button){return new MouseButtonEvent(widget.getX()+widget.getWidth()/2.,widget.getY()+widget.getHeight()/2.,new MouseButtonInfo(button,0));}
    private static void press(Screen screen,AbstractWidget widget,int button){screen.mouseClicked(at(widget,button),false);screen.mouseReleased(at(widget,button));}
    private static void hover(ClientGameTestContext game,AbstractWidget widget){game.getInput().setCursorPos((widget.getX()+widget.getWidth()/2)*2,(widget.getY()+widget.getHeight()/2)*2);}
    private static Object field(Object owner,String name,Object... value){try{var f=owner.getClass().getDeclaredField(name);f.setAccessible(true);if(value.length>0)f.set(owner,value[0]);return f.get(owner);}catch(ReflectiveOperationException e){throw new AssertionError(e);}}
    private static Tooltip tooltip(AbstractWidget widget){try{var f=AbstractWidget.class.getDeclaredField("tooltip");f.setAccessible(true);return ((WidgetTooltipHolder)f.get(widget)).get();}catch(ReflectiveOperationException e){throw new AssertionError(e);}}
    private static List<String> lines(Tooltip tooltip){
        var result=new ArrayList<String>();if(tooltip==null)return result;
        for(var line:tooltip.toCharSequence(Minecraft.getInstance())){var text=new StringBuilder();line.accept((index,style,point)->{text.append(style.getColor()==null?"":"["+style.getColor().getValue()+"]").appendCodePoint(point);return true;});result.add(text.toString());}
        return result;
    }
    private static String plain(List<String> lines){return String.join("\n",lines).replaceAll("\\[[0-9]+]","");}
    private static void sameTooltip(AbstractWidget widget,Tooltip source,String what){
        var expected=lines(source);String visible=plain(expected);
        if(!lines(tooltip(widget)).equals(expected)||visible.isBlank()||visible.contains("§")||visible.contains("£"))throw new AssertionError(what+" must show the exact server tooltip: "+visible);
    }
    private static DialogView dialog(String directory,String name)throws java.io.IOException{
        var view=new DialogPayloads.Show(Files.readString(Path.of(directory,name+".json")),true).view();
        if(view.kind()!=DialogView.Kind.COMMANDER||view.token().isEmpty())throw new AssertionError("Authoritative refit dialog fixture required: "+name);
        return view;
    }
    static void run(ClientGameTestContext game,MenuView menu,String directory)throws java.io.IOException{
        list(game,menu,directory);
        popups(game,directory);
        industry(game,directory);
    }
    private static List<CommanderPanels.Hit> refits(){return CommanderPanels.hits().stream().filter(h->h.icon().startsWith("ship_refit/")).toList();}
    private static void list(ClientGameTestContext game,MenuView menu,String directory)throws java.io.IOException{
        var source=new Snapshot(Files.readString(Path.of(directory,"kor-command-panel-navy.json"))).view();
        var offered=new CommanderShipPayloads.ForceSnapshot(Files.readString(Path.of(directory,"kor-ship-force-refit.json"))).force();
        var refitting=new CommanderShipPayloads.ForceSnapshot(Files.readString(Path.of(directory,"kor-ship-force-refitting.json"))).force().ships();
        var confirm=dialog(directory,"kor-navy-refit-confirm-dialog");var remove=dialog(directory,"kor-navy-refit-remove-dialog");
        var offers=offered.ships().stream().filter(CommanderShipPayloads.Row::refit).map(CommanderShipPayloads.Row::id).toList();String upgrade=offered.label("SHIP_REFIT_UPGRADE_TOOLTIP");
        if(offers.isEmpty()||offers.size()==offered.ships().size()||upgrade.isEmpty()||!upgrade.contains(dev.hoi.protocol.ProtocolTooltip.DELAYED)||refitting.size()!=1||refitting.getFirst().refitCancel().isEmpty())throw new AssertionError("Actual server refit rows are required");
        var fleet=source.cards().stream().filter(c->c.panel()!=null&&c.panel().members().stream().anyMatch(m->m.id().equals(offered.force()))).findFirst().orElseThrow(()->new AssertionError("Refit task force missing from the navy panel"));
        try{
            for(int[] size:SIZES){
                var opens=new ArrayList<Open>();var requests=new ArrayList<CommanderShipPayloads.Request>();String shot="-"+size[0]+"x"+size[1]+"-gui2";
                game.getInput().resizeWindow(size[0],size[1]);
                game.runOnClient(client->{client.options.guiScale().set(2);ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));CommanderHud.reset();CommanderUnitHud.reset();CommanderShipHud.requestObserver=requests::add;CommanderOrders.selectionObserver=q->{};CommanderHud.requestObserver=opens::add;CommanderOrders.accept(new CommanderOrderPayloads.Context(UUID.randomUUID().toString(),1,source.country(),client.level.dimension().identifier().toString(),""));CommanderHud.accept(new View(source.country(),client.level.dimension().identifier().toString(),source.branch(),source.cards(),source.wings(),true));CommanderPanels.select(fleet.id(),false);});
                game.setScreen(MapCursor::new);game.getInput().setCursorPos(size[0]-30,90);game.waitTicks(3);
                game.runOnClient(client->{if(!refits().isEmpty()||CommanderPanels.hits().stream().anyMatch(h->h.icon().equals("naval_tool_UPGRADE")))throw new AssertionError("Refit belongs to the ship rows only");click(client,hit("naval_force_select/"+offered.force()),InputConstants.MOUSE_BUTTON_LEFT);});game.waitTicks(3);
                game.runOnClient(client->CommanderShipRows.accept(new CommanderShipPayloads.Force(requests.getLast().token(),offered.force(),offered.ships(),offered.labels(),"")));game.waitTicks(3);
                game.takeScreenshot("hoi-navy-refit-list"+shot);
                var button=game.computeOnClient(client->{
                    if(!refits().stream().map(h->h.icon().substring("ship_refit/".length())).toList().equals(offers)||CommanderPanels.hits().stream().filter(h->h.icon().startsWith("ship_row/")).count()!=offered.ships().size())throw new AssertionError("Only refittable ships of the list show the button: "+refits());
                    for(var h:refits()){var row=hit("ship_row/"+h.icon().substring("ship_refit/".length()));if(!h.tip().equals(upgrade)||h.w()<18||h.h()<18||h.x()<row.x()||h.y()<row.y()||h.x()+h.w()>row.x()+row.w()||h.y()+h.h()>row.y()+row.h())throw new AssertionError("The refit button stays inside its own row: "+h);}
                    return refits().getFirst();
                });
                game.getInput().setCursorPos((button.x()+button.w()/2)*2,(button.y()+button.h()/2)*2);game.waitTicks(2);
                game.runOnClient(client->{if(!CommanderHud.renderedTooltip().equals(TooltipDelay.summary(upgrade)))throw new AssertionError("Rendered refit summary differs: "+CommanderHud.renderedTooltip());});
                game.takeScreenshot("hoi-navy-refit-list-tooltip"+shot);game.waitTicks(25);
                game.runOnClient(client->{if(!CommanderHud.renderedTooltip().equals(TooltipDelay.full(upgrade)))throw new AssertionError("Rendered refit tooltip differs: "+CommanderHud.renderedTooltip());});
                game.takeScreenshot("hoi-navy-refit-list-tooltip-delayed"+shot);
                game.runOnClient(client->{
                    int sent=requests.size();opens.clear();click(client,button,InputConstants.MOUSE_BUTTON_RIGHT);if(!opens.isEmpty()||requests.size()!=sent)throw new AssertionError("Right click on the refit button does nothing");
                    for(int n=1;n<=2;n++){click(client,button,InputConstants.MOUSE_BUTTON_LEFT);if(opens.size()!=n||!opens.getLast().equals(new Open(Mode.NAVAL_ORGANIZE,"REFIT",List.of("ship/"+offers.getFirst())))||requests.size()!=sent)throw new AssertionError("Each left click asks for the confirmation of exactly this ship: "+opens);}
                    DialogCoordinator.receive(new DialogPayloads.Show(DialogPayloads.Show.of(confirm,true).json(),true));
                    if(!(client.gui.screen() instanceof CommanderConfirmation popup)||!(popup.backdrop() instanceof MapCursor))throw new AssertionError("The confirmation opens directly over the map: "+client.gui.screen());
                });
                game.getInput().setCursorPos(size[0]-30,90);game.waitTicks(3);game.takeScreenshot("hoi-navy-refit-list-confirm"+shot);
                game.runOnClient(client->{DialogCoordinator.close(confirm.token());if(!(client.gui.screen() instanceof MapCursor)||refits().size()!=offers.size())throw new AssertionError("Closing the confirmation returns to the ship list");
                    CommanderShipRows.accept(new CommanderShipPayloads.Force(requests.getLast().token(),offered.force(),refitting,offered.labels(),""));});game.waitTicks(3);
                var cancel=game.computeOnClient(client->hit("ship_refit/"+refitting.getFirst().id()));
                game.getInput().setCursorPos((cancel.x()+cancel.w()/2)*2,(cancel.y()+cancel.h()/2)*2);game.waitTicks(26);game.takeScreenshot("hoi-navy-refit-list-refitting"+shot);
                game.runOnClient(client->{
                    String shown=CommanderHud.renderedTooltip();if(!cancel.tip().equals(refitting.getFirst().refitCancel())||!shown.equals(TooltipDelay.full(cancel.tip())))throw new AssertionError("Rendered refit cancellation tooltip differs: "+shown);
                    opens.clear();click(client,cancel,InputConstants.MOUSE_BUTTON_RIGHT);if(!opens.isEmpty())throw new AssertionError("Right click on the cancel button does nothing");
                    click(client,cancel,InputConstants.MOUSE_BUTTON_LEFT);if(!opens.equals(List.of(new Open(Mode.NAVAL_ORGANIZE,"REFIT_REMOVE",List.of("line/refit/"+refitting.getFirst().id())))))throw new AssertionError("The cancel button asks for the source cancellation popup: "+opens);
                    DialogCoordinator.receive(new DialogPayloads.Show(DialogPayloads.Show.of(remove,true).json(),true));if(!(client.gui.screen() instanceof CommanderConfirmation))throw new AssertionError("The cancellation opens directly over the map");
                });
                game.getInput().setCursorPos(size[0]-30,90);game.waitTicks(3);game.takeScreenshot("hoi-navy-refit-list-remove"+shot);
            }
        }finally{game.runOnClient(client->{DialogCoordinator.reset();CommanderShipHud.requestObserver=null;CommanderOrders.selectionObserver=null;CommanderHud.requestObserver=null;CommanderHud.reset();CommanderUnitHud.reset();});game.setScreen(()->null);}
    }
    private static void popups(ClientGameTestContext game,String directory)throws java.io.IOException{
        var industry=new IndustryPayloads.Response(Files.readString(Path.of(directory,"kor-industry-refit.json"))).view();
        try{
            for(int[] size:SIZES){
                game.getInput().resizeWindow(size[0],size[1]);game.runOnClient(c->c.options.guiScale().set(2));
                for(String name:List.of("kor-navy-refit-confirm-dialog","kor-navy-refit-remove-dialog","kor-navy-refit-abort-dialog")){
                    var view=dialog(directory,name);
                    if(!view.image().equals("navy/refit-confirm")||!view.choices().getLast().id().equals("cancel"))throw new AssertionError("Refit popup fixture must use the native confirmation: "+name);
                    game.setScreen(()->null);
                    game.runOnClient(c->{DialogCoordinator.reset();DialogCoordinator.receive(new DialogPayloads.Show(DialogPayloads.Show.of(view,true).json(),true));if(!(c.gui.screen() instanceof CommanderConfirmation))throw new AssertionError("Refit popup must route to the native confirmation: "+name);DialogCoordinator.reset();});
                    for(var choice:view.choices()){
                        var actions=new ArrayList<String>();var modal=game.computeOnClient(c->new CommanderConfirmation(view,(v,id)->actions.add(v.token()+"/"+v.revision()+"/"+id)));
                        Screen backdrop=game.computeOnClient(c->name.endsWith("confirm-dialog")?new MapCursor():new IndustryScreen(MenuTab.PRODUCTION,industry.session(),industry,x->{}));
                        game.runOnClient(c->modal.backdrop(backdrop));game.setScreen(()->modal);game.runOnClient(c->backdrop.init(modal.width,modal.height));
                        var button=game.computeOnClient(c->modal.choiceButton(choice.id()));
                        if(button==null)throw new AssertionError("Refit popup button missing: "+choice.id());
                        hover(game,button);game.waitTicks(3);game.takeScreenshot("hoi-navy-refit-popup-"+name+"-"+choice.id()+"-"+size[0]+"x"+size[1]+"-gui2");
                        game.runOnClient(c->{
                            String label=Tooltips.officerText(choice.label(),false).getString();
                            if(choice.tooltip().isBlank()!=(tooltip(button)==null))throw new AssertionError("Refit popup buttons have no tooltip of their own: "+choice.id());
                            if(!button.active||!button.getMessage().getString().equals(label)||label.contains("§")||modal.bodyText().getString().contains("§")||modal.bodyText().getString().contains("£"))throw new AssertionError("Refit popup must show the source button label and body: "+choice.id());
                            press(modal,button,InputConstants.MOUSE_BUTTON_RIGHT);if(!actions.isEmpty())throw new AssertionError("Right click must not answer the refit popup");
                            press(modal,button,InputConstants.MOUSE_BUTTON_LEFT);press(modal,button,InputConstants.MOUSE_BUTTON_LEFT);
                            if(!actions.equals(List.of(view.token()+"/"+view.revision()+"/"+choice.id())))throw new AssertionError("Refit popup sends one authenticated choice: "+actions);
                            modal.update(view);if(modal.choiceButton(choice.id()).active)throw new AssertionError("Same revision must not unlock the refit popup again");
                        });
                    }
                    if(!view.choices().stream().map(DialogView.Choice::label).toList().equals(List.of(name.endsWith("abort-dialog")?view.choices().getFirst().label():"OK","취소"))||name.endsWith("abort-dialog")&&!Tooltips.officerText(view.choices().getFirst().label(),false).getString().equals("자침"))throw new AssertionError("Refit popup labels must follow the original buttons: "+name);
                    var closed=new ArrayList<String>();var modal=game.computeOnClient(c->new CommanderConfirmation(view,(v,id)->closed.add(id)));game.setScreen(()->modal);
                    game.runOnClient(c->{modal.onClose();modal.onClose();if(!closed.equals(List.of("cancel")))throw new AssertionError("Closing the refit popup cancels once");});
                }
            }
        }finally{game.runOnClient(c->DialogCoordinator.reset());game.setScreen(()->null);}
    }
    @SuppressWarnings("unchecked")
    private static AbstractWidget deleteButton(IndustryScreen screen,String id){
        for(int i=0;i<800;i++){
            field(screen,"scroll",i*10);screen.init(screen.width,screen.height);
            var found=((Map<String,List<AbstractWidget>>)field(screen,"productionWidgets")).getOrDefault(id,List.of()).stream().filter(w->w.getMessage().getString().equals("생산 라인 삭제")).findFirst();
            if(found.isPresent())return found.get();
        }
        throw new AssertionError("Refit production line is not reachable");
    }
    @SuppressWarnings("unchecked")
    private static void industry(ClientGameTestContext game,String directory)throws java.io.IOException{
        var view=new IndustryPayloads.Response(Files.readString(Path.of(directory,"kor-industry-refit.json"))).view();
        var line=view.lines().stream().filter(l->l.refit()!=null).findFirst().orElseThrow(()->new AssertionError("Refit production line required"));
        if(line.conversion()!=null||line.refit().name().isBlank()||line.refit().name().contains("§")||line.refit().tooltip().isBlank())throw new AssertionError("Refit production line must carry the ship name and cancellation text");
        Set<String> filters;try{var f=IndustryScreen.class.getDeclaredField("hiddenFilters");f.setAccessible(true);filters=(Set<String>)f.get(null);}catch(ReflectiveOperationException e){throw new AssertionError(e);}
        var saved=new HashSet<>(filters);
        try{
            for(int[] size:SIZES){
                filters.clear();var requests=new ArrayList<IndustryPayloads.Request>();var opens=new ArrayList<Open>();
                game.getInput().resizeWindow(size[0],size[1]);game.runOnClient(c->{c.options.guiScale().set(2);CommanderHud.requestObserver=opens::add;});
                var screen=game.computeOnClient(c->new IndustryScreen(MenuTab.PRODUCTION,view.session(),view,requests::add));game.setScreen(()->screen);game.waitTicks(3);
                game.runOnClient(c->{
                    try{
                        var shown=IndustryScreen.class.getDeclaredMethod("productionShown",IndustryView.Line.class);shown.setAccessible(true);
                        field(screen,"scroll",0);screen.init(screen.width,screen.height);
                        var filter=screen.children().stream().filter(w->w instanceof AbstractWidget b&&b.getMessage().getString().equals(UiCommandLabels.text("PRODUCTION_REFITTING_FILTER","개장"))).map(w->(AbstractWidget)w).findFirst().orElseThrow(()->new AssertionError("Refitting filter missing"));
                        press(screen,filter,InputConstants.MOUSE_BUTTON_LEFT);
                        if(!filters.contains("refit")||(boolean)shown.invoke(screen,line))throw new AssertionError("Refitting filter must hide ship refit lines");
                        filters.remove("refit");if(!(boolean)shown.invoke(screen,line))throw new AssertionError("Refit line must return when the filter is shown");
                    }catch(ReflectiveOperationException e){throw new AssertionError(e);}
                });
                var remove=game.computeOnClient(c->deleteButton(screen,line.id()));game.runOnClient(c->IndustryQueueDragTest.prioritySpacing(screen));
                game.runOnClient(c->sameTooltip(remove,Tooltips.createExact(line.refit().tooltip()),"Refit line delete button"));
                hover(game,remove);game.waitTicks(3);game.takeScreenshot("hoi-industry-refit-line-"+size[0]+"x"+size[1]+"-gui2");
                game.runOnClient(c->{
                    requests.clear();opens.clear();press(screen,remove,InputConstants.MOUSE_BUTTON_RIGHT);
                    if(!opens.isEmpty()||!requests.isEmpty())throw new AssertionError("Right click on the refit delete button does nothing");
                    press(screen,remove,InputConstants.MOUSE_BUTTON_LEFT);
                    if(!opens.equals(List.of(new Open(Mode.NAVAL_ORGANIZE,"REFIT_REMOVE",List.of("line/"+line.id()))))||!requests.isEmpty())throw new AssertionError("Refit delete must open the source cancellation popup instead of removing the line: "+opens+" "+requests);
                });
                game.runOnClient(c->CommanderHud.requestObserver=null);
            }
        }finally{filters.clear();filters.addAll(saved);game.runOnClient(c->CommanderHud.requestObserver=null);game.setScreen(()->null);}
    }
}
