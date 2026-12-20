package dev.hoi.client.screen.decision;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.ui.UiScrollBar;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.decision.DecisionPanelView;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

final class DecisionPanelWindows {
    private static final double SCALE=.5;
    private static final int WHEEL=40,BAR_WIDTH=9;
    record Window(String id,int x,int y,int width,int height,List<DecisionPanel.Hit> hits,UiScrollBar bar) {
        boolean contains(double mouseX,double mouseY) { return mouseX>=x && mouseX<x+width && mouseY>=y && mouseY<y+height; }
        DecisionPanel.Hit hit(double mouseX,double mouseY) {
            for(var hit:hits.reversed())if(mouseX>=hit.x() && mouseX<hit.x()+hit.width() && mouseY>=hit.y() && mouseY<hit.y()+hit.height())return hit;
            return null;
        }
    }
    private final DecisionPanel panels;
    private final DecisionText text;
    private final Consumer<String> click;
    private final LinkedHashMap<String,DecisionPanelView> stack=new LinkedHashMap<>();
    private final Map<String,double[]> moved=new HashMap<>();
    private final Map<String,Integer> scrolls=new HashMap<>();
    private List<Window> windows=List.of();
    private String held="";
    private boolean scrolling,received;
    DecisionPanelWindows(DecisionPanel panels,DecisionText text,Consumer<String> click) { this.panels=panels;this.text=text;this.click=click; }
    List<Window> windows() { return windows; }
    boolean covers(double x,double y) { return at(x,y)!=null; }
    private Window at(double x,double y) {
        for(var window:windows.reversed())if(window.contains(x,y))return window;
        return null;
    }
    void draw(GuiGraphicsExtractor g,Font font,Map<String,String> assets,List<DecisionPanelView> views,int width,int height,int mx,int my) {
        var names=views.stream().map(DecisionPanelView::scriptedGui).toList();
        stack.keySet().retainAll(names);moved.keySet().retainAll(names);scrolls.keySet().retainAll(names);
        for(var view:views)if(stack.put(view.scriptedGui(),view)==null && received)AudioUiSounds.play(openSound(view.window()));
        received=true;
        if(!names.contains(held))released();
        int top=HudMenuBar.height(width);
        var shown=new ArrayList<Window>();
        for(var view:stack.values()) {
            var root=view.elements().getFirst();var layout=root.layout();
            double sourceWidth=DecisionPanel.measure(layout.width(),0,0),sourceHeight=DecisionPanel.measure(layout.height(),0,0);
            if(sourceWidth<=0 || sourceHeight<=0)continue;
            double scale=Math.min(SCALE,Math.min(width/sourceWidth,(height-top)/sourceHeight));
            int high=panels.window(null,font,root,assets,text,0,0,scale).height(),wide=(int)Math.ceil(sourceWidth*scale);
            var place=DecisionPanel.placed(layout,new DecisionPanel.Rect(0,0,width/scale,height/scale),sourceWidth,sourceHeight);
            var offset=moved.getOrDefault(view.scriptedGui(),new double[2]);
            double left=Math.clamp(place.x()*scale+offset[0],0,Math.max(0,width-wide)),start=Math.clamp(place.y()*scale+offset[1],top,Math.max(top,height-high));
            offset[0]=left-place.x()*scale;offset[1]=start-place.y()*scale;
            g.nextStratum();
            shown.add(window(g,font,assets,view,(int)Math.round(left),(int)Math.round(start),wide,scale));
        }
        windows=List.copyOf(shown);
        var window=at(mx,my);
        var hit=window==null || !held.isEmpty()?null:window.hit(mx,my);
        String tooltip=hit==null?"":ProtocolTooltip.delayed(hit.immediate(),"",hit.delayed());
        if(!tooltip.isEmpty())text.tooltip(g,font,tooltip,mx,my,width,height,0);
    }
    private Window window(GuiGraphicsExtractor g,Font font,Map<String,String> assets,DecisionPanelView view,int x,int y,int width,double scale) {
        String id=view.scriptedGui();
        var frame=panels.window(g,font,view.elements().getFirst(),assets,text,x,y,scale);
        var hits=new ArrayList<>(frame.hits());
        UiScrollBar bar=null;
        for(var area:frame.areas())for(var grid:area.element().children()) {
            if(!grid.kind().equals("grid"))continue;
            int inset=length(grid.layout().y(),scale),rowX=area.x()+length(grid.layout().x(),scale),at=inset,offset=scrolls.getOrDefault(id,0);
            g.enableScissor(area.x(),area.y(),area.x()+area.width(),area.y()+area.height());
            for(var row:grid.children()) {
                var result=panels.window(g,font,row,assets,text,rowX,area.y()+at-offset,scale);
                for(var hit:result.hits()) {
                    var inside=inside(hit,area);
                    if(inside!=null)hits.add(inside);
                }
                at+=result.height();
            }
            g.disableScissor();
            bar=new UiScrollBar(area.x()+area.width()-BAR_WIDTH,area.y(),area.y()+area.height(),area.height(),at+inset);
            if(offset>bar.maximum())scrolls.put(id,bar.maximum());
            bar.draw(g,offset);
        }
        return new Window(id,x,y,width,frame.height(),List.copyOf(hits),bar);
    }
    private static int length(Double value,double scale) { return value==null?0:(int)Math.round(value*scale); }
    static DecisionPanel.Hit inside(DecisionPanel.Hit hit,DecisionPanel.Area area) {
        int left=Math.max(hit.x(),area.x()),top=Math.max(hit.y(),area.y());
        int right=Math.min(hit.x()+hit.width(),area.x()+area.width()),bottom=Math.min(hit.y()+hit.height(),area.y()+area.height());
        return right<=left || bottom<=top?null:new DecisionPanel.Hit(hit.id(),hit.immediate(),hit.delayed(),left,top,right-left,bottom-top,hit.button(),hit.enabled(),hit.source());
    }
    boolean clicked(MouseButtonEvent event,boolean ready) {
        var window=at(event.x(),event.y());
        if(window==null)return false;
        if(event.button()!=InputConstants.MOUSE_BUTTON_LEFT)return true;
        var view=stack.get(window.id());
        if(view.window()!=null && view.window().clickToFront())stack.putLast(window.id(),view);
        var bar=window.bar();
        if(bar!=null && bar.contains(event.x(),event.y())) {
            if(bar.arrow(event.y()))scrolls.put(window.id(),bar.step(event.y(),scrolls.getOrDefault(window.id(),0),WHEEL));
            else {held=window.id();scrolling=true;scrolls.put(held,bar.offset(event.y()));}
            return true;
        }
        var hit=window.hit(event.x(),event.y());
        if(hit!=null && !hit.button().isEmpty())press(window,hit,ready);
        else if(view.window()==null || view.window().moveable()) {held=window.id();moved.putIfAbsent(held,new double[2]);}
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
            press(window,hit,ready);
            return true;
        }
        return false;
    }
    static String openSound(DecisionPanelView.Window window) { return window!=null && "menu_open_window".equals(window.showSound())?"ui.window_open":""; }
    private void press(Window window,DecisionPanel.Hit hit,boolean ready) {
        if(!ready || !hit.enabled())return;
        AudioUiSounds.play(hit.sound());
        click.accept(window.id()+"/"+hit.button());
    }
}
