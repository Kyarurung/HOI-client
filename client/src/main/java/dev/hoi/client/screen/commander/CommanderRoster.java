package dev.hoi.client.screen.commander;

import dev.hoi.client.ui.*;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.dialog.DialogScreen;
import dev.hoi.protocol.dialog.*;
import dev.hoi.protocol.menu.*;
import dev.hoi.client.ui.country.*;
import dev.hoi.client.ui.hud.*;
import dev.hoi.client.ui.industry.*;
import dev.hoi.client.ui.tooltip.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Consumer;

public final class CommanderRoster extends DialogScreen implements dev.hoi.client.input.InputSidebarMovement.InputMovementScreen {
    private final Screen parent;
    private final Consumer<DialogPayloads.Action> sender;
    private boolean pending,nativeRows,descending=true,showAssigned=true;
    private String leaderChoice(String prefix,DialogView.Tile tile){return prefix+(tile.section().startsWith("admiral/")?tile.section().substring(8):tile.section());}
    private int left,top,pane,bottom,scroll,listTop,rowHeight,sort;
    private boolean dragging;
    private UiScrollBar scrollbar(){return new UiScrollBar(left+pane-11,listTop-1,bottom-30,bottom-30-listTop,rows.size()*rowHeight);}
    private int maximumScroll(){return scrollbar().maximum();}
    private void dragScroll(double mouseY){scroll=scrollbar().offset(mouseY);rebuildWidgets();}
    private String query="",renderedTooltip="";
    String renderedTooltip(){return renderedTooltip;}
    private final Set<String> longDetails=new HashSet<>();
    private String detailText="";
    private int detailRow=-1,detailScroll;
    private Tooltips.ScrolledTooltip detailTooltip;
    private void clearDetail(){detailText="";detailRow=-1;detailScroll=0;detailTooltip=null;}
    private boolean overDetail(double x,double y){
        if(detailRow<0)return false;
        int rowY=listTop+detailRow*rowHeight-scroll;
        return x>=left+5&&x<left+pane-10&&y>=rowY&&y<rowY+rowHeight-2
                ||detailTooltip!=null&&detailTooltip.contains(x,y);
    }
    private EditBox search;
    private final Map<String,AbstractWidget> choiceButtons=new HashMap<>();
    public AbstractWidget choiceButton(String id){return choiceButtons.get(id);}
    private List<DialogView.Tile> rows=List.of();
    public CommanderRoster(DialogView view,Screen parent){this(view,parent,null);}
    public CommanderRoster(DialogView view,Screen parent,Consumer<DialogPayloads.Action> sender){super(view);this.parent=parent;this.sender=sender;}
    @Override public Screen backdrop(){return parent;}
    @Override public boolean covers(double x,double y){return x>=left&&x<left+pane&&y>=top&&y<bottom;}
    public void dismiss(){DialogCoordinator.setContent(parent);}
    @Override public boolean allowsMovement(){return true;}
    @Override public int unitHudLeft(){return parent instanceof dev.hoi.client.input.InputSidebarMovement.InputMovementScreen sidebar?sidebar.unitHudLeft():0;}
    @Override public void update(DialogView next){if(!next.token().equals(view().token())||next.revision()<view().revision()||pending&&next.revision()==view().revision())return;pending=false;super.update(next);}
    private void submit(String id){
        if(id.equals("remove")&&view().choices().stream().noneMatch(c->c.id().equals(id)))return;
        if(pending||view().token().isEmpty()||sender==null&&!ClientPlayNetworking.canSend(DialogPayloads.Action.TYPE))return;
        pending=true;children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).forEach(w->w.active=false);
        var action=new DialogPayloads.Action(view().token(),view().revision(),id);if(sender==null)ClientPlayNetworking.send(action);else sender.accept(action);
    }
    private String rowIcon(DialogView.Tile tile) {
        if(!view().image().equals("mission/view"))return tile.icon();
        if(tile.icon().startsWith("unit_hud/navy"))return "map_selector/navy";
        if(!tile.icon().equals("unit_hud/air_fighter"))return tile.icon();
        String source=switch(tile.section()) {
            case "mission/SUPERIORITY" -> "air_superiority";
            case "mission/INTERCEPTION" -> "interception";
            case "mission/CLOSE_AIR_SUPPORT" -> "cas";
            case "mission/NAVAL_STRIKE" -> "naval_bomber";
            case "mission/PORT_STRIKE" -> "port_strike";
            case "mission/STRATEGIC_BOMBING" -> "strategic_bomber";
            case "mission/LOGISTICS_STRIKE" -> "attack_logistics";
            case "mission/AIR_SUPPLY" -> "air_supply";
            case "mission/RECON" -> "recon";
            case "mission/NAVAL_PATROL" -> "naval_patrol";
            case "mission/MINELAYING" -> "naval_mines_planting";
            case "mission/MINESWEEPING" -> "naval_mines_sweeping";
            default -> "";
        };
        String icon=IndustryEquipmentDesigns.productionMissionIcon(source);
        return icon.isEmpty()?"map_selector/air":icon;
    }
    private void rowButton(String id,String label,String tooltip,float x,float y){
        boolean offered=view().choices().stream().anyMatch(c->c.id().equals(id));
        var button=UiImageButton.clip(new UiImageButton(label,label,"commander/commands/leader_selection_button/frame_0",x,y,()->submit(id)).offered(offered),listTop,bottom-30);
        button.active=!pending&&offered;
        button.setTooltip(Tooltips.createOfficer(tooltip));choiceButtons.put(id,button);addRenderableWidget(button);
    }
    private void sortBy(int column){descending=sort!=column||!descending;sort=column;scroll=0;rebuildWidgets();}
    private int[] advisorBox(DialogView.Leader leader,int y){return leader.advisorIcon().isEmpty()?new int[]{left+13,y+33,14}:new int[]{left+8,y+23,24};}
    private void skill(GuiGraphicsExtractor g,int value,int x,int y){var text=Component.literal(Integer.toString(value)).withStyle(net.minecraft.ChatFormatting.BOLD);float scale=2;g.pose().pushMatrix();g.pose().translate(x+(20-font.width(text)*scale)/2,y);g.pose().scale(scale);g.text(font,text,0,0,0xFFFFFFFF,false);g.pose().popMatrix();}
    private void label(GuiGraphicsExtractor g,Component text,int x,int y,int w,int h,int color){UiText.marquee(g,font,text,x,y+Math.max(0,(h-font.lineHeight)/2),w,1,color,false,-1);}
    private UiImageButton header(String label,String caption,String image,float x,int column){
        return addRenderableWidget(UiImageButton.sort(label,caption,"commander/officers/gfx_sort_"+image,left+x,top+19.5f,sort==column,descending,()->sortBy(column)));
    }
    @Override protected void init(){
        choiceButtons.clear();longDetails.clear();clearDetail();
        nativeRows=view().tiles().stream().anyMatch(t->t.leader()!=null);rowHeight=nativeRows?49:62;
        if(nativeRows){pane=Math.min(275,width-12);left=Math.clamp(width/2-113,6,Math.max(6,width-pane-6));top=Math.max(HudMenuBar.height(width),height/2-148);bottom=Math.min(height-8,top+304);listTop=top+38;}
        else{left=parent==null?0:UiPanelLayout.width(MenuTab.OFFICER_CORPS,width);top=HudMenuBar.height(width);pane=Math.min(290,width-left-6);if(pane<180){pane=Math.min(290,width-12);left=Math.max(0,width-pane-6);}bottom=Math.min(height-8,top+360);listTop=top+52;}
        addRenderableWidget(UiMenuStyle.close(left+pane-19,top+(nativeRows?2:4.75f),this::onClose));
        rows=view().tiles().stream().filter(t->!t.section().startsWith("configuration/")||!t.detail().isBlank()).toList();
        if(nativeRows){
            var assigned=new UiMenuButton("임명된 지휘관 보기",left+pane-85,top+3,64,14,()->{showAssigned=!showAssigned;scroll=0;rebuildWidgets();}).caption("").background("none").sound("ui.checkbox");
            assigned.setTooltip(Tooltips.createOfficer("임명된 지휘관 보기"));addRenderableWidget(assigned);
            header("기술 정렬","","skill",8,0).setTooltip(Tooltips.createOfficer(UiCommandLabels.text("UNIT_LEADER_SORT_SKILL","")));
            header("고문 역할 정렬","","adviser",21,7).setTooltip(Tooltips.createOfficer(UiCommandLabels.text("UNIT_LEADER_SORT_ADVISOR","")));
            String name=UiCommandLabels.text("UNIT_LEADER_NAME_SORT","이름"),capacity=UiCommandLabels.text("UNIT_LEADER_CAPACITY_SORT","수용량");
            header(name,name,"up_down_button_83x29",47.5f,1);header(capacity,capacity,"up_down_button_83x29",220,6);
            boolean navy=view().image().equals("navy/admirals")||view().tiles().stream().anyMatch(t->t.leader()!=null&&t.leader().role().equals("제독"));
            for(int i=0;i<4;i++)header(List.of("공격","방어",navy?"기동":"계획",navy?"협동":"군수").get(i)+" 정렬","",List.of("attack","defense",navy?"maneuvering":"planning",navy?"coordination":"supply").get(i)+"_trait",161.5f+i*13,2+i);
            search=new EditBox(font,left+100,top+22,58,11,Component.literal("검색"));search.setMaxLength(128);search.setBordered(false);search.setHint(Component.literal("검색"));search.setValue(query);
            search.setResponder(v->{query=v;scroll=0;rebuildWidgets();setFocused(search);});addRenderableWidget(search);
            Comparator<DialogView.Tile> order=switch(sort){case 1->Comparator.comparing(DialogView.Tile::name);case 7->Comparator.<DialogView.Tile>comparingInt(t->t.leader().advisorState()).thenComparingInt(t->t.leader().skill());case 6->Comparator.comparingInt(t->t.leader().capacity());case 2,3,4,5->Comparator.comparingInt(t->t.leader().abilities().get(sort-2));default->Comparator.comparingInt(t->t.leader().skill());};
            if(descending)order=order.reversed();String lower=query.toLowerCase(Locale.ROOT);
            if(sort!=7&&(view().image().equals("commander/group")||view().image().equals("commander/view"))) {
                String preferred=view().image().equals("commander/group")?"원수":"장군";
                var rank=Comparator.<DialogView.Tile>comparingInt(t->t.leader().role().equals(preferred)?0:1);
                order=view().image().equals("commander/group")?order.thenComparing(rank):rank.thenComparing(order);
            }
            rows=view().tiles().stream().filter(t->t.leader()!=null&&(showAssigned||!t.leader().assigned())&&t.name().toLowerCase(Locale.ROOT).contains(lower)).sorted(order).toList();
            var officers=new UiMenuButton(view().image().equals("navy/admirals")?"함선 지휘관 보기":"야전 장교 보기",left+pane-268,bottom-25,131,17,()->submit(view().image().equals("navy/admirals")?"captains":"officers")).background("mio/ui/gfx_button_261x34/frame_0").textShadow(false);officers.active=!pending&&view().choices().stream().anyMatch(c->c.id().equals(view().image().equals("navy/admirals")?"captains":"officers"));choiceButtons.put(view().image().equals("navy/admirals")?"captains":"officers",officers);addRenderableWidget(officers);
            var remove=new UiMenuButton("배정 해제",left+pane-125,bottom-26,111,17,()->submit("remove")).background("mio/ui/gfx_button_221x34/frame_0").textShadow(false);remove.active=!pending;view().tiles().stream().filter(t->t.section().equals("remove")).findFirst().ifPresent(t->remove.setTooltip(Tooltips.createOfficer(UiCommandLabels.withoutShortcuts(t.detail()))));choiceButtons.put("remove",remove);addRenderableWidget(remove);
        }
        int end=nativeRows?bottom-30:bottom;scroll=Math.clamp(scroll,0,nativeRows?maximumScroll():Math.max(0,rows.size()*rowHeight-(end-listTop)));
        for(int i=0;i<rows.size();i++){
            var tile=rows.get(i);int y=listTop+i*rowHeight-scroll;if(nativeRows?y+rowHeight<=listTop||y>=end:y<listTop||y+rowHeight-2>end)continue;
            boolean choice=view().choices().stream().anyMatch(c->c.id().equals(tile.section()));
            if(!nativeRows&&!choice&&Tooltips.exactLines(font,UiCommandLabels.withoutShortcuts(tile.detail()),204).size()>8)longDetails.add(tile.section());
            var button=new UiMenuButton(tile.name(),left+5,Math.max(listTop,y),pane-(nativeRows?20:10),Math.min(y+rowHeight-2,end)-Math.max(listTop,y),()->submit(tile.section())).caption("");button.active=!pending&&choice;button.setTooltip(nativeRows||longDetails.contains(tile.section())?null:Tooltips.createOfficer(UiCommandLabels.withoutShortcuts(tile.detail())));addRenderableWidget(button);if(choice)choiceButtons.put(tile.section(),button);
            if(nativeRows){
                String details=leaderChoice("traits/",tile);
                rowButton(details,"세부 사항",view().choices().stream().filter(c->c.id().equals(details)).map(DialogView.Choice::tooltip).findFirst().orElse("지휘관 세부 사항을 봅니다."),left+165.5f,y+28);
                if(!tile.leader().promotion().isEmpty())rowButton(leaderChoice("promote/",tile),"진급",tile.leader().promotion(),left+213.5f,y+28);
                if(!tile.leader().advisor().isEmpty()){
                    String advisor=leaderChoice("advisor/",tile);
                    int[] box=advisorBox(tile.leader(),y);
                    var control=UiImageButton.clip(new UiMenuButton("장교단 역할",box[0],box[1],box[2],box[2],()->submit(advisor)).caption("").background("none"),listTop,bottom-30);
                    control.active=!pending&&view().choices().stream().anyMatch(c->c.id().equals(advisor));control.setTooltip(Tooltips.createOfficer(tile.leader().advisor()));choiceButtons.put(advisor,control);addRenderableWidget(control);
                }
            }
        }
        if(view().choices().stream().anyMatch(c->c.id().equals("confirm")))addRenderableWidget(new UiMenuButton("확인",left+pane-70,top+28,63,19,()->submit("confirm")));
        if(pending)children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).forEach(w->w.active=false);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        HudVisibility.behind(g,this,mx,my,delta);
        if(nativeRows)UiAssets.draw(g,"commander/ui/panel",left,top,pane,(int)Math.round(pane*607.0/550));else UiMenuStyle.panel(g,left,top,pane,bottom-top+3);UiText.leftSingleLine(g,font,Tooltips.officerText(view().title(),true),left+(nativeRows?10:7),top+(nativeRows?3:0),nativeRows?pane-113:pane-30,nativeRows?14:25,0xFFFFFFFF);
        if(!nativeRows)UiText.centered(g,font,view().body(),left+6,top+27,pane-12,19,UiMenuStyle.MUTED);
        for(var child:children())if(child instanceof net.minecraft.client.gui.components.Renderable widget){if(nativeRows&&child instanceof AbstractWidget b&&b.getY()>=listTop&&b.getY()<bottom-30){g.enableScissor(left+5,listTop,left+pane-12,bottom-30);widget.extractRenderState(g,my>=listTop&&my<bottom-30?mx:-1,my,delta);g.disableScissor();}else widget.extractRenderState(g,mx,my,delta);}
        if(nativeRows){
            UiAssets.draw(g,"commander/commands/generic_checkbox/frame_"+(showAssigned?1:0),left+pane-36,top+3,15,14);
            UiText.marquee(g,font,"임명된 지휘관 보기",left+pane-85,UiText.middleY(top+10,1),48,1,UiMenuStyle.TEXT,false,-1);
        }
        String hovered="";
        if(!overDetail(mx,my))clearDetail();
        int end=nativeRows?bottom-30:bottom;
        if(nativeRows)g.enableScissor(left+5,listTop,left+pane-12,end);
        for(int i=0;i<rows.size();i++){
            var tile=rows.get(i);int y=listTop+i*rowHeight-scroll;if(nativeRows?y+rowHeight<=listTop||y>=end:y<listTop||y+rowHeight-2>end)continue;
            if(nativeRows){
                var leader=tile.leader();
                if(mx>=left+5&&mx<left+pane-15&&my>=y&&my<y+rowHeight-2) {
                    hovered=leader.assignTooltip();
                    if(mx>=left+34&&mx<left+155&&my<y+27||mx>=left+34&&mx<left+67)hovered=UiCommandLabels.withoutShortcuts(tile.detail());
                    if(mx>=left+9&&mx<left+30&&my>=y+5&&my<y+29)hovered=leader.skillTooltip();
                    if(mx>=left+220&&mx<left+260&&my>=y+3&&my<y+25)hovered=leader.capacityTooltip();
                    if(!leader.abilityTooltips().isEmpty()&&mx>=left+161&&mx<left+213&&my>=y+3&&my<y+25)hovered=leader.abilityTooltips().get((mx-left-161)/13);
                }
                String background=leader.role().equals("제독")?"navy":leader.role().equals("원수")?"marshal":"army";
                if(leader.assigned())background+="_assigned";else if(background.equals("army")&&tile.value().equals("사용 불가"))background="army_unavailable";
                UiAssets.draw(g,"commander/ui/"+background,left+6,y,255,49);
                if(tile.value().equals("선택 중"))g.fill(left+6,y+1,left+261,y+47,0x303F6D1D);
                skill(g,leader.skill(),left+9,y+(choiceButtons.get(leaderChoice("advisor/",tile))==null?14:9));
                UiAssets.draw(g,tile.icon(),left+34,y+3,33,44);
                label(g,Tooltips.officerText(leader.role(),true),left+70,y+6,85,9,0xFFFFFFFF);label(g,Tooltips.officerText(tile.name(),true),left+70,y+15,85,9,0xFFFFFFFF);
                for(int a=0;a<4;a++){
                    UiAssets.draw(g,"commander/ui/"+List.of("attack","defense",leader.role().equals("제독")?"maneuver":"planning",leader.role().equals("제독")?"coordination":"logistics").get(a),left+161+a*13,y+5,14,13);
                    UiText.centered(g,font,Integer.toString(leader.abilities().get(a)),left+160+a*13,y+15,15,9,0xFFFFFFFF,false);
                }
                String capacity=Integer.toString(leader.capacity());
                if(leader.role().equals("제독"))UiText.centered(g,font,capacity,left+224,y+5,34,19,0xFFFFFFFF,false);
                else {g.text(font,capacity,left+245-font.width(capacity),y+9,0xFFFFFFFF,false);g.pose().pushMatrix();g.pose().translate(left+246,y+7);g.pose().scale(.375f);UiAssets.draw(g,"commander/commands/medal_collection/frame_0",0,0,16,28);g.pose().popMatrix();}
                for(int traitIndex=0;traitIndex<leader.traitDetails().size();traitIndex++) {
                    var trait=leader.traitDetails().get(traitIndex);int traitX=CountryFlagStack.left(traitIndex,leader.traitDetails().size(),left+70,94,12),visibleWidth=CountryFlagStack.visibleWidth(traitIndex,leader.traitDetails().size(),left+70,94,12);
                    if(!trait.icon().isEmpty())UiAssets.draw(g,trait.icon(),traitX,y+28,12,16);
                    else UiText.centered(g,font,trait.name(),traitX,y+28,12,16,UiMenuStyle.MUTED);
                    if(mx>=traitX&&mx<traitX+visibleWidth&&my>=y+28&&my<y+44)hovered=trait.tooltip();
                }
                for(String prefix:List.of("traits/","promote/","advisor/")){
                    var control=choiceButtons.get(leaderChoice(prefix,tile));
                    if(control!=null){control.extractRenderState(g,mx,my,delta);if(prefix.equals("advisor/")){int[] box=advisorBox(leader,y);UiAssets.drawLeaderControl(g,leader.advisorIcon().isEmpty()?"commander/commands/give_role_leader_strip/frame_0":leader.advisorIcon(),box[0],box[1],box[2],box[2],true);}if(Tooltips.contains(control,mx,my))hovered=prefix.equals("advisor/")?leader.advisor():prefix.equals("promote/")?leader.promotion():"지휘관 세부 사항을 봅니다.";}
                }
            }else{
                if(detailRow<0&&longDetails.contains(tile.section())&&mx>=left+5&&mx<left+pane-10&&my>=y&&my<y+rowHeight-2){detailText=UiCommandLabels.withoutShortcuts(tile.detail());detailRow=i;}
                UiAssets.draw(g,rowIcon(tile),left+8,y+3,43,52);
                if(view().image().equals("mission/batch")&&tile.section().startsWith("unit/")&&font.width(tile.name())>pane-66)UiText.scrollingCell(g,font,Component.literal(tile.name()),left+57,y+5,pane-66,23,UiMenuStyle.TEXT,true);
                else UiText.centered(g,font,tile.name(),left+57,y+5,pane-66,23,UiMenuStyle.TEXT);
                UiText.centered(g,font,tile.value(),left+57,y+30,pane-66,20,tile.value().equals("사용 불가")||tile.value().equals("승진 불가")?0xFFE15B5B:0xFFFFAA00);}
        }
        if(nativeRows)g.disableScissor();
        if(my<listTop||my>=end)hovered="";
        if(nativeRows)scrollbar().draw(g,scroll);
        if(detailRow>=0){detailTooltip=Tooltips.drawOfficerScrollable(g,font,detailText,mx,my,width,height,detailScroll);detailScroll=detailTooltip.scroll();}
        renderedTooltip=hovered;
        if(!hovered.isEmpty())Tooltips.drawExact(g,font,hovered,mx,my);
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event,double dx,double dy) {
        if(dragging){dragScroll(event.y());return true;}
        if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&dev.hoi.client.map.commander.CommanderHud.dragAt(event.x()))return true;
        return super.mouseDragged(event,dx,dy);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if(dragging){dragging=false;return true;}
        if(dev.hoi.client.map.commander.CommanderHud.releaseAt(event.x(),event.button()))return true;
        return super.mouseReleased(event);
    }
    @Override public void removed(){dev.hoi.client.map.commander.CommanderHud.cancelDrag();super.removed();}
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event,boolean twice){
        if(nativeRows&&event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&scrollbar().contains(event.x(),event.y())){if(scrollbar().arrow(event.y())){scroll=scrollbar().step(event.y(),scroll,rowHeight);rebuildWidgets();}else{dragging=true;dragScroll(event.y());}return true;}
        if(nativeRows&&event.y()>=bottom-30&&event.y()<bottom-26)return true;
        if(nativeRows&&event.y()>=listTop&&event.y()<bottom-30&&event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)for(var entry:choiceButtons.entrySet())if((entry.getKey().startsWith("traits/")||entry.getKey().startsWith("promote/")||entry.getKey().startsWith("advisor/"))&&Tooltips.contains(entry.getValue(),event.x(),event.y())){if(entry.getValue().active){entry.getValue().playDownSound(minecraft.getSoundManager());submit(entry.getKey());}return true;}
        if(nativeRows&&!pending&&event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            for(int i=0;i<rows.size();i++) {
                var tile=rows.get(i);int rowY=listTop+i*rowHeight-scroll;
                String choice=leaderChoice("traits/",tile);
                if(rowY<listTop||rowY+rowHeight-2>bottom-20)continue;
                if(event.x()>=left+70&&event.x()<left+165&&event.y()>=rowY+28&&event.y()<rowY+47&&view().choices().stream().anyMatch(c->c.id().equals(choice))) {submit(choice);return true;}
            }
        }
        if(nativeRows&&!pending&&event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&(event.modifiers()&com.mojang.blaze3d.platform.InputConstants.MOD_SHIFT)!=0) {
            for(var tile:rows){var button=choiceButtons.get(tile.section());String deploy=leaderChoice("deploy/",tile);if(button!=null&&button.active&&Tooltips.contains(button,event.x(),event.y())&&view().choices().stream().anyMatch(c->c.id().equals(deploy))){button.playDownSound(minecraft.getSoundManager());submit(deploy);return true;}}
        }
        if((event.modifiers()&com.mojang.blaze3d.platform.InputConstants.MOD_SHIFT)!=0
                &&event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT
                &&view().choices().stream().anyMatch(c->c.id().equals("mission/EXERCISE_UNTIL_TRAINED"))) {
            var exercise=choiceButtons.get("mission/EXERCISE");
            if(exercise!=null&&exercise.active&&exercise.isMouseOver(event.x(),event.y())){submit("mission/EXERCISE_UNTIL_TRAINED");return true;}
        }
if(event.x()<left||event.x()>=left+pane||event.y()<top||event.y()>=bottom){if(parent!=null&&event.x()<unitHudLeft()){onClose();return parent.mouseClicked(event,twice);}return dev.hoi.client.input.InputMapInfo.clickAt(minecraft,event.x(),event.y(),width,height);}return super.mouseClicked(event,twice);}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(detailTooltip!=null&&overDetail(x,y)){detailScroll=Math.clamp(detailScroll-(int)(vertical*3*(font.lineHeight+1)),0,detailTooltip.maxScroll());return true;}
        if(x<left||x>=left+pane)return false;scroll-=(int)(vertical*rowHeight);rebuildWidgets();return true;
    }
    @Override public void onClose(){submit("");dismiss();}
}
