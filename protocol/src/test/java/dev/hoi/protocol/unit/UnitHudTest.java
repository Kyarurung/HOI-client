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
    @Test void unknownArmyKeepsItsPlaceAndRelationAndNothingElse() {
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
        assertThrows(IllegalArgumentException.class,()->row("air_fighter",3,0,Status.IDLE,0,4,false));
        assertThrows(IllegalArgumentException.class,()->row("infantry",3,1,Status.IDLE,0,1,false));
    }
    @Test void invalidPrivateCountersAreRejectedBeforePublication() {
        for(double invalid:new double[]{Double.NaN,Double.POSITIVE_INFINITY,-.1,1.001})
            assertThrows(IllegalArgumentException.class,()->row("a",invalid));
        var counter=row("a",1);
        assertThrows(IllegalArgumentException.class,()->new Snapshot("bad dimension",List.of(counter)));
        assertThrows(IllegalArgumentException.class,()->new Snapshot("minecraft:overworld",List.of(counter,counter)));
        assertThrows(IllegalArgumentException.class,()->new Snapshot("minecraft:overworld",IntStream.range(0,193).mapToObj(i->row("u"+i,1)).toList()));
        assertEquals(4096,counter.distanceSquared(-96,64,0));
    }
    @Test void countersAndTooltipsRoundTripWithinBounds() {
        var snapshot=new Snapshot("hoi:atlas_army_1",List.of(row("a",.7).withPictures(true,0,0,true),row("b",1).withPictures(false,2,1,false).withAllegiance(Allegiance.OURS).withColor(0xffffff),row("c",.2).concealed(0),row("c",.3).concealed(1),
                row("navy_battleship",24,5,Status.FIGHTING,0,1,false).withColor(0),row("air_cas",100,0,Status.OPERATING,0,1,false)));
        var wire=buffer();Snapshot.CODEC.encode(wire,snapshot);assertEquals(snapshot,Snapshot.CODEC.decode(wire));assertEquals(0,wire.readableBytes());
        var request=new UnitHudHover.Request(7,snapshot.counters().getFirst().key(),UnitHudHover.Part.ATTRITION);
        wire=buffer();UnitHudHover.Request.CODEC.encode(wire,request);assertEquals(request,UnitHudHover.Request.CODEC.decode(wire));
        var tooltip=new UnitHudHover.Tooltip(7,"§e제1보병사단§r (대한민국)","평균 조직력: §e100%§r");
        wire=buffer();UnitHudHover.Tooltip.CODEC.encode(wire,tooltip);assertEquals(tooltip,UnitHudHover.Tooltip.CODEC.decode(wire));
        assertThrows(IllegalArgumentException.class,()->new UnitHudHover.Request(-1,"a|infantry",UnitHudHover.Part.LIST));
        assertThrows(IllegalArgumentException.class,()->new UnitHudHover.Request(1," ",UnitHudHover.Part.LIST));
        assertThrows(IllegalArgumentException.class,()->new UnitHudHover.Request(1,"x".repeat(162),UnitHudHover.Part.LIST));
        assertThrows(IllegalArgumentException.class,()->new UnitHudHover.Tooltip(1,"x".repeat(32768),""));
    }
}
