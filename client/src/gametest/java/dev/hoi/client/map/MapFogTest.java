package dev.hoi.client.map;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.client.map.scene.SceneArrowMesh;
import dev.hoi.client.map.scene.SceneRenderer;
import dev.hoi.protocol.commander.CommanderHudPayloads;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.map.MapAtlasScene.Material;
import dev.hoi.protocol.map.MapFogPayloads.*;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.IntBinaryOperator;
import java.util.function.ToDoubleFunction;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class MapFogTest {
    private static final String ATLAS="hoi:atlas_army_test";
    private static final int WIDTH=472,DEPTH=416,X=148,Z=156,FLOOR=66;
    private static final int[][] LANDS={{1,-11,-2,-10,10},{2,-2,3,-10,0},{3,3,6,-10,0},{4,-2,6,0,10},{5,-16,-11,-10,10}};
    private static final List<Integer> RELIEFS=List.of(0,1,2,0,0);
    private static final List<Change> SIGHT=List.of(new Change(1,0,2),new Change(2,0,2),new Change(3,0,2),new Change(4,100,2),new Change(5,0,3));
    private static final double[][] THINGS={{-9,-5,.06},{-13,-5,1},{-9,2,2.5}};
    private record Point(double x,double y,double z,Thing thing) {}
    private enum Thing {LAND,SEA,MODEL,ICON}
    private record Mark(String name,double left,double near,double right,double far,double height,ToDoubleFunction<double[]> strength,double through) {}
    private static final ToDoubleFunction<double[]> DARK=color->100-Math.max(color[0],Math.max(color[1],color[2])),GREY=color->Math.min(100-Math.max(color[0],color[2]),40+color[2]-color[1]),RED=color->color[0]-Math.max(color[1],color[2]),BLUE=color->color[2]-Math.max(color[0],color[1]),BRIGHT=color->Math.min(color[0],Math.min(color[1],color[2]))-60;
    private static final List<Mark> MARKS=List.of(new Mark("a border on a cliff",-2.4,-7.9,-1.6,-7.2,1.03,GREY,0),new Mark("a border on a higher cliff",2.6,-7.6,3.4,-6.8,2.03,DARK,0),new Mark("a border over the coast",5.6,-7.6,6.4,-6.4,2.03,DARK,0),new Mark("a border down a cliff",-2.3,-.3,-1.7,.3,1.03,DARK,0),
            new Mark("a strait",-5,-4.4,1,-3.6,1.06,RED,0),new Mark("the name of a town",-4,-7.2,-.4,-4.9,2.5,BRIGHT,0),new Mark("an icon",1.8,-5.5,3.8,-3.5,3.5,BRIGHT,0),
            new Mark("stripes on a cliff",1.2,-3,3,-.5,1.03,BLUE,0),new Mark("stripes on a higher cliff",3,-3,6,-.5,2.03,BLUE,0),new Mark("a movement arrow",-5,-3.4,1,-1.4,1.1,BRIGHT,.26));
    private MapFogTest() {}
    public static void run(ClientGameTestContext game,MenuView menu) {
        game.getInput().resizeWindow(1280,720);
        Object[] before=game.computeOnClient(client->new Object[]{client.options.fov().get(),client.options.fovEffectScale().get(),client.gui.hud.isHidden(),client.options.improvedTransparency().get()});
        try(var world=game.worldBuilder().create()) {
            Consumer<String> command=world.getServer()::runCommand;for(String line:List.of("gamerule minecraft:send_command_feedback false","gamerule minecraft:advance_time false","time set noon","weather clear","gamemode spectator @a"))command.accept(line);
            game.setScreen(()->null);game.runOnClient(client->{client.options.fovEffectScale().set(0.0);client.options.improvedTransparency().set(false);if(!client.gui.hud.isHidden())client.gui.hud.toggle();ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));night(false);fog(true);});
            look(game,command,ATLAS,74.38,180,90,70);world.getConnection().waitForClientboundPackets();world.getConnection().waitForChunksRender();
            for(String line:List.of("fill 132 65 146 163 65 165 minecraft:green_concrete","fill 146 66 146 150 66 155 minecraft:green_concrete","fill 151 66 146 153 67 155 minecraft:green_concrete"))command.accept("execute in "+ATLAS+" run "+line);
            for(double[] thing:THINGS)command.accept("execute in "+ATLAS+" run summon minecraft:block_display "+(X+thing[0])+" "+FLOOR+" "+(Z+thing[1])+" {block_state:\"minecraft:green_concrete\",brightness:{block:15,sky:15},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[2f,"+thing[2]+"f,2f]}}");
            world.getConnection().waitForClientboundPackets();world.getConnection().waitForChunksRender();game.waitTicks(30);
            var plain=shot(game,"plain");var ground=ground();
            game.runOnClient(client->{MapFogRender.accept(ground);check(!MapFogRender.shown(client.level),"Nothing is drawn before the server says what is seen");MapFogRender.accept(new Sight(SIGHT));});
            compare(game,"day",SIGHT);
            game.runOnClient(client->fog(false));game.waitTicks(2);same(plain,shot(game,"off"),"The switched-off fog leaves the map as it was");
            game.runOnClient(client->{fog(true);ClientCampaignHud.accept(HudPayloads.State.HIDDEN);});game.waitTicks(2);same(plain,shot(game,"without-country"),"Without a country there is no fog");
            game.runOnClient(client->{ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));night(true);});game.waitFor(client->MapNight.amount()==1);compare(game,"night",SIGHT);
            game.runOnClient(client->{night(false);client.options.improvedTransparency().set(true);});game.waitFor(client->MapNight.amount()==0);game.waitTicks(10);compare(game,"transparency",SIGHT);
            var seen=List.of(new Change(1,255,2),new Change(5,90,2));
            game.runOnClient(client->{client.options.improvedTransparency().set(false);MapFogRender.accept(new Sight(seen));});game.getInput().resizeWindow(1600,900);game.waitTicks(10);
            var now=List.of(seen.get(0),SIGHT.get(1),SIGHT.get(2),SIGHT.get(3),seen.get(1));compare(game,"seen",now);
            look(game,command,ATLAS,90.38,130,80,30);game.waitTicks(10);compare(game,"high",now);
            var reload=new AtomicReference<CompletableFuture<Void>>();game.runOnClient(client->{MapFogRender.show(null);check(!MapFogRender.shown(client.level),"Without the pictures there is no fog");reload.set(client.reloadResourcePacks());});
            game.waitFor(client->reload.get().isDone()&&client.gui.overlay()==null,2400);reload.get().join();world.getConnection().waitForChunksRender();game.waitTicks(30);compare(game,"reloaded",now);
            command.accept("execute in "+ATLAS+" run summon minecraft:text_display "+(X-2.2)+" "+(FLOOR+2.5)+" "+(Z-6)+" {billboard:\"center\",background:0,brightness:{block:15,sky:15},text:{text:\"평양\",color:\"#FFFFFF\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[3f,3f,3f]}}");
            command.accept("execute in "+ATLAS+" run summon minecraft:item_display "+(X+2.8)+" "+(FLOOR+3.5)+" "+(Z-4.5)+" {billboard:\"center\",item_display:\"fixed\",brightness:{block:15,sky:15},item:{id:\"minecraft:paper\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[1.6f,1.6f,1.6f]}}");
            game.runOnClient(client->{
                MapFogRender.accept(new Sight(List.of(new Change(1,0,2),new Change(4,0,2),new Change(5,0,2))));
                SceneRenderer.receive(page(List.of(box(-2.15,1.024,-9.5,.3,.008,9,Material.GRAY,0),box(2.85,2.024,-9.5,.3,.008,9,Material.BLACK,0),box(5.85,2.024,-9.5,.3,.008,9,Material.BLACK,0),box(-2.15,.024,-.15,.3,1.008,.3,Material.BLACK,0),
                        box(-5,1.03,-4.2,6,.025,.4,Material.RED,0),box(1.2,1.02,-3,1.8,.008,2.5,Material.STRIPES,0xFF0000FF),box(3,2.02,-3,3,.008,2.5,Material.STRIPES,0xFF0000FF))));
                SceneRenderer.receivePlans("KOR",page(List.of()),List.of(new CommanderHudPayloads.MovementQuad(X-5,FLOOR+1.1f,Z-1.4f,2,6,(float)Math.PI/2,0,0,1,1)));
            });
            look(game,command,ATLAS,74.38,180,90,90);world.getConnection().waitForClientboundPackets();game.waitTicks(20);above(game,"above");
            game.runOnClient(client->client.options.improvedTransparency().set(true));game.waitTicks(10);above(game,"above-transparency");
            game.runOnClient(client->client.options.improvedTransparency().set(false));look(game,command,ATLAS,90.38,130,80,30);game.waitTicks(10);above(game,"above-high");
            for(var other:List.of("hoi:atlas_air_test","minecraft:overworld","hoi:atlas_navy_test")){look(game,command,other,90.38,130,80,30);game.runOnClient(client->check(MapFogRender.shown(client.level)==other.contains("navy"),"The fog belongs to the maps of the original, not to "+other));}
        } finally {
            game.runOnClient(client->{night(false);fog(true);SceneRenderer.clear();ClientCampaignHud.accept(HudPayloads.State.HIDDEN);client.options.fov().set((Integer)before[0]);client.options.fovEffectScale().set((Double)before[1]);client.options.improvedTransparency().set((Boolean)before[3]);if(client.gui.hud.isHidden()!=(Boolean)before[2])client.gui.hud.toggle();});
            game.getInput().resizeWindow(1280,720);
        }
        game.runOnClient(client->check(client.level==null&&MapFogRender.sight==null,"What was seen is forgotten when the world closes"));
    }
    private static Ground ground() {
        var cells=new int[WIDTH*DEPTH];for(int[] land:LANDS)for(int z=Z+land[3];z<Z+land[4];z++)Arrays.fill(cells,z*WIDTH+X+land[1],z*WIDTH+X+land[2],land[0]);
        var runs=new ArrayList<Run>();for(int cell=0,start=0;cell<=cells.length;cell++)if(cell==cells.length||cells[cell]!=cells[start]){runs.add(new Run(cells[start],cell-start));start=cell;}
        return new Ground(WIDTH,DEPTH,FLOOR,RELIEFS,runs);
    }
    private static double top(double x,double z) {
        for(double[] thing:THINGS)if(x>=X+thing[0]&&x<X+thing[0]+2&&z>=Z+thing[1]&&z<Z+thing[1]+2)return FLOOR+thing[2];
        for(int[] land:LANDS)if(x>=X+land[1]&&x<X+land[2]&&z>=Z+land[3]&&z<Z+land[4])return FLOOR+RELIEFS.get(land[0]-1);
        return FLOOR;
    }
    private static List<Point> points(Vec3 camera) {
        var points=new ArrayList<Point>();
        for(double x=X-15.65;x<X+15;x+=.9)for(double z=Z-9.65;z<Z+9.6;z+=.9) {
            double y=top(x,z);boolean open=true;
            for(double side:new double[]{-.1,.1})open&=top(x+side,z)==y&&top(x,z+side)==y;
            for(double part=.005;open&&part<1;part+=.005)open=top(camera.x+(x-camera.x)*part,camera.z+(z-camera.z)*part)<=camera.y+(y-camera.y)*part+.001;
            if(open)points.add(new Point(x,y,z,y==FLOOR+2.5?Thing.ICON:y==FLOOR+.06||y==FLOOR+1&&x<X-10?Thing.MODEL:x>=X+6?Thing.SEA:Thing.LAND));
        }
        return points;
    }
    private static void compare(ClientGameTestContext game,String name,List<Change> sight) {
        game.runOnClient(client->fog(false));game.waitTicks(2);var bare=shot(game,name+"-bare");
        game.runOnClient(client->{fog(true);check(MapFogRender.shown(client.level),"The fog is drawn: "+name);});game.waitTicks(2);
        float from=MapFogRender.seconds();var foggy=shot(game,name);float to=MapFogRender.seconds();
        var data=new MapFogSight(ground());data.accept(new Sight(sight));int[] colors=data.colors();BufferedImage land=picture(game,"land"),noise=picture(game,"noise");
        game.runOnClient(client->{
            var camera=client.gameRenderer.mainCamera();var projection=camera.getViewRotationProjectionMatrix(new Matrix4f());double height=(camera.position().y-FLOOR+2)*4,best=Double.MAX_VALUE;String worst="";int foggiest=0,all=0;
            var points=points(camera.position());var places=new ArrayList<int[]>();var hazes=points.stream().map(point->haze(client.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData,point.x()-camera.position().x,point.y()-camera.position().y,point.z()-camera.position().z)).toList();
            for(var point:points){var at=SceneArrowMesh.screen(projection,camera.position(),camera.forwardVector(),point.x(),point.y(),point.z(),foggy.getWidth(),foggy.getHeight());places.add(at==null||at[0]<2||at[1]<2||at[0]>foggy.getWidth()-3||at[1]>foggy.getHeight()-3?null:new int[]{(int)at[0],(int)at[1]});}
            for(double time=from;time<=to+.005;time+=.01) {
                double off=0;String where="";int covered=0,counted=0;
                for(int i=0;i<points.size();i++) {
                    var place=places.get(i);if(place==null)continue;var point=points.get(i);counted++;
                    var clear=rgb(bare.getRGB(place[0],place[1]));var wanted=wanted(point,clear,colors,land,noise,height,time,MapNight.amount(),hazes.get(i));var seen=rgb(foggy.getRGB(place[0],place[1]));
                    if(Math.abs(wanted[0]-clear[0])>10)covered++;
                    for(int part=0;part<3;part++)if(Math.abs(seen[part]-wanted[part])>off){off=Math.abs(seen[part]-wanted[part]);where=point+" at "+place[0]+","+place[1]+" shows "+Arrays.toString(seen)+", not "+Arrays.toString(wanted)+", bare "+Arrays.toString(clear);}
                }
                if(off<best){best=off;worst=where;foggiest=covered;all=counted;}
            }
            System.out.println("[fog] "+name+" worst "+best+" "+worst+"; "+foggiest+" of "+all+" points under fog");
            check(best<=3,"The fog of "+name+" follows the original formulas: "+best+" "+worst);check(foggiest>=30,"Enough of the ground lies under fog: "+foggiest+" of "+all);
        });
    }
    private static MapAtlasScene.Page page(List<MapAtlasScene.Box> boxes){return new MapAtlasScene.Page(UUID.randomUUID(),ATLAS,0,1,boxes);}
    private static MapAtlasScene.Box box(double x,double y,double z,double width,double height,double depth,Material material,int color){return new MapAtlasScene.Box((float)(X+x),(float)(FLOOR+y),(float)(Z+z),(float)width,(float)height,(float)depth,0,material,color);}
    private static void above(ClientGameTestContext game,String name) {
        game.runOnClient(client->fog(false));game.waitTicks(2);var bare=shot(game,name+"-bare");game.runOnClient(client->fog(true));game.waitTicks(2);var foggy=shot(game,name);
        game.runOnClient(client->{
            var camera=client.gameRenderer.mainCamera();var projection=camera.getViewRotationProjectionMatrix(new Matrix4f());var wrong=new ArrayList<String>();
            for(var mark:MARKS) {
                var pairs=new ArrayList<double[][]>();double best=0,worst=0,around=0;int found=0;
                for(double x=mark.left();x<=mark.right();x+=.02)for(double z=mark.near();z<=mark.far();z+=.02) {
                    var at=SceneArrowMesh.screen(projection,camera.position(),camera.forwardVector(),X+x,FLOOR+mark.height(),Z+z,bare.getWidth(),bare.getHeight());
                    if(at==null||at[0]<0||at[1]<0||at[0]>=bare.getWidth()||at[1]>=bare.getHeight())continue;
                    var clear=rgb(bare.getRGB((int)at[0],(int)at[1]));pairs.add(new double[][]{clear,rgb(foggy.getRGB((int)at[0],(int)at[1]))});best=Math.max(best,mark.strength().applyAsDouble(clear));
                }
                for(var pair:pairs) {
                    double off=0;for(int part=0;part<3;part++)off=Math.max(off,Math.abs(pair[0][part]-pair[1][part]));
                    if(mark.strength().applyAsDouble(pair[0])<best-3)around=Math.max(around,off);else{found++;worst=Math.max(worst,off);}
                }
                String seen=mark.name()+": "+found+" points of strength "+best+", off by "+worst+", around it by "+around;System.out.println("[fog] "+name+" "+seen);
                if(best<30||found<30||worst>1+mark.through()*around)wrong.add(seen);
            }
            check(wrong.isEmpty(),"Lines, names and icons look the same with and without the fog, "+name+": "+wrong);
        });
    }
    private static double[] wanted(Point point,double[] clear,int[] colors,BufferedImage land,BufferedImage noise,double height,double time,double night,double[] haze) {
        if(point.thing()==Thing.ICON)return clear;
        double x=3744+4*point.x(),z=1664-4*point.z();
        double thick=noise(noise,16,x*.001+time*.0015*.7,z*.001+time*.0015*.7)*2*noise(noise,16,x*.005-time*.0075*.8,z*.005-time*.0075*.2)*1.5*noise(noise,16,x*.01-time*.012*.1,z*.01-time*.012*.9);
        double ease=Math.clamp(thick/1.6,0,1),depth=.3+.6*ease*ease*(3-2*ease),tone=(.2+.8*noise(noise,8,x*.005+time*.0075*.6,z*.005-time*.0075*.2))*depth;
        double cover=linear((column,row)->colors[row*WIDTH+column]>>16&255,point.x(),point.z(),WIDTH,DEPTH,false)*(height<=50?1:Math.pow((400-height)/350,2));
        if(point.thing()==Thing.LAND)cover*=Math.clamp((1-Math.min(linear((column,row)->colors[row*WIDTH+column]&255,point.x(),point.z(),WIDTH,DEPTH,false)/.973,1))*(1-Math.clamp((height-100)/250,0,1)-.05)/.25,0,1);
        double low=linear((column,row)->land.getRGB(column,row)>>16&255,point.x()*2,point.z()*2,2*WIDTH,2*DEPTH,false),extra=linear((column,row)->land.getRGB(column,row)>>8&255,point.x()*2,point.z()*2,2*WIDTH,2*DEPTH,false);
        double opacity=Math.clamp(Math.pow(Math.clamp(low*depth,0,1),.45)+extra*2-1,0,1)*cover,glow=point.thing()==Thing.MODEL?1:.2;
        double[] fog={.08+.9*tone,.08+.85*tone,.1+.83*tone},cold={.8,.925,1.05},result=new double[3];double grey=.4*fog[0]+.3*fog[1]+.05*fog[2];
        for(int i=0;i<3;i++){double dark=.5*(fog[i]+(cold[i]*grey-fog[i])*.8*glow*glow*glow),color=fog[i]+(dark-fog[i])*.85*night,scene=Math.pow(Math.clamp((clear[i]/255-haze[3]*haze[i])/(1-haze[3]),0,1),2.2);result[i]=255*(Math.pow(scene+(color-scene)*opacity,1/2.2)*(1-haze[3])+haze[3]*haze[i]);}
        return result;
    }
    private static double[] haze(FogData fog,double x,double y,double z) {
        double flat=Math.hypot(x,z),near=(Math.hypot(flat,y)-fog.environmentalStart)/(fog.environmentalEnd-fog.environmentalStart),far=(Math.max(flat,Math.abs(y))-fog.renderDistanceStart)/(fog.renderDistanceEnd-fog.renderDistanceStart);
        return new double[]{fog.color.x(),fog.color.y(),fog.color.z(),Math.clamp(Math.max(near,far),0,1)*fog.color.w()};
    }
    private static double noise(BufferedImage noise,int shift,double u,double v){int size=noise.getWidth();return linear((column,row)->noise.getRGB(column,row)>>shift&255,u*size,v*size,size,size,true);}
    private static double linear(IntBinaryOperator texel,double x,double y,int width,int height,boolean wrap) {
        int left=(int)Math.floor(x-.5),top=(int)Math.floor(y-.5);double across=x-.5-left,down=y-.5-top,sum=0;
        for(int i=0;i<4;i++){int column=left+i%2,row=top+i/2;sum+=texel.applyAsInt(wrap?Math.floorMod(column,width):Math.clamp(column,0,width-1),wrap?Math.floorMod(row,height):Math.clamp(row,0,height-1))*(i%2==0?1-across:across)*(i/2==0?1-down:down);}
        return sum/255;
    }
    private static double[] rgb(int color){return new double[]{color>>16&255,color>>8&255,color&255};}
    private static void same(BufferedImage wanted,BufferedImage seen,String message) {
        int worst=0;for(int y=0;y<wanted.getHeight();y+=3)for(int x=0;x<wanted.getWidth();x+=3)for(int shift=0;shift<24;shift+=8)worst=Math.max(worst,Math.abs((wanted.getRGB(x,y)>>shift&255)-(seen.getRGB(x,y)>>shift&255)));
        check(worst<=1,message+": "+worst);
    }
    private static void look(ClientGameTestContext game,Consumer<String> command,String dimension,double y,int yaw,int pitch,int fov) {
        game.runOnClient(client->client.options.fov().set(fov));command.accept("execute as @a in "+dimension+" run tp @s "+X+" "+y+" "+Z+" "+yaw+" "+pitch);
        game.waitFor(client->client.level!=null&&client.level.dimension().identifier().toString().equals(dimension)&&client.gui.screen()==null&&client.gameRenderer.mainCamera().xRot()==pitch&&Math.abs(client.gameRenderer.mainCamera().position().y-y-1.62)<.01);game.waitFor(client->!LoadingScreen.shown(),400);
    }
    private static BufferedImage picture(ClientGameTestContext game,String name) {
        return game.computeOnClient(client->{try(var input=client.getResourceManager().open(Identifier.parse("hoi:textures/fog/"+name+".png"))){return ImageIO.read(input);}catch(IOException error){throw new UncheckedIOException(error);}});
    }
    private static BufferedImage shot(ClientGameTestContext game,String name){try{return ImageIO.read(game.takeScreenshot("hoi-fog-"+name).toFile());}catch(IOException error){throw new UncheckedIOException(error);}}
    private static void night(boolean on){if(MapModeToggle.NIGHT.on()!=on)MapModeToggle.NIGHT.flip();}
    private static void fog(boolean on){if(MapModeToggle.NO_FOG.on()==on)MapModeToggle.NO_FOG.flip();}
    private static void check(boolean passed,String message){if(!passed)throw new AssertionError(message);}
}
