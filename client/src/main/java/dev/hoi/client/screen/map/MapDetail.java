package dev.hoi.client.screen.map;

import dev.hoi.client.ui.*;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.protocol.dialog.DialogView;
import dev.hoi.client.screen.dialog.DialogCoordinator;
import dev.hoi.client.screen.dialog.DialogScreen;
import dev.hoi.client.ui.country.*;
import dev.hoi.client.ui.hud.*;
import dev.hoi.client.ui.politics.*;
import dev.hoi.client.ui.tooltip.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import java.util.*;

public final class MapDetail extends DialogScreen implements InputSidebarMovement.InputMovementScreen, UiPanelSlide.SlidePanel {
    private int pane, tall, sharedScroll;
    private double scale;
    private final CountryFlagStack ownerFlags = new CountryFlagStack(), claimFlags = new CountryFlagStack();
    private int tooltipScroll;
    private DialogView.Tile hovered;
    private long accessPendingRevision = -1;
    private record MapHover(DialogView.Tile tile, int x, int y, int w, int h) {}
    private final List<MapHover> hovers = new ArrayList<>();
    public MapDetail(DialogView view) { super(view); }
    MapDetail(DialogView view, java.util.function.BiConsumer<DialogView, String> send) { super(view, send); }
    @Override public void update(DialogView next) {
        if (next.token().equals(view().token()) && next.revision() > view().revision()) accessPendingRevision = -1;
        super.update(next);
    }
    @Override public List<UiSlideWindow> slideWindows() { return pane == 0 ? List.of() : List.of(new UiSlideWindow(sea() ? UiSlideSource.SEA_REGION : UiSlideSource.STATE, (float)scale, panelLeft(), panelTop(), panelLeft() + pane, panelTop() + tall)); }
    private boolean sea() { return view().image().equals("map_detail/sea"); }
    @Override public int panelLeft() { return 0; }
    @Override public int panelTop() { return height - tall; }
    @Override public int panelWidth() { return pane; }
    @Override public int panelHeight() { return tall; }
    @Override protected void init() {
        int sourceWidth = sea() ? 433 : 463, sourceHeight = sea() ? 300 : 683;
        scale = Math.min(.5, Math.min((width - 8) / (double)sourceWidth, (height - HudMenuBar.height(width) - 4) / (double)sourceHeight));
        pane = (int)Math.ceil(sourceWidth * scale); tall = (int)Math.ceil(sourceHeight * scale);
        if (sea()) {
            var access = tiles("access");
            var levels = List.of("ALLOWED", "AVOID", "BLOCKED");
            for (int i = 0; i < Math.min(3, access.size()); i++) {
                var tile = access.get(i);
                String choice = "naval_access/" + levels.get(i), texture = "map_detail/access_" + i;
                boolean authorized = view().choices().stream().anyMatch(c -> c.id().equals(choice));
                String label = view().choices().stream().filter(c -> c.id().equals(choice)).map(DialogView.Choice::label).findFirst().orElse(tile.detail().split("\\R", 2)[0]);
                int column = 21 + i * 35;
                var button = new UiPanelButton(label, x(column), y(248), n(31), n(33), () -> {
                    if (accessPendingRevision >= 0 || view().choices().stream().noneMatch(c -> c.id().equals(choice))) return;
                    accessPendingRevision = view().revision();
                    choose(choice);
                    rebuildWidgets();
                }) {
                    @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) {
                        source(g);
                        if (authorized) UiAssets.draw(g, texture, column, 248, 31, 33);
                        else UiAssets.drawGrayscale(g, texture, column, 248, 31, 33);
                        if (tile.value().equals("selected")) UiAssets.draw(g, "map_detail/access_highlight", column, 248, 32, 32);
                        g.pose().popMatrix();
                    }
                };
                button.active = authorized && accessPendingRevision < 0;
                addRenderableWidget(button);
            }
            var losses = tiles("losses");
            if (!losses.isEmpty()) addRenderableWidget(new UiPanelButton(losses.getFirst().name(), x(378), y(245), n(37), n(36), () -> { choose(""); dev.hoi.client.map.commander.CommanderHud.openNavalLosses(); }) {
                @Override protected void extractContents(GuiGraphicsExtractor g, int mx, int my, float delta) { source(g); UiAssets.draw(g, losses.getFirst().icon(), 378, 245, 37, 36); g.pose().popMatrix(); }
            });
        }
        addRenderableWidget(dev.hoi.client.ui.UiMenuStyle.close("raids/gfx_closebutton_small/frame_0", (float)((sea() ? 398 : 425) * scale), (float)(bottom() + (sea() ? 5 : 9) * scale), (float)(26 * scale), (float)(26 * scale), this::onClose));
        if(dev.hoi.client.ClientCampaignHud.visible())HudMenuBar.buttons(width,dev.hoi.client.ClientCampaignHud.country(),null,dev.hoi.client.HoiClient::openMenu).forEach(this::addRenderableWidget);
    }
    private double bottom() { return height - (sea() ? 300 : 683) * scale; }
    private int x(double n) { return (int)Math.round(n * scale); }
    private int y(double n) { return (int)Math.round(bottom() + n * scale); }
    private int n(double n) { return (int)Math.round(n * scale); }
    private void source(GuiGraphicsExtractor g) {
        g.pose().pushMatrix();
        g.pose().translate(0, (float)bottom());
        g.pose().scale((float)scale);
    }
    private List<DialogView.Tile> tiles(String section) { return view().tiles().stream().filter(t -> t.section().equals(section)).toList(); }
    private void label(GuiGraphicsExtractor g,String value,int px,int py,int w,int h) {
        label(g,UiNativeFont.VCR02_14,value,px,py,w,h,true);
    }
    private void label(GuiGraphicsExtractor g,UiNativeFont face,String value,int px,int py,int w,int h,boolean centered) {
        UiText.marqueeCell(g,face.font(),Tooltips.sentences(Component.literal(value)),px,py,w,h,UiMenuStyle.TEXT,false,centered?0:-1);
    }
    private void cell(GuiGraphicsExtractor g,DialogView.Tile tile,int x,int y,int w,int h,boolean standing) {
        UiAssets.draw(g,standing?"map_detail/standing":"map_detail/shared",x,y,w,h);
        if(!tile.icon().isEmpty())UiAssets.draw(g,tile.icon(),x+(standing?12:10),y+(standing?7:2),45,45);
        if(!tile.overlay().isEmpty())UiAssets.draw(g,tile.overlay(),x+(standing?12:10),y+(standing?7:2),45,45);
        if(standing){
            UiAssets.draw(g,"map_detail/level_bg",x+6,y+50,50,28);
            var value=Component.literal(level(tile.value()));var font=UiNativeFont.VCR02_14.font();
            UiText.marquee(g,font,value,x+6,y+64-UiText.inkMiddle(font,value.getVisualOrderText()),50,1,UiMenuStyle.TEXT,false,0);
        }
        hovers.add(new MapHover(tile,x,y,w,h));
        if(tile.gauge()!=null) {
            int slotX=x+(standing?4:2),slotY=y+(standing?9:3);
            float fraction=(float)tile.gauge().fraction();
            g.pose().pushMatrix();
            g.pose().translate(slotX+1,slotY+39);
            g.pose().rotate((float)(-Math.PI/2));
            g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/map_detail/damage_bg.png"),0,0,38,5,0,1,0,1);
            if(fraction>0)g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/map_detail/damage_bar.png"),0,0,Math.round(38*fraction),5,0,fraction,0,1);
            g.pose().popMatrix();
            hovers.addFirst(new MapHover(new DialogView.Tile(tile.section(),tile.name(),"","",tile.gauge().tooltip()),slotX,slotY,7,40));
        }
    }
    private static String level(String value) {
        String[] parts=value.split("/");
        if(value.equals("0/0"))return "§7"+value+"§r";
        if(parts.length==2&&parts[0].equals(parts[1]))return "§a"+value+"§r";
        return value;
    }
    private void flags(GuiGraphicsExtractor g,List<DialogView.Tile> values,CountryFlagStack stack,int py) {
        var order=stack.update(values.stream().map(t->t.section()+":"+t.icon()).toList());
        for(int i=0;i<order.size();i++) {
            String id=order.get(i);
            var tile=values.stream().filter(t->id.equals(t.section()+":"+t.icon())).findFirst().orElseThrow();
            int px=CountryFlagStack.left(i,order.size(),20,120,52);
            CountryFlagStack.draw(g,tile.icon(),px,py,52,38);
            hovers.add(new MapHover(tile,px,py,CountryFlagStack.visibleWidth(i,order.size(),20,120,52),38));
        }
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta) {
        hovers.clear();
        if(!DialogCoordinator.renderingContent()&&dev.hoi.client.ClientCampaignHud.visible())HudMenuBar.draw(g,width,dev.hoi.client.ClientCampaignHud.hud(),mx,my,0);
        source(g);
        UiAssets.draw(g,sea()?"map_detail/sea":"map_detail/state",0,0,sea()?433:463,sea()?300:683);
        if(!sea())label(g,UiNativeFont.VCR02_24,view().title(),13,5,436,30,true);
        if(sea())sea(g);else land(g);
        g.pose().popMatrix();
        for(var child:children())if(child instanceof net.minecraft.client.gui.components.Renderable r)r.extractRenderState(g,mx,my,delta);
        var current=hovered(mx,my).findFirst().orElse(null);
        if(!Objects.equals(current,hovered))tooltipScroll=0;
        hovered=current;
        if(current!=null&&!(current.detail()+current.name()+current.value()).isBlank()) {
            String detail=current.detail();
            if(detail.isBlank())detail="§e"+current.name()+"§r"+(current.value().isEmpty()?"":"\n"+current.value());
            else if(current.section().equals("features")&&!current.name().isEmpty()&&!detail.split("\\R",2)[0].replaceAll("§.","").equals(current.name()))detail="§e"+current.name()+"§r\n"+detail;
            tooltipScroll=PoliticsTooltip.drawDetail(g,detail,mx,my,width,height,tooltipScroll);
        }
    }
    private void land(GuiGraphicsExtractor g) {
        label(g,"주 소유국",10,41,140,20);
        var owners=new ArrayList<>(tiles("owner"));owners.addAll(tiles("controller"));
        flags(g,owners,ownerFlags,54);
        label(g,"타국의 주장",10,97,140,20);
        flags(g,tiles("claims"),claimFlags,109);
        var population=tiles("population");
        if(!population.isEmpty()){UiAssets.draw(g,"map_detail/population",15,154,38,35);label(g,"§e"+population.getFirst().value(),54,161,81,20);hovers.add(new MapHover(population.getFirst(),15,154,124,38));}
        for(String section:List.of("resistance","compliance")) {
            var values=tiles(section);if(values.isEmpty())continue;
            var tile=values.getFirst();int py=section.equals("resistance")?201:236;
            UiAssets.draw(g,tile.icon(),14,py-7,29,30);
            UiAssets.draw(g,"map_detail/"+section+"_bg",49,py,87,19);
            double fraction=0;
            try{fraction=Math.clamp(Double.parseDouble(tile.value().replace("%",""))/100,0,1);}catch(NumberFormatException ignored){}
            if(tile.gauge()!=null)fraction=tile.gauge().fraction();
            if(fraction>0) {
                g.enableScissor(52,py+2,52+(int)Math.round(81*fraction),py+16);
                UiAssets.draw(g,"map_detail/"+section+"_bar",52,py+2,81,14);
                g.disableScissor();
            }
            var targets=tiles("resistance_target");
            if(section.equals("resistance")&&!targets.isEmpty()&&targets.getFirst().gauge()!=null) {
                var target=targets.getFirst();
                int markerLeft=47+(int)Math.round(81*target.gauge().fraction());
                UiAssets.draw(g,target.icon(),markerLeft,py-3,10,24);
                hovers.add(new MapHover(target,markerLeft,py-3,10,24));
            }
            label(g,UiNativeFont.HOI_18MBS,tile.value(),49,py,87,19,true);
            hovers.add(new MapHover(tile,14,py-7,122,32));
        }
        var buildings=tiles("state");for(int i=0;i<buildings.size();i++)cell(g,buildings.get(i),153+i*59,47,62,84,true);
        var slots=tiles("slots");
        String slotValue=slots.isEmpty()?"0":"§6"+slots.getFirst().value().replace("/","§f/§6");
        label(g,UiNativeFont.VCR02_14,"열린 슬롯 "+slotValue+"§r개",165,143,265,21,false);
        if(!slots.isEmpty())hovers.add(new MapHover(slots.getFirst(),149,137,289,25));
        var shared=tiles("shared");
        boolean unknown=shared.isEmpty();
        sharedScroll=Math.clamp(sharedScroll,0,Math.max(0,(shared.size()+4)/5-5));
        for(int i=0;i<25;i++) {
            int index=sharedScroll*5+i;
            if(index>=shared.size()&&!unknown)break;
            var t=unknown?new DialogView.Tile("shared","정보 부족","0","map_detail/unknown","이 주의 공장에 대한 정보가 없습니다"):shared.get(index);
            cell(g,t,149+i%5*58,162+i/5*47,56,46,false);
        }
        var resources=tiles("resources");
        for(int i=0;i<resources.size();i++) {
            int step=resources.size()>6?24:31,cellHeight=step-2;
            var t=resources.get(i);int px=32+i%2*50,py=302+i/2*step;
            if(t.value().replaceAll("§.", "").replaceAll("[^0-9]", "").length()>3)px-=2;
            UiAssets.draw(g,t.icon(),px,py,27,cellHeight);
            int middle=step==31?27:cellHeight,amount=(int)Math.ceil(UiText.width(UiNativeFont.VCR02_14.font(),Tooltips.sentences(Component.literal(t.value())))/scale);
            label(g,UiNativeFont.VCR02_14,t.value(),px+Math.max(0,Math.min(Math.round(37-amount/2f),46-amount)),py,45,middle,false);
            hovers.add(new MapHover(t,px,py,46,cellHeight));
        }
        label(g,UiNativeFont.VCR02_14,"주 변동치",44,398,200,19,false);
        var features=tiles("features");
        for(int i=0;i<features.size()&&i<6;i++) {
            var t=features.get(i);int px=5+i*64;
            UiAssets.draw(g,t.icon(),px,419,64,64);
            hovers.add(new MapHover(t,px,419,64,65));
        }
        for(String section:List.of("energy","building_modifiers")) {
            var values=tiles(section);if(values.isEmpty())continue;
            var t=values.getFirst();int px=section.equals("energy")?432:421,py=section.equals("energy")?392:450;
            if(section.equals("energy"))UiAssets.draw(g,"map_detail/energy_bg",416,395,44,26);
            UiAssets.draw(g,t.icon(),px,py,section.equals("energy")?32:36,section.equals("energy")?32:36);
            if(section.equals("energy"))label(g,t.value(),417,395,24,25);
            hovers.add(new MapHover(t,section.equals("energy")?416:px,py,section.equals("energy")?48:36,36));
        }
        var terrain=tiles("terrain");label(g,UiNativeFont.VCR02_14,"지역: §e"+(terrain.isEmpty()?view().subtitle():terrain.getFirst().value()),26,487,300,25,false);
        UiAssets.draw(g,view().image(),26,510,413,70);
        int statusX=399;
        for(String section:List.of("province_status","province_weather","province_surface")) {
            var status=tiles(section);if(status.isEmpty())continue;
            UiAssets.draw(g,status.getFirst().icon(),statusX,532,37,47);
            hovers.add(new MapHover(status.getFirst(),statusX,532,37,47));
            statusX-=37;
        }
        if(!terrain.isEmpty())hovers.add(new MapHover(terrain.getFirst(),20,487,419,94));
        var province=tiles("province").stream().sorted(Comparator.comparingInt(t->List.of("construction/hub","construction/port","construction/fort","construction/coastal_fort").indexOf(t.icon().replace("map_detail/disabled/","construction/")))).toList();for(int i=0;i<province.size();i++)cell(g,province.get(i),17+i*61,588,62,84,true);
    }
    private void sea(GuiGraphicsExtractor g) {
        var weather=tiles("weather");
        UiAssets.draw(g,weather.isEmpty()||weather.getFirst().icon().isEmpty()?"map_detail/ocean":weather.getFirst().icon(),10,36,413,70);
        UiAssets.draw(g,"map_detail/sea_header",0,-2,435,62);
        label(g,UiNativeFont.HOI_24HEADER,view().title(),42,6,356,28,true);
        UiAssets.draw(g,"map_detail/sea_dominance_header_bg",10,106,414,37);
        UiAssets.draw(g,"map_detail/dominance",90,114,28,16);
        UiAssets.draw(g,"map_detail/progress_disabled",124,119,183,11);
        var supremacy=tiles("supremacy");
        var dominance=tiles("dominance");
        if(!dominance.isEmpty()&&dominance.getFirst().gauge()!=null) {
            var bar=dominance.getFirst();
            g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+bar.overlay()+".png"),124,119,307,130,0,1,0,1);
            g.enableScissor(124,119,124+(int)Math.round(183*bar.gauge().fraction()),130);
            g.blit(net.minecraft.resources.Identifier.parse("hoi:textures/gui/"+bar.icon()+".png"),124,119,307,130,0,1,0,1);g.disableScissor();
        }
        UiAssets.draw(g,"map_detail/progress_frame",120,115,191,20);
        UiAssets.draw(g,"map_detail/marker",236,118,16,12);
        var marker=tiles("marker");
        if(!marker.isEmpty())hovers.add(new MapHover(marker.getFirst(),236,118,16,12));
        if(!supremacy.isEmpty())hovers.add(new MapHover(supremacy.getFirst(),90,106,221,37));
        var dominant=tiles("dominant");
        if(!dominant.isEmpty()) {
            CountryFlags.draw(g,dominant.getFirst().icon(),"small",362,115,22,17);
            hovers.add(new MapHover(dominant.getFirst(),360,112,26,23));
        }
        var environmentIcons=new ArrayList<>(tiles("weather_icon"));
        environmentIcons.addAll(tiles("sea_condition"));
        for(int i=0;i<environmentIcons.size();i++) {
            var icon=environmentIcons.get(i);int left=384-i*37;
            UiAssets.draw(g,icon.icon(),left,62,37,47);
            hovers.add(new MapHover(icon,left,62,37,47));
        }
        var terrain=tiles("sea_terrain");
        if(!terrain.isEmpty())hovers.add(new MapHover(terrain.getFirst(),10,36,413,70));
        int[] px={16,128,218,307},tx={56,168,222,311},tw={65,42,42,65};
        String[][] icons={{"sea_convoys_icon","sea_mine_icon","sea_enemy_mine_icon","sea_enemy_convoys_icon"},{"sea_ship_icon","sea_plane_icon","sea_enemy_plane_icon","sea_enemy_ship_icon"}};
        for(int row=0;row<2;row++) {
            var items=tiles(row==0?"naval":"air");
            for(int i=0;i<4;i++) {
                int py=148+row*38;
                UiAssets.draw(g,"map_detail/"+icons[row][i],px[i],py,i==0||i==3?109:86,33);
                if(i>=items.size())continue;
                var t=items.get(i);
                String statistic=t.value().isBlank()||t.value().equals("—")?(i==1||i==2?"0%":"0"):t.value();
                label(g,statistic,tx[i],py,tw[i],33);
                hovers.add(new MapHover(t,px[i],py,i==0||i==3?109:88,33));
            }
        }
        var losses=tiles("losses");
        if(!losses.isEmpty())hovers.add(new MapHover(losses.getFirst(),378,245,37,36));
        label(g,UiNativeFont.VCR02_14,"접근",21,223,70,23,false);
        var access=tiles("access");
        for(int i=0;i<3;i++) {
            if(i<access.size())hovers.add(new MapHover(access.get(i),21+i*35,248,31,33));
        }
    }
    private java.util.stream.Stream<DialogView.Tile> hovered(double mx,double my) {
        double px=mx/scale,py=(my-bottom())/scale;
        return hovers.stream().filter(h->px>=h.x()&&px<h.x()+h.w()&&py>=h.y()&&py<h.y()+h.h()).map(MapHover::tile);
    }
    String flagAt(double mx,double my) {
        return hovered(mx,my).map(DialogView.Tile::icon).filter(icon->icon.matches("country/[a-z0-9]{3}/flag")).findFirst().map(icon->icon.substring(8,11).toUpperCase(Locale.ROOT)).orElse("");
    }
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean twice) {
        if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            String country=flagAt(event.x(),event.y());
            if(!country.isEmpty()){dev.hoi.client.HoiClient.openCountry(country);return true;}
        }
        if(event.y()<panelTop()||event.x()>=pane) {
            if(event.y()<HudMenuBar.height(width))return super.mouseClicked(event,twice);
            if(event.button()==com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT)return dev.hoi.client.input.InputMapInfo.clickAt(minecraft,event.x(),event.y(),width,height);
        }
        super.mouseClicked(event,twice);return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double h,double v) {
        if(hovered!=null&&!hovered.detail().isEmpty()){tooltipScroll-=(int)v;return true;}
        if(!sea()&&x>=x(150)&&x<pane&&y>=y(170)&&y<y(400)){sharedScroll-=(int)v;return true;}
        return false;
    }
    @Override public boolean allowsMovement(){return true;}
    @Override public int unitHudLeft(){return pane;}
    @Override public boolean keyPressed(KeyEvent e){return InputSidebarMovement.consumes(minecraft,e)||super.keyPressed(e);}
    @Override public boolean keyReleased(KeyEvent e){return InputSidebarMovement.consumes(minecraft,e)||super.keyReleased(e);}
    @Override public void removed(){InputSidebarMovement.release(minecraft);}
}
