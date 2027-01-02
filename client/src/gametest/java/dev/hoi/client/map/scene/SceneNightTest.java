package dev.hoi.client.map.scene;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.client.map.MapModeToggle;
import dev.hoi.client.map.MapNight;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.map.MapAtlasScene.Material;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class SceneNightTest {
    private static final String ATLAS="hoi:atlas_sky_test";
    private static final Vector3f SAME=new Vector3f(1),GROUND=new Vector3f(.777f),MODEL=new Vector3f(.688f,.71f,.732f),NAME=new Vector3f(.822f);
    private record Spot(String name,double x,double y,double z,Vector3f night) {}
    private static final List<Spot> SPOTS=List.of(new Spot("the ground",495.5,100,495.5,GROUND),new Spot("a model",500,101,495.5,MODEL),new Spot("an icon",504.5,101,495.5,SAME),
            new Spot("a front line",494.5,100.2,500.5,MODEL),new Spot("a strait",498.5,100.2,500.5,SAME),new Spot("a river",502.5,100.2,500.5,GROUND),new Spot("stripes",506.5,100.2,500.5,GROUND),new Spot("a country name",500.5,100.5,507.5,NAME));
    private SceneNightTest() {}
    public static void run(ClientGameTestContext game,MenuView menu) {
        game.getInput().resizeWindow(1280,720);
        Object[] before=game.computeOnClient(client->new Object[]{client.options.fov().get(),client.options.fovEffectScale().get(),client.gui.hud.isHidden(),MapModeToggle.NIGHT.on()});
        try(var world=game.worldBuilder().create()) {
            Consumer<String> command=world.getServer()::runCommand;for(String line:List.of("gamerule minecraft:send_command_feedback false","gamerule minecraft:advance_time false","time set noon","weather clear","gamemode spectator @a","execute in "+ATLAS+" run worldborder center 500 500"))command.accept(line);
            game.setScreen(()->null);game.runOnClient(client->{client.options.guiScale().set(2);client.options.fov().set(70);client.options.fovEffectScale().set(0.0);if(!client.gui.hud.isHidden())client.gui.hud.toggle();ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));SceneRenderer.clear();});
            for(String dimension:List.of("minecraft:overworld",ATLAS)) {
                boolean map=dimension.equals(ATLAS);
                command.accept("execute as @a in "+dimension+" run tp @s 500 112 500 180 90");
                game.waitFor(client->client.level!=null&&client.level.dimension().identifier().toString().equals(dimension)&&client.gui.screen()==null&&client.gameRenderer.mainCamera().xRot()==90);game.waitFor(client->!LoadingScreen.shown(),400);world.getConnection().waitForClientboundPackets();world.getConnection().waitForChunksRender();
                for(String line:List.of("fill 480 99 486 520 99 514 minecraft:white_concrete","fill 497 99 504 504 99 511 minecraft:black_concrete","summon minecraft:block_display 499 100 494.5 {block_state:\"minecraft:white_concrete\",brightness:{block:1,sky:15},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[2f,1f,2f]}}",
                        "summon minecraft:block_display 503.5 100 494.5 {block_state:\"minecraft:white_concrete\",brightness:{block:15,sky:15},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[2f,1f,2f]}}",
                        "summon minecraft:text_display 500.5 100.5 508 {brightness:{sky:15,block:15},billboard:\"fixed\",background:0,text:{text:\"일\",color:\"#FFFFFF\",font:\"hoi:country_names\"},line_width:1024,transformation:{left_rotation:[-0.70710677f,0f,0f,0.70710677f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,1.6f],scale:[14f,14f,14f]},see_through:1b,view_range:64f}"))command.accept("execute in "+dimension+" run "+line);
                if(map)game.runOnClient(client->{
                    SceneRenderer.receive(new MapAtlasScene.Page(UUID.randomUUID(),ATLAS,0,1,List.of(box(493.5,Material.GRAY,0),box(497.5,Material.RED,0),box(501.5,Material.NAVY_RIVER,0))));
                    SceneRenderer.receiveStripes(new MapAtlasScene.Page(UUID.randomUUID(),ATLAS,0,1,List.of(box(505.5,Material.STRIPES,0xFFFFFFFF))));
                });
                world.getConnection().waitForClientboundPackets();world.getConnection().waitForChunksRender();game.waitTicks(20);
                var spots=map?SPOTS:SPOTS.subList(0,3);var day=measure(game,spots,false,dimension);var night=measure(game,spots,true,dimension);var again=measure(game,spots,false,dimension);
                for(int i=0;i<spots.size();i++) {
                    var spot=spots.get(i);var wanted=day[i].mul(map?spot.night():SAME,new Vector3f());
                    System.out.println("[night] "+dimension+" "+spot.name()+" day "+day[i]+" night "+night[i]);
                    check(night[i].equals(wanted,3),"At night "+spot.name()+" of "+dimension+" shows "+night[i]+", not "+wanted);
                    check(again[i].equals(day[i],1.5f),"By day "+spot.name()+" of "+dimension+" looks as before: "+again[i]+" "+day[i]);
                }
            }
        } finally {
            game.runOnClient(client->{
                if(MapModeToggle.NIGHT.on()!=(Boolean)before[3])MapModeToggle.NIGHT.flip();SceneRenderer.clear();ClientCampaignHud.accept(HudPayloads.State.HIDDEN);
                client.options.fov().set((Integer)before[0]);client.options.fovEffectScale().set((Double)before[1]);if(client.gui.hud.isHidden()!=(Boolean)before[2])client.gui.hud.toggle();
            });
        }
    }
    private static MapAtlasScene.Box box(double x,Material material,int color) {return new MapAtlasScene.Box((float)x,100,499.5f,2,.2f,2,0,material,color);}
    private static Vector3f[] measure(ClientGameTestContext game,List<Spot> spots,boolean night,String dimension) {
        game.runOnClient(client->{if(MapModeToggle.NIGHT.on()!=night)MapModeToggle.NIGHT.flip();});game.waitFor(client->MapNight.amount()==(night?1:0));game.waitTicks(2);
        BufferedImage seen;try{seen=ImageIO.read(game.takeScreenshot("hoi-night-"+dimension.replaceAll("[^a-z]","-")+(night?"-on":"-off")).toFile());}catch(IOException error){throw new UncheckedIOException(error);}
        return game.computeOnClient(client->{
            var camera=client.gameRenderer.mainCamera();var projection=camera.getViewRotationProjectionMatrix(new Matrix4f());
            return spots.stream().map(spot->{var at=SceneArrowMesh.screen(projection,camera.position(),camera.forwardVector(),spot.x(),spot.y(),spot.z(),seen.getWidth(),seen.getHeight());return bright(seen,Math.round(at[0]),Math.round(at[1]),spot.night()==NAME?70:12);}).toArray(Vector3f[]::new);
        });
    }
    private static Vector3f bright(BufferedImage image,int x,int y,int radius) {
        int most=0;for(int row=y-radius;row<=y+radius;row++)for(int column=x-radius;column<=x+radius;column++)most=Math.max(most,image.getRGB(column,row)>>8&255);
        var sum=new Vector3f();int count=0;
        for(int row=y-radius;row<=y+radius;row++)for(int column=x-radius;column<=x+radius;column++){int color=image.getRGB(column,row);if((color>>8&255)>=most*.9){sum.add(color>>16&255,color>>8&255,color&255);count++;}}
        return sum.div(count);
    }
    private static void check(boolean passed,String message){if(!passed)throw new AssertionError(message);}
}
