package dev.hoi.client.screen.army;

import dev.hoi.client.map.commander.CommanderPlanDraft;
import dev.hoi.protocol.commander.CommanderHudPayloads.Ray;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

public final class ArmyLandPlanGesture {
    private record Point(double x,double y,Ray ray) {}
    private static final int LIMIT=64,STEP=6;
    private final List<Point> points=new ArrayList<>();
    private Vec3 origin;
    private String dimension="";
    private boolean fixed,line,ask;
    private double spacing;
    public boolean active(){return !points.isEmpty();}
    public boolean moved(){return points.stream().anyMatch(point->Math.hypot(point.x()-points.getFirst().x(),point.y()-points.getFirst().y())>=STEP);}
    public void clear(){points.clear();origin=null;dimension="";CommanderPlanDraft.clear();}
    private boolean compatible(Minecraft client){return client.level!=null&&client.options.getCameraType().isFirstPerson()&&dimension.equals(client.level.dimension().identifier().toString())&&origin!=null&&(fixed||origin.distanceToSqr(client.gameRenderer.mainCamera().position())<.0001);}
    public boolean begin(Minecraft client,double x,double y,int width,int height,boolean fixed,boolean line,boolean ask) {
        clear();this.fixed=fixed;this.line=line;this.ask=ask;spacing=STEP;if(client.level==null||!client.options.getCameraType().isFirstPerson())return false;
        dimension=client.level.dimension().identifier().toString();origin=client.gameRenderer.mainCamera().position();sample(client,x,y,width,height,true);return active();
    }
    public void sample(Minecraft client,double x,double y,int width,int height,boolean force) {
        if(!compatible(client)){clear();return;}
        if(fixed&&!points.isEmpty())return;
        if(!points.isEmpty()&&!force&&Math.hypot(x-points.getLast().x(),y-points.getLast().y())<spacing)return;
        var ray=CommanderPlanDraft.ray(x,y,width,height);if(ray==null)return;
        if(points.size()==LIMIT){for(int i=LIMIT-1;i>0;i-=2)points.remove(i);spacing*=2;}
        points.add(new Point(x,y,ray));if(line)CommanderPlanDraft.update(rays(client),ask);
    }
    public List<Ray> rays(Minecraft client){return compatible(client)?points.stream().map(Point::ray).toList():List.of();}
}
