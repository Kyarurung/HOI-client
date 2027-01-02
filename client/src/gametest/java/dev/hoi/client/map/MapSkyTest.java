package dev.hoi.client.map;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.CloudStatus;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class MapSkyTest {
    private static final int[][] LOOKS={{180,0},{-90,0},{0,0},{90,0},{180,-90},{180,90}};
    private static final String ATLAS="hoi:atlas_sky_test";
    private MapSkyTest() {}
    public static void run(ClientGameTestContext game,MenuView menu) {
        game.getInput().resizeWindow(1280,720);
        Object[] before=game.computeOnClient(client->new Object[]{client.options.fov().get(),client.options.cloudStatus().get(),client.gui.hud.isHidden(),client.options.fovEffectScale().get(),client.options.vignette().get()});
        try(var world=game.worldBuilder().create()) {
            Consumer<String> command=world.getServer()::runCommand;command.accept("gamerule minecraft:send_command_feedback false");command.accept("gamemode spectator @a");command.accept("execute in "+ATLAS+" run worldborder center 500 500");
            game.runOnClient(client->{client.options.fov().set(70);client.options.fovEffectScale().set(0.0);client.options.cloudStatus().set(CloudStatus.FANCY);if(!client.gui.hud.isHidden())client.gui.hud.toggle();ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));});
            game.runOnClient(client->{var read=MapSkyRender.read(client.getResourceManager());MapSkyRender.show(new MapSkyRender.Pictures(read.fog(),null,read.day(),read.night()));});
            for(float sky:new float[]{0,1,.5f}) {
                if(sky!=.5f){game.runOnClient(client->night(sky==1));game.waitFor(client->MapNight.amount()==sky);}
                for(int face=0;face<LOOKS.length;face++) {
                    double off=difference(game,command,ATLAS,face,sky);
                    check(off<=5,"The sky at "+sky+" shows face "+face+" the right way round: "+off);
                }
            }
            rim(game,command);
            land(game,command,world);
            game.runOnClient(client->{night(false);MapSkyRender.show(null);});game.waitFor(client->MapNight.amount()==0);
            check(difference(game,command,ATLAS,0,0)>60,"Without the pictures the ordinary sky is drawn");
            game.runOnClient(client->{
                float haze=1-(float)Math.pow(.25+.75*Math.min(client.options.getEffectiveRenderDistance(),32)/32,.25);var wanted=new Vector4f(14,24,36,255).lerp(new Vector4f(120,167,255,255),haze).div(255);
                check(color(client).equals(wanted,.01f),"Without the pictures the fog keeps its own colour: "+color(client)+" wanted "+wanted);
            });
            var reload=new AtomicReference<CompletableFuture<Void>>();game.runOnClient(client->reload.set(client.reloadResourcePacks()));
            game.waitFor(client->reload.get().isDone()&&client.gui.overlay()==null,2400);reload.get().join();
            double again=difference(game,command,ATLAS,0,0);check(again<=5,"The pictures return with the resources: "+again);
            check(difference(game,command,"minecraft:overworld",0,0)>30,"Another world keeps its own sky");
            game.runOnClient(client->check(!MapSkyRender.shown(client.level)&&fog(client)==null,"Another world keeps its own fog"));
            edge(game,command);
        } finally {
            game.runOnClient(client->{night(false);ClientCampaignHud.accept(HudPayloads.State.HIDDEN);client.options.fov().set((Integer)before[0]);client.options.fovEffectScale().set((Double)before[3]);client.options.cloudStatus().set((CloudStatus)before[1]);client.options.vignette().set((Boolean)before[4]);if(client.gui.hud.isHidden()!=(Boolean)before[2])client.gui.hud.toggle();});
        }
        game.runOnClient(client->check(client.level==null&&!MapSkyRender.shown(client.level),"Nothing is left after the world closes"));
    }
    private static void edge(ClientGameTestContext game,Consumer<String> command) {
        command.accept("execute in minecraft:overworld run worldborder center 500 500");command.accept("execute in minecraft:overworld run worldborder set 1000");
        for(float night:new float[]{0,1}) {
            game.runOnClient(client->night(night==1));game.waitFor(client->MapNight.amount()==night);
            double off=difference(game,command,ATLAS,2,0,night);
            check(off<=5,"At the edge of the map nothing stands in front of the sky at "+night+": "+off);
        }
        game.runOnClient(client->{night(false);client.options.vignette().set(true);client.gui.hud.toggle();});game.waitFor(client->MapNight.amount()==0);
        for(String dimension:List.of(ATLAS,"minecraft:overworld")) {
            double[] far=red(game,command,dimension,20),near=red(game,command,dimension,2);boolean map=dimension.equals(ATLAS);
            System.out.println("[edge] "+dimension+" wall "+near[1]+" red "+far[0]+" "+near[0]);
            check(map?near[1]==0:near[1]>0,"The wall of "+dimension+" is "+near[1]);
            check(map?Math.abs(near[0]-far[0])<2:near[0]-far[0]>10,"The rim of the screen in "+dimension+" goes from "+far[0]+" to "+near[0]+" red");
        }
    }
    private static double[] red(ClientGameTestContext game,Consumer<String> command,String dimension,int z) {
        look(game,command,dimension,z,4);game.waitTicks(20);
        try{var rim=average(ImageIO.read(game.takeScreenshot("hoi-sky-rim-"+dimension.replaceAll("[^a-z]","-")+"-"+z).toFile()),30,400,30);return new double[]{rim.x-rim.y,game.computeOnClient(client->client.gameRenderer.gameRenderState().levelRenderState.worldBorderRenderState.alpha)};}
        catch(IOException error){throw new UncheckedIOException(error);}
    }
    private static void rim(ClientGameTestContext game,Consumer<String> command) {
        for(float sky:new float[]{0,1}) {
            game.runOnClient(client->night(sky==1));game.waitFor(client->MapNight.amount()==sky);
            for(int height:new int[]{15,40,90})for(int yaw=-180;yaw<180;yaw+=90) {
                double below=game.computeOnClient(client->Math.toDegrees(Math.atan(Math.min(1,height/(client.options.getEffectiveRenderDistance()*16.0)))));int turn=yaw;
                command.accept(String.format(java.util.Locale.ROOT,"execute as @a in %s run tp @s 500 %.2f 500 %d %.4f",ATLAS,66+height-1.62,yaw,below));
                game.waitFor(client->Math.abs(client.gameRenderer.mainCamera().xRot()-below)<.01&&Math.abs(client.gameRenderer.mainCamera().position().y-66-height)<.05&&Math.abs(net.minecraft.util.Mth.wrapDegrees(client.gameRenderer.mainCamera().yRot()-turn))<.01);game.waitTicks(5);
                try{var picture=average(ImageIO.read(game.takeScreenshot("hoi-sky-rim").toFile()),640,360,6);game.runOnClient(client->{var land=new Vector3f(color(client).x,color(client).y,color(client).z).mul(255);System.out.println("[rim] "+sky+" "+height+" "+turn+" picture "+picture+" land "+land);check(land.equals(picture,14),"At "+sky+" the farthest land seen from "+height+" blocks up towards "+turn+" has the colour of the sky behind it: "+land+" "+picture);});}
                catch(IOException error){throw new UncheckedIOException(error);}
            }
        }
    }
    private static void land(ClientGameTestContext game,Consumer<String> command,TestSingleplayerContext world) {
        int distance=game.computeOnClient(client->client.options.renderDistance().get());game.runOnClient(client->client.options.renderDistance().set(12));
        command.accept("execute as @a in "+ATLAS+" run tp @s 500.5 78.38 500.5 0 10");
        game.waitFor(client->Math.abs(client.gameRenderer.mainCamera().xRot()-10)<.01&&Math.abs(client.gameRenderer.mainCamera().position().y-80)<.05);
        command.accept("execute in "+ATLAS+" run forceload add 490 500 510 600");
        for(int night=0;night<2;night++) {
            int dark=night;game.runOnClient(client->night(dark==1));game.waitFor(client->MapNight.amount()==dark);
            var open=land(game,world,"open-"+night);
            command.accept("execute in "+ATLAS+" run fill 490 66 505 510 66 595 minecraft:red_concrete");command.accept("execute in "+ATLAS+" run fill 500 67 590 500 78 590 minecraft:red_concrete");
            var land=land(game,world,"land-"+night);
            double near=change(open,land,5,13,40),middle=change(open,land,5,13,85.5),far=change(open,land,5,13,94),post=change(open,land,0,4,89.5);
            System.out.println("[land] "+night+" near "+near+" middle "+middle+" far "+far+" post "+post);
            check(far<1.5,"Land past the last chunk is the sky behind it: "+far);
            check(near>20&&middle>near*.15&&middle<near*.85,"The last 12 blocks of land turn into the sky: "+near+" "+middle);
            check(post>near*.5,"What stands above the land stays: "+post);
            command.accept("execute in "+ATLAS+" run fill 490 66 505 510 78 595 minecraft:air");
        }
        command.accept("execute in "+ATLAS+" run forceload remove all");game.runOnClient(client->client.options.renderDistance().set(distance));
    }
    private static double change(BufferedImage open,BufferedImage land,double side,double below,double ahead) {
        double focal=360/Math.tan(Math.toRadians(35)),angle=Math.atan(below/ahead)-Math.toRadians(10),x=640-side*focal/(ahead*Math.cos(Math.toRadians(10))+below*Math.sin(Math.toRadians(10))),y=360+focal*Math.tan(angle);
        return average(land,x,y,1).sub(average(open,x,y,1)).length();
    }
    private static BufferedImage land(ClientGameTestContext game,TestSingleplayerContext world,String name) {
        world.getConnection().waitForClientboundPackets();game.waitTicks(100);
        try{return ImageIO.read(game.takeScreenshot("hoi-sky-"+name).toFile());}catch(IOException error){throw new UncheckedIOException(error);}
    }
    private static Vector3f fog(net.minecraft.client.Minecraft client){var color=MapSkyRender.fog(client.level,client.gameRenderer.mainCamera().position().y,client.options.getEffectiveRenderDistance());return color==null?null:new Vector3f(color);}
    private static void look(ClientGameTestContext game,Consumer<String> command,String dimension,int z,int face) {
        command.accept("execute as @a in "+dimension+" run tp @s 500 100 "+z+" "+LOOKS[face][0]+" "+LOOKS[face][1]);
        game.waitFor(client->client.level!=null&&client.level.dimension().identifier().toString().equals(dimension)&&client.gui.screen()==null&&client.gameRenderer.mainCamera().xRot()==LOOKS[face][1]&&Math.abs(client.gameRenderer.mainCamera().position().z-z)<1);game.waitFor(client->!LoadingScreen.shown(),400);game.waitTicks(5);
    }
    private static double difference(ClientGameTestContext game,Consumer<String> command,String dimension,int face,float night){return difference(game,command,dimension,500,face,night);}
    private static double difference(ClientGameTestContext game,Consumer<String> command,String dimension,int z,int face,float night) {
        look(game,command,dimension,z,face);
        BufferedImage day=picture(game,"day",face),dark=picture(game,"night",face);double worst,amount;
        do {
            BufferedImage seen;worst=0;amount=night;
            if(night==.5f)game.runOnClient(client->MapNight.set(night));
            try{seen=ImageIO.read(game.takeScreenshot("hoi-sky-"+dimension.replaceAll("[^a-z]","-")+"-"+(z==500?"":"edge-")+face+"-"+Math.round(night*100)).toFile());}catch(IOException error){throw new UncheckedIOException(error);}
            game.runOnClient(client->{var wanted=fog(client);check(wanted==null||new Vector4f(wanted,1).equals(color(client),.01f),"The far land fades into the horizon at "+MapNight.amount()+": "+color(client)+" wanted "+wanted);});
            double focal=seen.getHeight()/2.0/Math.tan(Math.toRadians(35)),size=(day.getWidth()-1)/2.0,mixed=0,whole=0;
            var screen=new ArrayList<Vector3f>();var change=new ArrayList<Vector3f>();
            for(double down=-.6;down<.7;down+=.3)for(double across=-.6;across<.7;across+=.3) {
                var light=average(day,(across+1)*size,(down+1)*size,8*size/focal);
                screen.add(average(seen,seen.getWidth()/2.0-.5+across*focal,seen.getHeight()/2.0-.5+down*focal,8).sub(light));change.add(average(dark,(across+1)*size,(down+1)*size,8*size/focal).sub(light));
                mixed+=screen.getLast().dot(change.getLast());whole+=change.getLast().lengthSquared();
            }
            if(night==.5f)amount=mixed/whole;
            for(int i=0;i<screen.size();i++)worst=Math.max(worst,screen.get(i).sub(change.get(i).mul((float)amount)).absolute().get(screen.get(i).maxComponent()));
        }while(night==.5f&&(amount<.1||amount>.9));
        return worst;
    }
    private static Vector3f average(BufferedImage image,double x,double y,double radius) {
        var sum=new Vector3f();int count=0;
        for(int row=(int)Math.ceil(y-radius);row<=Math.floor(y+radius);row++)for(int column=(int)Math.ceil(x-radius);column<=Math.floor(x+radius);column++){int color=image.getRGB(column,row);sum.add(color>>16&255,color>>8&255,color&255);count++;}
        return sum.div(count);
    }
    private static BufferedImage picture(ClientGameTestContext game,String sky,int face) {
        return game.computeOnClient(client->{try(var input=client.getResourceManager().open(Identifier.parse("hoi:textures/sky/"+sky+"_"+face+".png"))){return ImageIO.read(input);}catch(IOException error){throw new UncheckedIOException(error);}});
    }
    private static Vector4f color(net.minecraft.client.Minecraft client){return client.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.fogData.color;}
    private static void night(boolean on){if(MapModeToggle.NIGHT.on()!=on)MapModeToggle.NIGHT.flip();}
    private static void check(boolean passed,String message){if(!passed)throw new AssertionError(message);}
}
