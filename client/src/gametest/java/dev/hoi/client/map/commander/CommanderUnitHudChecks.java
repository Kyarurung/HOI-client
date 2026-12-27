package dev.hoi.client.map.commander;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.input.InputSidebarMovement;
import dev.hoi.client.map.MapModeToggle;
import dev.hoi.client.ui.country.CountryDisplays;
import dev.hoi.protocol.country.CountryDisplay;
import dev.hoi.protocol.country.CountryHud;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.unit.UnitHud.*;
import dev.hoi.protocol.unit.UnitHudHover.Part;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;

public final class CommanderUnitHudChecks {
    static Snapshot fixture(net.minecraft.client.Minecraft client) {
        var camera=client.gameRenderer.mainCamera();
        var forward=new net.minecraft.world.phys.Vec3(camera.forwardVector());
        var center=camera.position().add(forward.scale(12));
        var rows=new ArrayList<Counter>();
        for(String type:List.of("tank","infantry","mechanized_infantry"))
            rows.add(new Counter("stack","KOR",type,type.equals("infantry")?20:2,center.x,center.y-3.1,center.z,.777,.941,0,Status.IDLE));
        var right=new net.minecraft.world.phys.Vec3(camera.leftVector()).scale(-2.5);
        var naval=center.add(right);var aerial=center.subtract(right);
        rows.add(new Counter("fleet","KOR","navy_heavy_cruiser",24,naval.x,naval.y-3.1,naval.z,.77,.94,5,Status.OPERATING));
        rows.add(new Counter("wing-a","KOR","air_fighter",100,aerial.x,aerial.y-3.1,aerial.z,1,.6,0,Status.IDLE));
        rows.add(new Counter("wing-b","KOR","air_cas",40,aerial.x,aerial.y-3.1,aerial.z,1,.4,0,Status.TRAINING));
        var behind=camera.position().subtract(forward.scale(12));
        rows.add(new Counter("behind","KOR","tank",1,behind.x,behind.y-3.1,behind.z,1,1,0,Status.IDLE));
        rows.add(new Counter("distant","KOR","tank",1,client.player.getX()+1000,center.y,center.z,1,1,0,Status.IDLE));
        return new Snapshot(client.level.dimension().identifier().toString(),rows.stream().map(c->c.withAllegiance(Allegiance.OURS)).toList());
    }
    private static Snapshot concealed(Snapshot source) {
        var rows=new ArrayList<Counter>();for(var c:source.counters())rows.add(c.navy()||c.air()?c:c.concealed((int)rows.stream().filter(row->row.stack().equals(c.stack())).count()));
        return new Snapshot(source.dimension(),rows);
    }
    private static Snapshot enemy(net.minecraft.client.Minecraft client,boolean known) {
        var source=fixture(client);var rows=new ArrayList<>(source.counters());var camera=client.gameRenderer.mainCamera();var center=camera.position().add(new net.minecraft.world.phys.Vec3(camera.forwardVector()).scale(12));
        var foe=new Counter("foe","PRK","infantry",7,center.x,center.y-1.2,center.z,.5,.6,0,Status.IDLE).withAllegiance(Allegiance.ENEMY);rows.add(known?foe:foe.concealed(0));return new Snapshot(source.dimension(),rows);
    }
    private static List<CommanderUnitHud.CommanderHudBox> foes() {return CommanderUnitHud.boxes().stream().filter(box->box.counter().country().equals("PRK")).toList();}
    private static void sight(ClientGameTestContext context,double[] drag) {
        context.runOnClient(client->{CommanderUnitHud.selectArea(drag[0],drag[1],drag[2],drag[3]);CommanderUnitHud.accept(enemy(client,true));});context.waitTicks(2);
        var own=context.computeOnClient(client->CommanderUnitHud.selectedKeys());
        var point=context.computeOnClient(client->{var box=foes();if(box.size()!=1||own.size()!=6)throw new AssertionError("An enemy in sight joins six selected own counters: "+box+" "+own);return new double[]{box.getFirst().x()+box.getFirst().width()/2.0,box.getFirst().y()+box.getFirst().height()/2.0};});
        context.getInput().setCursorPos(point[0]*2,point[1]*2);
        context.waitFor(client->CommanderUnitHover.point(List.of("foe|infantry"),Part.LIST,false).contains("보병사단"));context.waitTicks(2);context.takeScreenshot("hoi-unit-hud-enemy-in-sight");
        for(boolean clicked:List.of(false,true))context.runOnClient(client->{
            if(clicked){CommanderUnitHud.selectAt(point[0],point[1]);if(!CommanderUnitHud.selectedKeys().isEmpty())throw new AssertionError("A click never selects an enemy: "+CommanderUnitHud.selectedKeys());CommanderUnitHud.selectArea(drag[0],drag[1],drag[2],drag[3]);}
            if(!CommanderUnitHud.selectedKeys().equals(own))throw new AssertionError("Dragging over an enemy selects own counters only: "+CommanderUnitHud.selectedKeys());
        });
        context.runOnClient(client->{CommanderUnitHover.queryObserver=request->{};CommanderUnitHud.accept(enemy(client,false));});context.waitTicks(2);
        context.runOnClient(client->{
            var box=foes();if(box.size()!=1||!box.getFirst().counter().key().equals("foe|unknown_0")||!CommanderUnitHud.covers(point[0],point[1]))throw new AssertionError("An enemy that is no longer identified becomes one unknown row: "+box);
            if(!CommanderUnitHover.point(List.of("foe|unknown_0"),Part.LIST,false).isEmpty())throw new AssertionError("The unknown row never shows the text of the identified one");
            CommanderUnitHover.queryObserver=CommanderUnitHudPicturesTest::answer;
        });
        context.waitFor(client->CommanderUnitHover.point(List.of("foe|unknown_0"),Part.LIST,false).startsWith("정보가 부족하여"));context.waitTicks(2);context.takeScreenshot("hoi-unit-hud-enemy-unidentified");
        context.runOnClient(client->{
            var screen=client.gui.screen();screen.mouseClicked(mouse(drag[2],drag[3]),false);screen.mouseDragged(mouse(point[0],point[1]),point[0]-drag[2],point[1]-drag[3]);
            CommanderUnitHud.accept(fixture(client));
        });
        context.waitTicks(2);context.takeScreenshot("hoi-unit-hud-enemy-out-of-sight");
        context.runOnClient(client->{
            if(!foes().isEmpty()||CommanderUnitHud.boxes().size()!=6)throw new AssertionError("An enemy out of sight leaves no counter: "+CommanderUnitHud.boxes());
            if(CommanderUnitHud.boxes().stream().noneMatch(box->box.contains(point[0],point[1]))&&CommanderUnitHud.covers(point[0],point[1]))throw new AssertionError("No tooltip stays where the enemy was");
            var screen=client.gui.screen();screen.mouseDragged(mouse(drag[0],drag[1]),drag[0]-point[0],drag[1]-point[1]);screen.mouseReleased(mouse(drag[0],drag[1]));
            if(!CommanderUnitHud.selectedKeys().equals(own))throw new AssertionError("A drag continues when an enemy leaves during it: "+CommanderUnitHud.selectedKeys());
            CommanderUnitHud.accept(enemy(client,true));
        });
        context.waitTicks(2);
        context.runOnClient(client->{if(foes().size()!=1||!CommanderUnitHud.selectedKeys().equals(own))throw new AssertionError("The enemy returns and the selection stays: "+CommanderUnitHud.boxes()+" "+CommanderUnitHud.selectedKeys());CommanderUnitHud.accept(fixture(client));});
        context.getInput().setCursorPos(1,1);context.waitTicks(2);
    }
    public static void run(ClientGameTestContext context) {
        context.setScreen(()->null);
        context.runOnClient(client->{CommanderUnitHudPicturesTest.answers();CommanderUnitHover.queryObserver=CommanderUnitHudPicturesTest::answer;});
        context.runOnClient(client->{
            client.player.getAbilities().flying=true;
            client.player.onUpdateAbilities();
            client.player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        });
        context.waitTicks(10);
        context.runOnClient(client->{
            var snapshot=fixture(client);
            var b=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
            try {
                Snapshot.CODEC.encode(b,snapshot);
                if(!snapshot.equals(Snapshot.CODEC.decode(b))||b.readableBytes()!=0)throw new AssertionError("Unit HUD codec");
                b.clear();b.writeUtf(snapshot.dimension(),128);b.writeVarInt(dev.hoi.protocol.unit.UnitHud.MAX_ROWS+1);
                try{Snapshot.CODEC.decode(b);throw new AssertionError("Oversized HUD accepted");}catch(IllegalArgumentException expected){}
            }finally{b.release();}
            for(String type:dev.hoi.protocol.unit.UnitHud.TYPES)if(client.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/unit_hud/"+type+".png")).isEmpty())throw new AssertionError("Missing non-NATO unit icon: "+type);
            for(String asset:List.of("army_selected","navy_selected"))if(client.getResourceManager().getResource(net.minecraft.resources.Identifier.parse("hoi:textures/gui/unit_hud/"+asset+".png")).isEmpty())throw new AssertionError("Missing original selection outline: "+asset);
            CommanderUnitHud.accept(snapshot);
        });
        context.waitTicks(3);
        context.runOnClient(client->{
            if(CommanderUnitHud.boxes().size()!=6)throw new AssertionError("HUD must cull behind camera and distant units: "+CommanderUnitHud.boxes());
            var wings=CommanderUnitHud.boxes().stream().filter(box->box.counter().air()).toList();
            if(wings.size()!=2||Math.abs(wings.getFirst().y()-wings.getLast().y())<wings.getFirst().height())throw new AssertionError("Air wings at one base must stack without overlap");
            int x=client.getWindow().getGuiScaledWidth()/2,y=client.getWindow().getGuiScaledHeight()/2;
            if(CommanderUnitHud.boxes().stream().noneMatch(b->b.counter().type().equals("infantry")&&b.contains(x,y)))throw new AssertionError("Crosshair must select the infantry detail tooltip");
        });
        context.takeScreenshot("hoi-unit-hud-counters-and-hover");context.waitTicks(3);
        context.runOnClient(client->{
            var snapshot=concealed(fixture(client));
            var b=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
            try{Snapshot.CODEC.encode(b,snapshot);if(!snapshot.equals(Snapshot.CODEC.decode(b)))throw new AssertionError("Estimated composition codec");}finally{b.release();}
            CommanderUnitHud.accept(snapshot);
        });
        context.waitTicks(3);context.takeScreenshot("hoi-unit-hud-unknown-composition");
        context.getInput().resizeWindow(2560,1440);
        context.runOnClient(client->{client.options.guiScale().set(2);CommanderUnitHud.accept(fixture(client));});
        context.waitTicks(3);context.takeScreenshot("hoi-unit-hud-counters-and-hover-gui2");
        context.runOnClient(client->{
            var source=fixture(client);var stack=source.counters().getFirst();var rows=new ArrayList<>(source.counters());
            rows.add(new Counter("enemy","PRK","infantry",1,stack.x(),stack.y(),stack.z(),.5,.7,0,Status.IDLE).withAllegiance(Allegiance.ENEMY));
            CommanderUnitHud.accept(new Snapshot(source.dimension(),rows));
        });
        context.waitTicks(3);
        context.runOnClient(client->{
            var boxes=CommanderUnitHud.boxes();
            var enemy=boxes.stream().filter(b->b.counter().country().equals("PRK")).toList();
            var own=boxes.stream().filter(b->b.counter().stack().equals("stack")).toList();
            if(enemy.size()!=1||own.size()!=3)throw new AssertionError("Shared province counters: "+boxes);
            var e=enemy.getFirst();
            for(var b:own)if(e.x()<b.x()+b.width()&&b.x()<e.x()+e.width()&&e.y()<b.y()+b.height()&&b.y()<e.y()+e.height())throw new AssertionError("Counters of two countries in one province must not overlap: "+boxes);
            int left=own.stream().mapToInt(CommanderUnitHud.CommanderHudBox::x).min().orElseThrow(),right=own.stream().mapToInt(b->b.x()+b.width()).max().orElseThrow();
            if(e.x()!=right||Math.abs((left+e.x()+e.width())/2-client.getWindow().getGuiScaledWidth()/2)>1)throw new AssertionError("Shared province counters must sit side by side around the province: "+boxes);
        });
        context.takeScreenshot("hoi-unit-hud-shared-province-gui2");
        toggled(context);
        context.runOnClient(client->{
            var rows=fixture(client).counters();
            for(var c:rows) {
                if(CommanderUnitHud.selectable(c,"hoi:atlas_army_test")!=( !c.air()&&!c.navy()))throw new AssertionError("Army selection filter");
                if(CommanderUnitHud.selectable(c,"hoi:atlas_navy_test")!=c.navy())throw new AssertionError("Navy selection filter");
                if(CommanderUnitHud.selectable(c,"hoi:atlas_air_test")!=c.air())throw new AssertionError("Air selection filter");
                if(CommanderUnitHud.selectable(c,"hoi:atlas_construction_test"))throw new AssertionError("Other map selection filter");
            }
            dev.hoi.client.ClientCampaignHud.accept(dev.hoi.protocol.hud.HudPayloads.State.of("KOR",dev.hoi.protocol.country.CountryHud.UNKNOWN));
        });
        context.setScreen(dev.hoi.client.screen.map.MapCursor::new);context.waitTicks(3);
        context.runOnClient(client->CommanderUnitHud.accept(concealed(fixture(client))));context.waitTicks(2);context.takeScreenshot("hoi-unit-hud-unknown-composition-gui2");
        context.runOnClient(client->{
            var boxes=CommanderUnitHud.boxes().stream().filter(box->box.counter().unknown()).toList();var keys=boxes.stream().map(box->box.counter().key()).collect(java.util.stream.Collectors.toSet());
            if(boxes.size()!=3||keys.size()!=3)throw new AssertionError("Every type of an unknown stack keeps its own row: "+boxes);
            for(var box:boxes)if(!CommanderUnitHud.selectAt(box.x()+box.width()/2.0,box.y()+box.height()/2.0)||!CommanderUnitHud.selectedKeys().equals(Set.of(box.counter().key())))throw new AssertionError("A click selects only the unknown row below it: "+CommanderUnitHud.selectedKeys());
            var last=boxes.getLast();CommanderUnitHud.selectArea(boxes.getFirst().x()+1,boxes.getFirst().y()+1,last.x()+1,last.y()+1);
            if(!CommanderUnitHud.selectedKeys().equals(keys))throw new AssertionError("Dragging selects every unknown row: "+CommanderUnitHud.selectedKeys());
            CommanderUnitHud.selectAt(0,0);
        });
        CommanderUnitHudGroupsTest.run(context);CommanderUnitHudOrderTest.run(context);
        context.runOnClient(client->{
            CommanderUnitHud.accept(fixture(client));
        });
        context.waitTicks(2);
        var drag=context.computeOnClient(client->{
            var b=CommanderUnitHud.boxes();
            return new double[]{b.stream().mapToInt(CommanderUnitHud.CommanderHudBox::x).min().orElseThrow()-3,
                    b.stream().mapToInt(CommanderUnitHud.CommanderHudBox::y).min().orElseThrow()-3,
                    b.stream().mapToInt(v->v.x()+v.width()).max().orElseThrow()+3,
                    b.stream().mapToInt(v->v.y()+v.height()).max().orElseThrow()+3};
        });
        context.runOnClient(client->{
            var screen=client.gui.screen();
            screen.mouseClicked(mouse(drag[2],drag[3]),false);
            screen.mouseDragged(mouse(drag[0],drag[1]),drag[0]-drag[2],drag[1]-drag[3]);
        });
        context.waitTicks(2);context.takeScreenshot("hoi-unit-hud-drag-rectangle-gui2");
        context.runOnClient(client->{
            client.gui.screen().mouseReleased(mouse(drag[0],drag[1]));
            if(CommanderUnitHud.selectedKeys().size()!=6)throw new AssertionError("Reverse drag must select every visible intersecting HUD");
            CommanderUnitHud.accept(fixture(client));
            if(CommanderUnitHud.selectedKeys().size()!=6)throw new AssertionError("Snapshot refresh loses multi-selection");
        });
        context.waitTicks(2);context.takeScreenshot("hoi-unit-hud-drag-selected-gui2");
        sight(context,drag);
        context.runOnClient(client->{
            CommanderUnitHud.selectArea(0,0,1,1);
            if(!CommanderUnitHud.selectedKeys().isEmpty())throw new AssertionError("Empty rectangle must clear selection");
            dev.hoi.client.ClientCampaignHud.accept(dev.hoi.protocol.hud.HudPayloads.State.of("PRK",dev.hoi.protocol.country.CountryHud.UNKNOWN));
            CommanderUnitHud.selectArea(drag[0],drag[1],drag[2],drag[3]);
            boolean foreign=!CommanderUnitHud.selectedKeys().isEmpty();
            dev.hoi.client.ClientCampaignHud.accept(dev.hoi.protocol.hud.HudPayloads.State.of("KOR",dev.hoi.protocol.country.CountryHud.UNKNOWN));
            if(foreign)throw new AssertionError("Another country's divisions, fleets and wings are never selectable");
        });
        context.setScreen(()->null);
        for(var allegiance:Allegiance.values()) {
            context.runOnClient(client->{
                var snapshot=fixture(client);
                var colored=new Snapshot(snapshot.dimension(),snapshot.counters().stream().map(c->c.withAllegiance(allegiance)).toList());
                var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
                try {
                    Snapshot.CODEC.encode(buffer,colored);
                    if(!colored.equals(Snapshot.CODEC.decode(buffer))||buffer.readableBytes()!=0)throw new AssertionError("Allegiance codec");
                } finally {buffer.release();}
                CommanderUnitHud.accept(colored);
            });
            context.waitTicks(2);context.takeScreenshot("hoi-unit-hud-allegiance-"+allegiance.name().toLowerCase(Locale.ROOT));
        }
        context.runOnClient(client->CommanderUnitHud.accept(fixture(client)));
        context.waitTicks(2);
        for(String type:List.of("infantry","navy_heavy_cruiser","air_fighter")) {
            context.runOnClient(client->{
                var box=CommanderUnitHud.boxes().stream().filter(b->b.counter().type().equals(type)).findFirst().orElseThrow();
                if(!dev.hoi.client.input.InputMapInfo.clickAt(client,box.x()+box.width()/2.0,box.y()+box.height()/2.0,client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight()))throw new AssertionError("Left click did not select "+type);
                if(!CommanderUnitHud.selected().equals(box.counter().key()))throw new AssertionError("Wrong counter selected");
                CommanderUnitHud.accept(fixture(client));
                if(!CommanderUnitHud.selected().equals(box.counter().key()))throw new AssertionError("Refresh lost selection");
            });
            context.waitTicks(2);context.takeScreenshot("hoi-unit-hud-selected-"+type);
        }
        context.runOnClient(client->{
            if(CommanderUnitHud.selectAt(0,0)||!CommanderUnitHud.selected().isEmpty())throw new AssertionError("Blank map must clear selection");
        });
        var failures=new ArrayList<String>();
        for (int[] viewport : new int[][]{{1920,1080,2},{2560,1080,2},{1080,1440,2},{1920,1080,3},{1280,720,2},{2560,1369,2},{2560,1440,2}}) {
            String name=viewport[0]+"x"+viewport[1]+"-gui"+viewport[2];
            context.runOnClient(client->client.options.guiScale().set(viewport[2]));
            context.getInput().resizeWindow(viewport[0],viewport[1]);
            context.waitTicks(3);
            context.runOnClient(client->CommanderUnitHud.accept(fixture(client)));
            context.waitTicks(3);
            context.runOnClient(client->{
                var units=new dev.hoi.client.ui.UiUnits(client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());
                if(CommanderUnitHud.boxes().size()!=6)throw new AssertionError("Responsive HUD lost counters");
                for(var box:CommanderUnitHud.boxes()) {
                    boolean navy=box.counter().navy();
                    if(box.width()!=units.size((navy?37:33)*1.75)||box.height()!=units.size((navy?18:14)*1.75))failures.add(name+": "+box.counter().key()+" box is "+box.width()+"x"+box.height());
                    if(!box.contains(box.x()+box.width()-1,box.y()+box.height()-1)||box.contains(box.x()+box.width(),box.y()))throw new AssertionError("Responsive hover bounds");
                    if(!CommanderUnitHud.selectAt(box.x()+box.width()/2.0,box.y()+box.height()/2.0)||!CommanderUnitHud.selected().equals(box.counter().key()))throw new AssertionError("Responsive selection bounds");
                }
                if(client.options.guiScale().get()!=viewport[2])throw new AssertionError("HUD changed the user's GUI scale");
            });
            context.takeScreenshot("hoi-unit-hud-responsive-"+name);
            failures.addAll(CommanderUnitHudNumbersTest.run(context,name,viewport[1]==1369));
            failures.addAll(CommanderUnitHudPicturesTest.run(context,name,viewport[1]>=1369&&viewport[0]==2560));
        }
        if(!failures.isEmpty())throw new AssertionError("Unit HUD size, numbers, pictures or pointer bounds:\n"+String.join("\n",failures));
        context.getInput().resizeWindow(1600,1000);
        context.runOnClient(client->{client.options.guiScale().set(2);CommanderUnitHud.accept(fixture(client));});
        context.setScreen(()->new CommanderTestSidebar(true));context.waitTicks(3);
        context.runOnClient(client->{if(!CommanderUnitHud.boxes().isEmpty())throw new AssertionError("CommanderTestSidebar must cover counters");});
        context.setScreen(()->new CommanderTestSidebar(false));context.waitTicks(3);
        context.runOnClient(client->{if(CommanderUnitHud.boxes().size()!=6)throw new AssertionError("World area retains counters behind sidebar");});
        context.setScreen(()->null);
        context.getInput().resizeWindow(854,480);context.waitTicks(3);
        context.runOnClient(client->CommanderUnitHud.accept(fixture(client)));context.waitTicks(3);
        context.runOnClient(client->{if(CommanderUnitHud.boxes().size()!=6)throw new AssertionError("Compact viewport counters");});
        context.takeScreenshot("hoi-unit-hud-compact");context.waitTicks(3);
        var delayedSelection=context.computeOnClient(client->{
            var snapshot=fixture(client);CommanderUnitHud.accept(snapshot);CommanderUnitHud.replaceKeys(List.of(snapshot.counters().getFirst().key()));
            var selected=CommanderUnitHud.selectedKeys();for(int i=0;i<40;i++)CommanderUnitHud.tick();return selected;
        });
        context.waitTicks(2);
        context.runOnClient(client->{
            if(CommanderUnitHud.boxes().size()!=6||!CommanderUnitHud.selectedKeys().equals(delayedSelection))throw new AssertionError("A delayed snapshot keeps the last counters and the exact selection while the campaign HUD is visible");
            dev.hoi.client.ClientCampaignHud.accept(dev.hoi.protocol.hud.HudPayloads.State.HIDDEN);for(int i=0;i<40;i++)CommanderUnitHud.tick();
        });
        context.waitTicks(2);
        context.runOnClient(client->{
            if(!CommanderUnitHud.boxes().isEmpty()||!CommanderUnitHud.selectedKeys().equals(delayedSelection))throw new AssertionError("Without a campaign HUD a delayed snapshot must hide stale counters and preserve the exact selection");
            dev.hoi.client.ClientCampaignHud.accept(dev.hoi.protocol.hud.HudPayloads.State.of("KOR",dev.hoi.protocol.country.CountryHud.UNKNOWN));
            CommanderUnitHud.accept(fixture(client));if(!CommanderUnitHud.selectedKeys().equals(delayedSelection))throw new AssertionError("A delayed authoritative refresh must retain the surviving selection");
            CommanderUnitHud.accept(new Snapshot("hoi:elsewhere",List.of()));
            if(!CommanderUnitHud.boxes().isEmpty()||!CommanderUnitHud.selectedKeys().isEmpty())throw new AssertionError("Dimension change must clear both private HUD and selection");
            CommanderUnitHud.reset();CommanderUnitHover.reset();CommanderUnitHover.queryObserver=null;
        });
        context.getInput().resizeWindow(1600,1000);context.waitTicks(3);
    }
    private static void toggled(ClientGameTestContext context) {
        try {
            context.runOnClient(client->{
                var source=fixture(client);var stack=source.counters().getFirst();var wing=source.counters().stream().filter(Counter::air).findFirst().orElseThrow();var rows=new ArrayList<>(source.counters());
                rows.add(new Counter("enemy","PRK","infantry",1,stack.x(),stack.y(),stack.z(),.5,.7,0,Status.IDLE).withAllegiance(Allegiance.ENEMY));
                rows.add(new Counter("ally","JAP","air_fighter",80,wing.x(),wing.y(),wing.z(),1,1,0,Status.IDLE).withAllegiance(Allegiance.ALLIED));
                CommanderUnitHud.accept(new Snapshot(source.dimension(),rows));CountryDisplays.accept(new CountryDisplay.Table(List.of(new CountryDisplay.Entry("KOR","대한민국","KOR",0xff0000),new CountryDisplay.Entry("PRK","북한","PRK",0x0000ff))));
                ClientCampaignHud.accept(HudPayloads.State.HIDDEN);MapModeToggle.PLAYERS_ONLY.flip();
            });
            context.waitTicks(3);context.runOnClient(client->{countries(Map.of("KOR",6L,"PRK",1L,"JAP",1L),"Without a country the player filter hides nothing");ClientCampaignHud.accept(HudPayloads.State.of("KOR",CountryHud.UNKNOWN));});
            context.waitTicks(3);context.runOnClient(client->countries(Map.of("KOR",6L,"JAP",1L),"The player filter keeps the own divisions and fleets and every air wing"));
            context.takeScreenshot("hoi-unit-hud-players-only-gui2");
            context.runOnClient(client->{MapModeToggle.PLAYERS_ONLY.flip();MapModeToggle.COUNTRY_COLORS.flip();});context.waitTicks(3);
            var image=CommanderUnitHudNumbersTest.read(context.takeScreenshot("hoi-unit-hud-country-colors-gui2"));
            context.runOnClient(client->{
                countries(Map.of("KOR",6L,"PRK",1L,"JAP",1L),"Switching the filter off shows every counter again");
                for(var box:CommanderUnitHud.boxes()) {
                    String country=box.counter().country();int shift=country.equals("PRK")?0:16,share=0;
                    for(int y=box.y()*2;y<(box.y()+box.height())*2;y++)for(int x=box.x()*2;x<(box.x()+box.width())*2;x++){int pixel=image.getRGB(x,y),main=pixel>>shift&255;if(main>40&&(pixel>>8&255)*3<main&&(pixel>>16-shift&255)*3<main)share++;}
                    if(share<box.width()*box.height()*4/10!=country.equals("JAP"))throw new AssertionError("A counter takes the map colour of its country: "+country+" "+box.counter().key()+" "+share+"/"+box.width()*box.height()*4);
                }
            });
        } finally {context.runOnClient(client->{for(var toggle:List.of(MapModeToggle.PLAYERS_ONLY,MapModeToggle.COUNTRY_COLORS))if(toggle.on())toggle.flip();CountryDisplays.clear();ClientCampaignHud.accept(HudPayloads.State.HIDDEN);CommanderUnitHud.accept(fixture(client));});context.waitTicks(3);}
    }
    private static void countries(Map<String,Long> expected,String message) {
        var found=CommanderUnitHud.boxes().stream().collect(java.util.stream.Collectors.groupingBy(box->box.counter().country(),java.util.stream.Collectors.counting()));if(!found.equals(expected))throw new AssertionError(message+": "+found);
    }
    private static net.minecraft.client.input.MouseButtonEvent mouse(double x,double y) {
        return new net.minecraft.client.input.MouseButtonEvent(x,y,new net.minecraft.client.input.MouseButtonInfo(com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT,0));
    }
    private static final class CommanderTestSidebar extends Screen implements InputSidebarMovement.InputMovementScreen {
        private final boolean covered;
        CommanderTestSidebar(boolean covered){super(Component.literal("HUD 영역 검사"));this.covered=covered;}
        @Override public boolean allowsMovement(){return true;}
        @Override public int unitHudLeft(){return covered?width:80;}
        @Override public boolean isPauseScreen(){return false;}
        @Override public boolean isInGameUi(){return true;}
    }
}
