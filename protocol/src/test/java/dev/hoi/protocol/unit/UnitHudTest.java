package dev.hoi.protocol.unit;

import dev.hoi.protocol.unit.UnitHud.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.*;

class UnitHudTest {
    private static net.minecraft.network.RegistryFriendlyByteBuf buffer() {
        return new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
    }
    private static Counter row(String id,double ratio) {return new Counter(id,"KOR","infantry",2,-32,64,0,ratio,.5,0,Status.IDLE);}
    private static Counter row(String type,int count,int capitals,Status status,int entrenchment,int action,boolean attrition) {
        return new Counter("a","KOR",type,count,0,64,0,1,1,capitals,status,Allegiance.ENEMY,entrenchment,action,attrition,Counter.NO_COLOR);
    }
    private static Counter unknown(String type,int count,double organization,double strength,Status status,int entrenchment,int action,boolean attrition,int color) {
        return new Counter("a","KOR",type,count,-32,64,0,organization,strength,0,status,Allegiance.ENEMY,entrenchment,action,attrition,color);
    }
    private static Unit unit(String id) {return new Unit(id,3,0x123456,.5f,.25f,true,2,5,true);}
    private static List<Unit> units(int count) {return IntStream.range(0,count).mapToObj(i->unit("d"+i)).toList();}
    private static Counter own(String type,int count) {return new Counter("own","KOR",type,count,0,64,0,1,1,0,Status.IDLE).withAllegiance(Allegiance.OURS);}
    @Test void unknownArmyKeepsItsPlaceAndRelationAndNothingElse() {
        assertEquals(List.of(),own("infantry",2).withUnits(units(2)).concealed(0).units());
        var original=row("a",.7).withAllegiance(Allegiance.ENEMY).withPictures(true,2,5,true).withColor(0x123456);var hidden=original.concealed(3);
        assertEquals(unknown("unknown_3",0,0,0,Status.IDLE,0,Counter.NO_ACTION,false,Counter.NO_COLOR),hidden);
        assertTrue(hidden.unknown());assertFalse(original.unknown());assertFalse(hidden.navy()||hidden.air());
        assertEquals("a|unknown_3",hidden.key());assertEquals(22,IntStream.range(0,22).mapToObj(line->original.concealed(line).key()).distinct().count());
        for(var exposed:List.<Supplier<Counter>>of(()->unknown("infantry",0,0,0,Status.IDLE,0,1,false,-1),()->unknown("navy_carrier",0,0,0,Status.IDLE,0,1,false,-1),
                ()->unknown("unknown_0",1,0,0,Status.IDLE,0,1,false,-1),()->unknown("unknown_0",0,.1,0,Status.IDLE,0,1,false,-1),()->unknown("unknown_0",0,0,.1,Status.IDLE,0,1,false,-1),
                ()->unknown("unknown_0",0,0,0,Status.TRAINING,0,1,false,-1),()->unknown("unknown_0",0,0,0,Status.IDLE,1,1,false,-1),()->unknown("unknown_0",0,0,0,Status.IDLE,0,4,false,-1),
                ()->unknown("unknown_0",0,0,0,Status.IDLE,0,1,true,-1),()->unknown("unknown_0",0,0,0,Status.IDLE,0,1,false,0),
                ()->unknown("unknown_",0,0,0,Status.IDLE,0,1,false,-1),()->unknown("unknown_infantry",0,0,0,Status.IDLE,0,1,false,-1)))assertThrows(IllegalArgumentException.class,exposed::get);
    }
    @Test void groupColorIsAnRgbValueThatEveryKindOfCounterKeeps() {
        for(var counter:List.of(row("a",1),row("navy_carrier",3,1,Status.IDLE,0,1,false),row("air_fighter",3,0,Status.IDLE,0,1,false))) {
            assertEquals(Counter.NO_COLOR,counter.color());assertEquals(0,counter.withColor(0).color());
            assertEquals(0xffffff,counter.withColor(0xffffff).withAllegiance(Allegiance.ALLIED).color());
            for(int invalid:new int[]{-2,0x1000000}) {int color=invalid;assertThrows(IllegalArgumentException.class,()->counter.withColor(color));}
        }
        assertEquals(0x4080c0,row("a",1).withColor(0x4080c0).withPictures(true,2,5,true).color());
    }
    @Test void onlyArmyCountersCarryStatusPicturesWithinTheOriginalFrames() {
        assertEquals(12,row("infantry",1,0,Status.IDLE,2,12,true).action());assertEquals(0,row("infantry",1,0,Status.IDLE,0,0,false).action());
        for(int invalid:new int[]{-1,13}) {int action=invalid;assertThrows(IllegalArgumentException.class,()->row("infantry",1,0,Status.IDLE,0,action,false));}
        for(int invalid:new int[]{-1,3}) {int entrenchment=invalid;assertThrows(IllegalArgumentException.class,()->row("infantry",1,0,Status.IDLE,entrenchment,1,false));}
        assertEquals(1,row("navy_carrier",3,1,Status.TRAINING,0,1,false).capitals());
        assertThrows(IllegalArgumentException.class,()->row("navy_carrier",3,1,Status.IDLE,1,1,false));
        assertEquals(8,own("navy_carrier",3).withMission(8).action());
        assertThrows(IllegalArgumentException.class,()->row("navy_carrier",3,1,Status.IDLE,0,1,false).withAllegiance(Allegiance.ENEMY).withMission(8));
        assertThrows(IllegalArgumentException.class,()->own("navy_carrier",3).withMission(8).withAllegiance(Allegiance.OTHER));
        for(int mission:new int[]{0,11})assertThrows(IllegalArgumentException.class,()->own("navy_carrier",3).withMission(mission));
        assertThrows(IllegalArgumentException.class,()->own("air_fighter",3).withMission(8));
        assertThrows(IllegalArgumentException.class,()->row("air_fighter",3,0,Status.IDLE,0,4,false));
        assertThrows(IllegalArgumentException.class,()->row("infantry",3,1,Status.IDLE,0,1,false));
    }
    @Test void invalidPrivateCountersAreRejectedBeforePublication() {
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-.1,1.001})
            assertThrows(IllegalArgumentException.class,()->row("a",invalid));
        var counter=row("a",1);
        assertThrows(IllegalArgumentException.class,()->new Snapshot("bad dimension",List.of(counter)));
        assertThrows(IllegalArgumentException.class,()->new Snapshot("minecraft:overworld",List.of(counter,counter)));
        assertThrows(IllegalArgumentException.class,()->new Snapshot("minecraft:overworld",IntStream.range(0,513).mapToObj(i->row("u"+i,1)).toList()));
        assertEquals(4096,counter.distanceSquared(-96,64,0));
    }
    @Test void countersAndTooltipsRoundTripWithinBounds() {
        var snapshot=new Snapshot("hoi:atlas_army_1",List.of(row("a",.7).withPictures(true,0,0,true),row("b",1).withPictures(false,2,1,false).withAllegiance(Allegiance.OURS).withColor(0xffffff),row("c",.2).concealed(0),row("c",.3).concealed(1),
                row("navy_battleship",24,5,Status.FIGHTING,0,1,false).withColor(0),row("air_cas",100,0,Status.OPERATING,0,1,false)));
        var wire=buffer();Snapshot.CODEC.encode(wire,snapshot);assertEquals(snapshot,Snapshot.CODEC.decode(wire));assertEquals(0,wire.readableBytes());
        var full=new Snapshot("hoi:atlas_army_1",IntStream.range(0,512).mapToObj(i->row("u"+i,1)).toList());wire=buffer();Snapshot.CODEC.encode(wire,full);assertEquals(full,Snapshot.CODEC.decode(wire));
        var request=new UnitHudHover.Request(7,List.of(snapshot.counters().getFirst().key(),"unit/d0"),UnitHudHover.Part.ATTRITION,true);
        wire=buffer();UnitHudHover.Request.CODEC.encode(wire,request);assertEquals(request,UnitHudHover.Request.CODEC.decode(wire));
        var tooltip=new UnitHudHover.Tooltip(7,"§e제1보병사단§r (대한민국)","평균 조직력: §e100%§r");
        wire=buffer();UnitHudHover.Tooltip.CODEC.encode(wire,tooltip);assertEquals(tooltip,UnitHudHover.Tooltip.CODEC.decode(wire));
        assertThrows(IllegalArgumentException.class,()->new UnitHudHover.Request(-1,List.of("a|infantry"),UnitHudHover.Part.LIST,false));
        assertEquals(512,new UnitHudHover.Request(1,Collections.nCopies(512,"a|infantry"),UnitHudHover.Part.LIST,false).keys().size());
        for(var keys:List.of(List.<String>of(),List.of("a|infantry"," "),List.of("x".repeat(162)),Collections.nCopies(513,"a"),Collections.nCopies(200,"x".repeat(151))))
            assertThrows(IllegalArgumentException.class,()->new UnitHudHover.Request(1,keys,UnitHudHover.Part.LIST,false));
        var crowded=buffer();crowded.writeVarLong(1);crowded.writeVarInt(513);assertThrows(IllegalArgumentException.class,()->UnitHudHover.Request.CODEC.decode(crowded));
        assertThrows(IllegalArgumentException.class,()->new UnitHudHover.Tooltip(1,"x".repeat(32768),""));
    }
    @Test void unitsAndPlacesRoundTripAndCoverEveryRowOnce() {
        var fleet=new Counter("fleet","KOR","navy_carrier",3,0,64,0,1,1,1,Status.TRAINING,Allegiance.OURS,0,1,false,7);
        var rows=List.of(own("infantry",2).withUnits(units(2)).withColor(5),fleet.withUnits(units(1)),row("c",.2).concealed(0));
        var near=List.of(new Place(1.125,64,2,List.of(1,0)),new Place(-32,70.5,0,List.of(2)));var far=List.of(new Place(0,64,0,List.of(2,0,1)));
        var snapshot=new Snapshot("hoi:atlas_army_1",rows,66,List.of(near,near,far));
        var wire=buffer();Snapshot.CODEC.encode(wire,snapshot);assertEquals(snapshot,Snapshot.CODEC.decode(wire));assertEquals(0,wire.readableBytes());
        assertEquals(new Snapshot("hoi:atlas_army_1",rows),new Snapshot("hoi:atlas_army_1",rows,0,List.of()));
        for(var bad:List.<List<Integer>>of(List.of(0,1),List.of(0,1,1),List.of(0,1,2,2),List.of(0,1,3)))
            assertThrows(IllegalArgumentException.class,()->new Snapshot("hoi:atlas_army_1",rows,66,List.of(near,near,List.of(new Place(0,64,0,bad)))),bad.toString());
        for(int count:new int[]{1,2,4})assertThrows(IllegalArgumentException.class,()->new Snapshot("hoi:atlas_army_1",rows,66,Collections.nCopies(count,near)));
        assertThrows(IllegalArgumentException.class,()->new Snapshot("hoi:atlas_army_1",rows,Double.NaN,List.of()));
        for(var bad:List.<Supplier<Place>>of(()->new Place(Double.NaN,0,0,List.of(0)),()->new Place(0,Double.POSITIVE_INFINITY,0,List.of(0)),()->new Place(0,0,0,List.of())))assertThrows(IllegalArgumentException.class,bad::get);
        for(int size:new int[]{513,-1}){var crowded=buffer();crowded.writeUtf("hoi:atlas_army_1",128);crowded.writeVarInt(size);assertThrows(IllegalArgumentException.class,()->Snapshot.CODEC.decode(crowded));}
    }
    @Test void onlyOwnArmiesAndFleetsCarryTheirUnitsAndNeverMoreThanTheLimit() {
        assertEquals(units(2),own("infantry",2).withUnits(units(2)).withColor(1).withPictures(false,0,1,false).withAllegiance(Allegiance.OURS).units());
        for(var bad:List.<Supplier<Counter>>of(()->own("infantry",2).withUnits(units(1)),()->own("infantry",2).withUnits(units(3)),()->own("navy_carrier",2).withUnits(units(2)),()->own("air_fighter",1).withUnits(units(1)),
                ()->own("infantry",2).withUnits(units(2)).withAllegiance(Allegiance.OTHER),()->row("a",1).withUnits(units(2))))assertThrows(IllegalArgumentException.class,bad::get);
        for(var bad:List.<Supplier<Unit>>of(()->new Unit("d",-1,0,1,1,false,0,1,false),()->new Unit("d",0,-2,1,1,false,0,1,false),()->new Unit("d",0,0,1.1f,1,false,0,1,false),()->new Unit("d",0,0,1,Float.NaN,false,0,1,false),
                ()->new Unit("d",0,0,1,1,false,3,1,false),()->new Unit("d",0,0,1,1,false,0,13,false),()->new Unit("x".repeat(129),0,0,1,1,false,0,1,false)))assertThrows(IllegalArgumentException.class,bad::get);
        int most=UnitHud.MAX_UNITS;assertEquals(most,new Snapshot("hoi:atlas_army_1",List.of(own("infantry",most).withUnits(units(most)))).counters().getFirst().units().size());
        assertThrows(IllegalArgumentException.class,()->new Snapshot("hoi:atlas_army_1",List.of(own("infantry",most+1).withUnits(units(most+1)))));
    }
}
