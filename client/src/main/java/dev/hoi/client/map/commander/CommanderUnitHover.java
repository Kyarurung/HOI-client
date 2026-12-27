package dev.hoi.client.map.commander;

import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.protocol.unit.UnitHudHover.*;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class CommanderUnitHover {
    public static Consumer<Request> queryObserver;
    private static List<String> keys=List.of();
    private static String text="",delayed="";
    private static boolean coarse;
    private static Part part=Part.LIST;
    private static long sequence,first;
    private static int delay,idle;
    private CommanderUnitHover() {}
    public static void register(){ClientPlayNetworking.registerGlobalReceiver(Tooltip.TYPE,(packet,context)->accept(packet));}
    public static void reset(){keys=List.of();coarse=false;text="";delayed="";part=Part.LIST;first=sequence+1;delay=0;idle=0;}
    static String point(List<String> nextKeys,Part nextPart,boolean nextCoarse) {
        if(keys.isEmpty()||!nextKeys.getFirst().equals(keys.getFirst())||nextPart!=part||nextCoarse!=coarse)reset();
        keys=nextKeys;part=nextPart;coarse=nextCoarse;idle=0;
        return delayed.isEmpty()?text:TooltipDelay.visible(keys.getFirst()+"/"+part,text+"\n"+TooltipDelay.MARK+"\n"+delayed);
    }
    static void tick() {
        if(keys.isEmpty())return;
        if(++idle>10||queryObserver==null&&!ClientPlayNetworking.canSend(Request.TYPE)){reset();return;}
        if(--delay>0)return;
        var packet=new Request(++sequence,keys,part,coarse);delay=3;
        if(queryObserver!=null)queryObserver.accept(packet);else ClientPlayNetworking.send(packet);
    }
    public static void accept(Tooltip packet) {
        if(keys.isEmpty()||packet.sequence()<first)return;
        text=packet.text();delayed=packet.delayed();delay=10;
    }
}
