package dev.hoi.client.map;

import dev.hoi.client.map.scene.SceneRenderer;
import dev.hoi.protocol.map.MapAtlasScene;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;

public final class MapWaterTest {
    private static final String ATLAS="hoi:atlas_sky_test",WORLD="minecraft:overworld";
    private static final double NEAR=8,DOWN=85;
    private MapWaterTest() {}
    public static void run(ClientGameTestContext game) {
        game.getInput().resizeWindow(1280,720);
        Object[] before=game.computeOnClient(client->new Object[]{client.options.fov().get(),client.options.cloudStatus().get(),client.gui.hud.isHidden()});
        try(var world=game.worldBuilder().create()) {
            Consumer<String> command=world.getServer()::runCommand;for(String line:List.of("gamerule minecraft:send_command_feedback false","gamerule minecraft:advance_time false","time set noon","weather clear","gamemode spectator @a","execute in "+ATLAS+" run worldborder center 500 500"))command.accept(line);
            game.setScreen(()->null);game.runOnClient(client->{client.options.fov().set(70);client.options.cloudStatus().set(CloudStatus.OFF);if(!client.gui.hud.isHidden())client.gui.hud.toggle();});
            for(String dimension:List.of(WORLD,ATLAS)) {
                look(game,command,dimension,500,70,NEAR);command.accept("execute in "+dimension+" run forceload add 468 438 532 516");settle(game,world);
                for(String line:List.of("468 62 438 532 65 516 minecraft:stone","470 64 440 530 65 514 minecraft:water","512 65 446 528 65 490 minecraft:blue_concrete"))command.accept("execute in "+dimension+" run fill "+line);
                settle(game,world);
                if(dimension.equals(WORLD)) {double change=change(game,"another-world");check(change<3,"Water outside the map stays as it is: "+change);}
            }
            double grazing=change(game,"grazing");look(game,command,ATLAS,500,70,DOWN);double down=change(game,"down");look(game,command,ATLAS,518,70,NEAR);double paint=change(game,"concrete");
            check(grazing>25&&grazing>down*3&&down>.3,"The sea shows the sky, more at a low angle: "+grazing+" and "+down+" straight down");
            check(paint<1,"A painted sea shows nothing: "+paint);
            look(game,command,ATLAS,500,70,NEAR);var open=shot(game,"open");
            command.accept("execute in "+ATLAS+" run fill 490 66 452 510 69 452 minecraft:red_concrete");settle(game,world);var shore=shot(game,"shore");
            double red=channel(shore,16)-channel(shore,8)-channel(open,16)+channel(open,8);check(red>20,"The sea shows the shore behind it: "+red);
            command.accept("execute in "+ATLAS+" run fill 490 66 452 510 69 452 minecraft:air");
            command.accept("execute in "+ATLAS+" run summon minecraft:text_display 500 70.5 492 {brightness:{sky:15,block:15},billboard:\"fixed\",background:0,text:{text:\"█\",color:\"#00FF00\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,-1f,0f],scale:[8f,8f,8f]}}");
            settle(game,world);var text=shot(game,"text");int green=0;for(int y=0;y<720;y++)for(int x=0;x<1280;x++){int color=text.getRGB(x,y);if((color>>16&255)<5&&(color>>8&255)>250&&(color&255)<5)green++;}
            check(green>2000,"The reflection does not cover text over the sea: "+green);command.accept("kill @e[type=minecraft:text_display]");
            look(game,command,ATLAS,518,70,NEAR);game.runOnClient(client->SceneRenderer.receive(new MapAtlasScene.Page(UUID.randomUUID(),ATLAS,0,1,List.of(new MapAtlasScene.Box(508,66,446,20,.01f,44,0,MapAtlasScene.Material.WATER)))));
            settle(game,world);double river=change(game,"river");check(river>10,"A river shows the sky: "+river);game.runOnClient(client->SceneRenderer.clear());look(game,command,ATLAS,500,70,NEAR);
            game.getInput().resizeWindow(1000,600);settle(game,world);double small=change(game,"small");check(small>25,"The reflection follows a new window size: "+small);
            System.out.println("[water] grazing "+grazing+" down "+down+" concrete "+paint+" shore "+red+" river "+river+" small "+small);
        } finally {
            game.runOnClient(client->{SceneRenderer.clear();MapSkyRender.show(MapSkyRender.read(client.getResourceManager()));client.options.fov().set((Integer)before[0]);client.options.cloudStatus().set((CloudStatus)before[1]);if(client.gui.hud.isHidden()!=(Boolean)before[2])client.gui.hud.toggle();});
        }
    }
    private static double change(ClientGameTestContext game,String name) {
        var day=shot(game,name);game.runOnClient(client->{var read=MapSkyRender.read(client.getResourceManager());MapSkyRender.show(new MapSkyRender.Pictures(read.fog(),read.sun(),read.night(),read.day()));});
        game.waitTicks(2);var night=shot(game,name+"-other-sky");game.runOnClient(client->MapSkyRender.show(MapSkyRender.read(client.getResourceManager())));game.waitTicks(2);
        double sum=0;for(int part=0;part<24;part+=8)sum+=Math.abs(channel(day,part)-channel(night,part))/3;return sum;
    }
    private static double channel(BufferedImage image,int part) {
        double sum=0;int middle=image.getWidth()/2,centre=image.getHeight()/2;for(int y=centre-15;y<centre+15;y++)for(int x=middle-60;x<middle+60;x++)sum+=image.getRGB(x,y)>>part&255;return sum/3600;
    }
    private static BufferedImage shot(ClientGameTestContext game,String name) {
        try{return ImageIO.read(game.takeScreenshot("hoi-water-"+name).toFile());}catch(IOException error){throw new UncheckedIOException(error);}
    }
    private static void settle(ClientGameTestContext game,TestSingleplayerContext world) {
        world.getConnection().waitForClientboundPackets();world.getConnection().waitForChunksRender();game.waitTicks(20);
    }
    private static void look(ClientGameTestContext game,Consumer<String> command,String dimension,double x,double y,double pitch) {
        command.accept(String.format(Locale.ROOT,"execute as @a in %s run tp @s %.3f %.3f 505 180 %.3f",dimension,x,y,pitch));
        game.waitFor(client->client.level!=null&&client.level.dimension().identifier().toString().equals(dimension)&&client.gui.screen()==null&&Math.abs(client.gameRenderer.mainCamera().xRot()-pitch)<.01&&Math.abs(client.gameRenderer.mainCamera().position().x-x)<.01&&Math.abs(client.gameRenderer.mainCamera().position().y-y-1.62)<.01);game.waitTicks(5);
    }
    private static void check(boolean passed,String message){if(!passed)throw new AssertionError(message);}
}
