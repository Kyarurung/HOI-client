package dev.hoi.client.map.commander;

import dev.hoi.client.ui.tooltip.TooltipDelay;
import dev.hoi.protocol.unit.UnitHudHover.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class CommanderUnitHover {
    public static Consumer<Request> queryObserver;
    private static String key="",text="",delayed="";
    private static Part part=Part.LIST;
    private static long sequence,first;
    private static int delay,idle;
    private CommanderUnitHover() {}
    public static void register(){ClientPlayNetworking.registerGlobalReceiver(Tooltip.TYPE,(packet,context)->accept(packet));}
    public static void reset(){key="";text="";delayed="";part=Part.LIST;first=sequence+1;delay=0;idle=0;}
    static String point(String nextKey,Part nextPart) {
        if(!nextKey.equals(key)||nextPart!=part)reset();
        key=nextKey;part=nextPart;idle=0;
        return delayed.isEmpty()?text:TooltipDelay.visible(key+"/"+part,text+"\n"+TooltipDelay.MARK+"\n"+delayed);
    }
    static void tick() {
        if(key.isEmpty())return;
        if(++idle>10||queryObserver==null&&!ClientPlayNetworking.canSend(Request.TYPE)){reset();return;}
        if(--delay>0)return;
        var packet=new Request(++sequence,key,part);delay=3;
        if(queryObserver!=null)queryObserver.accept(packet);else ClientPlayNetworking.send(packet);
    }
    public static void accept(Tooltip packet) {
        if(key.isEmpty()||packet.sequence()<first)return;
        text=packet.text();delayed=packet.delayed();delay=10;
    }
}
