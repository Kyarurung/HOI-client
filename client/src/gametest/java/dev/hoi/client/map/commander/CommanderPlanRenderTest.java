package dev.hoi.client.map.commander;

import com.google.gson.Gson;
import com.mojang.blaze3d.platform.InputConstants;
import dev.hoi.client.ClientCampaignHud;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.scene.*;
import dev.hoi.client.screen.map.MapCursor;
import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.commander.CommanderOrderPayloads.*;
import dev.hoi.protocol.hud.HudPayloads;
import dev.hoi.protocol.map.MapAtlasScene;
import dev.hoi.protocol.menu.MenuView;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class CommanderPlanRenderTest {
    private record Scene(String name,String hint,List<PlanPresentation> plans,List<PlanPresentation> drafts,List<MapAtlasScene.Box> boxes) {}
    private record Fixture(int x,int z,List<String> ground,List<Scene> scenes,String armies,String groups) {
        Scene scene(String name){return scenes.stream().filter(scene->scene.name().equals(name)).findFirst().orElseThrow(()->new AssertionError("Missing server plan scene "+name));}
    }
    private record Shot(String scene,String tool,double x,double z,double height) {}
    private static final int SURFACE=64;
    private static final double PITCH=72;
    private static final Map<Character,String> GROUND=Map.of('.',"blue_terracotta",'A',"light_gray_concrete",'B',"smooth_stone",'C',"andesite",'D',"red_terracotta",'E',"brown_terracotta",'F',"granite",'G',"green_terracotta",'H',"moss_block",'I',"green_concrete");
    private static final List<Shot> SHOTS=List.of(
        new Shot("front-tool","LAND/FRONT",263,93,14),new Shot("front-drawing","LAND/FRONT",263,93,14),new Shot("front","",263,93,14),
        new Shot("offensive-tool","LAND/OFFENSIVE/OBJECTIVE",262,85,26),new Shot("offensive-drawing","LAND/OFFENSIVE/OBJECTIVE",262.5,91.5,14),new Shot("offensive","",262.5,91.5,14),
        new Shot("spearhead-drawing","LAND/SPEARHEAD/OBJECTIVE",258,88.5,18),new Shot("spearhead","",258,88.5,18),
        new Shot("fallback-drawing","LAND/FALLBACK",262.5,94,14),new Shot("fallback","",262.5,94,14),
        new Shot("fallback-long-drawing","LAND/FALLBACK",265.5,102,16),new Shot("fallback-long","",265.5,102,16),
        new Shot("group-front-drawing","LAND/FRONT",263,93,14),new Shot("group-front","",263,93,14),
        new Shot("group-offensive-drawing","LAND/OFFENSIVE/OBJECTIVE",262,82,30),new Shot("group-offensive","",262,82,30),
        new Shot("area","",264,98,26),new Shot("area-tool","LAND/AREA_STATES",264,98,26));
    private CommanderPlanRenderTest() {}
    public static void run(ClientGameTestContext game,MenuView menu,TestServerContext server){
        Fixture map;try{map=new Gson().fromJson(Files.readString(Path.of(System.getenv("HOI_COMMANDER_PREVIEW"),"land-plan-scenes.json")),Fixture.class);}catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}
        var armies=new Snapshot(map.armies()).view();var groups=new Snapshot(map.groups()).view();
        server.runCommand("gamerule minecraft:send_command_feedback false");server.runCommand("time set noon");server.runCommand("weather clear");server.runCommand("gamemode spectator @a");look(game,server,SHOTS.getFirst());
        server.runOnServer(running->{var level=running.overworld();for(int z=0;z<map.ground().size();z++)for(int x=0;x<map.ground().get(z).length();x++)level.setBlock(new BlockPos(map.x()+x,SURFACE-1,map.z()+z),BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(GROUND.get(map.ground().get(z).charAt(x)))).defaultBlockState(),2);});
        game.waitFor(client->client.level.hasChunk(map.x()>>4,map.z()>>4)&&client.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,map.x()+map.ground().getFirst().length()-1,map.z()+map.ground().size()-1)==SURFACE);
        var commands=new ArrayList<Command>();var drafts=new ArrayDeque<Scene>();
        try{
            for(int[] size:List.of(new int[]{2560,1440},new int[]{1280,720})){
                game.getInput().resizeWindow(size[0],size[1]);String suffix="-"+size[0]+"x"+size[1]+"-gui2";
                for(var shot:SHOTS){
                    var scene=map.scene(shot.scene());if(size[0]<2560&&!Set.of("front-drawing","offensive","group-offensive").contains(scene.name()))continue;
                    look(game,server,shot);prepare(game,menu,map,shot.scene().startsWith("group")?groups:armies,scene,shot.tool(),commands,drafts);
                    var empty=read(game.takeScreenshot("hoi-plan-"+scene.name()+"-empty"+suffix));game.runOnClient(client->show(client.level.dimension().identifier().toString(),scene.boxes(),scene.plans()));game.waitTicks(3);
                    if(scene.drafts().isEmpty()){picture(empty,game,scene.name()+suffix);continue;}
                    var line=scene.drafts().getFirst().lines().getFirst().points();var path=new ArrayList<double[]>();for(int i=0;i<=8;i++)path.add(screen(game,line.get(i*(line.size()-1)/8)));
                    game.runOnClient(client->{var screen=client.gui.screen();if(!screen.mouseClicked(right(path.getFirst()),false)||!CommanderPlanDraft.active())throw new AssertionError("A right press starts the "+scene.name()+" line: "+CommanderOrders.gestureContext()+" "+CommanderOrders.ready()+" "+commands+" "+Arrays.toString(path.getFirst())+" "+CommanderPanels.hits().stream().filter(hit->hit.contains(path.getFirst()[0],path.getFirst()[1])).toList());for(var at:path)screen.mouseDragged(right(at),0,0);if(!CommanderPlanDraft.active()||!CommanderPlanDraft.plans().stream().map(PlanPresentation::id).toList().equals(List.of("magnet")))throw new AssertionError("The cursor line shows until the server line arrives: "+CommanderPlanDraft.plans());});
                    game.getInput().setCursorPos(path.getLast()[0]*2,path.getLast()[1]*2);game.waitTicks(8);
                    game.runOnClient(client->{
                        if(!CommanderPlanDraft.plans().equals(scene.drafts()))throw new AssertionError("Only the server line shows while drawing: "+CommanderPlanDraft.plans()+" "+CommanderPlanDraft.active()+" "+CommanderOrders.gestureContext()+" "+commands);
                        if(!scene.hint().isEmpty()&&!CommanderOrders.toolbarHint().equals(scene.hint()))throw new AssertionError("The dragged line shows how many divisions it takes: "+CommanderOrders.toolbarHint());
                    });
                    picture(empty,game,scene.name()+suffix);
                    game.runOnClient(client->{client.gui.screen().mouseReleased(right(path.getLast()));if(commands.size()!=1||!commands.getFirst().action().equals("MAP")||commands.getFirst().rays().size()<2)throw new AssertionError("Releasing the drag sends the drawn rays once: "+commands);if(CommanderPlanDraft.active()||!CommanderPlanDraft.plans().isEmpty())throw new AssertionError("The drawn line leaves the map after the release");});
                }
            }
            pointed(game,menu,map,server,armies,commands,drafts);
        }finally{game.runOnClient(client->{CommanderPlanDraft.draftObserver=null;CommanderOrders.commandObserver=null;CommanderOrders.selectionObserver=null;CommanderHud.reset();SceneRenderer.clear();});game.setScreen(()->null);}
    }
    private static void pointed(ClientGameTestContext game,MenuView menu,Fixture map,TestServerContext server,View armies,List<Command> commands,Deque<Scene> drafts){
        game.getInput().resizeWindow(2560,1440);var scene=map.scene("offensive");var shot=new Shot("offensive","",262.5,91.5,14);look(game,server,shot);
        var arrow=scene.plans().getLast();var body=arrow.lines().getLast().points();var front=scene.plans().getFirst();
        for(var state:List.of("hover","delete","edit","execute")){
            String tool=switch(state){case "delete"->"LAND/DELETE_PLAN";case "edit"->"LAND/EDIT_PLAN";case "execute"->"LAND/EXECUTE_PLAN";default->"";};
            prepare(game,menu,map,armies,scene,tool,commands,drafts);
            var plans=state.equals("execute")?scene.plans().stream().map(plan->new PlanPresentation(plan.id(),plan.owner(),plan.parent(),plan.divisions(),true,plan.marked(),plan.lines())).toList():scene.plans();
            game.runOnClient(client->show(client.level.dimension().identifier().toString(),List.of(),plans));game.waitTicks(2);
            boolean line=state.equals("delete")||state.equals("edit");var spots=front.lines().getFirst().points();var at=screen(game,line?spots.get(spots.size()/4):body.get(body.size()/3));game.getInput().setCursorPos(at[0]*2,at[1]*2);game.waitTicks(3);
            String expected=line?front.id():arrow.id();game.runOnClient(client->{if(!CommanderPlanOverlay.hovered().equals(expected))throw new AssertionError("The cursor takes the plan line below it: "+CommanderPlanOverlay.hovered()+" / "+expected);});
            game.takeScreenshot("hoi-plan-"+state+"-2560x1440-gui2");
        }
    }
    private static void look(ClientGameTestContext game,TestServerContext server,Shot shot){
        server.runCommand(String.format(Locale.ROOT,"tp @a %.3f %.3f %.3f 180 %.1f",shot.x(),SURFACE+shot.height()-1.62,shot.z()+shot.height()/Math.tan(Math.toRadians(PITCH)),PITCH));
        game.waitFor(client->client.player!=null&&Math.abs(client.player.getEyeY()-SURFACE-shot.height())<.01&&Math.abs(client.player.getX()-shot.x())<.01);game.waitTicks(4);
    }
    private static void prepare(ClientGameTestContext game,MenuView menu,Fixture map,View source,Scene scene,String tool,List<Command> commands,Deque<Scene> drafts){
        game.setScreen(()->null);commands.clear();drafts.clear();drafts.add(scene);
        game.runOnClient(client->{
            client.options.guiScale().set(2);client.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);CommanderHud.reset();AgencyHud.reset();SceneRenderer.clear();CommanderOrders.reset();ClientCampaignHud.accept(HudPayloads.State.of("KOR",menu.hud()));
            CommanderOrders.selectionObserver=selection->{};CommanderOrders.commandObserver=commands::add;CommanderPlanDraft.draftObserver=draft->CommanderPlanDraft.accept(new DraftPlans(draft.token(),draft.sequence(),drafts.getFirst().hint(),drafts.getFirst().drafts()));
            String dimension=client.level.dimension().identifier().toString();CommanderHud.accept(new View("KOR",dimension,Mode.ARMY,source.cards(),source.wings()));
            var mode=scene.name().startsWith("group")?Mode.ARMY_GROUP:Mode.ASSIGN_ARMY;CommanderPanels.select(source.cards().stream().filter(card->card.role()==mode).map(Card::id).sorted().findFirst().orElseThrow(),false);
            CommanderOrders.accept(new Context(UUID.randomUUID().toString(),10,"KOR",dimension,tool));borders(map,dimension);
        });
        game.setScreen(MapCursor::new);game.getInput().setCursorPos(client(game,true)*.5,client(game,false)*.03);game.waitTicks(4);
    }
    private static int client(ClientGameTestContext game,boolean width){return game.computeOnClient(client->width?client.getWindow().getWidth():client.getWindow().getHeight());}
    private static void show(String dimension,List<MapAtlasScene.Box> boxes,List<PlanPresentation> plans){SceneRenderer.receivePlans("KOR",new MapAtlasScene.Page(UUID.randomUUID(),dimension,0,1,boxes),List.of(),List.of(),plans);}
    private static void borders(Fixture map,String dimension){
        var boxes=new ArrayList<MapAtlasScene.Box>();var ground=map.ground();
        for(int z=0;z<ground.size();z++)for(int x=0;x<ground.get(z).length();x++){
            char at=ground.get(z).charAt(x);if(x>0)border(boxes,at,ground.get(z).charAt(x-1),map.x()+x,map.z()+z,true);if(z>0)border(boxes,at,ground.get(z-1).charAt(x),map.x()+x,map.z()+z,false);
        }
        var id=UUID.randomUUID();int pages=(boxes.size()+1023)/1024;for(int page=0;page<pages;page++)SceneRenderer.receive(new MapAtlasScene.Page(id,dimension,page,pages,boxes.subList(page*1024,Math.min(boxes.size(),(page+1)*1024))));
    }
    private static void border(List<MapAtlasScene.Box> boxes,char a,char b,int x,int z,boolean vertical){
        if(a==b)return;boolean province=a!='.'&&b!='.'&&(a-'A')/3==(b-'A')/3;float width=province?.05f:.14f;
        boxes.add(new MapAtlasScene.Box(vertical?x-width/2:x,SURFACE+.06f,vertical?z:z-width/2,vertical?width:1,.008f,vertical?1:width,0,province?MapAtlasScene.Material.GRAY:MapAtlasScene.Material.BLACK));
    }
    private static double[] screen(ClientGameTestContext game,PlanSpot spot){
        return game.computeOnClient(client->{var camera=client.gameRenderer.mainCamera();var at=SceneArrowMesh.screen(camera.getViewRotationProjectionMatrix(new org.joml.Matrix4f()),camera.position(),camera.forwardVector(),spot.x(),SURFACE,spot.z(),client.getWindow().getGuiScaledWidth(),client.getWindow().getGuiScaledHeight());return new double[]{at[0],at[1]};});
    }
    private static MouseButtonEvent right(double[] at){return new MouseButtonEvent(at[0],at[1],new MouseButtonInfo(InputConstants.MOUSE_BUTTON_RIGHT,0));}
    private static void picture(BufferedImage empty,ClientGameTestContext game,String name){
        var shown=read(game.takeScreenshot("hoi-plan-"+name));int changed=0;
        for(int y=0;y<shown.getHeight();y++)for(int x=0;x<shown.getWidth();x++){int a=empty.getRGB(x,y),b=shown.getRGB(x,y);if(Math.abs((a>>16&255)-(b>>16&255))+Math.abs((a>>8&255)-(b>>8&255))+Math.abs((a&255)-(b&255))>30)changed++;}
        if(changed<shown.getWidth()*shown.getHeight()/2000)throw new AssertionError("The plan must be visible in "+name+": "+changed);
    }
    private static BufferedImage read(Path path){try{return javax.imageio.ImageIO.read(path.toFile());}catch(java.io.IOException failure){throw new java.io.UncheckedIOException(failure);}}
}
