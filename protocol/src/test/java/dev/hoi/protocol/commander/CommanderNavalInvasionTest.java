package dev.hoi.protocol.commander;

import com.google.gson.Gson;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommanderNavalInvasionTest {
    private static CommanderNavalInvasion.Plan plan(String id){return new CommanderNavalInvasion.Plan(id,"army","1".repeat(64),"DRAFT",new CommanderNavalInvasion.Point(-1,2),new CommanderNavalInvasion.Point(3,4),List.of(CommanderNavalInvasion.Action.RESERVE),false,"§Y원문§!\n\n설명");}
    @Test void sourceControlsRoundTripWithoutChangingExistingContextWireFormat(){
        var view=new CommanderNavalInvasion.View(UUID.randomUUID().toString(),9,"KOR","hoi:atlas_army_kor",List.of(plan("plan")));var snapshot=CommanderNavalInvasion.Snapshot.of(view);
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),RegistryAccess.EMPTY);try{CommanderNavalInvasion.Snapshot.CODEC.encode(buffer,snapshot);assertEquals(view,CommanderNavalInvasion.Snapshot.CODEC.decode(buffer).view());assertEquals(0,buffer.readableBytes());}finally{buffer.release();}
    }
    @Test void malformedControlsAndOversizedCollectionsFail(){
        assertThrows(IllegalArgumentException.class,()->new CommanderNavalInvasion.Point(Double.NaN,0));
        var valid=plan("plan");var json=new Gson().toJsonTree(new CommanderNavalInvasion.View(UUID.randomUUID().toString(),0,"KOR","hoi:atlas_army_kor",List.of(valid))).getAsJsonObject();
        json.getAsJsonArray("plans").get(0).getAsJsonObject().addProperty("phase","TRANSIT");assertThrows(RuntimeException.class,()->new CommanderNavalInvasion.Snapshot(json.toString()).view());
        assertThrows(IllegalArgumentException.class,()->new CommanderNavalInvasion.View(UUID.randomUUID().toString(),0,"KOR","x",List.of(valid,valid)));
        assertThrows(IllegalArgumentException.class,()->new CommanderNavalInvasion.View(UUID.randomUUID().toString(),0,"KOR","x",java.util.stream.IntStream.range(0,129).mapToObj(i->plan("plan/"+i)).toList()));
        assertThrows(IllegalArgumentException.class,()->new CommanderNavalInvasion.Snapshot("한".repeat(90000)));
    }
    @Test void extraLandingPointsRoundTripAndOldPlansWithoutThemStayValid(){
        var base=plan("plan");var landings=List.of(new CommanderNavalInvasion.Point(5,6),new CommanderNavalInvasion.Point(7,8));
        var multi=new CommanderNavalInvasion.Plan(base.id(),base.army(),base.configuration(),base.phase(),base.departure(),base.target(),base.actions(),base.ready(),base.detail(),landings);
        var view=new CommanderNavalInvasion.View(UUID.randomUUID().toString(),3,"KOR","hoi:atlas_army_kor",List.of(multi));assertEquals(view,CommanderNavalInvasion.Snapshot.of(view).view());assertEquals(landings,CommanderNavalInvasion.Snapshot.of(view).view().plans().getFirst().landings());
        var json=new Gson().toJsonTree(new CommanderNavalInvasion.View(UUID.randomUUID().toString(),0,"KOR","hoi:atlas_army_kor",List.of(base))).getAsJsonObject();json.getAsJsonArray("plans").get(0).getAsJsonObject().remove("landings");
        assertEquals(List.of(),new CommanderNavalInvasion.Snapshot(json.toString()).view().plans().getFirst().landings());
        var many=java.util.stream.IntStream.range(0,64).mapToObj(i->new CommanderNavalInvasion.Point(i,i)).toList();
        assertThrows(IllegalArgumentException.class,()->new CommanderNavalInvasion.Plan(base.id(),base.army(),base.configuration(),base.phase(),base.departure(),base.target(),base.actions(),base.ready(),base.detail(),many));
    }
    @Test void arrowLabelRoundTripsAndOlderPlansWithoutItStayValid(){
        var base=plan("plan");var labelled=new CommanderNavalInvasion.Plan(base.id(),base.army(),base.configuration(),base.phase(),base.departure(),base.target(),base.actions(),base.ready(),base.detail(),List.of(),"후쿠오카 - 2개 사단 - 1 군","2개 사단",false);
        var view=new CommanderNavalInvasion.View(UUID.randomUUID().toString(),3,"KOR","hoi:atlas_army_kor",List.of(labelled));
        assertEquals(labelled,CommanderNavalInvasion.Snapshot.of(view).view().plans().getFirst());
        var json=new Gson().toJsonTree(view).getAsJsonObject();for(String key:List.of("label","brief"))json.getAsJsonArray("plans").get(0).getAsJsonObject().remove(key);
        assertEquals(base,new CommanderNavalInvasion.Snapshot(json.toString()).view().plans().getFirst());
        assertEquals("",base.label());
        assertThrows(IllegalArgumentException.class,()->new CommanderNavalInvasion.Plan(base.id(),base.army(),base.configuration(),base.phase(),base.departure(),base.target(),base.actions(),base.ready(),base.detail(),List.of(),"가".repeat(257)));
        assertThrows(IllegalArgumentException.class,()->new CommanderNavalInvasion.Plan(base.id(),base.army(),base.configuration(),base.phase(),base.departure(),base.target(),base.actions(),base.ready(),base.detail(),List.of(),"","가".repeat(257),false));
    }
    @Test void editedDraftFlagRoundTripsOnlyForDrafts(){
        var base=plan("plan");var edited=new CommanderNavalInvasion.Plan(base.id(),base.army(),base.configuration(),base.phase(),base.departure(),base.target(),base.actions(),base.ready(),base.detail(),List.of(),"후쿠오카 - 2개 사단 - 1 군","2개 사단",true);
        var view=new CommanderNavalInvasion.View(UUID.randomUUID().toString(),3,"KOR","hoi:atlas_army_kor",List.of(edited));
        assertTrue(CommanderNavalInvasion.Snapshot.of(view).view().plans().getFirst().editing());assertFalse(base.editing());
        var json=new Gson().toJsonTree(view).getAsJsonObject();json.getAsJsonArray("plans").get(0).getAsJsonObject().remove("editing");
        assertFalse(new CommanderNavalInvasion.Snapshot(json.toString()).view().plans().getFirst().editing());
        assertThrows(IllegalArgumentException.class,()->new CommanderNavalInvasion.Plan(base.id(),base.army(),base.configuration(),"RESERVED",base.departure(),base.target(),List.of(CommanderNavalInvasion.Action.LAUNCH,CommanderNavalInvasion.Action.UNRESERVE),base.ready(),base.detail(),List.of(),"","",true));
    }
}
