package dev.hoi.client.map.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.map.MapModeToggle;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiUnits;
import dev.hoi.client.ui.country.CountryDisplays;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.client.map.commander.CommanderBattleMarkers.Placed;
import dev.hoi.client.map.commander.CommanderCounterGroups.*;
import dev.hoi.protocol.unit.UnitHud;
import dev.hoi.protocol.unit.UnitHud.*;
import dev.hoi.protocol.unit.UnitHudHover.Part;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.phys.Vec3;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;

public final class CommanderUnitHud {
    private static final float SIZE=1.75f;
    private static float width(Counter counter){return (counter.navy()?37:33)*SIZE;}
    private static float height(Counter counter){return (counter.navy()?18:14)*SIZE;}
    private static int columnWidth(UiUnits units,List<Line> rows){return rows.stream().mapToInt(row->units.size(width(row.counter()))).max().orElse(0);}
    private static int overhang(List<Line> rows,float dots) {
        int pixels=Minecraft.getInstance().getWindow().getGuiScale();
        return rows.stream().flatMap(row->pictures(row,dots).stream()).mapToInt(picture->Math.ceilDiv(-picture.x(),pixels)).filter(out->out>0).max().orElse(0);
    }
    private static Snapshot snapshot;
    private static Zoom zoom;
    private static Set<String> chosen=Set.of();
    private static String only="";
    private static List<Spot> spots=List.of();
    private static String dimension="";
    private static int age;
    private static final Set<String> selected=new LinkedHashSet<>();
    private static List<MapHit> drawn=List.of();
    private static String hovered="";
    record Picture(Part part,String name,int x,int y,int width,int height,int color) {
        Picture place(float dots,int clear) {
            int size=Math.max(1,Math.round(dots)),left=Math.round(x*dots+width*(dots-size)/2);
            return new Picture(part,name,x<0?left:Math.max(left,clear),Math.round(y*dots+height*(dots-size)/2),width*size,height*size,color);
        }
    }
    public record CommanderHudBox(Line line,int x,int y,int width,int height,float scale,List<Picture> pictures) implements MapHit {
        public Counter counter(){return line.counter();}
        Part part(double mx,double my) {
            var part=mx>=x&&mx<x+width&&my>=y&&my<y+height?Part.LIST:null;
            int pixels=Minecraft.getInstance().getWindow().getGuiScale();double px=(mx-x)*pixels,py=(my-y)*pixels;
            for(var picture:pictures)if(px>=picture.x()&&px<picture.x()+picture.width()&&py>=picture.y()&&py<picture.y()+picture.height())part=picture.part();
            return part;
        }
        public boolean contains(double mx,double my){return part(mx,my)!=null;}
    }
    private CommanderUnitHud() {}
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Snapshot.TYPE,(packet,context)->accept(packet));
        CommanderUnitHover.register();
        ClientTickEvents.END_CLIENT_TICK.register(client->{tick();CommanderUnitHover.tick();});
        HudVisibility.register(VanillaHudElements.BOSS_BAR,"hoi:unit_hud",false,(g,mx,my)->{draw(g,0);tooltip(g,mx,my);});
        ScreenEvents.AFTER_INIT.register((client,screen,w,h)-> {
            if(!(screen instanceof InputSidebarMovement.InputMovementScreen sidebar))return;
            ScreenEvents.afterBackground(screen).register((s,g,mx,my,delta)->draw(g,worldLeft()));
            ScreenEvents.afterExtract(screen).register((s,g,mx,my,delta)-> {
                if(mx>=worldLeft()&&!sidebar.covers(mx,my))tooltip(g,mx,my);
            });
        });
        CommanderBattleMarkers.register();
    }
    private static int worldLeft() {
        var screen=Minecraft.getInstance().gui.screen();
        return screen instanceof InputSidebarMovement.InputMovementScreen sidebar&&sidebar.allowsMovement()?sidebar.unitHudLeft():Integer.MAX_VALUE;
    }
    public static void accept(Snapshot packet) {
        boolean same=dimension.equals(packet.dimension());var previous=same?Set.copyOf(selected):Set.<String>of();var kept=drawn;
        reset();
        var client=Minecraft.getInstance();
        if(client.level==null||!packet.dimension().equals(client.level.dimension().identifier().toString()))return;
        packet.counters().stream().filter(c->previous.contains(c.key())&&selectable(c,packet.dimension())&&own(c)).forEach(c->selected.add(c.key()));
        previous.stream().filter(key->key.startsWith("unit/")).forEach(selected::add);
        dimension=packet.dimension();snapshot=packet;if(same)drawn=kept;CommanderPanels.counterSelectionRefreshed();CommanderOrders.selectionChanged();
    }
    public static void reset(){forget();dimension="";age=0;selected.clear();}
    private static void forget(){snapshot=null;zoom=null;chosen=Set.of();spots=List.of();drop(CommanderHudBox.class);}
    public static boolean selectAt(double x,double y) {
        var client=Minecraft.getInstance();
        if(client.level==null||client.gui.hud.isHidden()||!dimension.equals(client.level.dimension().identifier().toString()))return false;
        if(client.gui.screen()!=null&&x<worldLeft())return false;
        if(CommanderHud.covers(x,y))return false;
        if(!CommanderPanels.shift())selected.clear();
        if(hovered(x,y) instanceof CommanderHudBox box&&selectable(box.counter(),dimension)&&own(box.counter())){for(String key:box.line().keys())if(!selected.remove(key))selected.add(key);dev.hoi.client.audio.AudioUiSounds.play(selectionSound(box.counter()));CommanderPanels.mapSelectionChanged();return true;}
        CommanderPanels.mapSelectionChanged();return false;
    }
    public static void selectArea(double startX,double startY,double endX,double endY) {
        var client=Minecraft.getInstance();
        selected.clear();
        if(client.level==null||client.gui.hud.isHidden()||!dimension.equals(client.level.dimension().identifier().toString()))return;
        double left=Math.max(Math.min(startX,endX),client.gui.screen()==null?0:worldLeft());
        double top=Math.max(Math.min(startY,endY),HudMenuBar.height(client.getWindow().getGuiScaledWidth()));
        double right=Math.max(startX,endX),bottom=Math.max(startY,endY);
        for(var box:boxes())if(selectable(box.counter(),dimension)&&own(box.counter())&&box.x()<right&&box.x()+box.width()>left
                &&box.y()<bottom&&box.y()+box.height()>top&&!CommanderHud.covers(box.x()+box.width()/2.0,box.y()+box.height()/2.0))selected.addAll(box.line().keys());
        boxes().stream().filter(box->selected.contains(box.line().keys().getFirst())).findFirst().ifPresent(box->dev.hoi.client.audio.AudioUiSounds.play(selectionSound(box.counter())));
        CommanderPanels.mapSelectionChanged(true);
    }
    private static String selectionSound(Counter counter){return counter.navy()?"ui.fleet.select":counter.air()?"ui.aircraft.select":"ui.division.select";}
    private static boolean own(Counter counter){return counter.country().equals(dev.hoi.client.ClientCampaignHud.country());}
    static boolean selectable(Counter counter,String dimension) {
        if(dimension.startsWith("hoi:atlas_army_"))return !counter.navy()&&!counter.air();
        if(dimension.startsWith("hoi:atlas_navy_"))return counter.navy();
        if(dimension.startsWith("hoi:atlas_air_"))return counter.air();
        return !dimension.startsWith("hoi:atlas_");
    }
    static void clearSelection(){selected.clear();CommanderPanels.manualDivisionSelection();}
    static void replaceDivisions(Collection<String> ids){replaceKeys(ids.stream().map(id->"unit/"+id).toList());}
    static void replaceKeys(Collection<String> keys){var client=Minecraft.getInstance();if(client.level!=null){dimension=client.level.dimension().identifier().toString();age=0;}selected.clear();selected.addAll(keys);}
    static void removeDivisions(Set<String> ids){selected.removeIf(key->key.startsWith("unit/")&&ids.contains(key.substring(5)));}
    static void selectDivisions(Collection<String> ids,boolean toggle){var client=Minecraft.getInstance();if(client.level!=null){dimension=client.level.dimension().identifier().toString();age=0;}if(!toggle)selected.clear();for(String id:ids){String key="unit/"+id;if(!toggle||!selected.remove(key))selected.add(key);}CommanderPanels.mapSelectionChanged();}
    static String selected(){return selected.stream().findFirst().orElse("");}
    static Set<String> selectedKeys(){return Set.copyOf(selected);}
    public static List<CommanderHudBox> boxes(){return drawn(CommanderHudBox.class);}
    static <T> List<T> drawn(Class<T> kind){return drawn.stream().filter(kind::isInstance).map(kind::cast).toList();}
    static void drop(Class<?> kind){drawn=drawn.stream().filter(icon->!kind.isInstance(icon)).toList();}
    static void tick() {
        var client=Minecraft.getInstance();
        if(client.level==null||!dimension.equals(client.level.dimension().identifier().toString()))reset();
        else if(!dev.hoi.client.ClientCampaignHud.visible()&&age<40&&++age>=40)forget();
    }
    private static void draw(GuiGraphicsExtractor g,int left) {
        drawn=List.of();String raised=hovered;hovered="";
        var client=Minecraft.getInstance();
        if(client.level==null||client.player==null||client.gui.hud.isHidden()||left>=g.guiWidth())return;
        if(!dimension.equals(client.level.dimension().identifier().toString()))forget();
        var camera=client.gameRenderer.mainCamera();
        var matrix=camera.getViewRotationProjectionMatrix(new org.joml.Matrix4f());
        var forward=camera.forwardVector();
        Function<Vec3,float[]> project=point->CommanderBattleMarkers.project(g,matrix,camera.position(),forward,point);
        var result=new ArrayList<MapHit>();
        var units=new UiUnits(g.guiWidth(),g.guiHeight());
        int top=HudMenuBar.height(g.guiWidth())+4;
        g.enableScissor(left,top-4,g.guiWidth(),g.guiHeight());
        float scale=units.scale()*SIZE;if(snapshot!=null)group(client,camera.position().y,units.size(33*SIZE)/(double)g.guiHeight());
        var seen=new ArrayList<Seen>();
        for(var spot:spots) {
            if(spot.rows().stream().noneMatch(row->client.player.distanceToSqr(row.x(),row.y(),row.z())<=UnitHud.RANGE*UnitHud.RANGE))continue;
            var relative=new Vec3(spot.x(),spot.y()+3.1,spot.z()).subtract(camera.position());
            double depth=relative.x*forward.x()+relative.y*forward.y()+relative.z*forward.z();if(depth<=0)continue;
            var projected=matrix.transformProject(relative.toVector3f());
            if(!projected.isFinite()||Math.abs(projected.x)>1||Math.abs(projected.y)>1)continue;
            seen.add(new Seen(spot,CommanderCounterGroups.priority(spot,raised),depth,projected.x,projected.y));
        }
        CommanderBattleMarkers.collect(g,project,raised,seen);
        for(var at:CommanderCounterGroups.order(seen)) {
            if(!(at.icon() instanceof Spot spot)){CommanderBattleMarkers.draw(g,project,left,at,result);continue;}
            int centerX=Math.round((at.x()+1)*g.guiWidth()/2);
            int column=centerX-(spot.columns().stream().mapToInt(rows->columnWidth(units,rows)).sum()+spot.columns().stream().skip(1).mapToInt(rows->overhang(rows,dots(scale))).sum())/2;
            for(var rows:spot.columns()) {
                int columnWidth=columnWidth(units,rows);if(rows!=spot.columns().getFirst())column+=overhang(rows,dots(scale));
                int y=Math.round((1-at.y())*g.guiHeight()/2)-rows.stream().mapToInt(row->units.size(height(row.counter()))).sum()/2;
                for(var row:rows) {
                    int rowWidth=units.size(width(row.counter())),rowHeight=units.size(height(row.counter()));
                    int x=column+columnWidth/2-rowWidth/2;
                    if(row.priority()==spot.priority()&&x>=left&&x+rowWidth<=g.guiWidth()&&y>=top&&y+rowHeight<=g.guiHeight()) {
                        var box=new CommanderHudBox(row,x,y,rowWidth,rowHeight,scale,pictures(row,dots(scale)));result.add(box);counter(g,box);
                    }
                    y+=rowHeight;
                }
                column+=columnWidth;
            }
        }
        g.disableScissor();drawn=List.copyOf(result);
    }
    private static void group(Minecraft client,double eye,double counter) {
        var picked=CommanderPanels.mapSelection();var now=Zoom.of(CommanderCounterGroups.height(eye-snapshot.ground(),client.options.fov().get(),counter),dimension,picked.size());
        String country=MapModeToggle.PLAYERS_ONLY.on()?ClientCampaignHud.country():"";if(now.equals(zoom)&&picked.equals(chosen)&&country.equals(only))return;
        zoom=now;chosen=picked;only=country;spots=CommanderCounterGroups.of(snapshot,zoom,chosen,only);
    }
    private static float dots(float scale){return .5f*scale*Minecraft.getInstance().getWindow().getGuiScale();}
    private static List<Picture> pictures(Line line,float dots) {
        if(line.coarse())return List.of();var c=line.counter();
        boolean training=c.status()==Status.TRAINING,acting=c.action()!=Counter.NO_ACTION;int clear=c.navy()?0:Digits.of(text(label(c)),34,6,57,20,21,dots).end();
        var list=new ArrayList<Picture>();
        if(c.attrition())list.add(new Picture(Part.ATTRITION,"attrition",-4,-1,16,16,0xFFFF4D4D).place(dots,clear));
        if(c.air()&&c.status()==Status.IDLE)list.add(new Picture(Part.MISSION,"no_orders",-10,8,12,14,0xFFFFFFFF).place(dots,clear));
        if(c.entrenchment()>0&&!training&&!acting)list.add(new Picture(Part.ENTRENCHMENT,"entrenchment/frame_"+(c.entrenchment()-1),56,8,8,11,0xFFFFFFFF).place(dots,clear));
        if(training)list.add((c.air()?new Picture(Part.MISSION,"air_training",-14,7,14,14,0xFFFFFFFF):new Picture(Part.LIST,"training",c.navy()?63:54,8,12,12,0xFFFFFFFF)).place(dots,clear));
        if(acting)list.add(new Picture(Part.ACTION,"action/frame_"+c.action(),54,7,12,12,0xFFFFFFFF).place(dots,clear));
        return List.copyOf(list);
    }
    private static void counter(GuiGraphicsExtractor g,CommanderHudBox box) {
        var c=box.counter();
        int w=c.navy()?74:66,h=c.navy()?36:27;
        g.pose().pushMatrix();g.pose().translate(box.x(),box.y());g.pose().scale(.5f*box.scale());
        boolean coarse=box.line().coarse();var background=Identifier.parse("hoi:textures/gui/unit_hud/"+(c.navy()?"navy":"army")+"_background"+(c.navy()&&coarse?"_far":"")+".png");
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,background,0,0,0,0,w,h,w,h,tint(c));
        if(coarse)UiAssets.draw(g,HudMenuBar.flagTexture(c.country()),4,c.navy()?10:5,28,18);else details(g,c);
        if(c.navy()) {
            number(g,text(Integer.toString(c.capitals())),33,3,64,17,21,dots(box.scale()));
            number(g,text(count(c.count()-c.capitals())),33,18,64,32,21,dots(box.scale()));
            if(c.capitals()>0)UiAssets.draw(g,"unit_hud/capital",59,7,7,7);
        } else number(g,text(label(c)),34,6,57,20,21,dots(box.scale()));
        if(box.line().selected())UiAssets.draw(g,"unit_hud/"+(c.navy()?"navy":"army")+"_selected",0,0,c.navy()?74:68,c.navy()?36:28);
        g.pose().scale(1/dots(box.scale()));
        for(var picture:box.pictures())UiAssets.drawTinted(g,"unit_hud/"+picture.name(),picture.x(),picture.y(),picture.width(),picture.height(),picture.color());
        g.pose().popMatrix();
    }
    private static void details(GuiGraphicsExtractor g,Counter c) {
        if(c.color()!=Counter.NO_COLOR)UiAssets.drawTinted(g,"unit_hud/"+(c.navy()?"navy":"army")+"_group_marker",c.navy()?63:55,2,c.navy()?9:10,c.navy()?32:23,0xFF000000|c.color());
        UiAssets.draw(g,"unit_hud/"+(c.navy()?"navy":"army")+"_overlay",3,3,30,c.navy()?29:20);
        UiAssets.drawTinted(g,"unit_hud/"+(c.unknown()?"no_intel":c.type()),3,3,30,12,c.navy()||c.air()?0xFFFFFFFF:tint(c));
        int flagY=c.navy()?22:15;
        int barX=c.navy()||c.air()?14:15;
        if(!c.air()&&!c.unknown())bar(g,"organization",barX,flagY,c.organization());
        if(!c.unknown())bar(g,"strength",barX,flagY+4,c.strength());
        String flag=HudMenuBar.flagTexture(c.country());
        if(!flag.equals("country/"+c.country().toLowerCase(Locale.ROOT)+"/flag")
                || !UiAssets.draw(g,"unit_hud/flags/"+c.country().toLowerCase(Locale.ROOT),c.navy()||c.air()?4:5,flagY,10,7))
            UiAssets.draw(g,flag,c.navy()||c.air()?4:5,flagY,10,7);
    }
    static void number(GuiGraphicsExtractor g,FormattedCharSequence value,int left,int top,int right,int bottom,int room,float dots) {
        var font=Minecraft.getInstance().font;var bounds=font.prepareText(value,0,0,0xFFFFFFFF,false,false,0).bounds();if(bounds==null)return;
        var digits=Digits.of(value,left,top,right,bottom,room,dots);
        g.pose().pushMatrix();g.pose().translate(digits.x()/dots,digits.y()/dots);g.pose().scale(digits.size()/dots);
        g.text(font,value,0,-bounds.top(),0xFFFFFFFF,false);
        g.pose().popMatrix();
    }
    static FormattedCharSequence text(String value){return Component.literal(value).getVisualOrderText();}
    private record Digits(int x,int y,int end,int size) {
        static Digits of(FormattedCharSequence value,int left,int top,int right,int bottom,int room,float dots) {
            int width=Minecraft.getInstance().font.width(value)-1,size=Math.max(1,(int)Math.min(room*dots/Math.max(17,width),(bottom-top-3)*dots/7));
            int x=(Math.round(left*dots)+Math.round(right*dots)-width*size)/2,y=(Math.round(top*dots)+Math.round(bottom*dots)-7*size)/2;
            return new Digits(x,y,x+width*size,size);
        }
    }
    private static int tint(Counter counter) {
        return MapModeToggle.COUNTRY_COLORS.on()?0xFF000000|CountryDisplays.color(counter.country()):switch(counter.allegiance()) {
            case OURS -> 0xFF52B563;
            case ALLIED -> 0xFF4FA6F0;
            case ENEMY -> 0xFFE84D4D;
            case OTHER -> 0xFFCCCCCC;
        };
    }
    private static void bar(GuiGraphicsExtractor g,String name,int x,int y,double ratio) {
        g.fill(x,y,x+17,y+3,0xFF172319);
        g.pose().pushMatrix();g.pose().translate(x,y+3);g.pose().rotate(-(float)Math.PI/2);
        g.blit(Identifier.parse("hoi:textures/gui/unit_hud/"+name+".png"),0,0,3,(int)Math.round(17*ratio),0,1,0,(float)ratio);
        g.pose().popMatrix();
    }
    private static String label(Counter counter){return counter.unknown()?"?":count(counter.count());}
    private static String count(int value) {
        return value<1000?Integer.toString(value):BigDecimal.valueOf(value).movePointLeft(value<1_000_000?3:6).setScale(1,RoundingMode.DOWN).stripTrailingZeros().toPlainString()+(value<1_000_000?"K":"M");
    }
    public static boolean covers(double mx,double my){return hovered(mx,my)!=null;}
    static MapHit hovered(double mx,double my){return Minecraft.getInstance().gui.hud.isHidden()||CommanderHud.covers(mx,my)?null:CommanderCounterGroups.top(drawn,mx,my);}
    private static void tooltip(GuiGraphicsExtractor g,int mx,int my) {
        var top=hovered(mx,my);if(top instanceof Placed icon){hovered=icon.marker().id();CommanderBattleMarkers.tooltip(g,icon,mx,my);}
        if(!(top instanceof CommanderHudBox box))return;hovered=box.counter().stack();
        String text=CommanderUnitHover.point(box.line().hover(),box.part(mx,my),box.line().coarse());
        if(!text.isEmpty())Tooltips.drawSourceScrollable(g,Minecraft.getInstance().font,text,mx,my,g.guiWidth(),g.guiHeight(),0);
    }
}
