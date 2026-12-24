package dev.hoi.client.map.commander;

import dev.hoi.protocol.commander.CommanderHudPayloads.*;
import dev.hoi.protocol.commander.CommanderOrderPayloads.Draft;
import dev.hoi.protocol.commander.CommanderOrderPayloads.DraftPlans;
import java.util.*;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class CommanderPlanDraft {
    public static Consumer<Draft> draftObserver;
    private static final int INTERVAL=4,SPOTS=4096;
    private static final double SPACING=.25;
    private static List<Ray> rays=List.of();
    private static List<PlanPresentation> answer=List.of(),plans=List.of();
    private static String hint="";
    private static long sequence,answered;
    private static int turn,delay;
    private static boolean asks,changed;
    private CommanderPlanDraft() {}
    static void register(){ClientPlayNetworking.registerGlobalReceiver(DraftPlans.TYPE,(packet,context)->accept(packet));}
    public static boolean active(){return !rays.isEmpty();}
    static String hint(){return hint;}
    static int turn(){return turn;}
    public static List<PlanPresentation> plans(){return plans;}
    static String front(){return answer.stream().filter(CommanderPlanDraft::front).map(PlanPresentation::id).filter(id->!id.equals("draft")).findFirst().orElse("");}
    private static boolean front(PlanPresentation plan){return plan.lines().stream().anyMatch(line->line.style()==PlanStyle.FRONT||line.style()==PlanStyle.GROUP_FRONT);}
    public static void update(List<Ray> next,boolean ask){
        if(next.equals(rays))return;
        rays=List.copyOf(next);asks=ask;changed=true;arrange();
    }
    public static void clear(){rays=List.of();answer=List.of();plans=List.of();hint="";turn=0;answered=sequence;}
    public static boolean cycle(){
        if(!active()||!CommanderOrders.attaches())return false;
        turn=(turn+1)%Draft.TURN_LIMIT;changed=true;return true;
    }
    public static void tick(){
        if(delay>0)delay--;
        if(!active()||!asks||!changed||delay>0||!CommanderOrders.ready()||draftObserver==null&&!ClientPlayNetworking.canSend(Draft.TYPE))return;
        var context=CommanderOrders.currentContext();var packet=new Draft(context.token(),context.revision(),++sequence,turn,rays.size()>1?rays:List.of(rays.getFirst(),rays.getFirst()));changed=false;delay=INTERVAL;
        if(draftObserver!=null)draftObserver.accept(packet);else ClientPlayNetworking.send(packet);
    }
    static void accept(DraftPlans packet){
        var context=CommanderOrders.currentContext();if(!active()||context==null||!packet.token().equals(context.token())||packet.sequence()<=answered)return;
        answered=packet.sequence();hint=packet.hint();answer=packet.plans();arrange();
    }
    private static void arrange(){
        if(!answer.isEmpty()){plans=answer;return;}
        var spots=spots(rays.stream().map(CommanderPlanDraft::ground).filter(Objects::nonNull).toList());
        plans=spots.size()<2?List.of():List.of(new PlanPresentation("magnet",CommanderPanels.planOwner(),"",1,false,false,List.of(new PlanLine(PlanStyle.MAGNET,"","",spots.size(),spots))));
    }
    static List<PlanSpot> spots(List<Vec3> points){
        double total=0;for(int i=1;i<points.size();i++)total+=Math.hypot(points.get(i).x-points.get(i-1).x,points.get(i).z-points.get(i-1).z);
        double step=Math.max(SPACING,total/SPOTS);var line=new ArrayList<double[]>();
        for(int i=1;i<points.size();i++){
            var from=points.get(i-1);var to=points.get(i);int parts=(int)Math.ceil(Math.hypot(to.x-from.x,to.z-from.z)/step);
            for(int part=0;part<parts;part++)line.add(new double[]{from.x+(to.x-from.x)*part/parts,from.z+(to.z-from.z)*part/parts});
        }
        if(line.isEmpty())return List.of();line.add(new double[]{points.getLast().x,points.getLast().z});
        for(int pass=0;pass<2;pass++){
            var smooth=new ArrayList<double[]>(line);
            for(int i=1;i<line.size()-1;i++){var before=line.get(i-1);var at=line.get(i);var after=line.get(i+1);smooth.set(i,new double[]{at[0]/2+(before[0]+after[0])/4,at[1]/2+(before[1]+after[1])/4});}
            line=smooth;
        }
        return line.stream().map(at->new PlanSpot((float)at[0],(float)at[1])).toList();
    }
    public static Ray ray(double x,double y,double width,double height){
        var matrix=Minecraft.getInstance().gameRenderer.mainCamera().getViewRotationProjectionMatrix(new org.joml.Matrix4f()).invert();
        var vector=matrix.transformProject(new org.joml.Vector3f((float)(x/width*2-1),(float)(1-y/height*2),1)).normalize();
        try{return new Ray(vector.x,vector.y,vector.z);}catch(IllegalArgumentException sky){return null;}
    }
    static Vec3 ground(Ray ray){
        var client=Minecraft.getInstance();if(client.level==null||client.player==null)return null;var eye=client.gameRenderer.mainCamera().position();
        var hit=client.level.clip(new ClipContext(eye,eye.add(new Vec3(ray.x(),ray.y(),ray.z()).scale(1024)),ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,client.player));
        return hit.getType()==HitResult.Type.MISS?null:hit.getLocation();
    }
}
