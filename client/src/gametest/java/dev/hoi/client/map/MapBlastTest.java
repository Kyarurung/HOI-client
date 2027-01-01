package dev.hoi.client.map;

import dev.hoi.client.ClientCampaignHud;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CloudStatus;

public final class MapBlastTest {
    private static final String ATLAS="hoi:atlas_sky_test",WORLD="minecraft:overworld";
    private static final int LENGTH=100;
    private MapBlastTest() {}
    public static void run(ClientGameTestContext game,MenuView menu) {
        game.getInput().resizeWindow(1280,720);
        Object[] before=game.computeOnClient(client->new Object[]{client.options.fov().get(),client.options.cloudStatus().get(),client.gui.hud.isHidden(),client.options.screenEffectScale().get(),client.options.hideLightningFlash().get(),client.options.vignette().get()});
        try(var world=game.worldBuilder().create()) {
            Consumer<String> command=world.getServer()::runCommand;for(String line:List.of("gamerule minecraft:send_command_feedback false","gamerule minecraft:advance_time false","time set noon","weather clear","gamemode spectator @a","execute in "+ATLAS+" run worldborder center 500 500"))command.accept(line);
            game.setScreen(()->null);game.runOnClient(client->{client.options.fov().set(70);client.options.cloudStatus().set(CloudStatus.OFF);client.options.vignette().set(false);if(client.gui.hud.isHidden())client.gui.hud.toggle();ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));});
            for(String dimension:List.of(WORLD,ATLAS)){look(game,command,dimension,180);command.accept("execute in "+dimension+" run forceload add 460 430 540 570");world.getConnection().waitForClientboundPackets();game.waitTicks(20);command.accept("execute in "+dimension+" run fill 460 64 430 540 65 510 minecraft:grass_block");for(int x=462;x<540;x+=6)command.accept("execute in "+dimension+" run fill "+x+" 65 430 "+(x+1)+" 65 510 minecraft:black_concrete");world.getConnection().waitForClientboundPackets();world.getConnection().waitForChunksRender();game.waitTicks(20);}
            var still=shot(game,"still");var one=List.of(new int[]{500,468,0});var all=IntStream.rangeClosed(2,LENGTH).boxed().toList();
            var blast=play(game,command,ATLAS,one,all,"one");game.waitTicks(5);var after=shot(game,"after");
            double plain=light(still),first=0,dip=blast.subMap(2,7).values().stream().mapToDouble(MapBlastTest::light).min().orElseThrow(),second=most(blast,7,16),end=light(blast.ceilingEntry(40).getValue());
            for(int tick=1;tick<=3;tick++)first=Math.max(first,light(play(game,command,ATLAS,one,Set.of(tick),"first-"+tick).firstEntry().getValue()));
            System.out.printf(Locale.ROOT,"[blast] plain %.1f first %.1f dip %.1f second %.1f end %.1f%n",plain,first,dip,second,end);
            check(first>plain+50&&dip<plain+25&&second>plain+50&&end<plain+25,"Two flashes with a dark moment between: "+plain+" "+first+" "+dip+" "+second+" "+end);
            double jump=0;for(var shot:blast.subMap(24,LENGTH-20).entrySet())jump=Math.max(jump,Math.abs(light(shot.getValue())-light(blast.higherEntry(shot.getKey()).getValue())));
            check(light(blast.ceilingEntry(24).getValue())<plain-20&&jump<15,"Dazzled eyes recover slowly: "+light(blast.ceilingEntry(24).getValue())+" and steps of "+jump);
            check(different(still,after,12)<300,"Nothing stays behind: "+different(still,after,12));
            int hud=0,covered=0;game.runOnClient(client->client.gui.hud.toggle());game.waitTicks(2);var bare=shot(game,"bare");game.runOnClient(client->client.gui.hud.toggle());game.waitTicks(2);
            var bright=blast.values().stream().max(java.util.Comparator.comparingDouble(MapBlastTest::light)).orElseThrow();
            for(int y=0;y<720;y++)for(int x=0;x<1280;x++)if(far(still.getRGB(x,y),bare.getRGB(x,y))>60){hud++;if(far(still.getRGB(x,y),bright.getRGB(x,y))<=2)covered++;}
            check(hud>2000&&covered>hud*.6,"The windows and numbers over the map keep their colours: "+covered+" of "+hud);
            game.runOnClient(client->client.options.screenEffectScale().set(0.0));var straight=play(game,command,ATLAS,one,Set.of(30),"straight");game.runOnClient(client->client.options.screenEffectScale().set(1.0));
            int bent=swapped(blast.ceilingEntry(30).getValue(),straight.firstEntry().getValue());check(bent>150,"The wave bends the land behind it only with distortion effects on: "+bent);
            game.runOnClient(client->client.options.hideLightningFlash().set(true));var calm=play(game,command,ATLAS,one,all,"calm");game.runOnClient(client->client.options.hideLightningFlash().set(false));
            check(flashes(calm)==0&&most(calm,0,LENGTH)<second-25,"No flash with lightning flashes hidden: "+most(calm,0,LENGTH));
            look(game,command,ATLAS,0);var behind=play(game,command,ATLAS,one,IntStream.range(0,20).boxed().toList(),"behind");double back=most(behind,0,19)-light(behind.firstEntry().getValue());look(game,command,ATLAS,180);
            check(back>8&&back<first-plain,"A strike behind the viewer still lights the view: "+back);
            var aside=new ArrayList<Double>();for(int turn:new int[]{80,96,102,110,125,180}){look(game,command,ATLAS,180-turn);double dark=light(shot(game,"dark-"+turn));aside.add(light(play(game,command,ATLAS,one,Set.of(10),"aside-"+turn).firstEntry().getValue())-dark);}
            look(game,command,ATLAS,180);System.out.println("[blast] aside "+aside);
            for(int i=1;i<aside.size();i++)check(aside.get(i)>8&&aside.get(i)<aside.get(i-1)+6,"A strike farther from the view is never brighter: "+aside);
            double taken=most(play(game,command,ATLAS,List.of(new int[]{500,556,0},new int[]{500,468,1}),IntStream.range(8,16).boxed().toList(),"taken"),0,LENGTH);check(taken>second-15,"The stronger strike a tick later lights the view: "+taken+" of "+second);
            var many=new ArrayList<int[]>();for(int i=0;i<51;i++)many.add(new int[]{464+i*37%72,440+i*23%60,i*3});var close=new ArrayList<int[]>();for(int i=0;i<8;i++)close.add(new int[]{488+i*7%24,478+i*5%12,i*5});
            int most=flashes(play(game,command,ATLAS,many,IntStream.rangeClosed(0,250).boxed().toList(),"many")),near=flashes(play(game,command,ATLAS,close,IntStream.rangeClosed(0,80).boxed().toList(),"close"));
            System.out.println("[blast] bent "+bent+" behind "+back+" taken "+taken+" flashes in a second "+most+" and "+near+" hud "+covered+"/"+hud);
            check(most<=3&&near<=3,"No more than three flashes in a second: "+most+" and "+near);
            look(game,command,WORLD,180);var other=play(game,command,WORLD,one,IntStream.range(0,20).boxed().toList(),"another-world");double outside=most(other,0,19)-light(other.firstEntry().getValue());check(outside<12,"Outside the map there is only the model: "+outside);
        } finally {
            game.runOnClient(client->{ClientCampaignHud.accept(HudPayloads.State.HIDDEN);client.options.fov().set((Integer)before[0]);client.options.cloudStatus().set((CloudStatus)before[1]);client.options.screenEffectScale().set((Double)before[3]);client.options.hideLightningFlash().set((Boolean)before[4]);client.options.vignette().set((Boolean)before[5]);if(client.gui.hud.isHidden()!=(Boolean)before[2])client.gui.hud.toggle();});
        }
    }
    private static TreeMap<Integer,BufferedImage> play(ClientGameTestContext game,Consumer<String> command,String dimension,List<int[]> blasts,java.util.Collection<Integer> ages,String name) {
        var shots=new TreeMap<Integer,BufferedImage>();var wanted=new java.util.TreeSet<>(ages);int last=blasts.stream().mapToInt(blast->blast[2]).max().orElseThrow()+LENGTH,from=game.computeOnClient(client->client.player.tickCount);
        for(int tick=0,before=-1;before<last&&!wanted.isEmpty();before=tick,tick=game.computeOnClient(client->client.player.tickCount)-from) {
            for(int i=0;i<blasts.size();i++) {
                var blast=blasts.get(i);int age=tick-blast[2],past=before-blast[2];String tag="hoi_blast_"+i;
                if(age>=0&&past<0)command.accept(String.format(Locale.ROOT,"execute in %s run summon minecraft:item_display %d 66 %d {Tags:[\"%s\"],item_display:\"fixed\",view_range:8f,width:12f,height:12f,brightness:{sky:15,block:15},item:%s,transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,6f,0f],scale:[12f,12f,12f]}}",dimension,blast[0],blast[1],tag,item(frame(age))));
                else if(age>=LENGTH&&past<LENGTH)command.accept("kill @e[tag="+tag+"]");
                else if(past>=0&&age<LENGTH&&frame(age)!=frame(past))command.accept("execute as @e[tag="+tag+"] run data merge entity @s {item:"+item(frame(age))+"}");
            }
            if(!wanted.isEmpty()&&wanted.first()<=tick){shots.put(tick,shot(game,String.format(Locale.ROOT,"%s-%03d",name,tick)));wanted.headSet(tick,true).clear();}
            else game.waitTicks(1);
        }
        command.accept("kill @e[type=minecraft:item_display]");game.waitTicks(30);return shots;
    }
    private static int frame(int age) { return age<20?age:20+(age-20)/2; }
    private static String item(int frame) { return "{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"hoi:fx/nuclear_blast_"+frame+"\"}}"; }
    private static double most(TreeMap<Integer,BufferedImage> shots,int from,int to) { return shots.subMap(from,true,to,true).values().stream().mapToDouble(MapBlastTest::light).max().orElseThrow(); }
    private static int flashes(TreeMap<Integer,BufferedImage> shots) {
        var rises=new ArrayList<Integer>();double low=light(shots.firstEntry().getValue()),high=low;boolean up=false;
        for(var shot:shots.entrySet()) {
            double now=light(shot.getValue());
            if(up){high=Math.max(high,now);if(high-now>=25){up=false;low=now;rises.add(shot.getKey());}}
            else{low=Math.min(low,now);if(now-low>=25){up=true;high=now;}}
        }
        int most=0;for(int i=0;i<rises.size();i++){int at=rises.get(i);most=Math.max(most,(int)rises.stream().filter(rise->rise>=at&&rise<at+20).count());}
        return most;
    }
    private static double light(BufferedImage image) {
        double sum=0;for(int y=0;y<image.getHeight();y+=4)for(int x=0;x<image.getWidth();x+=4){int color=image.getRGB(x,y);sum+=.2126*(color>>16&255)+.7152*(color>>8&255)+.0722*(color&255);}
        return sum*16/image.getWidth()/image.getHeight();
    }
    private static int far(int one,int other) { int most=0;for(int part=0;part<24;part+=8)most=Math.max(most,Math.abs((one>>part&255)-(other>>part&255)));return most; }
    private static int different(BufferedImage one,BufferedImage other,int least) { int count=0;for(int y=0;y<one.getHeight();y++)for(int x=0;x<one.getWidth();x++)if(far(one.getRGB(x,y),other.getRGB(x,y))>=least)count++;return count; }
    private static int swapped(BufferedImage one,BufferedImage other) { int count=0;for(int y=0;y<one.getHeight();y++)for(int x=0;x<one.getWidth();x++)if(stripe(one.getRGB(x,y))&&grass(other.getRGB(x,y))||grass(one.getRGB(x,y))&&stripe(other.getRGB(x,y)))count++;return count; }
    private static boolean stripe(int color) { return Math.max(color>>16&255,Math.max(color>>8&255,color&255))<25; }
    private static boolean grass(int color) { return (color>>8&255)>45&&(color>>8&255)-(color&255)>15; }
    private static BufferedImage shot(ClientGameTestContext game,String name) {
        try{return ImageIO.read(game.takeScreenshot("hoi-blast-"+name).toFile());}catch(IOException error){throw new UncheckedIOException(error);}
    }
    private static void look(ClientGameTestContext game,Consumer<String> command,String dimension,double yaw) {
        command.accept(String.format(Locale.ROOT,"execute as @a in %s run tp @s 500.0 85 512.0 %.2f 25",dimension,yaw));
        game.waitFor(client->client.level!=null&&client.level.dimension().identifier().toString().equals(dimension)&&client.gui.screen()==null&&Math.abs(net.minecraft.util.Mth.wrapDegrees(client.gameRenderer.mainCamera().yRot()-yaw))<.01&&Math.abs(client.gameRenderer.mainCamera().position().z-512)<.01);game.waitTicks(10);
    }
    private static void check(boolean passed,String message){if(!passed)throw new AssertionError(message);}
}
