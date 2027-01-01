package dev.hoi.client.screen.decision;

import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiMenuStyle;
import dev.hoi.client.ui.UiSlideSource;
import dev.hoi.client.ui.UiSpriteMotion;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.UiWindowFade;
import dev.hoi.protocol.decision.DecisionPanelView;
import java.io.DataInputStream;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

public final class DecisionPanel {
    public record Hit(String id,String immediate,String delayed,int x,int y,int width,int height,String button,boolean enabled,DecisionPanelView.Layout source,Pierce pierce) {
        String sound() { return switch(Objects.requireNonNullElse(source.clickSound(),"")) {case "click_close" -> "ui.close";case "tno_page_flip" -> "ui.page_flip";default -> "ui.click";}; }
        public String tooltip() { return dev.hoi.protocol.ProtocolTooltip.delayed(immediate,immediate.isEmpty()?"":"\n--------------\n",delayed); }
        public boolean contains(double mouseX,double mouseY) { return mouseX>=x && mouseX<x+width && mouseY>=y && mouseY<y+height && (pierce==null || !pierce.clear(mouseX,mouseY)); }
    }
    record Mask(int width,int height,BitSet clear) {}
    record Pierce(Mask mask,double x,double y,double width,double height,int offset,int frameWidth) {
        boolean clear(double mouseX,double mouseY) {
            int column=offset+(int)Math.floor((mouseX-x)/width*frameWidth),row=(int)Math.floor((mouseY-y)/height*mask.height());
            return column>=0 && row>=0 && column<mask.width() && row<mask.height() && mask.clear().get(row*mask.width()+column);
        }
    }
    record Area(DecisionPanelView.Element element,int x,int y,int width,int height,double left,double top) {}
    public record Result(int height,List<Hit> hits,List<Area> areas) {}
    record Rect(double x,double y,double width,double height) {
        Rect intersect(Rect other) {
            double left=Math.max(x,other.x),top=Math.max(y,other.y);
            return new Rect(left,top,Math.max(0,Math.min(x+width,other.x+other.width)-left),Math.max(0,Math.min(y+height,other.y+other.height)-top));
        }
        Rect band(double cut,double need,boolean grow) {
            if(y>=cut)return new Rect(x,y+need,width,height);
            return grow && y+height>cut?new Rect(x,y,width,height+need):this;
        }
    }
    record Draw(DecisionPanelView.Element element,Rect bounds,Rect clip,Rect box,String path,double fontScale,double lineHeight,double[] rows) {
        Rect visible(double enlarged,double lift) {
            var area=box==null?clip:clip.intersect(new Rect(box.x(),box.y(),box.width(),box.height()*enlarged));
            return lift<0 && area.height()>0 && bounds.y()>=clip.y()?new Rect(area.x(),area.y()+lift,area.width(),area.height()-lift):area;
        }
    }
    record Ink(double left,double right,double bottom,double below,double top) {}
    record Lines(List<FormattedCharSequence> text,double[] tops) {}
    static final String MIDDLE_TITLE="TFR_KOR_LJS_blue_marble_map_title_container_textbox",MIDDLE_LINE="KOR_special_strategic_materials_grouped_variant_desc";
    private static final String SIGNATURE="KOR_ssm_signature_panel";
    private static final double HANGUL_TOP=1,HANGUL_MIDDLE=4.5,HANGUL_BOTTOM=8;
    private static final Rect MIDDLE_LINE_HEAD=new Rect(0,32,560,31),MIDDLE_LINE_BAND=new Rect(0,77,560,26);
    private static final int WINDOW_BLEED=16;
    private record FontMetrics(double size,double lineHeight,int color) {}
    private final Map<String,int[]> dimensions=new HashMap<>();
    private final Map<String,FontMetrics> fonts=new HashMap<>();
    private record Progress(String foreground,String background,int width,int height,boolean horizontal,double scale,String effect) {}
    private final Map<String,Progress> progress=new HashMap<>();
    private final Map<String,int[]> lineRuns=new HashMap<>();
    private record Cornered(int border,int borderY,boolean tiling) {}
    private final Map<String,Cornered> cornered=new HashMap<>();
    private record Animation(int frames,double fps,boolean looping) {}
    private final Map<String,Animation> animations=new HashMap<>();
    private final Map<String,long[]> clocks=new HashMap<>();
    private record Slide(double step,double seconds) {}
    private final Map<String,Slide> slides=new HashMap<>();
    private final Map<String,double[]> slid=new HashMap<>();
    private final Set<String> pierced=new HashSet<>();
    private final Map<String,Mask> masks=new HashMap<>();
    private record Fraction(int frames,int width,int height) {
        int frameWidth() { return (int)(1f/frames*width); }
    }
    private final Map<String,Fraction> fractions=new HashMap<>();
    private String owner="";
    private double scrollTop;
    private final DecisionRadial radial=new DecisionRadial();
    private final DecisionPanelBand bands=new DecisionPanelBand();
    public static Map<String,String> sprites(com.google.gson.JsonObject root) {
        var result=new HashMap<String,String>();
        if(root.get("sprites") instanceof com.google.gson.JsonObject entries)for(var entry:entries.entrySet()) {
            String path=entry.getValue().getAsString();
            if(path.matches("[a-z0-9_/.-]+") && !path.contains(".."))result.put(entry.getKey(),path);
        }
        return Map.copyOf(result);
    }
    public void assets(com.google.gson.JsonObject root) {
        radial.configure(root);bands.clear();dimensions.clear();fonts.clear();progress.clear();lineRuns.clear();cornered.clear();animations.clear();slides.clear();pierced.clear();masks.clear();fractions.clear();
        if(root.get("transparenceChecks") instanceof com.google.gson.JsonArray names)for(var name:names)pierced.add(name.getAsString());
        if(root.get("fractionalFrames") instanceof com.google.gson.JsonObject entries)for(var entry:entries.entrySet()) {
            var value=entry.getValue().getAsJsonObject();int frames=value.get("frames").getAsInt(),width=value.get("width").getAsInt(),height=value.get("height").getAsInt();
            if(frames>1 && frames<=64 && width>=frames && width<=4096 && height>0 && height<=4096)fractions.put(entry.getKey(),new Fraction(frames,width,height));
        }
        if(root.get("animations") instanceof com.google.gson.JsonObject entries)for(var entry:entries.entrySet()) {
            var value=entry.getValue().getAsJsonObject();int frames=value.get("frames").getAsInt();double fps=value.get("fps").getAsDouble();
            if(frames>1 && frames<=256 && Double.isFinite(fps) && fps>0 && fps<=240)animations.put(entry.getKey(),new Animation(frames,fps,value.get("looping").getAsBoolean()));
        }
        if(root.get("slides") instanceof com.google.gson.JsonObject entries)for(var entry:entries.entrySet()) {
            var value=entry.getValue().getAsJsonObject();double step=value.get("step").getAsDouble(),seconds=value.get("seconds").getAsDouble();
            if(Double.isFinite(step) && Math.abs(step)<=1024 && Double.isFinite(seconds) && seconds>0 && seconds<=60)slides.put(entry.getKey(),new Slide(step,seconds));
        }
        if(root.get("cornered") instanceof com.google.gson.JsonObject tiles)for(var entry:tiles.entrySet()) {
            var value=entry.getValue().getAsJsonObject();int border=value.get("border").getAsInt(),borderY=value.has("borderY")?value.get("borderY").getAsInt():border;
            if(border>0 && border<=1024 && borderY>0 && borderY<=1024)cornered.put(entry.getKey(),new Cornered(border,borderY,value.has("tilingCenter") && value.get("tilingCenter").getAsBoolean()));
        }
        if(root.get("progressBars") instanceof com.google.gson.JsonObject bars)for(var entry:bars.entrySet()) {
            var value=entry.getValue().getAsJsonObject();var textures=value.getAsJsonArray("textures");
            String foreground=textures.get(0).getAsJsonObject().get("path").getAsString(),background=textures.get(1).getAsJsonObject().get("path").getAsString();
            int width=value.get("width").getAsInt(),height=value.get("height").getAsInt();
            double scale=value.get("scale").getAsDouble();
            String effect=value.has("effect")?value.get("effect").getAsString():"";
            if(foreground.matches("[a-z0-9_/]+") && background.matches("[a-z0-9_/]+") && width>0 && height>0 && width<=4096 && height<=4096 && Double.isFinite(scale) && scale>0
                    && Set.of("progress","top_down","line_graph","radial_gap").contains(effect) && (effect.equals("progress") || value.get("horizontal").getAsBoolean()))
                progress.put(entry.getKey(),new Progress(foreground,background,width,height,value.get("horizontal").getAsBoolean(),scale,effect));
        }
        if(root.get("fonts") instanceof com.google.gson.JsonObject entries)for(var entry:entries.entrySet()) {
            var value=entry.getValue().getAsJsonObject();
            double size=value.get("size").getAsDouble(),lineHeight=value.get("lineHeight").getAsDouble();
            String color=value.has("color")?value.get("color").getAsString():"";
            if(Double.isFinite(size) && Double.isFinite(lineHeight) && size>=1 && size<=128 && lineHeight>=1 && lineHeight<=256)
                fonts.put(entry.getKey(),new FontMetrics(size,lineHeight,color.matches("[0-9A-Fa-f]{6}")?Integer.parseInt(color,16):-1));
        }
    }
    public void clear() { bands.clear();dimensions.clear();lineRuns.clear(); }
    public void close() { radial.close();bands.clear();dimensions.clear();fonts.clear();progress.clear();lineRuns.clear();cornered.clear();animations.clear();clocks.clear();slides.clear();slid.clear();pierced.clear();masks.clear();fractions.clear(); }
    public Result render(GuiGraphicsExtractor graphics,Font font,DecisionPanelView panel,Map<String,String> assets,
            DecisionText text,int x,int y,int width) {
        if(panel==null || panel.elements().isEmpty())return new Result(0,List.of(),List.of());
        return render(graphics,font,panel.elements().getFirst(),panel.scriptedGui().equals("TFR_KOR_coronavirus"),assets,text,x,y,width,0,false);
    }
    Result window(GuiGraphicsExtractor graphics,Font font,DecisionPanelView.Element root,Map<String,String> assets,DecisionText text,double x,double y,double scale,double offset) {
        scrollTop=offset/scale;
        return render(graphics,font,root,false,assets,text,x,y,0,scale,false);
    }
    Result embedded(GuiGraphicsExtractor graphics,Font font,DecisionPanelView panel,Map<String,String> assets,DecisionText text,double x,double y,double scale) {
        if(panel.elements().isEmpty() || !Boolean.TRUE.equals(panel.elements().getFirst().visible()))return new Result(0,List.of(),List.of());
        scrollTop=0;
        return render(graphics,font,panel.elements().getFirst(),false,assets,text,x,y,0,scale,true);
    }
    private Result render(GuiGraphicsExtractor graphics,Font font,DecisionPanelView.Element root,boolean coronavirus,Map<String,String> assets,
            DecisionText text,double x,double y,int width,double fixed,boolean embedded) {
        boolean window=fixed>0;
        double sourceWidth=measure(root.layout().width(),width,0),sourceHeight=measure(root.layout().height(),width,0);
        boolean sized=window && !embedded && sourceWidth>0 && sourceHeight>0;
        var bounds=new Rect(0,0,sourceWidth,sourceHeight);
        var draws=new ArrayList<Draw>();
        owner=root.name();
        layout(root,bounds,new Rect(-1048576,-1048576,2097152,2097152),true,window,assets,font,text,draws,coronavirus);
        var canvas=sized?bounds:canvas(draws,bounds,font,text,coronavirus);
        if(canvas.width()<=0 || canvas.height()<=0)return new Result(0,List.of(),List.of());
        double scale=window?fixed:width/canvas.width();
        var flowed=reflow(draws,draw->ink(draw,font,text,scale,window?draws:null));
        var rows=new IdentityHashMap<Draw,Lines>();
        if(window)for(var draw:flowed)if(Set.of("text","button").contains(draw.element().kind()) && draw.element().text()!=null && !draw.element().text().value().isEmpty())
            rows.put(draw,rows(draw,font,text,scale,flowed));
        for(int index=0;index<flowed.size();index++) {
            var row=centred(flowed,index,rows.get(flowed.get(index)),font,text,scale,window);
            if(row!=null)rows.put(flowed.get(index),row);
        }
        var frame=flowed.isEmpty()?bounds:flowed.getFirst().bounds();
        var vertical=sized?frame:canvas(flowed,frame,font,text,coronavirus);
        double top=vertical.y(),bottom=top+vertical.height();
        for(var draw:flowed) {
            var element=draw.element();
            if(!element.kind().equals("text") || element.text()==null)continue;
            double crisp=crisp(scale,draw);
            bottom=Math.max(bottom,draw.bounds().y()+(rows.containsKey(draw)?rows.get(draw).tops()[rows.get(draw).tops().length-1]+HANGUL_BOTTOM*crisp
                    :window?0:lines(draw,font,text,crisp,draw.box()).size()*draw.lineHeight()*crisp/draw.fontScale()));
        }
        canvas=new Rect(canvas.x(),top,canvas.width(),bottom-top);
        double ox=window && !sized?0:canvas.x(),oy=window && !sized?0:canvas.y();
        var painted=window?new Rect(canvas.x()-WINDOW_BLEED,canvas.y()-WINDOW_BLEED,canvas.width()+2*WINDOW_BLEED,canvas.height()+2*WINDOW_BLEED):canvas;
        var hits=new ArrayList<Hit>();
        var areas=new ArrayList<Area>();
        var hitNames=new HashMap<String,Integer>();
        var whole=canvas;
        Consumer<Draw> paint=draw -> {
            var element=draw.element();var rectangle=draw.bounds();
            double crisp=crisp(scale,draw),lift=lift(draw,font,crisp,scale),enlarged=crisp/draw.fontScale();
            var fixedRows=rows.get(draw);
            if(fixedRows!=null && element.kind().equals("text")) {
                lift=Math.min(0,fixedRows.tops()[0]);
                if(draw.box()!=null && (element.layout().height()==null || fixedRows.tops().length==1))enlarged=Math.max(enlarged,(fixedRows.tops()[fixedRows.tops().length-1]+font.lineHeight*crisp)/draw.box().height());
            }
            var drawClip=draw.visible(enlarged,lift);
            var clipped=rectangle.intersect(drawClip).intersect(whole);
            if(clipped.width()<=0 || clipped.height()<=0)return;
            int left=(int)Math.floor(x+(clipped.x()-ox)*scale),start=(int)Math.floor(y+(clipped.y()-oy)*scale);
            int wide=Math.max(1,(int)Math.ceil(clipped.width()*scale)),high=Math.max(1,(int)Math.ceil(clipped.height()*scale));
            if(window && Boolean.TRUE.equals(element.layout().scroll()))areas.add(new Area(element,left,start,wide,high,x+(rectangle.x()-ox)*scale,y+(rectangle.y()-oy)*scale));
            var tooltip=element.tooltip();
            boolean button=element.kind().equals("button") && Boolean.TRUE.equals(element.clickable());
            if((tooltip!=null || button) && !Boolean.TRUE.equals(element.layout().alwaysTransparent())) {
                String immediate=tooltip==null || tooltip.immediate()==null?"":tooltip.immediate().value();
                String delayed=tooltip==null || tooltip.delayed()==null?"":tooltip.delayed().value();
                int instance=hitNames.merge(element.name(),1,Integer::sum)-1;
                String hitId=element.name()+(instance==0?"":"#"+instance);
                var mask=pierced.contains(element.sprite()) && !draw.path().isEmpty()?masks.computeIfAbsent(draw.path(),DecisionPanel::mask):null;
                var fraction=fractions.get(element.sprite());
                var pierce=mask==null?null:new Pierce(mask,x+(rectangle.x()-ox)*scale,y+(rectangle.y()-oy)*scale,rectangle.width()*scale,rectangle.height()*scale,
                        fraction==null?0:frame(element)*fraction.frameWidth(),fraction==null?mask.width():fraction.frameWidth());
                if(!immediate.isEmpty() || !delayed.isEmpty() || button)hits.add(new Hit(hitId,immediate,delayed,left,start,wide,high,
                        button?element.name():"",Boolean.TRUE.equals(element.enabled()),element.layout(),pierce));
            }
            if(graphics==null)return;
            var clip=drawClip.intersect(new Rect(painted.x(),painted.y()+lift,painted.width(),painted.height()-lift));
            graphics.enableScissor((int)Math.floor(x+(clip.x()-ox)*scale),(int)Math.floor(y+(clip.y()-oy)*scale),
                    (int)Math.ceil(x+(clip.x()+clip.width()-ox)*scale),(int)Math.ceil(y+(clip.y()+clip.height()-oy)*scale));
            graphics.pose().pushMatrix();
            graphics.pose().translate((float)(x+(rectangle.x()-ox)*scale),(float)(y+(rectangle.y()-oy)*scale));
            graphics.pose().scale((float)scale);
            int tint=fonts.containsKey(element.layout().font())?fonts.get(element.layout().font()).color():-1;
            if(element.kind().equals("text") && fixedRows!=null)draw(graphics,font,text,fixedRows,rectangle.width(),crisp,Objects.requireNonNullElse(element.layout().alignment(),"left"),draw.box()!=null,tint);
            else if(element.kind().equals("text") && element.text()!=null && !window) {
                var lines=lines(draw,font,text,crisp,draw.box());
                graphics.pose().scale((float)crisp);
                graphics.pose().translate(0,(float)(lift/crisp));
                if("center".equals(element.layout().verticalAlignment()))
                    graphics.pose().translate(0,(float)(middle(0,rectangle.height(),lines.size(),draw.lineHeight()*crisp/draw.fontScale(),crisp)/crisp));
                else if(element.name().equals(MIDDLE_TITLE))for(var cell:flowed)if(cell.element().children().stream().anyMatch(child->child==element))
                    graphics.pose().translate(0,(float)(middle(cell.bounds().y()-rectangle.y(),cell.bounds().height(),1,0,crisp)/crisp));
                int available=Math.max(1,(int)Math.floor(rectangle.width()/crisp));
                for(int row=0;row<lines.size();row++)
                    text.draw(graphics,font,inked(lines.get(row),tint),left(font,lines.get(row),rectangle.width()/crisp,available,Objects.requireNonNullElse(element.layout().alignment(),"left"),draw.box()!=null),
                            (int)Math.round(row*draw.lineHeight()/draw.fontScale()),tint<0?UiMenuStyle.TEXT:0xFF000000|tint,tint<0);
            } else if(progress.containsKey(element.sprite()) && !progress.get(element.sprite()).effect().equals("progress")) {
                var bar=progress.get(element.sprite());
                if(element.frame()==null)graphics.text(font,"?",((int)Math.round(rectangle.width())-font.width("?"))/2,((int)Math.round(rectangle.height())-font.lineHeight)/2,UiMenuStyle.MUTED);
                else if(bar.effect().equals("top_down")) {
                    int w=Math.max(1,(int)Math.round(rectangle.width())),h=Math.max(1,(int)Math.round(rectangle.height()));
                    int fill=(int)Math.round(h*Math.clamp(element.frame()/bar.scale(),0,1));
                    if(fill>0)graphics.blit(Identifier.parse("hoi:textures/gui/"+bar.foreground()+".png"),0,0,w,fill,0,1,0,(float)fill/h);
                    if(fill<h)graphics.blit(Identifier.parse("hoi:textures/gui/"+bar.background()+".png"),0,fill,w,h,0,1,(float)fill/h,1);
                } else if(bar.effect().equals("radial_gap")) {
                    graphics.pose().pushMatrix();
                    graphics.pose().scale((float)(rectangle.width()/bar.width()),(float)(rectangle.height()/bar.height()));
                    var on=Identifier.parse("hoi:textures/gui/"+bar.foreground()+".png");var off=Identifier.parse("hoi:textures/gui/"+bar.background()+".png");
                    int[] runs=gapRuns(bar,element.frame());
                    for(int index=0;index<runs.length;index+=4) {
                        int column=runs[index],y0=runs[index+1],y1=runs[index+2];
                        if(runs[index+3]==2)graphics.fill(column,y0,column+1,y1,0xFF000000);
                        else graphics.blit(runs[index+3]==0?on:off,column,y0,column+1,y1,(float)column/bar.width(),(float)(column+1)/bar.width(),(float)y0/bar.height(),(float)y1/bar.height());
                    }
                    graphics.pose().popMatrix();
                } else {
                    graphics.pose().pushMatrix();
                    graphics.pose().scale((float)(rectangle.width()/bar.width()),(float)(rectangle.height()/bar.height()));
                    var line=Identifier.parse("hoi:textures/gui/"+bar.foreground()+".png");
                    int[] runs=lineRuns(bar,element.frame());
                    for(int index=0;index<runs.length;index+=3)
                        graphics.blit(line,runs[index],runs[index+1],runs[index]+1,runs[index+2],
                                (runs[index]+.5f)/bar.width(),(runs[index]+.5f)/bar.width(),(float)runs[index+1]/bar.height(),(float)runs[index+2]/bar.height());
                    graphics.pose().popMatrix();
                }
            } else if(progress.containsKey(element.sprite())) {
                var bar=progress.get(element.sprite());
                int w=Math.max(1,(int)Math.round(rectangle.width())),h=Math.max(1,(int)Math.round(rectangle.height()));
                graphics.pose().pushMatrix();
                if(!bar.horizontal()) {
                    graphics.pose().translate(0,h);
                    graphics.pose().rotate((float)(-Math.PI/2));
                    int previous=w;w=h;h=previous;
                }
                if(bar.horizontal())UiAssets.draw(graphics,bar.background(),0,0,w,h);
                else graphics.blit(Identifier.parse("hoi:textures/gui/"+bar.background()+".png"),0,0,w,h,0,1,1,0);
                if(element.frame()!=null) {
                    float fraction=(float)Math.clamp(element.frame()/bar.scale(),0,1);
                    int fill=(int)Math.round(w*fraction);
                    if(fill>0)graphics.blit(Identifier.parse("hoi:textures/gui/"+bar.foreground()+".png"),0,0,fill,h,0,(float)fill/w,bar.horizontal()?0:1,bar.horizontal()?1:0);
                }
                graphics.pose().popMatrix();
                if(element.frame()==null)graphics.text(font,"?",((int)Math.round(rectangle.width())-font.width("?"))/2,((int)Math.round(rectangle.height())-font.lineHeight)/2,UiMenuStyle.MUTED);
            } else if(element.kind().equals("radial") && radial.draw(graphics,element.sprite(),element.frame(),0,0,
                    Math.max(1,(int)Math.round(rectangle.width())),Math.max(1,(int)Math.round(rectangle.height())))) {
            } else if(element.kind().equals("background") && "GFX_tiled_window_transparent".equals(element.sprite())) {
                UiAssets.nineSlice(graphics,draw.path(),0,0,Math.max(1,(int)Math.round(rectangle.width())),Math.max(1,(int)Math.round(rectangle.height())),32,3.0/95);
            } else if(!draw.path().isEmpty() && cornered.containsKey(element.sprite())) {
                cornered(graphics,draw.path(),Math.max(1,(int)Math.round(rectangle.width())),Math.max(1,(int)Math.round(rectangle.height())),cornered.get(element.sprite()),
                        element.kind().equals("button") && Boolean.FALSE.equals(element.enabled()));
            } else if(!draw.path().isEmpty() && fractions.containsKey(element.sprite())) {
                int w=Math.max(1,(int)Math.round(rectangle.width())),h=Math.max(1,(int)Math.round(rectangle.height()));
                boolean disabled=element.kind().equals("button") && Boolean.FALSE.equals(element.enabled());
                var texture=disabled?UiAssets.grayscale(draw.path()):Identifier.tryParse("hoi:textures/gui/"+draw.path()+".png");
                int frames=fractions.get(element.sprite()).frames(),cell=frame(element);
                if(texture!=null)graphics.blit(texture,0,0,w,h,(float)cell/frames,(float)(cell+1)/frames,0,1);
            } else if(!draw.path().isEmpty()) {
                int w=Math.max(1,(int)Math.round(rectangle.width())),h=Math.max(1,(int)Math.round(rectangle.height()));
                if(element.kind().equals("button") && Boolean.FALSE.equals(element.enabled()))UiAssets.drawGrayscale(graphics,draw.path(),0,0,w,h);
                else {
                    if(draw.rows()==null || !stretched(graphics,draw.path(),w,draw.rows()))UiAssets.draw(graphics,draw.path(),0,0,w,h);
                    if("GFX_plp_focus_on_active".equals(element.sprite()))UiSpriteMotion.draw(graphics,UiSpriteMotion.DECISION_FOCUS,draw.path(),0,0,w,h);
                    else if("GFX_unitlist_unitinfo_button_plp".equals(element.sprite()))UiSpriteMotion.draw(graphics,UiSpriteMotion.DECISION_UNIT,draw.path(),0,0,w,h);
                }
            } else if(element.kind().equals("radial") || element.frameVariable()!=null && element.frame()==null) {
                graphics.text(font,"?",Math.max(0,(int)(rectangle.width()-font.width("?"))/2),Math.max(0,(int)(rectangle.height()-font.lineHeight)/2),UiMenuStyle.MUTED);
            }
            if(element.kind().equals("button") && fixedRows!=null) {
                double from=clipped.x()-rectangle.x(),room=clipped.width();
                boolean scrolling=fixedRows.text().stream().anyMatch(line->hidden(rectangle.width(),from,room,font.width(line)*crisp));
                double first=fixedRows.tops()[0],last=fixedRows.tops()[fixedRows.tops().length-1]+font.lineHeight*crisp;
                if(scrolling) {graphics.pose().translate((float)from,0);graphics.enableScissor(0,(int)Math.floor(Math.min(0,first)),Math.max(1,(int)Math.round(room)),(int)Math.ceil(Math.max(rectangle.height(),last)));}
                draw(graphics,font,text,fixedRows,scrolling?room:rectangle.width(),crisp,"center",true,tint);
                if(scrolling)graphics.disableScissor();
            } else if(element.kind().equals("button") && element.text()!=null && !element.text().value().isEmpty()) {
                int available=Math.max(1,(int)Math.floor(rectangle.width()/crisp));
                var lines=lines(draw,font,text,crisp,rectangle);
                double block=lines.size()*draw.lineHeight()/draw.fontScale(),textTop=(rectangle.height()/crisp-block)/2;
                boolean scrolling=lines.stream().anyMatch(line->font.width(line)>rectangle.width()/crisp+1e-6);
                if(scrolling)graphics.enableScissor(0,(int)Math.floor(Math.min(0,textTop*crisp)),Math.max(1,(int)Math.round(rectangle.width())),(int)Math.ceil(Math.max(rectangle.height(),(textTop+block)*crisp)));
                graphics.pose().scale((float)crisp);
                for(int row=0;row<lines.size();row++)
                    text.draw(graphics,font,inked(lines.get(row),tint),left(font,lines.get(row),rectangle.width()/crisp,available,"center",true),(int)Math.round(textTop+row*draw.lineHeight()/draw.fontScale()),tint<0?UiMenuStyle.TEXT:0xFF000000|tint,tint<0);
                if(scrolling)graphics.disableScissor();
            }
            graphics.pose().popMatrix();
            graphics.disableScissor();
        };
        var panel=graphics==null?null:flowed.stream().map(Draw::element).filter(element->element.name().equals(SIGNATURE)).findFirst().orElse(null);
        var signature=panel==null?List.<Draw>of():flowed.stream().filter(draw->draw.element()==panel || panel.children().stream().anyMatch(child->child==draw.element())).toList();
        for(var draw:flowed) {
            if(!signature.contains(draw))paint.accept(draw);
            else if(signature.getFirst()==draw)UiWindowFade.slide("decision/"+SIGNATURE,UiSlideSource.DECISION_SIGNATURE,150,(float)scale,graphics,()->signature.forEach(paint));
        }
        return new Result((int)Math.ceil((embedded?frame.y()+frame.height():canvas.height())*scale),List.copyOf(hits),List.copyOf(areas));
    }
    private Rect canvas(List<Draw> draws,Rect root,Font font,DecisionText text,boolean coronavirus) {
        double left=root.x(),top=root.y(),right=root.x()+root.width(),bottom=root.y()+root.height();
        for(var draw:draws) {
            if(!painted(draw.element()))continue;
            var paintedBounds=draw.bounds();
            if(draw.element().kind().equals("radial")) {
                double transparent=paintedBounds.height()*.482;
                paintedBounds=new Rect(paintedBounds.x(),paintedBounds.y()+transparent,paintedBounds.width(),paintedBounds.height()-transparent);
            }
            if(coronavirus && draw.element().kind().equals("text") && draw.element().text()!=null) {
                var lines=text.lines(font,draw.element().text().value(),Math.max(1,(int)(paintedBounds.width()/draw.fontScale())),Objects.requireNonNullElse(draw.element().layout().font(),"").endsWith("header"));
                double ink=lines.stream().mapToInt(font::width).max().orElse(0)*draw.fontScale();
                double offset=switch(Objects.requireNonNullElse(draw.element().layout().alignment(),"left")) {
                    case "center" -> (paintedBounds.width()-ink)/2;
                    case "right" -> paintedBounds.width()-ink;
                    default -> 0;
                };
                paintedBounds=new Rect(paintedBounds.x()+offset,paintedBounds.y(),ink,lines.size()*draw.lineHeight());
            }
            var visible=paintedBounds.intersect(draw.visible(1,0));
            if(visible.width()<=0 || visible.height()<=0)continue;
            left=Math.min(left,visible.x());top=Math.min(top,visible.y());
            right=Math.max(right,visible.x()+visible.width());bottom=Math.max(bottom,visible.y()+visible.height());
        }
        return new Rect(left,top,right-left,bottom-top);
    }
    static FormattedCharSequence inked(FormattedCharSequence line,int tint) {
        return tint<0?line:sink->line.accept((index,style,codepoint)->sink.accept(index,style.withColor(tint),codepoint));
    }
    private static void draw(GuiGraphicsExtractor graphics,Font font,DecisionText text,Lines lines,double width,double crisp,String alignment,boolean scroll,int tint) {
        int available=Math.max(1,(int)Math.floor(width/crisp));
        graphics.pose().scale((float)crisp);
        for(int row=0;row<lines.tops().length;row++) {
            var line=lines.text().get(row);
            graphics.pose().pushMatrix();
            graphics.pose().translate(0,(float)(lines.tops()[row]/crisp));
            text.draw(graphics,font,inked(line,tint),left(font,line,width/crisp,available,alignment,scroll),0,tint<0?UiMenuStyle.TEXT:0xFF000000|tint,tint<0);
            graphics.pose().popMatrix();
        }
    }
    private static Lines rows(Draw draw,Font font,DecisionText text,double scale,List<Draw> draws) {
        var element=draw.element();var bounds=draw.bounds();
        boolean button=element.kind().equals("button");
        double crisp=crisp(scale,draw),pixel=scale*gui(),pitch=pitch(draw.lineHeight(),crisp,pixel),room=bounds.width();
        var cell=button?bounds:draw.box();
        var lines=lines(draw,font,text,crisp,cell,room,pitch);
        double[] tops=tops(draw,lines.size(),crisp,pixel,pitch);
        if(button || lines.size()==1)return new Lines(lines,tops);
        String alignment=Objects.requireNonNullElse(element.layout().alignment(),"left");
        for(var other:draws)if(other.element().kind().equals("button"))for(int row=0;row<tops.length;row++) {
            double ink=font.width(lines.get(row))*crisp,left=bounds.x()+Math.max(0,switch(alignment) {case "center" -> (bounds.width()-ink)/2;case "right" -> bounds.width()-ink;default -> 0;}),top=bounds.y()+tops[row];
            var overlap=other.bounds().intersect(new Rect(left,top+HANGUL_TOP*crisp,Math.min(bounds.width(),ink),(HANGUL_BOTTOM-HANGUL_TOP)*crisp));
            if(overlap.width()>0 && overlap.height()>0)room=Math.min(room,beside(alignment,bounds,other.bounds()));
        }
        if(room>=bounds.width())return new Lines(lines,tops);
        lines=lines(draw,font,text,crisp,cell,room,pitch);
        return new Lines(lines,tops(draw,lines.size(),crisp,pixel,pitch));
    }
    private Lines centred(List<Draw> draws,int index,Lines fixed,Font font,DecisionText text,double scale,boolean window) {
        var draw=draws.get(index);var element=draw.element();var bounds=draw.bounds();
        boolean button=element.kind().equals("button");
        if(!button && !element.kind().equals("text") || element.text()==null || element.text().value().isEmpty() || element.name().equals(MIDDLE_TITLE))return null;
        double crisp=crisp(scale,draw),pixel=scale*gui(),ink=(HANGUL_BOTTOM-HANGUL_TOP)*crisp;
        var lines=fixed!=null?fixed.text():lines(draw,font,text,crisp,button?bounds:draw.box());
        double wide=lines.size()==1?Math.min(bounds.width(),font.width(lines.getFirst())*crisp):0;
        if(wide<=0)return null;
        double left=bounds.x()+switch(button?"center":Objects.requireNonNullElse(element.layout().alignment(),"left")) {case "center" -> (bounds.width()-wide)/2;case "right" -> bounds.width()-wide;default -> 0;};
        double top=fixed!=null?fixed.tops()[0]:button || "center".equals(element.layout().verticalAlignment())?middle(0,bounds.height(),1,0,crisp):lift(draw,font,crisp,scale);
        double middle=bounds.y()+top+HANGUL_MIDDLE*crisp;
        for(int below=button?index:index-1;below>=0;below--) {
            var cell=draws.get(below);var area=cell.bounds();String sprite=cell.element().sprite();
            boolean radial=cell.element().kind().equals("radial");
            if(cell.path().isEmpty() && !radial || middle<area.y() || middle>=area.y()+area.height()
                    || Math.min(left+wide,area.x()+area.width())-Math.max(left,area.x())<wide*.9)continue;
            if(radial || cell.rows()!=null || progress.containsKey(sprite) || "GFX_tiled_window_transparent".equals(sprite))return null;
            var tile=cornered.get(sprite);var fraction=fractions.get(sprite);
            double from=tile!=null?.25:(left-area.x())/area.width(),to=tile!=null?.75:(left+wide-area.x())/area.width();
            if(tile==null && fraction!=null) {from=(frame(cell.element())+from)/fraction.frames();to=(frame(cell.element())+to)/fraction.frames();}
            int[] size=dimensions.computeIfAbsent(cell.path(),DecisionPanel::dimensions);
            var band=bands.around(cell.path(),from,to,tile==null?null:spans(Math.max(1,(int)Math.round(area.height())),size[1],tile.borderY(),tile.tiling()),area.height(),middle-area.y(),ink);
            if(band!=null && band.length==0)continue;
            if(band==null || shared(draws,below,index,font,text,scale,window,new Rect(left,area.y()+band[0],wide,band[1]-band[0]),middle-ink/2,middle+ink/2))return null;
            double y=area.y()+(band[0]+band[1])/2-UiText.inkMiddle(lines.getFirst())*crisp;
            return new Lines(lines,new double[]{Math.round(y*pixel)/pixel-bounds.y()});
        }
        return null;
    }
    private boolean shared(List<Draw> draws,int cell,int own,Font font,DecisionText text,double scale,boolean window,Rect band,double top,double bottom) {
        for(int index=cell+1;index<draws.size();index++) {
            var draw=draws.get(index);var area=draw.bounds();
            if(index==own || !painted(draw.element()))continue;
            boolean written=draw.element().kind().equals("text");
            var ink=written?ink(draw,font,text,scale,window?draws:null):null;
            if(ink==null && written)continue;
            double blank=window || !written?0:HANGUL_TOP*crisp(scale,draw);
            double left=area.x()+(ink==null?0:ink.left()),right=ink==null?area.x()+area.width():area.x()+ink.right(),first=area.y()+(ink==null?0:ink.top()+blank),last=area.y()+(ink==null?area.height():ink.bottom()-blank);
            double reach=written?Math.max(1,Math.min((HANGUL_BOTTOM-HANGUL_TOP)/2*crisp(scale,draw),(band.height()-bottom+top)/2)):0;
            boolean inside=written?last>band.y()+reach && first<band.y()+band.height()-reach:first>=band.y()-1 && last<=band.y()+band.height()+1;
            if(inside && right>band.x() && left<band.x()+band.width() && (last<=top+2 || first>=bottom-2))return true;
        }
        return false;
    }
    static double beside(String alignment,Rect text,Rect button) {
        double before=button.x()-text.x(),after=text.x()+text.width()-button.x()-button.width();
        double room=switch(alignment) {case "center" -> 2*Math.max(before,after)-text.width();case "right" -> after;default -> before;};
        return room*2<text.width()?text.width():room;
    }
    static double pitch(double lineHeight,double crisp,double pixel) { return Math.max(lineHeight,Math.ceil((HANGUL_BOTTOM-HANGUL_TOP)*crisp*pixel+1-1e-6)/pixel); }
    static double middle(double top,double height,int count,double pitch,double crisp) { return top+(height-(count-1)*pitch)/2-HANGUL_MIDDLE*crisp; }
    static double[] tops(Draw draw,int count,double crisp,double pixel,double pitch) {
        var element=draw.element();double y=draw.bounds().y();
        boolean middle=element.kind().equals("button") || "center".equals(element.layout().verticalAlignment()),split=element.name().equals(MIDDLE_LINE) && count>1;
        double first=split?middle(MIDDLE_LINE_HEAD.y()-y,MIDDLE_LINE_HEAD.height(),count-1,pitch,crisp)
                :middle?middle(0,draw.bounds().height(),count,pitch,crisp):lift(draw.lineHeight(),2*HANGUL_MIDDLE*crisp,pixel);
        double[] tops=new double[count];
        for(int row=0;row<count;row++) {
            double top=split && row==count-1?middle(MIDDLE_LINE_BAND.y()-y,MIDDLE_LINE_BAND.height(),1,pitch,crisp):first+row*pitch;
            tops[row]=Math.round((y+top)*pixel)/pixel-y;
        }
        return tops;
    }
    private Ink ink(Draw draw,Font font,DecisionText text,double scale,List<Draw> window) {
        var element=draw.element();
        if(!element.kind().equals("text") || element.text()==null || element.name().equals(MIDDLE_TITLE))return null;
        double crisp=crisp(scale,draw);
        var rows=window==null || element.text().value().isEmpty()?null:rows(draw,font,text,scale,window);
        var lines=rows==null?lines(draw,font,text,crisp,draw.box()):rows.text();
        int widest=lines.stream().mapToInt(font::width).max().orElse(0);
        if(widest<=0)return null;
        double width=draw.box()==null?widest*crisp:Math.min(draw.bounds().width(),widest*crisp);
        double left=switch(Objects.requireNonNullElse(element.layout().alignment(),"left")) {
            case "center" -> (draw.bounds().width()-width)/2;
            case "right" -> draw.bounds().width()-width;
            default -> 0;
        };
        int blank=0;
        while(font.width(lines.get(blank))==0)blank++;
        int source=text.lines(font,element.text().value(),Math.max(1,(int)Math.floor(draw.bounds().width()/draw.fontScale())),Objects.requireNonNullElse(element.layout().font(),"").endsWith("header")).size();
        double lift=lift(draw,font,crisp,scale),below=(Math.max(1,source)-.5)*draw.lineHeight();
        if(rows!=null)return new Ink(left,left+width,rows.tops()[lines.size()-1]+HANGUL_BOTTOM*crisp,below,rows.tops()[blank]+HANGUL_TOP*crisp);
        return new Ink(left,left+width,(Math.round((lines.size()-1)*draw.lineHeight()/draw.fontScale())+font.lineHeight)*crisp+lift,below,
                Math.round(blank*draw.lineHeight()/draw.fontScale())*crisp+lift);
    }
    static List<Draw> reflow(List<Draw> draws,java.util.function.Function<Draw,Ink> ink) {
        var result=new ArrayList<>(draws);
        var inks=new Ink[result.size()];
        var order=new ArrayList<Integer>();
        for(int index=0;index<result.size();index++)if(result.get(index).element().kind().equals("text") && (inks[index]=ink.apply(result.get(index)))!=null)order.add(index);
        order.sort(Comparator.comparingDouble(index->result.get(index).bounds().y()));
        for(int index:order) {
            var measured=inks[index];
            var bounds=result.get(index).bounds();
            double bottom=bounds.y()+measured.bottom(),end=bounds.y()+bounds.height(),edge=bottom;
            for(var other:result) {
                var area=other.bounds();
                double frame=area.y()+area.height();
                if(Set.of("container","background","grid").contains(other.element().kind()) && (painted(other.element()) || Boolean.TRUE.equals(other.element().layout().clipping()))
                        && area.y()<=bounds.y() && frame>bounds.y() && frame<edge
                        && area.x()<=bounds.x() && area.x()+area.width()>=bounds.x()+bounds.width())edge=frame;
            }
            if(edge<bottom) {
                if(edge>=end)band(result,end,bottom-end);
                else band(result,edge-1e-6,bottom-edge+result.get(index).lineHeight()/2);
            }
            bounds=result.get(index).bounds();
            double left=bounds.x()+measured.left(),right=bounds.x()+measured.right(),cut=bottom,need=0;
            for(int other=0;other<result.size();other++) {
                var draw=result.get(other);
                var area=draw.bounds();
                var own=inks[other];
                if(other==index || !painted(draw.element()) || draw.element().kind().equals("text") && own==null)continue;
                double first=area.y()+(own==null?0:own.top()),start=area.x()+(own==null?0:own.left()),stop=own==null?area.x()+area.width():area.x()+own.right();
                if(first<bounds.y()+measured.below() || first>=bottom || start>=right || stop<=left)continue;
                var visible=area.intersect(draw.visible(1,0));
                if(visible.width()>0 && visible.height()>0) {cut=Math.min(cut,area.y());need=Math.max(need,bottom-first);}
            }
            if(need>0)band(result,cut,need);
        }
        return result;
    }
    private static void band(List<Draw> draws,double cut,double need) {
        for(int index=0;index<draws.size();index++) {
            var draw=draws.get(index);
            boolean grow=!Set.of("icon","button","radial").contains(draw.element().kind());
            var bounds=draw.bounds().band(cut,need,grow);
            double[] rows=bounds.height()==draw.bounds().height()?draw.rows():split(draw.rows(),draw.bounds().height(),cut-draw.bounds().y(),need);
            draws.set(index,new Draw(draw.element(),bounds,draw.clip().band(cut,need,true),
                    draw.box()==null?null:draw.box().band(cut,need,true),draw.path(),draw.fontScale(),draw.lineHeight(),rows));
        }
    }
    static double[] split(double[] rows,double height,double at,double need) {
        var source=rows==null?new double[]{height,0,1}:rows;
        var result=new double[source.length+6];
        int size=0;
        double position=0;
        boolean done=false;
        for(int index=0;index<source.length;index+=3) {
            double length=source[index],from=source[index+1],to=source[index+2];
            if(!done && at<position+length) {
                double part=Math.max(0,at-position),middle=from+(to-from)*part/length;
                if(part>0) {result[size++]=part;result[size++]=from;result[size++]=middle;}
                result[size++]=need;result[size++]=middle;result[size++]=middle;
                result[size++]=length-part;result[size++]=middle;result[size++]=to;
                done=true;
            } else {result[size++]=length;result[size++]=from;result[size++]=to;}
            position+=length;
        }
        return Arrays.copyOf(result,size);
    }
    private void cornered(GuiGraphicsExtractor graphics,String path,int width,int height,Cornered tile,boolean disabled) {
        int[] size=dimensions.computeIfAbsent(path,DecisionPanel::dimensions);
        var id=disabled?UiAssets.grayscale(path):Identifier.tryParse("hoi:textures/gui/"+path+".png");
        if(id==null || size[0]<=0 || size[1]<=0)return;
        var columns=spans(width,size[0],tile.border(),tile.tiling());
        for(int[] row:spans(height,size[1],tile.borderY(),tile.tiling()))for(int[] column:columns)
            graphics.blit(id,column[0],row[0],column[1],row[1],(float)column[2]/size[0],(float)column[3]/size[0],(float)row[2]/size[1],(float)row[3]/size[1]);
    }
    private boolean stretched(GuiGraphicsExtractor graphics,String path,int width,double[] rows) {
        int[] size=dimensions.computeIfAbsent(path,DecisionPanel::dimensions);
        var id=Identifier.tryParse("hoi:textures/gui/"+path+".png");
        double original=0;
        for(int index=0;index<rows.length;index+=3)if(rows[index+1]!=rows[index+2])original+=rows[index];
        if(id==null || size[0]<=0 || size[1]<=0 || original<=0 || !dev.hoi.client.ui.country.CountryDisplays.texture(path).equals(path)
                || Math.abs(width*size[1]/(original*size[0])-1)>.02)return false;
        double y=0;
        for(int index=0;index<rows.length;index+=3) {
            int top=(int)Math.round(y),bottom=(int)Math.round(y+rows[index]);
            float from=(float)rows[index+1],to=(float)rows[index+2];
            if(from==to)from=to=(float)((Math.min(size[1]-1,Math.floor(from*size[1]))+.5)/size[1]);
            if(bottom>top)graphics.blit(id,0,top,width,bottom,0,1,from,to);
            y+=rows[index];
        }
        return true;
    }
    static List<int[]> spans(int length,int texture,int border,boolean tiling) {
        int edge=Math.min(border,texture),center=texture-2*edge,first=Math.min(edge,length),last=Math.max(0,length-edge);
        var spans=new ArrayList<int[]>();
        if(first>0)spans.add(new int[]{0,first,0,first});
        if(center>0)for(int at=edge;at<last;) {
            int step=tiling?Math.min(center,last-at):last-at;
            spans.add(new int[]{at,at+step,edge,tiling?edge+step:texture-edge});
            at+=step;
        }
        if(length>last)spans.add(new int[]{last,length,texture-(length-last),texture});
        return spans;
    }
    private int[] gapRuns(Progress bar,double frame) {
        if(lineRuns.size()>4096)lineRuns.clear();
        return lineRuns.computeIfAbsent("gap/"+bar.width()+"x"+bar.height()+"/"+Double.doubleToLongBits(frame/bar.scale()),
                ignored -> gapRuns(bar.width(),bar.height(),(float)(frame/bar.scale())));
    }
    static int[] gapRuns(int width,int height,float state) {
        float fill=Math.clamp(state-.1f,0f,1f);
        var runs=new ArrayList<Integer>();
        for(int column=0;column<width;column++) {
            float u=(column+.5f)/width;int start=0,kind=-1;
            for(int row=0;row<=height;row++) {
                int next=row==height?-1:fill<=.0001f?1:gap(u,1f-(row+.5f)/height,fill);
                if(next==kind)continue;
                if(kind>=0) {runs.add(column);runs.add(start);runs.add(row);runs.add(kind);}
                kind=next;start=row;
            }
        }
        return runs.stream().mapToInt(Integer::intValue).toArray();
    }
    static int gap(float u,float v,float fill) {
        float sweep=fill*2f*(float)Math.PI,lerp=angle(u,v,0,0)-sweep;
        if(lerp>=0 && (angle(u,v,0,1/400f)-sweep<=0 || angle(u,v,0,-1/400f)-sweep<=0 || angle(u,v,1/400f,0)-sweep<=0 || angle(u,v,-1/400f,0)-sweep<=0))return 2;
        return lerp>0?1:0;
    }
    private static float angle(float u,float v,float dx,float dy) { return DecisionRadial.atan2Tno(.5f-u-dx,.5f-v-dy)+(float)Math.PI; }
    private int[] lineRuns(Progress bar,double frame) {
        if(lineRuns.size()>4096)lineRuns.clear();
        return lineRuns.computeIfAbsent(bar.foreground()+"/"+bar.width()+"x"+bar.height()+"/"+Double.doubleToLongBits(frame/bar.scale()),
                ignored -> lineRuns(bar.width(),bar.height(),(float)(frame/bar.scale())));
    }
    static int[] lineRuns(int width,int height,float state) {
        float y1=.5f/20f,y2=state/20f,slope=y2-y1,norm=(float)Math.sqrt(slope*slope+1f);
        var runs=new ArrayList<Integer>();
        for(int column=0;column<width;column++) {
            float u=(column+.5f)/width;int start=-1;
            for(int row=0;row<=height;row++) {
                boolean on=false;
                if(row<height) {
                    float y=(1f-(row+.5f)/height)/20f;
                    for(float x:new float[]{u-.04f,u,u+.04f,u+.08f})if(Math.abs(slope*x-y+y1)/norm<.0004f) {on=true;break;}
                }
                if(on&&start<0)start=row;
                else if(!on&&start>=0) {runs.add(column);runs.add(start);runs.add(row);start=-1;}
            }
        }
        return runs.stream().mapToInt(Integer::intValue).toArray();
    }
    private static double gui() { return Math.max(1,Minecraft.getInstance().getWindow().getGuiScale()); }
    static double crisp(double panelScale,Draw draw) {
        double gui=gui();
        return physical(panelScale*draw.fontScale()*gui,gui,draw.element().layout().font())/gui/panelScale;
    }
    private static double lift(Draw draw,Font font,double crisp,double scale) {
        var element=draw.element();
        if(!element.kind().equals("text") || element.name().equals(MIDDLE_TITLE) || "center".equals(element.layout().verticalAlignment()))return 0;
        return lift(draw.lineHeight(),font.lineHeight*crisp,scale*gui());
    }
    static double lift(double lineHeight,double cell,double pixel) {
        return Math.min(0,Math.floor((lineHeight-cell)/2*pixel+1e-6))/pixel;
    }
    static boolean hidden(double width,double from,double room,double ink) {
        double left=(width-ink)/2;
        return left<from-1e-6 || left+ink>from+room+1e-6;
    }
    static double physical(double size,double gui,String font) {
        return Math.max(gui,"VCR02_20".equals(font)?Math.round(size):Math.ceil(size-1e-6));
    }
    private static List<FormattedCharSequence> lines(Draw draw,Font font,DecisionText text,double crisp,Rect cell) {
        return lines(draw,font,text,crisp,cell,draw.bounds().width(),draw.lineHeight()*crisp/draw.fontScale());
    }
    private static List<FormattedCharSequence> lines(Draw draw,Font font,DecisionText text,double crisp,Rect cell,double width,double advance) {
        var element=draw.element();
        boolean bold=Objects.requireNonNullElse(element.layout().font(),"").endsWith("header");
        var lines=text.lines(font,element.text().value(),Math.max(1,(int)Math.floor(width/crisp)),bold);
        if(cell==null)return lines.size()>1 && element.text().value().chars().noneMatch(Character::isWhitespace)?text.lines(font,element.text().value(),Short.MAX_VALUE,bold):lines;
        if(lines.size()*advance<=cell.height()+1e-6)return lines;
        var source=text.lines(font,element.text().value(),Math.max(1,(int)Math.floor(draw.bounds().width()/draw.fontScale())),bold);
        return source.size()==1?source:lines;
    }
    private static int left(Font font,FormattedCharSequence line,double width,int available,String alignment,boolean scroll) {
        int ink=font.width(line);
        if(scroll && ink>width+1e-6)return -UiText.scrollingOffset((int)Math.ceil(ink-width-1e-6),UiText.marqueeMillis());
        return (int)Math.round(switch(alignment) {
            case "center" -> (available-ink)/2.0;
            case "right" -> available-ink;
            default -> 0;
        });
    }
    private static boolean painted(DecisionPanelView.Element element) {
        return element.kind().equals("text") || element.kind().equals("radial") || element.sprite()!=null;
    }
    private void layout(DecisionPanelView.Element element,Rect parent,Rect inheritedClip,boolean root,boolean window,Map<String,String> assets,
            Font font,DecisionText text,List<Draw> draws,boolean coronavirus) {
        if(!Boolean.TRUE.equals(element.visible()))return;
        var layout=element.layout();
        var fraction=fractions.get(element.sprite());
        String path=slides.containsKey(element.sprite())?assets.getOrDefault(element.sprite(),""):animated(element,path(element,assets,fraction!=null));
        var bar=progress.get(element.sprite());
        int[] size=bar!=null?new int[]{bar.width(),bar.height()}:fraction!=null?new int[]{fraction.frameWidth(),fraction.height()}:element.kind().equals("radial")?radial.dimensions(element.sprite()):dimensions.computeIfAbsent(
                path.isEmpty() && element.sprite()!=null?assets.getOrDefault(element.sprite(),""):path,DecisionPanel::dimensions);
        double ownScale=Objects.requireNonNullElse(layout.scale(),1.0);
        var metrics=fonts.getOrDefault(layout.font(),new FontMetrics(font.lineHeight,font.lineHeight+1,-1));
        double fontScale=(metrics.size()+(element.name().equals("NatAsm_member_text")?2:0))/font.lineHeight;
        boolean tiled=cornered.containsKey(element.sprite()),filled=element.kind().equals("background") && tiled,fixedSprite=element.kind().equals("button") && !tiled && !"GFX_tiled_window_transparent".equals(element.sprite());
        double defaultWidth=element.kind().equals("text") || filled?parent.width():size[0];
        double width=measure(fixedSprite?null:layout.width(),parent.width(),defaultWidth)*ownScale;
        double defaultHeight=element.kind().equals("text") && element.text()!=null
                ?text.lines(font,element.text().value(),Math.max(1,(int)(width/fontScale)),Objects.requireNonNullElse(layout.font(),"").endsWith("header")).size()*metrics.lineHeight():filled?parent.height():size[1];
        double height=measure(fixedSprite?null:layout.height(),parent.height(),defaultHeight)*ownScale;
        if(coronavirus && element.kind().equals("text") && !Boolean.TRUE.equals(layout.fixedSize()))height=Math.max(height,defaultHeight*ownScale);
        boolean scrolled=window && Boolean.TRUE.equals(layout.scroll());
        var rectangle=root?parent:placed(layout,parent,width,height);
        double shift=root?0:slide(element);
        if(shift!=0)rectangle=new Rect(rectangle.x()+shift,rectangle.y(),rectangle.width(),rectangle.height());
        if(scrolled)rectangle=new Rect(rectangle.x(),rectangle.y(),rectangle.width(),Math.min(rectangle.height(),parent.y()+parent.height()-rectangle.y()));
        double left=rectangle.x(),top=rectangle.y();
        width=rectangle.width();height=rectangle.height();
        Rect clip=Boolean.TRUE.equals(layout.clipping())?inheritedClip.intersect(rectangle):inheritedClip;
        boolean fixed=Boolean.TRUE.equals(layout.fixedSize());
        Rect box=element.kind().equals("text") && (fixed || !coronavirus && layout.height()!=null)
                ?new Rect(left,top,width,boxHeight(fixed,height,metrics.lineHeight()*ownScale,defaultHeight*ownScale)):null;
        draws.add(new Draw(element,rectangle,clip,box,path,fontScale,metrics.lineHeight(),null));
        var margin=layout.margin();
        var content=margin==null?rectangle:new Rect(left+Objects.requireNonNullElse(margin.left(),0.0),top+Objects.requireNonNullElse(margin.top(),0.0),
                Math.max(0,width-Objects.requireNonNullElse(margin.left(),0.0)-Objects.requireNonNullElse(margin.right(),0.0)),
                Math.max(0,height-Objects.requireNonNullElse(margin.top(),0.0)-Objects.requireNonNullElse(margin.bottom(),0.0)));
        for(var child:element.children().stream().sorted(Comparator.comparing(child->!child.kind().equals("background"))).toList())if(!scrolled || !child.kind().equals("grid")) {
            boolean behind=child.kind().equals("background");
            layout(child,behind?rectangle:scrolled?new Rect(content.x(),content.y()-scrollTop,content.width(),content.height()):content,scrolled && !behind?clip.intersect(rectangle):clip,false,window,assets,font,text,draws,coronavirus);
        }
    }
    static double boxHeight(boolean fixed,double height,double line,double source) { return Math.max(height,fixed?line:Math.max(line,source)); }
    static Rect placed(DecisionPanelView.Layout layout,Rect parent,double width,double height) {
        double left=parent.x(),top=parent.y();
        String anchor=Objects.requireNonNullElse(layout.orientation(),"upper_left").toLowerCase(Locale.ROOT);
        if(Set.of("center","center_up","center_down","upper_center","lower_center").contains(anchor))left+=parent.width()/2;
        else if(anchor.contains("right"))left+=parent.width();
        if(Set.of("center","center_left","center_right").contains(anchor))top+=parent.height()/2;
        else if(anchor.contains("down") || anchor.contains("lower"))top+=parent.height();
        left+=Objects.requireNonNullElse(layout.x(),0.0);top+=Objects.requireNonNullElse(layout.y(),0.0);
        if(Boolean.TRUE.equals(layout.centerPosition())) {left-=width/2;top-=height/2;}
        String origo=Objects.requireNonNullElse(layout.origo(),"upper_left");
        if(Set.of("center","center_up","center_down").contains(origo))left-=width/2;
        else if(origo.contains("right"))left-=width;
        if(Set.of("center","center_left","center_right").contains(origo))top-=height/2;
        else if(origo.contains("down") || origo.contains("lower"))top-=height;
        return new Rect(left,top,width,height);
    }
    private String animated(DecisionPanelView.Element element,String path) {
        var animation=animations.get(element.sprite());
        if(animation==null || element.frame()!=null || !path.endsWith("/frame_0"))return path;
        long now=System.nanoTime()/1_000_000;
        var clock=clocks.computeIfAbsent(owner+"/"+element.name()+"/"+element.sprite(),key -> new long[]{now,now});
        if(now-clock[1]>250)clock[0]=now;
        clock[1]=now;
        return path.substring(0,path.length()-1)+frame(animation.frames(),animation.fps(),animation.looping(),now-clock[0]);
    }
    static long frame(int frames,double fps,boolean looping,long millis) {
        long index=(long)Math.floor(Math.max(0,millis)*fps/1000);
        return looping?index%frames:Math.min(index,frames-1);
    }
    private double slide(DecisionPanelView.Element element) {
        var slide=slides.get(element.sprite());
        if(slide==null || element.frame()==null)return 0;
        long now=System.nanoTime()/1_000_000;
        var state=slid.get(owner+"/"+element.name());
        if(state==null || now-state[2]>250) {slid.put(owner+"/"+element.name(),new double[]{element.frame(),Double.NEGATIVE_INFINITY,now});return 0;}
        state[2]=now;
        if(state[0]!=element.frame()) {state[0]=element.frame();state[1]=now;}
        return slide(element.frame(),slide.step(),slide.seconds(),(now-state[1])/1000);
    }
    static double slide(double frame,double step,double seconds,double elapsed) {
        long packed=Math.round(frame)-1;
        if(packed<0 || !Double.isFinite(elapsed))return 0;
        double phase=2*Math.clamp(elapsed,0,seconds)/seconds-1;
        return (packed/1000-packed%1000)*step*(1-Math.sin(phase*Math.PI/2))/2;
    }
    private static String path(DecisionPanelView.Element element,Map<String,String> assets,boolean fractional) {
        if(element.sprite()==null || element.kind().equals("radial"))return "";
        String path=assets.getOrDefault(element.sprite(),"");
        if(element.frameVariable()!=null && element.frame()==null)return "";
        if(element.frame()!=null) {
            double frame=element.frame();
            if(frame<1 || frame!=Math.rint(frame))return "";
            if(path.endsWith("/frame_0"))path=path.substring(0,path.length()-1)+(long)(frame-1);
            else if(frame!=1 && !fractional)return "";
        }
        return path;
    }
    private int frame(DecisionPanelView.Element element) {
        var fraction=fractions.get(element.sprite());
        return fraction==null || element.frame()==null?0:Math.clamp((long)(element.frame()-1),0,fraction.frames()-1);
    }
    private static Mask mask(String path) {
        var identifier=Identifier.tryParse("hoi:textures/gui/"+path+".png");
        var resource=identifier==null?Optional.<net.minecraft.server.packs.resources.Resource>empty():Minecraft.getInstance().getResourceManager().getResource(identifier);
        if(resource.isPresent())try(var input=resource.get().open();var image=com.mojang.blaze3d.platform.NativeImage.read(input)) {
            var clear=new BitSet(image.getWidth()*image.getHeight());
            for(int row=0;row<image.getHeight();row++)for(int column=0;column<image.getWidth();column++)if(image.getPixel(column,row)>>>24==0)clear.set(row*image.getWidth()+column);
            return new Mask(image.getWidth(),image.getHeight(),clear);
        } catch(java.io.IOException ignored) { }
        return null;
    }
    static double measure(DecisionPanelView.Measure value,double parent,double fallback) {
        return value==null?fallback:value.relative()?value.value()*parent/100:value.value()<0?Math.max(0,parent+value.value()):value.value();
    }
    private static int[] dimensions(String path) {
        if(path.isEmpty())return new int[]{0,0};
        var identifier=Identifier.tryParse("hoi:textures/gui/"+path+".png");
        if(identifier==null)return new int[]{0,0};
        var resource=Minecraft.getInstance().getResourceManager().getResource(identifier);
        if(resource.isPresent())try(var input=new DataInputStream(resource.get().open())) {
            if(input.readLong()==0x89504E470D0A1A0AL && input.readInt()==13 && input.readInt()==0x49484452) {
                int width=input.readInt(),height=input.readInt();
                if(width>0 && height>0 && width<=32768 && height<=32768)return new int[]{width,height};
            }
        } catch(java.io.IOException ignored) { }
        return new int[]{0,0};
    }
}
