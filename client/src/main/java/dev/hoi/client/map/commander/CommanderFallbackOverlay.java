package dev.hoi.client.map.commander;

import dev.hoi.client.map.agency.AgencyHud;
import dev.hoi.client.map.scene.SceneArrowMesh;
import dev.hoi.client.map.scene.SceneMesh;
import dev.hoi.protocol.commander.CommanderHudPayloads;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.io.IOException;
import java.util.*;
import java.util.function.ToDoubleBiFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public final class CommanderFallbackOverlay {
    public record Mesh(SceneMesh.SceneTile tile,boolean assigned,String army) {}
    static final double WIDTH=1.5/4,REPEAT=WIDTH*3,LIFT=.02;
    private static final Identifier[] TEXTURES=new Identifier[2];
    private static final boolean[] MISSING=new boolean[2];
    private static List<CommanderHudPayloads.PlanPresentation> built=List.of();
    private static List<Mesh> meshes=List.of();
    private static boolean stale=true;
    private CommanderFallbackOverlay() {}
    public static Identifier texture(boolean assigned){
        int index=assigned?0:1;
        if(TEXTURES[index]!=null||MISSING[index])return TEXTURES[index];
        try{TEXTURES[index]=SceneArrowMesh.masked(Identifier.parse("hoi:textures/gui/map/fallback_mask_"+index+".png"),Identifier.parse("hoi:textures/gui/map/fallback_pattern_"+index+".png"),Identifier.parse("hoi:map/fallback_masked_"+index));}catch(IOException failure){MISSING[index]=true;}
        return TEXTURES[index];
    }
    public static void clear(){for(int i=0;i<2;i++){if(TEXTURES[i]!=null)Minecraft.getInstance().getTextureManager().release(TEXTURES[i]);TEXTURES[i]=null;MISSING[i]=false;}invalidate();}
    public static void invalidate(){stale=true;}
    public static int color(String army){
        var color=CommanderPanels.armyColor(army);if(color==null)return 0xffffffff;
        float[] hsv=java.awt.Color.RGBtoHSB(color>>16&255,color>>8&255,color&255,null);
        return 0xff000000|java.awt.Color.HSBtoRGB(hsv[0],Math.min(1,hsv[1]*2),Math.min(1,hsv[2]*1.5f))&0xffffff;
    }
    public static List<Mesh> extract(List<CommanderHudPayloads.PlanPresentation> plans){
        var client=Minecraft.getInstance();
        if(client.level==null||client.gui.hud.isHidden()||AgencyHud.active())return List.of();
        if(stale||plans!=built){
            var result=new ArrayList<Mesh>();
            for(var plan:plans)if(plan.type().equals("FALLBACK")){var tile=SceneArrowMesh.tile(vertices(plan.front(),SceneArrowMesh::surface));if(tile!=null)result.add(new Mesh(tile,plan.divisions()>0,plan.army()));}
            built=plans;meshes=List.copyOf(result);stale=false;
        }
        return meshes;
    }
    static float[] vertices(List<CommanderHudPayloads.PlanPoint> front,ToDoubleBiFunction<Double,Double> surface){
        var xs=new ArrayList<Double>();var zs=new ArrayList<Double>();
        for(var point:front)if(xs.isEmpty()||Math.hypot(point.x()-xs.getLast(),point.z()-zs.getLast())>1e-4){xs.add((double)point.x());zs.add((double)point.z());}
        if(xs.isEmpty())return new float[0];
        if(xs.size()==1){double x=xs.getFirst(),z=zs.getFirst();xs.set(0,x-REPEAT/2);xs.add(x+REPEAT/2);zs.add(z);}
        int n=xs.size();var lengths=new double[n];var dx=new double[n-1];var dz=new double[n-1];
        for(int i=0;i<n-1;i++){double length=Math.hypot(xs.get(i+1)-xs.get(i),zs.get(i+1)-zs.get(i));dx[i]=(xs.get(i+1)-xs.get(i))/length;dz[i]=(zs.get(i+1)-zs.get(i))/length;lengths[i+1]=lengths[i]+length;}
        var normals=new double[n][];
        for(int i=0;i<n;i++){
            if(i==0||i==n-1){int s=i==0?0:n-2;normals[i]=new double[]{-dz[s],dx[s]};continue;}
            double sx=dx[i-1]+dx[i],sz=dz[i-1]+dz[i],length=Math.hypot(sx,sz);
            if(length<1e-6){normals[i]=new double[]{-dz[i],dx[i]};continue;}
            double nx=-sz/length,nz=sx/length,miter=1/Math.max(.5,nx*-dz[i]+nz*dx[i]);
            normals[i]=new double[]{nx*miter,nz*miter};
        }
        var breaks=new TreeSet<Double>();for(double length:lengths)breaks.add(length);
        for(double s=REPEAT/2;s<lengths[n-1];s+=REPEAT/2)breaks.add(s);
        var out=new FloatArrayList();Double previous=null;
        for(double s:breaks){
            if(previous!=null&&s-previous>1e-6){
                double s0=previous,s1=s;int repeat=(int)Math.floor((s0+s1)/2/REPEAT);double u0=Math.clamp(s0/REPEAT-repeat,0,1),u1=Math.clamp(s1/REPEAT-repeat,0,1);
                double[] a=at(xs,zs,lengths,dx,dz,normals,s0),b=at(xs,zs,lengths,dx,dz,normals,s1);
                double[][] corners={{a[0]-a[2]*WIDTH/2,a[1]-a[3]*WIDTH/2,u0,0},{a[0]+a[2]*WIDTH/2,a[1]+a[3]*WIDTH/2,u0,1},{b[0]+b[2]*WIDTH/2,b[1]+b[3]*WIDTH/2,u1,1},{b[0]-b[2]*WIDTH/2,b[1]-b[3]*WIDTH/2,u1,0}};
                var heights=new double[4];boolean loaded=true;
                for(int c=0;c<4;c++){heights[c]=surface.applyAsDouble(corners[c][0],corners[c][1]);if(Double.isNaN(heights[c]))loaded=false;}
                if(loaded)for(int c=0;c<4;c++){out.add((float)corners[c][0]);out.add((float)(heights[c]+LIFT));out.add((float)corners[c][1]);out.add((float)corners[c][2]);out.add((float)corners[c][3]);out.add(0);out.add(1);out.add(0);}
            }
            previous=s;
        }
        return out.toFloatArray();
    }
    private static double[] at(List<Double> xs,List<Double> zs,double[] lengths,double[] dx,double[] dz,double[][] normals,double s){
        int n=xs.size();
        for(int i=0;i<n;i++)if(Math.abs(lengths[i]-s)<1e-6)return new double[]{xs.get(i),zs.get(i),normals[i][0],normals[i][1]};
        int k=0;while(k<n-2&&lengths[k+1]<s)k++;
        double t=(s-lengths[k])/(lengths[k+1]-lengths[k]);
        return new double[]{xs.get(k)+(xs.get(k+1)-xs.get(k))*t,zs.get(k)+(zs.get(k+1)-zs.get(k))*t,-dz[k],dx[k]};
    }
}
