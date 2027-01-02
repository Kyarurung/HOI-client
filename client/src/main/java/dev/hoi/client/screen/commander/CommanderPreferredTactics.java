package dev.hoi.client.screen.commander;

import dev.hoi.client.ui.*;
import dev.hoi.client.map.commander.CommanderBattleTactics;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.dialog.DialogScreen;
import dev.hoi.protocol.dialog.*;
import dev.hoi.protocol.menu.*;
import dev.hoi.client.ui.hud.*;
import dev.hoi.client.ui.tooltip.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import java.util.*;
import java.util.function.Consumer;

public final class CommanderPreferredTactics extends DialogScreen {
    private final Screen parent;
    private final Consumer<DialogPayloads.Action> sender;
    private final Map<String,AbstractWidget> buttons=new HashMap<>();
    private static final int WIDTH=392,HEIGHT=613,DESCRIPTION=66,LIST=125,LIST_END=599,ENTRY=94,COST=318;
    private static final String HEADER="commander/commands/unit_list_header/frame_0";
    private UiMenuStyle.Frame frame;
    private AbstractWidget close;
    private int scroll,filter,tooltipScroll,rowsTop;
    private boolean dragging;
    private boolean pending;
    private int bodyLineCount;
    int bodyLineCount() {return bodyLineCount;}
    int bodyAreaHeight() {return rowsTop-frame.iy(DESCRIPTION);}
    static int background(DialogView.TacticCard tactic) {return (tactic.selected()?3:0)+(tactic.attacking()?1:0);}
    private String hovered="";
    private Tooltips.ScrolledTooltip tooltipBounds;
    public Tooltips.ScrolledTooltip tooltipBounds() {return tooltipBounds;}
    public CommanderPreferredTactics(DialogView view,Screen parent) {this(view,parent,null);}
    public CommanderPreferredTactics(DialogView view,Screen parent,Consumer<DialogPayloads.Action> sender) {super(view);this.parent=parent;this.sender=sender;}
    @Override public Screen backdrop() {return parent;}
    @Override public boolean covers(double x,double y) {return x>=frame.x(0)&&x<frame.x(WIDTH)&&y>=frame.y(0)&&y<frame.y(HEIGHT);}
    public void dismiss() {DialogCoordinator.setContent(parent);}
    public AbstractWidget choiceButton(String id) {return buttons.get(id);}
    private List<DialogView.Tile> rows() {return view().tiles().stream().filter(t->t.tactic()!=null&&(filter==0||t.tactic().attacking()==(filter==1))).toList();}
    private int entry() {return frame.len(ENTRY);}
    private double row(int index) {return (rowsTop-scroll-frame.y()+index*entry())/frame.scale();}
    @Override public void update(DialogView next) {
        if(!next.token().equals(view().token())||next.revision()<view().revision()||pending&&next.revision()==view().revision())return;
        pending=false;super.update(next);
    }
    private void submit(String id) {
        if(pending||view().token().isEmpty()||sender==null&&!ClientPlayNetworking.canSend(DialogPayloads.Action.TYPE))return;
        pending=true;buttons.values().forEach(button->button.active=false);
        var action=new DialogPayloads.Action(view().token(),view().revision(),id);
        if(sender!=null)sender.accept(action);else ClientPlayNetworking.send(action);
    }
    @Override protected void init() {
        var units=new UiUnits(width,height,Math.min(1f,Math.max(.1f,(height-HudMenuBar.height(width)-6)/306.5f)));
        boolean leader=view().kind()==DialogView.Kind.COMMANDER;
        int left=leader?Math.max(units.size(3),width/2-units.size(364)):UiPanelLayout.width(MenuTab.OFFICER_CORPS,width),top=leader?Math.max(HudMenuBar.height(width),height/2-units.size(209)):HudMenuBar.height(width);
        if(left+units.size(196)>width-units.size(3))left=Math.max(units.size(3),width-units.size(199));
        if(top+units.size(306.5)>height-units.size(3))top=Math.max(units.size(3),height-units.size(309.5));
        frame=new UiMenuStyle.Frame(left,top,units.scale()*.5f);
        bodyLineCount=body().size();rowsTop=Math.max(frame.iy(LIST),(int)Math.ceil(frame.iy(DESCRIPTION)+bodyLineCount*UiNativeFont.VCR02_16.line())+frame.len(6));
        buttons.clear();tooltipBounds=null;close=addRenderableWidget(UiMenuStyle.close("raids/gfx_closebutton_small/frame_0",frame.x(361),frame.y(5),frame.size(26),frame.size(26),this::onClose));
        for(int i=0;i<3;i++) {
            int next=i;var tab=new UiMenuButton(List.of("모두","공격","방어").get(i),frame.ix(15+105*i),frame.iy(35),frame.len(100),frame.len(29),()->{filter=next;scroll=0;rebuildWidgets();}).caption("");
            buttons.put("filter/"+i,tab);addRenderableWidget(tab);
        }
        var rows=rows();scroll=Math.clamp(scroll,0,scrollbar().maximum());
        for(int i=0;i<rows.size();i++) {
            var row=rows.get(i);int py=frame.iy(row(i)),maximum=frame.iy(LIST_END);
            if(py+entry()<=rowsTop||py>=maximum)continue;
            var button=UiImageButton.clip(new UiMenuButton(row.name(),frame.ix(13),py,frame.len(350),entry(),()->submit(row.section())).caption(""),rowsTop,maximum);
            button.setTooltip(null);button.active=!pending&&view().choices().stream().anyMatch(choice->choice.id().equals(row.section()));
            buttons.put(row.section(),button);addRenderableWidget(button);
        }
    }
    private List<net.minecraft.util.FormattedCharSequence> body() {return Tooltips.split(UiNativeFont.VCR02_16.font(),TooltipKeywordIcons.decorateLines(Tooltips.officerText(view().body()),false),frame.len(340));}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        HudVisibility.behind(g,this,mx,my,delta);
        frame.tile(g,"commander/commands/tiled_window_1b_border/frame_0",0,0,WIDTH,HEIGHT,64,UiMenuStyle.TILE);
        frame.art(g,HEADER,0,2);
        UiMenuStyle.title(g,UiNativeFont.VCR02_18.font(),frame,view().title(),0,UiAssets.visibleCenter(HEADER,2,35),358,0,UiMenuStyle.TEXT);
        close.extractRenderState(g,mx,my,delta);
        for(int i=0;i<3;i++) {
            String art="tactic/ui/filter/frame_"+(filter==i?0:1);
            frame.art(g,art,15+105*i,35);
            UiMenuStyle.text(g,font,frame,buttons.get("filter/"+i).getMessage(),33+105*i,UiAssets.visibleCenter(art,35,29),64,0,UiMenuStyle.BUTTON);
        }
        var lines=body();
        UiText.rows(g,UiNativeFont.VCR02_16.font(),lines,frame.ix(20),frame.iy(DESCRIPTION),frame.size(340),UiMenuStyle.TEXT,-1);
        String tooltip="";var rows=rows();g.enableScissor(frame.ix(13),rowsTop,frame.ix(367),frame.iy(LIST_END));
        for(int i=0;i<rows.size();i++) {
            var row=rows.get(i);var tactic=row.tactic();var button=buttons.get(row.section());if(button==null)continue;
            double py=row(i);
            CommanderBattleTactics.entry(g,frame,py,background(tactic),row.icon(),tactic.unlocked()&&!row.value().startsWith("§c"),row.name(),tactic.phase(),tactic.effects(),!tactic.unlocked());
            if(!row.value().isEmpty())cost(g,row.value(),py+45);
            if(Tooltips.contains(button,mx,my))tooltip=tactic.unlocked()?"§H"+row.name()+"§!\n"+row.detail():row.detail();
        }
        g.disableScissor();
        scrollbar().draw(g,scroll);
        if(!tooltip.equals(hovered)){hovered=tooltip;tooltipScroll=0;}
        tooltipBounds=tooltip.isEmpty()?null:Tooltips.drawSourceScrollable(g,tooltip,mx,my,width,height,tooltipScroll);
        if(tooltipBounds!=null)tooltipScroll=tooltipBounds.scroll();
    }
    private void cost(GuiGraphicsExtractor g,String value,double center) {
        String icon="hud/command_power";var text=Tooltips.panelText(value);
        double number=UiMenuStyle.numberWidth(UiNativeFont.HOI_18MBS.font(),frame,text),x=COST-(number+2+UiAssets.imageSize(icon)[0])/2;
        UiMenuStyle.number(g,UiNativeFont.HOI_18MBS.font(),frame,text,x,center,UiMenuStyle.TEXT);
        frame.art(g,icon,x+number+2,center-UiAssets.visibleCenter(icon));
    }
    private UiScrollBar scrollbar(){return new UiScrollBar(frame.ix(366),rowsTop,frame.iy(LIST_END),frame.iy(LIST_END)-rowsTop,rows().size()*entry());}
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event,boolean twice){if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&parent instanceof CommanderTraits traits&&!covers(event.x(),event.y())&&traits.covers(event.x(),event.y())){onClose();return traits.mouseClicked(event,twice);}if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT&&scrollbar().contains(event.x(),event.y())){if(scrollbar().arrow(event.y()))scroll=scrollbar().step(event.y(),scroll,entry());else{dragging=true;scroll=scrollbar().offset(event.y());}rebuildWidgets();return true;}return super.mouseClicked(event,twice);}
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event,double dx,double dy){if(dragging){scroll=scrollbar().offset(event.y());rebuildWidgets();return true;}return super.mouseDragged(event,dx,dy);}
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event){if(dragging){dragging=false;return true;}return super.mouseReleased(event);}
    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double vertical) {
        if(!hovered.isEmpty()&&com.mojang.blaze3d.platform.InputConstants.isKeyDown(com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT)){tooltipScroll-=(int)(vertical*frame.len(30));return true;}
        if(parent instanceof CommanderTraits traits&&!covers(mx,my))return traits.mouseScrolled(mx,my,horizontal,vertical);
        if(!covers(mx,my)||my<rowsTop||my>frame.y(LIST_END))return false;
        scroll-=(int)(vertical*entry()/2);rebuildWidgets();return true;
    }
    @Override protected void choose(String choice) {submit(choice);}
    @Override public void onClose() {submit("");dismiss();}
}
