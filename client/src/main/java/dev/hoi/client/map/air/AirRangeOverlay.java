package dev.hoi.client.map.air;

import dev.hoi.protocol.map.MapAtlasScene.Material;
import dev.hoi.protocol.commander.CommanderHudPayloads.AirRange;
import dev.hoi.client.map.scene.SceneMesh.SceneTile;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.*;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

public final class AirRangeOverlay {
    public record Circle(float x,float z,float radius,int radar) {}
    public record Ring(SceneTile tile,int color,int radar) {
        private static final Identifier AIR=Identifier.parse("hoi:textures/gui/map/air_range.png"),RADAR=Identifier.parse("hoi:textures/gui/map/radar_range.png");
        public Identifier texture(){return radar==0?AIR:RADAR;}
        public float turn(long millis){return radar==0?0:(float)((radar*2.4+millis*.0015)%Math.TAU);}
    }
    public record Frame(List<SceneTile> fill,List<Ring> outline) {}
    private record Mesh(SceneTile fill,SceneTile outline) {}
    private static final Frame EMPTY=new Frame(List.of(),List.of());
    private static final Map<Circle,Mesh> meshes=new HashMap<>();
    private static ClientLevel level;
    private static Map<Circle,Integer> circles=Map.of();
    private static Frame frame=EMPTY;
    private AirRangeOverlay() {}
    static Map<Circle,Integer> circles(List<AirRange> ranges){
        var result=new LinkedHashMap<Circle,Integer>();for(var range:ranges)result.put(new Circle(range.x(),range.z(),range.radius(),0),0);
        int color=result.size()==1?0xff66cc7f:0xffffff00;result.replaceAll((circle,unused)->color);return result;
    }
    public static void clear(){level=null;circles=Map.of();meshes.clear();frame=EMPTY;}
    public static Frame extract(ClientLevel world,List<AirRange> ranges,Map<Circle,Integer> radars){
        var next=circles(ranges);next.putAll(radars);if(world==level&&next.equals(circles))return frame;
        if(world!=level)meshes.clear();level=world;circles=next;meshes.keySet().retainAll(next.keySet());
        var fill=new ArrayList<SceneTile>();var outline=new ArrayList<Ring>();
        next.forEach((circle,color)->{
            var mesh=meshes.computeIfAbsent(circle,added->mesh(world,added));
            if(mesh.fill()!=null)fill.add(mesh.fill());outline.add(new Ring(mesh.outline(),color,circle.radar()));
        });
        return frame=new Frame(List.copyOf(fill),List.copyOf(outline));
    }
    private static Mesh mesh(ClientLevel world,Circle circle){
        float fallback=world.getHeight(Heightmap.Types.WORLD_SURFACE,(int)Math.floor(circle.x()),(int)Math.floor(circle.z()));
        if(circle.radar()!=0)return new Mesh(null,tile(world,circle,circle.radius(),polar(world,circle,fallback)));
        float extent=circle.radius()*512/494;var pixels=new FloatArrayList();
        for(int z=0;z<16;z++)for(int x=0;x<16;x++)for(int[] corner:new int[][]{{0,0},{0,1},{1,1},{1,0}}){float u=(x+corner[0])/16f,v=(z+corner[1])/16f;vertex(pixels,world,circle.x()+(u*2-1)*extent,circle.z()+(v*2-1)*extent,u,v,fallback,.12f);}
        return new Mesh(tile(world,circle,extent,polar(world,circle,fallback)),tile(world,circle,extent,pixels));
    }
    private static SceneTile tile(ClientLevel world,Circle circle,float extent,FloatArrayList vertices){
        return new SceneTile(Material.GRAY,new AABB(circle.x()-extent,world.getMinY(),circle.z()-extent,circle.x()+extent,world.getMaxY(),circle.z()+extent),vertices.toFloatArray(),List.of());
    }
    private static FloatArrayList polar(ClientLevel world,Circle circle,float fallback){
        var result=new FloatArrayList();boolean radar=circle.radar()!=0;int rings=radar?Math.max(1,(int)Math.ceil(circle.radius()/4)):1;
        for(int ring=0;ring<rings;ring++)for(int i=0;i<128;i++)for(int[] corner:new int[][]{{0,0},{1,0},{1,1},{0,1}}){
            double angle=(i+corner[1])*Math.TAU/128;float reach=(ring+corner[0])/(float)rings,x=(float)Math.sin(angle)*reach,z=(float)Math.cos(angle)*reach;
            vertex(result,world,circle.x()+x*circle.radius(),circle.z()+z*circle.radius(),radar?.5f+x/2:0,radar?.5f+z/2:0,fallback,radar?.12f:.1f);
        }
        return result;
    }
    private static void vertex(FloatArrayList vertices,ClientLevel world,float x,float z,float u,float v,float fallback,float lift){
        float y=world.hasChunkAt(BlockPos.containing(x,0,z))?world.getHeight(Heightmap.Types.WORLD_SURFACE,(int)Math.floor(x),(int)Math.floor(z)):fallback;
        vertices.add(x);vertices.add(y+lift);vertices.add(z);vertices.add(u);vertices.add(v);vertices.add(0);vertices.add(1);vertices.add(0);
    }
}
