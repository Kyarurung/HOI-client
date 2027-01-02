package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.ui.*;
import dev.hoi.protocol.commander.CommanderHudPayloads;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.commander.CommanderOverviewPayloads;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.naval.*;
import dev.hoi.client.ui.hud.*;
import dev.hoi.client.ui.tooltip.*;
import java.util.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.hud.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.resources.Identifier;

public final class CommanderHud {
    private static View view;
    static final CommanderGroups groups=new CommanderGroups();
    static final CommanderTheaterSelection theaters=new CommanderTheaterSelection();
    static void theaterChanged(){firstRow=0;boxes=List.of();CommanderCardDrag.cancel();}
    record Band(String owner,int x,int y,int width,int height,int color) {}
    private static List<Band> bands=List.of();
    static List<Band> bands(){return bands;}
    static java.util.function.Consumer<Open> requestObserver;
    private static int firstRow,lastFirstRow,rowStep=1,shownRows=1;
    static int rowAt(double y){return Math.clamp((int)((Minecraft.getInstance().getWindow().getGuiScaledHeight()-y)/rowStep),0,shownRows-1);}
    static int rowBottom(int row,int bottom){return bottom-row*rowStep;}
    private static String selectedCard="",hovered="",renderedTooltip="";
    public static String renderedTooltip(){return renderedTooltip;}
    public record TooltipBounds(int x,int y,int width,int height) {}
    private static TooltipBounds tooltipBounds;
    public static TooltipBounds tooltipBounds(){return tooltipBounds;}
    private static void recordTooltipBounds(int width,int height,int mouseX,int mouseY,int textWidth,int textHeight){
        var original=Tooltips.position(width,height,mouseX,mouseY,textWidth,textHeight);
        tooltipBounds=new TooltipBounds(original.x()-Tooltips.PADDING,original.y()-Tooltips.PADDING,textWidth+2*Tooltips.PADDING,textHeight+2*Tooltips.PADDING);
    }
    private record WingTooltipLine(ClientTooltipComponent text,String icon) implements ClientTooltipComponent {
        @Override public int getHeight(Font font){return text.getHeight(font);}
        @Override public int getWidth(Font font){return text.getWidth(font);}
        @Override public void extractText(GuiGraphicsExtractor g,Font font,int x,int y){text.extractText(g,font,x,y);}
        @Override public void extractImage(Font font,int x,int y,int width,int height,GuiGraphicsExtractor g){UiAssets.drawContent(g,icon,x,y,14,font.lineHeight);}
    }
    public static record Box(int x,int y,int width,int height,Open request,String tip,Runnable action,int horizontalInset,float pixelShift,String sound){
        Box(int x,int y,int width,int height,Open request,String tip,Runnable action,int horizontalInset){this(x,y,width,height,request,tip,action,horizontalInset,0,"");}
        Box(int x,int y,int width,int height,Open request,String tip,Runnable action){this(x,y,width,height,request,tip,action,0);}
        Box(int x,int y,int width,int height,Open request,String tip){this(x,y,width,height,request,tip,null);}
        boolean contains(double mx,double my){return mx>=x+horizontalInset-pixelShift&&mx<x+width-horizontalInset-pixelShift&&my>=y+pixelShift&&my<y+height+pixelShift;}
    }
    static String cardTooltip(Card card){return cardTooltip(card,"");}
    private static String cardTooltip(Card card,String attach){
        String tip=UiCommandLabels.text("SELECT_GROUP_TOOLTIP","")+attach;
        if(CommanderUnitHud.selectedKeys().stream().anyMatch(id->id.startsWith("unit/")))tip+="\n"+UiCommandLabels.text("SELECT_GROUP_WITH_UNITS_SELECTED_TOOLTIP","");
        tip+="\n§H"+card.name()+"§!";
        if(card.panel()!=null&&!card.panel().divisionTypes().isEmpty()){tip+="\n";for(var entry:card.panel().divisionTypes().entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).toList()){String asset=CommanderPanels.armyUnitIcon(entry.getKey());String sprite=asset.replace("commander/commands/","").replace("/frame_0","").replace('/','_');tip+="£"+sprite+"£ "+entry.getValue()+"  ";}}
        tip+="\n\n"+UiCommandLabels.text(card.role()==Mode.ARMY_GROUP?"COMMAND_ARMY_GROUP_DESC":"COMMAND_GROUP_DESC","");
        return dev.hoi.protocol.ProtocolTooltip.delayed(tip,"\n",card.tooltip());
    }
    private static void cardOrders(GuiGraphicsExtractor g,UiUnits units,List<Box> list,Card card,int bx,int by,boolean group){
        var controls=card.panel().controls();var defense=controls.stream().filter(c->c.id().equals("DEFENDING_AREA")).findFirst().orElse(null);
        var training=controls.stream().filter(c->c.id().equals("STOP_EXERCISE")).findFirst().orElse(null);
        int ey=by-units.size(group?9:8);
        if(defense!=null){int x=bx+units.size(30.5);UiAssets.draw(g,"commander/commands/area_defense_active/frame_0",x,ey+units.size(1),units.size(8),units.size(9.5));list.add(new Box(x,ey,units.size(8),units.size(11.5),null,defense.tooltip(),()->{}));return;}
        boolean execution=controls.stream().anyMatch(c->c.id().equals("ACTIVATE")||c.id().equals("DEACTIVATE"));
        if(training==null&&!execution&&!NavalInvasionOrders.available(card.id()))return;
        for(boolean stop:List.of(true,false)){
            int ex=bx+units.size(group?(stop?5.5:20.5):(stop?3.5:18.5)),ew=units.size(stop?15:21.5),eh=units.size(13);
            String action=training!=null?"STOP_EXERCISE":stop?"DEACTIVATE":"ACTIVATE";
            var control=controls.stream().filter(c->c.id().equals(action)).findFirst().orElse(null);
            if(training!=null&&!stop){UiAssets.draw(g,"commander/commands/exercise_icon_anim_strip/frame_0",ex,ey,units.size(12.5),units.size(12.5));list.add(new Box(ex,ey,ew,eh,null,UiCommandLabels.text("UNITS_VIEW_EXERCISING",""),()->{}));continue;}
            String icon="commander/commands/execute_button_"+(stop?"stop":"play")+"_small"+(group?"_ag":"")+"/frame_0";
            var targets=control!=null&&control.request()!=null&&!control.request().selection().isEmpty()?control.request().selection():List.of(card.id());
            String reason=CommanderAvailability.reason("ARMY/"+action,targets);boolean enabled=control!=null&&control.enabled()&&reason.isEmpty();
            boolean pointable=training==null&&CommanderPanels.shift()&&(control!=null||NavalInvasionOrders.available(card.id()));
            if(pointable){enabled=true;reason="";}
            if(enabled)UiAssets.draw(g,icon,ex,ey,ew,eh);else UiAssets.drawGrayscale(g,icon,ex,ey,ew,eh);
            if(!stop&&controls.stream().anyMatch(c->c.id().equals("DEACTIVATE")))UiAssets.draw(g,"commander/commands/active_battleplan_anim/frame_0",ex,ey+units.size(.5),units.size(22),units.size(10));
            list.add(new Box(ex,ey,ew,eh,enabled?new Open(Mode.ARMY_TOOLBAR,action,targets):null,CommanderAvailability.explain(pointable?UiCommandLabels.text("UNITS_VIEW_BTN_EXECUTE_POINT_OUT",""):control==null?"":control.tooltip(),reason),enabled?null:()->{}));
        }
        if(training==null)UiAssets.draw(g,"commander/commands/plan_value_strip/frame_"+(card.panel().planEvaluation()==null?0:card.panel().planEvaluation()+1),bx+units.size(group?22:19),ey+units.size(.5),units.size(8),units.size(11.5));
    }
    public static List<Box> boxes(){return boxes;}
    private static List<int[]> cardAreas=List.of();
    private static boolean overCards(double x,double y){return cardAreas.stream().anyMatch(area->x>=area[0]&&x<area[0]+area[2]&&y>=area[1]&&y<area[1]+area[3]);}
    public static boolean covers(double x,double y){
        if(retaining())return retained.covers(x,y);
        if(AgencyHud.active())return AgencyHud.containsControl(x,y);
        if(overCards(x,y))return true;
        return CommanderPanels.hits().stream().anyMatch(hit->x>=hit.x()&&x<hit.x()+hit.w()&&y>=hit.y()&&y<hit.y()+hit.h());
    }
    private static List<Box> boxes=List.of();
    private CommanderHud() {}
    static boolean running(){return view!=null&&Boolean.TRUE.equals(view.running());}
    private static HudPicture retained;
    private static CommanderPanels.Kept kept;
    private static boolean retaining(){if(retained!=null&&(!retained.valid()||(AgencyHud.active()?AgencyHud.snapshot()!=null:view!=null)))retained=null;return retained!=null;}
    public static void retain(){
        if(Minecraft.getInstance().level==null)return;
        CommanderCardDrag.cancel();
        int left=HudVisibility.base() instanceof InputSidebarMovement.InputMovementScreen sidebar?sidebar.unitHudLeft():0;
        var picture=HudPicture.capture(g->{if(AgencyHud.active()&&!retaining())AgencyHud.draw(g,left,-1,-1);else draw(g,left,-1,-1);});
        if(view!=null)kept=CommanderPanels.keep();
        leave();retained=picture;
    }
    public static boolean cardsVisible(){var client=Minecraft.getInstance();return view!=null&&client.level!=null&&!client.gui.hud.isHidden()&&view.country().equals(ClientCampaignHud.country())&&view.dimension().equals(client.level.dimension().identifier().toString())&&HudVisibility.world();}
    public static boolean overviewShown(CommanderOverviewPayloads.Tab tab){return dev.hoi.client.screen.dialog.DialogCoordinator.contentScreen() instanceof dev.hoi.client.screen.commander.CommanderOverview overview&&overview.tab()==tab;}
    public static void toggleOverview(CommanderOverviewPayloads.Tab tab){
        if(dev.hoi.client.screen.dialog.DialogCoordinator.contentScreen() instanceof dev.hoi.client.screen.commander.CommanderOverview overview&&overview.tab()==tab){overview.onClose();return;}
        var screen=new dev.hoi.client.screen.commander.CommanderOverview(tab);dev.hoi.client.screen.dialog.DialogCoordinator.setContent(screen);screen.open();
    }
    public static void openNavalLosses(){
        if(!overviewShown(CommanderOverviewPayloads.Tab.NAVY))toggleOverview(CommanderOverviewPayloads.Tab.NAVY);
        if(dev.hoi.client.screen.dialog.DialogCoordinator.contentScreen() instanceof dev.hoi.client.screen.commander.CommanderOverview overview)overview.openLosses();
    }
    public static void selectOverview(CommanderOverviewPayloads.Tab tab,String id,boolean additive){
        if(dev.hoi.client.map.MapModeHud.request(tab.name().toLowerCase(Locale.ROOT),"",()->{var client=Minecraft.getInstance();if(view==null||client.level==null||!view.dimension().equals(client.level.dimension().identifier().toString()))return false;applyOverview(tab,id,additive);return true;}))return;
        applyOverview(tab,id,additive);
    }
    public static void select(dev.hoi.protocol.hud.HudPayloads.Selection selection){
        switch(CommanderOverviewPayloads.Tab.valueOf(selection.tab())) {
            case ARMY -> CommanderUnitHud.selectDivisions(selection.ids(),false);
            case NAVY -> CommanderPanels.selectForces(selection.ids());
            case AIR -> CommanderPanels.showWings(selection.ids());
        }
    }
    private static void applyOverview(CommanderOverviewPayloads.Tab tab,String id,boolean additive){
        switch(tab) {
            case ARMY -> CommanderUnitHud.selectDivisions(List.of(id),additive);
            case NAVY -> {var ids=new LinkedHashSet<>(additive?CommanderPanels.overviewSelection(true):Set.<String>of());if(!ids.remove(id)||ids.isEmpty())ids.add(id);CommanderPanels.selectForces(ids);}
            case AIR -> {var ids=new LinkedHashSet<>(additive?CommanderPanels.overviewSelection(false):Set.<String>of());if(!ids.remove(id)||ids.isEmpty())ids.add(id);CommanderPanels.showWings(ids);}
        }
    }
    public static Set<String> overviewSelection(CommanderOverviewPayloads.Tab tab){
        return switch(tab){case ARMY->CommanderUnitHud.selectedKeys().stream().filter(key->key.startsWith("unit/")).map(key->key.substring(5)).collect(java.util.stream.Collectors.toSet());case NAVY->CommanderPanels.overviewSelection(true);case AIR->CommanderPanels.overviewSelection(false);};
    }
    public static String overviewMissionIcon(CommanderOverviewPayloads.Tab tab,String mission){return CommanderPanels.missionIcon(tab==CommanderOverviewPayloads.Tab.NAVY,mission);}
    public static void register(){
        CommanderHudPayloads.registerPayloadTypes();CommanderOrders.register();NavalSeaHover.register();
        ClientPlayNetworking.registerGlobalReceiver(Snapshot.TYPE,(packet,context)->{try{accept(packet.view());}catch(IllegalArgumentException error){org.slf4j.LoggerFactory.getLogger(CommanderHud.class).warn("명령 카드를 읽지 못했습니다",error);}});
        ClientTickEvents.END_CLIENT_TICK.register(client->{NavalSeaHover.tick();expire();});
        CommanderOverviewPayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(CommanderOverviewPayloads.Snapshot.TYPE,(packet,context)->{if(dev.hoi.client.screen.dialog.DialogCoordinator.contentScreen() instanceof dev.hoi.client.screen.commander.CommanderOverview overview)overview.accept(packet.view());});
        dev.hoi.protocol.commander.CommanderDivisionPayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(dev.hoi.protocol.commander.CommanderDivisionPayloads.Snapshot.TYPE,(packet,context)->{if(dev.hoi.client.screen.dialog.DialogCoordinator.contentScreen() instanceof dev.hoi.client.screen.commander.CommanderOverview overview)overview.accept(packet.view());dev.hoi.client.screen.commander.CommanderDivisionHud.accept(packet.view());});
        HudElementRegistry.addFirst(Identifier.parse("hoi:map_labels"),(g,delta)->HudVisibility.draw(()->{CommanderPlanOverlay.labels(g);dev.hoi.client.map.naval.NavalInvasionOverlay.labels(g);dev.hoi.client.map.air.AirParadropOverlay.labels(g);}));
        HudVisibility.register("hoi:commander_hud",(x,y)->(retaining()||!AgencyHud.active())&&covers(x,y),(g,mx,my)->draw(g,HudVisibility.left(),mx,my));
    }
    public static void accept(View received){var next=visibleCards(received);var client=Minecraft.getInstance();if(next.country().isEmpty()){reset();return;}if(client.level==null||!next.dimension().equals(client.level.dimension().identifier().toString())||!next.country().equals(ClientCampaignHud.country())){expire();return;}boolean returns=view==null&&kept!=null&&kept.view().country().equals(next.country())&&kept.view().branch()==next.branch();if(!returns&&(view==null||!view.country().equals(next.country())||!view.dimension().equals(next.dimension())||view.branch()!=next.branch())){NavalSeaHover.reset();CommanderTheaters.reset();CommanderShipRows.reset();firstRow=0;}CommanderCardDrag.accept(next);groups.accept(next);theaters.selected(next);view=next;CommanderPanels.accept(next);if(returns)CommanderPanels.restore(kept);kept=null;if(next.cards().stream().noneMatch(card->CommanderPanels.selected(card.id())))selectedCard="";boxes=List.of();}
    private static void expire(){var client=Minecraft.getInstance();if(view!=null&&(client.level==null||!view.dimension().equals(client.level.dimension().identifier().toString())||!view.country().equals(ClientCampaignHud.country())))reset();}
    static View visibleCards(View view){var cards=view.cards().stream().filter(card->card.role()!=Mode.ASSIGN_ARMY||card.count()>0).toList();return new View(view.country(),view.dimension(),view.branch(),cards,view.wings(),view.running(),view.theaters(),view.armyTheaters(),view.orderToken(),view.orderRevision(),view.insignia());}
    static View view(){return view;}
    public static boolean arrived(){var client=Minecraft.getInstance();return view!=null&&client.level!=null&&view.dimension().equals(client.level.dimension().identifier().toString());}
    public static void reset(){CommanderInsigniaWindow.reset();CommanderForceWindow.reset();CommanderShipRows.reset();CommanderShipHud.reset();CommanderAirWingHud.reset();dev.hoi.client.screen.commander.CommanderDivisionHud.reset();CommanderCombatLogHud.reset();CommanderBattleHud.reset();theaters.clear();CommanderTheaters.reset();groups.clear();kept=null;firstRow=lastFirstRow=0;rowStep=shownRows=1;leave();}
    private static void leave(){NavalSeaHover.reset();CommanderCardDrag.reset();bands=List.of();tooltipBounds=null;renderedTooltip="";hovered="";CommanderOrders.reset();CommanderPanels.reset();selectedCard="";view=null;retained=null;boxes=List.of();cardAreas=List.of();}
    public static void open(Open request){if(request.mode()==Mode.AIR_ATTACH){CommanderOrders.route(request);return;}if(requestObserver!=null){requestObserver.accept(request);return;}if(CommanderOrders.route(request))return;if(ClientPlayNetworking.canSend(Open.TYPE))ClientPlayNetworking.send(request);}
    public static boolean pressAt(double x,double y,int button,boolean twice){if(retaining())return retained.covers(x,y);if(AgencyHud.active())return AgencyHud.clickAt(x,y,button);if(button==InputConstants.MOUSE_BUTTON_LEFT&&view!=null&&!Minecraft.getInstance().gui.hud.isHidden()&&view.country().equals(ClientCampaignHud.country())&&(CommanderPanels.pressScroll(x,y)||CommanderCardDrag.begin(view,boxes,x,y)))return true;return clickAt(x,y,button,twice);}
    public static boolean dragAt(double x,double y){return CommanderPanels.dragScroll(y)||CommanderCardDrag.move(x,y);}
    public static boolean releaseAt(double x,double y,int button){return button==InputConstants.MOUSE_BUTTON_LEFT&&(CommanderPanels.releaseScroll()||CommanderCardDrag.release(x,y));}
    public static void cancelDrag(){CommanderCardDrag.cancel();}
    static void reconcileCardOrder(){if(view!=null)CommanderCardDrag.reconcile(view);}
    public static boolean closeSelection(){if(AgencyHud.active())return AgencyHud.deselect();boolean closed=CommanderInsigniaWindow.closeWindow()||CommanderForceWindow.closeWindow()||CommanderBattleHud.closeWindow()||CommanderCombatLogHud.closeWindow()||CommanderShipHud.closeWindow()||CommanderAirWingHud.closeWindow()||dev.hoi.client.screen.commander.CommanderDivisionHud.closeWindow()||CommanderTheaters.closeSettings()||CommanderPanels.closeNavalMenu()||CommanderPanels.closeSelection();if(closed)dev.hoi.client.audio.AudioUiSounds.play("ui.close");return closed;}
    public static boolean scrollAt(double x,double y,double amount){
        if(retaining())return retained.covers(x,y);
        if(AgencyHud.active())return AgencyHud.scrollAt(x,y,amount);
        CommanderCardDrag.cancel();
        if(CommanderPanels.scrollAt(x,y,amount))return true;
        if(view==null||!view.country().equals(ClientCampaignHud.country())||Minecraft.getInstance().gui.hud.isHidden()||!overCards(x,y)&&boxes.stream().noneMatch(box->box.contains(x,y)))return false;
        int next=Math.clamp(firstRow+(int)Math.signum(amount),0,lastFirstRow);if(next!=firstRow){firstRow=next;boxes=List.of();}
        return true;
    }
    public static boolean clickAt(double x,double y,int button,boolean twice){if(retaining())return retained.covers(x,y);if(AgencyHud.active())return AgencyHud.clickAt(x,y,button);if(view==null||!view.country().equals(ClientCampaignHud.country())||Minecraft.getInstance().gui.hud.isHidden())return false;if(CommanderPanels.click(x,y,button,twice))return true;if(button==InputConstants.MOUSE_BUTTON_RIGHT){for(var box:boxes)if(box.contains(x,y)&&box.request()!=null&&box.request().mode()==Mode.AIR_ATTACH&&box.request().selection().contains("action/detach")){dev.hoi.client.audio.AudioUiSounds.play("ui.checkbox");open(box.request());return true;}if(boxes.stream().anyMatch(box->box.action()!=null&&box.contains(x,y)))return true;if(formationAt(x,y))return true;var wings=CommanderPanels.attachmentWings();if(!wings.isEmpty())for(var box:boxes)if(box.contains(x,y)&&box.request()!=null&&box.request().mode()==Mode.ASSIGN_ARMY&&view.cards().stream().anyMatch(c->c.id().equals(box.request().target())&&c.role()==Mode.ASSIGN_ARMY)){var values=new ArrayList<String>();values.add("army/"+box.request().target());values.addAll(wings);dev.hoi.client.audio.AudioUiSounds.play("ui.click");open(new Open(Mode.AIR_ATTACH,"",values));return true;}}return button==InputConstants.MOUSE_BUTTON_LEFT?clickAt(x,y):boxes.stream().anyMatch(box->box.contains(x,y));}
    public static boolean clickAt(double x,double y){if(retaining())return retained.covers(x,y);if(AgencyHud.active())return AgencyHud.clickAt(x,y,InputConstants.MOUSE_BUTTON_LEFT);if(view==null||!view.country().equals(ClientCampaignHud.country())||Minecraft.getInstance().gui.hud.isHidden())return false;if(CommanderPanels.click(x,y))return true;for(var box:boxes)if(box.contains(x,y)){dev.hoi.client.audio.AudioUiSounds.play(!box.sound().isEmpty()?box.sound():box.request()!=null&&box.request().mode()==Mode.AIR_ATTACH||box.tip().equals(UiCommandLabels.text("ATTACH_AIR_WING_DESC",""))||box.tip().equals(UiCommandLabels.text("ATTACH_AIR_WING_SELECT_SOME",""))?"ui.checkbox":box.request()!=null&&(box.request().mode()==Mode.ASSIGN_ARMY||box.request().mode()==Mode.ASSIGN_GROUP_MARSHAL||box.request().mode()==Mode.NAVY_FLEET)?dev.hoi.client.audio.AudioUiSounds.selection(box.request().mode()):box.request()!=null&&box.request().mode()==Mode.ARMY_TOOLBAR?"ui.battleplan":"ui.click");if(box.action()!=null){box.action().run();}else {selectedCard=box.request().target();if(view.cards().stream().anyMatch(c->c.id().equals(selectedCard))&&(box.request().mode()==Mode.ASSIGN_ARMY||box.request().mode()==Mode.ASSIGN_GROUP_MARSHAL||box.request().mode()==Mode.NAVY_FLEET))CommanderPanels.select(selectedCard);else open(box.request());}return true;}return false;}
    static String countLabel(Card card){if(card.role()==Mode.NAVY_HQ)return Integer.toString(card.count());return card.role()==Mode.ARMY_GROUP||hasCommander(card)?card.count()+"/"+card.capacity():Integer.toString(card.count());}
    private static boolean hasCommander(Card card){return card.panel()!=null?!card.panel().commander().isEmpty():!card.portrait().equals("politics/empty/leader");}
    static String divisionCountLabel(Card card){if(card.role()!=Mode.ARMY_GROUP)return Integer.toString(card.count());var panel=card.panel();if(panel==null)return "0";if(!panel.divisionTypes().isEmpty())return Integer.toString(panel.divisionTypes().values().stream().mapToInt(Integer::intValue).sum());return panel.divisionIds()==null?"0":Integer.toString(panel.divisionIds().size()-(view==null?0:CommanderPanels.headquarterIds(card,view.cards()).size()));}
    private static boolean armyCount(Card card){return card.role()==Mode.ASSIGN_ARMY||card.role()==Mode.ARMY_GROUP;}
    static int countColor(Card card){return (card.role()==Mode.ARMY_GROUP||hasCommander(card))&&card.count()>card.capacity()?0xFFE15B5B:armyCount(card)||card.role()==Mode.NAVY_FLEET||card.role()==Mode.NAVY_HQ||!hasCommander(card)?UiMenuStyle.TEXT:0xFF83C64F;}
    private static boolean formationAt(double x,double y){
        if(view.branch()==Mode.NAVY_HQ)for(var box:boxes)if(box.contains(x,y)&&box.request()!=null&&box.request().mode()==Mode.NAVY_FLEET){view.cards().stream().filter(card->card.id().equals(box.request().target())).findFirst().ifPresent(CommanderNavalOrganization::move);return true;}
        if(view.branch()!=Mode.ARMY||!CommanderPanels.attachmentWings().isEmpty())return false;
        for(var box:boxes)if(box.contains(x,y)&&box.request()!=null){
            var request=box.request();var card=view.cards().stream().filter(c->c.id().equals(request.target())).findFirst().orElse(null);
            if(card!=null&&card.role()==Mode.ASSIGN_ARMY){CommanderOrders.formation("MOVE_DIVISIONS",card.id(),CommanderPanels.commandSelection());return true;}
            if(card!=null&&card.role()==Mode.ARMY_GROUP){CommanderOrders.formation("MOVE_ARMIES",card.id(),CommanderPanels.formationArmies());return true;}
            if(request.mode()==Mode.ARMY_GROUPS){CommanderOrders.formation("CREATE_GROUP","",CommanderPanels.formationArmies());return true;}
            if(request.mode()==Mode.CREATE_ARMY){CommanderOrders.formation("CREATE_ARMY","",CommanderPanels.commandSelection());return true;}
        }
        return false;
    }
    static boolean updateHover(String key){boolean entered=!key.isEmpty()&&!key.equals(hovered);hovered=key;return entered;}
    private static int[] offsets(UiUnits units,List<Card> cards){int[] offsets=new int[cards.size()+1];for(int i=0;i<cards.size();i++){boolean group=cards.get(i).role()==Mode.ARMY_GROUP,nextGroup=i+1<cards.size()&&cards.get(i+1).role()==Mode.ARMY_GROUP;offsets[i+1]=offsets[i]+units.size(group?45:42)-units.size(group?2:.5)-units.size(nextGroup?2:.5);}return offsets;}
    private static void draw(GuiGraphicsExtractor g,int left,int mx,int my){
        if(retaining()){if(!Minecraft.getInstance().gui.hud.isHidden())retained.draw(g);return;}
        if(AgencyHud.active()){boxes=List.of();CommanderCardDrag.cancel();return;}
        tooltipBounds=null;renderedTooltip="";cardAreas=List.of();int sidebar=left;left=0;
        boxes=List.of();bands=List.of();var client=Minecraft.getInstance();if(view==null||client.level==null||client.gui.hud.isHidden()||!view.country().equals(ClientCampaignHud.country())||!view.dimension().equals(client.level.dimension().identifier().toString())||left>=g.guiWidth()-65){updateHover("");return;}
        var units=CommanderLayout.units(g.guiWidth(),g.guiHeight());
        boolean navalBranch=view.branch()==Mode.NAVY_HQ;
        int cardWidth=units.size(42),cardHeight=units.size(58.5),footHeight=units.size(14),pitch=units.size(45);
        var base=groups.ordered(view,theaters.cards(view));var rows=CommanderLayout.rows(units,base.size(),!navalBranch);
        rowStep=units.size(view.branch()==Mode.AIR?93:77);shownRows=Math.min(rows.size(),1+Math.max(0,(g.guiHeight()-HudMenuBar.height(g.guiWidth())-units.size(330))/rowStep));
        lastFirstRow=rows.size()-shownRows;firstRow=Math.clamp(firstRow,0,lastFirstRow);CommanderLayout.raise((shownRows-1)*rowStep);
        var visible=CommanderCardDrag.preview(base);
        var selected=CommanderUnitHud.selectedKeys().stream().sorted().toList();
        int shown=visible.size();
        int[] offsets=offsets(units,visible),baseOffsets=offsets(units,base);
        int bottom=CommanderLayout.cardsBottom(units),navalOffset=navalBranch?units.size(3.5):0;
        int[] lefts=rows.lefts(offsets,pitch,units.size(6),g.guiWidth()),baseLefts=rows.lefts(baseOffsets,pitch,units.size(6),g.guiWidth());
        int stripX=lefts[0],inset=pitch-units.size(2)-units.size(shown>0&&visible.getFirst().role()==Mode.ARMY_GROUP?2:.5);
        java.util.function.IntUnaryOperator cardX=i->{int row=rows.row(i+1);return lefts[row]+(row==0?inset:0)+offsets[i]-offsets[rows.first(row)];},baseX=i->{int row=rows.row(i+1);return baseLefts[row]+(row==0?inset:0)+baseOffsets[i]-baseOffsets[rows.first(row)];};
        java.util.function.IntPredicate drawn=i->rows.row(i+1)>=firstRow&&rows.row(i+1)<firstRow+shownRows;java.util.function.IntUnaryOperator bottomOf=slot->rowBottom(rows.row(slot)-firstRow,bottom);
        var areas=new ArrayList<int[]>();
        for(int row=firstRow;row<firstRow+shownRows;row++){int top=rowBottom(row-firstRow,bottom)-units.size(89),width=offsets[rows.end(row)]-offsets[rows.first(row)]+(row==0?inset:0)+(!navalBranch&&row==rows.size()-1?cardWidth:0);areas.add(new int[]{lefts[row],top,Math.max(width,cardWidth),rowBottom(row-firstRow,bottom)-top});}
        cardAreas=List.copyOf(areas);
        var list=new ArrayList<Box>();var drawnBands=new ArrayList<Band>();
        if(navalBranch){g.enableScissor(0,0,g.guiWidth(),bottom);g.pose().pushMatrix();g.pose().translate(0,(float)(3.5*units.scale()-navalOffset));}
        for(int first=0;first<shown;){String owner=groups.owner(base.get(first),view);int end=first+1;if(owner.isEmpty()||!drawn.test(first)){first=end;continue;}while(end<shown&&rows.row(end+1)==rows.row(first+1)&&groups.owner(base.get(end),view).equals(owner))end++;
            int sx=baseX.applyAsInt(first),sy=bottomOf.applyAsInt(first+1)-units.size(76),sw=baseOffsets[end]-baseOffsets[first],sh=units.size(76),color=groups.color(owner,view);
            drawnBands.add(new Band(owner,sx,sy,sw,sh,color));first=end;
        }
        bands=List.copyOf(drawnBands);
        if(view.branch()==Mode.ARMY)for(int i=0;i<shown;i++){
            var card=base.get(i);String owner=groups.owner(card,view);if(owner.isEmpty()||!drawn.test(i))continue;
            boolean group=card.role()==Mode.ARMY_GROUP,last=i+1==shown||!groups.owner(base.get(i+1),view).equals(owner);
            int bx=baseX.applyAsInt(i),by=bottomOf.applyAsInt(i+1)-units.size(79),width=group?units.size(43.75):last?units.size(42):baseOffsets[i+1]-baseOffsets[i];
            String asset="commander/commands/lg_army_"+(group?"group":last?"end":"mid")+"_bg/";
            if(group)g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+asset+"atlas.png"),bx,by,0,0,width,units.size(75.5),175,151,350,151,0xffb29854);
            else UiAssets.drawTinted(g,asset+"frame_0",bx,by,width,units.size(last?75:74.5),0xffb29854);
        }
        int lastRow=rows.size()-1,addX=lefts[lastRow]+(lastRow==0?inset:0)+offsets[shown]-offsets[rows.first(lastRow)];var creationBoxes=new ArrayList<Box>();
        if(!navalBranch) {
            if(firstRow==0){
            int groupWidth=units.size(45),groupHeight=units.size(63),groupY=bottom-groupHeight;
            UiAssets.draw(g,CommanderPanels.formationArmies().isEmpty()?"commander/hud/group_background/frame_0":"commander/commands/lg_select_group_marshal_btn/frame_0",stripX+units.size(4.5),groupY+units.size(3),units.size(35),units.size(48));
            UiAssets.draw(g,"commander/hud/group_frame/frame_0",stripX,groupY,groupWidth,groupHeight);
            creationBoxes.add(new Box(stripX,groupY,groupWidth,groupHeight,new Open(Mode.ARMY_GROUPS,""),creationTooltip(true)));
            }
            if(firstRow+shownRows==rows.size()){
            int armyY=bottomOf.applyAsInt(shown+1)-units.size(62.5);
            g.pose().pushMatrix();g.pose().translate(units.length(4.5)-units.size(4.5),0);
            UiAssets.draw(g,selected.stream().noneMatch(id->id.startsWith("unit/"))?"commander/hud/army_background/frame_0":"commander/commands/lg_select_group_btn/frame_0",addX+units.size(4.5),armyY+units.size(5),units.size(30.5),units.size(41.5));
            g.pose().popMatrix();
            UiAssets.draw(g,"commander/hud/army_frame/frame_0",addX,armyY,cardWidth,units.size(62.5));
            creationBoxes.add(new Box(addX,armyY,cardWidth,units.size(62.5),new Open(Mode.CREATE_ARMY,"",selected),creationTooltip(false)));
            }
        } else if(firstRow==0) {
            int y=bottom-cardHeight+navalOffset;addX=stripX;
            g.pose().pushMatrix();g.pose().translate(addX,y);g.pose().scale(units.scale()*.5f);UiAssets.draw(g,"commander/hud/army_background/frame_0",9,7,61,83);UiAssets.draw(g,"commander/hud/army_border/frame_0",0,0,79,111);g.pose().popMatrix();
            creationBoxes.add(new Box(addX,y,cardWidth,cardHeight,null,CommanderNavalOrganization.createFleetTooltip(),CommanderNavalOrganization::createFleet));
        }
        for(int i:CommanderCardDrag.drawOrder(visible)) {
            if(!drawn.test(i))continue;var card=visible.get(i);boolean group=card.role()==Mode.ARMY_GROUP;
            boolean naval=view.branch()==Mode.NAVY_HQ;
            int cw=units.size(group?45:42),ch=units.size(group?67:naval?58.5:62.5),bx=CommanderCardDrag.x(card,cardX.applyAsInt(i)),by=CommanderCardDrag.y(card,bottomOf.applyAsInt(i+1),bottom)-ch+navalOffset;
            String art="commander/hud/"+(group?"group":"army");
            boolean hover=mx>=bx&&mx<bx+cw&&my>=by&&my<by+ch;
            int innerX=bx+units.size(naval?4:group?5:4.5),innerY=by+units.size(naval?3:group?6:5),innerWidth=units.size(group?35:30.5),innerHeight=units.size(!naval&&group?42.5:41.5);
            g.pose().pushMatrix();
            if(!naval&&!group)g.pose().translate(units.length(4.5)-units.size(4.5),0);
            UiAssets.draw(g,art+(hover?"_hover/frame_0":"_background/frame_0"),innerX,innerY,innerWidth,innerHeight);
            String portrait=naval&&card.role()==Mode.NAVY_HQ?"commander/commands/reserve_portrait/frame_0":card.portrait().equals("politics/empty/leader")?art+"_unknown/frame_0":card.portrait();
            if(naval&&card.role()==Mode.NAVY_HQ){g.pose().pushMatrix();g.pose().translate(bx+units.length(4.5),by+units.length(3.5));g.pose().scale(units.scale()*.5f);UiAssets.draw(g,portrait,0,0,68,91);g.pose().popMatrix();}else if(naval)UiAssets.drawContent(g,portrait,innerX,innerY,innerWidth,innerHeight);else if(card.portrait().equals("politics/empty/leader"))UiAssets.cover(g,portrait,innerX,innerY,innerWidth,innerHeight);else UiAssets.drawCropped(g,portrait,innerX,innerY,innerWidth,innerHeight,units.scale()*(group?.225f:.195f));
            g.pose().popMatrix();
            UiAssets.draw(g,naval?(card.role()==Mode.NAVY_HQ?"commander/commands/reserve_frame/frame_":"commander/hud/navy_frame/frame_")+(CommanderPanels.selected(card.id())?1:0):CommanderPanels.selected(card.id())?"commander/commands/leader_"+(group?"army_group":"group")+"_frame_selected/frame_1":art+"_frame/frame_0",bx,by,cw,ch);
            if(!naval&&!group&&card.panel()!=null){Integer color=card.panel().armyColor();if(color!=null)UiAssets.drawTinted(g,"commander/commands/group_marker2/frame_0",bx+units.size(1.5),by+units.size(18),units.size(36.5),units.size(11.5),0xff000000|color);}
            if(!naval)UiAssets.draw(g,"commander/commands/execute_stop_small_bg/frame_0",bx+units.size(group?4.5:2.5),by-units.size(group?10:9),units.size(38),units.size(13));
            if(!naval&&card.panel()!=null)cardOrders(g,units,list,card,bx,by,group);
            var attached=view.wings().stream().filter(wingMember->wingMember.data()!=null&&wingMember.data().attachedArmy().equals(card.id())).toList();
            if(view.branch()==Mode.AIR&&!group)airAttachments(g,units,list,card,attached,bx,by);
            UiText.cell(g,(naval?UiNativeFont.HOI_16MBS:UiNativeFont.VCR02_14).font(),countLabel(card),bx+units.size(naval?3.5:group?7:4),naval?by+units.size(44.5):by+ch-units.size(16),naval?units.size(33):cw-units.size(group?14:8),Math.max(UiNativeFont.VCR02_14.font().lineHeight,units.size(naval?10.5:10)),countColor(card),false);
            if(card.panel()!=null)for(var control:card.panel().controls())if(Set.of("LEADER_TRAITS","LEADER_ADVISOR").contains(control.id())&&(!control.id().equals("LEADER_TRAITS")||hasCommander(card))){boolean traits=control.id().equals("LEADER_TRAITS");int width=units.size(traits?(control.icon().contains("available_trait")?11:12):14),height=units.size(traits?12.5:14),cx=naval?bx+units.size(traits?5:22.5):traits?innerX:innerX+innerWidth-width,cy=naval?by+units.size(31.5):innerY+innerHeight-height;if(naval)UiAssets.drawLeaderControl(g,control.icon(),cx,cy,width,height,control.enabled());else {int[] bounds=UiAssets.drawLeaderControlAnchored(g,control.icon(),traits?innerX:innerX+innerWidth,innerY+innerHeight,width,height,!traits,control.enabled());cx=bounds[0];cy=bounds[1];width=bounds[2];height=bounds[3];}list.add(new Box(cx,cy,width,height,null,control.tooltip(),()->{if(control.enabled())open(control.request());}));}
            if(!naval){
                g.pose().pushMatrix();g.pose().translate(bx+units.size(group?6.5:3.5),by+ch-units.size(6.5));g.pose().scale(units.scale()*.5f);
                if(card.panel()!=null)CommanderPanels.progress(g,"plan_unit_power",3,1,59,6,card.panel().forces());
                UiAssets.draw(g,"commander/commands/plan_frame/frame_0",0,0,65,9);g.pose().popMatrix();
            }
            if(!group&&card.role()!=Mode.NAVY_HQ){
                int controlX=bx+units.size(31.5),closeY=by+units.size(3.5),controlWidth=units.size(naval?9:8),controlHeight=units.size(naval?9:8);
                float pixelShift=1f/(float)client.getWindow().getGuiScale();g.pose().pushMatrix();g.pose().translate(-pixelShift,pixelShift);UiAssets.draw(g,"commander/commands/lg_disband_group_btn/frame_0",controlX,closeY,units.size(8),units.size(8));g.pose().popMatrix();
                String closeTip=naval?"":UiCommandLabels.text("UNITS_VIEW_BTN_DISBAND_GROUP","")+"\n"+UiCommandLabels.text("UNITS_VIEW_BTN_DISBAND_GROUP_TOOLTIP","");
                list.add(new Box(controlX,closeY,controlWidth,controlHeight,null,closeTip,()->{if(naval)CommanderNavalOrganization.disband(card);else CommanderOrders.disband(card);},0,pixelShift,"ui.disband"));
            }
            if(group){
                boolean expanded=groups.expanded(card.id());int controlX=bx+units.size(36),foldY=by+units.size(4),controlWidth=units.size(7),controlHeight=units.size(10);
                UiAssets.draw(g,"commander/commands/lg_expand_group_btn/frame_"+(expanded?1:0),controlX,foldY,controlWidth,controlHeight);
                String tip=UiCommandLabels.text(expanded?"CLICK_TO_HIDE_ARMIES":"CLICK_TO_SHOW_ARMIES","");
                list.add(new Box(controlX,foldY,controlWidth,controlHeight,null,tip,()->{groups.toggle(card);boxes=List.of();}));
            }
            var mode=group?Mode.ASSIGN_GROUP_MARSHAL:naval?Mode.NAVY_FLEET:Mode.ASSIGN_ARMY;
            String attach=mode==Mode.ASSIGN_ARMY&&!CommanderPanels.attachmentWings().isEmpty()?UiCommandLabels.text("ATTACH_AIRWING_TO_GROUP_TOOLTIP","우클릭하여 비행단을 군에 배치"):"";
            var request=new Open(mode,card.id());String tip=!naval?cardTooltip(card,attach.isEmpty()?"":"\n"+attach):card.panel()!=null&&card.panel().fleet()!=null&&card.panel().fleet().reserve()?card.panel().fleet().reserveTooltip():card.name()+"\n"+card.leader();
            boolean strength=!naval&&card.panel()!=null&&mx>=bx+units.size(group?8:5)&&mx<bx+units.size(group?8:5)+units.size(29.5)&&my>=by+ch-units.size(6.5)&&my<by+ch-units.size(2);
            list.add(new Box(bx,by,cw,ch-footHeight,request,tip,null,units.size(group?2:.5)));
            list.add(new Box(bx,by+ch-footHeight,cw,footHeight,request,strength?card.panel().tooltips().getOrDefault("forces",""):tip,null,units.size(group?2:.5)));
        }
        list.addAll(creationBoxes);
        if(navalBranch){g.pose().popMatrix();g.disableScissor();list.replaceAll(box->new Box(box.x(),box.y(),box.width(),Math.min(box.height(),bottom-box.y()),box.request(),box.tip(),box.action(),box.horizontalInset(),box.pixelShift(),box.sound()));}
        boxes=List.copyOf(list);
        CommanderPanels.draw(g,sidebar,mx,my,list.stream().mapToInt(Box::y).min().orElse(bottom-cardHeight+navalOffset));
        String tooltip=CommanderPanels.tooltipAt(mx,my);
        if(tooltip.isEmpty()){for(var box:boxes)if(box.contains(mx,my)){tooltip=box.tip();break;}}
        var pointed=boxes.stream().filter(b->b.contains(mx,my)).toList();boolean open=mx>=sidebar&&my>=HudMenuBar.height(g.guiWidth())&&pointed.isEmpty()&&CommanderPanels.hits().stream().noneMatch(h->h.contains(mx,my));
        CommanderPlanOverlay.pointer(mx,my,g.guiWidth(),g.guiHeight(),open,pointed.stream().filter(b->b.request()!=null).map(b->b.request().target()).filter(id->view.cards().stream().anyMatch(c->c.id().equals(id))).findFirst().orElse(""));
        NavalSeaHover.update(view,mx,my,g.guiWidth(),g.guiHeight(),open&&!CommanderPlanDraft.active()&&HudVisibility.uncovered(mx,my)&&dev.hoi.client.map.air.AirRadarHover.hovered()==0);
        if(tooltip.isEmpty())tooltip=NavalInvasionOverlay.tooltip(mx,my);
        if(tooltip.isEmpty())tooltip=dev.hoi.client.map.air.AirParadropOverlay.tooltip(mx,my);
        if(tooltip.isEmpty())tooltip=NavalSeaHover.text();
        if(!tooltip.isEmpty())drawTooltip(g,mx,my,dev.hoi.client.ui.tooltip.TooltipDelay.visible(tooltip));
        String hover=CommanderPanels.hoverKey(mx,my);if(hover.isEmpty())for(var box:boxes)if(box.contains(mx,my)){hover="hud/"+box.x()+"/"+box.y()+"/"+box.width()+"/"+box.height();break;}if(updateHover(hover))dev.hoi.client.audio.AudioUiSounds.play("ui.menu_over");
    }
    static void drawTooltip(GuiGraphicsExtractor g,int mx,int my,String tooltip){
        if(tooltip.isEmpty()||dev.hoi.client.ui.tooltip.TooltipLayer.defer(g,()->drawTooltip(g,mx,my,tooltip)))return;
        var font=UiNativeFont.VCR02_14.font();
        var attachment=boxes.stream().filter(box->box.contains(mx,my)&&box.request()!=null&&box.request().mode()==Mode.AIR_ATTACH&&box.request().selection().contains("action/detach")).findFirst().orElse(null);var tooltipWings=attachment==null?List.<Member>of():view.wings().stream().filter(wing->attachment.request().selection().contains(wing.id())).toList();
        var components=new ArrayList<ClientTooltipComponent>();int plane=0;
        for(var line:Tooltips.tooltipLines(tooltip,g.guiWidth())){var text=ClientTooltipComponent.create(line);var plain=new StringBuilder();line.accept((index,style,codepoint)->{plain.appendCodePoint(codepoint);return true;});components.add(plane<tooltipWings.size()&&plain.toString().startsWith("    ")?new WingTooltipLine(text,tooltipWings.get(plane++).icon()):text);}
        recordTooltipBounds(g.guiWidth(),g.guiHeight(),mx,my,components.stream().mapToInt(c->c.getWidth(font)).max().orElse(0),components.stream().mapToInt(c->c.getHeight(font)).sum()-(components.size()==1?2:0));
        g.nextStratum();g.tooltip(font,components,mx,my,DefaultTooltipPositioner.INSTANCE,null,false);renderedTooltip=tooltip;
    }
    private static void airAttachments(GuiGraphicsExtractor g,UiUnits u,List<Box> boxes,Card card,List<Member> attached,int x,int y){
        int top=y-u.size(8)-u.size(18),origin=x+u.size(2.5),width=u.size(38);var selected=CommanderPanels.attachmentWings();int[] frames={0,2,3};int plus=selected.isEmpty()?-1:2;
        for(int index=0;index<3;index++){int frame=frames[index];if(index!=plus&&attached.stream().noneMatch(wing->attachmentFrame(CommanderPanels.airRole(wing))==frame))continue;int left=origin+width*index/3;airAttachmentImage(g,u,left,top,origin+width*(index+1)/3-left,frame);}
        for(int index=0;index<3;index++){int frame=frames[index];
            var members=attached.stream().filter(wing->attachmentFrame(CommanderPanels.airRole(wing))==frame).toList();
            if(members.isEmpty()&&index!=plus)continue;
            int left=origin+width*index/3,right=origin+width*(index+1)/3,cellWidth=right-left;
            if(members.isEmpty()){
                String tip=UiCommandLabels.text(selected.isEmpty()?"ATTACH_AIR_WING_SELECT_SOME":CommanderPanels.attachmentAllowed()?"ATTACH_AIR_WING_DESC":"CANNOT_ATTACH_AIR_WING_DESC","");
                boxes.add(new Box(left,top,cellWidth,u.size(18),null,tip,()->{if(!selected.isEmpty()){var values=new ArrayList<String>();values.add("army/"+card.id());values.addAll(selected);open(new Open(Mode.AIR_ATTACH,"",values));}}));
                continue;
            }
            String tip=UiCommandLabels.text("AIRWING_ATTACHED","")+"\n\n"+members.stream().map(wing->{String amount="0";if(wing.data()!=null&&wing.data().air()!=null&&wing.data().air().wing()!=null){int count=wing.data().quantity(),target=wing.data().air().wing().target();amount=UiCommandLabels.text("AIRWING_G_STR","").replace("$COUNT|G0$","§G"+count+"§!").replace("$LIMIT|0$",Integer.toString(target)).replace("$VALUE|%0G$","§G"+Math.round(count*100.0/target)+"%§!");}return wing.name()+"\n    "+amount;}).collect(java.util.stream.Collectors.joining("\n\n"))+dev.hoi.protocol.ProtocolTooltip.DELAYED+"\n\n"+UiCommandLabels.text("ATTACH_AIR_WING_SELECT_DESC","");
            var font=UiNativeFont.MAIN_14.font();String count=Integer.toString(members.stream().mapToInt(wing->wing.data().quantity()).sum());UiText.marqueeCell(g,font,net.minecraft.network.chat.Component.literal(count),left,top+u.size(11.5),cellWidth,u.size(6),UiMenuStyle.TEXT,true,0);var values=new ArrayList<String>();values.add("action/detach");members.stream().map(Member::id).forEach(values::add);boxes.add(new Box(left,top,cellWidth,u.size(18),new Open(Mode.AIR_ATTACH,"",values),tip,()->CommanderPanels.showWings(members.stream().map(Member::id).toList())));
        }
    }
    static int attachmentFrame(String role){return switch(Objects.toString(role,"")){case "FIGHTER","HEAVY_FIGHTER"->0;case "CAS","TACTICAL_BOMBER","NAVAL_BOMBER"->2;default->-1;};}
    private static void airAttachmentImage(GuiGraphicsExtractor g,UiUnits u,int x,int y,int width,int frame){
        UiAssets.nineSlice(g,"commander/commands/attached_air_bg/frame_0",x,y,width,u.size(18),3,u.scale()*.4);
        g.pose().pushMatrix();g.pose().translate(x+(width-u.length(11.44))/2,y+u.length(1));g.pose().scale(u.scale()*.4f/5,u.scale()*.4f);g.blit(Identifier.parse("hoi:textures/gui/commander/commands/attached_air_types/atlas.png"),0,0,143,25,frame/5f,(frame+1)/5f,0,1);g.pose().popMatrix();
    }
    private static String creationTooltip(boolean group){String prefix=group?"CREATE_ARMY_GROUP":"CREATE_GROUP";boolean empty=group?CommanderPanels.formationArmies().isEmpty():CommanderPanels.commandSelection().isEmpty();return UiCommandLabels.text(prefix+(empty?"_WITH_NO_UNIT_SELECTED_TOOLTIP":"_WITH_UNITS_SELECTED_TOOLTIP"),"")+"\n\n§Y"+UiCommandLabels.text(group?"OPERATION_NEW_ARMY_GROUP":"OPERATION_NEW_GROUP","")+"§!\n"+UiCommandLabels.text(group?"COMMAND_ARMY_GROUP_DESC":"COMMAND_GROUP_DESC","");}
}
