package dev.hoi.client.map.air;

import dev.hoi.protocol.commander.CommanderParadrop;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.commander.CommanderOrders;
import dev.hoi.client.map.commander.CommanderPanels;
import dev.hoi.client.map.commander.CommanderPlanOverlay;
import dev.hoi.client.map.commander.CommanderUnitHud;
import dev.hoi.client.map.scene.SceneArrowColor;
import dev.hoi.client.map.scene.SceneArrowMesh;
import dev.hoi.client.map.scene.SceneMesh;
import java.util.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.AABB;

public final class AirParadropOverlay {
    public record Mesh(SceneMesh.SceneTile tile,CommanderParadrop.Plan plan,SceneArrowMesh.Path path) {}
    record Hit(String tooltip,float[] corners) {
        boolean contains(double x,double y){
            boolean inside=false;int count=corners.length/2;
            for(int i=0,j=count-1;i<count;j=i++)if((corners[i*2+1]>y)!=(corners[j*2+1]>y)&&x<(corners[j*2]-corners[i*2])*(y-corners[i*2+1])/(corners[j*2+1]-corners[i*2+1])+corners[i*2])inside=!inside;
            return inside;
        }
    }
    static final SceneArrowMesh.Look LOOK=new SceneArrowMesh.Look(8.5,3.2,.41,10,0,1,50);
    private static CommanderParadrop.View view;
    static List<Hit> hits=List.of();
    static List<SceneArrowMesh.Glyph> labels=List.of();
    private AirParadropOverlay() {}
    public static void register(){ClientPlayNetworking.registerGlobalReceiver(CommanderParadrop.Snapshot.TYPE,(packet,context)->{try{accept(packet.view());}catch(IllegalArgumentException ignored){}});}
    static void accept(CommanderParadrop.View next){
        var context=CommanderOrders.currentContext();
        if(!CommanderOrders.valid()||!next.token().equals(context.token())||next.revision()!=context.revision()||!next.country().equals(context.country())||!next.dimension().equals(context.dimension()))return;
        view=next;
    }
    static List<CommanderParadrop.Plan> plans(){
        var context=CommanderOrders.currentContext();
        if(view==null||!CommanderOrders.valid()||!view.token().equals(context.token())||view.revision()!=context.revision()||!CommanderPanels.armyInput()||AgencyHud.active())return List.of();
        return view.plans();
    }
    public static void reset(){view=null;hits=List.of();labels=List.of();}
    public static int color(CommanderParadrop.Plan plan){
        if(plan.editing())return 0xff33ff33;
        return SceneArrowColor.arrow(CommanderPanels.planColor(plan.army()),CommanderPlanOverlay.emphasis(plan.army()));
    }
    public static List<Mesh> extract(){
        var client=Minecraft.getInstance();var result=new ArrayList<Mesh>();
        if(client.level==null||client.gui.hud.isHidden()||AgencyHud.active())return List.of();
        for(var plan:plans()){
            var area=new AABB(Math.min(plan.source().x(),plan.target().x()),-64,Math.min(plan.source().z(),plan.target().z()),Math.max(plan.source().x(),plan.target().x()),512,Math.max(plan.source().z(),plan.target().z()));
            if(area.distanceToSqr(client.gameRenderer.mainCamera().position())>dev.hoi.protocol.map.MapAtlasVisibility.BOUNDARY_RANGE*dev.hoi.protocol.map.MapAtlasVisibility.BOUNDARY_RANGE)continue;
            double from=SceneArrowMesh.surface(plan.source().x(),plan.source().z()),to=SceneArrowMesh.surface(plan.target().x(),plan.target().z()),length=Math.hypot(plan.target().x()-plan.source().x(),plan.target().z()-plan.source().z());
            if(Double.isNaN(from)||Double.isNaN(to)||length<.0001)continue;
            var path=SceneArrowMesh.Path.curve(plan.source().x(),plan.source().z(),from,plan.target().x(),plan.target().z(),to,0,Math.min(length*.3,11/4.),false);
            var tile=SceneArrowMesh.tile(SceneArrowMesh.vertices(path,LOOK,1,0,path.length(),SceneArrowMesh::surface));
            if(tile!=null)result.add(new Mesh(tile,plan,path));
        }
        return List.copyOf(result);
    }
    public static void project(List<Mesh> meshes){
        var client=Minecraft.getInstance();var camera=client.gameRenderer.mainCamera();var projection=camera.getViewRotationProjectionMatrix(new org.joml.Matrix4f());var forward=camera.forwardVector();
        var nextHits=new ArrayList<Hit>();var nextLabels=new ArrayList<SceneArrowMesh.Glyph>();int width=client.getWindow().getGuiScaledWidth(),height=client.getWindow().getGuiScaledHeight();
        for(var mesh:meshes){
            String tooltip=mesh.plan().detail().isEmpty()?mesh.plan().label():mesh.plan().label()+"\n"+mesh.plan().detail();
            var vertices=mesh.tile().vertices();
            for(int offset=0;offset<vertices.length;offset+=32){
                var corners=new float[8];boolean visible=true;
                for(int corner=0;corner<4;corner++){
                    var point=SceneArrowMesh.screen(projection,camera.position(),forward,vertices[offset+corner*8],vertices[offset+corner*8+1],vertices[offset+corner*8+2],width,height);
                    if(point==null){visible=false;break;}corners[corner*2]=point[0];corners[corner*2+1]=point[1];
                }
                if(visible)nextHits.add(new Hit(tooltip,corners));
            }
            nextLabels.addAll(SceneArrowMesh.label(SceneArrowMesh.View.current(),SceneArrowMesh.text(mesh.path(),0,SceneArrowMesh::surface),true,5/4.,0,List.of(mesh.plan().label(),mesh.plan().brief()),nextLabels));
        }
        hits=List.copyOf(nextHits);labels=List.copyOf(nextLabels);
    }
    public static String tooltip(double x,double y){if(plans().isEmpty())return "";return SceneArrowMesh.pointed(hits,hit->hit.contains(x,y),CommanderUnitHud.covers(x,y)).map(Hit::tooltip).orElse("");}
    public static void labels(GuiGraphicsExtractor g){if(!plans().isEmpty())SceneArrowMesh.draw(g,labels);}
}
