package dev.hoi.client.map.scene;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.hoi.protocol.map.MapAtlasScene.Box;
import dev.hoi.protocol.map.MapAtlasScene.Material;
import dev.hoi.protocol.map.MapBorderBand;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class SceneBandTest {
    private static final float THICK=MapBorderBand.THICKNESS,HALF=THICK/2,HEIGHT=MapBorderBand.HEIGHT;
    private static final int WHITE=MapBorderBand.DECISION,RED=MapBorderBand.DEMILITARIZED,FACE=4*8;
    private static final String SQUARE="##\n##",CORNER="##\n#.",CROSS="#.\n.#",RING="###\n#.#\n###";
    private static final Map<Long,Integer> STEPS=Map.of(cell(-1,0),1,cell(1,-1),2,cell(0,0),1,cell(2,1),3,cell(1,2),1);
    private static Box across(int x,int z,float low,float height,int color) {return new Box(x,low,z-HALF,1,height,THICK,0,Material.BAND,color);}
    private static Box along(int x,int z,float low,float height,int color) {return new Box(x-HALF,low,z,THICK,height,1,0,Material.BAND,color);}
    private static List<Box> around(String shape,Map<Long,Integer> ground,int color) {
        var rows=shape.split("\n");var boxes=new ArrayList<Box>();
        for(int z=0;z<rows.length;z++)for(int x=0;x<rows[z].length();x++)if(rows[z].charAt(x)=='#')for(int side=0;side<4;side++) {
            boolean vertical=side<2;int step=side%2*2-1,nextX=vertical?x+step:x,nextZ=vertical?z:z+step;
            if(nextZ>=0&&nextZ<rows.length&&nextX>=0&&nextX<rows[nextZ].length()&&rows[nextZ].charAt(nextX)=='#')continue;
            int own=ground.getOrDefault(cell(x,z),0),other=ground.getOrDefault(cell(nextX,nextZ),0);float low=Math.min(own,other),height=Math.abs(own-other)+HEIGHT;
            boxes.add(vertical?along(Math.max(x,nextX),z,low,height,color):across(x,Math.max(z,nextZ),low,height,color));
        }
        return boxes;
    }
    private static long cell(int x,int z) {return (long)x<<32|z&0xffffffffL;}
    private static List<float[]> faces(List<Box> boxes) {
        var result=new ArrayList<float[]>();
        for(var tile:SceneMesh.build("hoi:army",boxes).tiles())for(int i=0;i<tile.vertices().length;i+=FACE)result.add(Arrays.copyOfRange(tile.vertices(),i,i+FACE));
        return result;
    }
    private static int enclosed(List<float[]> walls,double x,double z) {
        int turns=0;for(var wall:walls)if(wall[2]>z!=wall[10]>z&&x<(wall[8]-wall[0])*(z-wall[2])/(wall[10]-wall[2])+wall[0])turns+=(int)Math.signum(wall[5]);
        return turns;
    }
    private static List<float[]> at(List<float[]> walls,float y) {return walls.stream().filter(wall->wall[1]<y&&y<wall[FACE-7]).toList();}
    @Test void theWallsGoAroundTheWholeBorderExactlyOnce() {
        for(String shape:List.of("#",SQUARE,CORNER,CROSS,RING)) {
            var boxes=around(shape,Map.of(),WHITE);var walls=at(faces(boxes),HEIGHT/2);assertEquals(2*boxes.size(),walls.size());
            for(double x=-.4871;x<3.5;x+=.0193)for(double z=-.4937;z<3.5;z+=.0193) {
                double px=x,pz=z;boolean border=boxes.stream().anyMatch(box->box.sx()<box.sz()?Math.abs(px-box.x()-HALF)<HALF&&pz>box.z()-HALF&&pz<box.z()+1+HALF:Math.abs(pz-box.z()-HALF)<HALF&&px>box.x()-HALF&&px<box.x()+1+HALF);
                assertEquals(border?1:0,enclosed(walls,px,pz),shape+" at "+x+" "+z);
            }
        }
    }
    @Test void everyLevelAboveAStepOfTheGroundIsStillWalledExactlyOnce() {
        for(String shape:List.of("#",SQUARE,CORNER,RING)) {
            var all=around(shape,STEPS,WHITE);var faces=faces(all);
            for(float y=1.5f;y<4;y++) {
                float level=y;var boxes=all.stream().filter(box->level<box.y()+box.sy()).toList();var walls=at(faces,y);
                for(double x=-.4871;x<3.5;x+=.0193)for(double z=-.4937;z<3.5;z+=.0193) {
                    double px=x,pz=z;int turns=enclosed(walls,px,pz);
                    boolean edge=boxes.stream().anyMatch(box->box.sx()<box.sz()?Math.abs(px-box.x()-HALF)<HALF&&pz>box.z()+HALF&&pz<box.z()+1-HALF:Math.abs(pz-box.z()-HALF)<HALF&&px>box.x()+HALF&&px<box.x()+1-HALF);
                    boolean near=boxes.stream().anyMatch(box->box.sx()<box.sz()?Math.abs(px-box.x()-HALF)<HALF&&pz>box.z()-HALF&&pz<box.z()+1+HALF:Math.abs(pz-box.z()-HALF)<HALF&&px>box.x()-HALF&&px<box.x()+1+HALF);
                    assertTrue(turns==(edge?1:0)||near&&!edge&&turns==1,shape+" at "+x+" "+y+" "+z+": "+turns);
                }
            }
        }
    }
    @Test void theBandFadesOverOneBlockAboveTheHigherGroundOfEveryBorder() {
        long full=Math.round(255*SceneBand.opacity(WHITE,0)*.75);
        for(int rise=0;rise<3;rise++) {
            var levels=new TreeMap<Float,Long>();
            for(var point:emitted(SceneMesh.build("hoi:army",List.of(across(0,0,64,rise+HEIGHT,WHITE))).tiles().getFirst(),new Vec3(-4,70,8)))assertEquals(point[3],levels.computeIfAbsent(point[1],y->(long)point[3]).floatValue());
            assertEquals(new TreeMap<>(rise==0?Map.of(64f,full,65f,0L):Map.of(64f,full,64f+rise,full,65f+rise,0L)),levels);
        }
    }
    @Test void wallsCloseAtEveryCornerAndAtEveryStepOfTheGround() {
        for(String shape:List.of("#",SQUARE,CORNER,RING))for(var ground:List.of(Map.<Long,Integer>of(),STEPS)) {
            var posts=new HashMap<List<Integer>,List<float[]>>();float highestStart=ground.values().stream().max(Integer::compare).orElse(0);
            for(var face:faces(around(shape,ground,WHITE)))for(int i=0;i<FACE;i+=16) {
                int next=i==0?FACE-8:i-8;assertEquals(face[i],face[next],1e-6);assertEquals(face[i+2],face[next+2],1e-6);
                posts.computeIfAbsent(List.of(Math.round(face[i]*1000),Math.round(face[i+2]*1000)),key->new ArrayList<>()).add(new float[]{Math.min(face[i+1],face[next+1]),Math.max(face[i+1],face[next+1])});
            }
            assertFalse(posts.isEmpty());
            for(var post:posts.entrySet())for(float y=highestStart+.03f;y<highestStart+5;y+=.1f) {
                float level=y;long joined=post.getValue().stream().filter(span->span[0]<level&&level<span[1]).count();
                assertTrue(joined==0||joined==2||joined==4,shape+" "+ground+" at "+post.getKey()+" "+y+": "+joined);
            }
        }
    }
    @Test void theDecisionBandReplacesTheDemilitarizedBandOnSharedEdges() {
        var decision=around("#.",Map.of(),WHITE);var closed=around("##",Map.of(),RED);var both=new ArrayList<>(decision);both.addAll(closed);
        var walls=new HashMap<Integer,Integer>();
        for(var tile:SceneMesh.build("hoi:army",both).tiles())for(int i=0;i<tile.vertices().length;i+=FACE)if(Math.abs(tile.vertices()[i+5])+Math.abs(tile.vertices()[i+7])==1)walls.merge(tile.color(),1,Integer::sum);
        long shared=closed.stream().filter(box->decision.stream().anyMatch(other->other.x()==box.x()&&other.z()==box.z()&&other.sx()==box.sx())).count();assertEquals(3,shared);
        assertEquals(Map.of(WHITE,2*decision.size(),RED,2*(closed.size()-(int)shared)),walls);
    }
    @Test void theBandPulsesLikeTheOriginalBorderShader() {
        assertEquals(.696,SceneBand.opacity(0xffffffff,0),1e-3);assertEquals(.793,SceneBand.opacity(0xffffffff,628),1e-3);assertEquals(.518,SceneBand.opacity(0xffffffff,1885),1e-3);
        assertEquals(SceneBand.opacity(RED,100),SceneBand.opacity(RED,100+2513),1e-3);
        assertEquals(.605,SceneBand.opacity(RED,0),1e-3);assertEquals(0,SceneBand.opacity(0x00ffffff,0));
        assertEquals(Math.round(255*.6*MapBorderBand.BOTTOM_OPACITY),SceneBand.color(RED,.6,0)>>>24);assertEquals(Math.round(255*.6*MapBorderBand.TOP_OPACITY),SceneBand.color(RED,.6,1)>>>24);
        assertEquals(RED&0xffffff,SceneBand.color(RED,.6,.5f)&0xffffff);
    }
    @Test void theChosenCountryPulsesLikeTheOriginalGradientBorder() {
        assertEquals(Math.round(255*.55/2),SceneBand.selection(0xff000000,0)>>>24);
        assertEquals(0,SceneBand.selection(0xff000000,449)>>>24);assertEquals(140,SceneBand.selection(0xff000000,1346)>>>24);
        var tile=SceneMesh.build("hoi:army",List.of(new Box(0,64,0,3,.015f,1,0,Material.SELECTION,0xff000000))).tiles().getFirst();
        var points=emitted(tile,new Vec3(1,90,0));
        assertEquals(4,points.size());for(var point:points)assertEquals(70,point[3]);
    }
    @Test void onlyFacesTowardsTheCameraAreDrawn() {
        var tile=SceneMesh.build("hoi:army",List.of(across(0,0,64,1,WHITE))).tiles().getFirst();
        assertEquals(Set.of(),drawn(tile,new Vec3(.5,80,0)));
        assertEquals(Set.of("0 0 1"),drawn(tile,new Vec3(.5,70,8)));
        assertEquals(Set.of("0 0 -1","-1 0 0"),drawn(tile,new Vec3(-4,70,-8)));
    }
    private static List<float[]> emitted(SceneMesh.SceneTile tile,Vec3 camera) {
        var points=new ArrayList<float[]>();
        var consumer=(VertexConsumer)Proxy.newProxyInstance(SceneBandTest.class.getClassLoader(),new Class<?>[]{VertexConsumer.class},(self,method,values)->{
            if(method.getName().equals("addVertex")&&values.length==3)points.add(new float[]{(Float)values[0],(Float)values[1],(Float)values[2],0});
            else if(method.getName().equals("setColor")&&values.length==1)points.getLast()[3]=(Integer)values[0]>>>24;else if(method.isDefault())return InvocationHandler.invokeDefault(self,method,values);
            return self;
        });
        SceneBand.emit(tile,camera,0,new PoseStack().last(),consumer);return points;
    }
    private static Set<String> drawn(SceneMesh.SceneTile tile,Vec3 camera) {
        var points=emitted(tile,camera).stream().map(point->List.of(point[0],point[1],point[2])).toList();var result=new HashSet<String>();
        for(int i=0;i<tile.vertices().length;i+=FACE) {
            var face=tile.vertices();int at=i;var corners=java.util.stream.IntStream.range(0,4).mapToObj(corner->List.of(face[at+corner*8],face[at+corner*8+1],face[at+corner*8+2])).toList();
            if(Collections.indexOfSubList(points,corners)>=0)result.add((int)Math.signum(face[i+5])+" "+(int)Math.signum(face[i+6])+" "+(int)Math.signum(face[i+7]));
        }
        assertEquals(result.size()*4,points.size());return result;
    }
}
