package dev.hoi.client.map.scene;

import com.google.gson.Gson;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.map.MapAtlasScene;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;

public final class SceneStripeRenderTest {
    private record Entity(String add,String data) {}
    private record Scene(double x,double y,double z,float pitch,int x0,int z0,List<String> blocks,List<List<List<Integer>>> ground,List<MapAtlasScene.Box> boxes,List<Entity> entities,List<MapAtlasScene.Box> stripes) {}
    private static final int GROUND=57,SEA=65,IDS=1_000_000;
    private SceneStripeRenderTest() {}
    public static void run(ClientGameTestContext game,TestSingleplayerContext world) {
        var folder=Path.of(System.getenv("HOI_AGENCY_OPERATION_PREVIEW")).resolveSibling("map-stripe-source-fixtures");var server=world.getServer();
        for(String command:List.of("gamerule minecraft:send_command_feedback false","gamerule minecraft:random_tick_speed 0","time set noon","weather clear","gamemode spectator @a"))server.runCommand(command);
        double effect=game.computeOnClient(client->client.options.fovEffectScale().get());game.getInput().resizeWindow(2560,1440);game.setScreen(()->null);
        game.runOnClient(client->{client.options.guiScale().set(2);client.options.fov().set(70);client.options.fovEffectScale().set(0.0);ClientCampaignHud.accept(HudPayloads.State.HIDDEN);SceneRenderer.clear();});
        Scene previous=null;var shownIds=new ArrayList<Integer>();
        try(var files=Files.list(folder)) {
            var sources=files.filter(file->file.toString().endsWith(".json")).sorted().toList();if(sources.isEmpty())throw new AssertionError("Run the server scenes first: "+folder);
            for(var source:sources) {
                String name=source.getFileName().toString().replace(".json","");var scene=new Gson().fromJson(Files.readString(source),Scene.class);var last=previous;
                server.runCommand(String.format(Locale.ROOT,"tp @a %.3f %.3f %.3f 180 %.1f",scene.x(),scene.y()-1.62,scene.z(),scene.pitch()));
                game.waitFor(client->client.player!=null&&Math.abs(client.player.getEyeY()-scene.y())<.01&&Math.abs(client.player.getX()-scene.x())<.01);
                server.runOnServer(running->{if(last!=null)place(running.overworld(),last,true);place(running.overworld(),scene,false);});
                game.runOnClient(client->{
                    SceneRenderer.clear();var connection=client.getConnection();if(!shownIds.isEmpty())new ClientboundRemoveEntitiesPacket(shownIds.stream().mapToInt(Integer::intValue).toArray()).handle(connection);shownIds.clear();
                    for(var entity:scene.entities()) {
                        var add=decode(client,entity.add(),ClientboundAddEntityPacket.STREAM_CODEC);var data=decode(client,entity.data(),ClientboundSetEntityDataPacket.STREAM_CODEC);int id=IDS+shownIds.size();shownIds.add(id);
                        new ClientboundAddEntityPacket(id,UUID.randomUUID(),add.getX(),add.getY(),add.getZ(),add.getXRot(),add.getYRot(),add.getType(),add.getData(),add.getMovement(),add.getYHeadRot()).handle(connection);
                        new ClientboundSetEntityDataPacket(id,data.packedItems()).handle(connection);
                    }
                    show(client,scene,List.of());
                });
                var lit=server.computeOnServer(running->lit(running.overworld(),scene));game.waitFor(client->lit.isDone(),1200);game.waitTicks(2);
                world.getConnection().waitForClientboundPackets();world.getConnection().waitForChunksRender();game.waitTicks(10);
                var bare=read(game.takeScreenshot("hoi-stripes-"+name+"-bare-gui2"));game.runOnClient(client->show(client,scene,scene.stripes()));game.waitTicks(3);
                boolean band=scene.stripes().stream().anyMatch(box->box.material()==MapAtlasScene.Material.BAND);if(band)game.waitFor(client->Math.abs(Math.sin(Util.getMillis()*.0025))<.15);
                var shown=read(game.takeScreenshot("hoi-stripes-"+name+"-gui2"));if(band)banded(game,name,scene,bare,shown);else painted(game,name,scene,bare,shown);
                if(scene.stripes().stream().anyMatch(box->box.material()==MapAtlasScene.Material.RUINS)) {
                    long from=Util.getMillis();game.waitFor(client->Util.getMillis()-from>=1000);var later=read(game.takeScreenshot("hoi-stripes-"+name+"-later-gui2"));int moved=0;
                    for(int y=0;y<shown.getHeight();y++)for(int x=0;x<shown.getWidth();x++)if(change(shown.getRGB(x,y),later.getRGB(x,y))>24)moved++;
                    if(moved<shown.getWidth()*shown.getHeight()/20)throw new AssertionError("Ruined land keeps moving: "+moved);
                }
                previous=scene;
            }
        }catch(IOException failure){throw new UncheckedIOException(failure);}
        finally{game.runOnClient(client->{SceneRenderer.clear();client.options.fovEffectScale().set(effect);});}
    }
    private static void painted(ClientGameTestContext game,String name,Scene scene,BufferedImage bare,BufferedImage shown) {
        int width=shown.getWidth(),height=shown.getHeight();var colors=new int[width*height];var near=new BitSet(width*height);
        var areas=game.computeOnClient(client->{
            var camera=client.gameRenderer.mainCamera();var projection=camera.getViewRotationProjectionMatrix(new org.joml.Matrix4f());var result=new ArrayList<int[]>();
            for(var box:covered(scene)) {
                double y=box.y()+box.sy();var first=SceneArrowMesh.screen(projection,camera.position(),camera.forwardVector(),box.x(),y,box.z(),width,height);var second=SceneArrowMesh.screen(projection,camera.position(),camera.forwardVector(),box.x()+box.sx(),y,box.z()+box.sz(),width,height);
                result.add(new int[]{Math.round(Math.min(first[0],second[0])),Math.round(Math.min(first[1],second[1])),Math.round(Math.max(first[0],second[0])),Math.round(Math.max(first[1],second[1])),box.color()});
            }
            return result;
        });
        for(var area:areas)for(int y=Math.max(0,area[1]-3);y<Math.min(height,area[3]+3);y++)for(int x=Math.max(0,area[0]-3);x<Math.min(width,area[2]+3);x++) {
            near.set(y*width+x);if(y>=area[1]&&y<area[3]&&x>=area[0]&&x<area[2])colors[y*width+x]=area[4];
        }
        var seen=new TreeMap<Integer,int[]>();int stray=0;
        for(int y=0;y<height;y++)for(int x=0;x<width;x++) {
            int at=y*width+x,before=bare.getRGB(x,y),after=shown.getRGB(x,y),change=change(before,after);
            if(!near.get(at)){if(change>24)stray++;continue;}
            if(colors[at]==0)continue;var counts=seen.computeIfAbsent(colors[at],color->new int[3]);counts[0]++;if(change<=6)continue;counts[1]++;int toward=0;
            for(int shift:new int[]{0,8,16})toward+=((after>>shift&255)-(before>>shift&255))*((colors[at]>>shift&255)-(before>>shift&255));
            if(toward>0)counts[2]++;
        }
        System.out.println("[stripes] "+name+" stray "+stray+" "+seen.entrySet().stream().map(entry->Integer.toHexString(entry.getKey())+"="+Arrays.toString(entry.getValue())).toList());
        for(var entry:seen.entrySet())if(entry.getValue()[1]<entry.getValue()[0]*.15||entry.getValue()[2]<entry.getValue()[1]*.9)throw new AssertionError("Every area of "+name+" shows stripes of its own colour: "+Integer.toHexString(entry.getKey())+" "+Arrays.toString(entry.getValue()));
        if(seen.isEmpty()||stray>width*height/500)throw new AssertionError("Only the striped areas of "+name+" change: "+stray);
    }
    private static void banded(ClientGameTestContext game,String name,Scene scene,BufferedImage bare,BufferedImage shown) {
        int width=shown.getWidth(),height=shown.getHeight();var near=new BitSet(width*height);var water=new BitSet(width*height);
        game.runOnClient(client->{
            var camera=client.gameRenderer.mainCamera();var projection=camera.getViewRotationProjectionMatrix(new org.joml.Matrix4f());
            for(var box:covered(scene)) {
                float left=width,top=height,right=0,bottom=0;var area=box.material()==MapAtlasScene.Material.BAND?near:water;
                for(int corner=0;corner<8;corner++) {
                    var point=SceneArrowMesh.screen(projection,camera.position(),camera.forwardVector(),box.x()+(corner&1)*box.sx(),box.y()+(corner>>1&1)*box.sy(),box.z()+(corner>>2)*box.sz(),width,height);
                    if(point==null){right=0;break;}
                    left=Math.min(left,point[0]);right=Math.max(right,point[0]);top=Math.min(top,point[1]);bottom=Math.max(bottom,point[1]);
                }
                int first=Math.max(0,(int)left-3),last=Math.min(width,(int)right+4);
                for(int y=Math.max(0,(int)top-3);y<Math.min(height,(int)bottom+4);y++)if(first<last)area.set(y*width+first,y*width+last);
            }
        });
        int changed=0,stray=0;
        for(int y=0;y<height;y++)for(int x=0;x<width;x++)if(change(bare.getRGB(x,y),shown.getRGB(x,y))>24){if(near.get(y*width+x))changed++;else if(!water.get(y*width+x))stray++;}
        System.out.println("[band] "+name+" near "+near.cardinality()+" changed "+changed+" stray "+stray);
        if(changed<near.cardinality()/10||stray>width*height/500)throw new AssertionError("Only the border of "+name+" carries a band: "+changed+" of "+near.cardinality()+", stray "+stray);
    }
    private static List<MapAtlasScene.Box> covered(Scene scene) {
        var result=new ArrayList<MapAtlasScene.Box>();var surface=scene.ground().get(SEA-GROUND);
        for(int z=0;z<surface.size();z++) {
            var row=surface.get(z);int x=scene.x0();
            for(int run=0;run<row.size();x+=row.get(run),run+=2)if(state(scene.blocks().get(row.get(run+1))).is(Blocks.WATER))result.add(new MapAtlasScene.Box(x,SEA,scene.z0()+z,row.get(run),1,1,0,MapAtlasScene.Material.WATER));
        }
        result.addAll(scene.stripes());return result;
    }
    private static int change(int first,int second) {return Math.abs((first>>16&255)-(second>>16&255))+Math.abs((first>>8&255)-(second>>8&255))+Math.abs((first&255)-(second&255));}
    private static void place(ServerLevel level,Scene scene,boolean clear) {
        var states=scene.blocks().stream().map(SceneStripeRenderTest::state).toList();
        for(int y=0;y<scene.ground().size();y++)for(int z=0;z<scene.ground().get(y).size();z++) {
            var row=scene.ground().get(y).get(z);int x=scene.x0();
            for(int run=0;run<row.size();run+=2)for(int left=row.get(run);left>0;left--)level.setBlock(new BlockPos(x++,GROUND+y,scene.z0()+z),clear?Blocks.AIR.defaultBlockState():states.get(row.get(run+1)),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE);
        }
    }
    private static CompletableFuture<Void> lit(ServerLevel level,Scene scene) {
        var light=level.getChunkSource().getLightEngine();var tasks=new ArrayList<CompletableFuture<?>>();int depth=scene.ground().getFirst().size(),width=0;
        for(int run=0;run<scene.ground().getFirst().getFirst().size();run+=2)width+=scene.ground().getFirst().getFirst().get(run);
        for(int x=scene.x0()>>4;x<=scene.x0()+width-1>>4;x++)for(int z=scene.z0()>>4;z<=scene.z0()+depth-1>>4;z++)tasks.add(light.waitForPendingTasks(x,z));
        return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new));
    }
    private static BlockState state(String text) {try{return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK,text,false).blockState();}catch(com.mojang.brigadier.exceptions.CommandSyntaxException failure){throw new IllegalArgumentException(text,failure);}}
    private static <P> P decode(Minecraft client,String text,StreamCodec<? super RegistryFriendlyByteBuf,P> codec) {
        var buffer=new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(Base64.getDecoder().decode(text)),client.level.registryAccess());try{return codec.decode(buffer);}finally{buffer.release();}
    }
    private static List<MapAtlasScene.Page> pages(Minecraft client,List<MapAtlasScene.Box> boxes) {
        var id=UUID.randomUUID();String dimension=client.level.dimension().identifier().toString();int count=Math.max(1,Math.ceilDiv(boxes.size(),MapAtlasScene.PAGE_SIZE));var result=new ArrayList<MapAtlasScene.Page>();
        for(int index=0;index<count;index++)result.add(new MapAtlasScene.Page(id,dimension,index,count,boxes.subList(index*MapAtlasScene.PAGE_SIZE,Math.min(boxes.size(),(index+1)*MapAtlasScene.PAGE_SIZE))));
        return result;
    }
    private static void show(Minecraft client,Scene scene,List<MapAtlasScene.Box> added) {
        var boxes=new ArrayList<>(scene.boxes());var stripes=new ArrayList<MapAtlasScene.Box>();for(var box:added)(box.material()==MapAtlasScene.Material.BAND?boxes:stripes).add(box);
        for(var page:pages(client,boxes))SceneRenderer.receive(page);for(var page:pages(client,stripes))SceneRenderer.receiveStripes(page);
    }
    private static BufferedImage read(Path path) {try{return javax.imageio.ImageIO.read(path.toFile());}catch(IOException failure){throw new UncheckedIOException(failure);}}
}
