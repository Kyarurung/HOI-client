package dev.hoi.client.screen.commander;

import dev.hoi.client.ui.*;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.client.screen.agency.AgencyScreen;
import dev.hoi.client.screen.dialog.*;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.*;
import java.util.*;
import java.util.function.BiConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.resources.Identifier;

public final class CommanderConfirmation extends DialogScreen implements dev.hoi.client.input.InputSidebarMovement.InputMovementScreen {
    private int left,top,pane,panelHeight,scroll,offsetX,offsetY;
    private boolean pending,dragging,moving;
    private net.minecraft.client.gui.screens.Screen parent,restored;
    public void backdrop(net.minecraft.client.gui.screens.Screen value){parent=value;while(value instanceof DialogScreen window&&!DialogCoordinator.commanderWindow(window))value=window.backdrop();restored=value;}
    public net.minecraft.client.gui.screens.Screen restored(){return restored;}
    public net.minecraft.client.gui.screens.Screen parent(){return parent;}
    @Override public net.minecraft.client.gui.screens.Screen backdrop(){return parent instanceof AgencyScreen agency?agency.dismissalBackdrop():parent;}
    @Override public void tick(){if(parent instanceof AgencyScreen agency)agency.tick();}
    @Override public boolean allowsMovement(){return parent instanceof CommanderOverview overview&&overview.allowsMovement();}
    @Override public boolean covers(double x,double y){return x>=left&&x<left+pane&&y>=top&&y<top+panelHeight;}
    private List<net.minecraft.util.FormattedCharSequence> lines=List.of();
    private final Map<String,UiMenuButton> buttons=new HashMap<>();
    public CommanderConfirmation(DialogView view){super(view);}
    public CommanderConfirmation(DialogView view,BiConsumer<DialogView,String> send){super(view,send);}
    public static void ask(String title,String body,Runnable accept){
        String token=UUID.randomUUID().toString();
        var question=new CommanderConfirmation(new DialogView(token,0,DialogView.Kind.COMMANDER,title,"",body,"","mission/army-toolbar","",List.of(),List.of(new DialogView.Choice("cancel",UiCommandLabels.text("PDXO_CANCEL","취소"),""),new DialogView.Choice("confirm","OK",""))),(view,choice)->{
            DialogCoordinator.close(token);if(!choice.equals("cancel"))accept.run();
        });
        question.backdrop(DialogCoordinator.contentScreen());DialogCoordinator.setContent(question);
    }
    static boolean division(DialogView view){return view.image().equals("mission/army-toolbar")||view.image().isEmpty()&&view.tiles().isEmpty()&&List.of("CONFIRMDELETEUNIT","CONFIRMDELETEUNITS","CONFIRMDELETESHIP","CONFIRMCHANGE_UNIT_TEMPLATE","THEATER_GROUP_DISBAND_TITLE").stream().anyMatch(key->view.title().equals(UiCommandLabels.text(key,"")));}
    public static boolean matches(DialogView view){return view.kind()==DialogView.Kind.COMMANDER&&(division(view)||Set.of("commander/advisor-confirm","commander/advisor-promote","commander/medal-confirm","commander/trait-confirm","commander/tactic-confirm","navy/refit-confirm").contains(view.image())||view.tiles().size()==1&&view.tiles().getFirst().section().equals("promote")&&view.choices().stream().anyMatch(c->c.id().equals("cancel")));}
    public AbstractWidget choiceButton(String id){return buttons.get(id);}
    @Override public net.minecraft.network.chat.Component bodyText(){return TooltipKeywordIcons.decorateLines(Tooltips.sourceSpacing(parent instanceof AgencyScreen?Tooltips.officerText(view().body(),false):confirmationText(view().body())),false);}
    private net.minecraft.network.chat.Component confirmationText(String text){
        var result=net.minecraft.network.chat.Component.empty();
        Tooltips.officerText(text,false).visit((style,part)->{result.append(net.minecraft.network.chat.Component.literal(part).withStyle(style.getColor()!=null&&style.getColor().getValue()==Tooltips.BAD?style.withColor(division(view())?0xE8343F:0xC04040):style));return Optional.empty();},net.minecraft.network.chat.Style.EMPTY);
        return result;
    }
    @Override public void update(DialogView next){if(!next.token().equals(view().token())||next.revision()<view().revision()||pending&&next.revision()==view().revision())return;pending=false;super.update(next);}
    @Override protected void init(){
        if(division(view())&&parent==null){parent=new MapCursor();parent.init(width,height);}
        boolean agency=parent instanceof AgencyScreen;
        if(agency&&((AgencyScreen)parent).dismissalBackdrop()!=parent)((AgencyScreen)parent).dismissalBackdrop().init(width,height);
        buttons.clear();pane=Math.min(agency?250:240,width-16);lines=split(bodyText(),agency?pane-50:Math.min(215,pane-25));panelHeight=Math.min(height-16,agency?130:161);left=Math.clamp((width-pane)/2+offsetX,0,width-pane);top=Math.clamp((height-panelHeight)/2+offsetY,0,height-panelHeight);
        scroll=Math.clamp(scroll,0,Math.max(0,height(lines)-bodyHeight()));
        var choices=new ArrayList<>(view().choices());if(view().image().equals("commander/trait-confirm")&&choices.stream().noneMatch(c->c.id().equals("confirm")))choices.add(new DialogView.Choice("confirm","OK",""));
        for(var choice:choices){
            boolean cancel=choice.id().equals("cancel");String label=cancel||view().image().equals("navy/refit-confirm")?choice.label():"OK";var button=new UiMenuButton(label,left+(cancel?45:130),agency?top+panelHeight-29:top+Math.min(125,panelHeight-36),74,agency?19:18,()->choose(choice.id())).background("commander/commands/button_148x34/frame_0").sound(cancel?"ui.close":"ui.click");
            if(agency)button.art(button.getX(),button.getY()+.5f,74,18);
            button.captionedByScreen();button.setMessage(Tooltips.officerText(label,false));button.active=!pending&&view().choices().contains(choice);button.setTooltip(choice.tooltip().isBlank()?null:Tooltips.createOfficer(choice.tooltip()));buttons.put(choice.id(),button);addRenderableWidget(button);
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        HudVisibility.behind(g,this,mx,my,delta);
        if(parent instanceof AgencyScreen){
            UiAssets.nineSlice(g,"occupation/header_frame",left,top,pane,panelHeight,5,.5);
            UiAssets.draw(g,"completion/header",left+1,top+4,pane-2,43);
            UiAssets.draw(g,"completion/research",left+7,top+38,pane-13,61);
            UiAssets.draw(g,"completion/bottom",left+2,top+panelHeight-35,pane-4,36);
            UiText.centered(g,UiNativeFont.HOI_24HEADER.font(),Tooltips.officerText(view().title()),left+36,top+12,175,20,UiMenuStyle.TEXT,false);
            g.enableScissor(left+12,top+38,left+pane-12,top+99);
            rows(g,lines,left,top+60-scroll,pane);
            g.disableScissor();
            for(var child:children())if(child instanceof net.minecraft.client.gui.components.Renderable widget)widget.extractRenderState(g,mx,my,delta);
            for(var button:buttons.values())UiText.centered(g,font,button.getMessage().getString(),button.getX(),button.getY(),button.getWidth(),button.getHeight(),UiMenuStyle.BUTTON,false);
            if(height(lines)>61)scrollbar().draw(g,scroll);
            return;
        }
        drawWindow(g,UiNativeFont.VCR02_20,left,top,pane,panelHeight,view().title(),lines,scroll);
        if(division(view())||height(lines)>panelHeight-89){
            scrollbar().draw(g,scroll);
        }
        for(var child:children())if(child instanceof net.minecraft.client.gui.components.Renderable widget)widget.extractRenderState(g,mx,my,delta);
        for(var button:buttons.values()){var label=button.getMessage().getString();g.text(font,label,button.getX()+(button.getWidth()-font.width(label))/2,button.getY()+(button.getHeight()-font.lineHeight)/2,UiMenuStyle.BUTTON,true);}
    }
    public static List<net.minecraft.util.FormattedCharSequence> split(net.minecraft.network.chat.Component text,int width){return UiNativeFont.VCR02_14.font().split(text,width);}
    public static int height(List<net.minecraft.util.FormattedCharSequence> lines){return (int)Math.ceil(lines.size()*UiNativeFont.VCR02_14.line());}
    private static void rows(GuiGraphicsExtractor g,List<net.minecraft.util.FormattedCharSequence> lines,int left,int y,int pane){
        for(int i=0;i<lines.size();i++)UiText.marquee(g,UiNativeFont.VCR02_14.font(),lines.get(i),left+12,y+i*UiNativeFont.VCR02_14.line(),pane-24,1,UiMenuStyle.TEXT,false,0);
    }
    public static void drawWindow(GuiGraphicsExtractor g,UiNativeFont face,int left,int top,int pane,int panelHeight,String title,List<net.minecraft.util.FormattedCharSequence> lines,int scroll){
        var texture=Identifier.parse("hoi:textures/gui/mio/ui/gfx_tiled_window_pol_goal/frame_0.png");int[] xs={left,left+90,left+pane-90,left+pane},ys={top,top+43,top+panelHeight-43,top+panelHeight};float[] us={0,180f/382,202f/382,1},vs={0,85f/382,297f/382,1};
        for(int row=0;row<3;row++)for(int col=0;col<3;col++)g.blit(texture,xs[col],ys[row],xs[col+1],ys[row+1],us[col],us[col+1],vs[row],vs[row+1]);
        face.draw(g,Tooltips.officerText(title),left+12,top+20.6,pane-24,0xFFFFFFFF,0);
        g.enableScissor(left+12,top+42,left+pane-12,top+panelHeight-44);
        rows(g,lines,left,top+45-scroll,pane);g.disableScissor();
    }
    @Override protected void choose(String id){if(pending||view().choices().stream().noneMatch(c->c.id().equals(id)))return;pending=true;buttons.values().forEach(b->b.active=false);super.choose(id);}
    @Override public void onClose(){choose("cancel");}
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){if(x<left||x>=left+pane||y<top||y>=top+panelHeight)return false;scroll=Math.clamp(scroll-(int)(vertical*33),0,Math.max(0,height(lines)-bodyHeight()));return true;}
    private int bodyHeight(){return parent instanceof AgencyScreen?61:panelHeight-89;}
    private UiScrollBar scrollbar(){return new UiScrollBar(left+pane-13,top+37,top+panelHeight-36,bodyHeight(),height(lines));}
    private void dragBody(double y){scroll=scrollbar().offset(y);}
    @Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent e,boolean twice){if(e.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT){if(parent instanceof AgencyScreen&&e.x()>=left&&e.x()<left+pane&&e.y()>=top&&e.y()<top+35){moving=true;return true;}if(scrollbar().contains(e.x(),e.y())){if(scrollbar().arrow(e.y()))scroll=scrollbar().step(e.y(),scroll,22);else{dragging=true;dragBody(e.y());}return true;}}return super.mouseClicked(e,twice);}
    @Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent e,double dx,double dy){if(moving){offsetX+=(int)Math.round(dx);offsetY+=(int)Math.round(dy);rebuildWidgets();return true;}if(dragging){dragBody(e.y());return true;}return super.mouseDragged(e,dx,dy);}
    @Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent e){if(dragging||moving){dragging=false;moving=false;return true;}return super.mouseReleased(e);}
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event){if(event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_RETURN||event.key()==com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER){view().choices().stream().filter(c->!c.id().equals("cancel")).findFirst().ifPresent(c->choose(c.id()));return true;}return super.keyPressed(event);}
}
