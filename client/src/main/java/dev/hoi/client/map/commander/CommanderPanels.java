package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ui.*;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.client.ui.hud.*;
import dev.hoi.client.ui.tooltip.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class CommanderPanels {
    private static final LinkedHashSet<String> selected=new LinkedHashSet<>();
    private static final LinkedHashSet<String> selectedForces=new LinkedHashSet<>();
    private static final LinkedHashSet<String> selectedWings=new LinkedHashSet<>();
    private static final Set<String> armyListGroups=new HashSet<>();
    private static List<Hit> hits=List.of();
    private static View current;
    private static String templateCard="";
    private static List<Member> divisionDetails=List.of();
    private static final Set<String> fullArmyCards=new HashSet<>(),manualArmyKeys=new HashSet<>();
    private static Set<String> pendingArmyDivisions=Set.of(),previousArmyCards=Set.of();
    private static int scroll,forcePage;
    private static Scrollbar scrollbar;
    private static double scrollGrab=-1;
    private record Scrollbar(float x,float y,float width,float height,float thumb,int maximum,float thumbY) {}
    private static boolean wingList,postureMenu,proximityMenu,cohesionMenu,navalTargetMenu,specificForces,dragArmySelection,airCardSelection,dragNavySelection;
    private static final Map<String,String> plainTips=new HashMap<>();
    static record Hit(float x,float y,float w,float h,String tip,Runnable action,java.util.function.BiConsumer<Integer,Boolean> gesture,String sound,String icon,float pixelShift,float horizontalShift){Hit(float x,float y,float w,float h,String tip,Runnable action,java.util.function.BiConsumer<Integer,Boolean> gesture,String sound,String icon,float pixelShift){this(x,y,w,h,tip,action,gesture,sound,icon,pixelShift,0);}Hit(float x,float y,float w,float h,String tip,Runnable action,java.util.function.BiConsumer<Integer,Boolean> gesture,String sound,String icon){this(x,y,w,h,tip,action,gesture,sound,icon,0);}Hit(float x,float y,float w,float h,String tip,Runnable action,java.util.function.BiConsumer<Integer,Boolean> gesture,String sound){this(x,y,w,h,tip,action,gesture,sound,"");}Hit {if(!preservesSourceTooltip(icon))tip=plainTips.computeIfAbsent(tip,UiCommandLabels::withoutShortcuts);}Hit(float x,float y,float w,float h,String tip,Runnable action){this(x,y,w,h,tip,action,null,"ui.click");}Hit(float x,float y,float w,float h,String tip,Runnable action,java.util.function.BiConsumer<Integer,Boolean> gesture){this(x,y,w,h,tip,action,gesture,"");}Hit shiftedX(float shift){return new Hit(x,y,w,h,tip,action,gesture,sound,icon,pixelShift,shift);}float visualX(){return x+horizontalShift;}boolean contains(double px,double py){return px>=x+horizontalShift-pixelShift&&px<x+w+horizontalShift-pixelShift&&py>=y+pixelShift&&py<y+h+pixelShift;}}
    static boolean preservesSourceTooltip(String icon){return Set.of("change_template_button","template_summary","army_order_warning","army_portrait","army_trait","army_group_disband","deploy_hq_button","select_all_armylist_short_btn","motorization_level_toggle_btn","army_group_toggle_armies_divisions_btn","railway_gun_toggle_btn","army_select_wings_btn").contains(icon)||icon.startsWith("theater_")||icon.startsWith("ability_")||icon.startsWith("naval_");}
    static List<Hit> hits(){return hits;}
    private static String detailHover="";
    private static long detailHoverStarted;
    private static final Map<String,String> detailedTooltips=new HashMap<>();
    static String tooltipAt(double x,double y){
        for(var hit:hits)if(hit.contains(x,y)){
            String key=detailedTooltips.containsKey(hit.icon())?hit.icon():"";
            if(!key.equals(detailHover)){detailHover=key;detailHoverStarted=net.minecraft.util.Util.getMillis();}
            return !key.isEmpty()&&net.minecraft.util.Util.getMillis()-detailHoverStarted>=1000?detailedTooltips.get(key):hit.tip();
        }
        detailHover="";return "";
    }
    private static String panelTooltip(Panel panel,String key){return panel==null?"":panel.tooltips().getOrDefault(key,"");}
    private static String memberTooltip(Member member,String key){return member.data()==null?"":member.data().tooltips().getOrDefault(key,"");}
    static boolean scrollAt(double x,double y,double amount){if(CommanderTheaters.scrollAt(x,y,amount))return true;if(amount==0||hits.stream().noneMatch(h->h.contains(x,y)))return false;scroll=Math.max(0,scroll-(int)Math.signum(amount)*(current!=null&&current.branch()==Mode.NAVY_HQ?1:3));return true;}
    static boolean pressScroll(double x,double y){var bar=scrollbar;if(bar==null||x<bar.x()||x>=bar.x()+bar.width()||y<bar.y()||y>=bar.y()+bar.height())return false;double top=bar.thumbY();scrollGrab=y>=top&&y<top+bar.thumb()?y-top:bar.thumb()/2.;return dragScroll(y);}
    static boolean dragScroll(double y){var bar=scrollbar;if(scrollGrab<0||bar==null)return false;scroll=(int)Math.round(Math.clamp((y-bar.y()-scrollGrab)/Math.max(1,bar.height()-bar.thumb()),0,1)*bar.maximum());return true;}
    static boolean releaseScroll(){boolean active=scrollGrab>=0;scrollGrab=-1;return active;}
    private CommanderPanels() {}
    static void accept(View view) {
        plainTips.clear();
        if(current==null||!current.country().equals(view.country())||!current.dimension().equals(view.dimension())||current.branch()!=view.branch()){if(current!=null){CommanderUnitHud.clearSelection();CommanderOrders.scopeChanged(current,view);}reset();}
        if(view.cards().stream().noneMatch(c->c.id().equals(templateCard)))templateCard="";
        if(current!=null&&view.branch()==Mode.NAVY_HQ&&view.cards().stream().allMatch(c->c.panel()!=null&&c.panel().members().size()==c.panel().total())){
            var removed=new HashSet<String>();current.cards().stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).map(Member::id).forEach(removed::add);
            view.cards().stream().flatMap(c->c.panel().members().stream()).map(Member::id).forEach(removed::remove);
            if(!removed.isEmpty())CommanderUnitHud.replaceKeys(CommanderUnitHud.selectedKeys().stream().filter(key->!removed.contains(key.startsWith("navy/")?key.substring(5):key.split("\\|",2)[0])).toList());
        }
        var previousMembers=knownArmyMembers(current);current=view;armyListGroups.retainAll(view.cards().stream().map(Card::id).toList());selectedForces.removeIf(id->view.cards().stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).noneMatch(m->m.id().equals(id)));selected.removeIf(id->view.cards().stream().noneMatch(c->c.id().equals(id)));if(view.branch()==Mode.NAVY_HQ&&specificForces&&selectedForces.isEmpty())selected.clear();selectedWings.removeIf(id->view.wings().stream().noneMatch(w->w.id().equals(id)));hits=List.of();fullArmyCards.retainAll(selected);if(view.branch()==Mode.ARMY&&view.cards().stream().filter(c->c.role()==Mode.ASSIGN_ARMY||c.role()==Mode.ARMY_GROUP).allMatch(c->c.panel()!=null&&c.panel().divisionIds()!=null)){previousMembers.removeAll(knownArmyMembers(view));manualArmyKeys.removeIf(key->key.startsWith("unit/")&&previousMembers.contains(key.substring(5)));}if(view.branch()==Mode.ARMY)syncArmySelection();if(view.branch()==Mode.AIR&&airCardSelection)syncAirCardSelection();selectCreatedArmy();CommanderOrders.selectionChanged();
    }
    static void awaitCreatedArmy(List<String> selection){
        pendingArmyDivisions=selection.stream().filter(id->id.startsWith("unit/")).map(id->id.substring(5)).collect(java.util.stream.Collectors.toSet());
        previousArmyCards=current==null?Set.of():current.cards().stream().map(Card::id).collect(java.util.stream.Collectors.toSet());
    }
    private static void selectCreatedArmy(){
        if(pendingArmyDivisions.isEmpty())return;
        var created=current.cards().stream().filter(c->c.role()==Mode.ASSIGN_ARMY&&!previousArmyCards.contains(c.id())&&c.panel()!=null&&c.panel().divisionIds()!=null&&new HashSet<>(c.panel().divisionIds()).equals(pendingArmyDivisions)).toList();
        pendingArmyDivisions=Set.of();previousArmyCards=Set.of();
        if(created.size()==1)select(created.getFirst().id(),false);
    }
    static void reset(){dragNavySelection=false;detailHover="";detailedTooltips.clear();pendingArmyDivisions=Set.of();previousArmyCards=Set.of();airCardSelection=false;dragArmySelection=false;templateCard="";armyListGroups.clear();if(current!=null)CommanderUnitHud.clearSelection();fullArmyCards.clear();manualArmyKeys.clear();current=null;divisionDetails=List.of();selected.clear();selectedForces.clear();specificForces=false;selectedWings.clear();hits=List.of();scrollbar=null;scrollGrab=-1;scroll=0;forcePage=0;wingList=false;postureMenu=false;proximityMenu=false;cohesionMenu=false;navalTargetMenu=false;}
    static boolean selected(String id){return selected.contains(id);}
    static Set<String> selectedCards(){return Set.copyOf(selected);}
    static Set<String> selectedWingIds(){return Set.copyOf(selectedWings);}
    private static boolean wingSelected(Member wing){return selectedWings.contains(wing.id())||current!=null&&current.branch()!=Mode.AIR&&!wing.selectionKey().isEmpty()&&CommanderUnitHud.selectedKeys().contains(wing.selectionKey());}
    static List<String> attachmentWings(){return current==null?List.of():current.wings().stream().filter(CommanderPanels::wingSelected).map(Member::id).toList();}
    public static List<AirRange> airRanges(){return current==null||current.branch()!=Mode.AIR||!CommanderHud.cardsVisible()?List.of():current.wings().stream().filter(CommanderPanels::wingSelected).filter(w->w.data()!=null&&w.data().air()!=null&&w.data().air().wing()!=null).map(w->w.data().air().wing().range()).filter(Objects::nonNull).toList();}
    static boolean attachmentAllowed(){return current!=null&&current.wings().stream().filter(CommanderPanels::wingSelected).allMatch(wing->Set.of("FIGHTER","HEAVY_FIGHTER","CAS","TACTICAL_BOMBER","NAVAL_BOMBER").contains(Objects.toString(airRole(wing),"")));}
    static String airRole(Member wing){return wing.data()==null||wing.data().air()==null||wing.data().air().wing()==null?null:wing.data().air().wing().role();}
    static boolean openMission(Open request){
        if(current==null)return false;
        if(request.mode()==Mode.AIR_MISSION){if(current.wings().stream().noneMatch(wing->wing.id().equals(request.target())))return false;showWings(List.of(request.target()));return true;}
        if(current.branch()!=Mode.NAVY_HQ)return false;
        if(request.mode()==Mode.NAVAL_MISSION){
            var card=current.cards().stream().filter(c->c.panel()!=null&&c.panel().members().stream().anyMatch(force->force.id().equals(request.target()))).findFirst().orElse(null);if(card==null)return false;
            CommanderUnitHud.clearSelection();selected.clear();selected.add(card.id());selectedForces.clear();selectedForces.add(request.target());if(CommanderHud.theaters.selectCard(current,card.id()))CommanderHud.theaterChanged();specificForces=true;scroll=0;hits=List.of();CommanderOrders.selectionChanged();return true;
        }
        if(request.mode()!=Mode.NAVAL_TASK_FORCES)return false;var card=current.cards().stream().filter(c->c.id().equals(request.target())).findFirst().orElse(null);
        if(card==null||card.panel()==null||card.panel().total()!=card.panel().members().size())return false;
        if(!selected.contains(card.id()))select(card.id(),false);else {selected.retainAll(Set.of(card.id()));selectedForces.removeIf(id->card.panel().members().stream().noneMatch(force->force.id().equals(id)));hits=List.of();CommanderOrders.selectionChanged();}
        openMissionPanel();return true;
    }
    static void openMissionPanel(){if(current==null)return;if(current.branch()==Mode.NAVY_HQ){if(!selected.isEmpty()){wingList=false;hits=List.of();}}else {var wings=attachmentWings();if(!wings.isEmpty())showWings(wings);}}
    public static void showWings(Collection<String> ids){CommanderUnitHud.clearSelection();selectWings(ids);wingList=true;}
    static void selectWings(Collection<String> ids){airCardSelection=false;if(current!=null&&current.branch()==Mode.AIR)selected.clear();templateCard="";fullArmyCards.clear();manualArmyKeys.clear();selectedWings.clear();if(current!=null)current.wings().stream().filter(w->ids.contains(w.id())).map(Member::id).forEach(selectedWings::add);scroll=0;hits=List.of();postureMenu=false;proximityMenu=false;cohesionMenu=false;CommanderOrders.selectionChanged();}
    static void select(String id){select(id,shift());}
    static void select(String id,boolean additive){
        if(current==null||current.cards().stream().noneMatch(c->c.id().equals(id)))return;
        if(CommanderHud.theaters.selectCard(current,id))CommanderHud.theaterChanged();
        dragNavySelection=false;dragArmySelection=false;templateCard="";armyListGroups.remove(id);
        current.cards().stream().filter(c->c.id().equals(id)).findFirst().ifPresent(CommanderHud.groups::reveal);var previous=Set.copyOf(selected);selectedForces.clear();specificForces=false;if(current.branch()==Mode.ARMY)selectedWings.clear();if(!additive){selected.clear();selected.add(id);}else if(!selected.remove(id))selected.add(id);
        if(current.branch()==Mode.ARMY){if(!additive){fullArmyCards.clear();manualArmyKeys.clear();fullArmyCards.add(id);}else if(selected.contains(id))fullArmyCards.add(id);else {fullArmyCards.remove(id);retainManualArmySelection();}syncArmySelection();}else {CommanderUnitHud.clearSelection();if(current.branch()==Mode.AIR){airCardSelection=true;syncAirCardSelection();}}scroll=0;hits=List.of();CommanderOrders.selectionChanged();if(!previous.equals(selected))CommanderOrders.selectionScopeChanged();
    }
    static List<String> attachedWings(View view,Set<String> selection){
        var armies=new HashSet<String>();
        for(var card:view.cards())if(card.role()==Mode.ASSIGN_ARMY&&(selection.contains(card.id())||card.panel()!=null&&selection.contains(card.panel().parent())))armies.add(card.id());
        return view.wings().stream().filter(w->w.data()!=null&&armies.contains(w.data().attachedArmy())).map(Member::id).toList();
    }
    private static void syncAirCardSelection(){selectedWings.clear();selectedWings.addAll(attachedWings(current,selected));}
    static void acceptDivisionDetails(List<Member> members){
        if(current==null||current.branch()!=Mode.ARMY)return;divisionDetails=List.copyOf(members);
        if(fullArmyCards.isEmpty()){CommanderUnitHud.replaceDivisions(members.stream().map(Member::id).toList());manualArmyKeys.clear();manualArmyKeys.addAll(CommanderUnitHud.selectedKeys());if(current!=null&&current.branch()==Mode.ARMY)selected.clear();alignArmyCards();}
        hits=List.of();
    }
    private static void alignArmyCards(){
        if(current==null||current.branch()!=Mode.ARMY)return;var ids=CommanderUnitHud.selectedKeys();
        selected.removeIf(id->current.cards().stream().filter(c->c.id().equals(id)&&c.panel()!=null&&c.panel().divisionIds()!=null).anyMatch(c->c.panel().divisionIds().stream().noneMatch(d->ids.contains("unit/"+d))));
        var covered=new HashSet<String>();current.cards().stream().filter(c->selected.contains(c.id())&&c.panel()!=null&&c.panel().divisionIds()!=null).forEach(c->covered.addAll(c.panel().divisionIds()));
        for(var card:current.cards())if(card.role()==Mode.ASSIGN_ARMY&&card.panel()!=null&&card.panel().divisionIds()!=null&&card.panel().divisionIds().stream().anyMatch(id->ids.contains("unit/"+id)&&!covered.contains(id))){selected.add(card.id());covered.addAll(card.panel().divisionIds());}
    }
    static List<Member> selectedDivisionRows(){
        var rows=new LinkedHashMap<String,Member>();if(current!=null)current.cards().stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).filter(m->m.request().mode()==Mode.ARMY_UNITS).forEach(m->rows.putIfAbsent(m.id(),m));divisionDetails.forEach(m->rows.put(m.id(),m));
        return rows.values().stream().filter(m->CommanderUnitHud.selectedKeys().contains("unit/"+m.id())).sorted(Comparator.comparing(Member::id)).toList();
    }
    static String transportWeight(List<Member> rows){
        return Long.toString(Math.ceilDiv(rows.stream().mapToLong(m->Math.round(m.data().transportWeight()*100000)).sum(),100000L));
    }
    private static List<Member> armyRows(Card card){
        if(!card.id().equals(templateCard)){var rows=new ArrayList<>(selectedDivisionRows());if(fullArmyCards.contains(card.id())&&card.panel()!=null){var headquarters=headquarterIds(card,current.cards());card.panel().members().stream().filter(m->headquarters.contains(m.id())&&rows.stream().noneMatch(row->row.id().equals(m.id()))).forEach(rows::add);}return armyRows(card,current.cards(),rows);}
        var rows=new LinkedHashMap<String,Member>();
        current.cards().stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).forEach(m->rows.putIfAbsent(m.id(),m));
        divisionDetails.forEach(m->rows.put(m.id(),m));
        return armyRows(card,current.cards(),List.copyOf(rows.values()));
    }
    static List<Member> armyRows(Card card,List<Card> cards,List<Member> selectedRows){
        var panel=card.panel();if(panel==null)return List.of();var ids=panel.divisionIds();var rows=selectedRows.stream().filter(m->ids!=null?ids.contains(m.id()):panel.members().stream().anyMatch(row->row.id().equals(m.id()))).toList();
        if(card.role()!=Mode.ARMY_GROUP)return rows;
        var order=new HashMap<String,Integer>();var armies=new HashMap<String,Integer>();
        for(int index=0;index<cards.size();index++){
            var child=cards.get(index);var childPanel=child.panel();
            if(child.role()!=Mode.ASSIGN_ARMY||childPanel==null||!childPanel.parent().equals(card.id()))continue;
            armies.putIfAbsent(child.id(),2*index);
            var childIds=childPanel.divisionIds()!=null?childPanel.divisionIds():childPanel.members().stream().map(Member::id).toList();
            for(var id:childIds)order.putIfAbsent(id,2*index+1);
        }
        var owners=new HashMap<String,String>();panel.members().forEach(m->{if(m.data()!=null)owners.put(m.id(),m.data().attachedArmy());});
        return rows.stream().sorted(Comparator.comparingInt(m->order.getOrDefault(m.id(),armies.getOrDefault(owners.getOrDefault(m.id(),""),Integer.MAX_VALUE)))).toList();
    }
    static Set<String> headquarterIds(Card card,List<Card> cards){
        var panel=card.panel();if(card.role()!=Mode.ARMY_GROUP||panel==null||panel.divisionIds()==null)return Set.of();
        var armies=new HashMap<String,List<String>>();for(var child:cards)if(child.role()==Mode.ASSIGN_ARMY&&child.panel()!=null&&child.panel().parent().equals(card.id())&&child.panel().divisionIds()!=null)armies.put(child.id(),child.panel().divisionIds());
        var result=new HashSet<String>();for(var m:panel.members())if(m.data()!=null&&armies.containsKey(m.data().attachedArmy())&&!armies.get(m.data().attachedArmy()).contains(m.id())&&panel.divisionIds().contains(m.id()))result.add(m.id());
        return result;
    }
    static void manualDivisionSelection(){dragArmySelection=false;fullArmyCards.clear();manualArmyKeys.clear();}
    static List<Card> dragPanels(List<Card> cards,Set<String> keys){
        var attached=cards.stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).filter(m->m.data()!=null&&keys.contains("unit/"+m.id())).map(m->m.data().attachedArmy()).toList();
        var armies=cards.stream().filter(c->c.role()==Mode.ASSIGN_ARMY&&c.panel()!=null&&(attached.contains(c.id())||c.panel().divisionIds()!=null&&c.panel().divisionIds().stream().anyMatch(id->keys.contains("unit/"+id)))).toList();
        if(armies.size()<2)return armies;
        String parent=armies.getFirst().panel().parent();var result=new ArrayList<Card>();
        if(!parent.isEmpty()&&armies.stream().allMatch(c->c.panel().parent().equals(parent)))cards.stream().filter(c->c.role()==Mode.ARMY_GROUP&&c.id().equals(parent)).findFirst().ifPresent(result::add);
        result.addAll(armies);return List.copyOf(result);
    }
    static void mapSelectionChanged(boolean dragged){mapSelectionChanged();dragArmySelection=dragged;dragNavySelection=dragged&&current!=null&&current.branch()==Mode.NAVY_HQ;}
    private static Set<String> knownArmyMembers(View view){var result=new HashSet<String>();if(view!=null&&view.branch()==Mode.ARMY)for(var card:view.cards())if(card.panel()!=null&&card.panel().divisionIds()!=null)result.addAll(card.panel().divisionIds());return result;}
    private static void retainManualArmySelection(){var allowed=new HashSet<String>();for(var card:current.cards())if(selected.contains(card.id())&&card.panel()!=null&&card.panel().divisionIds()!=null)card.panel().divisionIds().forEach(id->allowed.add("unit/"+id));manualArmyKeys.removeIf(key->key.startsWith("unit/")&&!allowed.contains(key));}
    static void counterSelectionRefreshed(){var keys=CommanderUnitHud.selectedKeys();manualArmyKeys.removeIf(key->!key.startsWith("unit/")&&!keys.contains(key));}
    private static void syncArmySelection(){
        var ids=new TreeSet<String>(manualArmyKeys);boolean missing=false;
        for(var card:current.cards())if(fullArmyCards.contains(card.id())&&(card.role()==Mode.ASSIGN_ARMY||card.role()==Mode.ARMY_GROUP)){if(card.panel()==null||card.panel().divisionIds()==null)missing=true;else {var headquarters=headquarterIds(card,current.cards());card.panel().divisionIds().stream().filter(id->!headquarters.contains(id)).forEach(id->ids.add("unit/"+id));}}
        if(missing&&!manualArmyKeys.isEmpty()&&manualArmyKeys.size()<=2048){CommanderUnitHud.replaceKeys(manualArmyKeys);return;}
        if(missing||ids.size()>2048){CommanderUnitHud.replaceDivisions(List.of());return;}
        CommanderUnitHud.replaceKeys(ids);
    }
    public static List<String> commandSelection(){
        var map=CommanderUnitHud.selectedKeys();if(!map.isEmpty()&&(current==null||current.branch()!=Mode.AIR))return map.stream().map(key->key.contains("|navy_")?"navy/"+key.substring(0,key.indexOf('|')):key).distinct().sorted().toList();
        if(current!=null&&current.branch()==Mode.NAVY_HQ)return navalSelection().stream().map(id->"navy/"+id).sorted().toList();
        if(current!=null&&current.branch()==Mode.AIR)return attachmentWings().stream().map(id->"air/"+id).sorted().toList();
        return current==null?List.of():attachmentWings().stream().map(id->"air/"+id).sorted().toList();
    }
    static void mapSelectionChanged(){dragNavySelection=false;var previous=Set.copyOf(selected);var previousWings=Set.copyOf(selectedWings);airCardSelection=false;if(current!=null&&current.branch()==Mode.AIR)selected.clear();dragArmySelection=false;if(current!=null&&current.branch()==Mode.ARMY)hits=List.of();templateCard="";fullArmyCards.clear();manualArmyKeys.clear();manualArmyKeys.addAll(CommanderUnitHud.selectedKeys());if(current!=null&&current.branch()==Mode.ARMY)selected.clear();alignArmyCards();selectedWings.clear();selectedForces.clear();specificForces=false;if(current!=null&&current.branch()==Mode.NAVY_HQ){selected.clear();for(var card:current.cards())if(card.panel()!=null)for(var member:card.panel().members())if(CommanderUnitHud.selectedKeys().stream().anyMatch(key->key.startsWith(member.id()+"|navy_"))){selected.add(card.id());selectedForces.add(member.id());specificForces=true;}}if(current!=null&&current.branch()==Mode.AIR)current.wings().stream().filter(w->!w.selectionKey().isEmpty()&&CommanderUnitHud.selectedKeys().contains(w.selectionKey())).map(Member::id).forEach(selectedWings::add);if(current!=null&&current.branch()==Mode.AIR){var wings=current.wings().stream().filter(w->selectedWings.contains(w.id())&&w.data()!=null&&!w.data().attachedArmy().isEmpty()).sorted(Comparator.comparing(w->previousWings.contains(w.id()))).toList();if(!wings.isEmpty()&&CommanderHud.theaters.selectCard(current,wings.getFirst().data().attachedArmy()))CommanderHud.theaterChanged();}if(current!=null){var changed=selected.stream().filter(id->!previous.contains(id)).findFirst().or(()->selected.stream().findFirst());changed.ifPresent(id->{if(CommanderHud.theaters.selectCard(current,id))CommanderHud.theaterChanged();});}CommanderOrders.selectionChanged();}
    static boolean counterSelected(String key){
        if(current!=null&&current.branch()==Mode.AIR)return current.wings().stream().anyMatch(w->selectedWings.contains(w.id())&&w.selectionKey().equals(key));
        if(current!=null&&current.branch()==Mode.NAVY_HQ)return navalSelection().stream().anyMatch(id->key.startsWith(id+"|navy_"));
        if(CommanderUnitHud.selectedKeys().contains(key))return true;if(current==null)return false;
        return selectedDivisionRows().stream().anyMatch(m->!m.selectionKey().isEmpty()&&m.selectionKey().equals(key));
    }
    static String hoverKey(double x,double y){for(var hit:hits)if(hit.contains(x,y))return hit.sound().isEmpty()&&hit.gesture()==null?"":"panel/"+hit.x()+"/"+hit.y()+"/"+hit.w()+"/"+hit.h();return "";}
    static boolean shift(){return InputConstants.isKeyDown(InputConstants.KEY_LSHIFT)||InputConstants.isKeyDown(InputConstants.KEY_RSHIFT);}
    static boolean click(double x,double y){return click(x,y,InputConstants.MOUSE_BUTTON_LEFT,false);}
    static boolean click(double x,double y,int button,boolean twice){for(var hit:hits)if(hit.contains(x,y)){if(hit.gesture()!=null){if(button==InputConstants.MOUSE_BUTTON_LEFT||button==InputConstants.MOUSE_BUTTON_RIGHT)dev.hoi.client.audio.AudioUiSounds.play(hit.sound());hit.gesture().accept(button,twice);}else if(button==InputConstants.MOUSE_BUTTON_LEFT){dev.hoi.client.audio.AudioUiSounds.play(hit.sound());hit.action().run();}CommanderOrders.selectionChanged();return true;}return false;}
    static boolean control(){return InputConstants.isKeyDown(InputConstants.KEY_LCONTROL)||InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);}
    static boolean alt(){return InputConstants.isKeyDown(InputConstants.KEY_LALT)||InputConstants.isKeyDown(InputConstants.KEY_RALT);}
    public static boolean armyInput(){return current!=null&&current.branch()==Mode.ARMY&&attachmentWings().isEmpty();}
    static List<String> formationArmies(){return current==null?List.of():current.cards().stream().filter(c->c.role()==Mode.ASSIGN_ARMY&&fullArmyCards.contains(c.id())).map(Card::id).sorted().toList();}
    static List<String> armyIds(){return selectedArmies().stream().map(Card::id).toList();}
    public static int planColor(String id){
        var card=current==null?null:current.cards().stream().filter(c->c.id().equals(id)&&c.panel()!=null).findFirst().orElse(null);if(card==null)return 0xffffff;
        boolean group=card.role()==Mode.ARMY_GROUP;return Objects.requireNonNullElse(group?card.panel().color():card.panel().armyColor(),group?0xb29854:0xffffff)&0xffffff;
    }
    private static List<Card> planArmies(){return current==null?List.of():java.util.stream.Stream.concat(selectedArmies().stream(),dragPanels(current.cards(),CommanderUnitHud.selectedKeys()).stream().filter(c->c.role()!=Mode.ARMY_GROUP)).distinct().toList();}
    static Set<String> planOwners(){var owners=new HashSet<>(selected);planArmies().forEach(c->owners.add(c.id()));return owners;}
    public static String planOwner(){
        var armies=planArmies();if(armies.isEmpty())return "";String parent=armies.getFirst().panel().parent();
        return armies.size()>1&&!parent.isEmpty()&&armies.stream().allMatch(c->c.panel().parent().equals(parent))&&current.cards().stream().anyMatch(c->c.id().equals(parent)&&c.count()==armies.size())?parent:armies.getFirst().id();
    }
    private static void navalAreas(boolean clear){var ids=navalSelection();if(!ids.isEmpty())CommanderOrders.send(clear?"NAVAL_AREAS/CLEAR":"NAVAL_AREAS/REMOVE",ids,List.of());}
    private static List<Card> skillCards(Mode role){return current==null?List.of():current.cards().stream().filter(c->c.panel()!=null&&c.role()==role&&(selected.contains(c.id())||c.id().equals(templateCard))).toList();}
    private static boolean marshalSkills(){return !skillCards(Mode.ARMY_GROUP).isEmpty();}
    private static List<Card> skillCards(){return skillCards(marshalSkills()?Mode.ARMY_GROUP:Mode.ASSIGN_ARMY);}
    private static String abilityAction(String ability){return "ABILITY/"+(marshalSkills()?"MARSHAL/":"")+ability.toUpperCase(Locale.ROOT);}
    static boolean armyCommandVisible(){return armyInput()&&(!fullArmyCards.isEmpty()||!dragPanels(current.cards(),CommanderUnitHud.selectedKeys()).isEmpty());}
    static void armyAbility(String ability){var divisions=selectedDivisions();if(!armyCommandVisible()||divisions.isEmpty())return;CommanderOrders.send(abilityAction(ability),divisions,List.of());}
    static List<String> armyAbilityIds(){
        if(!armyCommandVisible())return List.of();var cards=skillCards();
        return fullArmyCards.isEmpty()&&cards.size()>1?List.of():armyAbilityIds(cards);
    }
    static List<String> armyAbilityIds(List<Card> cards){
        if(cards.isEmpty()||cards.stream().anyMatch(c->c.panel().commander().isEmpty()||c.panel().abilities()==null))return List.of();
        return cards.getFirst().panel().abilities().stream().limit(4).filter(id->cards.stream().allMatch(c->c.panel().abilities().stream().limit(4).anyMatch(id::equals))).toList();
    }
    private static void armyAbilities(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,int x,int y,int w){
        var ids=armyAbilityIds();if(ids.isEmpty())return;int span=u.size(99+Math.max(0,ids.size()-4)*18),left=x+(w-u.size(99))/2,top=y-u.size(21),end=u.size(49.5);
        UiAssets.draw(g,source("ability_list_begin"),left,top,end,u.size(22.5));
        if(span>2*end)UiAssets.draw(g,source("ability_list_mid"),left+end,top,span-2*end,u.size(22.5));
        UiAssets.draw(g,source("ability_list_end"),left+span-end,top,end,u.size(22.5));
        for(int n=0;n<ids.size();n++){
            String id=ids.get(n),key="ABILITY_"+id.toUpperCase(Locale.ROOT),icon=switch(id){case "PRC_force_attack"->"ability_chi_force_attack";case "super_force_attack"->"onmap_unit_counter_active_ability";default->"ability_"+id;};var size=UiAssets.imageSize(source(icon));if(size[0]<=0||size[1]<=0){icon="ability_icon_default";size=UiAssets.imageSize(source(icon));}int width=size[0],height=size[1];
            var details=selectedAbilityDetails(id);String original=details.stream().map(AbilityDetail::tooltip).filter(t->!t.isEmpty()).findFirst().orElseGet(()->CommanderAvailability.tooltip(abilityAction(id),UiCommandLabels.text(key,id)+"\n\n"+UiCommandLabels.text(key+"_DESC","")));
            String reason=CommanderAvailability.reason(abilityAction(id));if(!reason.isEmpty()&&!original.contains(reason))original=CommanderAvailability.explain(original,reason);
            nativeButton(g,out,icon,left+u.size(14.5+n*18),top+u.size(4),u.size(width/2.0),u.size(height/2.0),original,()->armyAbility(id),details.stream().anyMatch(CommanderPanels::abilityGrayscale));
            if(!reason.isEmpty()){var hit=out.getLast();g.fill((int)hit.x(),(int)hit.y(),(int)(hit.x()+hit.w()),(int)(hit.y()+hit.h()),0x55000000);}
        }
    }
    private static List<AbilityDetail> selectedAbilityDetails(String id){return skillCards().stream().flatMap(c->c.panel().abilityDetails().stream()).filter(a->a.id().equals(id)).toList();}
    static boolean abilityGrayscale(AbilityDetail ability){return Boolean.FALSE.equals(ability.affordable())||!ability.enabled()&&ability.affordable()==null;}
    private static List<String> navalSelection(){return current==null?List.of():current.cards().stream().filter(c->selected.contains(c.id())&&c.panel()!=null).flatMap(c->c.panel().members().stream()).map(Member::id).filter(id->!specificForces||selectedForces.contains(id)).distinct().toList();}
    private static void navalOrganization(String action,boolean half){var ids=navalSelection();if(ids.isEmpty())return;var values=new ArrayList<String>();ids.forEach(id->values.add("force/"+id));if(half)values.add("half");CommanderHud.open(new Open(Mode.NAVAL_ORGANIZE,action,values));}
    private static final String[] NAVAL_TOOLS={"DELETE","CREATE","SPLIT","SELECT_HALF","RESERVE","MERGE","AUTO_ORGANIZE","UNDERWAY","UPGRADE","REPAIR_NOW","STANCE","REINFORCE","SPLIT_REPAIR","REPAIR_PRIORITY","AGGRESSIVENESS"};
    private static final String[] NAVAL_TOOL_ICONS={"nv_btn_delete","nv_btn_create_new_from_selected","nv_btn_split_in_half","nv_btn_select_half","nv_btn_set_as_reserve","nv_btn_merge","nv_btn_taskforce_o_matic","nv_btn_underway_replenishment","nv_btn_upgrade","nv_btn_repair_now_small","defensive_stance_strip","nv_btn_reinforce","nv_btn_toggle_split_for_repair","nv_btn_repair_priority","nv_btn_aggressiveness_small"};
    private static void navalTool(String tool,boolean previous){
        if(!CommanderAvailability.allow("NAVAL_TB/"+tool))return;
        var forces=navalTargetCandidates();if(forces.isEmpty())return;
        switch(tool){
            case "CREATE" -> navalOrganization("SHIPS",false);
            case "AUTO_ORGANIZE" -> navalOrganization("BALANCE",false);
            case "DELETE","SPLIT","RESERVE","MERGE" -> navalOrganization(tool,false);
            case "SELECT_HALF" -> {specificForces=true;selectedForces.clear();forces.stream().limit((forces.size()+1)/2).forEach(f->selectedForces.add(f.id()));CommanderUnitHud.clearSelection();CommanderOrders.selectionChanged();}
            case "REPAIR_NOW","REPAIR_CANCEL" -> CommanderOrders.send("NAVAL_SETTING/"+tool+"_BATCH",forces.stream().map(Member::id).toList(),List.of());
            case "REINFORCE","SPLIT_REPAIR","REPAIR_PRIORITY","AGGRESSIVENESS","STANCE" -> {
                String action=switch(tool){case "REINFORCE"->"REINFORCE";case "SPLIT_REPAIR"->"AUTO_SPLIT";case "REPAIR_PRIORITY"->previous?"REPAIR_PREVIOUS":"REPAIR_NEXT";case "STANCE"->previous?"STANCE_PREVIOUS":"STANCE_NEXT";default->previous?"ENGAGEMENT_PREVIOUS":"ENGAGEMENT_NEXT";};
                var values=navalBatch(tool.equals("STANCE")?forces.stream().sorted(Comparator.comparing(Member::id)).toList():forces,action);if(values.isEmpty())return;
                CommanderOrders.send("NAVAL_SETTING/BATCH/"+action,values,List.of());
            }
        }
    }
    static List<String> navalBatch(List<Member> forces,String action){
        if(forces.isEmpty()||forces.size()>160)return List.of();var values=new ArrayList<String>();
        for(int i=0;i<forces.size();i++){var force=forces.get(i);var state=force.data()==null?null:force.data().navy();if(state==null)return List.of();String expected;
            if(action.startsWith("REPAIR_")){if(state.repairPolicy()==null)return List.of();expected="policy/"+state.repairPolicy();}
            else if(action.startsWith("ENGAGEMENT_"))expected="engagement/"+state.engagement();
            else if(action.startsWith("STANCE_"))expected="stance/"+(state.carrierStance()==null?"none":state.carrierStance());
            else {Boolean enabled=action.equals("REINFORCE")?state.reinforce():state.autoSplit();expected="state/"+(enabled==null?"unset":enabled);}
            values.add(force.id());values.add(i+"/"+expected);
        }return List.copyOf(values);
    }
    static Integer navalStance(List<Member> forces){
        var counts=new LinkedHashMap<Integer,Integer>();
        for(var force:forces){var state=force.data()==null?null:force.data().navy();if(state!=null&&state.carrierStance()!=null)counts.merge(state.carrierStance(),1,Integer::sum);}
        Integer result=null;int maximum=0;
        for(var entry:counts.entrySet())if(entry.getValue()>maximum){result=entry.getKey();maximum=entry.getValue();}
        return result;
    }
    private static void navalTools(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,int x,int y,int w){
        background(g,"task_force_actions_bg",x,y,w,u.size(21));var forces=navalTargetCandidates();var state=forces.isEmpty()||forces.getFirst().data()==null?null:forces.getFirst().data().navy();
        Integer stance=navalStance(forces.stream().sorted(Comparator.comparing(Member::id)).toList());
        for(int n=0;n<NAVAL_TOOLS.length;n++){String tool=NAVAL_TOOLS[n].equals("STANCE")&&stance==null?"REPAIR_CANCEL":NAVAL_TOOLS[n],action="NAVAL_TB/"+tool,icon=tool.equals("REPAIR_CANCEL")?"nv_btn_repair_now_small":NAVAL_TOOL_ICONS[n];if(Set.of("CREATE","SELECT_HALF","UNDERWAY","UPGRADE").contains(tool))continue;int bx=x+u.size(n==0?3:32+(n-1)*15),by=y+u.size(3),size=u.size(15.5);int frame=tool.equals("STANCE")?stance:state==null?0:tool.equals("REPAIR_PRIORITY")&&state.repairPolicy()!=null?state.repairPolicy():tool.equals("AGGRESSIVENESS")?Math.max(0,List.of("NEVER","LOW","MEDIUM","HIGH","ALWAYS").indexOf(state.engagement())):0;
            boolean disabled=!CommanderAvailability.reason(action).isEmpty();String path=source(icon).replace("frame_0","frame_"+frame);int trimLeft=tool.equals("REPAIR_CANCEL")?32:0,trimRight=tool.equals("REPAIR_NOW")?32:0;
            if(n>=7)UiAssets.draw(g,source("nv_btn_base_partial_toggle"),bx,by,size,size);
            if(disabled)UiAssets.drawGrayscale(g,path,bx,by,size,size,trimLeft,trimRight);else UiAssets.draw(g,path,bx,by,size,size,trimLeft,trimRight);
            out.add(new Hit(bx,by,size,size,CommanderAvailability.tooltip(action,""),()->navalTool(tool,false),(button,twice)->{if(button==InputConstants.MOUSE_BUTTON_LEFT||button==InputConstants.MOUSE_BUTTON_RIGHT&&Set.of("REPAIR_PRIORITY","AGGRESSIVENESS","STANCE").contains(tool))navalTool(tool,button==InputConstants.MOUSE_BUTTON_RIGHT);},tool.equals("DELETE")?"ui.disband":"ui.click","naval_tool_"+tool));
        }
    }
    private static List<String> selectedDivisions(){return CommanderUnitHud.selectedKeys().stream().filter(id->id.startsWith("unit/")).sorted().toList();}
    private static void landSettings(String action){if(!CommanderAvailability.allow("ARMY/"+action))return;var ids=selectedDivisions();if(!ids.isEmpty())CommanderHud.open(new Open(Mode.ARMY_TOOLBAR,action,ids));}
    private static void haltSelected(){if(!CommanderAvailability.allow("ARMY/HALT_UNITS"))return;var ids=selectedDivisions();if(!ids.isEmpty())CommanderHud.open(new Open(Mode.ARMY_TOOLBAR,"HALT_UNITS",ids));}
    private static List<Card> selectedArmies(){return current==null?List.of():current.cards().stream().filter(c->c.panel()!=null&&c.role()!=Mode.ARMY_GROUP&&(selected.contains(c.id())||selected.contains(c.panel().parent()))).toList();}
    static void openPlans(String army){if(current!=null&&current.cards().stream().anyMatch(c->c.id().equals(army)&&(c.role()==Mode.ASSIGN_ARMY||c.role()==Mode.ARMY_GROUP)))select(army,false);}
    private static void deletePlan(){if(!CommanderAvailability.allow("LAND/DELETE_PLAN"))return;CommanderOrders.land("DELETE_PLAN",selectedArmies().stream().map(Card::id).toList());}
    private static String armyControlReason(String type) {
        String reason=CommanderAvailability.reason("LAND/"+type);if(!reason.isEmpty())return reason;
        var armies=selectedArmies();var controls=armies.stream().flatMap(c->c.panel().controls().stream()).filter(c->c.id().equals(type)).toList();
        if(armies.isEmpty()||controls.size()!=armies.size()||controls.stream().anyMatch(c->!c.enabled()))return "선택한 군 중 이 명령을 지정할 수 없는 군이 있습니다.";
        return (type.equals("INVASION")||type.equals("INVASION_HARBOR"))&&armies.size()!=1?"상륙 계획 초안을 편집할 군 하나를 선택하세요.":type.equals("PARADROP")&&armies.size()!=1?"공수 계획을 지정할 군 하나를 선택하세요.":"";
    }
    private static void openArmyControl(String type){if(type.equals("AREA_DEFENSE")&&CommanderOrders.pending().equals("LAND/AREA_STATES")){CommanderOrders.cancelTarget();return;}if(!armyControlReason(type).isEmpty())return;var armies=selectedArmies();CommanderOrders.land(type,armies.stream().map(Card::id).toList());}
    private static String source(String id){return "commander/commands/"+id+"/frame_0";}
    private static String drawing(String type,String icon){String pending=CommanderOrders.pending();return pending.equals("LAND/"+type)||pending.startsWith("LAND/"+type+"/")?icon.replace("/frame_0","/frame_1"):icon;}
    private static void leaderSkill(GuiGraphicsExtractor g,UiUnits u,int value,int x,float y){
        g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(u.scale()*.5f);g.fill(0,0,23,1,0xff584d51);g.fill(0,1,1,34,0xff584d51);g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+source("land_battle_leader_skill_bg")+".png"),1,1,23,34,1/35f,34/35f,1/50f,49/50f);g.pose().popMatrix();
        var font=Minecraft.getInstance().font;String text=Integer.toString(value);float scale=UiText.scale(font),pixel=(float)Minecraft.getInstance().getWindow().getGuiScale();float left=Math.round((x+(u.length(12.25)-(font.width(text)-1)*scale)/2)*pixel)/pixel,top=Math.round((y+u.length(5.75)-3.5f*scale)*pixel)/pixel;
        g.pose().pushMatrix();g.pose().translate(left,top);g.pose().scale(scale);g.text(font,text,0,0,UiMenuStyle.TEXT,true);g.pose().popMatrix();
    }
    private static void leaderAbility(GuiGraphicsExtractor g,UiUnits u,int value,float center,float top){
        UiText.sourceNumber(g,Minecraft.getInstance().font,Integer.toString(value),center,top,u.scale()*.5f,UiMenuStyle.TEXT);
    }
    private static final UiUnits SOURCE=new UiUnits(2560,1440);
    private static float sourceUnit(GuiGraphicsExtractor g){return CommanderLayout.units(g.guiWidth(),g.guiHeight()).scale()*.5f;}
    private static void sourcePanel(GuiGraphicsExtractor g,List<Hit> out,int bottom,java.util.function.BiConsumer<List<Hit>,Integer> content){
        float unit=sourceUnit(g),pixel=Minecraft.getInstance().getWindow().getGuiScale(),left=Math.round(unit*pixel)/pixel,top=Math.round((HudMenuBar.windowTop(g.guiWidth())+2*unit)*pixel)/pixel;var local=new ArrayList<Hit>();
        g.pose().pushMatrix();g.pose().translate(left,top);g.pose().scale(unit);content.accept(local,(int)((bottom-top)/unit));g.pose().popMatrix();
        for(var hit:local)out.add(new Hit(left+hit.x()*unit,top+hit.y()*unit,hit.w()*unit,hit.h()*unit,hit.tip(),hit.action(),hit.gesture(),hit.sound(),hit.icon()));
        if(scrollbar!=null)scrollbar=new Scrollbar(left+scrollbar.x()*unit,top+scrollbar.y()*unit,scrollbar.width()*unit,scrollbar.height()*unit,scrollbar.thumb()*unit,scrollbar.maximum(),top+scrollbar.thumbY()*unit);
    }
    private static void sourceScaled(GuiGraphicsExtractor g,float x,float y,Runnable content){
        float unit=sourceUnit(g),pixel=unit*Minecraft.getInstance().getWindow().getGuiScale();
        g.pose().pushMatrix();g.pose().translate(Math.round(x*pixel)/pixel,Math.round(y*pixel)/pixel);g.pose().scale(1/unit);content.run();g.pose().popMatrix();
    }
    private static void sourceLabel(GuiGraphicsExtractor g,String text,float x,float y,float w,float h,int color,int align){sourceLabel(g,Tooltips.officerText(text),x,y,w,h,color,align);}
    private static void sourceLabel(GuiGraphicsExtractor g,net.minecraft.network.chat.Component text,float x,float y,float w,float h,int color,int align){
        var font=Minecraft.getInstance().font;float unit=sourceUnit(g),scale=UiText.scale(font)/unit,pixel=unit*Minecraft.getInstance().getWindow().getGuiScale();
        var line=TooltipKeywordIcons.decorateLines(text,false).getVisualOrderText();float width=(font.width(line)-1)*scale,left=align<0||width>w?x:x+(w-width)/2;
        UiText.marquee(g,font,line,Math.round(left*pixel)/pixel,Math.round(UiText.centeredY(font,line,y,h,scale)*pixel)/pixel,w+scale,scale,color,true,-1);
    }
    private static float sourceWidth(GuiGraphicsExtractor g,net.minecraft.network.chat.FormattedText text){var font=Minecraft.getInstance().font;return Math.max(0,font.width(text)-1)*UiText.scale(font)/sourceUnit(g);}
    private static void stretched(GuiGraphicsExtractor g,String path,int x,int y,int left,int right,int extra){
        var size=UiAssets.imageSize(path);if(size[0]<=0)return;var texture=net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+path+".png");float w=size[0];int bottom=y+size[1],inner=x+size[0]-right+extra;
        g.blit(texture,x,y,x+left,bottom,0,left/w,0,1);g.blit(texture,x+left,y,inner,bottom,left/w,(w-right)/w,0,1);g.blit(texture,inner,y,inner+right,bottom,(w-right)/w,1,0,1);
    }
    static List<int[]> sourceTiles(int length){
        int head=Math.min(64,length-length/2),foot=Math.min(64,length/2);var tiles=new ArrayList<int[]>();tiles.add(new int[]{0,0,head});
        for(int at=head;at<length-foot;at+=62)tiles.add(new int[]{at,64,Math.min(62,length-foot-at)});
        tiles.add(new int[]{length-foot,190-foot,foot});return tiles;
    }
    static float[] summaryCenters(float[] widths){
        int n=widths.length;var centers=new float[n];if(n==0)return centers;centers[0]=94.5f;var need=new float[n-1];float total=0,level=31;
        for(int i=0;i<n-1;i++){need[i]=(widths[i]+widths[i+1])/2+5;total+=Math.max(31,need[i]);}
        if(total>161)for(float next=161f/(n-1);next!=level;){level=next;float fixed=0;int free=0;for(float gap:need)if(gap>level)fixed+=gap;else free++;next=free==0?level:(161-fixed)/free;}
        for(int i=1;i<n;i++)centers[i]=centers[i-1]+Math.max(level,need[i-1]);return centers;
    }
    private static float[] summaryWidths(GuiGraphicsExtractor g,Card card){
        var types=summaryTypes(card);var widths=new float[types.size()];for(int n=0;n<widths.length;n++)widths[n]=sourceWidth(g,Tooltips.officerText(types.get(n).getValue().toString()));return widths;
    }
    static boolean summarySelected(List<String> divisions,Set<String> keys){return divisions.stream().allMatch(id->keys.contains("unit/"+id));}
    private static int summaryExtra(GuiGraphicsExtractor g,List<Card> cards){
        float extra=0;
        for(var card:cards){
            var widths=summaryWidths(g,card);if(widths.length==0)continue;float last=summaryCenters(widths)[widths.length-1]-(card.role()==Mode.ARMY_GROUP?41:0);
            extra=Math.max(extra,Math.max(last-255.5f,last+widths[widths.length-1]/2-262));
        }
        return (int)Math.ceil(extra-.01f);
    }
    static int[] line(float center,int size){int doubled=Math.round(center*2),height=(doubled-size)%2==0?size:size+1;return new int[]{(doubled-height)/2,height};}
    private static void label(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,int color){UiText.centeredSingleLine(g,Minecraft.getInstance().font,Tooltips.officerText(text),x,y,w,h,color);}
    private static void leftLabel(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,int color){leftLabel(g,text,x,y,w,h,color,UiText.scale(Minecraft.getInstance().font));}
    private static void airLabel(GuiGraphicsExtractor g,UiUnits u,String text,int x,int y,int w,int h){
        var value=TooltipKeywordIcons.decorateLines(Tooltips.officerText(text),false);
        g.pose().pushMatrix();
        g.pose().translate(x,y);
        g.pose().scale(u.scale());
        UiText.scrollingCell(g,Minecraft.getInstance().font,value,0,0,Math.round(w/u.scale()),Math.round(h/u.scale()),UiMenuStyle.TEXT,false);
        g.pose().popMatrix();
    }
    private static void leftLabel(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,int color,float scale){alignedLabel(g,text,x,y,w,h,color,scale,-1);}
    private static void alignedLabel(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,int color,float scale,int align){var font=Minecraft.getInstance().font;var value=TooltipKeywordIcons.decorateLines(Tooltips.officerText(text),false);UiText.marquee(g,font,value,x,y+(h-font.lineHeight*scale)/2,w,scale,color,true,align);}
    private static void wrappedLabel(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,boolean outlined){var font=Minecraft.getInstance().font;float scale=UiText.scale(font),lineHeight=font.lineHeight*scale;var lines=Tooltips.split(font,Tooltips.officerText(text),Math.max(1,(int)(w/scale)));float top=y+(h-lines.size()*lineHeight)/2;for(var line:lines){if(outlined)UiText.outlined(g,font,line,x,top,w,scale,UiMenuStyle.TEXT,false,0);else UiText.marquee(g,font,line,x,top,w,scale,UiMenuStyle.TEXT,true,0);top+=lineHeight;}}
    private static void background(GuiGraphicsExtractor g,String id,int x,int y,int w,int h){if(id.equals("tiled_plain_bg_small")){UiAssets.tiledNineSlice(g,source(id),x,y,w,h,16,CommanderLayout.units(g.guiWidth(),g.guiHeight()).scale()*.5);return;}if(!UiAssets.draw(g,source(id),x,y,w,h))UiMenuStyle.control(g,x,y,w,h,false,false);}
    private static void button(GuiGraphicsExtractor g,List<Hit> out,String text,String icon,int x,int y,int w,int h,String tip,Runnable action){button(g,out,text,icon,x,y,w,h,tip,action,false);}
    private static void button(GuiGraphicsExtractor g,List<Hit> out,String text,String icon,int x,int y,int w,int h,String tip,Runnable action,boolean grayscale){button(g,out,text,icon,x,y,w,h,tip,action,grayscale,icon);}
    private static void button(GuiGraphicsExtractor g,List<Hit> out,String text,String icon,int x,int y,int w,int h,String tip,Runnable action,boolean grayscale,String id){UiAssets.nineSlice(g,source("nv_btn_select"),x,y,w,h,4,CommanderLayout.units(g.guiWidth(),g.guiHeight()).scale()*.5);if(icon.isEmpty())label(g,text,x,y,w,h,UiMenuStyle.TEXT);else if(grayscale)UiAssets.drawGrayscale(g,source(icon),x,y,w,h);else UiAssets.draw(g,source(icon),x,y,w,h);out.add(new Hit(x,y,w,h,tip,action,null,grayscale?"":icon.equals("nv_btn_select")?dev.hoi.client.audio.AudioUiSounds.selection(current.branch()):icon.equals("nv_btn_close")?"ui.close":icon.equals("nv_btn_delete")?"ui.disband":icon.startsWith("bpt_order_")||icon.equals("exercise_icon")?"ui.battleplan":"ui.click",id));}
    private static void nativeButton(GuiGraphicsExtractor g,List<Hit> out,String icon,int x,int y,int w,int h,String tip,Runnable action){nativeButton(g,out,icon,x,y,w,h,tip,action,false);}
    private static void nativeButton(GuiGraphicsExtractor g,List<Hit> out,String icon,int x,int y,int w,int h,String tip,Runnable action,boolean grayscale){if(grayscale)UiAssets.drawGrayscale(g,source(icon),x,y,w,h);else UiAssets.draw(g,source(icon),x,y,w,h);out.add(new Hit(x,y,w,h,tip,action,null,grayscale?"":icon.equals("nv_btn_close")?"ui.close":icon.equals("army_select_wings_btn")?"ui.aircraft.select":"ui.click",icon));}
    private static String commanderName(Card card){return card.panel()!=null&&card.panel().commander().isEmpty()?UiCommandLabels.text("UNIT_LEADER_NO_LEADER","§R지휘관 없음§!"):card.leader();}
    static Set<String> overviewSelection(boolean navy){return navy?(specificForces?Set.copyOf(selectedForces):Set.of()):Set.copyOf(selectedWings);}
    static boolean selectForces(Collection<String> ids){
        if(current==null||current.branch()!=Mode.NAVY_HQ||ids.isEmpty())return false;
        var cards=current.cards().stream().filter(c->c.panel()!=null&&c.panel().members().stream().anyMatch(m->ids.contains(m.id()))).map(Card::id).toList();if(cards.isEmpty())return false;
        CommanderUnitHud.clearSelection();selected.clear();selected.addAll(cards);selectedForces.clear();selectedForces.addAll(ids);specificForces=true;scroll=0;hits=List.of();CommanderOrders.selectionChanged();return true;
    }
    static String missionIcon(boolean navy,String mission){if(navy)return source("nv_all_missions").replace("frame_0","frame_"+navalMissionFrame(mission));for(var air:AIR)if(air[0].equals(mission))return "commander/commands/strategicair_mission_types/frame_"+air[1];return "";}
    static boolean closeSelection(){if(templateCard.isEmpty()&&selected.isEmpty()&&selectedWings.isEmpty()&&!wingList&&CommanderUnitHud.selectedKeys().isEmpty())return false;close();return true;}
    private static void close(){airCardSelection=false;templateCard="";selected.clear();selectedForces.clear();specificForces=false;selectedWings.clear();CommanderUnitHud.clearSelection();wingList=false;postureMenu=false;proximityMenu=false;cohesionMenu=false;navalTargetMenu=false;scroll=0;hits=List.of();CommanderOrders.selectionChanged();}
    static int actionbarTop(UiUnits units,boolean navy){return CommanderLayout.commandTop(units,navy);}
    static void draw(GuiGraphicsExtractor g,int sidebar,int mouseX,int mouseY,int portraitsTop) {
        detailedTooltips.clear();
        hits=List.of();scrollbar=null;if(current==null)return;CommanderShipRows.track(expandedForce());var u=CommanderLayout.units(g.guiWidth(),g.guiHeight());var out=new ArrayList<Hit>();
        var chosen=current.cards().stream().filter(c->templateCard.isEmpty()?selected.contains(c.id()):c.id().equals(templateCard)).toList();
        int bottom=CommanderLayout.popupBottom(u,current.branch()==Mode.NAVY_HQ);
        var selectedRows=selectedDivisionRows();var templateHeadquarters=current.cards().stream().filter(c->c.id().equals(templateCard)).findFirst().map(c->headquarterIds(c,current.cards())).orElse(Set.of());boolean unassignedSelection=current.branch()==Mode.ARMY&&selectedRows.stream().anyMatch(m->m.data()!=null&&m.data().attachedArmy().isEmpty()&&!templateHeadquarters.contains(m.id()))&&dragPanels(current.cards(),CommanderUnitHud.selectedKeys()).isEmpty();
        int panelBottom=!unassignedSelection&&(current.branch()!=Mode.ARMY||armyCommandVisible())?actionbarTop(u,current.branch()==Mode.NAVY_HQ)-u.size(armyAbilityIds().isEmpty()?2:26):portraitsTop-u.size(4);
        if(current.branch()==Mode.NAVY_HQ&&u.size(250)<CommanderLayout.commandLeft(u,true))panelBottom=portraitsTop-u.size(4);
        if(current.branch()==Mode.ARMY&&!wingList&&attachmentWings().isEmpty())if((470+summaryExtra(g,chosen))*sourceUnit(g)<CommanderLayout.commandLeft(u,false))panelBottom=Math.min(portraitsTop-u.size(4),g.guiHeight()-u.size(85));
        if(current.branch()==Mode.ARMY?armyCommandVisible():current.branch()==Mode.NAVY_HQ&&!chosen.isEmpty())actionbar(g,u,out,chosen,actionbarTop(u,current.branch()==Mode.NAVY_HQ),bottom);
        if(sidebar==0&&(current.branch()!=Mode.ARMY||!selectedDivisions().isEmpty()||wingList)&&(!(Minecraft.getInstance().gui.screen() instanceof dev.hoi.client.screen.dialog.DialogScreen)||CommanderHud.backdropPass())) {
            if(current.branch()==Mode.ARMY&&!unassignedSelection&&(fullArmyCards.isEmpty()||chosen.size()>1)&&templateCard.isEmpty()&&!wingList&&attachmentWings().isEmpty()&&!dragPanels(current.cards(),CommanderUnitHud.selectedKeys()).isEmpty())command(g,u,out,dragPanels(current.cards(),CommanderUnitHud.selectedKeys()),panelBottom);
            else if(unassignedSelection)armySelection(g,out,panelBottom);
            else if(current.branch()==Mode.AIR||wingList) {
                var wings=current.wings().stream().filter(CommanderPanels::wingSelected).sorted(Comparator.comparing(CommanderAirBases::identity).thenComparing(Member::id)).toList();
                if(!wings.isEmpty())air(g,u,out,wings,panelBottom);
                else if(current.branch()!=Mode.AIR&&!chosen.isEmpty())command(g,u,out,chosen,panelBottom);
            } else if(!chosen.isEmpty())command(g,u,out,chosen,panelBottom);
        }
        CommanderTheaters.draw(g,u,current,out,portraitsTop);
        hits=List.copyOf(out);
    }
    private static void command(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,List<Card> chosen,int bottom) {
        if(current.branch()==Mode.ARMY){armyPanel(g,u,out,chosen,bottom);return;}
        if(dragNavySelection||chosen.size()>1){navyStack(g,u,out,chosen,bottom);return;}
        int x=u.size(3),top=HudMenuBar.height(g.guiWidth())+u.size(2),w=u.size(246.5),header=u.size(83);
        var card=chosen.getFirst();navyHeader(g,u,out,card,x,top,w,header);int y=top+header;
        var panel=card.panel();if(panel==null)return;
        navalTools(g,u,out,x,y,w);y+=u.size(22);
        var expanded=panel.members().stream().filter(m->m.id().equals(expandedForce())).findFirst();
        if(expanded.isPresent()){member(g,u,out,expanded.get(),x,y,w,u.size(62),"task_force_bg");y+=ships(g,u,out,expanded.get(),x,y,w,bottom);out.add(new Hit(x,top,w,y-top,"",()->{},null,""));return;}
        List<Member> rows=CommanderHud.groups.rowsVisible(card.id())?panel.members():List.of();int row=u.size(62);int end=Math.max(y+row,Math.min(g.guiHeight(),bottom));int count=Math.max(1,(end-y)/row);scroll=Math.clamp(scroll,0,Math.max(0,rows.size()-count));
        for(var member:rows.subList(scroll,Math.min(rows.size(),scroll+count))) {member(g,u,out,member,x,y,w,row,"task_force_bg");y+=row;}
        armyScrollbar(g,u,out,x+w-u.size(8),y-Math.min(count,rows.size()-scroll)*row,u.size(8),count*row,rows.size(),count);
        if(CommanderHud.groups.rowsVisible(card.id())&&panel.total()>panel.members().size())button(g,out,"전체 목록","",x,y+u.size(18),w,u.size(17),"소속 부대 전체 목록",()->CommanderHud.open(new Open(Mode.NAVAL_TASK_FORCES,card.id())));out.add(new Hit(x,top,w,y-top,"",()->{},null,""));
    }
    private static void armyPanel(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,List<Card> cards,int bottom){
        var first=cards.getFirst();boolean group=first.role()==Mode.ARMY_GROUP,stacked=cards.size()>1||group&&armyListGroups.contains(first.id());var shown=new ArrayList<>(cards);
        if(stacked&&cards.size()==1)current.cards().stream().filter(c->c.role()==Mode.ASSIGN_ARMY&&c.panel()!=null&&c.panel().parent().equals(first.id())).forEach(shown::add);
        int extra=summaryExtra(g,shown),top=group?102:147;
        sourcePanel(g,out,bottom,(local,limit)->{
            if(stacked){
                int count=Math.max(1,(limit-10)/100),visible=Math.min(count,shown.size());scroll=Math.clamp(scroll,0,shown.size()-visible);
                for(int n=0;n<visible;n++)armyHeader(g,u,local,shown.get(scroll+n),100*n,extra,false);
                armyScrollbar(g,SOURCE,local,451+extra,0,18,100*count,shown.size(),count,3);
                local.add(new Hit(0,0,437+extra,100*visible+10,"",()->{},null,""));return;
            }
            var list=new ArrayList<Hit>();if(first.panel()!=null)armyList(g,list,top,extra,CommanderHud.groups.rowsVisible(first.id())?armyRows(first):List.of(),limit-top-(group||bottom<actionbarTop(u,false)?60:105),null);
            armyHeader(g,u,local,first,0,extra,true);if(!group)armyHeadquarters(g,local,first,extra);local.addAll(list);
            local.add(new Hit(0,0,437+extra,top,"",()->{},null,""));
        });
    }
    static int shieldTint(Card card){var panel=card.panel();boolean group=card.role()==Mode.ARMY_GROUP;if(panel==null||!card.id().equals(CommanderInsigniaWindow.target())&&(group?panel.color():panel.armyColor())==null)return group?0xffb29854:0xffffffff;return CommanderInsigniaWindow.tint(card,CommanderInsigniaWindow.color(card));}
    private static void armyHeader(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,Card card,int y,int extra,boolean divisions){
        boolean group=card.role()==Mode.ARMY_GROUP;var panel=card.panel();boolean vacant=panel==null||panel.commander().isEmpty();
        Integer color=CommanderInsigniaWindow.color(card);if(color!=null)UiAssets.drawTinted(g,source("group_marker3"),405+extra,y+10,44,88,0xff000000|color);
        stretched(g,source(group?"army_group_bg":"army_bg"),0,y,300,group?16:17,extra);
        UiAssets.drawTinted(g,CommanderInsigniaWindow.shield(card),15,y,33,32,shieldTint(card));sourceLabel(g,Integer.toString(card.count()),25,y+(group?10:9),28,20,UiMenuStyle.TEXT,0);
        if(color!=null&&panel!=null&&!panel.palette().isEmpty()){out.add(0,new Hit(15,y,33,32,UiCommandLabels.text("CHOOSE_INSIGNIA",""),()->CommanderInsigniaWindow.open(card),null,"ui.click","army_insignia"));out.add(new Hit(433+extra,y+10,16,88,"",()->CommanderInsigniaWindow.open(card),null,"ui.click","army_color_button"));}
        sourceLabel(g,card.name(),66,y+(group?10:9),128,20,UiMenuStyle.TEXT,-1);
        UiAssets.draw(g,source("supply_strip"),196,y+7,24,24);UiAssets.drawExact(g,source("fuel_strip"),220,y+10,21.6f,21.6f);
        out.add(new Hit(196,y+7,24,24,panelTooltip(panel,"supply"),()->{},null,"","army_supply"));
        out.add(new Hit(220,y+10,22,22,panelTooltip(panel,"fuel"),()->{},null,"","army_fuel"));
        if(group){var dissolve=panel==null?null:panel.controls().stream().filter(c->c.id().equals("GROUP_DISSOLVE")).findFirst().orElse(null);boolean enabled=dissolve!=null&&dissolve.enabled();if(enabled)UiAssets.draw(g,source("uv_btn_unassign"),278+extra,y+3,31,31);else UiAssets.drawGrayscale(g,source("uv_btn_unassign"),278+extra,y+3,31,31);out.add(new Hit(278+extra,y+3,31,31,dissolve==null?UiCommandLabels.text("UNASSIGN_ARMY_GROUP",""):dissolve.tooltip(),()->{if(enabled)CommanderOrders.formation(shift()?"DISSOLVE_GROUP_ALL":"DISSOLVE_GROUP","",List.of(card.id()));},null,enabled?"ui.click":"","army_group_disband"));}
        else if(panel!=null&&!panel.parent().isEmpty()){
            var parent=current.cards().stream().filter(c->c.role()==Mode.ARMY_GROUP&&c.id().equals(panel.parent())).findFirst().orElse(null);
            UiAssets.drawExact(g,parent==null?CommanderInsigniaWindow.set("army_group").sprite()+"/frame_0":CommanderInsigniaWindow.shield(parent),245+extra,y+6,29.7f,28.8f,parent==null?0xffb29854:shieldTint(parent));
            if(parent!=null){String number=parent.name().split("\\s",2)[0];if(number.matches("[0-9]+"))sourceLabel(g,number,253+extra,y+6,28,28.8f,UiMenuStyle.TEXT,0);out.add(new Hit(245+extra,y+6,30,29,"",()->select(parent.id(),false),null,"ui.click","army_parent"));}
            nativeButton(g,out,"uv_btn_unassign",278+extra,y+3,31,31,UiCommandLabels.text("UNASSIGN","배정 해제"),()->CommanderOrders.formation("DETACH_ARMIES","",List.of(card.id())));
        }
        UiAssets.draw(g,source(group?"group_div_count_bg":"div_count_bg"),311+extra,y+(group?3:6),group?92:93,group?39:35);sourceLabel(g,CommanderHud.countLabel(card),312+extra,y+(group?10.5f:11.5f),90,20,CommanderHud.countColor(card),0);
        nativeButton(g,out,"nv_btn_close",401+extra,y+3,31,31,"닫기",()->closeCard(card));
        String portrait=card.portrait().equals("politics/empty/leader")?"commander/hud/army_unknown/frame_0":card.portrait();var size=UiAssets.imageSize(portrait);UiAssets.drawExact(g,portrait,9,y+32,size[0]*.33f,size[1]*.33f);UiAssets.draw(g,source(group?"group_leader_portrait_frame_badge":"unit_leader_portrait_frame_badge"),5,y+27,59,79);
        String commanderTip=vacant?panelTooltip(panel,"commander"):leaderTooltip(card);Runnable assign=()->CommanderHud.open(new Open(group?Mode.ASSIGN_GROUP_MARSHAL:Mode.ASSIGN_ARMY,card.id()));out.add(new Hit(9,y+32,51,69,commanderTip,assign,null,"ui.click","army_portrait"));
        if(panel!=null&&panel.leader()!=null){
            var leader=panel.leader();sourceLabel(g,leader.role(),70,y+38,126,18,UiMenuStyle.TEXT,-1);sourceLabel(g,card.leader(),70,y+54,126,18,UiMenuStyle.TEXT,-1);
            sourceScaled(g,199,y+37,()->leaderSkill(g,u,leader.skill(),0,0));
            int[] icons={219,237,255,272},centers={232,250,268,285};
            for(int n=0;n<4;n++){int ability=leader.abilities().get(n);UiAssets.draw(g,source("trait_"+List.of("attack","defense","planning","logistics").get(n)),icons[n],y+(n==1?38:39),27,25);sourceScaled(g,centers[n],y+60,()->leaderAbility(g,u,ability,0,0));out.add(new Hit(centers[n]-9,y+38,18,40,leader.abilityTooltips().size()>n?leader.abilityTooltips().get(n):card.detail(),()->{},null,""));}
            int count=leader.traitDetails().size(),traitsWidth=(group?102:98)+extra;
            for(int n=0;n<count;n++){var trait=leader.traitDetails().get(n);int tx=dev.hoi.client.ui.country.CountryFlagStack.left(n,count,302,traitsWidth,21);UiAssets.drawTinted(g,trait.icon(),tx,y+42,23,33,Boolean.FALSE.equals(trait.active())?0xffbf5050:0xffffffff);out.add(new Hit(tx,y+42,n+1<count?dev.hoi.client.ui.country.CountryFlagStack.visibleWidth(n,count,302,traitsWidth,21):23,33,trait.tooltip(),()->CommanderHud.open(new Open(Mode.COMMANDER_TRAITS,"army/"+panel.commander())),null,"ui.click","army_trait"));}
        }else{
            sourceLabel(g,commanderName(card),75,y+51,121,20,0xffe15b5b,-1);float unit=sourceUnit(g);
            sourceScaled(g,0,y+24,()->wrappedLabel(g,UiCommandLabels.text("CLICK_TO_ASSIGN",""),0,0,Math.round(66*unit),Math.round(80*unit),true));
        }
        verticalProgress(g,"army_badge_bar_org",66,y+73,6,28,panel==null?null:panel.organization());
        verticalProgress(g,"army_badge_bar_str",73,y+73,6,28,panel==null?null:panel.strength());
        out.add(new Hit(66,y+73,13,28,panelTooltip(panel,"averages"),()->{},null,"","army_averages"));
        var details=vacant?null:panel.controls().stream().filter(c->c.id().equals("LEADER_TRAITS")).findFirst().orElse(null);String icon=details==null?source("leader_details_icon"):details.icon();int width=icon.contains("available_trait")?22:24;boolean opens=details!=null&&details.enabled();
        if(vacant||opens)UiAssets.draw(g,icon,4,y+81,width,25);else UiAssets.drawGrayscale(g,icon,4,y+81,width,25);
        out.add(0,new Hit(4,y+81,width,25,vacant?commanderTip:UiCommandLabels.text("OPEN_LEADER_DETAILS",""),vacant?assign:()->{if(opens)CommanderHud.open(details.request());},null,vacant||opens?"ui.click":"","army_leader_details"));
        if(!vacant)for(var control:panel.controls())if(control.id().equals("LEADER_ADVISOR")){UiAssets.drawLeaderControl(g,control.icon(),38,y+81,28,28,control.enabled());out.add(0,new Hit(38,y+81,28,28,control.tooltip(),()->{if(control.enabled())CommanderHud.open(control.request());},null,control.enabled()?"ui.click":"","army_leader_advisor"));}
        var types=summaryTypes(card);var centers=summaryCenters(summaryWidths(g,card));var keys=CommanderUnitHud.selectedKeys();
        for(int n=0;n<centers.length;n++){
            boolean chosen=panel.templateSummaries().isEmpty()||summarySelected(panel.templateSummaries().get(n).divisionIds(),keys);
            UiAssets.drawTinted(g,armyUnitIcon(types.get(n).getKey(),"small",30),Math.round(centers[n]-15),y+77,30,12,chosen?0xffffffff:0xffc7c7c7);
            sourceLabel(g,types.get(n).getValue().toString(),centers[n]-50,y+86,100,13,UiMenuStyle.TEXT,0);
            if(chosen)UiAssets.draw(g,source("army_badge_division_summary_item_selected"),Math.round(centers[n]-7.5f),y+100,15,2);
            if(!panel.templateSummaries().isEmpty()){var summary=panel.templateSummaries().get(n);out.add(new Hit(centers[n]-15.5f,y+75,n+1<centers.length?Math.min(31,centers[n+1]-centers[n]):31,27,summary.tooltip(),()->{String context=templateCard.isEmpty()?(selected.size()==1?selected.iterator().next():card.id()):templateCard;CommanderUnitHud.selectDivisions(summary.divisionIds(),shift());templateCard=context;},null,"ui.division.select","template_summary"));}
        }
        int buttonsStart=out.size(),side=group?41:0;
        nativeButton(g,out,"select_all_armylist_short_btn",260+side+extra,y+77,52,23,UiCommandLabels.text("SELECT_ALL",""),()->select(card.id(),false));
        nativeButton(g,out,"motorization_level_toggle_btn",305+side+extra,y+77,44,23,UiCommandLabels.text("ARMY_MOTORIZATION_PRIORITY","")+(panel==null||panel.motorizationPriority()==null?"\n\n차량 수송 우선순위 자료가 없습니다.":""),()->{if(!group&&panel!=null&&panel.motorizationPriority()!=null)CommanderOrders.send("ARMY_MOTORIZATION",List.of(card.id()),List.of());});
        UiAssets.draw(g,source("motorization_level_toggle_strip").replace("frame_0","frame_"+(panel==null||panel.motorizationPriority()==null?0:panel.motorizationPriority())),312+side+extra,y+77,30,23);
        if(group){UiAssets.draw(g,source("army_group_toggle_armies_divisions_btn").replace("frame_0",divisions?"frame_1":"frame_0"),387+extra,y+77,44,23);out.add(new Hit(387+extra,y+77,44,23,UiCommandLabels.text("TOGGLE_ARMY_GROUP_VIEW_ARMIES_DIVISIONS",""),()->{if(!armyListGroups.remove(card.id()))armyListGroups.add(card.id());scroll=0;hits=List.of();},null,"ui.click","army_group_toggle_armies_divisions_btn"));}
        else{
            nativeButton(g,out,"railway_gun_toggle_btn",346+extra,y+77,44,23,UiCommandLabels.text("RAILWAY_GUN_CLICK_TO_SELECT_ASSIGNED",""),()->{});
            nativeButton(g,out,"army_select_wings_btn",387+extra,y+77,44,23,UiCommandLabels.text("SELECT_ATTACHED_AIRWINGS","부속된 비행단 선택"),()->showWings(current.wings().stream().filter(wing->wing.data()!=null&&wing.data().attachedArmy().equals(card.id())).map(Member::id).toList()));
        }
        for(int n=buttonsStart;n<out.size()-1;n++){var hit=out.get(n);out.set(n,new Hit(hit.x(),hit.y(),Math.min(hit.w(),out.get(n+1).x()-hit.x()),hit.h(),hit.tip(),hit.action(),hit.gesture(),hit.sound(),hit.icon()));}
    }
    private static List<Map.Entry<String,Integer>> summaryTypes(Card card){return card.panel()==null?List.of():!card.panel().templateSummaries().isEmpty()?card.panel().templateSummaries().stream().limit(11).map(t->Map.entry(t.icon(),t.count())).toList():card.panel().divisionTypes().entrySet().stream().sorted(Map.Entry.<String,Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey())).limit(11).toList();}
    private static String leaderTooltip(Card card){
        var panel=card.panel();if(panel==null||panel.leaderEnRouteDays()==null||panel.leaderEnRouteDays()==0)return card.detail();
        return UiCommandLabels.text(panel.leaderEnRouteDays()==1?"UNITLEADER_IS_EN_ROUTE_SINGULAR":"UNITLEADER_IS_EN_ROUTE","").replace("$NAME|H$","§H"+card.leader()+"§!").replace("$DAYS|H$","§H"+panel.leaderEnRouteDays()+"§!")+"\n\n"+card.detail();
    }
    private static void armyHeadquarters(GuiGraphicsExtractor g,List<Hit> out,Card card,int extra){
        stretched(g,source("army_hq_bg"),4,105,100,53,extra);
        var hq=card.panel()==null?null:card.panel().headquarters();boolean absent=hq==null?card.panel()!=null&&card.panel().commander().isEmpty():hq.state().equals("NO_COMMANDER");
        String text=hq==null?(absent?UiCommandLabels.text("DEPLOY_HQ_BUTTON_NO_COMMANDER",""):""):hq.text(),cost=absent||hq==null||hq.cost()==null?"":java.math.BigDecimal.valueOf(hq.cost()).stripTrailingZeros().toPlainString();
        var label=Tooltips.officerText(hq==null?UiCommandLabels.text("DEPLOY_HQ_BUTTON_LABEL",""):hq.label()).copy().withStyle(net.minecraft.ChatFormatting.BOLD);var name=Tooltips.officerText(text);
        float nameWidth=sourceWidth(g,name),costWidth=sourceWidth(g,Tooltips.officerText(cost)),content=168+nameWidth+(cost.isEmpty()?0:28+costWidth);
        int width=absent?310:Math.clamp((int)Math.ceil(content)+8,310,391+extra),x=Math.clamp(Math.round(208+(extra-width)/2f),10,401+extra-width);String frame=source("deploy_hq_button").replace("frame_0","frame_1");
        if(absent)UiAssets.drawGrayscale(g,frame,x,111,310,42);else stretched(g,frame,x,111,110,8,width-310);
        sourceLabel(g,label,x,107,110,42,UiMenuStyle.TEXT,0);
        if(absent)sourceLabel(g,name.copy().withStyle(net.minecraft.ChatFormatting.BOLD),x+92,107,220,42,0xffdf4545,0);
        else if(hq!=null){
            UiAssets.draw(g,armyUnitIcon("unit_hud/infantry"),x+Math.round((223+sourceWidth(g,label)/2)/2)-39,107,76,42);
            float right=x+Math.max(286,content),limit=x+width-8;if(right>limit)right=limit;
            sourceLabel(g,name,x+168,107,cost.isEmpty()?limit-x-168:right-costWidth-28-x-168,42,UiMenuStyle.TEXT,-1);
            if(!cost.isEmpty()){int color=Boolean.FALSE.equals(hq.affordable())?0xffdf4545:UiMenuStyle.TEXT;sourceLabel(g,cost,right-costWidth,107,costWidth,42,color,-1);UiAssets.drawTinted(g,"hud/command_power",Math.round(right-costWidth)-22,117,22,22,color==UiMenuStyle.TEXT?0xffffffff:color);}
        }
        java.util.function.BiConsumer<Integer,Boolean> gesture=absent?(button,twice)->{if(button==InputConstants.MOUSE_BUTTON_LEFT)CommanderHud.open(new Open(Mode.ASSIGN_ARMY,card.id()));}:hq==null||!hq.state().equals("READY")?null:(button,twice)->{
            if(button==InputConstants.MOUSE_BUTTON_LEFT&&shift())CommanderOrders.send("ARMY/DEPLOY_HQ",List.of(card.id()),List.of());
            else if(button==InputConstants.MOUSE_BUTTON_LEFT||button==InputConstants.MOUSE_BUTTON_RIGHT){var screen=new dev.hoi.client.screen.army.ArmyHeadquarters(Minecraft.getInstance().gui.screen());dev.hoi.client.screen.dialog.DialogCoordinator.setContent(screen);screen.open();}
        };
        out.add(new Hit(x,111,width,35,hq==null?(absent?text:"육군 사령부 배치 정보를 기다리고 있습니다."):hq.tooltip(),()->{},gesture,"ui.click","deploy_hq_button"));
        var withdraw=card.panel()==null?null:card.panel().controls().stream().filter(c->c.id().equals("HQ_WITHDRAW")).findFirst().orElse(null);
        if(withdraw!=null){UiAssets.draw(g,source("nv_btn_delete"),401+extra,110,31,31);out.add(new Hit(401+extra,110,31,31,withdraw.tooltip(),()->CommanderOrders.send("ARMY/WITHDRAW_HQ",List.of(card.id()),List.of()),null,"ui.disband","hq_withdraw"));}
    }
    private static void templateButton(GuiGraphicsExtractor g,List<Hit> out,int x,int y){
        var selection=selectedDivisions();String tip=UiCommandLabels.text("CHANGE_TEMPLATE_UNIT","");
        String block=selectedDivisionRows().stream().filter(m->m.data()!=null).map(m->m.data().templateBlock()).filter(s->!s.isEmpty()).findFirst().orElse("");
        if(selection.isEmpty()||!block.isEmpty()){UiAssets.drawGrayscale(g,source("change_template_button"),x,y,31,31);out.add(new Hit(x,y,31,31,block.isEmpty()?tip:block,()->{},null,"","change_template_button"));return;}
        nativeButton(g,out,"change_template_button",x,y,31,31,tip,()->CommanderHud.open(new Open(Mode.ARMY_TOOLBAR,"DIVISIONS_TEMPLATE",selection)));
    }
    private static void disbandButton(GuiGraphicsExtractor g,List<Hit> out,int x,int y){
        var selection=selectedDivisions();String tip=UiCommandLabels.text("DISBAND_ALL_UNIT","");
        if(selection.isEmpty()){UiAssets.drawGrayscale(g,source("nv_btn_delete"),x,y,31,31);out.add(new Hit(x,y,31,31,tip,()->{},null,"","nv_btn_delete"));return;}
        UiAssets.draw(g,source("nv_btn_delete"),x,y,31,31);out.add(new Hit(x,y,31,31,tip,()->CommanderHud.open(new Open(Mode.ARMY_TOOLBAR,"DIVISIONS_DISBAND",selection)),null,"ui.disband","nv_btn_delete"));
    }
    private static void armyColumns(GuiGraphicsExtractor g,int y,int extra,int arrows){
        int[] edges={8,27,46,103,129,149,179,341,365,396};
        for(int n=0;n<edges.length-1;n++){int left=edges[n]+(n>=7?extra:0),width=edges[n+1]+(n>=6?extra:0)-left;UiAssets.nineSlice(g,source("tiling_sort_button_thin"),left,y,width,21,2,1);if(n<arrows)UiAssets.draw(g,source("division_list_column_button").replace("frame_0","frame_"+(n==0?2:0)),left+(width-19)/2,y,19,21);}
    }
    private static void divisionActions(GuiGraphicsExtractor g,List<Hit> out,int x,int y){
        UiAssets.drawGrayscale(g,source("consolidate"),x+230,y,31,31);out.add(new Hit(x+230,y,31,31,UiCommandLabels.text("CONSOLIDATE_NOT_POSSIBLE","")+"\n\n"+UiCommandLabels.text("CONSOLIDATE_NOT_POSSIBLE_TOOLTIP","")+"\n\n"+UiCommandLabels.text(selectedDivisions().size()<2?"CONSOLIDATE_NOT_POSSIBLE_NOT_MULTIPLE_UNITS":"CONSOLIDATE_NOT_POSSIBLE_FOR_SOME_UNITS",""),()->{},null,""));
        {
            var unitIds=new HashSet<>(selectedDivisions());var rows=current.cards().stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).filter(m->unitIds.contains("unit/"+m.id())).toList();var states=rows.stream().filter(m->m.data()!=null&&m.data().strategic()!=null).map(m->m.data().strategic()).distinct().toList();boolean known=rows.stream().map(Member::id).distinct().count()==unitIds.size()&&rows.stream().allMatch(m->m.data()!=null&&m.data().strategic()!=null);Boolean state=known&&states.size()==1?states.getFirst():null;
            String title=state==null?"전략적 재배치 모드 선택":UiCommandLabels.text(state?"SWITCH_STRATEGIC_REDEPLOYMENT_MODE_OFF":"SWITCH_STRATEGIC_REDEPLOYMENT_MODE_ON","");String tip=title+"\n\n"+UiCommandLabels.text("SWITCH_STRATEGIC_REDEPLOYMENT_MODE_DETAILED","")+"\n"+UiCommandLabels.text("SWITCH_STRATEGIC_REDEPLOYMENT_MODE_DETAILED_2","");
            if(state!=null){String key=state?"strategic_on":"strategic_off";tip=current.cards().stream().filter(c->c.panel()!=null&&c.panel().members().stream().anyMatch(m->unitIds.contains("unit/"+m.id()))).map(c->panelTooltip(c.panel(),key)).filter(t->!t.isEmpty()).distinct().collect(java.util.stream.Collectors.joining("\n\n"));}
            UiAssets.draw(g,source("redeployment_type_icon").replace("frame_0",Boolean.TRUE.equals(state)?"frame_1":"frame_0"),x+202,y,31,31);out.add(new Hit(x+202,y,31,31,tip,()->landSettings("STRATEGIC_UNITS"),null,"ui.click","division_strategic"));
        }
        nativeButton(g,out,"select_half",x+329,y,31,31,UiCommandLabels.text("SELECT_HALF_DIVISIONS","절반 선택"),()->{var ids=selectedDivisions();if(ids.size()>1){String context=templateCard.isEmpty()&&selected.size()==1?selected.iterator().next():templateCard;CommanderUnitHud.selectDivisions(ids.subList(0,(ids.size()+1)/2).stream().map(id->id.substring(5)).toList(),false);templateCard=context;dragArmySelection=context.isEmpty();}});
        nativeButton(g,out,"hold",x+357,y,31,31,UiCommandLabels.text("HALT_UNIT","선택한 모든 부대 정지"),CommanderPanels::haltSelected);
    }
    private static void armyList(GuiGraphicsExtractor g,List<Hit> out,int top,int extra,List<Member> rows,int space,String description){
        boolean army=description==null;var font=Minecraft.getInstance().font;float unit=sourceUnit(g);int textWidth=Math.round(370*unit);
        int footer=army||description.isEmpty()?0:50+18*Math.max(0,Tooltips.split(font,Tooltips.officerText(description),Math.max(1,(int)(textWidth/UiText.scale(font)))).size()-2);
        int count=Math.max(1,(space-footer)/33);if(!army&&rows.stream().anyMatch(m->m.data()!=null&&m.data().attachedArmy().isEmpty()))count=Math.min(11,count);
        scroll=Math.clamp(scroll,0,Math.max(0,rows.size()-count));int shown=Math.min(count,rows.size()),height=70+33*shown+footer,back=army?2:top;
        var texture=net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+source("tiled_window_1b_thin_border")+".png");
        for(var row:sourceTiles(top+height-back))for(var column:sourceTiles(420+extra))g.blit(texture,column[0],back+row[0],column[0]+column[2],back+row[0]+row[2],column[1]/190f,(column[1]+column[2])/190f,row[1]/190f,(row[1]+row[2])/190f);
        UiAssets.nineSlice(g,source("unit_list_header"),7,top+7,410+extra,35,4,1);
        disbandButton(g,out,9,top+7);templateButton(g,out,37,top+7);
        sourceLabel(g,army?UiCommandLabels.text("UNITS_VIEW_SELECTED_DIVISIONS_COUNT","$DIV|G$개 사단 선택됨").replace("$DIV|G$","§G"+selectedDivisions().size()+"§!"):UiCommandLabels.text("UNITS_VIEW_DIVISIONS_COUNT","").replace("$DIV|G$","§G"+rows.size()+"§!"),73,top+14,126+extra,18,UiMenuStyle.TEXT,-1);
        divisionActions(g,out,extra,top+7);
        var selection=selectedDivisionRows();String weight=!selection.isEmpty()&&selection.size()==selectedDivisions().size()&&selection.stream().allMatch(m->m.data()!=null&&m.data().transportWeight()!=null)?transportWeight(selection):"0";
        UiAssets.draw(g,source("generic_mini_bg"),260+extra,top+11,69,25);UiAssets.draw(g,source("topbar_convoys"),265+extra,top+15,24,23);sourceLabel(g,weight,275+extra,top+11,62,25,UiMenuStyle.TEXT,0);out.add(new Hit(260+extra,top+11,69,25,UiCommandLabels.text("TRANSPORT_WEIGHT_DESC",""),()->{},null,""));
        if(army)nativeButton(g,out,"uv_btn_unassign",385+extra,top+7,31,31,UiCommandLabels.text(selectedDivisions().size()==1?"CONFIRMUNASSIGNUNIT":"CONFIRMUNASSIGNUNITS",""),()->landSettings("UNASSIGN_UNITS"));
        else nativeButton(g,out,"nv_btn_close",385+extra,top+7,31,31,UiCommandLabels.text("CLOSE","닫기"),CommanderPanels::close);
        armyColumns(g,top+38,extra,army?9:8);
        for(int n=0;n<shown;n++)armyMember(g,out,rows.get(scroll+n),top+60+33*n,extra);
        armyScrollbar(g,SOURCE,out,399+extra,top+60,18,33*count,rows.size(),count,3);
        if(footer>0){int y=top+62+33*shown;UiAssets.nineSlice(g,source("unitlist_unassigned_bg"),5,y,396+extra,footer+4,4,1);sourceScaled(g,18,y+4,()->wrappedLabel(g,description,0,0,textWidth,Math.round((footer-5)*unit),false));}
        out.add(new Hit(0,top,420+extra,height,"",()->{},null,""));
    }
    private static void armySelection(GuiGraphicsExtractor g,List<Hit> out,int bottom){
        var rows=selectedDivisionRows();String description=!rows.isEmpty()&&rows.stream().allMatch(m->m.data()!=null&&m.data().attachedArmy().isEmpty())?UiCommandLabels.text("UNASSIGNED_UNIT_DESCRIPTION",""):"";
        sourcePanel(g,out,bottom,(local,limit)->armyList(g,local,1,0,rows,limit-71,description));
    }
    private static String expandedForce(){var chosen=dragNavySelection||!specificForces||selectedForces.size()!=1||current==null||current.branch()!=Mode.NAVY_HQ||selected.size()!=1?List.<String>of():navalSelection();return chosen.size()==1?chosen.getFirst():"";}
    private static int ships(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,Member member,int x,int y,int w,int bottom){
        var rows=CommanderShipRows.rows(member.id());float top=y+u.length(CommanderShipRows.TOP),pitch=u.length(CommanderShipRows.PITCH);
        int count=Math.max(1,(int)((Math.min(g.guiHeight(),bottom)-top)/pitch));scroll=Math.clamp(scroll,0,Math.max(0,rows.size()-count));
        for(int n=0;n<Math.min(count,rows.size()-scroll);n++)CommanderShipRows.draw(g,u,out,member,rows.get(scroll+n),x,top+pitch*n,fleetColor(fleetFor(member)),()->selectForce(member.id()));
        int height=(int)Math.ceil(top+pitch*Math.min(count,rows.size()))-y;
        armyScrollbar(g,u,out,x+w,Math.round(top),u.size(9),Math.round(pitch*count),rows.size(),count);
        return Math.max(u.size(62),height);
    }
    private static void navyStack(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,List<Card> chosen,int bottom) {
        var selection=navalSelection();var rows=chosen.stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).filter(m->selection.contains(m.id())).toList();
        if(rows.isEmpty())return;
        int x=u.size(3),y=HudMenuBar.height(g.guiWidth())+u.size(2),w=u.size(246.5),top=y;
        navalTools(g,u,out,x,y,w);y+=u.size(22);
        int row=u.size(62),count=Math.max(1,(bottom-y)/row);scroll=Math.clamp(scroll,0,Math.max(0,rows.size()-count));int listTop=y;
        for(var member:rows.subList(scroll,Math.min(rows.size(),scroll+count))){member(g,u,out,member,x,y,w,row,"task_force_bg");y+=row;}
        armyScrollbar(g,u,out,x+w-u.size(8),listTop,u.size(8),y-listTop,rows.size(),count);out.add(new Hit(x,top,w,Math.max(1,y-top),"",()->{},null,""));
    }
    static void closeCard(Card card){if(current!=null&&current.branch()==Mode.ARMY&&card.role()==Mode.ARMY_GROUP&&!selected.contains(card.id())&&!dragArmySelection){current.cards().stream().filter(c->c.role()==Mode.ASSIGN_ARMY&&c.panel()!=null&&c.panel().parent().equals(card.id())&&selected.contains(c.id())).toList().forEach(CommanderPanels::closeCard);return;}if(dragArmySelection&&current!=null&&current.branch()==Mode.ARMY){var ids=new HashSet<String>();for(var army:current.cards())if(army.role()==Mode.ASSIGN_ARMY&&army.panel()!=null&&(army.id().equals(card.id())||card.role()==Mode.ARMY_GROUP&&army.panel().parent().equals(card.id()))&&army.panel().divisionIds()!=null)ids.addAll(army.panel().divisionIds());CommanderUnitHud.removeDivisions(ids);mapSelectionChanged(true);scroll=0;CommanderOrders.selectionScopeChanged();return;}if(templateCard.equals(card.id())){templateCard="";hits=List.of();}if(!selected.remove(card.id()))return;if(card.panel()!=null)card.panel().members().forEach(member->selectedForces.remove(member.id()));if(current!=null&&current.branch()==Mode.ARMY){fullArmyCards.remove(card.id());retainManualArmySelection();syncArmySelection();}scroll=0;hits=List.of();CommanderOrders.selectionChanged();CommanderOrders.selectionScopeChanged();}
    private static void navyHeader(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,Card card,int x,int y,int w,int h){
        background(g,"fleet_bg",x,y,w,h);if(selected.contains(card.id())){g.pose().pushMatrix();g.pose().translate(x-u.size(1),y-u.size(1));g.pose().scale(u.scale()*.5f);UiAssets.draw(g,source("fleet_bg_hl"),0,0,497,170);g.pose().popMatrix();}UiAssets.drawTinted(g,CommanderInsigniaWindow.shield(card),x+u.size(3),y+u.size(3),u.size(16.5),u.size(16),fleetColor(card));int[] band=line(y+h*19f/166,u.size(11.5)),pill=line(y+h*18.5f/166,u.size(11.5));label(g,card.name(),x+u.size(30),band[0],u.size(113),band[1],UiMenuStyle.TEXT);label(g,CommanderHud.countLabel(card),x+u.size(160),pill[0],u.size(45),pill[1],UiMenuStyle.TEXT);
        button(g,out,"×","nv_btn_close",x+u.size(227),y+u.size(2.5),u.size(13.5),u.size(13.5),UiCommandLabels.text("CLOSE","닫기"),()->closeCard(card));
        var panel=card.panel();String portrait=card.portrait().equals("politics/empty/leader")?"commander/hud/army_unknown/frame_0":card.portrait();int px=x+u.size(1),py=y+u.size(25.5),pw=u.size(30),ph=u.size(41.5);g.pose().pushMatrix();g.pose().translate(px,py);g.pose().scale(u.scale()*.195f);UiAssets.drawContent(g,portrait,0,0,156,210);g.pose().popMatrix();g.pose().pushMatrix();g.pose().translate(x-u.size(1),y+u.size(22));g.pose().scale(u.scale()*.5f);UiAssets.draw(g,source("naval_unit_leader_frame"),0,0,69,95);g.pose().popMatrix();
        String assign=UiCommandLabels.text("CLICK_TO_ASSIGN","");out.add(new Hit(px,py,pw,ph,panel==null||panel.commander().isEmpty()?assign:leaderTooltip(card),()->CommanderHud.open(new Open(Mode.NAVY_FLEET,card.id())),null,"ui.click","navy_portrait"));
        if(panel==null)return;
        button(g,out,UiCommandLabels.text("SELECT_ALL","모두 선택"),"select_all_armylist_btn",x+u.size(177),y+u.size(71),u.size(65),u.size(12),UiCommandLabels.text("SELECT_ALL","모두 선택"),()->selectFleetForces(card));label(g,UiCommandLabels.text("SELECT_ALL","모두 선택"),x+u.size(177),y+u.size(71),u.size(65),u.size(12),UiMenuStyle.TEXT);
        if(panel.leader()!=null){var leader=panel.leader();leftLabel(g,leader.role(),x+u.size(37.5),y+u.size(25),u.size(57),u.size(9),UiMenuStyle.TEXT);leftLabel(g,card.leader(),x+u.size(37.5),y+u.size(33),u.size(57),u.size(9),UiMenuStyle.TEXT);
            int lineY=y+u.size(23);float statsTop=lineY-u.length(.5);
            var statsTexture=net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+source("fleet_bg")+".png");g.blit(statsTexture,x+u.size(96.5),lineY,x+u.size(148.5),y+u.size(44),300/493f,404/493f,46/166f,88/166f);g.pose().pushMatrix();g.pose().translate(x+u.size(96.5),statsTop);g.blit(statsTexture,0,0,u.size(48),u.size(17),226/493f,296/493f,47/166f,82/166f);g.pose().popMatrix();leaderSkill(g,u,leader.skill(),x+u.size(96.5),statsTop);
            for(int n=0;n<4;n++){int sx=x+u.size(106+n*9);g.pose().pushMatrix();g.pose().translate(sx,statsTop);g.pose().scale(u.scale()*.5f);UiAssets.draw(g,source("trait_"+List.of("attack","defense","maneuvering","coordination").get(n)),0,0,27,25);g.pose().popMatrix();leaderAbility(g,u,leader.abilities().get(n),sx+u.length(6.75),statsTop+u.length(12));out.add(new Hit(sx,(int)Math.floor(statsTop),u.size(9),u.size(20),leader.abilityTooltips().size()>n?leader.abilityTooltips().get(n):card.detail(),()->{},null,"","navy_ability"));}
            int count=leader.traitDetails().size();float tx=x+u.length(148.5),ty=lineY+u.length(2.5),tw=u.length(11.5),pixel=(float)Minecraft.getInstance().getWindow().getGuiScale(),step=count<2?0:Math.min(u.length(7.5),(u.length(57)-tw)/(count-1));step=(float)Math.floor(step*pixel)/pixel;
            for(int n=0;n<count;n++){var trait=leader.traitDetails().get(n);float left=tx+n*step;int hitLeft=(int)Math.ceil(left),right=(int)Math.ceil(n+1<count?tx+(n+1)*step:left+tw);g.pose().pushMatrix();g.pose().translate(left,ty);g.pose().scale(u.scale()*.5f);UiAssets.drawTinted(g,trait.icon(),0,0,23,33,Boolean.FALSE.equals(trait.active())?0xffbf5050:0xffffffff);g.pose().popMatrix();out.add(new Hit(hitLeft,(int)Math.ceil(ty),Math.max(1,right-hitLeft),u.size(16.5),trait.tooltip(),()->CommanderHud.open(new Open(Mode.COMMANDER_TRAITS,"navy/"+panel.commander())),null,"ui.click","navy_trait"));}
        }else{leftLabel(g,commanderName(card),x+u.size(37.5),y+u.size(25),u.size(70),u.size(19),0xffe15b5b);wrappedLabel(g,assign,px,py,pw,ph,true);}
        for(var control:panel.controls())if(Set.of("LEADER_TRAITS","LEADER_ADVISOR").contains(control.id())){boolean traits=control.id().equals("LEADER_TRAITS");int cx=x+u.size(traits?1:16),cy=y+u.size(57),cw=u.size(traits?(control.icon().contains("available_trait")?11:12):14),ch=u.size(traits?12.5:14);UiAssets.drawLeaderControl(g,control.icon(),cx,cy,cw,ch,control.enabled());out.add(0,new Hit(cx,cy,cw,ch,traits?UiCommandLabels.text("OPEN_LEADER_DETAILS",""):control.tooltip(),()->{if(control.enabled())CommanderHud.open(control.request());},null,"ui.click",traits?"navy_leader_details":"navy_leader_advisor"));}
        var fleet=panel.fleet();int hullIndex=0,bx=x+u.size(37.5);
        for(var entry:orderedHulls(fleetComposition(card))){bx=x+u.size(37.5+hullIndex++*23);String icon=entry.getKey();navalHullBars(g,u,bx+u.size(3.5),y+u.size(49.5),fleet==null?null:fleet.hullStrength().get(icon),fleet==null?null:fleet.hullOrganization().get(icon),fleet==null?null:fleet.hullAir().get(icon));UiAssets.draw(g,navalHullIcon(icon),bx+u.size(3.5),y+u.size(53.5),u.size(15),u.size(6));label(g,entry.getValue().toString(),bx+u.size(17),y+u.size(48.5),u.size(8),u.size(9),UiMenuStyle.TEXT);String tip=fleet==null?hullTooltip(icon,entry.getValue()):fleet.hullTooltips().getOrDefault(icon,hullTooltip(icon,entry.getValue()));out.add(new Hit(bx,y+u.size(45),u.size(23),u.size(20),tip,()->CommanderHud.open(new Open(Mode.NAVAL_TASK_FORCES,card.id())),null,"ui.click","naval_hull"));bx+=u.size(23);}
        UiAssets.draw(g,source("fuel_extended_strip"),x+u.size(227.5),y+u.size(37.5),u.size(10),u.size(13));UiAssets.draw(g,source("mapicon_air_base").replace("frame_0","frame_1"),x+u.size(226.5),y+u.size(52.5),u.size(13),u.size(13));
        var insignia=panel.controls().stream().filter(c->c.id().equals("FLEET_INSIGNIA")).findFirst().orElse(null);int ix=x+u.size(242.5),iy=y+u.size(22.5),size=u.size(5.5),stripeHeight=u.size(42.5);g.enableScissor(ix,iy,ix+size,iy+stripeHeight);UiAssets.drawTinted(g,source("group_marker3"),ix-u.size(16.5),iy,u.size(22),u.size(44),fleetColor(card));g.disableScissor();
        if(insignia!=null){out.add(0,new Hit(x+u.size(3),y+u.size(3),u.size(16.5),u.size(16),insignia.tooltip(),()->{if(insignia.enabled())CommanderInsigniaWindow.open(card);},null,"ui.click","naval_insignia_shield"));out.add(new Hit(ix,iy,size,stripeHeight,"",()->{if(insignia.enabled())CommanderInsigniaWindow.open(card);},null,"ui.click","naval_insignia"));}
        if(fleet!=null){leftLabel(g,fleet.activeRegionsText(),x+u.size(8),y+u.size(70),u.size(86),u.size(11.5),UiMenuStyle.TEXT);UiAssets.draw(g,source("naval_automation_base"),x+u.size(100),y+u.size(67.5),u.size(15),u.size(15));out.add(new Hit(x+u.size(100),y+u.size(67.5),u.size(15),u.size(15),fleet.automateTooltip(),()->{},null,"","naval_automate"));UiAssets.draw(g,source("naval_deploy_button"),x+u.size(115),y+u.size(67.5),u.size(60),u.size(15));UiAssets.draw(g,source("deploy_port_fleet_icons"),x+u.size(115),y+u.size(67),u.size(15),u.size(15));leftLabel(g,fleet.homeBase(),x+u.size(130),y+u.size(70),u.size(45),u.size(12.5),UiMenuStyle.TEXT);out.add(new Hit(x+u.size(115),y+u.size(67.5),u.size(60),u.size(15),fleet.homeBaseTooltip(),()->{},null,"","naval_home_base"));}
    }
    private static void selectWing(Member member){airCardSelection=false;if(current.branch()==Mode.AIR)selected.clear();if(shift()){var keys=CommanderUnitHud.selectedKeys();current.wings().stream().filter(wing->keys.contains(wing.selectionKey())).map(Member::id).forEach(selectedWings::add);}CommanderUnitHud.clearSelection();if(!shift())selectedWings.clear();if(!selectedWings.remove(member.id()))selectedWings.add(member.id());wingList=true;scroll=0;hits=List.of();postureMenu=false;proximityMenu=false;cohesionMenu=false;CommanderOrders.selectionChanged();}
    private static void deselectWing(String id){showWings(current.wings().stream().filter(CommanderPanels::wingSelected).filter(member->!member.id().equals(id)).map(Member::id).toList());}
    private static void airMember(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,Member member,int x,int y,int w,int h){
        var data=member.data().air();var wing=data.wing();background(g,"av_wing_entry_bg",x,y,w,h);if(selectedWings.contains(member.id()))UiAssets.draw(g,source("av_wing_entry_bg").replace("frame_0","frame_1"),x,y,w,h);
        String detail="§e"+member.name()+"§r\n"+member.detail();
        if(wing.carrier())out.add(new Hit(x+u.size(29),y+u.size(9.5),u.size(9),u.size(8),memberTooltip(member,"carrier"),()->CommanderAirWingHud.open(member.id()),null,"ui.click","airwing_carrier_icon"));
        button(g,out,"","unitlist_unitinfo_button",x+u.size(5.5),y+u.size(3.5),u.size(31),u.size(15),memberTooltip(member,"picture"),()->CommanderAirWingHud.open(member.id()));if(!UiAssets.drawContent(g,wing.equipmentIcon(),x+u.size(8),y+u.size(6),u.size(26),u.size(12)))UiAssets.drawContent(g,member.icon(),x+u.size(8),y+u.size(6),u.size(26),u.size(12));
        if(wing.carrier())UiAssets.draw(g,source("airwing_carrier_icon"),x+u.size(29),y+u.size(9.5),u.size(9),u.size(8));if(member.strength()>=0)nativeBar(g,"repair_hp",x+u.size(3),y+u.size(3),u.size(2),h-u.size(6),member.strength(),true);
        if(member.data().experienceLevel()!=null)UiAssets.draw(g,source("unit_level").replace("frame_0","frame_"+member.data().experienceLevel()),x+u.size(42.5),y+u.size(5),u.size(13.5),u.size(13.5));if(member.data().experienceProgress()!=null)nativeBar(g,"unit_xp_bar",x+u.size(56.5),y+u.size(3.5),u.size(1),u.size(15),member.data().experienceProgress(),true);
        UiAssets.draw(g,source("wing_reinforce_small_btn"),x+u.size(59),y+u.size(3.5),u.size(26),u.size(15));label(g,Integer.toString(member.data().quantity()),x+u.size(59),y+u.size(1.5),u.size(17.5),u.size(10),UiMenuStyle.TEXT);label(g,Integer.toString(wing.target()),x+u.size(59),y+u.size(11.5),u.size(17.5),u.size(10),UiMenuStyle.TEXT);
        current.theaters().stream().filter(theater->theater.wings().contains(member.id())).findFirst().ifPresent(theater->{int frame=List.of("LOW","NORMAL","HIGH").indexOf(theater.priority())+1;if(frame>0)UiAssets.draw(g,source("deploy_priority").replace("frame_0","frame_"+frame),x+u.size(77.5),y+u.size(3),u.size(6.5),u.size(6.5));});
        if(wing.efficiency()!=null){int frame=Math.min(2,(int)(wing.efficiency()*3));UiAssets.draw(g,source("air_mission_efficiency_strip").replace("frame_0","frame_"+frame),x+u.size(103),y+u.size(5),u.size(12),u.size(13));out.add(new Hit(x+u.size(103),y+u.size(5),u.size(12),u.size(13),member.detail(),()->{},null,"","air_mission_efficiency"));}
        String policy=airPolicyTooltip(member);int px=x+u.size(76.5),py=y+u.size(10.5),ps=u.size(11);airPolicyIcon(g,data.reinforcementPolicy(),px,py,ps,ps);out.add(new Hit(px,py,ps,ps,member.name()+"\n"+policy,()->CommanderHud.open(new Open(Mode.AIR_REINFORCEMENT,"policy",List.of(member.id()))),null,"ui.click","wing_prio_strip"));
        nativeButton(g,out,"ace_none",x+u.size(82.5),y-u.size(1.5),u.size(21),u.size(23),member.detail()+"\n\n"+UiCommandLabels.text("ACE_PILOT_ASSIGN_ACE","에이스 선택"),()->CommanderHud.open(new Open(Mode.AIR_REINFORCEMENT,"aces",List.of(member.id()))));
        airLabel(g,u,member.name(),x+u.size(116.5),y+u.size(3.5),u.size(60),u.size(9));airLabel(g,u,wing.missionState(),x+u.size(116.5),y+u.size(12),u.size(60),u.size(10));out.add(new Hit(x+u.size(116.5),y+u.size(12),u.size(60),u.size(10),wing.missionStateTooltip().isEmpty()?wing.missionState():wing.missionStateTooltip(),()->selectWing(member),null,"ui.aircraft.select","air_mission_state"));
        for(var mission:AIR)if(mission[0].equals(member.mission())){UiAssets.drawContent(g,"commander/commands/strategicair_mission_types/frame_"+mission[1],x+u.size(170),y+u.size(2.5),u.size(12.5),u.size(8.5));break;}
        button(g,out,"","aggressivness_btn",x+u.size(226.5),y+u.size(3.5),u.size(15.5),u.size(15.5),UiCommandLabels.text("AGGRESSIVE_CLICK_TO","§G클릭§!하여 공격성 변경")+"\n\n공군 공격성 설정은 아직 지원하지 않습니다.",()->{},true);
        String timeKey="AIRWING_MISSION_"+(wing.sortieTime().equals("BOTH")?"DAY_NIGHT":wing.sortieTime());int tx=x+u.size(241.5),ty=y+u.size(3.5),ts=u.size(14.5);button(g,out,"","strategicair_day_night",tx,ty,ts,ts,member.name()+"\n"+UiCommandLabels.text(timeKey,"")+"\n\n클릭: 다음 출격 시간대",()->CommanderOrders.send("AIR_SETTING/SORTIE_NEXT",List.of(member.id(),"sortie/"+wing.sortieTime()),List.of()));UiAssets.drawContent(g,source("strategicair_day_night_icons").replace("frame_0","frame_"+List.of("DAY","NIGHT","BOTH").indexOf(wing.sortieTime())),tx,ty,ts,ts);
        button(g,out,"","nv_btn_close",x+u.size(258),y+u.size(3.5),u.size(14.5),u.size(14.5),UiCommandLabels.text("DESELECT_UNIT","선택 해제"),()->deselectWing(member.id()),false,"air_wing_close/"+member.id());out.add(new Hit(x,y,w,h,detail,()->selectWing(member),null,"ui.aircraft.select"));
    }
    private static void member(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,Member member,int x,int y,int w,int h,String asset) {
        if(member.request().mode()==Mode.AIR_MISSION&&member.data()!=null&&member.data().air()!=null&&member.data().air().wing()!=null){airMember(g,u,out,member,x,y,w,h);return;}
        boolean naval=member.request().mode()==Mode.NAVAL_MISSION;
        background(g,asset,x,y,w,h);if(member.request().mode()==Mode.NAVAL_MISSION&&selectedForces.contains(member.id()))UiAssets.draw(g,source("task_force_bg_hl"),x,y,w,h);if(member.request().mode()==Mode.AIR_MISSION&&selectedWings.contains(member.id()))UiAssets.draw(g,source(asset).replace("frame_0","frame_1"),x,y,w,h);if(naval)UiAssets.drawTinted(g,member.icon(),x+u.size(4),y+u.size(2),u.size(16.5),u.size(16),fleetColor(fleetFor(member)));else UiAssets.drawContent(g,member.icon(),x+u.size(6),y+u.size(2),u.size(24),Math.min(h-u.size(4),u.size(24)));
        if(naval){label(g,Integer.toString(shipCount(member)),x+u.size(5),y+u.size(8),u.size(16),u.size(9),UiMenuStyle.TEXT);UiAssets.draw(g,source("task_force_mission_bg"),x+u.size(4),y+u.size(19),u.size(20),u.size(20));String activity=navalActivityIcon(member);UiAssets.draw(g,activity,x+u.size(3.5),y+u.size(21),u.size(21.5),u.size(17));}
        if(!naval&&member.strength()>=0)nativeBar(g,"repair_hp",x+u.size(2),y+u.size(2),u.size(3),h-u.size(4),member.strength(),true);
        boolean air=member.request().mode()==Mode.AIR_MISSION;
        if(naval)leftLabel(g,member.name(),x+u.size(35),y+u.size(4),u.size(139),u.size(11.5),UiMenuStyle.TEXT);else label(g,member.name(),x+u.size(33),y+u.size(1),w-u.size(48),Math.min(h,u.size(air?9:14)),UiMenuStyle.TEXT);
        if(naval){var navy=member.data()==null?null:member.data().navy();navalActivityLabel(g,u,navy==null||navy.activity().isEmpty()?member.status():navy.activity(),x+u.size(30),y+u.size(19),u.size(131),u.size(20),navy!=null&&navy.activityWarning()?0xffe15b5b:UiMenuStyle.TEXT);if(navy!=null)out.add(new Hit(x+u.size(3.5),y+u.size(19),u.size(157),u.size(20),navy.activityTooltip(),()->selectForce(member.id()),null,"ui.fleet.select","naval_activity"));}else if(h>u.size(20))label(g,member.status(),x+u.size(33),y+u.size(13),w-u.size(48),u.size(9),0xFFD5CA7D);
        if(member.organization()!=null&&member.request().mode()!=Mode.NAVAL_MISSION)nativeBar(g,"repair_org",x+u.size(30),y+h-u.size(5),u.size(75),u.size(3),member.organization(),false);
        if(naval&&!member.composition().isEmpty()){var navy=member.data()==null?null:member.data().navy();int cx=x+u.size(6);for(var entry:orderedHulls(member.composition())){navalHullBars(g,u,cx,y+h-u.size(23),navy==null?null:navy.hullStrength().get(entry.getKey()),navy==null?null:navy.hullOrganization().get(entry.getKey()),navy==null?null:navy.hullAir().get(entry.getKey()));UiAssets.draw(g,navalHullIcon(entry.getKey()),cx,y+h-u.size(18),u.size(15),u.size(6));label(g,entry.getValue().toString(),cx+u.size(14),y+h-u.size(23),u.size(10),u.size(9),UiMenuStyle.TEXT);UiAssets.draw(g,source("nv_h_divider"),cx+u.size(15),y+h-u.size(14),u.size(8),u.size(1.5));label(g,Integer.toString(hullTarget(member,entry.getKey(),entry.getValue())),cx+u.size(14),y+h-u.size(12),u.size(10),u.size(9),UiMenuStyle.TEXT);out.add(new Hit(cx,y+h-u.size(23),u.size(23),u.size(23),hullTooltip(entry.getKey(),entry.getValue()),()->selectForce(member.id()),null,"ui.fleet.select","naval_hull"));cx+=u.size(23);}}
        if(!naval&&!member.composition().isEmpty()){int cx=x+u.size(6);for(var entry:new TreeMap<>(member.composition()).entrySet()){UiAssets.draw(g,entry.getKey(),cx,y+h-u.size(21),u.size(18),u.size(9));label(g,entry.getValue().toString(),cx,y+h-u.size(12),u.size(18),u.size(9),UiMenuStyle.TEXT);out.add(new Hit(cx,y+h-u.size(21),u.size(18),u.size(18),hullTooltip(entry.getKey(),entry.getValue()),()->{if(member.request().mode()==Mode.AIR_MISSION)selectWing(member);else selectForce(member.id());},null,dev.hoi.client.audio.AudioUiSounds.selection(member.request().mode())));cx+=u.size(23);}}
        if(air&&member.data()!=null&&!member.data().attachedArmy().isEmpty()){
            int ax=x+w-u.size(17),ay=y+u.size(3);UiAssets.draw(g,source("theatre_army_shield"),ax,ay,u.size(13.2),u.size(12.8));out.add(new Hit(ax,ay,u.size(15.5),u.size(15.5),dev.hoi.protocol.ProtocolTooltip.delayed(UiCommandLabels.text("ATTACHED_AIR_WING_DESC",""),"\n",UiCommandLabels.text("ATTACHED_AIR_WING_DELAYED_DESC","")),()->{},(button,twice)->{if(button==InputConstants.MOUSE_BUTTON_LEFT){selectedWings.clear();wingList=false;CommanderUnitHud.clearSelection();select(member.data().attachedArmy(),false);}else if(button==InputConstants.MOUSE_BUTTON_RIGHT)CommanderHud.open(new Open(Mode.AIR_ATTACH,member.id(),List.of("action/detach")));},"ui.click"));
        }
        if(member.request().mode()==Mode.NAVAL_MISSION){
            var state=member.data()==null?null:member.data().navy();int dx=x+u.size(162.5),dy=y+u.size(25.5);UiAssets.draw(g,source("naval_dominance_support_strip"),dx,dy,u.size(12),u.size(7));out.add(new Hit(dx,dy,u.size(12),u.size(7),state==null?"":state.dominanceTooltip(),()->{},null,"","naval_dominance"));int fuelX=x+u.size(177.5),fuelY=y+u.size(23.5);UiAssets.draw(g,source("fuel_extended_strip"),fuelX,fuelY,u.size(10),u.size(13));out.add(new Hit(fuelX,fuelY,u.size(10),u.size(13),CommanderAirBases.fuelTooltip(current.country()),()->{},null,"","naval_fuel"));String[] icons={"nv_btn_repair_priority","nv_btn_toggle_split_for_repair","nv_btn_aggressiveness_small","nv_btn_composition_editor"},keys={"NAVY_REPAIR_POLICY_DESC","NAVY_REPAIR_POLICY_SPLIT_DESC","SHIP_ENGAGEMENT_BUTTON_AGGRESSIVENESS_GENERAL_DESC","TASK_FORCE_COMPOSITION_EDITOR_DESC"},tabs={"repair","","engagement","composition"};
            for(int n=0;n<icons.length;n++){String tab=tabs[n];int frame=n==1?(state!=null&&Boolean.TRUE.equals(state.autoSplit())?0:1):state==null?0:n==0&&state.repairPolicy()!=null?state.repairPolicy():n==2?List.of("NEVER","LOW","MEDIUM","HIGH","ALWAYS").indexOf(state.engagement()):0;String icon=source(icons[n]).replace("frame_0","frame_"+frame);int bx=x+u.size(n==0?209.5:n==1?194.5:n==2?224.5:225),by=y+u.size(n>=3?40:21.5);if(n<3)UiAssets.draw(g,source("nv_btn_base_partial_toggle"),bx,by,u.size(15.5),u.size(15.5));UiAssets.draw(g,icon,bx,by,u.size(15.5),u.size(15.5));String tip=UiCommandLabels.text(keys[n],List.of("수리 우선순위","자동 분리 수리","교전 규칙","태스크 포스 편성").get(n));if(n==3)tip=dev.hoi.protocol.ProtocolTooltip.delayed(UiCommandLabels.text("OPEN_TASK_FORCE_COMPOSITION_EDITOR",""),"\n",tip);if(state!=null){if(n==0)tip=state.repairPolicy()==null?"수리 우선순위 미설정\n\n"+tip:UiCommandLabels.text("NAVY_REPAIR_POLICY_"+state.repairPolicy(),tip);if(n==2)tip=UiCommandLabels.text("SHIP_ENGAGEMENT_BUTTON_AGGRESSIVENESS_"+(frame+1),state.engagement())+"\n\n"+UiCommandLabels.text("SHIP_ENGAGEMENT_BUTTON_AGGRESSIVENESS_"+(frame+1)+"_DESC","")+"\n\n"+tip;if(n==1){Boolean enabled=state.autoSplit();tip+=(enabled==null?"\n\n미설정":enabled?"\n\n활성화":"\n\n비활성화");}}if(n==0){Integer policy=state==null?null:state.repairPolicy();if(policy!=null){String next=UiCommandLabels.text("NAVY_REPAIR_POLICY_"+((policy+1)%4),"").split("\n",2)[0],previous=UiCommandLabels.text("NAVY_REPAIR_POLICY_"+((policy+3)%4),"").split("\n",2)[0];tip+="\n"+UiCommandLabels.text("NAVY_REPAIR_POLICY_CLICK_TO_CHANGE_TO","").replace("$LEVEL|$",next)+"\n"+UiCommandLabels.text("NAVY_REPAIR_POLICY_RIGHT_CLICK_TO_CHANGE_TO","").replace("$LEVEL|$",previous);}else tip+="\n\n수리 우선순위를 먼저 선택하세요.";out.add(new Hit(bx,by,u.size(15.5),u.size(15.5),tip,()->CommanderOrders.repairPolicy(member.id(),policy,false),(button,twice)->{if(button==InputConstants.MOUSE_BUTTON_LEFT||button==InputConstants.MOUSE_BUTTON_RIGHT)CommanderOrders.repairPolicy(member.id(),policy,button==InputConstants.MOUSE_BUTTON_RIGHT);},"ui.click"));}else if(n==1||n==2){int setting=n;if(state==null)tip+="\n\n태스크 포스 설정을 불러오는 중입니다.";if(n==2)tip+="\n\n클릭: 다음 교전 규칙\n우클릭: 이전 교전 규칙";out.add(new Hit(bx,by,u.size(15.5),u.size(15.5),tip,()->navalSetting(member,setting,false),(button,twice)->{if(button==InputConstants.MOUSE_BUTTON_LEFT||setting==2&&button==InputConstants.MOUSE_BUTTON_RIGHT)navalSetting(member,setting,button==InputConstants.MOUSE_BUTTON_RIGHT);},"ui.click"));}else out.add(new Hit(bx,by,u.size(15.5),u.size(15.5),tip,()->CommanderHud.open(new Open(Mode.NAVAL_SETTINGS,member.id(),tab.isEmpty()?List.of():List.of(tab)))));}
            boolean open=expandedForce().equals(member.id());String choice=UiCommandLabels.text(open?"BACK":"SELECT",open?"뒤로가기":"선택");int choiceX=x+u.size(open?191.5:194.5),choiceWidth=u.size(open?36.5:33.5);
            button(g,out,choice,"nv_btn_select",choiceX,y+u.size(1.5),choiceWidth,u.size(15.5),"",()->{if(open)select(fleetFor(member).id(),false);else selectForce(member.id());},false,"naval_force_select/"+member.id());label(g,choice,choiceX,y+u.size(1.5),choiceWidth,u.size(15.5),UiMenuStyle.TEXT);
            button(g,out,"×","nv_btn_close",x+u.size(227),y+u.size(1.5),u.size(13.5),u.size(13.5),UiCommandLabels.text("DESELECT_UNIT","선택 해제"),()->deselectForce(member.id()),false,"naval_force_close/"+member.id());
            var fleet=current.cards().stream().filter(c->c.panel()!=null&&c.panel().members().stream().anyMatch(m->m.id().equals(member.id()))).findFirst().orElse(null);if(fleet!=null){int fx=x+u.size(178);UiAssets.draw(g,source("army_shield_bg"),fx,y+u.size(2.5),u.size(13.2),u.size(12.8));UiAssets.drawTinted(g,source(state!=null&&state.fleetInsignia()!=null&&state.fleetInsignia()>30?"theatre_army_shield_selected":"theatre_task_force_shield_selected").replace("frame_0","frame_"+(state==null||state.fleetInsignia()==null?3:state.fleetInsignia())),fx,y+u.size(2.5),u.size(13.2),u.size(12.8),0xffd8c97a);label(g,fleetShipCount(fleet)<0?"0":Integer.toString(fleetShipCount(fleet)),fx,y+u.size(8),u.size(13.2),u.size(8),UiMenuStyle.TEXT);}
        }
        out.add(new Hit(x,y,w,h,"§e"+member.name()+"§r\n"+member.detail(),()->{
            if(member.request().mode()==Mode.NAVAL_MISSION)selectForce(member.id());
            else if(member.request().mode()==Mode.AIR_MISSION)selectWing(member);
            else CommanderHud.open(member.request());
        },null,dev.hoi.client.audio.AudioUiSounds.selection(member.request().mode())));
    }
    public static String armyUnitIcon(String icon){return armyUnitIcon(icon,"medium",76);}
    private static String armyUnitIcon(String icon,String size,int width){
        String type=icon.substring(icon.lastIndexOf('/')+1);
        String sprite=switch(type){case "motorized_infantry"->"motorized";case "mechanized_infantry"->"mechanized";case "airborne"->"paratrooper";case "mountaineer"->"mountaineers";case "tank"->"modern_armor";case "light_tank"->"light_armor";case "artillery"->"artillery_brigade";case "self_propelled_artillery"->"modern_sp_artillery_brigade";case "anti_tank"->"anti_tank_brigade";case "air_defense"->"anti_air_brigade";case "self_propelled_air_defense"->"spaa_brigade";case "headquarters"->"bus";case "motorized_rocket_artillery"->"motorized_rocket_brigade";case "motorized_militia"->"mot_militia";case "exoskeleton_infantry"->"exoskeleton_unit";default->type;};
        String asset=source("unit_"+sprite+"_icon_"+size);return UiAssets.imageHeight(asset,width)>0?asset:icon;
    }
    private static void armyMember(GuiGraphicsExtractor g,List<Hit> out,Member member,int y,int extra){
        var data=member.data();java.util.function.BiConsumer<Integer,Boolean> gesture=(button,twice)->divisionGesture(member,button,twice);
        UiAssets.nineSlice(g,source("uv_unit_entry_bg").replace("frame_0",CommanderUnitHud.selectedKeys().contains("unit/"+member.id())?"frame_1":"frame_0"),7,y,390+extra,33,4,1);
        verticalProgress(g,"navieslist_bar_org",10,y+2,6,28,member.organization());
        verticalProgress(g,"navieslist_bar_str",18,y+2,6,28,member.strength()<0?null:member.strength());
        out.add(new Hit(10,y+2,6,28,memberTooltip(member,"organization"),()->{},gesture,"","division_organization"));
        out.add(new Hit(18,y+2,6,28,memberTooltip(member,"strength"),()->{},gesture,"","division_strength"));
        UiAssets.draw(g,source("unitlist_unitinfo_button"),27,y+1,76,31);UiAssets.draw(g,armyUnitIcon(member.icon()),26,y-6,76,42);
        if(data!=null&&!data.orderWarning().isEmpty()){String warning=data.orderWarning().equals("INVALID_ORDERS")?"mapicon_unit_invalid_orders":"mapicon_unit_no_orders";UiAssets.draw(g,source(warning),31,y+4,12,14);out.add(new Hit(31,y+4,12,14,data.orderTooltip(),()->{},null,"","army_order_warning"));}
        out.add(new Hit(27,y+1,76,31,memberTooltip(member,"template"),()->{},(button,twice)->templateGesture(member,button),"","division_template"));
        if(data!=null&&data.experienceLevel()!=null)UiAssets.draw(g,source("unit_level").replace("frame_0","frame_"+data.experienceLevel()),102,y+5,27,27);
        verticalProgress(g,"unit_xp_bar",128,y+2,6,28,data==null?null:data.experienceProgress());
        verticalProgress(g,"unitlist_bar_prepare",136,y+2,6,28,data==null?null:data.planPower());
        int march=switch(data==null?"":data.activity()){case "MOVING","TRANSIT"->0;case "ATTACKING"->1;case "REDEPLOYING"->2;default->-1;};
        if(march>=0){
            UiAssets.draw(g,source("unitlist_movement_icon").replace("frame_0","frame_"+march),153,y+4,22,26);
            String movement=memberTooltip(member,"movement");if(!movement.isEmpty())out.add(new Hit(153,y+4,22,26,movement,()->{},gesture,"","division_movement"));
        }else if(data!=null&&data.entrenchment()!=null&&data.entrenchment()>0){
            UiAssets.draw(g,source("unitlist_dig_in_icon"),154,y+4,22,26);verticalProgress(g,"unitlist_bar_prepare",176,y+2,6,28,data.entrenchmentProgress());
            String key="division_entrenchment/"+member.id();out.add(new Hit(154,y+4,22,26,memberTooltip(member,"entrenchment"),()->{},gesture,"",key));String detail=memberTooltip(member,"entrenchment_detail");if(!detail.isEmpty())detailedTooltips.put(key,detail);
        }
        int climate=acclimatizationFrame(data);if(climate>=0){UiAssets.draw(g,source("unitlist_acclimatization").replace("frame_0","frame_"+climate),145,y+16,12,12);out.add(0,new Hit(145,y+16,12,12,memberTooltip(member,"acclimatization"),()->{},gesture,"","division_acclimatization"));}
        sourceLabel(g,member.name(),185,y,155+extra,33,UiMenuStyle.TEXT,-1);
        UiAssets.drawExact(g,source("fuel_strip"),342+extra,y+6,21.6f,21.6f);out.add(new Hit(342+extra,y+6,22,22,memberTooltip(member,"fuel"),()->{},gesture));
        if(data!=null&&data.attachedArmy().isEmpty())nativeButton(g,out,"nv_btn_close",362+extra,y+1,31,31,UiCommandLabels.text("DESELECT_UNIT","선택 해제"),()->CommanderUnitHud.selectDivisions(selectedDivisionRows().stream().map(Member::id).filter(id->!id.equals(member.id())).toList(),false));
        else{
            int shield=data==null||data.insignia()==null?0:data.insignia();UiAssets.drawTinted(g,CommanderInsigniaWindow.armyShield(shield),364+extra,y+1,33,32,data==null||data.armyColor()==null?0xffffffff:CommanderInsigniaWindow.armyTint(shield,data.armyColor()));
            out.add(new Hit(364+extra,y+1,33,32,UiCommandLabels.text("DIVISION_VIEW_SELECT_ARMY",""),()->{if(data!=null&&current.cards().stream().anyMatch(c->c.role()==Mode.ASSIGN_ARMY&&c.panel()!=null&&c.id().equals(data.attachedArmy())))select(data.attachedArmy(),false);},null,"ui.click","division_army"));
        }
        var combats=data==null?List.<Combat>of():data.combats();
        for(int n=0;n<combats.size();n++){
            var combat=combats.get(n);int x=421+extra+46*n;UiAssets.draw(g,source("land_unit_combat_icon").replace("frame_0",combat.attacking()?"frame_0":"frame_1"),x,y,42,32);
            progress(g,"land_unit_combat_progressbar",x+1,y+25,40,5,combat.progress(),-1,-1);out.add(new Hit(x,y,42,32,combat.tooltip(),()->CommanderBattleHud.show(dev.hoi.protocol.commander.CommanderBattlePayloads.Kind.LAND,combat.battle()),null,"ui.click","division_combat"));
        }
        out.add(new Hit(7,y,390+extra,33,String.join("\n",UiCommandLabels.text("ARMY_LIST_CLICK_SELECT_DIVISION",""),UiCommandLabels.text("ARMY_LIST_RIGHT_CLICK_PAN",""),UiCommandLabels.text("ARMY_LIST_DOUBLE_CLICK_TEMPLATE",""),UiCommandLabels.text("ARMY_LIST_CTRL_CLICK_TOGGLE",""))+"\n\n§Y"+member.name()+"§!\n"+member.detail(),()->{},gesture));
    }
    static java.util.function.Consumer<String> designer=dev.hoi.client.network.NetworkScreens::openDesigner;
    static java.util.function.Consumer<dev.hoi.protocol.menu.MenuTab> menu=dev.hoi.client.HoiClient::openMenu;
    private static void templateGesture(Member member,int button){if(button==InputConstants.MOUSE_BUTTON_RIGHT){designer.accept(member.data().template());return;}if(button!=InputConstants.MOUSE_BUTTON_LEFT)return;if(control()){dev.hoi.client.audio.AudioUiSounds.play("ui.click");menu.accept(dev.hoi.protocol.menu.MenuTab.RECRUITMENT);return;}dev.hoi.client.screen.commander.CommanderDivisionHud.open(member.id());}
    private static void divisionGesture(Member member,int button,boolean twice){if(button==InputConstants.MOUSE_BUTTON_RIGHT){dev.hoi.client.audio.AudioUiSounds.play("ui.click");CommanderHud.open(new Open(Mode.ARMY_TOOLBAR,"FOCUS_UNIT",List.of("unit/"+member.id())));return;}if(button!=InputConstants.MOUSE_BUTTON_LEFT)return;dev.hoi.client.audio.AudioUiSounds.play("ui.division.select");var matching=twice&&member.data()!=null?current.cards().stream().filter(c->c.panel()!=null&&selected.contains(c.id())).flatMap(c->c.panel().members().stream()).filter(m->m.data()!=null&&m.request().mode()==Mode.ARMY_UNITS&&m.data().template().equals(member.data().template())).map(Member::id).distinct().toList():List.of(member.id());String context=templateCard.isEmpty()&&selected.size()==1?selected.iterator().next():templateCard;CommanderUnitHud.selectDivisions(matching,control());templateCard=context;}
    static int acclimatizationFrame(MemberData data){if(data==null)return -1;double cold=data.coldAcclimatization()==null?0:data.coldAcclimatization(),hot=data.hotAcclimatization()==null?0:data.hotAcclimatization();if(cold<=0&&hot<=0)return -1;return (hot>cold?2:0)+(Math.max(cold,hot)>=1?1:0);}
    static void verticalProgress(GuiGraphicsExtractor g,String asset,float x,float y,int w,int h,Double ratio){
        for(boolean fill:List.of(false,true)){
            int extent=!fill?h:ratio==null?0:(int)Math.round(h*Math.clamp(ratio,0,1));if(extent<=0)return;
            g.pose().pushMatrix();g.pose().translate(x,y+h);g.pose().rotate(-(float)Math.PI/2);g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/commander/commands/"+asset+"/"+(fill?"fill":"background")+"/frame_0.png"),0,0,extent,w,0,extent/(float)h,0,1);g.pose().popMatrix();
        }
    }
    private static void nativeBar(GuiGraphicsExtractor g,String asset,int x,int y,int w,int h,double ratio,boolean vertical){
        nativeBarImage(g,"repair_stat_bg",x,y,w,h,vertical);int fill=(int)Math.round((vertical?h:w)*Math.clamp(ratio,0,1));if(fill<=0)return;
        g.enableScissor(x,vertical?y+h-fill:y,vertical?x+w:x+fill,y+h);nativeBarImage(g,asset,x,y,w,h,vertical);g.disableScissor();
    }
    static void progress(GuiGraphicsExtractor g,String asset,int x,int y,int w,int h,Double ratio,int fillColor,int backgroundColor){
        String base="commander/commands/"+asset;if(asset.equals("plan_unit_power"))g.fill(x,y,x+w,y+h,backgroundColor);else UiAssets.drawTinted(g,base+"/background/frame_0",x,y,w,h,backgroundColor);if(ratio==null)return;int fill=(int)Math.round(w*Math.clamp(ratio,0,1));if(fill<=0)return;g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+base+"/fill/frame_0.png"),x,y,0,0,fill,h,fill,h,w,h,fillColor);
    }
    private static void nativeBarImage(GuiGraphicsExtractor g,String asset,int x,int y,int w,int h,boolean vertical){
        g.pose().pushMatrix();g.pose().translate(x,vertical?y+h:y);if(vertical)g.pose().rotate(-(float)Math.PI/2);g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/production/picker/"+asset+".png"),0,0,vertical?h:w,vertical?w:h,0,1,0,1);g.pose().popMatrix();
    }
    private static void armyScrollbar(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,int x,int y,int w,int h,int total,int visible){armyScrollbar(g,u,out,x,y,w,h,total,visible,0);}
    private static void armyScrollbar(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,int x,int y,int w,int h,int total,int visible,int inset){
        if(total<=visible||h<=u.size(18))return;
        int arrow=u.size(8),track=h-2*(arrow+inset),thumb=u.size(8),maximum=total-visible;
        x+=(w-arrow)/2;w=arrow;
        var background=net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+source("scrollbar_vertical_bg")+".png");int edge=Math.min(h/2,u.size(26)),bx=x,bw=u.size(9);
        g.pose().pushMatrix();g.pose().translate((arrow-bw)/2f,0);
        g.blit(background,bx,y,bx+bw,y+edge,0,1,0,1/3f);g.blit(background,bx,y+edge,bx+bw,y+h-edge,0,1,1/3f,2/3f);g.blit(background,bx,y+h-edge,bx+bw,y+h,0,1,2/3f,1);
        g.pose().popMatrix();
        y+=inset;UiAssets.nineSlice(g,source("scroll_track"),x+u.size(1),y+arrow,u.size(6),track,4,u.scale()*.5);
        nativeButton(g,out,"scroll_up",x,y,w,arrow,"",()->scroll=Math.max(0,scroll-1));
        nativeButton(g,out,"scroll_down",x,y+arrow+track,w,arrow,"",()->scroll=Math.min(maximum,scroll+1));
        int thumbY=y+arrow+(int)Math.round((track-thumb)*scroll/(double)maximum);
        UiAssets.draw(g,source("scroll_drager"),x,thumbY,w,thumb);
        scrollbar=new Scrollbar(x,y+arrow,w,track,thumb,maximum,thumbY);
        out.add(new Hit(x,y+arrow,w,track,"",()->{},null,"","army_scrollbar"));
    }
    private static void commandIcon(GuiGraphicsExtractor g,UiUnits u,String icon,int x,int y,int w,int h){int inset=Math.max(1,u.size(1));if(icon.startsWith("commander/commands/bpt_order_draw_naval_inv_with_harbor_btn/")){float frame=icon.endsWith("/frame_1")?.5f:0;int width=Math.max(1,w-2*inset),height=Math.min(Math.max(1,h-2*inset),Math.max(1,(int)Math.round(width*32/35.5)));g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/commander/commands/bpt_order_draw_naval_inv_with_harbor_btn/atlas.png"),x+inset,y+(h-height)/2,x+inset+width,y+(h-height)/2+height,frame,frame+.5f,0,1);return;}UiAssets.drawContent(g,icon,x+inset,y+inset,Math.max(1,w-2*inset),Math.max(1,h-2*inset));}
    private static void serverArmyButton(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,List<Control> controls,String type,int x,int y,int slot,String icon,String key){
        var matching=controls.stream().filter(c->c.id().equals(type)).toList();var cell=CommanderLayout.armyCell(u,x,y,slot);
        if(matching.isEmpty()){commandIcon(g,u,source(icon),cell.x(),cell.y(),cell.width(),cell.height());out.add(new Hit(cell.x(),cell.y(),cell.width(),cell.height(),UiCommandLabels.text(key,"")+"\n\n명령을 지정할 군을 선택하세요.",()->{}));return;}
        var blocked=matching.stream().filter(c->!c.enabled()).findFirst().orElse(null);var shown=blocked==null?matching.getFirst():blocked;commandIcon(g,u,drawing(type,shown.icon()),cell.x(),cell.y(),cell.width(),cell.height());
        out.add(new Hit(cell.x(),cell.y(),cell.width(),cell.height(),blocked!=null?UiCommandLabels.withoutShortcuts(blocked.tooltip()):CommanderAvailability.explain(UiCommandLabels.withoutShortcuts(shown.tooltip()),armyControlReason(type)),()->{if(blocked==null)openArmyControl(type);},null,"ui.battleplan"));
    }
    private static void armyButton(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,String icon,int x,int y,int slot,String tip,Runnable action){
        String command=switch(icon){case "bpt_order_unassign_units_btn"->"ARMY/UNASSIGN_UNITS";case "bpt_order_assign_units_btn"->"LAND/ASSIGN_UNITS";case "bpt_order_reshape_btn"->"LAND/EDIT_PLAN";case "exercise_icon"->"ARMY/"+(selectedArmies().stream().flatMap(c->c.panel().controls().stream()).anyMatch(c->c.id().equals("STOP_EXERCISE"))?"STOP_EXERCISE":shift()?"EXERCISE_UNTIL_TRAINED":"EXERCISE");default->"";};
        var cell=CommanderLayout.armyCell(u,x,y,slot);commandIcon(g,u,source(icon).replace("frame_0",icon.startsWith("bpt_execute_")||icon.startsWith("bpt_cohesion_")?"frame_1":"frame_0"),cell.x(),cell.y(),cell.width(),cell.height());
        out.add(new Hit(cell.x(),cell.y(),cell.width(),cell.height(),CommanderAvailability.tooltip(command,tip),()->{if(CommanderAvailability.allow(command))action.run();},null,"ui.battleplan",icon));
    }
    private static void actionbar(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,List<Card> cards,int y,int popupBottom) {
        boolean navy=current.branch()==Mode.NAVY_HQ;int w=u.size(navy?266:320.5),h=u.size(navy?50:39.5),x=CommanderLayout.commandLeft(u,navy);
        if(navy)UiAssets.tiledNineSlice(g,source("air_priorities_tiled_bg"),x,y,w,h,32,u.scale()*.5);else background(g,"bpt_bg",x,y,w,h);
        String pending=CommanderOrders.pending(),operation=CommanderOrders.operation();boolean naming=!navy&&(!operation.isEmpty()||pending.matches("LAND/(INVASION|INVASION_HARBOR|PARADROP)/TARGET"));
        leftLabel(g,naming?operation:navy?navalCaption(cards):cards.stream().filter(c->c.panel()!=null).map(c->c.panel().commandCaption()).filter(c->!c.isEmpty()).distinct().reduce((a,b)->a+" · "+b).orElse(""),x+u.size(7),y+u.size(3),w-u.size(navy?30:14),u.size(11),UiMenuStyle.TEXT);
        if(!navy&&!naming&&!CommanderOrders.toolbarHint().isEmpty())alignedLabel(g,CommanderOrders.toolbarHint(),x+u.size(104),y+u.size(3),u.size(173.5),u.size(11),UiMenuStyle.TEXT,UiText.scale(Minecraft.getInstance().font),1);
        if(navy) {
            var ids=cards.stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).map(Member::id).filter(id->!specificForces||selectedForces.contains(id)).distinct().toList();
            for(int n=0;n<3;n++){String icon=List.of("increase","multiplication","reduction").get(n);UiAssets.draw(g,source("naval_dominance_"+icon+"_texticon"),x+u.size(10+n*25),y+u.size(15),u.size(20.5),u.size(10.5));}
            branchButtons(g,u,out,true,ids,x,y);for(int n=0;n<3;n++){String mission=List.of("PATROL","STRIKE_FORCE","CONVOY_RAIDING").get(n);out.add(new Hit(x+u.size(10+n*25),y+u.size(15),u.size(20.5),u.size(24)-u.size(15),CommanderAvailability.tooltip("NAVAL_DOMINANCE/"+mission,UiCommandLabels.text("NAVAL_MISSION_DOMINANCE_DESC","")),()->{},null,"","naval_dominance_"+mission));}int rx=x+u.size(248),ry=y+u.size(27);UiAssets.draw(g,source("nv_btn_remove_regions"),rx,ry,u.size(13.5),u.size(13.5));out.add(new Hit(rx,ry,u.size(13.5),u.size(13.5),UiCommandLabels.text("NAVAL_BTN_REMOVE_REGIONS", "배정 해역 제거"),()->{},(button,twice)->{if(button==InputConstants.MOUSE_BUTTON_LEFT||button==InputConstants.MOUSE_BUTTON_RIGHT){dev.hoi.client.audio.AudioUiSounds.play("ui.click");navalAreas(button==InputConstants.MOUSE_BUTTON_RIGHT);}}));forceBand(g,u,out,cards,x,y+u.size(47.5),w);navalTargets(g,u,out,x,y,popupBottom);
        } else {
            armyAbilities(g,u,out,x,y,w);areaDefense(g,u,out,x,y,w,popupBottom);var controls=current.cards().stream().filter(c->c.panel()!=null&&(cards.stream().anyMatch(selected->selected.id().equals(c.id())||selected.id().equals(c.panel().parent())))).flatMap(c->c.panel().controls().stream()).toList();
            int bx=x+u.size(8);for(String type:List.of("INVASION","FRONT","OFFENSIVE","SPEARHEAD","FALLBACK","AREA_DEFENSE")) {
                var matching=controls.stream().filter(c->c.id().equals(type)).toList();
                if(matching.isEmpty()){
                    String icon=Map.of("INVASION","bpt_order_draw_naval_inv_btn","FRONT","bpt_order_draw_defence_btn","OFFENSIVE","bpt_order_draw_offence_btn","SPEARHEAD","bpt_order_draw_blitz_btn","FALLBACK","bpt_order_draw_fallback_btn","AREA_DEFENSE","bpt_order_area_defense_btn").get(type);
                    String key=Map.of("INVASION","UNITS_VIEW_BTN_DRAW_NAVAL_INV","FRONT","UNITS_VIEW_BTN_DRAW_DEFENCE","OFFENSIVE","UNITS_VIEW_BTN_DRAW_OFFENCE","SPEARHEAD","UNITS_VIEW_BTN_DRAW_BLITZ","FALLBACK","UNITS_VIEW_BTN_DRAW_FALLBACK","AREA_DEFENSE","UNITS_VIEW_BTN_AREA_DEFENSE").get(type);
                    var cell=CommanderLayout.armyCell(u,x,y,Map.of("INVASION",5,"FRONT",7,"OFFENSIVE",8,"SPEARHEAD",9,"FALLBACK",10,"AREA_DEFENSE",11).get(type));commandIcon(g,u,source(icon),cell.x(),cell.y(),cell.width(),cell.height());out.add(new Hit(cell.x(),cell.y(),cell.width(),cell.height(),UiCommandLabels.text(key,type)+"\n\n명령을 지정할 군을 선택하세요.",()->{}));continue;
                }
                var first=matching.getFirst();
                var cell=CommanderLayout.armyCell(u,x,y,Map.of("INVASION",5,"FRONT",7,"OFFENSIVE",8,"SPEARHEAD",9,"FALLBACK",10,"AREA_DEFENSE",11).get(type));commandIcon(g,u,drawing(type,first.icon()),cell.x(),cell.y(),cell.width(),cell.height());
                String reason=armyControlReason(type);
                out.add(new Hit(cell.x(),cell.y(),cell.width(),cell.height(),CommanderAvailability.explain(UiCommandLabels.withoutShortcuts(type.equals("FRONT")&&cards.stream().anyMatch(c->c.role()==Mode.ARMY_GROUP)?UiCommandLabels.text("UNITS_VIEW_BTN_DRAW_DEFENCE_ARMY_GROUP",first.tooltip()):first.tooltip()),reason),()->{openArmyControl(type);},null,"ui.battleplan"));bx+=u.size(21);
            }
            serverArmyButton(g,u,out,controls,"PARADROP",x,y,4,"bpt_order_draw_paradrop_btn","UNITS_VIEW_BTN_DRAW_PARADROP");
            serverArmyButton(g,u,out,controls,"INVASION_HARBOR",x,y,6,"bpt_order_draw_naval_inv_with_harbor_btn","UNITS_VIEW_BTN_DRAW_NAVAL_INV_WITH_HARBOR");
            armyButton(g,u,out,"bpt_order_unassign_units_btn",x,y,13,UiCommandLabels.text("UNITS_VIEW_BTN_UNITS_UNASSIGN",""),()->landSettings("UNASSIGN_UNITS"));
            armyButton(g,u,out,"bpt_order_assign_units_btn",x,y,12,UiCommandLabels.text("UNITS_VIEW_BTN_UNITS_ASSIGN", "사단 배정 모드"),CommanderOrders::assignSelected);
            var armies=current.cards().stream().filter(c->c.panel()!=null&&c.role()!=Mode.ARMY_GROUP&&cards.stream().anyMatch(chosen->chosen.id().equals(c.id())||chosen.id().equals(c.panel().parent()))).map(Card::id).distinct().toList();
            boolean training=controls.stream().anyMatch(c->c.id().equals("STOP_EXERCISE"));
            armyButton(g,u,out,"exercise_icon",x,y,0,training?UiCommandLabels.text("UNITS_VIEW_BTN_STOP_TRAINING_TOOLTIP","훈련 중지"):controls.stream().filter(c->c.id().equals("EXERCISE")).map(Control::tooltip).findFirst().orElse(UiCommandLabels.text("UNITS_VIEW_BTN_START_TRAINING","훈련")),()->{if(!armies.isEmpty())CommanderHud.open(new Open(Mode.ARMY_TOOLBAR,training?"STOP_EXERCISE":shift()?"EXERCISE_UNTIL_TRAINED":"EXERCISE",armies));});
            var groupProximity=cards.stream().filter(c->c.role()==Mode.ARMY_GROUP&&c.panel()!=null).flatMap(c->c.panel().controls().stream()).filter(c->c.id().equals("HQ_PROXIMITY")).toList();
            var proximity=groupProximity.isEmpty()?controls.stream().filter(c->c.id().equals("HQ_PROXIMITY")).toList():groupProximity;boolean proximityReady=proximity.stream().anyMatch(Control::enabled);var proximityIcons=proximity.stream().filter(c->c.enabled()||!proximityReady).map(Control::icon).distinct().toList();
            String proximityIcon=proximityIcons.size()==1?proximityIcons.getFirst():"commander/commands/bpt_proximity_medium/frame_1";var proximityCell=CommanderLayout.armyCell(u,x,y,3);
            if(proximityReady)commandIcon(g,u,proximityIcon,proximityCell.x(),proximityCell.y(),proximityCell.width(),proximityCell.height());else UiAssets.drawGrayscale(g,proximityIcon,proximityCell.x(),proximityCell.y(),proximityCell.width(),proximityCell.height());
            out.add(new Hit(proximityCell.x(),proximityCell.y(),proximityCell.width(),proximityCell.height(),proximity.isEmpty()?UiCommandLabels.text("LEADER_PROXIMITY","")+"\n\n군을 선택하세요.":proximity.getFirst().tooltip(),()->{if(proximityReady){proximityMenu=!proximityMenu;postureMenu=false;cohesionMenu=false;}},null,"ui.click","bpt_proximity"));
            var cohesion=controls.stream().filter(c->c.id().equals("COHESION")).toList();boolean cohesionReady=!cohesion.isEmpty();var cohesionCell=CommanderLayout.armyCell(u,x,y,2);commandIcon(g,u,cohesionReady?cohesion.getFirst().icon():"commander/commands/bpt_cohesion_balanced/frame_1",cohesionCell.x(),cohesionCell.y(),cohesionCell.width(),cohesionCell.height());
            out.add(new Hit(cohesionCell.x(),cohesionCell.y(),cohesionCell.width(),cohesionCell.height(),cohesionReady?cohesion.getFirst().tooltip():UiCommandLabels.text("PLAN_COHESION_MODE",""),()->{if(cohesionReady){cohesionMenu=!cohesionMenu;postureMenu=false;proximityMenu=false;}},null,"ui.click","bpt_cohesion"));
            var modes=cards.stream().filter(c->c.panel()!=null).map(c->c.panel().executionMode()).distinct().toList();String mode=modes.size()==1?modes.getFirst():"";String executeIcon=switch(mode){case "CAREFUL"->"bpt_execute_slow";case "AGGRESSIVE"->"bpt_execute_fast";default->"bpt_execute_mid";};
            armyButton(g,u,out,executeIcon,x,y,1,UiCommandLabels.text("PLAN_EXECUTE_MODE","전투 계획 실행 모드")+(mode.isEmpty()?"\n\n표시 자료가 없거나 선택한 계획의 자세가 다릅니다.":""),()->{postureMenu=!postureMenu;cohesionMenu=false;});
            var offensive=CommanderLayout.armyCell(u,x,y,8);UiAssets.draw(g,source("bpt_execute_strip").replace("frame_0","frame_"+switch(mode){case "CAREFUL"->0;case "AGGRESSIVE"->2;default->1;}),offensive.x(),offensive.y()+u.size(7),u.size(13.5),u.size(13.5));
            if(postureMenu){String[] actions={"CAREFUL","BALANCED","AGGRESSIVE"},icons={"slow","mid","fast"},keys={"CAREFUL","BALANCED","RUSH"};for(int n=0;n<3;n++){String action=actions[n];String key="PLAN_EXECUTE_"+keys[n];button(g,out,"","bpt_execute_"+icons[n],x+u.size(3.5+n*20),popupBottom-u.size(20),u.size(17.5),u.size(17),CommanderAvailability.tooltip("ARMY/"+action,dev.hoi.protocol.ProtocolTooltip.delayed(UiCommandLabels.text(key+"_TITLE",action),"\n\n",UiCommandLabels.text(key+"_DESC",""))),()->{if(!CommanderAvailability.allow("ARMY/"+action))return;postureMenu=false;proximityMenu=false;if(!armies.isEmpty())CommanderHud.open(new Open(Mode.ARMY_TOOLBAR,action,armies));});}}
            armyButton(g,u,out,"bpt_order_reshape_btn",x,y,14,UiCommandLabels.text("UNITS_VIEW_BTN_RESHAPE", "편집 모드"),()->CommanderOrders.land("EDIT_PLAN",armies));
            String deleteReason=CommanderAvailability.reason("LAND/DELETE_PLAN"),removeReason=CommanderAvailability.reason("ARMY/REMOVE");var deleteLines=new ArrayList<>(List.of(UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER","명령 삭제"),"",UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER_CLICK",""),"",UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER_RIGHT_CLICK",""),"",UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER_SHIFT_RIGHT_CLICK","")));if(CommanderAvailability.allow("ARMY/REMOVE_DROPS_AND_INVASIONS"))deleteLines.addAll(List.of("",UiCommandLabels.text("UNITS_VIEW_BTN_DELETE_ORDER_ALT_RIGHT_CLICK","")));String deleteTip=String.join("\n",deleteLines);if(!deleteReason.isEmpty()&&!removeReason.isEmpty())deleteTip=CommanderAvailability.waiting("LAND/DELETE_PLAN",armies)||!CommanderAvailability.branchReason("LAND/DELETE_PLAN").isEmpty()?CommanderAvailability.explain(deleteTip,deleteReason):deleteTip+"\n\n"+UiCommandLabels.text("UNITS_VIEW_BTN_DELTE_NOTHING","");var deleteCell=CommanderLayout.armyCell(u,x,y,15);commandIcon(g,u,source("bpt_order_delete_btn"),deleteCell.x(),deleteCell.y(),deleteCell.width(),deleteCell.height());out.add(new Hit(deleteCell.x(),deleteCell.y(),deleteCell.width(),deleteCell.height(),deleteTip,()->{},(button,twice)->{if(armies.isEmpty())return;if(button==InputConstants.MOUSE_BUTTON_RIGHT){String removal=shift()?"REMOVE_NOW":alt()?"REMOVE_DROPS_AND_INVASIONS":"REMOVE";if(!CommanderAvailability.allow(removal.equals("REMOVE_DROPS_AND_INVASIONS")?"ARMY/REMOVE_DROPS_AND_INVASIONS":"ARMY/REMOVE",armies))return;dev.hoi.client.audio.AudioUiSounds.play("ui.battleplan");CommanderHud.open(new Open(Mode.ARMY_TOOLBAR,removal,armies));}else if(button==InputConstants.MOUSE_BUTTON_LEFT){dev.hoi.client.audio.AudioUiSounds.play("ui.battleplan");deletePlan();}}));
            if(proximityMenu&&proximityReady){
                int px=x-u.size(4.5),py=y-u.size(24.5),pw=u.size(107),ph=u.size(62.5);UiAssets.draw(g,source("hq_proximity_settings_bg"),px,py,pw,ph);leftLabel(g,UiCommandLabels.text("LEADER_PROXIMITY",""),px+u.size(6.5),py+u.size(4),u.size(94),u.size(11.5),UiMenuStyle.TEXT);
                String[] types={"FRONTLINE","CLOSE","MEDIUM","FAR","FREE"};double[] lefts={2.5,23,43.5,64,84.5};var popup=new ArrayList<Hit>();
                for(int n=0;n<types.length;n++){String type=types[n];var option=controls.stream().filter(c->c.id().equals("HQ_PROXIMITY/"+type)).findFirst().orElse(null);if(option==null)continue;int ox=px+u.size(lefts[n]),oy=py+u.size(15);
                    commandIcon(g,u,option.icon(),ox,oy,u.size(20),u.size(18));popup.add(new Hit(ox,oy,u.size(20),u.size(18),option.tooltip(),()->{proximityMenu=false;var targets=selectedArmies().stream().map(Card::id).toList();if(!targets.isEmpty())CommanderOrders.send("ARMY/HQ_PROXIMITY/"+type,targets,List.of());},null,"ui.click","bpt_proximity_"+type.toLowerCase(java.util.Locale.ROOT)));}
                popup.add(new Hit(px,py,pw,ph,"",()->{},null,""));out.addAll(0,popup);
            } else if(!proximityReady)proximityMenu=false;
            if(cohesionMenu&&cohesionReady){
                int px=x-u.size(16.5),py=y-u.size(25),pw=u.size(94),ph=u.size(62.5);UiAssets.draw(g,source("battle_plan_cohesion_bg"),px,py,pw,ph);leftLabel(g,UiCommandLabels.text("COHESION",""),px+u.size(6.5),py+u.size(4),u.size(80),u.size(11.5),UiMenuStyle.TEXT);
                String[] levels={"LOOSE","BALANCED","STRICT","IMMOBILE"};double[] lefts={7.5,27.5,48,68.5};var popup=new ArrayList<Hit>();
                for(int n=0;n<levels.length;n++){String level=levels[n];var option=controls.stream().filter(c->c.id().equals("COHESION/"+level)).findFirst().orElse(null);if(option==null)continue;int ox=px+u.size(lefts[n]),oy=py+u.size(15);
                    commandIcon(g,u,option.icon(),ox,oy,u.size(20),u.size(18));popup.add(new Hit(ox,oy,u.size(20),u.size(18),CommanderAvailability.tooltip("ARMY/COHESION/"+level,option.tooltip()),()->{if(!CommanderAvailability.allow("ARMY/COHESION/"+level))return;cohesionMenu=false;var targets=selectedArmies().stream().map(Card::id).toList();if(!targets.isEmpty())CommanderOrders.send("ARMY/COHESION/"+level,targets,List.of());},null,"ui.click","bpt_cohesion_"+level.toLowerCase(java.util.Locale.ROOT)));}
                popup.add(new Hit(px,py,pw,ph,"",()->{},null,""));out.addAll(0,popup);
            } else if(!cohesionReady)cohesionMenu=false;
        }
        String branchReason=navy?"":CommanderAvailability.branchReason("ARMY/");
        if(!branchReason.isEmpty()||cards.isEmpty()&&selectedDivisions().isEmpty()){
            String reason=branchReason.isEmpty()?"군을 선택하세요.":branchReason;
            for(int i=0;i<out.size();i++){var hit=out.get(i);if(navy)g.fill((int)hit.x(),(int)hit.y(),(int)(hit.x()+hit.w()),(int)(hit.y()+hit.h()),0x44000000);out.set(i,new Hit(hit.x(),hit.y(),hit.w(),hit.h(),branchReason.isEmpty()?hit.tip()+"\n\n군을 선택하세요.":hit.tip().contains(reason)?hit.tip():CommanderAvailability.explain(hit.tip(),reason),()->{},null,"",hit.icon(),hit.pixelShift(),hit.horizontalShift()));}
        }
    }
    private static void areaDefense(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,int x,int y,int w,int popupBottom){
        var armies=selectedArmies();if(armies.size()!=1)return;var controls=armies.getFirst().panel().controls();var area=controls.stream().filter(c->c.id().equals("AREA_STATES")).findFirst();if(area.isEmpty())return;
        double s=7/12.;int width=u.size(347*s),height=u.size(79*s),left=Math.clamp(x+w-width,0,Math.max(0,g.guiWidth()-width)),top=Math.max(HudMenuBar.height(g.guiWidth())+u.size(2),popupBottom-height-u.size(2));UiAssets.draw(g,source("bpt_areadef_conf_bg"),left,top,width,height);
        var command=area.get();var font=Minecraft.getInstance().font;int tx=left+u.size(20*s),ty=top+u.size(6*s),th=u.size(23*s);UiText.text(g,font,Tooltips.officerText(command.tooltip()),tx,ty+(th-font.lineHeight)/2,0xFFFFFFFF);out.add(new Hit(tx,ty,u.size(340*s),th,command.tooltip(),()->CommanderHud.open(command.request())));
        int column=0;for(var control:controls)if(control.id().startsWith("AREA_OPTION/")){int bx=left+u.size((15+40*column++)*s),by=top+u.size(31*s),bw=u.size(40*s),bh=u.size(36*s);UiAssets.draw(g,control.icon(),bx,by,bw,bh);out.add(new Hit(bx,by,bw,bh,control.tooltip(),()->CommanderHud.open(control.request())));}
        out.add(new Hit(left,top,width,height,"",()->{},null,""));
    }
    static String navalCaption(List<Card> cards){
        var all=cards.stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).toList();var chosen=all.stream().filter(m->!specificForces||selectedForces.contains(m.id())).toList();
        if(chosen.size()==1)return UiCommandLabels.text("ONE_TASKFORCE_SELECTED","임무 - $TASKFORCE$").replace("$TASKFORCE$",chosen.getFirst().name());
        return chosen.size()==all.size()?UiCommandLabels.text("ALL_TASKFORCES_SELECTED","임무 - 모든 태스크 포스"):UiCommandLabels.text("MULTIPLE_TASKFORCES_SELECTED","임무 - 다수 태스크 포스");
    }
    private static void navalSetting(Member member,int setting,boolean previous){
        var state=member.data()==null?null:member.data().navy();if(state==null)return;
        String action,expected;if(setting==2){action=previous?"ENGAGEMENT_PREVIOUS":"ENGAGEMENT_NEXT";expected="engagement/"+state.engagement();}
        else {action=setting==1?"AUTO_SPLIT":"REINFORCE";Boolean value=setting==1?state.autoSplit():state.reinforce();expected="state/"+(value==null?"unset":value);}
        CommanderOrders.send("NAVAL_SETTING/"+action,List.of(member.id(),expected),List.of());
    }
    private static List<Member> navalTargetCandidates(){var ids=new HashSet<>(navalSelection());return current.cards().stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).filter(m->ids.contains(m.id())).toList();}
    private static final String[][] NAVAL_TARGETS={{"SUBMARINE","submarine","잠수함"},{"DESTROYER","destroyer","초계함"},{"LIGHT_CRUISER","light_cruiser","호위함"},{"HEAVY_CRUISER","heavy_cruiser","구축함"},{"CONVOY","convoy","수송선"},{"BATTLE_CRUISER","battle_cruiser","순양전함"},{"BATTLESHIP","battleship","미사일 순양함"},{"SH_BATTLESHIP","sh_battleship","순양전함"},{"CARRIER","carrier","항공모함"}};
    private static boolean targetExcluded(Member force,String type){return force.data()!=null&&force.data().navy()!=null&&force.data().navy().resolvedExcludedTargets().contains(type);}
    private static void navalTarget(List<Member> forces,String type){
        if(forces.stream().anyMatch(force->force.data()==null||force.data().navy()==null))return;
        var selection=new ArrayList<String>();for(int i=0;i<forces.size();i++){var force=forces.get(i);selection.add(force.id());selection.add("excluded/"+i+"/"+targetExcluded(force,type));}CommanderOrders.send("NAVAL_SETTING/TARGET_BATCH/"+type,selection,List.of());
    }
    private static String navalTargetTooltip(List<Member> forces,String[] type){if(forces.stream().anyMatch(force->force.data()==null||force.data().navy()==null))return type[2]+"\n\n태스크 포스 설정을 불러오는 중입니다.";return String.join("\n",forces.stream().map(force->UiCommandLabels.text(targetExcluded(force,type[0])?"NAVAL_MISSION_TARGET_IS_SELECTED":"NAVAL_MISSION_TARGET_IS_DESELECTED","").replace("$TYPE$",type[2])).distinct().toList());}
    private static void navalTargets(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,int x,int y,int popupBottom){
        var candidates=navalTargetCandidates();int bx=x+u.size(217),by=y+u.size(26),button=u.size(15.5);UiAssets.draw(g,source("air_target_icon"),bx,by,button,button);String title=UiCommandLabels.text(candidates.isEmpty()?"NAVAL_BTN_SET_TARGET_NO_TASKFORCE":"NAVAL_BTN_SET_TARGET","");String tip=dev.hoi.protocol.ProtocolTooltip.delayed(title,"\n\n",UiCommandLabels.text("NAVAL_BTN_SET_TARGET_DELAYED_DESCRIPTION",""));
        out.add(0,new Hit(bx,by,button,button,tip,()->{if(!candidates.isEmpty())navalTargetMenu=!navalTargetMenu;}));
        if(!navalTargetMenu)return;if(candidates.isEmpty()){navalTargetMenu=false;return;}
        int width=u.size(293),height=u.size(38),left=Math.clamp(x-u.size(14.5),0,Math.max(0,g.guiWidth()-width)),top=Math.max(u.size(4),popupBottom-height);UiAssets.nineSlice(g,source("tiled_window_thin_border2"),left,top,width,height,64,u.scale()*.5);
        int[] iconX={38,152,266,370,494,18,132,246,370},iconY={13,13,13,13,13,40,42,42,42},iconW={61,46,53,60,52,90,66,96,79},iconH={18,18,18,18,17,20,18,19,19};
        for(int n=0;n<NAVAL_TARGETS.length;n++){var type=NAVAL_TARGETS[n];int column=n<5?n:n-5,cx=left+u.size(4+column*57),cy=top+u.size(n<5?4:18.5),cw=u.size(57),ch=u.size(16);UiAssets.draw(g,source("naval_target_btn").replace("frame_0",candidates.stream().allMatch(force->targetExcluded(force,type[0]))?"frame_0":"frame_1"),cx,cy,cw,ch);UiAssets.draw(g,source("navalcombat_ship_icon_"+type[1]),left+u.size(iconX[n]/2.0),top+u.size(iconY[n]/2.0),u.size(iconW[n]/2.0),u.size(iconH[n]/2.0));if(candidates.stream().anyMatch(force->force.data()==null||force.data().navy()==null))g.fill(cx,cy,cx+cw,cy+ch,0x99000000);out.add(new Hit(cx,cy,cw,ch,navalTargetTooltip(candidates,type),()->navalTarget(candidates,type[0])));}
        button(g,out,"×","nv_btn_close",left+width-u.size(17),top+u.size(21),u.size(13),u.size(13),UiCommandLabels.text("CLOSE",""),()->navalTargetMenu=false);
    }
    private static void selectForce(String id){dragNavySelection=false;specificForces=true;CommanderUnitHud.clearSelection();if(!shift())selectedForces.clear();if(!selectedForces.remove(id))selectedForces.add(id);selected.clear();current.cards().stream().filter(c->c.panel()!=null&&c.panel().members().stream().anyMatch(m->selectedForces.contains(m.id()))).map(Card::id).forEach(selected::add);hits=List.of();CommanderOrders.selectionChanged();}
    static void selectTheaterForce(Card card,Member force){select(card.id(),false);selectForce(force.id());}
    private static String hullTooltip(String icon,int count){String hull=icon.substring(icon.lastIndexOf('/')+1).replace("navy_","");String name=UiCommandLabels.text("HOI_HULL_"+hull,switch(hull){case "carrier"->"항공모함";case "heavy_cruiser"->"구축함";case "battlecruiser"->"순양전함";case "destroyer"->"초계함";case "light_cruiser"->"호위함";case "battleship"->"미사일 순양함";case "submarine"->"잠수함";default->hull;});return "§Y"+name+"§! 유형의 함정 §Y"+count+"§!척";}
    private static List<Map.Entry<String,Integer>> orderedHulls(Map<String,Integer> hulls){var order=List.of("carrier","battleship","battlecruiser","heavy_cruiser","light_cruiser","destroyer","submarine");return hulls.entrySet().stream().sorted(Comparator.comparingInt(e->{int index=order.indexOf(e.getKey().replace("unit_hud/navy_",""));return index<0?order.size():index;})).toList();}
    static int hullTarget(Member member,String icon,int count){var navy=member.data()==null?null:member.data().navy();return navy==null?count:navy.targets().getOrDefault(icon,count);}
    private static Card fleetFor(Member member){return current.cards().stream().filter(c->c.panel()!=null&&c.panel().members().stream().anyMatch(m->m.id().equals(member.id()))).findFirst().orElse(null);}
    static int fleetColor(Card card){Integer color=card==null?null:CommanderInsigniaWindow.color(card);return color==null?0xffffffff:0xff000000|color;}
    static int shipCount(Member member){return member.composition().values().stream().mapToInt(Integer::intValue).sum();}
    static Map<String,Integer> fleetComposition(Card card){var panel=card.panel();if(panel==null)return Map.of();if(!panel.divisionTypes().isEmpty())return panel.divisionTypes();if(panel.total()!=panel.members().size())return Map.of();var counts=new TreeMap<String,Integer>();panel.members().forEach(member->member.composition().forEach((icon,count)->counts.merge(icon,count,Math::addExact)));return counts;}
    static int fleetShipCount(Card card){if(card.panel()!=null&&card.panel().fleet()!=null)return card.panel().fleet().ships();return card.panel()==null||card.panel().divisionTypes().isEmpty()&&card.panel().total()!=card.panel().members().size()?-1:fleetComposition(card).values().stream().mapToInt(Integer::intValue).sum();}
    static String navalHullIcon(String icon){return source("unit_"+icon.replace("unit_hud/navy_","").replace("battlecruiser","battle_cruiser")+"_icon_medium_white");}
    private static void navalHullBars(GuiGraphicsExtractor g,UiUnits u,int x,int y,Double strength,Double organization,Double air){g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(u.scale()*.5f);navalHullBar(g,"navieslist_bar_str_compact",0,23,strength);navalHullBar(g,"navieslist_bar_org_compact",4,23,organization);if(air!=null){navalHullBar(g,"navieslist_bar_planes",20,30,air);UiAssets.draw(g,source("nv_xs_plane_icon"),2,24,15,6);}g.pose().popMatrix();}
    private static void navalHullBar(GuiGraphicsExtractor g,String asset,int y,int width,Double ratio){
        var path="hoi:textures/gui/commander/commands/"+asset;g.blit(net.minecraft.resources.Identifier.parse(path+"/background/frame_0.png"),0,y,width,y+3,0,1,0,1);
        if(ratio==null)return;int filled=(int)Math.round(width*Math.clamp(ratio,0,1));if(filled>0)g.blit(net.minecraft.resources.Identifier.parse(path+"/fill/frame_0.png"),0,y,filled,y+3,0,(float)filled/width,0,1);
    }
    static String navalActivityIcon(Member member){var state=member.data()==null?null:member.data().navy();String activity=state==null?"":state.activityIcon();boolean mission=activity.isEmpty()||activity.equals("ship_activity_docked")||activity.equals("ship_activity_holding")||activity.startsWith("ship_activity_mission_");return mission?source("nv_all_missions").replace("frame_0","frame_"+navalMissionFrame(activity.equals("ship_activity_docked")?"HOLD":member.mission())):source(activity);}
    private static void navalActivityLabel(GuiGraphicsExtractor g,UiUnits u,String text,int x,int y,int w,int h,int color){var flag=java.util.regex.Pattern.compile("£flag_([A-Z]{3})£?").matcher(text);if(!flag.find()){leftLabel(g,text,x,y,w,h,color);return;}String before=text.substring(0,flag.start()),after=text.substring(flag.end());var font=Minecraft.getInstance().font;int prefix=(int)Math.ceil(font.width(TooltipKeywordIcons.decorateLines(Tooltips.officerText(before),false))*UiText.scale(font));leftLabel(g,before,x,y,Math.min(w,prefix),h,color);int fw=u.size(4.5),fh=u.size(3);UiAssets.draw(g,HudMenuBar.flagTexture(flag.group(1)),x+prefix,y+(h-fh)/2,fw,fh);leftLabel(g,after,x+prefix+fw,y,Math.max(1,w-prefix-fw),h,color);}
    static int navalMissionFrame(String mission){return switch(mission){case "PATROL"->1;case "STRIKE_FORCE"->2;case "CONVOY_RAIDING"->3;case "CONVOY_ESCORT"->4;case "MINELAYING"->5;case "MINESWEEPING"->6;case "EXERCISE","EXERCISE_UNTIL_TRAINED"->7;case "NAVAL_INVASION_SUPPORT"->9;default->0;};}
    private static void selectFleetForces(Card card){CommanderUnitHud.clearSelection();specificForces=true;selectedForces.clear();if(card.panel()!=null)card.panel().members().forEach(m->selectedForces.add(m.id()));CommanderOrders.selectionChanged();}
    private static void deselectForce(String id){var retained=new LinkedHashSet<>(navalSelection());retained.remove(id);CommanderUnitHud.clearSelection();specificForces=true;selectedForces.clear();selectedForces.addAll(retained);selected.removeIf(cardId->current.cards().stream().noneMatch(card->card.id().equals(cardId)&&card.panel()!=null&&card.panel().members().stream().anyMatch(member->retained.contains(member.id()))));hits=List.of();CommanderOrders.selectionChanged();}
    private static void forceBand(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,List<Card> cards,int x,int y,int w){
        var forces=cards.stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).toList();int perPage=Math.max(1,(w-u.size(36))/u.size(15)),pages=Math.max(1,(forces.size()+perPage-1)/perPage);forcePage=Math.clamp(forcePage,0,pages-1);int shown=Math.min(perPage,Math.max(0,forces.size()-forcePage*perPage)),bandWidth=Math.max(u.size(150.5),u.size(22+shown*15)),left=x+(w-bandWidth)/2;
        UiAssets.nineSlice(g,source("theatre_naval_control_panel"),left,y,bandWidth,u.size(21.5),8,u.scale()*.5);var visible=forces.subList(Math.min(forces.size(),forcePage*perPage),Math.min(forces.size(),(forcePage+1)*perPage));var row=CommanderTheaters.navalBadges(u,shown+1,bandWidth,visible.isEmpty()?"0":Integer.toString(shipCount(visible.getLast())),3);
        for(int n=visible.size()-1;n>=0;n--){var force=visible.get(n);float exact=left+row.x(n+1);int cell=(int)Math.floor(exact);g.pose().pushMatrix();g.pose().translate(exact-cell,0);UiAssets.drawTinted(g,force.icon(),cell,y+u.size(2),u.size(16.5),u.size(16),fleetColor(fleetFor(force)));if(selectedForces.contains(force.id()))UiAssets.draw(g,force.icon().replace("theatre_task_force_shield/","theatre_task_force_shield_selected/").replace("theatre_army_shield/","theatre_army_shield_selected/"),cell-u.size(.5),y+u.size(2),u.size(17.5),u.size(17));g.pose().popMatrix();}
        float anchor=left+row.x(0);int anchorX=(int)Math.floor(anchor);g.pose().pushMatrix();g.pose().translate(anchor-anchorX,0);UiAssets.drawTinted(g,source("theatre_task_force_shield").replace("frame_0","frame_3"),anchorX,y+u.size(2),u.size(16.5),u.size(16),fleetColor(cards.size()==1?cards.getFirst():null));CommanderTheaters.navalCount(g,u,cards.stream().anyMatch(card->fleetShipCount(card)<0)?"0":Integer.toString(cards.stream().mapToInt(CommanderPanels::fleetShipCount).sum()),anchorX,y+u.size(2));g.pose().popMatrix();
        for(int n=0;n<visible.size();n++){var force=visible.get(n);float exact=left+row.x(n+1);int cell=(int)Math.floor(exact);float shift=exact-cell;g.pose().pushMatrix();g.pose().translate(shift,0);CommanderTheaters.navalCount(g,u,Integer.toString(shipCount(force)),cell,y+u.size(2));String tip=force.name()+"\n"+force.status()+"\n\n"+force.detail();for(var entry:new TreeMap<>(force.composition()).entrySet())tip+="\n"+hullTooltip(entry.getKey(),entry.getValue());out.add(new Hit(cell,y+u.size(3),u.size(21),u.size(17),tip,()->selectForce(force.id()),null,"ui.fleet.select","naval_force_band").shiftedX(shift));g.pose().popMatrix();}
        if(forcePage>0)button(g,out,"‹","",left-u.size(15),y+u.size(3),u.size(14),u.size(17),"이전",()->forcePage--);if(forcePage+1<pages)button(g,out,"›","",left+bandWidth+u.size(1),y+u.size(3),u.size(14),u.size(17),"다음",()->forcePage++);
    }
    private static final String[][] NAVAL={{"PATROL","patrol","PATROL"},{"STRIKE_FORCE","strike_force","STRIKE_FORCE"},{"CONVOY_RAIDING","convoy_raid","CONVOY_RAIDING"},{"CONVOY_ESCORT","convoy_escort","CONVOY_ESCORT"},{"MINELAYING","mines_planting","MINES_PLANTING"},{"MINESWEEPING","mines_sweeping","MINES_SWEEPING"},{"NAVAL_INVASION_SUPPORT","naval_invasion_support","NAVAL_INVASION_SUPPORT"},{"HOLD","hold","HOLD"},{"EXERCISE","training","TRAINING"}};
    static String airMissionIcon(String mission){for(var row:AIR)if(row[0].equals(mission))return "commander/commands/strategicair_mission_types/frame_"+row[1];return "";}
    private static final String[][] AIR={{"EXERCISE","11","TRAINING"},{"SUPERIORITY","0","AIR_SUPERIORITY"},{"CLOSE_AIR_SUPPORT","1","CAS"},{"INTERCEPTION","2","INTERCEPTION"},{"STRATEGIC_BOMBING","3","STRATEGIC_BOMBER"},{"NAVAL_STRIKE","4","NAVAL_BOMBER"},{"PORT_STRIKE","8","PORT_STRIKE"},{"LOGISTICS_STRIKE","9","ATTACK_LOGISTICS"},{"AIR_SUPPLY","10","AIR_SUPPLY"},{"MINELAYING","12","NAVAL_MINE_PLANTING"},{"MINESWEEPING","13","NAVAL_MINE_SWEEPING"},{"RECON","14","RECON"},{"NAVAL_PATROL","15","NAVAL_PATROL"}};
    static String missionFrame(boolean waiting,long assigned,int selected){return waiting||selected>0&&assigned==selected?"frame_0":assigned>0?"frame_2":"frame_1";}
    private static void branchButtons(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,boolean navy,List<String> ids,int x,int y) {
        var selectedIds=new HashSet<>(ids);var currentMembers=navy?current.cards().stream().filter(c->c.panel()!=null).flatMap(c->c.panel().members().stream()).filter(m->selectedIds.contains(m.id())).toList():current.wings().stream().filter(m->selectedIds.contains(m.id())).toList();
        int index=0;for(var mission:navy?NAVAL:AIR) {
            int offset=navy?Map.of("PATROL",10,"STRIKE_FORCE",60,"CONVOY_RAIDING",110,"EXERCISE",185,"CONVOY_ESCORT",235,"MINELAYING",285,"MINESWEEPING",335,"NAVAL_INVASION_SUPPORT",385,"HOLD",466).get(mission[0]):0;int slot=index++;if(!navy&&slot>=5)slot+=slot==5?1:2;int bx=x+u.size(navy?offset/2.0:7+slot*22.5),by=y+(navy?u.size(mission[0].equals("HOLD")?27:24):u.size(4)),w=navy?u.size(mission[0].equals("HOLD")?13.5:24):u.size(23.5),h=u.size(navy?(mission[0].equals("HOLD")?13.5:20):17);String key=(navy?"NAVAL_MISSION_NAME_":"AIRWING_MISSION_TYPE_")+mission[2];String name=UiCommandLabels.text(key,mission[0]);if(!navy&&mission[0].equals("HOLD"))name=UiCommandLabels.text("AIRWING_MISSION_NONE","임무 없음");
            String detail=UiCommandLabels.text(key+"_DESC","");if(navy&&mission[0].equals("STRIKE_FORCE"))detail=current.cards().stream().filter(c->selected.contains(c.id())&&c.panel()!=null).flatMap(c->c.panel().controls().stream()).filter(c->c.id().equals("STRIKE_FORCE")).map(Control::tooltip).findFirst().orElse(detail);if(mission[0].equals("EXERCISE"))detail+=navy?"":"\n\n"+UiCommandLabels.text("AIRWING_MISSION_TYPE_TRAINING_DESC_SHIFT_CLICK","");
            boolean waiting=CommanderOrders.pending().startsWith((navy?"NAVY/":"AIR/")+mission[0]);
            String icon=navy?source("nv_btn_"+mission[1]).replace("frame_0",waiting||currentMembers.stream().anyMatch(m->m.mission().equals(mission[0]))?"frame_2":"frame_0"):mission[0].equals("HOLD")?source("uv_btn_unassign"):"commander/commands/strategicair_mission_types/frame_"+mission[1];
            String chosen=navy&&mission[0].equals("HOLD")&&control()?"HOLD_IN_PLACE":mission[0].equals("EXERCISE")&&shift()?"EXERCISE_UNTIL_TRAINED":mission[0];String command=(navy?"NAVY/":"AIR/")+chosen;boolean disabled=!CommanderAvailability.reason(command).isEmpty();
            if(navy){if(disabled)UiAssets.drawGrayscale(g,source("nv_btn_"+mission[1]),bx,by,w,h);else UiAssets.draw(g,icon,bx,by,w,h);if(!disabled&&CommanderAvailability.warning(command))UiAssets.draw(g,source("btn_yellow_glow"),bx,by,w,h);}else {String background=source(Set.of("CLOSE_AIR_SUPPORT","STRATEGIC_BOMBING","NAVAL_STRIKE","PORT_STRIKE","LOGISTICS_STRIKE","AIR_SUPPLY","RECON","NAVAL_PATROL","MINELAYING","MINESWEEPING").contains(mission[0])?"strategicair_mission_btn_checkbox_bg":"strategicair_mission_btn_bg").replace("frame_0",missionFrame(waiting,currentMembers.stream().filter(m->m.mission().equals(mission[0])).count(),currentMembers.size()));if(disabled){UiAssets.drawGrayscale(g,background,bx,by,w,h);g.pose().pushMatrix();g.pose().translate(bx,by);g.pose().scale(u.scale()*.5f);UiAssets.drawGrayscale(g,icon,1,4,42,29);g.pose().popMatrix();}else{UiAssets.draw(g,background,bx,by,w,h);g.pose().pushMatrix();g.pose().translate(bx,by);g.pose().scale(u.scale()*.5f);UiAssets.draw(g,icon,1,4,42,29);g.pose().popMatrix();}}
            String tip=CommanderAvailability.tooltip(command,name+"\n\n"+detail);out.add(new Hit(bx,by,w,h,tip,()->{if(ids.isEmpty()||!CommanderAvailability.allow(command))return;var values=new ArrayList<String>();values.add("mission/"+chosen);values.addAll(ids);CommanderHud.open(new Open(navy?Mode.NAVAL_TOOLBAR:Mode.AIR_TOOLBAR,"",values));},null,"ui.click",navy?"naval_mission_"+chosen:"air_mission_"+chosen));
        }
    }
    private static void airOrganizationButton(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,String action,String icon,String key,List<String> ids,int x,int y){
        button(g,out,"",icon,x,y,u.size(14.5),u.size(14.5),UiCommandLabels.text(key,action.equals("CREATE")?"비행단 창설":action),()->{var selection=new ArrayList<String>();selection.add("action/"+action);selection.addAll(ids);CommanderHud.open(new Open(Mode.AIR_ORGANIZE,"",selection));});
    }
    private static List<String> airGroupIds(List<Member> wings){return wings.stream().filter(w->w.data()!=null&&w.data().air()!=null&&!w.data().air().airGroup().isEmpty()).map(w->w.data().air().airGroup()).distinct().toList();}
    private static void airGroups(String action,List<Member> wings){var groups=airGroupIds(wings);if(action.equals("merge")&&groups.size()<2||action.equals("remove")&&groups.isEmpty())return;var ids=action.equals("merge")?groups:wings.stream().map(Member::id).toList();if(!ids.isEmpty())CommanderHud.open(new Open(Mode.AIR_GROUPS,action,ids));}
    private static String airPolicyTooltip(Member wing){
        String policy=wing.data().air().reinforcementPolicy(),key="AIR_REINFORCE_"+policy,rule=UiCommandLabels.text(key,policy);
        if(CommanderAirBases.rockets(wing))rule=switch(policy){case "ANY"->UiCommandLabels.text("ROCKET_REINFORCE_ANY","현용 및 구형 로켓을 사용해 보충합니다.");case "ONLY_SAME"->UiCommandLabels.text("ROCKET_REINFORCE_ONLY_SAME","이미 설정된 로켓 모델만 사용해 보충합니다.");default->rule;};
        return UiCommandLabels.text(key+"_SHORT",policy)+"\n"+rule+"\n"+UiCommandLabels.text("AIR_REINFORCE_SELECTION","")+"\n\n"+UiCommandLabels.text("AIR_REINFORCE_DESC","");
    }
    private static void airPolicyIcon(GuiGraphicsExtractor g,String policy,int x,int y,int w,int h){int frame=List.of("OBSOLETE_ONLY","ANY","ONLY_NEW","ONLY_SAME").indexOf(policy);if(frame>=0)g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/commander/commands/wing_prio_strip/atlas.png"),x,y,x+w,y+h,frame/8f,(frame+1)/8f,0,1);}
    private static void airPolicy(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,List<Member> wings,int x,int y){
        var known=wings.stream().filter(w->w.data()!=null&&w.data().air()!=null).toList();var policies=known.stream().map(w->w.data().air().reinforcementPolicy()).distinct().toList();
        String tip=policies.isEmpty()?UiCommandLabels.text("AIR_REINFORCE_SELECTION",""):known.stream().map(CommanderPanels::airPolicyTooltip).distinct().collect(java.util.stream.Collectors.joining("\n\n"));
        int w=u.size(14.5),h=u.size(14.8);
        var request=new Open(Mode.AIR_REINFORCEMENT,"policy",wings.stream().map(Member::id).toList());out.add(new Hit(x,y,w,h,tip,()->CommanderHud.open(request)));
        button(g,out,"","nv_btn_base_partial_toggle",x-u.size(1),y-u.size(1),u.size(15.5),u.size(15.5),tip,()->CommanderHud.open(request));if(policies.size()==1)airPolicyIcon(g,policies.getFirst(),x,y,w,h);else label(g,"—",x,y,w,h,UiMenuStyle.TEXT);
    }
    private static void airBaseHeader(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,Member wing,int x,int y,int w,int h) {
        background(g,"av_base_entry_bg",x,y,w,h);var owner=CommanderAirBases.state(wing);if(owner!=null&&!owner.controller().isEmpty())UiAssets.cover(g,HudMenuBar.flagTexture(owner.controller()),x+u.size(8),y+u.size(8),u.size(9),u.size(7));airLabel(g,u,wing.group(),x+u.size(33.5),y+u.size(5.5),u.size(60),u.size(11.5));
        UiAssets.draw(g,source("fuel_strip"),x+u.size(19),y+u.size(4.5),u.size(10),u.size(13));out.add(new Hit(x+u.size(19),y+u.size(4.5),u.size(10),u.size(13),CommanderAirBases.fuelTooltip(current.country()),()->{},null,""));
        var base=CommanderAirBases.state(wing);String tip=CommanderAirBases.tooltip(wing),capacity=CommanderAirBases.capacity(wing);if(base!=null)capacity=(base.totalPlanes()>base.capacity()?"§R":"§G")+base.totalPlanes()+"§!"+capacity.substring(Integer.toString(base.totalPlanes()).length());airLabel(g,u,capacity,x+u.size(104),y+u.size(6.5),u.size(70),u.size(11.5));out.add(new Hit(x+u.size(104),y,u.size(70),h,tip,()->{},null,""));
        airOrganizationButton(g,u,out,"CREATE","air_base_create_new_btn","AIRWING_NEW",base==null?List.of():List.of("base/"+base.id()),x+u.size(244.5),y+u.size(4));
        button(g,out,"","edit_shortcuts_button",x+u.size(225),y+u.size(4),u.size(16),u.size(16),UiCommandLabels.text("QUICK_DEPLOY_SELECTION_WINDOW_OPEN_DESC","빠른 배치\n\n특정 유형의 §H비행단§!을 배치하기 위한 단축 버튼을 추가합니다.")+"\n\n빠른 배치 단축 버튼 설정은 아직 지원하지 않습니다.",()->{},true);
        button(g,out,"×","nv_btn_close",x+u.size(259.5),y+u.size(4),u.size(14.5),u.size(14.5),UiCommandLabels.text("DESELECT_UNIT","선택 해제"),()->{String id=CommanderAirBases.identity(wing);showWings(current.wings().stream().filter(CommanderPanels::wingSelected).filter(member->!CommanderAirBases.identity(member).equals(id)).map(Member::id).toList());},false,"air_base_close");
        out.add(new Hit(x,y,w,h,tip,()->{},null,""));
    }
    private static void air(GuiGraphicsExtractor g,UiUnits u,List<Hit> out,List<Member> wings,int bottom) {
        int x=u.size(3),y=HudMenuBar.height(g.guiWidth())+u.size(2),w=u.size(274),h=u.size(24);
        background(g,"tiled_plain_bg_small",x,y,u.size(351.5),u.size(26));branchButtons(g,u,out,false,wings.stream().map(Member::id).toList(),x,y);button(g,out,"","air_target_icon",x+u.size(119.5),y+u.size(4),u.size(15.5),u.size(15.5),UiCommandLabels.text("AIR_STRATEGIC_PRIORITIES","전략폭격 우선순위")+"\n\n전략 폭격 목표 우선순위 설정은 아직 지원하지 않습니다.",()->{},true);UiAssets.drawGrayscale(g,source("strategicair_mission_btn_bg").replace("frame_0","frame_1"),x+u.size(164.5),y+u.size(4),u.size(23.5),u.size(17));UiAssets.drawGrayscale(g,"commander/commands/strategicair_mission_types/frame_7",x+u.size(168),y+u.size(6),u.size(21),u.size(14.5));out.add(new Hit(x+u.size(164.5),y+u.size(4),u.size(23.5),u.size(17),UiCommandLabels.text("AIRWING_MISSION_TYPE_NAVAL_KAMIKAZE","")+"\n\n이 임무는 아직 지원하지 않습니다.",()->{},null,"","air_mission_unsupported"));y+=u.size(27.5);
        int toolbar=u.size(326);background(g,"tiled_plain_bg_small",x,y,toolbar,h);g.pose().pushMatrix();g.pose().translate(x+u.length(13.5),y+u.length(3.5));g.pose().scale(u.scale()*.5f);UiAssets.draw(g,source("unit_list_header_air"),0,0,471,35);g.pose().popMatrix();String selectedText=UiCommandLabels.text("UNITS_VIEW_WINGS_COUNT","$WINGS|G$개 비행단 선택됨").replace("$WINGS|G$","§G"+wings.size()+"§!");int textWidth=(int)Math.ceil(Minecraft.getInstance().font.width(Tooltips.officerText(selectedText))*u.scale()),leftButtons=x+u.size(23.5)+textWidth+u.size(3);airLabel(g,u,selectedText,x+u.size(23.5),y+u.size(6.5),textWidth,u.size(11.5));out.add(new Hit(x+u.size(23.5),y,textWidth,h,selectedText,()->{},null,"","air_selected_count"));
        var ids=wings.stream().map(Member::id).toList();
        airOrganizationButton(g,u,out,"DISBAND","nv_btn_delete","AIRWING_DISBAND",ids,x+u.size(3.5),y+u.size(4));
        button(g,out,"","add_to_air_group",leftButtons,y+u.size(4),u.size(14.5),u.size(14.5),UiCommandLabels.text("CREATE_AIR_GROUP",""),()->airGroups("create",wings));
        airOrganizationButton(g,u,out,"SPLIT","nv_btn_split_in_half","AIRWING_SPLIT",ids,leftButtons+u.size(15),y+u.size(4));
        airOrganizationButton(g,u,out,"MERGE","consolidate","AIRWING_MERGE",ids,leftButtons+u.size(30),y+u.size(4));
        var groups=airGroupIds(wings);String merge=UiCommandLabels.text("AIRWING_MERGE_GROUPS","")+(groups.size()<2?"\n"+UiCommandLabels.text("AIRWING_MERGE_GROUPS_BLOCKED",""):"");
        button(g,out,"","nv_btn_merge",leftButtons+u.size(45),y+u.size(4),u.size(14.5),u.size(14.5),merge,()->airGroups("merge",wings));
        airPolicy(g,u,out,wings,x+u.size(178),y+u.size(4));
        button(g,out,"","role_icon_bg",x+u.size(193.5),y+u.size(4),u.size(15.5),u.size(15.5),"비행단 특화 설정은 아직 지원하지 않습니다.",()->{},true);
        button(g,out,"","aggressivness_btn",x+u.size(207.5),y+u.size(4),u.size(15.5),u.size(15.5),UiCommandLabels.text("AGGRESSIVE_CLICK_TO","§G클릭§!하여 공격성 변경")+"\n\n공군 공격성 설정은 아직 지원하지 않습니다.",()->{},true);
        var times=wings.stream().filter(wing->wing.data()!=null&&wing.data().air()!=null&&wing.data().air().wing()!=null).map(wing->wing.data().air().wing().sortieTime()).distinct().toList();String timeTip=times.stream().map(time->UiCommandLabels.text("AIRWING_MISSION_"+(time.equals("BOTH")?"DAY_NIGHT":time),"")).collect(java.util.stream.Collectors.joining("\n"));button(g,out,"","strategicair_day_night",x+u.size(222.5),y+u.size(4),u.size(15.5),u.size(15.5),timeTip+"\n\n"+(wings.size()==1?UiCommandLabels.text("DAY_NIGHT_CLICK_TO","§G클릭§!하여 기간 변경"):"여러 비행단의 출격 시간 동시 변경은 아직 지원하지 않습니다."),()->{if(wings.size()==1&&times.size()==1)CommanderOrders.send("AIR_SETTING/SORTIE_NEXT",List.of(wings.getFirst().id(),"sortie/"+times.getFirst()),List.of());});if(times.size()==1)UiAssets.draw(g,source("strategicair_day_night_icons").replace("frame_0","frame_"+List.of("DAY","NIGHT","BOTH").indexOf(times.getFirst())),x+u.size(222.5),y+u.size(4),u.size(15.5),u.size(15.5));
        button(g,out,"","air_base_select_all_btn",x+u.size(237.5),y+u.size(4),u.size(16),u.size(16),UiCommandLabels.text("AIR_SELECT_ALL_REGION","모두 선택")+"\n\n지역의 전체 비행단 선택은 아직 지원하지 않습니다.",()->{},true);
        button(g,out,"","uv_btn_unassign",x+u.size(282.5),y+u.size(4),u.size(14.5),u.size(14.5),UiCommandLabels.text("REMOVE_FROM_AIR_GROUP","")+(groups.isEmpty()?"\n"+UiCommandLabels.text("AIRWING_NEED_ONE_GROUPED_SELECTED",""):""),()->airGroups("remove",wings));
        button(g,out,"","select_half",x+u.size(252.5),y+u.size(4),u.size(14.5),u.size(14.5),UiCommandLabels.text(wings.size()>1?"SELECT_HALF_WINGS":"SELECT_HALF_WINGS_BLOCKED","절반 선택"),()->{if(wings.size()>1){CommanderUnitHud.clearSelection();selectWings(ids.subList(0,(ids.size()+1)/2));wingList=true;}});
        button(g,out,"","hold",x+u.size(267.5),y+u.size(4),u.size(14.5),u.size(14.5),wings.stream().allMatch(CommanderAirBases::rockets)?UiCommandLabels.text("HOLD_ROCKET_WINGS","§T지역 내 발사를 중단합니다.§!"):UiCommandLabels.text("HOLD_WINGS",""),()->{var values=new ArrayList<String>();values.add("mission/HOLD");values.addAll(ids);CommanderHud.open(new Open(Mode.AIR_TOOLBAR,"",values));});
        button(g,out,"×","nv_btn_close",x+u.size(297.5),y+u.size(4),u.size(14.5),u.size(14.5),"선택 해제",CommanderPanels::close);
        var bases=wings.stream().map(CommanderAirBases::identity).collect(java.util.stream.Collectors.toSet());
        var rows=current.wings().stream().filter(wing->bases.contains(CommanderAirBases.identity(wing))).sorted(Comparator.comparing(CommanderAirBases::identity).thenComparing(Member::id)).toList();
        y+=h+u.size(10);int last=rows.size()-1;for(int i=rows.size()-1,used=0;i>=0;i--){used+=h*(i<rows.size()-1&&CommanderAirBases.identity(rows.get(i)).equals(CommanderAirBases.identity(rows.get(i+1)))?1:2);if(y+used>bottom-u.size(6))break;last=i;}
        last=Math.max(0,last);scroll=Math.clamp(scroll,0,last);
        int top=y,end=y,shown=0;String group="";for(var wing:rows.subList(scroll,rows.size())){String base=CommanderAirBases.identity(wing);int need=h*(group.equals(base)?1:2);if(end+need>bottom-u.size(6))break;group=base;end+=need;shown++;}
        if(shown>0)UiAssets.tiledNineSlice(g,source("tiled_window_1b_thin_border"),x-u.size(4),y-u.size(4.5),u.size(290),end-y+u.size(11),64,u.scale()*.5);
        group="";for(var wing:rows.subList(scroll,scroll+shown)){String base=CommanderAirBases.identity(wing);if(!group.equals(base)){group=base;airBaseHeader(g,u,out,wing,x,y,w,h);y+=h;}member(g,u,out,wing,x,y,w,h,"av_wing_entry_bg");y+=h;}
        armyScrollbar(g,u,out,x+u.size(276),top,u.size(8),end-top,rows.size(),rows.size()-last);
        if(shown>0)out.add(new Hit(x-u.size(1),top-u.size(2),u.size(285),end-top+u.size(5),"",()->{},null,""));
    }
}
