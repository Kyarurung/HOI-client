package dev.hoi.client.map.commander;

import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.input.InputMapInfo;
import dev.hoi.client.map.MapModeToggle;
import dev.hoi.client.map.commander.CommanderUnitHud.CommanderHudBox;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.protocol.commander.CommanderBattlePayloads.Kind;
import dev.hoi.protocol.commander.CommanderBattlePayloads.Marker;
import dev.hoi.protocol.commander.CommanderBattlePayloads.Markers;
import dev.hoi.protocol.commander.CommanderBattlePayloads.MissionStatus;
import dev.hoi.protocol.commander.CommanderBattlePayloads.Tone;
import dev.hoi.protocol.unit.UnitHud.*;
import java.awt.image.BufferedImage;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

final class CommanderUnitHudOrderTest {
    private static final String FIGHT="§e서울§r\n공격 측: §e2§r개 사단(대한민국)",SUPERIORITY="§e공중 우세§r\n§f임무 효율: §e82.7%§f§r\n\n§a클릭§r하여 모두 선택",SUPPORT="§e근접 항공 지원§r\n§f임무 효율: §e82.7%§f§r\n\n§a클릭§r하여 모두 선택",PATROL="§e정찰§r\n§a클릭§r하여 모두 선택";
    private static final double SEA=-11;
    private CommanderUnitHudOrderTest() {}
    private static Vec3 at(Minecraft client,double ahead,double side,double up) {
        var camera=client.gameRenderer.mainCamera();
        return camera.position().add(new Vec3(camera.forwardVector()).scale(ahead)).add(new Vec3(camera.leftVector()).scale(-side)).add(new Vec3(camera.upVector()).scale(up)).add(0,-3.1,0);
    }
    private static Counter counter(Minecraft client,String stack,String country,String type,int count,double ahead,double up) {return counter(stack,country,type,count,0,at(client,ahead,0,up));}
    private static Counter counter(String stack,String country,String type,int count,int capitals,Vec3 at) {
        return new Counter(stack,country,type,count,at.x,at.y,at.z,.77,.94,capitals,Status.OPERATING).withAllegiance(country.equals("KOR")?Allegiance.OURS:Allegiance.ENEMY);
    }
    private static Markers fight(Minecraft client,String value,String tooltip) {
        return new Markers(client.level.dimension().identifier().toString(),List.of(CommanderBattleTest.marker(Kind.LAND,"order",0,0,0,0,value,Tone.BALANCED,false,0,tooltip)));
    }
    private static Marker mission(String place,int frame,double side,double up,String value,String tooltip) {
        return CommanderBattleTest.marker(Kind.AIR_MISSION,"air-mission|"+place+"|"+frame,side,up,0,0,value,Tone.BALANCED,false,frame,tooltip).withMission(new MissionStatus(-1,false,false,List.of("wing")));
    }
    private static void show(Minecraft client,boolean foeFirst,double moved) {
        var own=counter(client,"own","KOR","infantry",4,10,0);var foe=counter(client,"foe","PRK","infantry",3,16+moved,.5);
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
        overlaps(context);hidden(context);
        context.runOnClient(client->{CommanderUnitHud.reset();CommanderBattleMarkers.accept(null);CommanderUnitHover.reset();CommanderUnitHover.queryObserver=CommanderUnitHudPicturesTest::answer;});
    }
    private static void battle(ClientGameTestContext context,boolean cursor) {
        context.setScreen(cursor?MapCursor::new:()->null);context.getInput().setCursorPos(1,1);var images=new ArrayList<BufferedImage>();
        for(int step=0;step<3;step++) {
            int now=step;
            context.runOnClient(client->{
                CommanderUnitHud.reset();if(now==2)show(client,true,0);
                CommanderBattleMarkers.accept(now==0?null:fight(client,"50",""));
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
            CommanderBattleMarkers.accept(fight(client,"49",""));boolean hit=CommanderBattleMarkers.click(drawn.x()+drawn.w()/2,drawn.y()+drawn.h()/2,InputConstants.MOUSE_BUTTON_LEFT);
            CommanderBattleHud.reset();CommanderBattleHud.requestObserver=null;
            if(!hit||!opened.contains("order"))throw new AssertionError("A click right after a new message still reaches the drawn battle: "+opened);
            CommanderBattleMarkers.accept(null);if(!CommanderBattleMarkers.placed().isEmpty())throw new AssertionError("Cleared battles leave the map");
        });
    }
    private static void overlaps(ClientGameTestContext context) {
        var failures=new ArrayList<String>();var asked=new ArrayList<Object>();context.getInput().setCursorPos(1,1);
        context.runOnClient(client->{
            CommanderUnitHud.reset();show(client,true,0);CommanderBattleMarkers.accept(fight(client,"50",FIGHT));
            CommanderUnitHover.reset();CommanderUnitHover.queryObserver=request->{asked.add(request);CommanderUnitHudPicturesTest.answer(request);};
        });
        context.waitTicks(3);var battle=context.computeOnClient(client->{var icon=CommanderBattleMarkers.placed().getFirst();return new double[]{icon.x()+icon.w()/2,icon.y()+icon.h()/2};});
        point(context,battle);context.waitTicks(4);context.takeScreenshot("hoi-unit-hud-overlap-battle");
        context.runOnClient(client->{
            if(!CommanderHud.renderedTooltip().equals(FIGHT))failures.add("the battle does not show its tooltip: "+CommanderHud.renderedTooltip());
            if(!asked.isEmpty())failures.add("the counter below the battle shows a second tooltip: "+asked);
            if(CommanderUnitHud.selectAt(battle[0],battle[1]))failures.add("a click on the battle selects the counter below it: "+CommanderUnitHud.selectedKeys());
            CommanderUnitHud.reset();if(!CommanderUnitHud.covers(battle[0],battle[1]))failures.add("a battle without a counter leaves its place to the sea below it");
        });
        var images=new ArrayList<BufferedImage>();
        for(int step=0;step<4;step++) {
            int now=step;context.getInput().setCursorPos(1,1);
            context.runOnClient(client->{
                String dimension=client.level.dimension().identifier().toString();CommanderUnitHud.reset();
                var land=at(client,10,0,0);var sea=at(client,10,SEA/3,0);
                CommanderUnitHud.accept(new Snapshot(dimension,now==1?List.of():List.of(counter("wing","KOR","air_fighter",40,0,land),counter("deck","KOR","air_fighter",50,0,sea),counter("carrier","KOR","navy_carrier",8,1,sea))));
                CommanderBattleMarkers.accept(now==0?null:new Markers(dimension,List.of(mission("land",0,0,.7,"362",SUPERIORITY),mission("land",4,0,.7,"84",SUPPORT),mission("sea",0,SEA,1.5,"103",SUPERIORITY),mission("sea",4,SEA,1.5,"84",SUPPORT))));
            });
            context.waitTicks(3);
            if(now==3){var mission=context.computeOnClient(client->{var last=placed("air-mission|land|4");return new double[]{last.x()+last.w()*.8,last.y()+3};});point(context,mission);context.waitTicks(4);}
            images.add(CommanderUnitHudNumbersTest.read(context.takeScreenshot("hoi-unit-hud-overlap-air-"+step)));
        }
        String hover=context.computeOnClient(client->CommanderHud.renderedTooltip());if(!hover.equals(SUPPORT))failures.add("the mission below the mouse does not show its tooltip: "+hover);
        int[] area=context.computeOnClient(client->middle(client,"wing","air-mission|land|0")),deck=context.computeOnClient(client->middle(client,"deck","air-mission|sea|0"));
        shows(images,area,2,0,"the wing of a land base under a mission",failures);shows(images,area,3,1,"the mission below the mouse",failures);shows(images,deck,2,1,"the mission over the wing of a carrier",failures);
        double[] over={(area[0]+area[2])/4.0,(area[1]+area[3])/4.0};asked.clear();context.getInput().setCursorPos(1,1);context.waitTicks(2);point(context,over);context.waitTicks(4);context.takeScreenshot("hoi-unit-hud-overlap-air-hover");
        context.runOnClient(client->{
            if(asked.isEmpty())failures.add("the wing over the mission does not answer the mouse");
            InputMapInfo.clickAt(client,over[0],over[1],client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());
            if(!CommanderUnitHud.selected().equals("wing|air_fighter"))failures.add("a click on the wing reaches the mission below it: "+CommanderUnitHud.selectedKeys());
            CommanderUnitHud.selectAt(0,0);CommanderUnitHover.reset();asked.clear();
        });
        point(context,new double[]{(deck[0]+deck[2])/4.0,(deck[1]+deck[3])/4.0});context.waitTicks(4);context.takeScreenshot("hoi-unit-hud-overlap-air-carrier");
        context.runOnClient(client->{
            if(!CommanderHud.renderedTooltip().equals(SUPERIORITY)||!asked.isEmpty())failures.add("the mission over a carrier does not answer the mouse alone: "+CommanderHud.renderedTooltip()+" "+asked);
            var port=at(client,10,0,0);CommanderUnitHud.reset();CommanderBattleMarkers.accept(null);
            CommanderUnitHud.accept(new Snapshot(client.level.dimension().identifier().toString(),List.of(counter("wing","KOR","air_fighter",40,0,port),counter("docked","KOR","navy_destroyer",6,0,port))));
        });
        context.getInput().setCursorPos(1,1);context.waitTicks(2);
        context.runOnClient(client->{
            var boxes=CommanderUnitHud.boxes();
            if(!boxes.stream().map(box->box.counter().stack()).toList().equals(List.of("docked","wing"))||boxes.getLast().y()+boxes.getLast().height()!=boxes.getFirst().y())failures.add("a docked fleet is not under the land base above it: "+boxes);
        });
        if(!failures.isEmpty())throw new AssertionError("Overlapping map icons: "+String.join("; ",failures));
    }
    private static void hidden(ClientGameTestContext context) {
        var failures=new ArrayList<String>();var asked=new ArrayList<Object>();context.getInput().setCursorPos(1,1);
        try {
            context.runOnClient(client->{
                String dimension=client.level.dimension().identifier().toString();var base=at(client,10,SEA/3,0);
                CommanderUnitHover.reset();CommanderUnitHover.queryObserver=request->{asked.add(request);CommanderUnitHudPicturesTest.answer(request);};CommanderUnitHud.reset();
                CommanderUnitHud.accept(new Snapshot(dimension,List.of(counter("foe","PRK","infantry",3,0,at(client,10,0,0)),counter("own","KOR","infantry",4,0,at(client,10,-SEA/3,0)),counter("camp","PRK","infantry",2,0,base),counter("wing","JAP","air_fighter",40,0,base))));
                CommanderBattleMarkers.accept(new Markers(dimension,List.of(CommanderBattleTest.marker(Kind.MISSION,"patrol",0,0,0,0,"1/3",Tone.BALANCED,false,0,PATROL).withMission(new MissionStatus(-1,false,false,List.of("force"))))));
            });
            context.waitTicks(3);
            var places=context.computeOnClient(client->{var foe=CommanderUnitHud.boxes().stream().filter(box->box.counter().stack().equals("foe")).findFirst().orElseThrow();double y=foe.y()+foe.height()/2.0;return new double[][]{{foe.x()+3,y},{foe.x()+foe.width()/2.0,y}};});
            for(var place:places)point(context,place);
            context.takeScreenshot("hoi-unit-hud-overlap-filter-off");
            context.runOnClient(client->{
                if(asked.isEmpty()||!(CommanderUnitHud.hovered(places[1][0],places[1][1]) instanceof CommanderHudBox box)||!box.counter().stack().equals("foe"))failures.add("without the filter the counter below the mouse lies over the mission: "+CommanderUnitHud.boxes());
                MapModeToggle.PLAYERS_ONLY.flip();
            });
            context.waitTicks(14);asked.clear();context.waitTicks(4);context.takeScreenshot("hoi-unit-hud-overlap-filter-on");
            context.runOnClient(client->{
                if(!CommanderHud.renderedTooltip().equals(PATROL)||!asked.isEmpty())failures.add("the mission below a hidden counter does not answer the mouse alone: "+CommanderHud.renderedTooltip()+" "+asked);
                var boxes=CommanderUnitHud.boxes();if(!boxes.stream().map(box->box.counter().stack()).toList().equals(List.of("own","wing")))failures.add("the filter leaves the own counter and the wing: "+boxes);
                if(CommanderUnitHud.covers(places[0][0],places[0][1])||CommanderUnitHud.selectAt(places[0][0],places[0][1]))failures.add("a hidden counter still covers the sea below it");
                CommanderUnitHud.selectArea(0,0,client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());if(!CommanderUnitHud.selectedKeys().equals(Set.of("own|infantry")))failures.add("dragging over a hidden counter selects the own one alone: "+CommanderUnitHud.selectedKeys());
                if(!CommanderBattleMarkers.click(places[1][0],places[1][1],InputConstants.MOUSE_BUTTON_LEFT)||!CommanderUnitHud.selectedKeys().equals(Set.of("navy/force")))failures.add("a click does not reach the mission below a hidden counter: "+CommanderUnitHud.selectedKeys());
                CommanderUnitHud.selectAt(0,0);MapModeToggle.PLAYERS_ONLY.flip();
            });
            context.getInput().setCursorPos(1,1);context.waitTicks(3);
            context.runOnClient(client->{if(CommanderUnitHud.boxes().size()!=4)failures.add("the hidden counters do not come back: "+CommanderUnitHud.boxes());});
        } finally {context.runOnClient(client->{if(MapModeToggle.PLAYERS_ONLY.on())MapModeToggle.PLAYERS_ONLY.flip();});}
        if(!failures.isEmpty())throw new AssertionError("Hidden map icons: "+String.join("; ",failures));
    }
    private static CommanderBattleMarkers.Placed placed(String id) {return CommanderBattleMarkers.placed().stream().filter(icon->icon.marker().id().equals(id)).findFirst().orElseThrow();}
    private static int[] middle(Minecraft client,String stack,String id) {
        var wing=CommanderUnitHud.boxes().stream().filter(box->box.counter().stack().equals(stack)).findFirst().orElseThrow();var mission=placed(id);int pixels=client.getWindow().getGuiScale();
        float left=mission.x()+13*mission.s(),top=mission.y()+25*mission.s(),right=mission.x()+35*mission.s(),bottom=mission.y()+47*mission.s();
        if(!wing.contains(left,top)||!wing.contains(right,bottom)||wing.y()-mission.y()<6)throw new AssertionError("The solid middle of the mission lies over the wing and its top does not: "+wing+" "+mission);
        return new int[]{Math.round(left*pixels),Math.round(top*pixels),Math.round(right*pixels),Math.round(bottom*pixels)};
    }
    private static void shows(List<BufferedImage> images,int[] area,int step,int expected,String name,List<String> failures) {
        int apart=0,shown=0;
        for(int y=area[1];y<area[3];y++)for(int x=area[0];x<area[2];x++)if(apart(images.get(0).getRGB(x,y),images.get(1).getRGB(x,y))>40){apart++;if(apart(images.get(expected).getRGB(x,y),images.get(step).getRGB(x,y))<=12)shown++;}
        if(apart<200)failures.add("the wing and the mission look alike: "+apart);
        if(shown*10<apart*9)failures.add(name+" is covered: "+shown+" of "+apart+" pixels show it");
    }
    private static int apart(int first,int second) {
        int sum=0;for(int shift=0;shift<24;shift+=8)sum+=Math.abs((first>>shift&255)-(second>>shift&255));return sum;
    }
}
