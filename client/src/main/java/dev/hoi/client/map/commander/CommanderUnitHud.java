package dev.hoi.client.map.commander;

import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.UiUnits;
import dev.hoi.protocol.unit.UnitHud;
import dev.hoi.protocol.unit.UnitHud.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

public final class CommanderUnitHud {
    private static final float SIZE=1.75f;
    private static float width(Counter counter){return (counter.navy()?37:33)*SIZE;}
    private static float height(Counter counter){return (counter.navy()?18:14)*SIZE;}
    private static int columnWidth(UiUnits units,List<Counter> rows){return rows.stream().mapToInt(row->units.size(width(row))).max().orElse(0);}
    private static List<List<List<Counter>>> groups=List.of();
    private static String dimension="";
    private static int age;
    private static final Set<String> selected=new LinkedHashSet<>();
    private static List<CommanderHudBox> boxes=List.of();
    public record CommanderHudBox(Counter counter,int x,int y,int width,int height,float scale) {
        boolean contains(double mx,double my){return mx>=x&&mx<x+width&&my>=y&&my<y+height;}
    }
    private CommanderUnitHud() {}
    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(Snapshot.TYPE,(packet,context)->accept(packet));
        ClientTickEvents.END_CLIENT_TICK.register(client->tick());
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
    public static void accept(Snapshot snapshot) {
        var previous=dimension.equals(snapshot.dimension())?Set.copyOf(selected):Set.<String>of();
        reset();
        var client=Minecraft.getInstance();
        if(client.level==null||!snapshot.dimension().equals(client.level.dimension().identifier().toString()))return;
        snapshot.counters().stream().filter(c->previous.contains(c.key())&&selectable(c,snapshot.dimension())&&own(c)).forEach(c->selected.add(c.key()));
        previous.stream().filter(key->key.startsWith("unit/")).forEach(selected::add);
        dimension=snapshot.dimension();
        var grouped=new LinkedHashMap<String,LinkedHashMap<String,List<Counter>>>();
        for(var counter:snapshot.counters())grouped.computeIfAbsent(counter.x()+"|"+counter.y()+"|"+counter.z(),key->new LinkedHashMap<>()).computeIfAbsent(counter.country(),key->new ArrayList<>()).add(counter);
        groups=grouped.values().stream().map(countries->countries.values().stream().map(List::copyOf).toList()).toList();CommanderPanels.counterSelectionRefreshed();CommanderOrders.selectionChanged();
    }
    public static void reset(){groups=List.of();boxes=List.of();dimension="";age=0;selected.clear();}
    public static boolean selectAt(double x,double y) {
        var client=Minecraft.getInstance();
        if(client.level==null||client.gui.hud.isHidden()||!dimension.equals(client.level.dimension().identifier().toString()))return false;
        if(client.gui.screen()!=null&&x<worldLeft())return false;
        if(CommanderHud.covers(x,y))return false;
        if(!CommanderPanels.shift())selected.clear();
        for(int i=boxes.size()-1;i>=0;i--) {
            var box=boxes.get(i);
            if(box.contains(x,y)&&selectable(box.counter(),dimension)&&own(box.counter())){if(!selected.remove(box.counter().key()))selected.add(box.counter().key());dev.hoi.client.audio.AudioUiSounds.play(selectionSound(box.counter()));CommanderPanels.mapSelectionChanged();return true;}
        }
        CommanderPanels.mapSelectionChanged();return false;
    }
    public static void selectArea(double startX,double startY,double endX,double endY) {
        var client=Minecraft.getInstance();
        selected.clear();
        if(client.level==null||client.gui.hud.isHidden()||!dimension.equals(client.level.dimension().identifier().toString()))return;
        double left=Math.max(Math.min(startX,endX),client.gui.screen()==null?0:worldLeft());
        double top=Math.max(Math.min(startY,endY),HudMenuBar.height(client.getWindow().getGuiScaledWidth()));
        double right=Math.max(startX,endX),bottom=Math.max(startY,endY);
        for(var box:boxes)if(selectable(box.counter(),dimension)&&own(box.counter())&&box.x()<right&&box.x()+box.width()>left
                &&box.y()<bottom&&box.y()+box.height()>top&&!CommanderHud.covers(box.x()+box.width()/2.0,box.y()+box.height()/2.0))selected.add(box.counter().key());
        boxes.stream().map(CommanderHudBox::counter).filter(c->selected.contains(c.key())).findFirst().ifPresent(c->dev.hoi.client.audio.AudioUiSounds.play(selectionSound(c)));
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
    public static List<CommanderHudBox> boxes(){return boxes;}
    static void tick() {
        var client=Minecraft.getInstance();
        if(client.level==null||!dimension.equals(client.level.dimension().identifier().toString()))reset();
        else if(!dev.hoi.client.ClientCampaignHud.visible()&&age<40&&++age>=40){groups=List.of();boxes=List.of();}
    }
    private static void draw(GuiGraphicsExtractor g,int left) {
        boxes=List.of();
        var client=Minecraft.getInstance();
        if(groups.isEmpty()||client.level==null||client.player==null||client.gui.hud.isHidden()||left>=g.guiWidth()
                ||!dimension.equals(client.level.dimension().identifier().toString()))return;
        var camera=client.gameRenderer.mainCamera();
        var matrix=camera.getViewRotationProjectionMatrix(new org.joml.Matrix4f());
        var forward=camera.forwardVector();
        var result=new ArrayList<CommanderHudBox>();
        var units=new UiUnits(g.guiWidth(),g.guiHeight());
        int top=HudMenuBar.height(g.guiWidth())+4;
        g.enableScissor(left,top,g.guiWidth(),g.guiHeight());
        for(var countries:groups) {
            var c=countries.getFirst().getFirst();
            if(c.distanceSquared(client.player.getX(),client.player.getY(),client.player.getZ())>UnitHud.RANGE*UnitHud.RANGE)continue;
            var relative=new Vec3(c.x(),c.y()+3.1,c.z()).subtract(camera.position());
            if(relative.x*forward.x()+relative.y*forward.y()+relative.z*forward.z()<=0)continue;
            var projected=matrix.transformProject(relative.toVector3f());
            if(!projected.isFinite()||Math.abs(projected.x)>1||Math.abs(projected.y)>1)continue;
            int centerX=Math.round((projected.x+1)*g.guiWidth()/2);
            int column=centerX-countries.stream().mapToInt(rows->columnWidth(units,rows)).sum()/2;
            for(var rows:countries) {
                int columnWidth=columnWidth(units,rows);
                int y=Math.round((1-projected.y)*g.guiHeight()/2)-rows.stream().mapToInt(row->units.size(height(row))).sum()/2;
                for(var row:rows) {
                    int rowWidth=units.size(width(row)),rowHeight=units.size(height(row));
                    int x=column+columnWidth/2-rowWidth/2;
                    if(x>=left&&x+rowWidth<=g.guiWidth()&&y>=top&&y+rowHeight<=g.guiHeight()) {
                        var box=new CommanderHudBox(row,x,y,rowWidth,rowHeight,units.scale()*SIZE);result.add(box);counter(g,box);
                    }
                    y+=rowHeight;
                }
                column+=columnWidth;
            }
        }
        g.disableScissor();boxes=List.copyOf(result);
    }
    private static void counter(GuiGraphicsExtractor g,CommanderHudBox box) {
        var c=box.counter();
        int w=c.navy()?74:66,h=c.navy()?36:27;
        g.pose().pushMatrix();g.pose().translate(box.x(),box.y());g.pose().scale(.5f*box.scale());
        var background=Identifier.parse("hoi:textures/gui/unit_hud/"+(c.navy()?"navy":"army")+"_background.png");
        g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED,background,0,0,0,0,w,h,w,h,tint(c.allegiance()));
        UiAssets.draw(g,"unit_hud/"+(c.navy()?"navy":"army")+"_overlay",3,3,30,c.navy()?29:20);
        UiAssets.drawTinted(g,"unit_hud/"+c.type(),3,3,30,12,c.navy()||c.air()?0xFFFFFFFF:tint(c.allegiance()));
        int flagY=c.navy()?22:15;
        int barX=c.navy()||c.air()?14:15;
        if(!c.air())bar(g,"organization",barX,flagY,c.organization());
        bar(g,"strength",barX,flagY+4,c.strength());
        String flag=HudMenuBar.flagTexture(c.country());
        if(!flag.equals("country/"+c.country().toLowerCase(Locale.ROOT)+"/flag")
                || !UiAssets.draw(g,"unit_hud/flags/"+c.country().toLowerCase(Locale.ROOT),c.navy()||c.air()?4:5,flagY,10,7))
            UiAssets.draw(g,flag,c.navy()||c.air()?4:5,flagY,10,7);
        if(c.navy()) {
            number(g,box,Integer.toString(c.capitals()),33,3,64,17);
            number(g,box,count(c.count()-c.capitals()),33,18,64,32);
            if(c.capitals()>0)UiAssets.draw(g,"unit_hud/capital",59,7,7,7);
        } else number(g,box,c.unknown()?"0":count(c.count()),34,6,57,20);
        if(c.status()==Status.TRAINING)UiAssets.draw(g,"unit_hud/"+(c.air()?"air_training":"training"),c.air()?-14:c.navy()?63:54,c.air()?7:8,c.air()?14:12,c.air()?14:12);
        if(c.air()&&c.status()==Status.IDLE)UiAssets.draw(g,"unit_hud/no_orders",-10,8,12,14);
        if(CommanderPanels.counterSelected(c.key()))UiAssets.draw(g,"unit_hud/"+(c.navy()?"navy":"army")+"_selected",0,0,c.navy()?74:68,c.navy()?36:28);
        g.pose().popMatrix();
    }
    private static void number(GuiGraphicsExtractor g,CommanderHudBox box,String value,int left,int top,int right,int bottom) {
        var client=Minecraft.getInstance();
        float dots=.5f*box.scale()*client.getWindow().getGuiScale();
        int width=client.font.width(value)-1,size=Math.max(1,(int)(21*dots/Math.max(17,width)));
        int x=(Math.round(left*dots)+Math.round(right*dots)-width*size)/2,y=(Math.round(top*dots)+Math.round(bottom*dots)-7*size)/2;
        g.pose().pushMatrix();g.pose().translate(x/dots,y/dots);g.pose().scale(size/dots);
        g.text(client.font,value,0,-client.font.prepareText(value,0,0,0xFFFFFFFF,false,0).bounds().top(),0xFFFFFFFF,false);
        g.pose().popMatrix();
    }
    private static int tint(Allegiance allegiance) {
        return switch(allegiance) {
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
    private static String count(int value) {
        return value<1000?Integer.toString(value):BigDecimal.valueOf(value).movePointLeft(value<1_000_000?3:6).setScale(1,RoundingMode.DOWN).stripTrailingZeros().toPlainString()+(value<1_000_000?"K":"M");
    }
    static String percent(double ratio){return BigDecimal.valueOf(ratio).setScale(5,RoundingMode.HALF_EVEN).movePointRight(2).setScale(0,RoundingMode.DOWN).toPlainString()+"%";}
    private static void tooltip(GuiGraphicsExtractor g,int mx,int my) {
        if(Minecraft.getInstance().gui.hud.isHidden()||CommanderHud.covers(mx,my))return;
        Counter hovered=null;
        for(var box:boxes)if(box.contains(mx,my))hovered=box.counter();
        if(hovered==null||hovered.navy()||hovered.air())return;
        if(dev.hoi.client.ui.tooltip.TooltipLayer.defer(g,()->tooltip(g,mx,my)))return;
        var c=hovered;var font=Minecraft.getInstance().font;
        int w=Math.min(274,dev.hoi.client.ui.tooltip.Tooltips.width(g.guiWidth()));
        var title=font.split(Component.literal(c.countryName()+" · "+(c.unknown()?"?":c.name()+" "+c.count()+"개")),Math.max(1,(int)(w/UiText.scale(font))));
        int cellWidth=c.unknown()?80:44;
        int titleCount=Math.min(3,title.size()),columns=Math.max(1,w/cellWidth);
        int h=titleCount*12+42+((c.battalions().size()+columns-1)/columns)*16;
        var position=dev.hoi.client.ui.tooltip.Tooltips.inside(g.guiWidth(),g.guiHeight(),mx+12,my+12,w,h);
        int x=position.x(),y=position.y();
        g.nextStratum();dev.hoi.client.ui.tooltip.Tooltips.frame(g,x,y,w,h);
        for(int i=0;i<titleCount;i++)UiText.text(g,font,title.get(i),x,y+i*12,0xFFFFFFFF);
        int line=y+2+titleCount*12;
        String[] labels={"평균 조직력","평균 내구도","보급 상황"};
        double[] ratios={c.organization(),c.strength(),c.supply()};
        for(int i=0;i<labels.length;i++)UiText.text(g,font,Component.literal(labels[i]+": ").append(Component.literal(c.unknown()&&i==2?"0":percent(ratios[i])).withColor(dev.hoi.client.ui.tooltip.Tooltips.GOLD)),x,line+i*12,0xFFFFFFFF);
        int i=0;
        for(var entry:new TreeMap<>(c.battalions()).entrySet()) {
            int bx=x+i%columns*cellWidth,by=line+40+i/columns*16;
            UiAssets.drawTinted(g,"unit_hud/"+entry.getKey(),bx,by,16,12,tint(c.allegiance()));
            UiText.leftSingleLine(g,font,Component.literal(c.unknown()?entry.getValue()+"–"+c.battalionMaximums().get(entry.getKey()):Integer.toString(entry.getValue())),bx+18,by,cellWidth-18,12,0xFFFFFFFF);i++;
        }
    }
}
