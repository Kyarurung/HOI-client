package dev.hoi.client.map;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.loading.LoadingScreen;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CloudStatus;
import org.joml.Vector3f;

public final class MapSunTest {
    private static final String ATLAS="hoi:atlas_sky_test",WORLD="minecraft:overworld";
    private static final double UNIT=360/684.5,EYE=1.62;
    private MapSunTest() {}
    public static void run(ClientGameTestContext game,MenuView menu) {
        game.getInput().resizeWindow(1280,720);
        Object[] before=game.computeOnClient(client->new Object[]{client.options.fov().get(),client.options.cloudStatus().get(),client.gui.hud.isHidden(),client.options.fovEffectScale().get()});
        try(var world=game.worldBuilder().create()) {
            Consumer<String> command=world.getServer()::runCommand;for(String line:List.of("gamerule minecraft:send_command_feedback false","gamerule minecraft:advance_time false","time set noon","weather clear","gamemode spectator @a","execute in "+ATLAS+" run worldborder center 500 500"))command.accept(line);
            game.setScreen(()->null);game.runOnClient(client->{client.options.fov().set(70);client.options.fovEffectScale().set(0.0);client.options.cloudStatus().set(CloudStatus.OFF);if(!client.gui.hud.isHidden())client.gui.hud.toggle();ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));});
            var sun=game.computeOnClient(client->new Vector3f(MapSkyRender.sun()));double yaw=Math.toDegrees(Math.atan2(sun.x,-sun.z))-180,high=Math.toDegrees(Math.asin(sun.y)),z=510-(sun.z>0?21:20)*sun.z/sun.x,top=100+EYE+20*sun.y/sun.x;
            look(game,command,ATLAS,z,yaw,-high);
            var beside=new Vector3f(sun).mul(20).add(new Vector3f(-sun.z,0,sun.x).normalize(2.3f));
            command.accept(String.format(Locale.ROOT,"execute in %s run summon minecraft:text_display %.3f %.3f %.3f {brightness:{sky:15,block:15},billboard:\"center\",background:0,text:{text:\"█\",color:\"#00FF00\"},transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,-.4f,0f],scale:[4f,4f,4f]}}",ATLAS,500+beside.x,100+EYE+beside.y,z+beside.z));
            world.getConnection().waitForClientboundPackets();world.getConnection().waitForChunksRender();game.waitTicks(20);
            var seen=new java.util.ArrayList<Map<String,BufferedImage>>();
            for(boolean lit:new boolean[]{false,true}) {
                game.runOnClient(client->{var read=MapSkyRender.read(client.getResourceManager());MapSkyRender.show(lit?read:new MapSkyRender.Pictures(read.fog(),null,read.day(),read.night()));});
                var shots=new HashMap<String,BufferedImage>();seen.add(shots);Consumer<String> shoot=name->{try{shots.put(name,ImageIO.read(game.takeScreenshot("hoi-sun-"+name+(lit?"":"-without")).toFile()));}catch(IOException error){throw new UncheckedIOException(error);}};
                for(var view:Map.of("centre",0.0,"upper",20.0,"edge",38.0,"beyond",42.0,"behind",120.0).entrySet()){look(game,command,ATLAS,z,yaw,view.getValue()-high);shoot.accept(view.getKey());}
                look(game,command,ATLAS,z,yaw,-high);
                for(String wall:List.of("half","whole")) {
                    command.accept("execute in "+ATLAS+" run fill 520 "+((int)top-14)+" "+(wall.equals("half")?510:496)+" 520 "+((int)top+14)+" 524 minecraft:gray_concrete");world.getConnection().waitForClientboundPackets();world.getConnection().waitForChunksRender();game.waitTicks(10);shoot.accept(wall);
                }
                command.accept("execute in "+ATLAS+" run fill 520 "+((int)top-14)+" 496 520 "+((int)top+14)+" 524 minecraft:air");world.getConnection().waitForClientboundPackets();world.getConnection().waitForChunksRender();game.waitTicks(10);
                for(boolean night:new boolean[]{true,false}){game.runOnClient(client->{if(MapModeToggle.NIGHT.on()!=night)MapModeToggle.NIGHT.flip();});game.waitFor(client->MapNight.amount()==(night?1:0));if(night){game.waitTicks(2);shoot.accept("night");}}
                look(game,command,WORLD,z,yaw,-high);world.getConnection().waitForChunksRender();game.waitTicks(20);shoot.accept("another-world");look(game,command,ATLAS,z,yaw,-high);world.getConnection().waitForChunksRender();
            }
            check(seen.get(0),seen.get(1));
        } finally {
            game.runOnClient(client->{if(MapModeToggle.NIGHT.on())MapModeToggle.NIGHT.flip();MapSkyRender.show(MapSkyRender.read(client.getResourceManager()));ClientCampaignHud.accept(HudPayloads.State.HIDDEN);client.options.fov().set((Integer)before[0]);client.options.fovEffectScale().set((Double)before[3]);client.options.cloudStatus().set((CloudStatus)before[1]);if(client.gui.hud.isHidden()!=(Boolean)before[2])client.gui.hud.toggle();});
        }
    }
    private static void check(Map<String,BufferedImage> without,Map<String,BufferedImage> with) {
        for(String none:List.of("beyond","behind","whole","night","another-world")){double most=most(without.get(none),with.get(none));check(most<=1,"No sunlight is drawn "+none+": "+most);}
        var before=without.get("centre");var after=with.get("centre");
        for(int turn=60;turn<360;turn+=60) {
            double ray=light(before,after,turn,110),beside=light(before,after,turn-15,110);
            check(ray>.2&&beside<.02,"A ray leaves the sun at "+turn+": "+ray+" and "+beside+" beside it");
        }
        double ring=0,outside=0;for(int turn=5;turn<360;turn+=10){ring+=change(before,after,turn,413,1)/36;outside+=change(before,after,turn,475,1)/36;}
        check(ring>outside+6,"A ring stands around the sun: "+ring+" and "+outside+" outside it");
        double place=Math.tan(Math.toRadians(20))/Math.tan(Math.toRadians(35))*684.5;
        double circle=change(without.get("upper"),with.get("upper"),place,270,place*.415,0),between=Math.abs(change(without.get("upper"),with.get("upper"),place,270,place*1.7,0));
        check(circle>25&&between<2,"The circles lie on the line through the middle of the screen: "+circle+" and "+between);
        double half=share(before,after,without.get("half"),with.get("half"));
        System.out.println("[sun] ring "+ring+" "+outside+" circle "+circle+" "+between+" half "+half);
        check(most(without.get("edge"),with.get("edge"))>2,"The light has not gone at once when the sun is just beyond the edge");
        check(half>.38&&half<.62,"Half a covered sun gives half the light: "+half);
        int text=0;
        for(int y=0;y<720;y++)for(int x=0;x<1280;x++){int color=before.getRGB(x,y);if((color>>16&255)<60&&(color>>8&255)>235&&(color&255)<60){text++;check(after.getRGB(x,y)==color,"The sunlight does not cover text at "+x+" "+y);}}
        check(text>60&&light(before,after,0,60)>.2,"The text stands in the light: "+text);
    }
    private static double most(BufferedImage one,BufferedImage other) {
        int most=0;for(int y=0;y<one.getHeight();y++)for(int x=0;x<one.getWidth();x++)for(int part=0;part<24;part+=8)most=Math.max(most,Math.abs((one.getRGB(x,y)>>part&255)-(other.getRGB(x,y)>>part&255)));
        return most;
    }
    private static double light(BufferedImage before,BufferedImage after,double turn,double away){return change(before,after,turn,away,0)/(255-change(new BufferedImage(before.getWidth(),before.getHeight(),BufferedImage.TYPE_INT_RGB),before,turn,away,0));}
    private static double change(BufferedImage before,BufferedImage after,double turn,double away,int channel){return change(before,after,0,turn,away,channel);}
    private static double change(BufferedImage before,BufferedImage after,double high,double turn,double away,int channel) {
        double centre=before.getHeight()/2.0,middle=before.getWidth()/2.0;
        int x=(int)Math.round(middle+Math.cos(Math.toRadians(turn))*away*UNIT-.5),y=(int)Math.round(centre-(high+Math.sin(Math.toRadians(turn))*away)*UNIT-.5),sum=0;
        for(int row=y-1;row<=y+1;row++)for(int column=x-1;column<=x+1;column++)sum+=(after.getRGB(column,row)>>16-channel*8&255)-(before.getRGB(column,row)>>16-channel*8&255);
        return sum/9.0;
    }
    private static double share(BufferedImage wholeBefore,BufferedImage wholeAfter,BufferedImage before,BufferedImage after) {
        double whole=0,part=0;
        for(int y=0;y<before.getHeight();y++)for(int x=0;x<before.getWidth();x++) {
            int first=wholeBefore.getRGB(x,y),change=(wholeAfter.getRGB(x,y)>>16&255)-(first>>16&255);
            if(change>=12&&before.getRGB(x,y)==first){whole+=change;part+=(after.getRGB(x,y)>>16&255)-(first>>16&255);}
        }
        return part/whole;
    }
    private static void look(ClientGameTestContext game,Consumer<String> command,String dimension,double z,double yaw,double pitch) {
        command.accept(String.format(Locale.ROOT,"execute as @a in %s run tp @s 500.0 100 %.4f %.4f %.4f",dimension,z,yaw,pitch));
        game.waitFor(client->client.level!=null&&client.level.dimension().identifier().toString().equals(dimension)&&client.gui.screen()==null&&Math.abs(client.gameRenderer.mainCamera().xRot()-pitch)<.01&&Math.abs(client.gameRenderer.mainCamera().position().z-z)<.01);game.waitFor(client->!LoadingScreen.shown(),400);game.waitTicks(5);
    }
    private static void check(boolean passed,String message){if(!passed)throw new AssertionError(message);}
}
