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
    private static final Set<String> LISTS=Set.of("commander/view","commander/group","navy/admirals");
    private static final int ROW=49;
    private final Screen parent;
    private final Consumer<DialogPayloads.Action> sender;
    private boolean pending,descending=true,showAssigned=true;
    public static boolean matches(DialogView view){return view.kind()==DialogView.Kind.COMMANDER&&LISTS.contains(view.image());}
    private String leaderChoice(String prefix,DialogView.Tile tile){return prefix+(tile.section().startsWith("admiral/")?tile.section().substring(8):tile.section());}
    private int left,top,pane,bottom,scroll,listTop,sort;
    private boolean dragging;
    private UiScrollBar scrollbar(){return new UiScrollBar(left+pane-11,listTop-1,bottom-30,bottom-30-listTop,rows.size()*ROW);}
    private int maximumScroll(){return scrollbar().maximum();}
    private void dragScroll(double mouseY){scroll=scrollbar().offset(mouseY);rebuildWidgets();}
    private String query="",renderedTooltip="";
    String renderedTooltip(){return renderedTooltip;}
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
        choiceButtons.clear();
        pane=Math.min(275,width-12);left=Math.clamp(width/2-113,6,Math.max(6,width-pane-6));top=Math.max(HudMenuBar.height(width),height/2-148);bottom=Math.min(height-8,top+304);listTop=top+38;
        addRenderableWidget(UiMenuStyle.close(left+pane-19,top+2,this::onClose));
        var assigned=new UiMenuButton("임명된 지휘관 보기",left+pane-85,top+3,64,14,()->{showAssigned=!showAssigned;scroll=0;rebuildWidgets();}).caption("").background("none").sound("ui.checkbox");
        assigned.setTooltip(Tooltips.createOfficer("임명된 지휘관 보기"));addRenderableWidget(assigned);
        header("기술 정렬","","skill",8,0).setTooltip(Tooltips.createOfficer(UiCommandLabels.text("UNIT_LEADER_SORT_SKILL","")));
        header("고문 역할 정렬","","adviser",21,7).setTooltip(Tooltips.createOfficer(UiCommandLabels.text("UNIT_LEADER_SORT_ADVISOR","")));
        String name=UiCommandLabels.text("UNIT_LEADER_NAME_SORT","이름"),capacity=UiCommandLabels.text("UNIT_LEADER_CAPACITY_SORT","수용량");
        header(name,name,"up_down_button_83x29",47.5f,1);header(capacity,capacity,"up_down_button_83x29",220,6);
        boolean navy=view().image().equals("navy/admirals")||view().tiles().stream().anyMatch(t->t.leader()!=null&&t.leader().role().equals("제독"));
        for(int i=0;i<4;i++)header(List.of("공격","방어",navy?"기동":"계획",navy?"협동":"군수").get(i)+" 정렬","",List.of("attack","defense",navy?"maneuvering":"planning",navy?"coordination":"supply").get(i)+"_trait",161.5f+i*13,2+i);
        search=new EditBox(font,left+100,top+22,58,11,Component.literal("검색"));search.setMaxLength(128);search.setBordered(false);search.setHint(Component.literal("검색").withStyle(net.minecraft.ChatFormatting.WHITE));search.setValue(query);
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
        var remove=new UiMenuButton("배정 해제",left+pane-125,bottom-25,111,18,()->submit("remove")).background("mio/ui/gfx_button_221x34/frame_0").art(left+pane-125,bottom-25,110.5f,18).textShadow(false);remove.active=!pending;view().tiles().stream().filter(t->t.section().equals("remove")).findFirst().ifPresent(t->remove.setTooltip(Tooltips.createOfficer(UiCommandLabels.withoutShortcuts(t.detail()))));choiceButtons.put("remove",remove);addRenderableWidget(remove);
        int end=bottom-30;scroll=Math.clamp(scroll,0,maximumScroll());
        for(int i=0;i<rows.size();i++){
            var tile=rows.get(i);int y=listTop+i*ROW-scroll;if(y+ROW<=listTop||y>=end)continue;
            boolean choice=view().choices().stream().anyMatch(c->c.id().equals(tile.section()));
            var button=new UiMenuButton(tile.name(),left+5,Math.max(listTop,y),pane-20,Math.min(y+ROW-2,end)-Math.max(listTop,y),()->submit(tile.section())).caption("").background("none");button.setTooltip(null);button.active=!pending&&choice;addRenderableWidget(button);if(choice)choiceButtons.put(tile.section(),button);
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
        if(pending)children().stream().filter(c->c instanceof AbstractWidget).map(c->(AbstractWidget)c).forEach(w->w.active=false);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        HudVisibility.behind(g,this,mx,my,delta);
        UiAssets.draw(g,"commander/ui/panel",left,top,pane,(int)Math.round(pane*607.0/550));
        UiText.leftSingleLine(g,font,Tooltips.officerText(view().title(),true),left+10,top+3,pane-113,14,0xFFFFFFFF);
        for(var child:children())if(child instanceof net.minecraft.client.gui.components.Renderable widget){if(child instanceof AbstractWidget b&&b.getY()>=listTop&&b.getY()<bottom-30){g.enableScissor(left+5,listTop,left+pane-12,bottom-30);widget.extractRenderState(g,my>=listTop&&my<bottom-30?mx:-1,my,delta);g.disableScissor();}else widget.extractRenderState(g,mx,my,delta);}
        UiAssets.draw(g,"commander/commands/generic_checkbox/frame_"+(showAssigned?1:0),left+pane-36,top+3,15,14);
        UiText.marquee(g,font,"임명된 지휘관 보기",left+pane-85,UiText.middleY(top+10,1),48,1,UiMenuStyle.TEXT,false,-1);
        String hovered="";
        int end=bottom-30;
        g.enableScissor(left+5,listTop,left+pane-12,end);
        for(int i=0;i<rows.size();i++){
            var tile=rows.get(i);int y=listTop+i*ROW-scroll;if(y+ROW<=listTop||y>=end)continue;
            var leader=tile.leader();
            if(mx>=left+5&&mx<left+pane-15&&my>=y&&my<y+ROW-2) {
                hovered=leader.assignTooltip();
                if(mx>=left+34&&mx<left+155&&my<y+27||mx>=left+34&&mx<left+67)hovered=UiCommandLabels.withoutShortcuts(tile.detail());
                if(mx>=left+9&&mx<left+30&&my>=y+5&&my<y+29)hovered=leader.skillTooltip();
                if(mx>=left+220&&mx<left+260&&my>=y+3&&my<y+25)hovered=leader.capacityTooltip();
                if(!leader.abilityTooltips().isEmpty()&&mx>=left+161&&mx<left+213&&my>=y+3&&my<y+25)hovered=leader.abilityTooltips().get((mx-left-161)/13);
            }
            String background=leader.role().equals("제독")?"navy":leader.role().equals("원수")?"marshal":"army";
            if(leader.assigned())background+="_assigned";else if(background.equals("army")&&view().choices().stream().noneMatch(c->c.id().equals(tile.section())))background="army_unavailable";
            UiAssets.draw(g,"commander/ui/"+background,left+6,y,255,49);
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
        }
        g.disableScissor();
        if(my<listTop||my>=end)hovered="";
        scrollbar().draw(g,scroll);
        renderedTooltip=hovered;
        if(!hovered.isEmpty())Tooltips.drawExact(g,font,hovered,mx,my);
    }
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event,double dx,double dy) {
        if(dragging){dragScroll(event.y());return true;}
        if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&dev.hoi.client.map.commander.CommanderHud.dragAt(event.x(),event.y()))return true;
        return super.mouseDragged(event,dx,dy);
    }
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        if(dragging){dragging=false;return true;}
        if(dev.hoi.client.map.commander.CommanderHud.releaseAt(event.x(),event.y(),event.button()))return true;
        return super.mouseReleased(event);
    }
    @Override public void removed(){dev.hoi.client.map.commander.CommanderHud.cancelDrag();super.removed();}
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event,boolean twice){
        if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&scrollbar().contains(event.x(),event.y())){if(scrollbar().arrow(event.y())){scroll=scrollbar().step(event.y(),scroll,ROW);rebuildWidgets();}else{dragging=true;dragScroll(event.y());}return true;}
        if(event.y()>=bottom-30&&event.y()<bottom-25)return true;
        if(event.y()>=listTop&&event.y()<bottom-30&&event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)for(var entry:choiceButtons.entrySet())if((entry.getKey().startsWith("traits/")||entry.getKey().startsWith("promote/")||entry.getKey().startsWith("advisor/"))&&Tooltips.contains(entry.getValue(),event.x(),event.y())){if(entry.getValue().active){entry.getValue().playDownSound(minecraft.getSoundManager());submit(entry.getKey());}return true;}
        if(!pending&&event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            for(int i=0;i<rows.size();i++) {
                var tile=rows.get(i);int rowY=listTop+i*ROW-scroll;
                String choice=leaderChoice("traits/",tile);
                if(rowY<listTop||rowY+ROW-2>bottom-20)continue;
                if(event.x()>=left+70&&event.x()<left+165&&event.y()>=rowY+28&&event.y()<rowY+47&&view().choices().stream().anyMatch(c->c.id().equals(choice))) {submit(choice);return true;}
            }
        }
        if(!pending&&event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&(event.modifiers()&com.mojang.blaze3d.platform.InputConstants.MOD_SHIFT)!=0) {
            for(var tile:rows){var button=choiceButtons.get(tile.section());String deploy=leaderChoice("deploy/",tile);if(button!=null&&button.active&&Tooltips.contains(button,event.x(),event.y())&&view().choices().stream().anyMatch(c->c.id().equals(deploy))){button.playDownSound(minecraft.getSoundManager());submit(deploy);return true;}}
        }
        if(event.x()<left||event.x()>=left+pane||event.y()<top||event.y()>=bottom){if(parent!=null&&event.x()<unitHudLeft()){onClose();return parent.mouseClicked(event,twice);}return dev.hoi.client.input.InputMapInfo.clickAt(minecraft,event.x(),event.y(),width,height);}return super.mouseClicked(event,twice);}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(x<left||x>=left+pane)return false;scroll-=(int)(vertical*ROW);rebuildWidgets();return true;
    }
    @Override public void onClose(){submit("");dismiss();}
}
