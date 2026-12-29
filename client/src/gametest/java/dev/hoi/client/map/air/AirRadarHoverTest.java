package dev.hoi.client.map.air;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.MapModeToggle;
import dev.hoi.client.map.scene.SceneRenderer;
import dev.hoi.client.screen.diplomacy.DiplomacySourceViews;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.client.ui.hud.HudMenuBar;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.map.MapAtlasVisibility;
import dev.hoi.protocol.map.MapRadarPayloads.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

public final class AirRadarHoverTest {
    private static final String TEXT="§e레이더 기지§r 레벨: §c2§r/§e3§r\n소유국: §e대한민국§r\n§e지역 포함도:§r\n  한반도 남부 내 §e60%§r\n§aCtrl§r을 눌러 이 툴팁을 §c숨깁니다§r.";
    private static final String DELAYED="레이더는 인근 주에 있는 적 부대의 정보를 얻게 해줍니다.\n주의 레이더 레벨이 높아질수록 레이더의 유효 범위가 증가합니다.\n또한 레이더는 주에 향상된 적 공군 탐지력을 제공하며, 아군 항공기가 교전하기에 더 좋은 기회를 만들어줍니다.\n게다가 레이더는 바다에서 적 함대 탐지력도 증가시킵니다.";
    private static final Station OWN=new Station(1041,48.5f,252,48.5f,54,42,20,true),ALLY=new Station(870,60,252,48,60,50,8,false);
    private static final List<Hover> asked=new ArrayList<>();
    private AirRadarHoverTest() {}
    public static void run(ClientGameTestContext game,Consumer<String> command) {
        for(String line:List.of("gamerule minecraft:send_command_feedback false","gamemode spectator @a","time set noon","weather clear","tp @a 48 300 48 0 90"))command.accept(line);
        game.waitTicks(30);command.accept("fill 0 249 0 96 249 96 minecraft:stone strict");game.waitTicks(5);
        try {
            for(int[] size:List.of(new int[]{1920,1080},new int[]{2560,1440})) {
                game.getInput().resizeWindow(size[0],size[1]);
                game.runOnClient(client->{
                    client.options.guiScale().set(2);client.options.fov().set(60);if(client.gui.hud.isHidden())client.gui.hud.toggle();
                    ClientCampaignHud.accept(HudPayloads.State.of("KOR",DiplomacySourceViews.hud()));ranges(false);SceneRenderer.clear();AirRadarHover.reset();AirRadarHover.queryObserver=asked::add;asked.clear();
                    AirRadarHover.accept(new Stations(dimension(client),List.of(OWN,ALLY)));
                });
                game.setScreen(MapCursor::new);hover(game,size,OWN);
                state(game,1041,"The icon under the pointer is hovered");
                check(asked.equals(List.of(new Hover(1041))),"One request for one icon: "+asked);
                tooltip(game,"","No tooltip before the answer");
                game.runOnClient(client->AirRadarHover.accept(new Tooltip(870,"다른 레이더","")));tooltip(game,"","An answer for another radar is ignored");
                game.runOnClient(client->AirRadarHover.accept(new Tooltip(1041,TEXT,DELAYED)));game.waitTicks(2);tooltip(game,TEXT,"The summary comes first");
                game.waitTicks(26);tooltip(game,TEXT+"\n\n"+DELAYED,"The description follows after one second");
                String suffix=size[0]+"x"+size[1]+"-gui2";game.takeScreenshot("hoi-radar-hover-"+suffix);
                game.runOnClient(client->{
                    var frame=ring(client);check(frame.fill().isEmpty()&&frame.outline().size()==1&&frame.outline().getFirst().color()==0xff0aa000&&frame.outline().getFirst().radar()==1041,"One green radar ring without a filled ground: "+frame.outline().size());
                });
                game.getInput().holdControl();game.waitTicks(3);tooltip(game,"","Ctrl hides the tooltip");state(game,1041,"Ctrl keeps the range");
                var first=read(game.takeScreenshot("hoi-radar-hover-ctrl-"+suffix));game.waitTicks(12);var second=read(game.takeScreenshot("hoi-radar-hover-turned-"+suffix));game.getInput().releaseControl();
                hover(game,size,ALLY);state(game,870,"The next icon takes over");check(asked.getLast().equals(new Hover(870)),"The next icon is asked for: "+asked);
                game.runOnClient(client->AirRadarHover.accept(new Tooltip(1041,TEXT,DELAYED)));tooltip(game,"","A late answer is ignored");
                game.getInput().setCursorPos(size[0]/4.0,size[1]*3/4.0);game.waitTicks(4);state(game,0,"Leaving the icons ends the hover");
                int before=asked.size();check(asked.getLast().equals(new Hover(0)),"Leaving is reported: "+asked);game.waitTicks(25);check(asked.size()==before,"Nothing is asked without an icon: "+asked);
                game.runOnClient(client->check(ring(client).outline().isEmpty(),"The ring leaves with the hover"));
                var bare=read(game.takeScreenshot("hoi-radar-hover-none-"+suffix));painted(game,first,bare);turned(game,first,second,bare);
                game.runOnClient(client->ranges(true));game.waitTicks(3);rings(game,Map.of(1041,0xff0aa000,870,0xff00a5ff),"The toggle shows every friendly range without a pointer");game.takeScreenshot("hoi-radar-ranges-"+suffix);
                hover(game,size,ALLY);rings(game,Map.of(1041,0xff0aa000,870,0xffffff00),"The pointed range turns yellow");game.takeScreenshot("hoi-radar-ranges-pointed-"+suffix);
                game.runOnClient(client->ranges(false));game.waitTicks(3);rings(game,Map.of(870,0xff0aa000),"Without the toggle only the pointed range stays, in green");
                hover(game,size,OWN);state(game,1041,"Hovered again");
                game.runOnClient(client->AirRadarHover.accept(new Stations("hoi:atlas_supply_0",List.of(OWN,ALLY))));game.waitTicks(4);state(game,0,"Radars of another map are not shown");
                game.runOnClient(client->AirRadarHover.accept(new Stations(dimension(client),List.of(new Station(1041,48.5f,(float)(300-MapAtlasVisibility.BOUNDARY_RANGE-1),48.5f,54,42,20,true)))));game.waitTicks(4);state(game,0,"An icon the server does not show cannot be hovered");
                game.runOnClient(client->AirRadarHover.accept(new Stations(dimension(client),List.of(OWN))));game.waitTicks(4);state(game,1041,"The icon is back");
                game.runOnClient(client->client.gui.hud.toggle());game.waitTicks(4);state(game,0,"Hidden with the HUD");game.runOnClient(client->client.gui.hud.toggle());
                var bar=game.computeOnClient(client->{var camera=client.gameRenderer.mainCamera();return camera.position().add(new Vec3(camera.getViewRotationProjectionMatrix(new org.joml.Matrix4f()).invert().transformProject(0,.97f,.5f,new org.joml.Vector3f()).normalize(40)));});
                game.runOnClient(client->AirRadarHover.accept(new Stations(dimension(client),List.of(new Station(1041,(float)bar.x,(float)bar.y,(float)bar.z,54,42,20,true)))));
                var top=at(game,size,bar);check(top[1]/2<game.computeOnClient(client->HudMenuBar.height(client.getWindow().getGuiScaledWidth())),"The icon stands behind the menu bar: "+top[1]);
                game.getInput().setCursorPos(top[0],top[1]);game.waitTicks(4);state(game,0,"The menu bar covers the map");
                game.runOnClient(client->AirRadarHover.accept(new Stations(dimension(client),List.of(OWN))));game.setScreen(()->null);game.waitTicks(4);state(game,1041,"The crosshair hovers without a cursor");
                game.runOnClient(client->AirRadarHover.reset());game.waitTicks(4);state(game,0,"A reset forgets every radar");
                game.runOnClient(client->check(ring(client).outline().isEmpty()&&AirRadarHover.circles(dimension(client)).isEmpty(),"Nothing is drawn after a reset"));
            }
        } finally {game.getInput().releaseControl();game.runOnClient(client->{AirRadarHover.queryObserver=null;ranges(false);AirRadarHover.reset();SceneRenderer.clear();ClientCampaignHud.accept(HudPayloads.State.HIDDEN);});game.setScreen(()->null);}
    }
    private static String dimension(Minecraft client){return client.level.dimension().identifier().toString();}
    private static AirRangeOverlay.Frame ring(Minecraft client){return AirRangeOverlay.extract(client.level,List.of(),AirRadarHover.circles(dimension(client)));}
    private static void ranges(boolean on){if(MapModeToggle.RADAR_RANGES.on()!=on)MapModeToggle.RADAR_RANGES.flip();}
    private static void rings(ClientGameTestContext game,Map<Integer,Integer> expected,String message){var found=game.computeOnClient(client->ring(client).outline().stream().collect(Collectors.toMap(outline->outline.radar(),outline->outline.color())));check(found.equals(expected),message+": "+found);}
    private static double[] at(ClientGameTestContext game,int[] size,Vec3 point) {
        return game.computeOnClient(client->{
            var camera=client.gameRenderer.mainCamera();var spot=camera.getViewRotationProjectionMatrix(new org.joml.Matrix4f()).transformProject(point.subtract(camera.position()).toVector3f());
            return new double[]{(spot.x+1)/2*size[0],(1-spot.y)/2*size[1]};
        });
    }
    private static void hover(ClientGameTestContext game,int[] size,Station station){var spot=at(game,size,new Vec3(station.x(),station.y(),station.z()));game.getInput().setCursorPos(spot[0],spot[1]);game.waitTicks(4);}
    private static void state(ClientGameTestContext game,int expected,String message){int found=game.computeOnClient(client->AirRadarHover.hovered());check(found==expected,message+": "+found+" "+asked+" "+game.computeOnClient(client->client.gui.screen()+" "+client.player.position()+" "+client.mouseHandler.xpos()+","+client.mouseHandler.ypos()+" hidden "+client.gui.hud.isHidden()));}
    private static void tooltip(ClientGameTestContext game,String expected,String message){String found=game.computeOnClient(client->AirRadarHover.tooltip());check(found.equals(expected),message+": "+found);}
    private static void check(boolean passed,String message){if(!passed)throw new AssertionError(message);}
    private static BufferedImage read(Path path){try{return javax.imageio.ImageIO.read(path.toFile());}catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}}
    private static boolean green(BufferedImage shown,BufferedImage bare,int x,int y){int after=shown.getRGB(x,y),before=bare.getRGB(x,y);return (after>>8&255)-(after>>16&255)>(before>>8&255)-(before>>16&255)+20;}
    private static double[] circle(ClientGameTestContext game,BufferedImage image) {
        int[] size={image.getWidth(),image.getHeight()};var centre=at(game,size,new Vec3(OWN.centerX(),250,OWN.centerZ()));var edge=at(game,size,new Vec3(OWN.centerX()+OWN.radius(),250,OWN.centerZ()));
        return new double[]{centre[0],centre[1],Math.hypot(edge[0]-centre[0],edge[1]-centre[1])};
    }
    private static void painted(ClientGameTestContext game,BufferedImage shown,BufferedImage bare) {
        var circle=circle(game,bare);int edge=0,rim=0,green=0;
        for(int step=0;step<3600;step++) {
            double angle=step*Math.TAU/3600;boolean lit=false;
            for(double reach=.955;reach<1;reach+=.004) {
                int x=(int)(circle[0]+Math.cos(angle)*circle[2]*reach),y=(int)(circle[1]+Math.sin(angle)*circle[2]*reach);if(x<0||y<0||x>=bare.getWidth()||y>=bare.getHeight())continue;
                lit|=green(shown,bare,x,y);
            }
            edge++;if(lit)rim++;
        }
        for(int y=0;y<bare.getHeight();y++)for(int x=0;x<bare.getWidth();x++)if(Math.hypot(x-circle[0],y-circle[1])>circle[2]*1.02&&green(shown,bare,x,y))green++;
        System.out.println("[radar] rim "+rim+"/"+edge+" outside "+green);
        check(rim>edge*.4&&rim<edge*.95,"The outer ring is dashed and green around the state centre: "+rim+"/"+edge);
        check(green<bare.getWidth()*bare.getHeight()/2000,"Nothing is drawn outside the range: "+green);
    }
    private static void turned(ClientGameTestContext game,BufferedImage first,BufferedImage second,BufferedImage bare) {
        var circle=circle(game,bare);int moved=0,area=0;
        for(int y=0;y<bare.getHeight();y++)for(int x=0;x<bare.getWidth();x++)if(Math.hypot(x-circle[0],y-circle[1])<circle[2]){area++;if(green(first,bare,x,y)!=green(second,bare,x,y))moved++;}
        System.out.println("[radar] turned "+moved+"/"+area);
        check(moved>area/20,"The sweep keeps turning: "+moved+"/"+area);
    }
}
