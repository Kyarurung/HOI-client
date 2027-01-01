package dev.hoi.client.screen.decision;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.protocol.decision.DecisionPanelView;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

final class DecisionPanelWindows {
    static final String HEADER="event_header",DECISIONS="countrydecisionview",POLITICS="politics_tab";
    static final int HEADER_WIDTH=3,HEADER_HEIGHT=65,DECISIONS_WIDTH=550;
    private static final double SCALE=.5;
    private static final int WHEEL=40,BAR_WIDTH=9;
    record Window(String id,int x,int y,int width,int height,List<DecisionPanel.Hit> hits,UiScrollBar bar,boolean solid) {
        boolean contains(double mouseX,double mouseY) { return solid?mouseX>=x && mouseX<x+width && mouseY>=y && mouseY<y+height:hit(mouseX,mouseY)!=null; }
        DecisionPanel.Hit hit(double mouseX,double mouseY) {
            for(var hit:hits.reversed())if(hit.contains(mouseX,mouseY))return hit;
            return null;
        }
    }
    private final DecisionPanel panels;
    private final DecisionText text;
    private final Consumer<String> click;
    private final LinkedHashMap<String,DecisionPanelView> stack=new LinkedHashMap<>();
    private final Map<String,double[]> moved=new HashMap<>();
    private final Map<String,Integer> scrolls=new HashMap<>();
    private List<Window> windows=List.of(),header=List.of();
    private String held="";
    private boolean scrolling,received;
    DecisionPanelWindows(DecisionPanel panels,DecisionText text,Consumer<String> click) { this.panels=panels;this.text=text;this.click=click; }
    List<Window> windows() { return windows; }
    boolean covers(double x,double y) { return at(x,y)!=null; }
    private Window at(double x,double y) {
        for(var window:windows.reversed())if(window.contains(x,y))return window;
        return null;
    }
    static boolean under(DecisionPanelView view,String parent) { return view.window()!=null && parent.equals(view.window().parent()); }
    void header(GuiGraphicsExtractor g,Font font,Map<String,String> assets,List<DecisionPanelView> views,double x,double y,double scale,DecisionPanel.Area clip) {
        var shown=new ArrayList<Window>();
        for(var view:views)if(under(view,HEADER))shown.add(attached(g,font,assets,view,x,y,HEADER_WIDTH,HEADER_HEIGHT,scale,clip));
        header=List.copyOf(shown);
    }
    void draw(GuiGraphicsExtractor g,Font font,Map<String,String> assets,List<DecisionPanelView> views,int width,int height,int mx,int my,double x,double y,double scale,String parent,double parentWidth) {
        var names=views.stream().map(DecisionPanelView::scriptedGui).toList();
        stack.keySet().retainAll(names);moved.keySet().retainAll(names);scrolls.keySet().retainAll(names);
        for(var view:views)if(stack.put(view.scriptedGui(),view)==null && received)AudioUiSounds.play(openSound(view.window()));
        received=true;
        if(!names.contains(held))released();
        int top=HudMenuBar.height(width);
        var shown=new ArrayList<>(header);
        for(var view:views)if(under(view,parent)) {
            g.nextStratum();
            shown.add(attached(g,font,assets,view,x,y,parentWidth,(height-y)/scale,scale,null));
        }
        for(var view:stack.values()) {
            if(view.window()!=null && view.window().parent()!=null)continue;
            var root=view.elements().getFirst();var layout=root.layout();
            double sourceWidth=DecisionPanel.measure(layout.width(),0,0),sourceHeight=DecisionPanel.measure(layout.height(),0,0);
            if(sourceWidth<=0 || sourceHeight<=0)continue;
            double free=Math.min(SCALE,Math.min(width/sourceWidth,(height-top)/sourceHeight));
            int high=panels.window(null,font,root,assets,text,0,0,free,0).height(),wide=(int)Math.ceil(sourceWidth*free);
            var place=DecisionPanel.placed(layout,new DecisionPanel.Rect(0,0,width/free,height/free),sourceWidth,sourceHeight);
            var offset=moved.getOrDefault(view.scriptedGui(),new double[2]);
            double left=Math.clamp(place.x()*free+offset[0],0,Math.max(0,width-wide)),start=Math.clamp(place.y()*free+offset[1],top,Math.max(top,height-high));
            offset[0]=left-place.x()*free;offset[1]=start-place.y()*free;
            g.nextStratum();
            String key="decision/"+view.windowName();
            Runnable draw=()->shown.add(window(g,font,assets,view,(int)Math.round(left),(int)Math.round(start),wide,free,true,null));
            var source=source(view.windowName());
            if(source!=null)dev.hoi.client.ui.UiWindowFade.slide(key,source,0,(float)free,g,draw);
            else dev.hoi.client.ui.UiWindowFade.draw(key,fade(view.windowName()),g,draw);
        }
        windows=List.copyOf(shown);
        var window=at(mx,my);
        var hit=window==null || !held.isEmpty()?null:window.hit(mx,my);
        String tooltip=hit==null?"":TooltipDelay.visible(window.id()+"/"+hit.id(),hit.tooltip());
        if(!tooltip.isEmpty())text.tooltip(g,font,tooltip,mx,my,width,height,0);
    }
    static dev.hoi.client.ui.UiSlideSource source(String window) {
        return switch(window==null?"":window.replaceFirst("_container$","")) {
            case "KOR_plp_focus_GUI","TFRKP_GAW_card_select_window"->dev.hoi.client.ui.UiSlideSource.DECISION_WINDOW;
            case "TFR_KOR_Army_Secret_Plan"->dev.hoi.client.ui.UiSlideSource.DECISION_PLAN;
            case "TFR_KOR_Army_Nuclear_Program"->dev.hoi.client.ui.UiSlideSource.DECISION_NUCLEAR_PLAN;
            default->null;
        };
    }
    static int fade(String window) {
        return switch(window==null?"":window.replaceFirst("_container$","")) {
            case "TFRKP_GAW_main_window","TFRKP_GAW_plan_ongoing_window"->280;
            case "TFRKP_GAW_exp_select_popup_window","TFRKP_GAW_plan_set_end_popup_window","KOR_plp_clear_popup_window","KOR_plp_select_popup_window","KOR_plp_chang_lead_faciton_popup_window","KOR_special_strategic_materials_control_room_window"->200;
            case "KOR_ssm_signature_panel","KOR_special_strategic_materials_variant_configuration_window","KOR_special_strategic_materials_grouped_variant_configuration_window"->150;
            case "KOR_special_strategic_materials_keypad_window"->100;
            default->0;
        };
    }
    private Window attached(GuiGraphicsExtractor g,Font font,Map<String,String> assets,DecisionPanelView view,double x,double y,double width,double height,double scale,DecisionPanel.Area clip) {
        var layout=view.elements().getFirst().layout();
        double sourceWidth=DecisionPanel.measure(layout.width(),width,0),sourceHeight=DecisionPanel.measure(layout.height(),height,0);
        var place=DecisionPanel.placed(layout,new DecisionPanel.Rect(0,0,width,height),sourceWidth,sourceHeight);
        return window(g,font,assets,view,pixel(x+place.x()*scale),pixel(y+place.y()*scale),(int)Math.ceil(sourceWidth*scale),scale,sourceWidth>0 && sourceHeight>0,clip);
    }
    static double pixel(double value) {
        double gui=Math.max(1,Minecraft.getInstance().getWindow().getGuiScale());
        return Math.floor(value*gui+1e-6)/gui;
    }
    private Window window(GuiGraphicsExtractor g,Font font,Map<String,String> assets,DecisionPanelView view,double x,double y,int width,double scale,boolean solid,DecisionPanel.Area clip) {
        String id=view.scriptedGui();
        var frame=panels.window(g,font,view.elements().getFirst(),assets,text,x,y,scale,scrolls.getOrDefault(id,0));
        var hits=new ArrayList<DecisionPanel.Hit>();
        for(var hit:frame.hits()) {
            var inside=clip==null?hit:inside(hit,clip);
            if(inside!=null)hits.add(inside);
        }
        UiScrollBar bar=null;
        for(var area:frame.areas())for(var grid:area.element().children()) {
            if(!grid.kind().equals("grid"))continue;
            double gridX=area.left()+value(grid.layout().x())*scale,gridY=area.top()+value(grid.layout().y())*scale,growth=0,lineGrowth=0,bottom=0;
            Double line=null;
            int offset=scrolls.getOrDefault(id,0);
            g.enableScissor(area.x(),area.y(),area.x()+area.width(),area.y()+area.height());
            for(var row:grid.children()) {
                double rowY=value(row.layout().y());
                if(line!=null && rowY!=line) {growth+=lineGrowth;lineGrowth=0;}
                line=rowY;
                double rowTop=gridY+rowY*scale+growth;
                var result=panels.window(g,font,row,assets,text,gridX+value(row.layout().x())*scale,rowTop-offset,scale,0);
                for(var hit:result.hits()) {
                    var inside=inside(hit,area);
                    if(inside!=null && clip!=null)inside=inside(inside,clip);
                    if(inside!=null)hits.add(inside);
                }
                lineGrowth=Math.max(lineGrowth,result.height()-Math.ceil(DecisionPanel.measure(row.layout().height(),0,0)*scale));
                bottom=Math.max(bottom,rowTop+result.height()-area.top());
            }
            g.disableScissor();
            bar=new UiScrollBar(area.x()+area.width()-BAR_WIDTH,area.y(),area.y()+area.height(),area.height(),(int)Math.ceil(bottom)+Math.max(0,(int)Math.round(value(grid.layout().y())*scale)));
            if(offset>bar.maximum())scrolls.put(id,bar.maximum());
            bar.draw(g,offset);
        }
        return new Window(id,(int)Math.floor(x),(int)Math.floor(y),width,frame.height(),List.copyOf(hits),bar,solid);
    }
    private static double value(Double value) { return value==null?0:value; }
    static DecisionPanel.Hit inside(DecisionPanel.Hit hit,DecisionPanel.Area area) {
        int left=Math.max(hit.x(),area.x()),top=Math.max(hit.y(),area.y());
        int right=Math.min(hit.x()+hit.width(),area.x()+area.width()),bottom=Math.min(hit.y()+hit.height(),area.y()+area.height());
        return right<=left || bottom<=top?null:new DecisionPanel.Hit(hit.id(),hit.immediate(),hit.delayed(),left,top,right-left,bottom-top,hit.button(),hit.enabled(),hit.source(),hit.pierce());
    }
    boolean clicked(MouseButtonEvent event,boolean ready) {
        var window=at(event.x(),event.y());
        if(window==null)return false;
        if(event.button()!=InputConstants.MOUSE_BUTTON_LEFT)return true;
        var view=stack.get(window.id());
        boolean free=view==null || view.window()==null || view.window().parent()==null;
        if(free && view!=null && view.window()!=null && view.window().clickToFront())stack.putLast(window.id(),view);
        var bar=window.bar();
        if(bar!=null && bar.contains(event.x(),event.y())) {
            if(bar.arrow(event.y()))scrolls.put(window.id(),bar.step(event.y(),scrolls.getOrDefault(window.id(),0),WHEEL));
            else {held=window.id();scrolling=true;scrolls.put(held,bar.offset(event.y()));}
            return true;
        }
        var hit=window.hit(event.x(),event.y());
        if(hit!=null && !hit.button().isEmpty())press(window,hit,ready,event.hasControlDown() && !event.hasShiftDown() && !event.hasAltDown());
        else if(free && (view==null || view.window()==null || view.window().moveable())) {held=window.id();moved.putIfAbsent(held,new double[2]);}
        return true;
    }
    boolean dragged(MouseButtonEvent event,double dx,double dy) {
        if(held.isEmpty())return false;
        if(!scrolling) {var offset=moved.get(held);offset[0]+=dx;offset[1]+=dy;}
        else for(var window:windows)if(window.id().equals(held) && window.bar()!=null)scrolls.put(held,window.bar().offset(event.y()));
        return true;
    }
    boolean released() {
        boolean used=!held.isEmpty();
        held="";scrolling=false;
        return used;
    }
    boolean scrolled(double x,double y,double vertical) {
        var window=at(x,y);
        if(window==null)return false;
        if(window.bar()!=null)scrolls.put(window.id(),Math.clamp(scrolls.getOrDefault(window.id(),0)-(int)(vertical*WHEEL),0,window.bar().maximum()));
        return true;
    }
    boolean key(KeyEvent event,boolean ready) {
        String key=event.key()==InputConstants.KEY_ESCAPE?"ESCAPE":event.key()==InputConstants.KEY_RETURN?"RETURN":"";
        for(var window:windows.reversed())for(var hit:window.hits())if(!hit.button().isEmpty() && key.equals(hit.source().shortcut())) {
            press(window,hit,ready,false);
            return true;
        }
        return false;
    }
    static String openSound(DecisionPanelView.Window window) { return window!=null && "menu_open_window".equals(window.showSound())?"ui.window_open":""; }
    private void press(Window window,DecisionPanel.Hit hit,boolean ready,boolean control) {
        if(!ready || !hit.enabled())return;
        AudioUiSounds.play(hit.sound());
        click.accept(window.id()+"/"+hit.button()+(control?"/control":""));
    }
}
