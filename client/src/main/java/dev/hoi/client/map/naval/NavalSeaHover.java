package dev.hoi.client.map.naval;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.client.map.commander.CommanderHud;
import dev.hoi.client.map.commander.CommanderPanels;
import dev.hoi.client.map.commander.CommanderPlanDraft;
import dev.hoi.client.map.commander.CommanderPlanOverlay;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

public final class NavalSeaHover {
    public static Consumer<SeaHover> queryObserver;
    private static Ray ray;
    private static Vec3 origin;
    private static String scope="",line="",text="",pending="";
    private static List<String> selection=List.of();
    private static long sequence,first;
    private static int delay;
    private NavalSeaHover() {}
    public static void register(){ClientPlayNetworking.registerGlobalReceiver(SeaHoverTooltip.TYPE,(packet,context)->accept(packet));}
    public static void reset(){ray=null;origin=null;scope="";line="";text="";pending="";selection=List.of();first=sequence+1;delay=0;}
    public static void update(View view,int x,int y,int width,int height,boolean available){
        var selected=CommanderPanels.commandSelection();boolean air=!selected.isEmpty()&&selected.stream().allMatch(id->id.startsWith("air/"));
        String order=dev.hoi.client.map.commander.CommanderOrders.pending();boolean tool=view!=null&&view.branch()==Mode.ARMY&&order.startsWith("LAND/");
        boolean land=view!=null&&view.branch()==Mode.ARMY&&land(selected)&&order.isEmpty();
        var client=Minecraft.getInstance();if(!available||view==null||!(view.branch()==Mode.NAVY_HQ||tool||land||air&&(view.branch()==Mode.AIR||view.branch()==Mode.ARMY))||client.level==null||!client.options.getCameraType().isFirstPerson()||!view.country().equals(ClientCampaignHud.country())||!view.dimension().equals(client.level.dimension().identifier().toString())){reset();return;}
        var next=CommanderPlanDraft.ray(x,y,width,height);if(next==null){reset();return;}
        if(!order.equals(pending)){pending=order;first=sequence+1;delay=Math.min(delay,2);}
        point(next,client.gameRenderer.mainCamera().position(),view.country()+"/"+view.dimension()+"/"+view.branch());
    }
    public static void point(Ray next,Vec3 position,String nextScope){
        var selected=CommanderPanels.commandSelection();if(!next.equals(ray)||!position.equals(origin)||!nextScope.equals(scope)||!selected.equals(selection)||!line.equals(CommanderPlanOverlay.hovered())){text="";first=sequence+1;delay=Math.min(delay,2);}
        ray=next;origin=position;scope=nextScope;selection=selected;line=CommanderPlanOverlay.hovered();
    }
    public static void tick(){
        if(!CommanderHud.cardsVisible()||!selection.equals(CommanderPanels.commandSelection())){reset();return;}if(ray==null||--delay>0)return;
        if(queryObserver==null&&!ClientPlayNetworking.canSend(SeaHover.TYPE)){reset();return;}
        var packet=new SeaHover(++sequence,ray,line);delay=3;
        if(queryObserver!=null)queryObserver.accept(packet);else ClientPlayNetworking.send(packet);
    }
    public static void accept(SeaHoverTooltip packet){if(ray==null||packet.sequence()<first||!CommanderHud.cardsVisible()||!selection.equals(CommanderPanels.commandSelection()))return;boolean air=!selection.isEmpty()&&selection.stream().allMatch(id->id.startsWith("air/"));boolean airTarget=packet.region().startsWith("AIR_BASE/")||packet.region().startsWith("AIR_REGION/");String order=dev.hoi.client.map.commander.CommanderOrders.pending();boolean sea=(order.startsWith("LAND/INVASION")||order.startsWith("LAND/PARADROP"))&&!airTarget&&!packet.region().equals("LAND");text=packet.region().isEmpty()||!packet.region().equals("PARADROP")&&!sea&&(air!=airTarget||land(selection)!=packet.region().equals("LAND"))?"":packet.text();delay=packet.region().equals("PARADROP")?3:20;}
    private static boolean land(List<String> keys){return !keys.isEmpty()&&keys.stream().noneMatch(id->id.startsWith("air/")||id.startsWith("navy/"));}
    public static String text(){return selection.equals(CommanderPanels.commandSelection())?text:"";}
}
