package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.protocol.commander.CommanderBattlePayloads.Kind;
import dev.hoi.protocol.commander.CommanderBattlePayloads.Markers;
import dev.hoi.protocol.commander.CommanderBattlePayloads.Tone;
import dev.hoi.protocol.unit.UnitHud.*;
import java.awt.image.BufferedImage;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

final class CommanderUnitHudOrderTest {
    private CommanderUnitHudOrderTest() {}
    private static Counter counter(Minecraft client,String stack,String country,int count,double ahead,double up) {
        var camera=client.gameRenderer.mainCamera();var at=camera.position().add(new Vec3(camera.forwardVector()).scale(ahead)).add(new Vec3(camera.upVector()).scale(up)).add(0,-3.1,0);
        return new Counter(stack,country,"infantry",count,at.x,at.y,at.z,.77,.94,0,Status.IDLE).withAllegiance(country.equals("KOR")?Allegiance.OURS:Allegiance.ENEMY);
    }
    private static Markers fight(Minecraft client,String value) {
        return new Markers(client.level.dimension().identifier().toString(),List.of(CommanderBattleTest.marker(Kind.LAND,"order",0,0,0,0,value,Tone.BALANCED,false,0,"")));
    }
    private static void show(Minecraft client,boolean foeFirst,double moved) {
        var own=counter(client,"own","KOR",4,10,0);var foe=counter(client,"foe","PRK",3,16+moved,.5);
        CommanderUnitHud.accept(new Snapshot(client.level.dimension().identifier().toString(),foeFirst?List.of(foe,own):List.of(own,foe)));
    }
    private static void check(ClientGameTestContext context,String name,String... expected) {
        var drawn=context.computeOnClient(client->CommanderUnitHud.boxes().stream().map(box->box.counter().stack()).toList());
        if(!drawn.equals(List.of(expected)))throw new AssertionError(name+": expected "+List.of(expected)+" from below but was "+drawn);
    }
    private static void point(ClientGameTestContext context,double[] at) {context.getInput().setCursorPos(at[0]*2,at[1]*2);context.waitTicks(2);}
    private static void stays(ClientGameTestContext context,String name,String... expected) {
        for(int tick=0;tick<12;tick++) {
            int now=tick;context.runOnClient(client->show(client,now%2==0,now*.02));context.waitTicks(1);check(context,name+" after message "+tick,expected);
        }
    }
    static void run(ClientGameTestContext context) {
        context.getInput().setCursorPos(1,1);
        for(boolean foeFirst:List.of(true,false)){context.runOnClient(client->{CommanderUnitHud.reset();show(client,foeFirst,0);});context.waitTicks(2);check(context,"A nearer counter is drawn over a farther one","foe","own");}
        var points=context.computeOnClient(client->{
            var foe=CommanderUnitHud.boxes().getFirst();var own=CommanderUnitHud.boxes().getLast();double x=own.x()+own.width()/2.0;
            if(foe.y()+4>own.y()||own.y()+4>foe.y()+foe.height())throw new AssertionError("The two counters overlap: "+CommanderUnitHud.boxes());
            return new double[][]{{x,foe.y()+2},{x,(own.y()+foe.y()+foe.height())/2.0}};
        });
        point(context,points[1]);stays(context,"The nearer counter stays below the mouse","foe","own");context.takeScreenshot("hoi-unit-hud-order-near");
        point(context,points[0]);check(context,"The farther counter below the mouse comes up","own","foe");
        point(context,points[1]);stays(context,"The farther counter stays below the mouse","own","foe");context.takeScreenshot("hoi-unit-hud-order-hover");
        context.runOnClient(client->{if(CommanderUnitHud.selectAt(points[1][0],points[1][1])||!CommanderUnitHud.selectedKeys().isEmpty())throw new AssertionError("A click never reaches a counter below the drawn one: "+CommanderUnitHud.selectedKeys());});
        context.getInput().setCursorPos(1,1);context.waitTicks(2);check(context,"The farther counter goes down again","foe","own");
        context.runOnClient(client->{
            if(!CommanderUnitHud.selectAt(points[1][0],points[1][1])||!CommanderUnitHud.selected().equals("own|infantry"))throw new AssertionError("A click selects the drawn counter: "+CommanderUnitHud.selectedKeys());
            CommanderUnitHud.selectAt(0,0);CommanderUnitHover.queryObserver=request->{};show(client,true,.02);
            if(!CommanderUnitHud.selectAt(points[1][0],points[1][1])||!CommanderUnitHud.selected().equals("own|infantry"))throw new AssertionError("A click right after a new message still reaches the drawn counter: "+CommanderUnitHud.selectedKeys());
            CommanderUnitHud.selectAt(0,0);CommanderUnitHud.accept(new Snapshot("hoi:atlas_army_other",List.of()));
            if(!CommanderUnitHud.boxes().isEmpty())throw new AssertionError("Counters of another map are never kept: "+CommanderUnitHud.boxes());
        });
        for(boolean cursor:List.of(false,true))battle(context,cursor);
        context.runOnClient(client->{CommanderUnitHud.reset();CommanderBattleMarkers.accept(null);CommanderUnitHover.reset();CommanderUnitHover.queryObserver=CommanderUnitHudPicturesTest::answer;});
    }
    private static void battle(ClientGameTestContext context,boolean cursor) {
        context.setScreen(cursor?MapCursor::new:()->null);context.getInput().setCursorPos(1,1);var images=new ArrayList<BufferedImage>();
        for(int step=0;step<3;step++) {
            int now=step;
            context.runOnClient(client->{
                CommanderUnitHud.reset();if(now==2)show(client,true,0);
                CommanderBattleMarkers.accept(now==0?null:fight(client,"50"));
            });
            context.waitTicks(3);images.add(CommanderUnitHudNumbersTest.read(context.takeScreenshot("hoi-unit-hud-order-battle-"+(cursor?"cursor-":"hud-")+step)));
        }
        var area=context.computeOnClient(client->{
            var icon=CommanderBattleMarkers.placed().getFirst();int pixels=client.getWindow().getGuiScale();
            if(CommanderUnitHud.boxes().stream().noneMatch(box->box.contains(icon.x()+icon.w()/2,icon.y()+icon.h()/2)))throw new AssertionError("The battle icon lies over a counter: "+icon+" "+CommanderUnitHud.boxes());
            return new int[]{(int)(icon.x()*pixels),(int)(icon.y()*pixels),(int)(icon.w()*pixels),(int)(icon.h()*pixels)};
        });
        int icon=0,kept=0;
        for(int y=area[1];y<area[1]+area[3];y++)for(int x=area[0];x<area[0]+area[2];x++)if(apart(images.get(0).getRGB(x,y),images.get(1).getRGB(x,y))>40){icon++;if(apart(images.get(1).getRGB(x,y),images.get(2).getRGB(x,y))<=12)kept++;}
        if(icon<200||kept*2<icon)throw new AssertionError("The battle icon is drawn over the counters "+(cursor?"below the cursor screen":"of the plain HUD")+": "+kept+" of "+icon+" pixels");
        context.runOnClient(client->{
            var drawn=CommanderBattleMarkers.placed().getFirst();var opened=new ArrayList<String>();CommanderBattleHud.requestObserver=request->opened.add(request.id());
            CommanderBattleMarkers.accept(fight(client,"49"));boolean hit=CommanderBattleMarkers.click(drawn.x()+drawn.w()/2,drawn.y()+drawn.h()/2,InputConstants.MOUSE_BUTTON_LEFT);
            CommanderBattleHud.reset();CommanderBattleHud.requestObserver=null;
            if(!hit||!opened.contains("order"))throw new AssertionError("A click right after a new message still reaches the drawn battle: "+opened);
            CommanderBattleMarkers.accept(null);if(!CommanderBattleMarkers.placed().isEmpty())throw new AssertionError("Cleared battles leave the map");
        });
    }
    private static int apart(int first,int second) {
        int sum=0;for(int shift=0;shift<24;shift+=8)sum+=Math.abs((first>>shift&255)-(second>>shift&255));return sum;
    }
}
