package dev.hoi.client.map.scene;

import java.nio.file.Path;
import java.util.Locale;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

public final class SceneNuclearBlastTest {
    private SceneNuclearBlastTest() {}
    private static String item(int frame) {return "item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"hoi:fx/nuclear_blast_"+frame+"\"}}";}
    private static void summon(Consumer<String> command,double x,double y,double z,String tag,String item,int size,String light) {
        command.accept(String.format(Locale.ROOT,"summon minecraft:item_display %s %s %s {Tags:[\"hoi_blast_preview\",\"%s\"],%s,item_display:\"fixed\",transformation:{translation:[0f,%sf,0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],scale:[%df,%df,%df]},width:%df,height:%df,view_range:8f%s}",
                x,y,z,tag,item,size/2.0,size,size,size,size,size,light));
    }
    private static double changed(Path before,Path after) {
        try {
            var a=javax.imageio.ImageIO.read(before.toFile());var b=javax.imageio.ImageIO.read(after.toFile());int count=0;
            for(int y=360;y<680;y++)for(int x=820;x<1100;x++) {
                int p=a.getRGB(x,y),q=b.getRGB(x,y);
                if(Math.abs((p>>16&255)-(q>>16&255))+Math.abs((p>>8&255)-(q>>8&255))+Math.abs((p&255)-(q&255))>48)count++;
            }
            return count/(320.0*280);
        } catch(java.io.IOException error) {throw new java.io.UncheckedIOException(error);}
    }
    private static Path shot(ClientGameTestContext context,String name) {context.waitTicks(5);return context.takeScreenshot("hoi-nuclear-blast-"+name+"-1920x1080-gui2");}
    public static void run(ClientGameTestContext context,Consumer<String> command) {
        int scale=context.computeOnClient(client->client.options.guiScale().get());
        boolean hidden=context.computeOnClient(client->client.gui.hud.isHidden());
        context.setScreen(()->null);
        context.getInput().resizeWindow(1920,1080);
        context.runOnClient(client->{
            client.options.guiScale().set(2);if(!client.gui.hud.isHidden())client.gui.hud.toggle();
            for(int frame=0;frame<60;frame++)for(String kind:new String[]{"items","models"})
                if(client.getResourceManager().getResource(net.minecraft.resources.Identifier.fromNamespaceAndPath("hoi",kind+"/fx/nuclear_blast_"+frame+".json")).isEmpty())throw new AssertionError("Missing blast frame "+kind+" "+frame);
        });
        for(String setup:new String[]{"gamerule minecraft:send_command_feedback false","time set noon","weather clear","gamemode spectator @a"})command.accept(setup);
        try {
            var scene=SceneTransportModelTest.atlas(context,command);var data=scene.getAsJsonObject("scenes").getAsJsonObject("ARMY");
            var capital=data.getAsJsonArray("capital");double x=capital.get(0).getAsDouble(),z=capital.get(1).getAsDouble();
            int province=0,cells=0;double sumX=0,sumZ=0;
            for(var value:scene.getAsJsonArray("provinces")){var cell=value.getAsJsonArray();if(cell.get(0).getAsInt()==(int)x&&cell.get(1).getAsInt()==(int)z)province=cell.get(2).getAsInt();}
            for(var value:scene.getAsJsonArray("provinces")){var cell=value.getAsJsonArray();if(cell.get(2).getAsInt()==province){sumX+=cell.get(0).getAsInt()+.5;sumZ+=cell.get(1).getAsInt()+.5;cells++;}}
            double blastX=sumX/cells,blastZ=sumZ/cells,ground=66;
            for(var value:data.getAsJsonArray("relief")){var cell=value.getAsJsonArray();if(cell.get(0).getAsInt()==(int)blastX&&cell.get(1).getAsInt()==(int)blastZ)ground=Math.max(ground,cell.get(3).getAsInt()+1);}
            var placed=new java.util.HashSet<String>();
            for(var value:data.getAsJsonArray("unitCounters")) {
                var unit=value.getAsJsonObject();String type=unit.get("type").getAsString();
                if(type.startsWith("navy_")||!placed.add(unit.get("x")+"/"+unit.get("z")))continue;
                summon(command,unit.get("x").getAsDouble(),unit.get("y").getAsDouble(),unit.get("z").getAsDouble(),"hoi_blast_unit","item:{id:\"minecraft:iron_block\",count:1,components:{\"minecraft:item_model\":\"hoi:army/"+type+"\"}}",3,",brightness:{sky:15,block:0}");
            }
            if(placed.isEmpty())throw new AssertionError("The blast needs division models for scale");
            String entry="tp @a "+x+" 96 "+z+" 180 90",oblique="tp @a "+blastX+" "+(ground+24)+" "+(blastZ+20)+" 180 50";
            command.accept(entry);context.waitTicks(40);var above=shot(context,"before-entry");
            command.accept(oblique);context.waitTicks(20);var beside=shot(context,"before-oblique");
            command.accept(entry);summon(command,blastX,ground,blastZ,"hoi_blast",item(0),12,"");context.waitTicks(20);
            for(int tick:new int[]{12,36,62}) {
                command.accept("data merge entity @e[tag=hoi_blast,limit=1] {"+item(tick<20?tick:20+(tick-20)/2)+"}");
                double share=changed(above,shot(context,"entry-tick"+tick));if(share<.1)throw new AssertionError("The blast is not visible from the map entry height at tick "+tick+": "+share);
            }
            command.accept("data merge entity @e[tag=hoi_blast,limit=1] {"+item(28)+"}");command.accept(oblique);context.waitTicks(20);
            double share=changed(beside,shot(context,"oblique-tick36"));if(share<.1)throw new AssertionError("The blast is not visible from an oblique view: "+share);
            command.accept("kill @e[tag=hoi_blast]");context.waitTicks(5);
            share=changed(beside,shot(context,"removed"));if(share>.02)throw new AssertionError("The finished blast left pixels on the map: "+share);
        } finally {
            command.accept("kill @e[tag=hoi_blast_preview]");
            context.runOnClient(client->{SceneRenderer.clear();client.options.guiScale().set(scale);if(client.gui.hud.isHidden()!=hidden)client.gui.hud.toggle();});
        }
    }
}
