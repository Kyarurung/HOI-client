package dev.hoi.client.map.scene;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class SceneMapModelTest {
    private static final double SPACING=5;
    private static final float SIZE=2.6f;
    private static final String TAG="hoi_map_model_preview";
    private static final int COLUMNS=6,PAGE=18;
    private static final List<String> SHARED=Stream.of("army/infantry","army/militia","army/mountaineer","army/marine","army/airborne","army/special_forces","army/motorized_infantry",
            "army/mechanized_infantry","army/light_tank","army/tank","army/artillery","army/self_propelled_artillery","army/anti_tank","army/air_defense","army/transport",
            "map/terrain/city","building/radar_station","building/naval_base","building/air_base").map(id->"hoi:"+id).toList();
    private record Page(String name,List<String> items) {}
    private SceneMapModelTest() {}
    public static void run(ClientGameTestContext context,Consumer<String> command) {
        int scale=context.computeOnClient(client->client.options.guiScale().get());
        boolean hidden=context.computeOnClient(client->client.gui.hud.isHidden());
        try {
            context.setScreen(()->null);
            command.accept("gamerule minecraft:send_command_feedback false");
            command.accept("time set noon");
            command.accept("weather clear");
            command.accept("gamemode spectator @a");
            context.runOnClient(client->{
                client.options.guiScale().set(2);
                if(!client.gui.hud.isHidden())client.gui.hud.toggle();
            });
            var pages=context.computeOnClient(SceneMapModelTest::pages);
            for(int g=0;g<pages.size();g++) {
                var page=pages.get(g);
                int x0=g*96,rows=(page.items().size()+COLUMNS-1)/COLUMNS;
                double width=(COLUMNS-1)*SPACING,depth=(rows-1)*SPACING;
                double cameraZ=depth+5.5+Math.max(0,width-20)*.35,cameraY=72+depth*.15;
                double pitch=Math.toDegrees(Math.atan2(cameraY+1.62-65.5,cameraZ-depth/2));
                command.accept(String.format(Locale.ROOT,"tp @a %.2f %.2f %.2f 180 %.2f",x0+width/2,cameraY,cameraZ,pitch));
                context.waitTicks(20);
                command.accept("fill "+(x0-8)+" 63 -8 "+(x0+40)+" 63 "+(int)(depth+30)+" minecraft:smooth_stone strict");
                command.accept("fill "+(x0-8)+" 64 -8 "+(x0+40)+" 72 "+(int)(depth+30)+" minecraft:air strict");
                context.waitFor(client->client.level!=null&&client.level.getBlockState(new net.minecraft.core.BlockPos(x0,63,0)).is(net.minecraft.world.level.block.Blocks.SMOOTH_STONE));
                for(int i=0;i<page.items().size();i++) {
                    String item=page.items().get(i);
                    float[] box=context.computeOnClient(client->bounds(client,item));
                    float extent=Math.max(box[3]-box[0],Math.max(box[4]-box[1],box[5]-box[2]));
                    float s=SIZE*16/extent;
                    float tx=-s*((box[0]+box[3])/32-.5f),ty=-s*(box[1]/16-.5f),tz=-s*((box[2]+box[5])/32-.5f);
                    double x=x0+(i%COLUMNS)*SPACING,z=(i/COLUMNS)*SPACING,top=64+s*(box[4]-box[1])/16;
                    command.accept(String.format(Locale.ROOT,"summon minecraft:item_display %.3f 64 %.3f {Tags:[\"%s\"],item:{id:\"minecraft:paper\",count:1,components:{\"minecraft:item_model\":\"%s\"}},item_display:\"fixed\",transformation:{translation:[%.5ff,%.5ff,%.5ff],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],scale:[%.5ff,%.5ff,%.5ff]},brightness:{block:15,sky:15}}",
                            x,z,TAG,item,tx,ty,tz,s,s,s));
                    label(command,x,top+.55,z,item.substring(4));
                }
                for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})) {
                    context.getInput().resizeWindow(size[0],size[1]);
                    context.waitTicks(20);
                    SceneSurfaceRenderChecks.checkPixels(context.takeScreenshot("hoi-map-models-"+page.name()+"-"+size[0]+"-gui2"),false);
                }
                command.accept("kill @e[tag="+TAG+"]");
            }
        } finally {
            command.accept("kill @e[tag="+TAG+"]");
            context.runOnClient(client->{
                client.options.guiScale().set(scale);
                if(client.gui.hud.isHidden()!=hidden)client.gui.hud.toggle();
            });
        }
    }
    private static List<Page> pages(Minecraft client) {
        var groups=new LinkedHashMap<String,Collection<String>>();
        groups.put("shared",SHARED);
        var routes=read(client,Identifier.fromNamespaceAndPath("hoi","map_models/routes.json"));
        for(String key:List.of("army","navy","air","building","city","ambient","tree","treeByTerrain"))if(routes.has(key))
            for(var row:routes.getAsJsonArray(key))groups.computeIfAbsent(key,k->new LinkedHashSet<>()).add(row.getAsJsonObject().get("item").getAsString());
        groups.put("landmark",client.getResourceManager().listResources("items/map/city/landmark",id->id.getNamespace().equals("hoi")).keySet().stream()
                .map(id->"hoi:"+id.getPath().substring("items/".length(),id.getPath().length()-".json".length())).sorted().toList());
        var pages=new ArrayList<Page>();
        groups.forEach((name,items)->{
            var all=List.copyOf(items);
            for(int i=0;i<all.size();i+=PAGE)pages.add(new Page(name+"-"+(i/PAGE+1),all.subList(i,Math.min(i+PAGE,all.size()))));
        });
        return pages;
    }
    private static void label(Consumer<String> command,double x,double y,double z,String text) {
        command.accept(String.format(Locale.ROOT,"summon minecraft:text_display %.3f %.3f %.3f {Tags:[\"%s\"],text:\"%s\",billboard:\"center\",background:1610612736,transformation:{translation:[0f,0f,0f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],scale:[.7f,.7f,.7f]},brightness:{block:15,sky:15}}",x,y,z,TAG,text));
    }
    private static float[] bounds(Minecraft client,String item) {
        var id=Identifier.parse(item);
        String model=read(client,Identifier.fromNamespaceAndPath(id.getNamespace(),"items/"+id.getPath()+".json")).getAsJsonObject("model").get("model").getAsString();
        for(int depth=0;depth<8;depth++) {
            var target=Identifier.parse(model);
            var json=read(client,Identifier.fromNamespaceAndPath(target.getNamespace(),"models/"+target.getPath()+".json"));
            if(json.has("elements")) {
                float[] box={Float.MAX_VALUE,Float.MAX_VALUE,Float.MAX_VALUE,-Float.MAX_VALUE,-Float.MAX_VALUE,-Float.MAX_VALUE};
                for(var value:json.getAsJsonArray("elements")) {
                    var element=value.getAsJsonObject();
                    for(int axis=0;axis<3;axis++) {
                        box[axis]=Math.min(box[axis],element.getAsJsonArray("from").get(axis).getAsFloat());
                        box[axis+3]=Math.max(box[axis+3],element.getAsJsonArray("to").get(axis).getAsFloat());
                    }
                }
                if(box[0]>=box[3])throw new AssertionError("Map model has no cubes: "+item);
                return box;
            }
            if(!json.has("parent"))throw new AssertionError("Map model has neither cubes nor parent: "+item);
            model=json.get("parent").getAsString();
        }
        throw new AssertionError("Map model parent chain is too deep: "+item);
    }
    private static JsonObject read(Minecraft client,Identifier id) {
        var resource=client.getResourceManager().getResource(id).orElseThrow(()->new AssertionError("Missing map model resource "+id));
        try(var reader=resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch(java.io.IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }
}
