package dev.hoi.client.map.naval;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import dev.hoi.protocol.map.MapAtlasScene.Material;
import dev.hoi.protocol.commander.CommanderNavalInvasion;
import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.commander.CommanderPanels;
import dev.hoi.client.map.scene.SceneArrowMesh;
import dev.hoi.client.map.scene.SceneMesh;
import dev.hoi.client.ui.UiCommandLabels;
import dev.hoi.protocol.ProtocolTooltip;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;

public final class NavalInvasionOverlay {
    public record Mesh(SceneMesh.SceneTile tile,CommanderNavalInvasion.Plan plan,SceneArrowMesh.Curve curve,boolean main) {}
    record Hit(String id,String detail,float[] corners) {
        boolean contains(double x,double y){
            boolean inside=false;int count=corners.length/2;
            for(int i=0,j=count-1;i<count;j=i++)if((corners[i*2+1]>y)!=(corners[j*2+1]>y)&&x<(corners[j*2]-corners[i*2])*(y-corners[i*2+1])/(corners[j*2+1]-corners[i*2+1])+corners[i*2])inside=!inside;
            return inside;
        }
    }
    private static Identifier texture;
    private static boolean missing;
    private static List<Hit> hits=List.of();
    private static List<SceneArrowMesh.Glyph> labels=List.of();
    private NavalInvasionOverlay() {}
    public static Identifier texture(){
        if(texture!=null||missing)return texture;
        var client=Minecraft.getInstance();
        try(var input=client.getResourceManager().open(Identifier.parse("hoi:textures/gui/map/invasion_mask_0.png"));var mask=NativeImage.read(input);
                var patternInput=client.getResourceManager().open(Identifier.parse("hoi:textures/gui/map/invasion_pattern_0.png"))){
            var pattern=NativeImage.read(patternInput);
            try{
                if(pattern.getWidth()!=mask.getWidth()||pattern.getHeight()!=mask.getHeight())throw new IOException("Invasion source texture dimensions differ");
                for(int y=0;y<pattern.getHeight();y++)for(int x=0;x<pattern.getWidth();x++){
                    int pixel=pattern.getPixel(x,y),m=mask.getPixel(x,y),alpha=(pixel>>>24)*(m>>>24)/255*Math.min(255,(m>>16&255)+(m>>8&255))/255;
                    pattern.setPixel(x,y,alpha<<24|pixel&0xffffff);
                }
                var dynamic=new DynamicTexture(()->"HOI original invasion mask and pattern",pattern);var id=Identifier.parse("hoi:map/invasion_masked");
                try{client.getTextureManager().register(id,dynamic);}catch(RuntimeException|Error failure){dynamic.close();throw failure;}
                texture=id;
            }catch(IOException|RuntimeException|Error failure){pattern.close();throw failure;}
        }catch(IOException failure){missing=true;}
        return texture;
    }
    public static void clear(){if(texture!=null)Minecraft.getInstance().getTextureManager().release(texture);texture=null;missing=false;clearHits();}
    static void clearHits(){hits=List.of();labels=List.of();}
    static List<Hit> hits(){return hits;}
    static List<SceneArrowMesh.Glyph> glyphs(){return labels;}
    public static int color(CommanderNavalInvasion.Plan plan){
        if(plan.editing())return 0x6633ff33;
        var color=CommanderPanels.armyColor(plan.army());if(color==null)return 0xffffffff;
        float[] hsv=java.awt.Color.RGBtoHSB(color>>16&255,color>>8&255,color&255,null);
        return 0xff000000|java.awt.Color.HSBtoRGB(hsv[0],Math.min(1,hsv[1]*1.5f),hsv[2])&0xffffff;
    }
    public static List<Mesh> extract(){
        var client=Minecraft.getInstance();var result=new ArrayList<Mesh>();
        if(client.level==null||client.gui.hud.isHidden()||AgencyHud.active())return List.of();
        for(var plan:NavalInvasionOrders.plans()){
            if(Set.of("COMPLETED","CANCELLED").contains(plan.phase()))continue;
            var targets=new ArrayList<>(List.of(plan.target()));targets.addAll(plan.landings());var from=plan.departure();
            for(int i=0;i<targets.size();i++){
                var to=targets.get(i);
                var area=new AABB(Math.min(from.x(),to.x()),-64,Math.min(from.z(),to.z()),Math.max(from.x(),to.x()),512,Math.max(from.z(),to.z()));
                if(area.distanceToSqr(client.gameRenderer.mainCamera().position())>dev.hoi.protocol.map.MapAtlasVisibility.BOUNDARY_RANGE*dev.hoi.protocol.map.MapAtlasVisibility.BOUNDARY_RANGE)continue;
                var curve=new SceneArrowMesh.Curve(from.x(),from.z(),0,to.x(),to.z(),0,.22,0,true);
                if(curve.length()<.0001)continue;
                double scale=Math.clamp(curve.length()/25,.2,1),end=3.2/4*scale;
                var tile=SceneArrowMesh.tile(SceneArrowMesh.vertices(curve,8.5/4*scale,end,end/.41,9./4*scale));
                if(tile!=null)result.add(new Mesh(tile,plan,curve,i==0));
            }
        }
        return List.copyOf(result);
    }
    public static void project(List<Mesh> meshes){
        var client=Minecraft.getInstance();var camera=client.gameRenderer.mainCamera();var projection=camera.getViewRotationProjectionMatrix(new org.joml.Matrix4f());var forward=camera.forwardVector();
        var result=new ArrayList<Hit>();var glyphs=new ArrayList<SceneArrowMesh.Glyph>();int width=client.getWindow().getGuiScaledWidth(),height=client.getWindow().getGuiScaledHeight();
        for(var mesh:meshes){
            var vertices=mesh.tile().vertices();
            for(int offset=0;offset<vertices.length;offset+=32){
                var corners=new float[8];boolean visible=true;
                for(int corner=0;corner<4;corner++){
                    int v=offset+corner*8;var point=SceneArrowMesh.screen(projection,camera.position(),forward,vertices[v],vertices[v+1],vertices[v+2],width,height);
                    if(point==null){visible=false;break;}
                    corners[corner*2]=point[0];corners[corner*2+1]=point[1];
                }
                if(visible)result.add(new Hit(mesh.plan().id(),mesh.plan().detail(),corners));
            }
            if(mesh.main())glyphs.addAll(SceneArrowMesh.label(mesh.curve(),mesh.plan().label(),projection,camera.position(),forward,width,height));
        }
        hits=List.copyOf(result);labels=List.copyOf(glyphs);
    }
    public static String tooltip(double x,double y){
        if(NavalInvasionOrders.plans().isEmpty())return "";
        String detail=hits.reversed().stream().filter(hit->hit.contains(x,y)).map(Hit::detail).findFirst().orElse("");
        if(detail.isEmpty()||!NavalInvasionOrders.targeting())return detail;
        int delayed=detail.indexOf(ProtocolTooltip.DELAYED);String main=delayed<0?detail:detail.substring(0,delayed);int split=main.lastIndexOf("\n\n");
        return (split<0?"":main.substring(0,split+2))+UiCommandLabels.text("UNITS_VIEW_BTN_EXECUTE_POINT_OUT","")+(delayed<0?"":detail.substring(delayed));
    }
    public static void labels(GuiGraphicsExtractor g){if(!NavalInvasionOrders.plans().isEmpty())SceneArrowMesh.draw(g,labels);}
    public static boolean click(double x,double y,int button){
        if(!NavalInvasionOrders.targeting())return false;
        if(button==InputConstants.MOUSE_BUTTON_RIGHT){NavalInvasionOrders.cancel();return true;}
        if(button!=InputConstants.MOUSE_BUTTON_LEFT)return true;
        hits.reversed().stream().filter(hit->hit.contains(x,y)).findFirst().ifPresent(hit->{if(NavalInvasionOrders.execute(hit.id()))dev.hoi.client.audio.AudioUiSounds.play("ui.battleplan");});
        return true;
    }
}
