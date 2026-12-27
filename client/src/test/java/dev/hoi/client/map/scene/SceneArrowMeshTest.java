package dev.hoi.client.map.scene;

import dev.hoi.client.map.scene.SceneArrowMesh.*;
import java.util.List;
import java.util.Optional;
import java.util.stream.DoubleStream;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SceneArrowMeshTest {
    private static final Look FRONT=new Look(1,1,1,0,3.2,.2,40,.25,3,0,1),FALLBACK=new Look(1.5,1.5,1,0,3,1,40,0,1,1,1),TRACE=new Look(.3,.3,1,0,1,1,1),MOVE=new Look(20.5,6,.4,19.5,0,.1,40);
    private static Path line(double... at){return Path.of(DoubleStream.iterate(0,i->i<at.length,i->i+2).map(i->at[(int)i]).toArray(),null,DoubleStream.iterate(1,i->i<at.length,i->i+2).map(i->at[(int)i]).toArray());}
    private static double cross(float[] v,int a,int b,double x,double z){return (v[b]-v[a])*(z-v[a+2])-(v[b+2]-v[a+2])*(x-v[a]);}
    private static double area(float[] v){double area=0;for(int quad=0;quad<v.length;quad+=32)for(int i=quad+8;i<quad+24;i+=8)area+=Math.abs(cross(v,quad,i,v[i+8],v[i+10]))/2;return area;}
    private static int covering(float[] v,double x,double z){
        int count=0;
        for(int quad=0;quad<v.length;quad+=32)for(int i=quad+8;i<quad+24;i+=8){double a=cross(v,quad,i,x,z),b=cross(v,i,i+8,x,z),c=cross(v,i+8,quad,x,z);if(a>0&&b>0&&c>0||a<0&&b<0&&c<0)count++;}
        return count;
    }
    @Test void linesRepeatTheirOwnPatternAcrossTwiceTheOriginalHalfWidth() {
        var v=SceneArrowMesh.vertices(line(0,0,8,0),FRONT,1,0,8,(x,z)->64+x/10);assertEquals(8*.5,area(v),1e-4);
        for(int quad=0;quad<v.length;quad+=32){
            double west=Math.min(v[quad],v[quad+16]),cell=Math.floor(west+1e-4);
            for(int i=quad;i<quad+32;i+=8){assertEquals(.25+v[i]/(3.2/4),v[i+3],1e-4);assertEquals(v[i+2]/.5+.5,v[i+4],.0011);assertEquals(64+(cell+.5)/10,v[i+1],1e-4);}
        }
        var trace=SceneArrowMesh.vertices(line(0,0,3,0,3,3),TRACE,1,0,6,(x,z)->64);
        for(int i=0;i<trace.length;i+=8){if(trace[i]<2.92)assertEquals(trace[i]*4,trace[i+3],1e-3);if(trace[i+2]>.08)assertEquals((3+trace[i+2])*4,trace[i+3],1e-3);}
    }
    @Test void wholeTeethFitEveryStraightRunAndCornersShowTheGapBetweenThem() {
        var v=SceneArrowMesh.vertices(line(0,0,1,0,1,2.3,4,2.3),FRONT,1,0,6.3,(x,z)->64);double end=0;
        for(int i=0;i<v.length;i+=8){if(v[i]>.75-1e-4&&Math.abs(v[i+2])<.25+1e-4)assertEquals(0,Math.IEEEremainder(v[i+3]-.25,1/3.),1e-4,v[i]+","+v[i+2]);if(v[i]==4)end=v[i+3];}
        assertEquals(.25+11/3.,end,1e-4);
    }
    @Test void labelsTryTheLongestStraightRunsAcrossTheMapFirst() {
        var stairs=line(0,0,2,0,2,7,5,7,5,8,6,8);var routes=SceneArrowMesh.straight(stairs,Integer.MAX_VALUE,(x,z)->64+z);
        assertArrayEquals(new double[]{3,2,1,7,1},routes.stream().mapToDouble(Path::length).toArray(),1e-9);assertArrayEquals(new double[]{71,71},routes.getFirst().y());
        assertArrayEquals(new double[]{3,2,7,1},SceneArrowMesh.straight(stairs,2,(x,z)->64).stream().mapToDouble(Path::length).toArray(),1e-9);
    }
    @Test void linesTurnRightAnglesWithoutAGapOrAnOverlap() {
        for(double[] turn:new double[][]{{0,0,4.5,0,4.5,4.5},{4.5,4.5,4.5,0,0,0}}){
            var v=SceneArrowMesh.vertices(line(turn),FALLBACK,1,0,9,(x,z)->64);assertEquals(9*.75,area(v),1e-4);
            for(double x=-.4871;x<5.3;x+=.0973)for(double z=-.5317;z<5;z+=.0973){
                boolean inside=x>0&&x<4.875&&Math.abs(z)<.375||Math.abs(x-4.5)<.375&&z>-.375&&z<4.5;assertEquals(inside?1:0,covering(v,x,z),x+","+z);
            }
        }
        var ring=SceneArrowMesh.vertices(line(0,0,3,0,3,3,0,3,0,0),FALLBACK,1,0,12,(x,z)->64);assertEquals(12*.75,area(ring),1e-4);assertEquals(1,covering(ring,-.2137,-.1719));
    }
    @Test void linesLieFlatOnEveryBlockAndSkipUnloadedGround() {
        var v=SceneArrowMesh.vertices(line(0,0,4,0,4,4),FRONT,1,0,8,(x,z)->z>2?Double.NaN:z<0?65:64);assertTrue(v.length>0);boolean high=false,low=false;
        for(int quad=0;quad<v.length;quad+=32){
            double north=Double.MAX_VALUE,south=-north;for(int i=quad;i<quad+32;i+=8){north=Math.min(north,v[i+2]);south=Math.max(south,v[i+2]);}
            assertTrue(south<=2+1e-4);for(int i=quad;i<quad+32;i+=8)assertEquals(south<=1e-4?65:64,v[i+1],1e-4);high|=south<=1e-4;low|=north>=-1e-4;
        }
        assertTrue(high&&low);assertEquals(0,SceneArrowMesh.vertices(line(3,3,3,3),FALLBACK,1,0,0,(x,z)->64).length);
    }
    @Test void arrowsNarrowTowardsAHeadThatUsesTheRightHalfOfTheTexture() {
        var path=line(0,0,20,0);var v=SceneArrowMesh.vertices(path,MOVE,1,0,20,(x,z)->64);double body=20-19.5/4,tip=(20.5-14.5*body/20)/2;float bodyU=0,headU=1,start=0,neck=0,head=0;
        for(int i=0;i<v.length;i+=8){
            if(v[i]<body-1e-4){bodyU=Math.max(bodyU,v[i+3]);assertTrue(v[i+4]>=.3f-1e-5&&v[i+4]<=.7f+1e-5);}if(v[i]>body+1e-4){headU=Math.min(headU,v[i+3]);head=Math.max(head,v[i+2]);}
            if(v[i]==0)start=Math.max(start,v[i+2]);if(Math.abs(v[i]-body)<1e-4&&v[i+4]<=.7f+1e-5&&v[i+4]>=.3f)neck=Math.max(neck,v[i+2]);
        }
        assertEquals(20.5/2*.4/2,start,1e-4);assertTrue(neck>=tip*.4/2-1e-4);assertEquals(tip/2,head,1e-4);assertTrue(bodyU<.5&&headU>.5);
    }
    @Test void shortPathsShrinkFromTheirSampleCountLikeTheOriginal() {
        assertEquals(.1+.9*17/40,MOVE.scale(17),1e-9);assertEquals(1,MOVE.scale(40));assertEquals(1,new Look(.5,.5,1,0,3.2,.2,0).scale(2));assertEquals(1,FALLBACK.scale(5));
    }
    @Test void anArrowAnswersTheMouseOnlyWhereNoIconLiesOverIt() {
        var pieces=List.of("old","below","above");
        assertEquals(Optional.of("above"),SceneArrowMesh.pointed(pieces,piece->!piece.equals("old"),false));assertEquals(Optional.of("old"),SceneArrowMesh.pointed(pieces,"old"::equals,false));
        assertEquals(Optional.empty(),SceneArrowMesh.pointed(pieces,piece->true,true));assertEquals(Optional.empty(),SceneArrowMesh.pointed(pieces,piece->false,false));
    }
    @Test void piecesCoverTheWholePathOnce() {
        var path=line(0,0,30,0,30,40);var areas=SceneArrowMesh.areas(path,FALLBACK,1);assertEquals(3,areas.length);double covered=0;
        for(int piece=0;piece<3;piece++){
            var v=SceneArrowMesh.vertices(path,FALLBACK,1,piece*32,Math.min(70,piece*32+32),(x,z)->64);covered+=area(v);
            for(int i=0;i<v.length;i+=8)assertTrue(areas[piece].contains(v[i],v[i+1],v[i+2]));
        }
        assertEquals(70*.75,covered,1e-3);assertEquals(0,SceneArrowMesh.areas(line(1,1,1,1),FALLBACK,1).length);
        assertArrayEquals(new double[]{4,33},path.nearest(34,3),1e-9);assertArrayEquals(new double[]{5,0},path.nearest(-3,-4),1e-9);
    }
    @Test void aPartOfAPathKeepsItsCornersAndItsLength() {
        var part=line(0,0,30,0,30,40).part(10,50);assertEquals(40,part.length(),1e-9);assertArrayEquals(new double[]{10,30,30},part.x(),1e-9);assertArrayEquals(new double[]{0,0,20},part.z(),1e-9);
        assertArrayEquals(new double[]{30,0,5},part.at(25),1e-9);
    }
    @Test void labelsRunAlongTheLongestPartOfASquareLineWithoutItsCorners() {
        var stairs=new double[82];for(int i=0;i<41;i++){stairs[i*2]=(i+1)/2;stairs[i*2+1]=-(i/2);}
        var routes=SceneArrowMesh.text(line(stairs),2.5,(x,z)->64);assertEquals(1,routes.size());var route=routes.getFirst();assertTrue(route.length()>20);
        for(int i=12;i<route.x().length-12;i++)assertEquals(-Math.PI/4,Math.atan2(route.z()[i]-route.z()[i-1],route.x()[i]-route.x()[i-1]),.15);
        var hook=SceneArrowMesh.text(line(0,0,20,0,20,4,10,4),0,(x,z)->64);assertEquals(2,hook.size());assertEquals(24,hook.getFirst().length(),.5);assertEquals(34,hook.getLast().length(),.01);
    }
    @Test void executingStripesMoveTowardsTheHeadAndRepeatAfterSixteenPhases() {
        assertEquals(0,SceneArrowMesh.phase(0,.1,4));double period=2*Math.PI/(25*Math.sqrt(.5))/.5;assertEquals(8,SceneArrowMesh.phase(period/2+1e-6,.1,4));assertEquals(0,SceneArrowMesh.phase(period+1e-6,.1,4));
        double shift=1/16.*2*Math.PI/(25*Math.sqrt(.5))/5;for(double along=.1;along<.9;along+=.05)assertEquals(SceneArrowMesh.stripe(along,.3,0),SceneArrowMesh.stripe(along+shift,.3,1/16.),1e-9);
    }
    @Test void stripesTooNarrowForTheScreenGiveWayToAnEvenBody() {
        for(double seconds:new double[]{0,.3,7})assertEquals(SceneArrowMesh.PHASES,SceneArrowMesh.phase(seconds,.1,3.99));
        var down=new Matrix4f().perspective((float)Math.toRadians(70),16/9f,.05f,1000).rotateX((float)Math.PI/2);double head=19.5/4,period=2*Math.PI/(25*Math.sqrt(.5))/5;
        for(double height:new double[]{14,56})for(double length:new double[]{5,12,60}){
            var path=Path.of(new double[]{0,length},new double[]{64,64},new double[]{0,0});var view=new View(down,new Vec3((length-head)/2,64+height,0),new Vector3f(0,-1,0),1280,720);
            assertEquals((length-head)*period*360/Math.tan(Math.toRadians(35))/height,SceneArrowMesh.stripeSize(view,path,MOVE,1),1e-2);
        }
        assertEquals(0,SceneArrowMesh.stripeSize(null,line(0,0,4,0),MOVE,1));
    }
}
