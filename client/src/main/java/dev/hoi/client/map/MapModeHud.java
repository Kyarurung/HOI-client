package dev.hoi.client.map;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.audio.AudioUiSounds;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.map.agency.AgencyRaidHud;
import dev.hoi.client.screen.dialog.DialogStack;
import dev.hoi.client.screen.raid.RaidScreen;
import dev.hoi.client.ui.UiAssets;
import dev.hoi.client.ui.UiText;
import dev.hoi.client.ui.country.CountryDisplays;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.map.MapModePayloads;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

public final class MapModeHud {
    record Mode(String id,String name,String title,String description,String sound,int frame) {}
    record Slot(Mode mode,boolean big,int frame,int x,int y,int backX,int backY) {
        int width(){return big?31:20;}
        int height(){return big?31:18;}
    }
    record Area(float x,float y,float width,float height) {
        boolean contains(double mx,double my){return mx>=x&&mx<x+width&&my>=y&&my<y+height;}
    }
    private static final float LIST=.5f;
    static final int BOTTOM=242;
    private static final String CLICK="§G클릭§!하여 지도 모드 변경",ENTRY="§G클릭§!하여 선택합니다.\n§G우클릭§!하여 선택 후 닫습니다.",ALL="사용 가능한 모든 지도 모드를 표시하는 창을 엽니다.",EXPAND="§G클릭§!하여 습격 유형 표시",COLLAPSE="§G클릭§!하여 습격 유형 숨기기";
    static final List<Mode> MODES=List.of(
            new Mode("army","기본","§H기본§! 지도 모드","국가 및 육상전 현황을 볼 수 있습니다.\n지역의 색상은 현재 지배국에 따라 정해집니다.\n전쟁 계획 수립과 실행, 그리고 전투 진행 상황을 확인할 때 유용합니다.","ui.map.army",0),
            new Mode("air","전락 공군","§H전략 공군§! 지도 모드","전략 항공 구역과 아군 비행기가 수행하고 있는 공군 작전을 보여줍니다. \n§G초록색 지역§!은 아군이 공중 우세를 확보한 지역이며, §R빨간색 지역§!은 적군이 공중 우세를 확보한 지역입니다. \n아군 비행기가 주둔하고 있는 비행장은 강조되어 표시됩니다.","ui.map.air",0),
            new Mode("navy","전략 해군","§H전략 해군§! 지도 모드","전략 해역과 함대가 수행하고 있는 해군 작전을 보여줍니다. \n아군이 제해권을 장악하고 있는 지역은 §G초록색§! 윤곽선으로 표시됩니다. \n현재 선택된 함대의 작전 범위 밖에 있는 해역은 §R빨간색§! 빗금으로 표시됩니다.","ui.map.navy",2),
            new Mode("operatives","공작원","§H공작원§! 지도 모드","공작원과 그들의 임무, 수행 중인 작전 및 정보망 전개 현황을 보여줍니다.","ui.map.operatives",3),
            new Mode("supply","보급","§H보급§! 지도 모드","현재 보급 상황을 보여줍니다. 보급 상황은 연둣빛에 가까울수록 양호하며, 보라색일수록 좋지 않습니다. 현재 부대가 보급 문제를 겪고 있는 지역은 §Y노란색§!과 §R빨간색§! 사이의 색상으로 표시됩니다.","ui.map.supply",5),
            new Mode("resistance","저항도","§H저항도§! 지도 모드","점령지의 지역 저항도를 보여줍니다. 점령 정책 변경을 고려해야 할 문제의 지역들을 확인할 수 있습니다.","ui.map.resistance",6),
            new Mode("compliance","순응도","§H순응도§! 지도 모드","점령지의 순응도를 표시합니다.","ui.map.compliance",7),
            new Mode("resources","자원","§H자원§! 지도 모드","주별 자원 생산량을 보여줍니다.","ui.map.resources",8),
            new Mode("factions","세력","§Y세력§! 지도 모드","각 국가의 세력 가입 현황을 보여줍니다.","ui.map.factions",10),
            new Mode("construction","건설","§H건설§! 지도 모드","","ui.map.construction",12),
            new Mode("raids","군사 습격","§H군사 습격§! 지도 모드","계획되거나 진행 중인 습격을 모두 보여줍니다.","ui.click",16),
            new Mode("organizations","국제기구","국제기구","국제기구를 표시합니다.","ui.click",0));
    static final List<Slot> SLOTS=List.of(
            new Slot(find("army"),true,0,564,45,560,34),new Slot(find("navy"),true,2,564,80,560,70),new Slot(find("air"),true,1,564,117,560,107),new Slot(find("operatives"),true,3,564,153,559,143),
            new Slot(find("supply"),false,5,608,42,606,41),new Slot(find("resistance"),false,6,608,63,606,63),new Slot(find("compliance"),false,7,608,86,606,85),new Slot(find("resources"),false,8,608,107,606,107),
            new Slot(find("construction"),false,12,608,129,606,129),new Slot(find("organizations"),false,0,608,151,606,151),new Slot(find("factions"),false,10,608,173,606,173));
    static Consumer<String> transport=mode->{if(ClientPlayNetworking.canSend(MapModePayloads.Select.TYPE))ClientPlayNetworking.send(new MapModePayloads.Select(mode));};
    static Consumer<MapModePayloads.AlliedPlans> alliedTransport=shown->{if(ClientPlayNetworking.canSend(MapModePayloads.AlliedPlans.TYPE))ClientPlayNetworking.send(shown);};
    private static boolean strategic,listOpen,raidFolded,alliedSent;
    private static List<String> allies=List.of();
    private static List<Object> raidKey=List.of();
    private static final String LAYER="hoi:map_mode_bar";
    private static List<MapModeButton> raidButtons=List.of(),placed=List.of();
    private static int placedWidth,placedHeight;
    private static String down="",pendingMode="",pendingFrom="";
    private static long downUntil;
    private static Screen pendingScreen;
    private static BooleanSupplier pendingAfter;
    private static int pendingTicks;
    private static double pendingX,pendingY;
    private MapModeHud() {}
    private static Mode find(String id){return MODES.stream().filter(mode->mode.id().equals(id)).findFirst().orElseThrow();}
    private static String dimension(){var level=Minecraft.getInstance().level;return level==null?"":level.dimension().identifier().toString();}
    public static boolean atlas(){return dimension().startsWith("hoi:atlas_");}
    public static String mode(){String dimension=dimension();if(!dimension.startsWith("hoi:atlas_"))return "";int end=dimension.indexOf('_',10);return end<0?dimension.substring(10):dimension.substring(10,end);}
    static boolean available(){return strategic&&atlas()&&Minecraft.getInstance().player!=null;}
    static boolean shown(){return available()&&!Minecraft.getInstance().gui.hud.isHidden();}
    static boolean listOpen(){return listOpen;}
    static float unit(int width){return HudMenuBar.scale(width)/2;}
    static Area bar(int width,int height,double x,double y,double w,double h){float k=unit(width);return new Area(width+(float)(x-631)*k,height+(float)(y-BOTTOM)*k,(float)w*k,(float)h*k);}
    static Area list(int width,int height,double x,double y,double w,double h){float k=unit(width);return new Area(width-75*k-180*LIST+(float)x*LIST,height-26*k-296*LIST+(float)y*LIST,(float)w*LIST,(float)h*LIST);}
    static String tooltip(Mode mode,String action){return ProtocolTooltip.delayed(mode.title(),"\n\n",mode.description().isEmpty()?action:mode.description()+"\n\n"+action);}
    public static void accept(MapModePayloads.State state){strategic=state.strategic();if(!strategic)listOpen=false;}
    static void accept(MapModePayloads.Allies packet){allies=packet.countries();}
    public static void reset(){strategic=false;listOpen=false;raidFolded=false;alliedSent=false;allies=List.of();raidKey=List.of();raidButtons=List.of();placed=List.of();placedWidth=placedHeight=0;down="";clearPending();}
    private static void clearPending(){pendingMode="";pendingFrom="";pendingScreen=null;pendingAfter=null;pendingTicks=0;}
    public static void register(){
        MapModePayloads.registerPayloadTypes();
        MapModeToggle.load(FabricLoader.getInstance().getConfigDir().resolve("hoi-map.properties"));
        ClientPlayNetworking.registerGlobalReceiver(MapModePayloads.State.TYPE,(packet,context)->accept(packet));
        ClientPlayNetworking.registerGlobalReceiver(MapModePayloads.Allies.TYPE,(packet,context)->accept(packet));
        ClientTickEvents.END_CLIENT_TICK.register(MapModeHud::tick);
        HudVisibility.register(LAYER,true,MapModeHud::covers,(g,mx,my)->{
            boolean free=Minecraft.getInstance().gui.screen()==null;
            draw(g,free?-1:mx,free?-1:my);
            if(!free)extract(placed(g.guiWidth(),g.guiHeight()),g,mx,my,0);
        });
        ScreenEvents.AFTER_INIT.register((client,screen,width,height)->{
            if(HudVisibility.own(screen))ScreenMouseEvents.allowMouseClick(screen).register((current,event)->!HudVisibility.reaches(LAYER,event.x(),event.y())
                    ||!click(placed(current.width,current.height),event,current.width,current.height,switches(current)));
        });
    }
    private static List<MapModeButton> placed(int width,int height){
        if(placed.isEmpty()||placedWidth!=width||placedHeight!=height){placed=buttons(width,height);placedWidth=width;placedHeight=height;}
        return placed;
    }
    private static boolean switches(Screen screen){
        if(screen instanceof DialogStack stack)screen=stack.backdrop();
        return screen==null||screen instanceof InputSidebarMovement.InputMovementScreen sidebar&&sidebar.allowsMovement()&&sidebar.unitHudLeft()<screen.width;
    }
    public static boolean request(String mode,String sound,BooleanSupplier after){
        if(!available()||pendingMode.isEmpty()&&mode.equals(mode()))return false;
        if(pendingMode.isEmpty()){var screen=Minecraft.getInstance().gui.screen();if(screen instanceof DialogStack stack)screen=stack.backdrop();pendingScreen=screen instanceof InputSidebarMovement.InputMovementScreen?screen:null;}
        String previous=pendingMode;
        pendingMode=mode;pendingFrom=dimension();pendingAfter=after;pendingTicks=200;
        if(!mode.equals(previous))AudioUiSounds.mapMode(sound);
        if(!mode.equals(mode())&&!mode.equals(previous))transport.accept(mode);
        return true;
    }
    static void select(Mode mode,String sound){request(mode.id(),sound,null);}
    static String pending(){return pendingMode;}
    public static Screen returning(){return pendingScreen;}
    private static void tick(Minecraft client){
        if(available()&&alliedSent!=MapModeToggle.ALLIED_PLANS.on()){alliedSent=!alliedSent;alliedTransport.accept(new MapModePayloads.AlliedPlans(alliedSent));}
        if(pendingMode.isEmpty())return;
        if(!available()){clearPending();return;}
        var screen=client.gui.screen();String dimension=dimension();var mouse=client.mouseHandler;
        if(!mouse.isMouseGrabbed()){pendingX=mouse.xpos();pendingY=mouse.ypos();}
        if(!dimension.equals(pendingFrom)){
            if(!pendingMode.equals(mode())){pendingFrom=dimension;transport.accept(pendingMode);return;}
            pendingFrom="";
        }
        if(screen instanceof LevelLoadingScreen)return;
        if(--pendingTicks<0){clearPending();return;}
        if(!pendingFrom.isEmpty())return;
        if(screen==null&&pendingScreen!=null){
            boolean grabbed=mouse.isMouseGrabbed();client.gui.setScreen(pendingScreen);pendingScreen=null;
            if(grabbed){InputConstants.releaseMouse(client.getWindow(),pendingX,pendingY);mouse.onMove(client.getWindow().handle(),pendingX,pendingY,0,0);}
            return;
        }
        pendingScreen=null;
        if(pendingAfter==null||pendingAfter.getAsBoolean())clearPending();
    }
    private static void press(String key){down=key;downUntil=Util.getMillis()+150;}
    private static String state(String key,boolean hovered){
        var mouse=Minecraft.getInstance().mouseHandler;
        if(key.equals(down)){if(Util.getMillis()<downUntil||hovered&&(mouse.isLeftPressed()||mouse.isRightPressed()))return "_down";down="";}
        return hovered?"_over":"";
    }
    static List<MapModeButton> buttons(int width,int height){
        var result=new ArrayList<MapModeButton>();
        result.add(new MapModeButton(bar(width,height,564,13,22,21),"모든 지도 모드",ALL,false,()->{press("all");listOpen=!listOpen;},null));
        for(var slot:SLOTS)result.add(new MapModeButton(bar(width,height,slot.x(),slot.y(),slot.width(),slot.height()),slot.mode().name(),tooltip(slot.mode(),CLICK),false,()->{press(slot.mode().id());select(slot.mode(),slot.mode().sound());},null));
        for(var toggle:MapModeToggle.values()){var button=new MapModeButton(bar(width,height,toggle.x,toggle.y,22,22),toggle.label,toggle.tooltip,false,()->{press(toggle.asset);AudioUiSounds.play("ui.click");toggle.flip();},null);button.toggle=toggle;result.add(button);}
        for(int i=0;i<MODES.size();i++){
            var mode=MODES.get(i);String key="entry/"+mode.id();
            result.add(new MapModeButton(list(width,height,2,5+22*i,173,22),mode.name(),tooltip(mode,ENTRY),true,()->{press(key);select(mode,"ui.click");},()->{press(key);select(mode,"ui.click");listOpen=false;}));
        }
        return result;
    }
    static int raidTop(int count){return 9-(raidFolded?0:20+36*((count+1)/2));}
    static List<MapModeButton> raid(int width,int height){
        var categories=AgencyRaidHud.categories();
        var key=List.<Object>of(width,height,raidFolded,categories.stream().map(category->category.id()).toList());
        if(!key.equals(raidKey)){
            raidKey=key;var result=new ArrayList<MapModeButton>();
            if(!categories.isEmpty()){
                int top=raidTop(categories.size());
                result.add(new MapModeButton(bar(width,height,578,top-34,32,32),"습격","",false,()->raidFolded=!raidFolded,null));
                for(int i=0;!raidFolded&&i<categories.size();i++){String id=categories.get(i).id();result.add(new MapModeButton(bar(width,height,560+34*(i%2),top+10+36*(i/2),32,32),categories.get(i).name(),"",false,()->{AudioUiSounds.play("ui.click");AgencyRaidHud.toggle(id);},null));}
                result.forEach(button->button.over="");
            }
            raidButtons=result;
        }
        for(int i=0;i<raidButtons.size();i++){
            if(i==0){raidButtons.getFirst().tip(ProtocolTooltip.delayed(AgencyRaidHud.filterTooltip(),"\n\n",raidFolded?EXPAND:COLLAPSE));continue;}
            var category=categories.get(i-1);
            raidButtons.get(i).tip(ProtocolTooltip.delayed(category.tooltip(),"\n\n",AgencyRaidHud.hidden(category.id())?category.showTooltip():category.hideTooltip()));
        }
        return raidButtons;
    }
    public static boolean covers(double x,double y){var window=Minecraft.getInstance().getWindow();return covers(window.getGuiScaledWidth(),window.getGuiScaledHeight(),x,y);}
    private static boolean covers(int width,int height,double x,double y){
        if(!shown())return false;
        if(bar(width,height,549,0,87,249).contains(x,y)||listOpen&&list(width,height,0,0,180,296).contains(x,y))return true;
        int count=AgencyRaidHud.categories().size(),top=raidTop(count);
        return count>0&&(bar(width,height,553,top-38,82,39).contains(x,y)||bar(width,height,555,top,79,9-top).contains(x,y));
    }
    private static void extract(List<MapModeButton> buttons,GuiGraphicsExtractor g,int mx,int my,float delta){
        boolean shown=shown();
        for(var button:raid(g.guiWidth(),g.guiHeight())){button.visible=shown;button.extractRenderState(g,mx,my,delta);}
        for(var button:buttons){
            button.visible=shown&&(listOpen||!button.entry);if(button.toggle==MapModeToggle.ALLIED_PLANS)button.tip(alliedTooltip());
            button.extractRenderState(g,mx,my,delta);
        }
    }
    static String alliedTooltip(){
        return ProtocolTooltip.delayed(MapModeToggle.ALLIED_PLANS.tooltip,"\n\n",allies.isEmpty()?"§R우리는 현재 동맹국이 없습니다.§!"
                :allies.stream().map(tag->"\n - ["+tag+".GetFlag] §Y"+CountryDisplays.name(tag,tag)+"§!").collect(Collectors.joining("","우리의 동맹국:","")));
    }
    static boolean click(List<MapModeButton> buttons,MouseButtonEvent event,int width,int height,boolean modes){
        if(!shown())return false;
        for(var button:raid(width,height)){button.visible=true;if(button.mouseClicked(event,false))return true;}
        for(var button:buttons){button.visible=listOpen||!button.entry;if((modes||button.toggle!=null||button==buttons.getFirst())&&button.mouseClicked(event,false))return true;}
        return modes&&covers(width,height,event.x(),event.y());
    }
    static void draw(GuiGraphicsExtractor g,int mx,int my){
        if(!shown())return;
        int width=g.guiWidth(),height=g.guiHeight();float k=unit(width);String current=mode();
        g.pose().pushMatrix();g.pose().translate(width-631*k,height-BOTTOM*k);g.pose().scale(k,k);
        var categories=AgencyRaidHud.categories();
        if(!categories.isEmpty()){
            int top=raidTop(categories.size());
            if(!raidFolded)UiAssets.tiledNineSlice(g,"raids/gfx_raids_filter_tiled_bg/frame_0",555,top,79,10-top,32,1);
            for(int i=0;!raidFolded&&i<categories.size();i++){
                var category=categories.get(i);int x=560+34*(i%2),y=top+10+36*(i/2);
                UiAssets.draw(g,"raids/gfx_raid_type_background_round/frame_0",x,y,32,32);
                if(!UiAssets.draw(g,RaidScreen.asset(category.icon().isEmpty()?"GFX_raid_category_small_"+category.id():category.icon(),0),x,y,32,32))UiAssets.draw(g,"raids/gfx_raid_category_small_unknown/frame_0",x,y,32,32);
                g.pose().pushMatrix();g.pose().translate(x+16,y+24);g.pose().scale(.65f,.65f);
                UiAssets.draw(g,"raids/gfx_deploy_priority/frame_"+(AgencyRaidHud.hidden(category.id())?0:3),0,0,20,21);
                g.pose().popMatrix();
            }
            UiAssets.draw(g,"raids/gfx_raids_filter_header_button/frame_0",553,top-38,82,39);
            UiAssets.draw(g,"raids/gfx_raid_target_icon_generic/frame_0",578,top-34,32,32);
        }
        UiAssets.draw(g,"map_modes/main_bg",549,0,87,206);
        UiAssets.nineSlice(g,"map_modes/bottom_bg",549,190,89,59,16,1);
        UiAssets.draw(g,"map_modes/all/frame_"+(listOpen?1:0)+state("all",bar(width,height,564,13,22,21).contains(mx,my)),564,13,22,21);
        for(var slot:SLOTS){
            boolean selected=slot.mode().id().equals(current);
            if(slot.big())UiAssets.draw(g,"map_modes/button_bg",slot.backX(),slot.backY(),42,51);
            else UiAssets.draw(g,"map_modes/button_depressed",slot.backX(),slot.backY(),23,20);
            UiAssets.draw(g,"map_modes/"+(slot.big()?"big_":"small_")+(selected?"selected":"deselected")+"/frame_"+slot.frame()+state(slot.mode().id(),bar(width,height,slot.x(),slot.y(),slot.width(),slot.height()).contains(mx,my)),slot.x(),slot.y(),slot.width(),slot.height());
        }
        for(var toggle:MapModeToggle.values()){
            String art="map_modes/"+toggle.asset+"/frame_"+(toggle.on()?0:1);
            UiAssets.draw(g,"map_modes/button_depressed",toggle.x,Math.max(198,toggle.y),23,20);
            if(ClientCampaignHud.visible()||!UiAssets.draw(g,art+"_disabled",toggle.x,toggle.y,22,22))UiAssets.draw(g,art+state(toggle.asset,bar(width,height,toggle.x,toggle.y,22,22).contains(mx,my)),toggle.x,toggle.y,22,22);
        }
        g.pose().popMatrix();
        if(!listOpen)return;
        var origin=list(width,height,0,0,180,296);
        g.pose().pushMatrix();g.pose().translate(origin.x(),origin.y());g.pose().scale(LIST,LIST);
        UiAssets.tiledNineSlice(g,"map_modes/window",0,0,180,296,32,1,96);
        for(int i=0;i<MODES.size();i++){
            var mode=MODES.get(i);boolean selected=mode.id().equals(current);int y=5+22*i;
            UiAssets.draw(g,"map_modes/entry/frame_"+(selected?2:0)+state("entry/"+mode.id(),list(width,height,2,y,173,22).contains(mx,my)),2,y,173,23);
            UiAssets.draw(g,"map_modes/small_"+(selected?"selected":"deselected")+"/frame_"+mode.frame(),142,y+2,20,18);
        }
        g.pose().popMatrix();
        var font=dev.hoi.client.ui.UiNativeFont.HOI_16MBS.font();float scale=UiText.scale(font);
        for(int i=0;i<MODES.size();i++){
            var box=list(width,height,-4,5+22*i,140,19);String name=MODES.get(i).name();
            UiText.marquee(g,font,name,box.x(),UiText.centeredY(font,name,box.y(),box.height(),scale),box.width(),scale,0xFFFFFFFF,true,1);
        }
    }
    static final class MapModeButton extends Button {
        private final boolean entry;
        private final Runnable left,right;
        private boolean hovering;
        MapModeToggle toggle;
        private String over="ui.menu_over",tip="";
        MapModeButton(Area area,String label,String tooltip,boolean entry,Runnable left,Runnable right){
            super(Math.round(area.x()),Math.round(area.y()),Math.max(1,Math.round(area.x()+area.width())-Math.round(area.x())),Math.max(1,Math.round(area.y()+area.height())-Math.round(area.y())),Component.literal(label),button->left.run(),DEFAULT_NARRATION);
            this.entry=entry;this.left=left;this.right=right;tip(tooltip);
        }
        void tip(String text){if(!text.equals(tip)){tip=text;setTooltip(Tooltips.createOfficer(text));}}
        @Override public boolean isActive(){return super.isActive()&&(toggle==null||ClientCampaignHud.visible());}
        @Override protected boolean isValidClickButton(MouseButtonInfo info){return info.button()==InputConstants.MOUSE_BUTTON_LEFT||right!=null&&info.button()==InputConstants.MOUSE_BUTTON_RIGHT;}
        @Override public void onClick(MouseButtonEvent event,boolean twice){if(event.button()==InputConstants.MOUSE_BUTTON_RIGHT)right.run();else left.run();}
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager manager){}
        @Override protected void extractContents(GuiGraphicsExtractor g,int mx,int my,float delta){boolean now=isHovered()&&isActive();if(now&&!hovering)AudioUiSounds.play(over);hovering=now;}
    }
}
