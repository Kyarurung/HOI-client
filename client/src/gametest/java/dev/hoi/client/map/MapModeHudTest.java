package dev.hoi.client.map;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.agency.AgencyRaidHud;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.screen.commander.CommanderOverview;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.country.CountryDisplays;
import dev.hoi.client.ui.hud.HudTimeControls;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import dev.hoi.protocol.ProtocolTooltip;
import dev.hoi.protocol.commander.CommanderOverviewPayloads;
import dev.hoi.protocol.country.CountryDisplay;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.map.MapModePayloads;
import dev.hoi.protocol.menu.MenuView;
import dev.hoi.protocol.raid.RaidPayloads;
import dev.hoi.protocol.raid.RaidView;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetTooltipHolder;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.BrandPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;

public final class MapModeHudTest {
    private static final int[] BRANCH_X={124,173,219};
    private static final CommanderOverviewPayloads.Tab[] BRANCH_TABS={CommanderOverviewPayloads.Tab.ARMY,CommanderOverviewPayloads.Tab.NAVY,CommanderOverviewPayloads.Tab.AIR};
    private MapModeHudTest() {}
    private static void check(boolean condition,String message){if(!condition)throw new AssertionError(message);}
    private static <T> T onServer(ClientGameTestContext game,MinecraftServer server,Supplier<T> action){var pending=server.submit(action);game.waitFor(client->pending.isDone());return pending.join();}
    private static ResourceKey<Level> key(String mode){return ResourceKey.create(Registries.DIMENSION,Identifier.parse("hoi:atlas_"+mode+"_test"));}
    private static final String EXPLANATION="§H습격§!으로 주요 목표에 정밀 타격을 가해 전략적 우위를 확보할 수 있습니다.",EXTRA="§H습격 목표§!는 지도에 표시됩니다. 아래의 필터 버튼을 사용하여 표시되는 목표를 설정할 수 있습니다.";
    public static float[] bounds(int width,int height){var area=MapModeHud.bar(width,height,557,7,74,235);return new float[]{area.x(),area.y(),area.width(),area.height()};}
    public static void press(ClientGameTestContext game,String mode){
        var slot=MapModeHud.SLOTS.stream().filter(entry->entry.mode().id().equals(mode)).findFirst().orElseThrow();
        cursor(game,game.computeOnClient(client->MapModeHud.bar(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight(),slot.x(),slot.y(),slot.width(),slot.height())),2);
        game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }
    private static RaidView raidView(String session,long revision,boolean creating){
        var categories=new ArrayList<RaidView.Category>();
        String[][] rows={{"air_raids","공습","§H공습 폭격§!\n특정 목표를 대상으로 비행단 하나가 공습을 수행합니다."},{"paratrooper_raids","공수부대 습격","§H공수부대 습격§!\n특수부대를 적군 후방에 강하시켜 위험도가 높은 사보타주 임무 등 소규모 습격을 수행합니다."},{"land_infiltration_raids","지상 습격","§H육지 습격§! \n적진 내에서 육상 부대가 수행하는 소규모 공격으로, 은밀 행동과 기만책을 이용해 빠르게 공격하고 도망치는 전술을 구사합니다."}};
        for(var row:rows)categories.add(new RaidView.Category(row[0],row[1],"",row[2],"§G클릭§!하여 현재 지도 모드에서 §H"+row[1]+"§! 표시","§G클릭§!하여 현재 지도 모드에서 §H"+row[1]+"§! 숨기기",RaidView.Action.NONE));
        var targets=List.of(new RaidView.Target("air-target","air_raid","air_raids","GFX_raid_target_icon_generic","KOR",1,.5,56,"£resources_strip|1  §H방콕§! §H유전§!","KOR",true,"§G클릭§!하여 [SIA.GetFlag] £resources_strip|1  §H방콕§! §H유전§! 습격\n\n£trigger_yes£ §H유전 폭격§!\n주요 유전과 인근 정유소를 무력화하기 위한 공습으로, 적군의 연료 생산에 장기간 걸쳐 심각한 지장을 주는 것을 목표로 합니다.\n\n§GShift+클릭§!하여 즉시 습격을 준비합니다","select:air","quick:air"),
                new RaidView.Target("para-target","paratrooper_raid","paratrooper_raids","GFX_raid_target_icon_generic","KOR",2,8.5,56,"£resources_strip|5  §H규슈§! §H광산§!","KOR",true,"§G클릭§!하여 [JAP.GetFlag] £resources_strip|5  §H규슈§! §H광산§! 습격\n\n£trigger_yes£ §H광산 사보타주 습격§!\n공수부대를 적의 주요 광산 단지에 투입합니다. 이들은 폭발물을 통해 생산을 장기간 방해하려 시도할 것입니다.\n\n§GShift+클릭§!하여 즉시 습격을 준비합니다","select:para","quick:para"));
        var setup=creating?new RaidView.Setup("air-target","air_raid","유전 폭격","부대","출발지","","",List.of(),List.of(),"","",new RaidView.Action("setup_close","","",true)):null;
        return new RaidView(session,revision,"KOR","","군사 습격",EXPLANATION+"\n\n"+EXTRA,"","","",categories,targets,setup,null,"",List.of(),List.of(),"",List.of(),List.of());
    }
    private static Object raidScreen(){
        try{var field=AgencyRaidHud.class.getDeclaredField("screen");field.setAccessible(true);return field.get(null);}
        catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
    }
    private static List<?> raidTargets(){
        try{var screen=raidScreen();var method=screen.getClass().getDeclaredMethod("mapHits");method.setAccessible(true);return (List<?>)method.invoke(screen);}
        catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
    }
    private static int raidHits(){return raidTargets().size();}
    private static int listHits(){
        try{var screen=raidScreen();var field=screen.getClass().getDeclaredField("hits");field.setAccessible(true);return ((List<?>)field.get(screen)).size();}
        catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
    }
    private static void answer(ClientGameTestContext game,List<RaidPayloads.Request> raids,String session,long revision){
        long sent=count(raids,RaidPayloads.Kind.REFRESH);
        game.waitFor(client->count(raids,RaidPayloads.Kind.REFRESH)>sent);
        game.runOnClient(client->AgencyRaidHud.accept(raidView(session,revision,false)));game.waitTicks(3);
    }
    private static void clickTarget(ClientGameTestContext game){
        var hit=game.computeOnClient(client->raidTargets().getFirst());
        try{var x=hit.getClass().getDeclaredMethod("x");var y=hit.getClass().getDeclaredMethod("y");x.setAccessible(true);y.setAccessible(true);game.getInput().setCursorPos((int)x.invoke(hit)*2,(int)y.invoke(hit)*2);}
        catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
        game.waitTicks(2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    }
    private static String plain(List<String> lines){return String.join("",lines).replace(" ","");}
    private static void prompt(List<String> lines,String summary,String action){check(lines.size()>2&&lines.getLast().equals(action)&&lines.get(lines.size()-2).isEmpty()&&plain(lines).equals((summary+action).replaceAll("§[0-9A-Za-z!]","").replace("\n","").replace(" ","")),"Raid filter tooltip keeps the original text, blank line and click prompt: "+lines);}
    private static BufferedImage shot(ClientGameTestContext game,String name){try{return ImageIO.read(game.takeScreenshot(name).toFile());}catch(IOException failure){throw new UncheckedIOException(failure);}}
    private static double changed(BufferedImage a,BufferedImage b,MapModeHud.Area area,int scale){
        int x0=Math.max(0,(int)Math.floor(area.x()*scale)),y0=Math.max(0,(int)Math.floor(area.y()*scale)),x1=Math.min(Math.min(a.getWidth(),b.getWidth()),(int)Math.ceil((area.x()+area.width())*scale)),y1=Math.min(Math.min(a.getHeight(),b.getHeight()),(int)Math.ceil((area.y()+area.height())*scale)),count=0;
        for(int y=y0;y<y1;y++)for(int x=x0;x<x1;x++){int p=a.getRGB(x,y),q=b.getRGB(x,y);if(Math.abs((p>>16&255)-(q>>16&255))+Math.abs((p>>8&255)-(q>>8&255))+Math.abs((p&255)-(q&255))>24)count++;}
        return count/(double)Math.max(1,(x1-x0)*(y1-y0));
    }
    private static void cursor(ClientGameTestContext game,MapModeHud.Area area,int scale){game.getInput().setCursorPos((area.x()+area.width()/2)*scale,(area.y()+area.height()/2)*scale);}
    private static List<String> lines(AbstractWidget widget,boolean full){
        try{
            var field=AbstractWidget.class.getDeclaredField("tooltip");field.setAccessible(true);
            Tooltip tooltip=((WidgetTooltipHolder)field.get(widget)).get();if(full&&TooltipDelay.full(tooltip)!=null)tooltip=TooltipDelay.full(tooltip);
            var result=new ArrayList<String>();
            for(var line:tooltip.toCharSequence(Minecraft.getInstance())){var text=new StringBuilder();line.accept((index,style,point)->{text.appendCodePoint(point);return true;});result.add(text.toString());}
            return result;
        }catch(ReflectiveOperationException failure){throw new AssertionError(failure);}
    }
    private static MapModeHud.MapModeButton button(int width,int height,String label){return MapModeHud.buttons(width,height).stream().filter(button->button.getMessage().getString().equals(label)).findFirst().orElseThrow();}
    private static void arrive(ClientGameTestContext game,String mode){
        try{game.waitFor(client->mode.equals(MapModeHud.mode())&&MapModeHud.pending().isEmpty()&&!dev.hoi.client.ui.hud.HudFrameChecks.loading(client)&&client.gui.screen() instanceof MapCursor);}
        catch(AssertionError error){throw new AssertionError("Map "+mode+" never arrived: "+game.computeOnClient(client->"mode="+MapModeHud.mode()+" pending="+MapModeHud.pending()+" screen="+client.gui.screen()),error);}
        game.waitTicks(2);
    }
    private static Object raidTransport(Object value){try{var field=AgencyRaidHud.class.getDeclaredField("transport");field.setAccessible(true);var old=field.get(null);if(value!=null)field.set(null,value);return old;}catch(ReflectiveOperationException failure){throw new AssertionError(failure);}}
    private static long count(List<RaidPayloads.Request> requests,RaidPayloads.Kind kind){return requests.stream().filter(request->request.kind()==kind).count();}
    private static void tooltip(List<String> lines,String title,String description,List<String> action){
        int end=lines.size()-action.size();
        check(lines.getFirst().equals(title)&&lines.get(1).isEmpty()&&lines.subList(end,lines.size()).equals(action)&&lines.get(end-1).isEmpty()&&String.join("",lines.subList(2,end-1)).replace(" ","").equals(description.replace(" ","").replace("\n","")),"Map mode tooltip keeps the original title, blank lines, description and click line: "+lines);
    }
    private static boolean drawnWithoutCountry(MapModeToggle toggle){return toggle!=MapModeToggle.RADAR_RANGES&&toggle!=MapModeToggle.NO_FOG;}
    private static MapModeHud.Area area(MapModeToggle toggle){return MapModeHud.bar(1280,720,toggle.x,toggle.y,22,22);}
    private static void only(List<MapModeToggle> wanted){for(var toggle:MapModeToggle.values())if(toggle.on()!=wanted.contains(toggle))toggle.flip();}
    private static void toggles(ClientGameTestContext game,MenuView menu,List<String> clicks,List<Boolean> shared){
        var toggles=List.of(MapModeToggle.values());
        game.getInput().setCursorPos(1280,700);game.runOnClient(client->only(List.of()));game.waitTicks(3);shared.clear();
        var off=shot(game,"hoi-map-modes-toggles-off-2560x1440-gui2");
        for(var toggle:toggles){
            int before=clicks.size();cursor(game,area(toggle),2);game.waitTicks(3);
            check(changed(off,shot(game,"hoi-map-modes-toggle-over-2560x1440-gui2"),area(toggle),2)>.1,"Hovering a toggle draws its original over frame: "+toggle);
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);game.waitTicks(2);
            check(!toggle.on()&&clicks.size()==before,"Right-clicking a toggle does nothing: "+toggle);
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(4);
            check(toggle.on()&&clicks.size()==before+1,"One click switches a toggle on with one click sound: "+toggle+" "+clicks);
        }
        check(shared.equals(List.of(true)),"Only the allied plan toggle tells the server, once: "+shared);night(game);
        game.waitTicks(25);game.takeScreenshot("hoi-map-modes-toggle-tooltip-2560x1440-gui2");
        game.getInput().setCursorPos(1280,700);game.waitTicks(3);var on=shot(game,"hoi-map-modes-toggles-on-2560x1440-gui2");
        for(var toggle:toggles)check(changed(off,on,area(toggle),2)>.1,"A switched toggle draws its other original frame: "+toggle);
        game.runOnClient(client->{
            var saved=new java.util.Properties();try(var reader=Files.newBufferedReader(FabricLoader.getInstance().getConfigDir().resolve("hoi-map.properties"))){saved.load(reader);}catch(IOException failure){throw new UncheckedIOException(failure);}
            check("true".equals(saved.getProperty("counter_colors")),"The choice is kept in the settings folder: "+saved);
            for(var text:Map.of("부대 수치",List.of("부대 수치 표시 전환:","모두 또는 플레이어"),"부대 색상",List.of("부대 색상 전환:","국가 또는 충성"),"레이더",List.of("레이더 범위 안내 전환"),"낮/밤",List.of("낮/밤의 변화 전환"),"전장의 안개",List.of("전장의 안개 전환")).entrySet())check(lines(button(1280,720,text.getKey()),true).equals(text.getValue()),"A toggle keeps its original tooltip: "+lines(button(1280,720,text.getKey()),true));
            CountryDisplays.accept(new CountryDisplay.Table(List.of(new CountryDisplay.Entry("JAP","일본국","JAP",0xffc98d))));MapModeHud.accept(new MapModePayloads.Allies(List.of()));
            check(MapModeHud.alliedTooltip().equals(ProtocolTooltip.delayed("§Y동맹국§!의 §Y전투 계획§! 표시를 전환","\n\n","§R우리는 현재 동맹국이 없습니다.§!")),"Without allies the tooltip says so: "+MapModeHud.alliedTooltip());
            MapModeHud.accept(new MapModePayloads.Allies(List.of("JAP","USA")));
            check(MapModeHud.alliedTooltip().equals(ProtocolTooltip.delayed("§Y동맹국§!의 §Y전투 계획§! 표시를 전환","\n\n","우리의 동맹국:\n - [JAP.GetFlag] §Y일본국§!\n - [USA.GetFlag] §YUSA§!")),"The allies are listed with their flags: "+MapModeHud.alliedTooltip());
        });
        cursor(game,area(MapModeToggle.ALLIED_PLANS),2);game.waitTicks(30);game.takeScreenshot("hoi-map-modes-allies-tooltip-2560x1440-gui2");
        game.runOnClient(client->ClientCampaignHud.accept(HudPayloads.State.HIDDEN));game.getInput().setCursorPos(1280,700);game.waitTicks(3);
        var idle=shot(game,"hoi-map-modes-toggles-without-country-2560x1440-gui2");int before=clicks.size();
        for(var toggle:toggles){
            check(changed(on,idle,area(toggle),2)>.1==drawnWithoutCountry(toggle),"Without a country the original disabled frame is drawn where one exists: "+toggle);
            game.runOnClient(client->{var spot=area(toggle);check(MapModeHud.click(MapModeHud.buttons(1280,720),new MouseButtonEvent(spot.x()+spot.width()/2,spot.y()+spot.height()/2,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0)),1280,720,true)&&toggle.on()&&clicks.size()==before,"Without a country a toggle does nothing: "+toggle);});
        }
        game.runOnClient(client->ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud())));game.setScreen(MapCursor::new);
        cursor(game,area(MapModeToggle.ALLIED_PLANS),2);game.waitTicks(3);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(4);check(shared.equals(List.of(true,false)),"Switching the allied plans off tells the server: "+shared);
        game.runOnClient(client->{only(List.of());CountryDisplays.clear();MapModeHud.accept(new MapModePayloads.Allies(List.of()));});game.getInput().setCursorPos(1280,700);game.waitTicks(3);
    }
    private static void night(ClientGameTestContext game){
        var server=game.computeOnClient(client->client.getSingleplayerServer());var sent=java.util.Collections.synchronizedList(new ArrayList<String>());
        var channel=game.computeOnClient(client->{try{var field=Connection.class.getDeclaredField("channel");field.setAccessible(true);return (Channel)field.get(client.getConnection().getConnection());}catch(ReflectiveOperationException failure){throw new IllegalStateException(failure);}});
        Supplier<long[]> clock=()->new long[]{server.overworld().getOverworldClockTime(),server.overworld().getGameTime()};
        channel.pipeline().addLast("hoi_sent",new ChannelOutboundHandlerAdapter(){@Override public void write(ChannelHandlerContext context,Object message,ChannelPromise promise) throws Exception {if(message instanceof ServerboundCustomPayloadPacket packet)sent.add(packet.payload().type().id().toString());super.write(context,message,promise);}});
        try{
            var before=onServer(game,server,clock);cursor(game,area(MapModeToggle.NIGHT),2);game.waitTicks(3);
            for(boolean on:new boolean[]{false,true}){game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(4);check(MapModeToggle.NIGHT.on()==on,"One click turns the night "+(on?"on":"off"));game.waitFor(client->MapNight.amount()==(on?1:0),100);}
            var after=onServer(game,server,clock);long moved=after[0]-before[0];
            check(sent.isEmpty(),"The night button tells the server nothing: "+sent);check(moved==0||moved==after[1]-before[1],"The night button leaves the time of the server's world alone: "+moved+" "+(after[1]-before[1]));
            game.runOnClient(client->client.getConnection().send(new ServerboundCustomPayloadPacket(new BrandPayload("hoi-test"))));game.waitTicks(3);check(sent.equals(List.of("minecraft:brand")),"The recorder sees what the client sends: "+sent);
        }finally{channel.pipeline().remove("hoi_sent");}
    }
    private static void edges(ClientGameTestContext game){
        int[] fill={0};
        game.runOnClient(client->HudElementRegistry.attachElementBefore(Identifier.parse("hoi:supply_hub"),Identifier.parse("hoi:test_map_backdrop"),(g,delta)->{if(fill[0]!=0)g.fill(0,0,g.guiWidth(),g.guiHeight(),fill[0]);}));
        for(int[] size:new int[][]{{2560,1440},{2560,1369},{1920,1080},{1280,720}}){
            String name=size[0]+"x"+size[1]+"-gui2";fill[0]=0;
            game.getInput().resizeWindow(size[0],size[1]);game.setScreen(MapCursor::new);game.getInput().setCursorPos(size[0]/2.,size[1]/2.);
            fill[0]=0xFFFFFFFF;game.waitTicks(3);var light=shot(game,"hoi-map-modes-edges-light-"+name);
            fill[0]=0xFF000000;game.waitTicks(3);var dark=shot(game,"hoi-map-modes-edges-dark-"+name);
            check(light.getWidth()==size[0]&&light.getHeight()==size[1]&&light.getRGB(size[0]/4,size[1]/2)!=dark.getRGB(size[0]/4,size[1]/2)&&game.computeOnClient(client->MapModeHud.raid(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight()).size())==4,"The backdrop changes behind the map bar and the raid filter at "+name);
            for(int[] part:new int[][]{{604,MapModeHud.raidTop(3)+21,27,250},{557,7,74,250},{555,196,76,250}}){
                var area=game.computeOnClient(client->MapModeHud.bar(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight(),part[0],part[1],part[2],part[3]));
                for(int y=(int)Math.ceil(area.y()*2);y<size[1];y++)for(int x=(int)Math.ceil(area.x()*2);x<size[0];x++)check(light.getRGB(x,y)==dark.getRGB(x,y),"The map shows through the map bar at "+x+","+y+" of "+name);
            }
        }
        fill[0]=0;game.getInput().resizeWindow(2560,1440);game.setScreen(MapCursor::new);game.getInput().setCursorPos(1280,700);game.waitTicks(3);
    }
    public static void run(ClientGameTestContext game,MenuView menu){
        var server=game.computeOnClient(client->client.getSingleplayerServer());
        var player=onServer(game,server,()->server.getPlayerList().getPlayers().getFirst());
        var home=onServer(game,server,()->player.level().dimension());
        var position=onServer(game,server,player::position);
        var gameMode=onServer(game,server,()->player.gameMode.getGameModeForPlayer());
        var previousHud=game.computeOnClient(client->ClientCampaignHud.visible()?HudPayloads.State.of(ClientCampaignHud.country(),ClientCampaignHud.hud()):HudPayloads.State.HIDDEN);
        var previousTransport=MapModeHud.transport;var previousAllied=MapModeHud.alliedTransport;
        var previousToggles=Arrays.stream(MapModeToggle.values()).filter(MapModeToggle::on).toList();var clicks=new ArrayList<String>();var shared=new ArrayList<Boolean>();
        var requests=new ArrayList<String>();var overviews=new ArrayList<CommanderOverviewPayloads.Request>();var raids=new ArrayList<RaidPayloads.Request>();var deferred=new ArrayList<Runnable>();var heard=new ArrayList<String>();boolean[] hold={false};
        SoundEventListener listener=(sound,event,range)->{String path=sound.getIdentifier().getPath();if(path.startsWith("ui.map."))heard.add(path+"@"+MapModeHud.mode());if(path.equals("ui.click"))clicks.add(path);};
        var previousRaids=game.computeOnClient(client->raidTransport((Consumer<RaidPayloads.Request>)raids::add));
        try{
            game.getInput().resizeWindow(2560,1440);
            game.runOnClient(client->{
                client.options.guiScale().set(2);MapModeHud.reset();
                ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));
                CommanderOverview.requestObserver=overviews::add;client.getSoundManager().addListener(listener);
                only(List.of());MapModeHud.alliedTransport=packet->shared.add(packet.shown());
                MapModeHud.transport=mode->{requests.add(mode);Runnable move=()->{var level=server.getLevel(key(mode));if(level!=null)player.teleportTo(level,.5,90,.5,Set.of(),0,70,false);};if(hold[0])deferred.add(move);else server.execute(move);};
            });
            onServer(game,server,()->{player.setGameMode(GameType.SPECTATOR);return player.teleportTo(server.getLevel(key("army")),.5,90,.5,Set.of(),0,70,false);});
            game.waitFor(client->"army".equals(MapModeHud.mode())&&!dev.hoi.client.ui.hud.HudFrameChecks.loading(client));
            game.setScreen(MapCursor::new);game.getInput().setCursorPos(1280,700);game.waitTicks(3);
            var hidden=shot(game,"hoi-map-modes-hidden-2560x1440-gui2");
            var bar=MapModeHud.bar(1280,720,549,0,87,249);
            game.runOnClient(client->{
                check(!MapModeHud.shown()&&!MapModeHud.click(MapModeHud.buttons(1280,720),new MouseButtonEvent(bar.x()+40,bar.y()+40,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0)),1280,720,true),"The map bar waits for the server's strategic map state");
                var paths=new ArrayList<String>(List.of("map_modes/main_bg","map_modes/bottom_bg","map_modes/button_bg","map_modes/button_depressed","map_modes/window"));
                for(String state:List.of("","_over","_down")){
                    for(int frame:new int[]{0,1})paths.add("map_modes/all/frame_"+frame+state);
                    for(int frame:new int[]{0,2})paths.add("map_modes/entry/frame_"+frame+state);
                    for(var slot:MapModeHud.SLOTS)for(String selected:List.of("selected","deselected"))paths.add("map_modes/"+(slot.big()?"big_":"small_")+selected+"/frame_"+slot.frame()+state);
                }
                for(var toggle:MapModeToggle.values())for(int frame:new int[]{0,1})for(String state:List.of("","_over","_down","_disabled"))if(!state.equals("_disabled")||drawnWithoutCountry(toggle))paths.add("map_modes/"+toggle.asset+"/frame_"+frame+state);
                for(var mode:MapModeHud.MODES)for(String selected:List.of("selected","deselected"))paths.add("map_modes/small_"+selected+"/frame_"+mode.frame());
                for(String path:paths)check(client.getResourceManager().getResource(Identifier.parse("hoi:textures/gui/"+path+".png")).isPresent(),"Original map mode art is packaged: "+path);
                for(var mode:MapModeHud.MODES)check(client.getSoundManager().getSoundEvent(Identifier.fromNamespaceAndPath("hoi",mode.sound()))!=null,"Original map mode sound is registered: "+mode.sound());
                check(client.getSoundManager().getSoundEvent(Identifier.fromNamespaceAndPath("hoi","ui.menu_over"))!=null,"Map mode hover sound is registered");
                check(MapModeHud.SLOTS.stream().filter(slot->!slot.big()).map(slot->slot.mode().id()).toList().equals(List.of("supply","resistance","compliance","resources","construction","organizations","factions")),"The seven small slots keep the requested fixed maps");
                check(MapModeHud.SLOTS.stream().filter(slot->slot.big()).map(slot->slot.mode().id()).toList().equals(List.of("army","navy","air","operatives")),"The four big slots keep the original branch maps");
                check(MapModeHud.MODES.stream().map(MapModeHud.Mode::name).toList().equals(List.of("기본","전락 공군","전략 해군","공작원","보급","저항도","순응도","자원","세력","건설","군사 습격","국제기구")),"The all-modes list holds only the implemented maps in engine order");
                MapModeHud.accept(new MapModePayloads.State(true));
            });game.waitTicks(2);
            game.runOnClient(client->check(AgencyRaidHud.active()&&count(raids,RaidPayloads.Kind.OPEN)==1,"The raid session opens on the default map like the original: "+raids));
            var army=shot(game,"hoi-map-modes-army-2560x1440-gui2");
            check(changed(hidden,army,bar,2)>.3,"The bottom-right map bar draws its original background");
            for(var slot:MapModeHud.SLOTS)if(!slot.big()){var cell=MapModeHud.bar(1280,720,slot.backX()+1,slot.backY()+10,1,1);int rgb=army.getRGB((int)(cell.x()*2),(int)(cell.y()*2));check((rgb>>16&255)+(rgb>>8&255)+(rgb&255)<60,"Every small map slot keeps its original black cell: "+slot.mode().id()+" "+Integer.toHexString(rgb));}
            var supply=MapModeHud.bar(1280,720,608,42,20,18);
            cursor(game,supply,2);game.waitTicks(3);
            var hover=shot(game,"hoi-map-modes-supply-hover-2560x1440-gui2");
            check(changed(army,hover,supply,2)>.2,"Hovering a small map button draws its original over frame");
            game.runOnClient(client->{
                check(lines(button(1280,720,"보급"),false).equals(List.of("보급 지도 모드")),"The supply tooltip summary is its original title: "+lines(button(1280,720,"보급"),false));
                tooltip(lines(button(1280,720,"보급"),true),"보급 지도 모드","현재 보급 상황을 보여줍니다. 보급 상황은 연둣빛에 가까울수록 양호하며, 보라색일수록 좋지 않습니다. 현재 부대가 보급 문제를 겪고 있는 지역은 노란색과 빨간색 사이의 색상으로 표시됩니다.",List.of("클릭하여 지도 모드 변경"));
                check(lines(button(1280,720,"건설"),true).equals(List.of("건설 지도 모드","","클릭하여 지도 모드 변경")),"Construction keeps no invented description: "+lines(button(1280,720,"건설"),true));
                tooltip(lines(button(1280,720,"국제기구"),true),"국제기구","국제기구를 표시합니다.",List.of("클릭하여 지도 모드 변경"));
                tooltip(lines(button(1280,720,"군사 습격"),true),"군사 습격 지도 모드","계획되거나 진행 중인 습격을 모두 보여줍니다.",List.of("클릭하여 선택합니다.","우클릭하여 선택 후 닫습니다."));
            });
            game.waitTicks(25);game.takeScreenshot("hoi-map-modes-supply-tooltip-2560x1440-gui2");
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            arrive(game,"supply");
            var selected=shot(game,"hoi-map-modes-supply-selected-2560x1440-gui2");
            check(requests.equals(List.of("supply")),"A small button sends one map mode request: "+requests);
            check(changed(hover,selected,supply,2)>.1,"The current map draws the original selected frame");
            var mouse=game.computeOnClient(client->new double[]{client.mouseHandler.xpos(),client.mouseHandler.ypos()});
            check(Math.abs(mouse[0]-(supply.x()+supply.width()/2)*2)<1&&Math.abs(mouse[1]-(supply.y()+supply.height()/2)*2)<1,"The cursor stays on the clicked map button after the map switch: "+mouse[0]+","+mouse[1]);
            game.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(2);
            var pressed=shot(game,"hoi-map-modes-supply-pressed-2560x1440-gui2");
            game.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(3);
            check(changed(selected,pressed,supply,2)>.1,"Pressing a map button draws the original down frame");
            game.runOnClient(client->check(requests.size()==1&&"supply".equals(MapModeHud.mode())&&MapModeHud.pending().isEmpty()&&heard.equals(List.of("ui.map.supply@army")),"The click sound plays once, before the map changes, and repeating the current map sends no request: "+heard));
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            cursor(game,MapModeHud.bar(1280,720,608,63,20,18),2);game.waitTicks(1);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);game.waitTicks(3);
            game.runOnClient(client->check(requests.size()==1&&"supply".equals(MapModeHud.mode())&&!MapModeHud.listOpen()&&client.gui.screen() instanceof MapCursor,"Right-clicking the fixed small buttons neither switches nor reassigns them"));
            for(int i=0;i<3;i++){
                var tab=BRANCH_TABS[i];
                game.getInput().setCursorPos(HudTimeControls.x(1280,BRANCH_X[i]+19)*2,HudTimeControls.y(1280,65)*2);game.waitTicks(2);
                game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(3);
                game.runOnClient(client->check(CommanderHud.overviewShown(tab)&&"supply".equals(MapModeHud.mode())&&MapModeHud.pending().isEmpty()&&requests.size()==1&&overviews.getLast().tab()==tab&&overviews.getLast().action()==CommanderOverviewPayloads.Action.OPEN,"The "+tab+" overview opens over the current map without a map switch"));
            }
            game.takeScreenshot("hoi-map-modes-air-overview-on-supply-2560x1440-gui2");
            game.getInput().setCursorPos(HudTimeControls.x(1280,BRANCH_X[2]+19)*2,HudTimeControls.y(1280,65)*2);game.waitTicks(2);
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(3);
            game.runOnClient(client->check(!CommanderHud.overviewShown(CommanderOverviewPayloads.Tab.AIR)&&"supply".equals(MapModeHud.mode())&&requests.size()==1,"Closing the overview leaves the current map: shown="+CommanderHud.overviewShown(CommanderOverviewPayloads.Tab.AIR)+" mode="+MapModeHud.mode()+" requests="+requests+" screen="+client.gui.screen()+" overviews="+overviews.stream().map(request->request.tab()+"/"+request.action()).toList()));
            game.setScreen(MapCursor::new);game.waitTicks(2);
            cursor(game,MapModeHud.bar(1280,720,564,13,22,21),2);game.waitTicks(2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(3);
            game.runOnClient(client->check(MapModeHud.listOpen()&&requests.size()==1,"The < button opens the all-modes list without a map request"));
            var list=shot(game,"hoi-map-modes-list-2560x1440-gui2");
            check(changed(selected,list,MapModeHud.list(1280,720,0,0,180,296),2)>.3,"The all-modes list draws its original window");
            cursor(game,MapModeHud.list(1280,720,2,5,173,22),2);game.waitTicks(2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            arrive(game,"army");
            game.runOnClient(client->check(MapModeHud.listOpen()&&requests.equals(List.of("supply","army")),"Left-clicking a list entry switches maps and keeps the list open: "+requests));
            cursor(game,MapModeHud.list(1280,720,2,5+22*10,173,22),2);game.waitTicks(25);game.takeScreenshot("hoi-map-modes-list-raids-tooltip-2560x1440-gui2");
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
            arrive(game,"raids");
            game.runOnClient(client->check(!MapModeHud.listOpen()&&AgencyRaidHud.active()&&count(raids,RaidPayloads.Kind.OPEN)==1&&count(raids,RaidPayloads.Kind.CLOSE)==0&&requests.getLast().equals("raids"),"Right-clicking the raid entry switches to the raid map, closes the list and keeps the one raid session: "+requests+" "+raids));
            game.getInput().setCursorPos(1280,700);game.waitTicks(2);
            var noFilter=shot(game,"hoi-map-modes-raids-2560x1440-gui2");
            game.runOnClient(client->{check(MapModeHud.raid(1280,720).isEmpty(),"The raid filter waits for the server's raid categories");AgencyRaidHud.accept(raidView(raids.getFirst().session(),1,false));});game.waitTicks(3);
            int top=MapModeHud.raidTop(3);
            var filterArea=MapModeHud.bar(1280,720,553,top-38,82,47-top);
            var filter=shot(game,"hoi-map-modes-raid-filter-2560x1440-gui2");
            check(top==-83&&changed(noFilter,filter,filterArea,2)>.3,"The raid filter draws its original header, background and two-column grid above the map bar");
            game.runOnClient(client->{
                var filterButtons=MapModeHud.raid(1280,720);
                check(filterButtons.size()==4&&filterButtons.stream().skip(1).map(button->button.getMessage().getString()).toList().equals(List.of("공습","공수부대 습격","지상 습격")),"The raid filter holds the header icon and the server categories in order");
                check(plain(lines(filterButtons.getFirst(),false)).equals((EXPLANATION+EXTRA).replaceAll("§[0-9A-Za-z!]","").replace(" ","")),"The raid filter header summary keeps the original explanation: "+lines(filterButtons.getFirst(),false));
                prompt(lines(filterButtons.getFirst(),true),EXPLANATION+EXTRA,"클릭하여 습격 유형 숨기기");
                prompt(lines(filterButtons.get(1),true),"§H공습 폭격§!\n특정 목표를 대상으로 비행단 하나가 공습을 수행합니다.","클릭하여 현재 지도 모드에서 공습 숨기기");
                check(raidHits()==2&&listHits()>0,"Both raid categories show their targets and the raid map shows the category lists: "+raidHits()+" "+listHits());
                check(MapModeHud.covers(filterArea.x()+3,filterArea.y()+filterArea.height()-6)&&MapModeHud.covers(filterArea.x()+40,filterArea.y()+3),"The raid filter background and header keep map clicks");
            });
            var airButton=MapModeHud.bar(1280,720,560,top+10,32,32);
            cursor(game,airButton,2);game.waitTicks(25);game.takeScreenshot("hoi-map-modes-raid-filter-air-tooltip-2560x1440-gui2");
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(3);
            var airHidden=shot(game,"hoi-map-modes-raid-filter-air-hidden-2560x1440-gui2");
            var dot=MapModeHud.bar(1280,720,576,top+34,13,13);
            check(changed(filter,airHidden,dot,2)>.3,"Hiding a raid category turns its original toggle dot from green to black");
            game.runOnClient(client->{
                check(AgencyRaidHud.hidden("air_raids")&&!AgencyRaidHud.hidden("paratrooper_raids")&&raidHits()==1&&count(raids,RaidPayloads.Kind.CALL)==0,"Left-clicking a category hides only its map targets without a server request: "+raidHits());
                prompt(lines(MapModeHud.raid(1280,720).get(1),true),"§H공습 폭격§!\n특정 목표를 대상으로 비행단 하나가 공습을 수행합니다.","클릭하여 현재 지도 모드에서 공습 표시");
            });
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);game.waitTicks(2);
            game.runOnClient(client->check(AgencyRaidHud.hidden("air_raids")&&raidHits()==1,"Right-clicking a category changes nothing"));
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(3);
            game.runOnClient(client->check(!AgencyRaidHud.hidden("air_raids")&&raidHits()==2,"Clicking the category again shows its targets again"));
            cursor(game,MapModeHud.bar(1280,720,578,top-34,32,32),2);game.waitTicks(25);game.takeScreenshot("hoi-map-modes-raid-filter-header-tooltip-2560x1440-gui2");
            game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(3);
            var folded=shot(game,"hoi-map-modes-raid-filter-folded-2560x1440-gui2");
            int low=MapModeHud.raidTop(3);
            game.runOnClient(client->{
                check(low==9&&MapModeHud.raid(1280,720).size()==1&&raidHits()==2,"The raid header folds the category grid down onto the map bar without changing the filter");
                prompt(lines(MapModeHud.raid(1280,720).getFirst(),true),EXPLANATION+EXTRA,"클릭하여 습격 유형 표시");
            });
            check(changed(filter,folded,MapModeHud.bar(1280,720,555,top,78,40),2)>.3,"Folding hides the raid category grid");
            cursor(game,MapModeHud.bar(1280,720,578,low-34,32,32),2);game.waitTicks(2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);game.waitTicks(3);
            game.runOnClient(client->check(MapModeHud.raidTop(3)==top&&MapModeHud.raid(1280,720).size()==4,"Clicking the folded header expands the grid again"));
            for(int[] size:new int[][]{{1920,1080,2},{1280,720,2}}){
                game.getInput().resizeWindow(size[0],size[1]);game.runOnClient(client->client.options.guiScale().set(size[2]));game.setScreen(MapCursor::new);game.getInput().setCursorPos(size[0]/2.,size[1]/2.);game.waitTicks(3);
                int width=game.computeOnClient(client->client.getWindow().getGuiScaledWidth()),height=game.computeOnClient(client->client.getWindow().getGuiScaledHeight());
                String name=size[0]+"x"+size[1]+"-gui"+size[2];
                game.runOnClient(client->{for(var button:MapModeHud.raid(width,height))check(button.getX()>=0&&button.getY()>=0&&button.getX()+button.getWidth()<=width&&button.getY()+button.getHeight()<=height,"Every raid filter button stays inside the window at "+name+": "+button.getMessage().getString());});
                game.takeScreenshot("hoi-map-modes-raid-filter-"+name);
            }
            game.getInput().resizeWindow(2560,1440);game.runOnClient(client->client.options.guiScale().set(2));game.setScreen(MapCursor::new);game.getInput().setCursorPos(1280,700);game.waitTicks(3);
            var armySlot=MapModeHud.bar(1280,720,564,45,31,31);
            cursor(game,armySlot,2);game.waitTicks(2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            arrive(game,"army");
            game.runOnClient(client->check(AgencyRaidHud.active()&&count(raids,RaidPayloads.Kind.OPEN)==1&&count(raids,RaidPayloads.Kind.CLOSE)==0&&MapModeHud.raid(1280,720).size()==4&&raidHits()==2&&listHits()==0,"Leaving the raid map keeps the one session, the filter and the default-map targets without the category lists: "+raids+" targets="+raidHits()+" lists="+listHits()));
            game.getInput().setCursorPos(1280,400);game.waitTicks(3);
            game.takeScreenshot("hoi-map-modes-army-raids-2560x1440-gui2");
            String session=raids.getFirst().session();
            answer(game,raids,session,2);
            clickTarget(game);
            arrive(game,"raids");
            game.runOnClient(client->{
                check(requests.getLast().equals("raids")&&raids.getLast().kind()==RaidPayloads.Kind.CALL&&raids.getLast().item().startsWith("select:"),"Clicking a default-map target starts raid creation on the raid map: "+requests+" "+raids);
                AgencyRaidHud.accept(raidView(session,3,true));
            });game.waitTicks(3);
            game.getInput().pressKey(InputConstants.KEY_ESCAPE);
            arrive(game,"army");
            game.runOnClient(client->{
                check(requests.getLast().equals("army")&&raids.getLast().item().equals("setup_close"),"Cancelling raid creation returns to the default map it started from: "+requests+" "+raids);
                AgencyRaidHud.accept(raidView(session,4,false));
            });game.waitTicks(3);
            clickTarget(game);
            arrive(game,"raids");
            game.runOnClient(client->AgencyRaidHud.accept(raidView(session,5,true)));game.waitTicks(3);
            cursor(game,supply,2);game.waitTicks(2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            arrive(game,"supply");game.waitTicks(3);
            game.runOnClient(client->check(requests.getLast().equals("supply")&&raids.getLast().item().equals("setup_close")&&count(raids,RaidPayloads.Kind.CLOSE)==0&&raidHits()==0&&listHits()==0&&MapModeHud.raid(1280,720).size()==4,"Leaving the raid map by hand cancels raid creation without returning, and the supply map keeps only the filter: "+requests+" "+raids+" targets="+raidHits()));
            game.runOnClient(client->AgencyRaidHud.accept(raidView(session,6,false)));
            game.getInput().setCursorPos(1280,700);game.waitTicks(3);
            game.takeScreenshot("hoi-map-modes-supply-raids-2560x1440-gui2");
            cursor(game,armySlot,2);game.waitTicks(2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            arrive(game,"army");
            int before=requests.size(),played=heard.size();
            game.runOnClient(client->hold[0]=true);
            cursor(game,supply,2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);cursor(game,armySlot,2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            game.runOnClient(client->{
                check(heard.subList(played,heard.size()).equals(List.of("ui.map.supply@army")),"Only the click before the loading screen sounds: "+heard);
                hold[0]=false;deferred.forEach(server::execute);deferred.clear();
            });
            arrive(game,"supply");
            game.runOnClient(client->check(requests.subList(before,requests.size()).equals(List.of("supply")),"A click under the loading screen asks for nothing: "+requests.subList(before,requests.size())));
            cursor(game,armySlot,2);game.waitTicks(2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
            arrive(game,"army");
            edges(game);
            game.runOnClient(client->MapModeHud.accept(new MapModePayloads.State(false)));game.waitTicks(2);
            var off=shot(game,"hoi-map-modes-before-start-2560x1440-gui2");
            check(changed(army,off,bar,2)>.3,"Without the strategic map state the map bar disappears");
            game.runOnClient(client->check(!MapModeHud.click(MapModeHud.buttons(1280,720),new MouseButtonEvent(supply.x()+5,supply.y()+4,new MouseButtonInfo(InputConstants.MOUSE_BUTTON_LEFT,0)),1280,720,true),"A hidden map bar never consumes map clicks"));
            game.runOnClient(client->MapModeHud.accept(new MapModePayloads.State(true)));
            toggles(game,menu,clicks,shared);
            for(int[] size:new int[][]{{1920,1080,2},{1280,720,2}}){
                game.getInput().resizeWindow(size[0],size[1]);game.runOnClient(client->client.options.guiScale().set(size[2]));game.setScreen(MapCursor::new);game.getInput().setCursorPos(size[0]/2.,size[1]/2.);game.waitTicks(3);
                int width=game.computeOnClient(client->client.getWindow().getGuiScaledWidth()),height=game.computeOnClient(client->client.getWindow().getGuiScaledHeight());
                String name=size[0]+"x"+size[1]+"-gui"+size[2];
                game.runOnClient(client->{
                    var area=MapModeHud.bar(width,height,557,7,74,235);
                    check(area.x()>0&&area.y()>0&&Math.abs(area.x()+area.width()-width)<.01&&Math.abs(area.y()+area.height()-height)<.01,"The map bar sits flush in the bottom-right corner at "+name);
                    for(var button:MapModeHud.buttons(width,height))check(button.getWidth()>=1&&button.getHeight()>=1&&button.getX()>=0&&button.getY()>=0&&button.getX()+button.getWidth()<=width&&button.getY()+button.getHeight()<=height,"Every map button stays inside the window at "+name+": "+button.getMessage().getString());
                });
                game.takeScreenshot("hoi-map-modes-army-"+name);
                cursor(game,MapModeHud.bar(width,height,608,42,20,18),size[2]);game.waitTicks(2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                arrive(game,"supply");
                game.takeScreenshot("hoi-map-modes-supply-"+name);
                cursor(game,MapModeHud.bar(width,height,564,45,31,31),size[2]);game.waitTicks(2);game.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
                arrive(game,"army");
            }
        }finally{
            game.setScreen(()->null);
            onServer(game,server,()->{player.setGameMode(gameMode);return player.teleportTo(server.getLevel(home),position.x,position.y,position.z,Set.of(),0,0,false);});
            game.waitFor(client->client.level.dimension().equals(home)&&!dev.hoi.client.ui.hud.HudFrameChecks.loading(client));
            game.runOnClient(client->{client.getSoundManager().removeListener(listener);MapModeHud.transport=previousTransport;MapModeHud.alliedTransport=previousAllied;only(previousToggles);CountryDisplays.clear();raidTransport(previousRaids);MapModeHud.reset();AgencyRaidHud.reset();CommanderOverview.requestObserver=null;ClientCampaignHud.accept(previousHud);client.options.guiScale().set(2);});
            game.getInput().resizeWindow(2560,1440);
        }
    }
}
