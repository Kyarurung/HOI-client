package dev.hoi.client.map.air;

import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.map.MapModeHud;
import dev.hoi.client.map.MapModeToggle;
import dev.hoi.client.map.commander.CommanderBattleMarkers;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.map.commander.CommanderUnitHud;
import dev.hoi.client.map.naval.NavalInvasionOverlay;
import dev.hoi.client.ui.hud.HudAlertBar;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.client.ui.hud.HudVisibility;
import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.client.ui.tooltip.Tooltips;
import dev.hoi.protocol.map.MapAtlasVisibility;
import dev.hoi.protocol.map.MapRadarPayloads;
import dev.hoi.protocol.map.MapRadarPayloads.*;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class AirRadarHover {
    static final float WIDTH=34f/47,HEIGHT=31f/47;
    private static final int RANGE=0xff0aa000,ALLIED_RANGE=0xff00a5ff,SELECTED_RANGE=0xffffff00,ASK_AGAIN=10;
    public static Consumer<Hover> queryObserver;
    private static Stations stations;
    private static int hovered,asked,since=ASK_AGAIN,idle;
    private static String text="",delayed="";
    private AirRadarHover() {}
    public static void register() {
        MapRadarPayloads.registerPayloadTypes();
        ClientPlayNetworking.registerGlobalReceiver(Stations.TYPE,(packet,context)->accept(packet));
        ClientPlayNetworking.registerGlobalReceiver(Tooltip.TYPE,(packet,context)->accept(packet));
        ClientTickEvents.END_CLIENT_TICK.register(client->tick());
        HudVisibility.register(Identifier.parse("hoi:battle_markers"),"hoi:radar_hover",false,AirRadarHover::draw);
        ScreenEvents.AFTER_INIT.register((client,screen,width,height)->{
            if(!(screen instanceof InputSidebarMovement.InputMovementScreen sidebar))return;
            ScreenEvents.afterExtract(screen).register((current,g,mx,my,delta)->{
                boolean open=sidebar.allowsMovement()&&mx>=sidebar.unitHudLeft()&&!sidebar.covers(mx,my);draw(g,open?mx:-1,open?my:-1);
            });
        });
    }
    public static void accept(Stations next){stations=next;}
    public static void accept(Tooltip reply){if(reply.state()!=0&&reply.state()==hovered){text=reply.text();delayed=reply.delayed();}}
    public static void reset(){stations=null;hover(0);asked=0;since=ASK_AGAIN;}
    public static int hovered(){return hovered;}
    static void hover(int state){idle=0;if(state!=hovered){hovered=state;text="";delayed="";}}
    static void tick() {
        if(hovered!=0&&++idle>10)hover(0);
        since=Math.min(ASK_AGAIN,since+1);
        if(hovered==asked?hovered==0||since<(text.isEmpty()?3:ASK_AGAIN):hovered!=0&&since<2)return;
        asked=hovered;since=0;
        var packet=new Hover(hovered);
        if(queryObserver!=null)queryObserver.accept(packet);else if(ClientPlayNetworking.canSend(Hover.TYPE))ClientPlayNetworking.send(packet);
    }
    public static Map<AirRangeOverlay.Circle,Integer> circles(String dimension) {
        boolean all=MapModeToggle.RADAR_RANGES.on();
        return !all&&hovered==0||stations==null||!stations.dimension().equals(dimension)?Map.of():stations.stations().stream().filter(s->all||s.state()==hovered)
                .collect(Collectors.toMap(s->new AirRangeOverlay.Circle(s.centerX(),s.centerZ(),s.radius(),s.state()),s->!all?RANGE:s.state()==hovered?SELECTED_RANGE:s.own()?RANGE:ALLIED_RANGE));
    }
    static String tooltip() {
        if(text.isEmpty()||Minecraft.getInstance().hasControlDown())return "";
        return delayed.isEmpty()?text:TooltipDelay.visible("radar/"+hovered,text+"\n"+TooltipDelay.MARK+"\n"+delayed);
    }
    private static void draw(GuiGraphicsExtractor g,int mx,int my) {
        hover(at(g,mx,my));String shown=tooltip();
        if(!shown.isEmpty())Tooltips.drawSourceScrollable(g,Minecraft.getInstance().font,shown,mx,my,g.guiWidth(),g.guiHeight(),0);
    }
    private static int at(GuiGraphicsExtractor g,int mx,int my) {
        var client=Minecraft.getInstance();
        if(mx<0||stations==null||client.level==null||client.player==null||client.gui.hud.isHidden()||!client.options.getCameraType().isFirstPerson()
                ||!stations.dimension().equals(client.level.dimension().identifier().toString())||my<HudMenuBar.height(g.guiWidth())||HudAlertBar.covers(mx,my)
                ||MapModeHud.covers(mx,my)||CommanderHud.covers(mx,my)||CommanderUnitHud.covers(mx,my)||CommanderBattleMarkers.covers(mx,my)
                ||!NavalInvasionOverlay.tooltip(mx,my).isEmpty()||!AirParadropOverlay.tooltip(mx,my).isEmpty())return 0;
        var camera=client.gameRenderer.mainCamera();var eye=camera.position();var matrix=camera.getViewRotationProjectionMatrix(new Matrix4f());
        var forward=new org.joml.Vector3f(camera.forwardVector());var corner=new Vec3(camera.leftVector()).scale(WIDTH/2).add(new Vec3(camera.upVector()).scale(HEIGHT/2));
        double nearest=Double.MAX_VALUE;int result=0;
        for(var station:stations.stations()) {
            var center=new Vec3(station.x(),station.y(),station.z());double distance=eye.distanceToSqr(center);
            if(distance>=nearest||client.player.position().distanceToSqr(center)>MapAtlasVisibility.BOUNDARY_RANGE*MapAtlasVisibility.BOUNDARY_RANGE)continue;
            var a=CommanderBattleMarkers.project(g,matrix,eye,forward,center.add(corner));var b=CommanderBattleMarkers.project(g,matrix,eye,forward,center.subtract(corner));
            if(a==null||b==null||mx+.5<Math.min(a[0],b[0])||mx+.5>=Math.max(a[0],b[0])||my+.5<Math.min(a[1],b[1])||my+.5>=Math.max(a[1],b[1]))continue;
            nearest=distance;result=station.state();
        }
        return result;
    }
}
