package dev.hoi.client.map.commander;

import dev.hoi.client.map.commander.CommanderUnitHud.CommanderHudBox;
import dev.hoi.client.ui.UiUnits;
import dev.hoi.protocol.unit.UnitHud.*;
import dev.hoi.protocol.unit.UnitHudHover.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

final class CommanderUnitHudGroupsTest {
    private static final List<String> NEAR=List.of("KOR infantry 2","KOR infantry 1","KOR infantry 1","KOR infantry 1","KOR tank 1","PRK infantry 3","PRK unknown_0 0","KOR navy_destroyer 24");
    private static final List<String> STACKS=List.of("west","middle","foe","f1","f2");
    private CommanderUnitHudGroupsTest() {}
    private static Unit unit(String id,int formation,int color) {return new Unit(id,formation,color,.77f,.94f,false,0,Counter.NO_ACTION,false);}
    private static Counter own(String stack,String type,int count,int capitals,Vec3 at,Unit... units) {
        return new Counter(stack,"KOR",type,count,at.x,at.y,at.z,.77,.94,capitals,Status.IDLE).withAllegiance(Allegiance.OURS).withColor(units[0].color()).withUnits(List.of(units));
    }
    private static Vec3 at(Minecraft client,double right,double up) {
        var camera=client.gameRenderer.mainCamera();
        return camera.position().add(new Vec3(camera.forwardVector()).scale(12)).add(new Vec3(camera.leftVector()).scale(-right)).add(new Vec3(camera.upVector()).scale(up)).add(0,-3.1,0);
    }
    private static Snapshot snapshot(Minecraft client,double height) {
        int red=0xD43B3B,blue=0x3B6FD4,green=0x35C4C4;var west=at(client,-3,0);var middle=at(client,0,0);var east=at(client,3,0);var port=at(client,0,3);
        var foe=new Counter("foe","PRK","infantry",3,east.x,east.y,east.z,.5,.6,0,Status.IDLE).withAllegiance(Allegiance.ENEMY);
        var rows=List.of(own("west","infantry",4,0,west,unit("a1",1,red),unit("a2",1,red),unit("a3",2,blue),unit("a4",0,Counter.NO_COLOR)),
                own("middle","infantry",1,0,middle,unit("b1",1,red)),own("middle","tank",1,0,middle,unit("b2",2,blue)),foe,
                new Counter("foe","PRK","tank",1,east.x,east.y,east.z,.5,.6,0,Status.IDLE).withAllegiance(Allegiance.ENEMY).concealed(0),
                own("f1","navy_destroyer",10,2,port,unit("f1",3,green)),own("f2","navy_destroyer",14,3,port,unit("f2",3,green)));
        var ports=place(port,5,6);var enemies=place(east,3,4);var state=place(west.add(middle).scale(.5),0,1,2);
        return new Snapshot(client.level.dimension().identifier().toString(),rows,ground(client,height),List.of(List.of(place(west,0),place(middle,1,2),enemies,ports),List.of(state,enemies,ports),List.of(place(middle,0,1,2,3,4),ports)));
    }
    private static double ground(Minecraft client,double height) {
        var window=client.getWindow();double counter=new UiUnits(window.getGuiScaledWidth(),window.getGuiScaledHeight()).size(33*1.75)/(double)window.getGuiScaledHeight();
        return client.gameRenderer.mainCamera().position().y-height/CommanderCounterGroups.height(1,client.options.fov().get(),counter);
    }
    private static Place place(Vec3 at,Integer... rows) {return new Place(at.x,at.y,at.z,List.of(rows));}
    private static List<CommanderHudBox> show(ClientGameTestContext context,double height,String photo) {
        context.runOnClient(client->CommanderUnitHud.accept(snapshot(client,height)));context.waitTicks(2);
        if(!photo.isEmpty())context.takeScreenshot("hoi-unit-hud-groups-"+photo);
        return context.computeOnClient(client->CommanderUnitHud.boxes().stream().sorted(Comparator.comparingInt(box->STACKS.indexOf(box.counter().stack()))).toList());
    }
    private static List<String> text(List<CommanderHudBox> boxes) {
        return boxes.stream().map(box->box.counter().country()+" "+box.counter().type()+" "+box.counter().count()+(box.line().selected()?" selected":"")).toList();
    }
    private static void check(String name,Object expected,Object actual) {if(!expected.equals(actual))throw new AssertionError(name+": expected "+expected+" but was "+actual);}
    private static void click(ClientGameTestContext context,CommanderHudBox box) {
        context.runOnClient(client->{if(!CommanderUnitHud.selectAt(box.x()+box.width()/2.0,box.y()+box.height()/2.0))throw new AssertionError("A joined counter is not selected by a click: "+box);});
    }
    static void run(ClientGameTestContext context) {
        context.getInput().setCursorPos(1,1);context.runOnClient(client->CommanderUnitHud.reset());
        for(double height:new double[]{50,90})check("Counters of each province at "+height,NEAR,text(show(context,height,height==50?"near":"")));
        var state=show(context,190,"state");
        check("Counters of one state",List.of("KOR infantry 3","KOR infantry 1","KOR infantry 1","KOR tank 1","PRK infantry 3","PRK unknown_0 0","KOR navy_destroyer 24"),text(state));
        check("Army colors of the joined counters",List.of(0xD43B3B,0x3B6FD4,Counter.NO_COLOR,0x3B6FD4),state.subList(0,4).stream().map(box->box.counter().color()).toList());
        var far=List.of("KOR infantry 6","PRK unknown_0 0","KOR navy_destroyer 24");var coarse=show(context,201,"far");
        check("Counters of each country from far above",far,text(coarse));check("Pictures from far above",List.of(),coarse.stream().flatMap(box->box.pictures().stream()).toList());
        var region=show(context,400,"region");check("Counters of one strategic region",far,text(region));
        check("Two countries of one region share a column",List.of(region.getFirst().x(),region.getFirst().y()+region.getFirst().height()),List.of(region.get(1).x(),region.get(1).y()));
        var asked=new ArrayList<Request>();context.runOnClient(client->{CommanderUnitHover.reset();CommanderUnitHover.queryObserver=asked::add;});
        context.getInput().setCursorPos((region.getFirst().x()+region.getFirst().width()/2.0)*2,(region.getFirst().y()+region.getFirst().height()/2.0)*2);context.waitFor(client->!asked.isEmpty());
        check("Rows the far tooltip asks for",List.of("west|infantry","middle|infantry","middle|tank"),asked.getFirst().keys());check("Kind of the far tooltip",List.of(true,Part.LIST),List.of(asked.getFirst().coarse(),asked.getFirst().part()));
        context.runOnClient(client->CommanderUnitHover.queryObserver=CommanderUnitHudPicturesTest::answer);context.getInput().setCursorPos(1,1);
        check("Counters after zooming in again",NEAR,text(show(context,50,"")));
        click(context,show(context,190,"").getFirst());check("Divisions of a joined counter",Set.of("unit/a1","unit/a2","unit/b1"),context.computeOnClient(client->CommanderUnitHud.selectedKeys()));
        check("Chosen joined counter",List.of("KOR infantry 3 selected","KOR infantry 1"),text(show(context,190,"chosen-state")).subList(0,2));
        check("Chosen divisions near the map",List.of("KOR infantry 1 selected","KOR infantry 1 selected","KOR infantry 1","KOR infantry 1","KOR infantry 1 selected","KOR tank 1"),text(show(context,50,"chosen-near")).subList(0,6));
        check("Chosen divisions from far above",List.of("KOR infantry 3 selected","KOR infantry 3"),text(show(context,400,"chosen-region")).subList(0,2));
        context.runOnClient(client->CommanderUnitHud.selectAt(0,0));
        for(boolean inRange:List.of(true,false)) {
            context.runOnClient(client->{
                var middle=at(client,0,0);var distant=middle.add(new Vec3(client.gameRenderer.mainCamera().forwardVector()).scale(100));var division=inRange?middle:distant;var place=List.of(place(inRange?distant:middle,0));
                CommanderUnitHud.accept(new Snapshot(client.level.dimension().identifier().toString(),List.of(own("middle","infantry",1,0,division,unit("b1",1,0xD43B3B))),ground(client,400),List.of(place,place,place)));
            });
            context.waitTicks(2);check("A joined counter is drawn while its divisions are in range",inRange?List.of("KOR infantry 1"):List.of(),text(context.computeOnClient(client->CommanderUnitHud.boxes())));
        }
        context.runOnClient(client->{
            var middle=at(client,0,0);var foe=new Counter("foe","PRK","infantry",3,middle.x,middle.y,middle.z,.5,.6,0,Status.IDLE).withAllegiance(Allegiance.ENEMY).withPictures(false,0,Counter.NO_ACTION,true);
            CommanderUnitHud.accept(new Snapshot(client.level.dimension().identifier().toString(),List.of(own("middle","infantry",1,0,middle,unit("b1",1,0xD43B3B)),foe)));
        });
        context.waitTicks(2);context.takeScreenshot("hoi-unit-hud-groups-attrition-beside");
        context.runOnClient(client->{
            var boxes=CommanderUnitHud.boxes();int pixels=client.getWindow().getGuiScale();var left=boxes.getFirst();var right=boxes.getLast();var skull=right.pictures().getFirst();
            check("Counters of two countries",List.of("KOR infantry 1","PRK infantry 3"),text(boxes));
            if(!skull.name().equals("attrition")||right.x()*pixels+skull.x()<(left.x()+left.width())*pixels)throw new AssertionError("The attrition picture covers the counter on its left: "+boxes);
            if(Math.abs((left.x()+right.x()+right.width())/2-client.getWindow().getGuiScaledWidth()/2)>1)throw new AssertionError("Counters with a picture between them stay around their province: "+boxes);
        });
        context.runOnClient(client->CommanderUnitHud.reset());
    }
}
