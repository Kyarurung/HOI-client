package dev.hoi.protocol.commander;

import dev.hoi.protocol.map.MapAtlasScene;
import com.google.gson.Gson;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CommanderLandPlanOverlayTest {
    @Test void privatePagedGeometryRoundTripsAndRejectsInvalidCountryOrCoordinates() {
        var gson=new Gson();var page=new MapAtlasScene.Page(UUID.randomUUID(),"hoi:atlas_army_1",0,1,List.of(new MapAtlasScene.Box(1,65,2,.18f,.035f,5,.25f,MapAtlasScene.Material.STRIPES,0x23ffff00)));
        var overlay=new CommanderHudPayloads.PlanOverlay("KOR",page);assertEquals(overlay,gson.fromJson(gson.toJson(overlay),CommanderHudPayloads.PlanOverlay.class));
        assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.PlanOverlay("KOR/PRK",page));assertThrows(NullPointerException.class,()->new CommanderHudPayloads.PlanOverlay("KOR",null));
        var invalid=gson.toJsonTree(overlay).getAsJsonObject();invalid.getAsJsonObject("page").getAsJsonArray("boxes").get(0).getAsJsonObject().addProperty("sx",0);
        assertThrows(RuntimeException.class,()->gson.fromJson(invalid,CommanderHudPayloads.PlanOverlay.class));
        var clear=new CommanderHudPayloads.PlanOverlay("PRK",new MapAtlasScene.Page(UUID.randomUUID(),"hoi:atlas_army_1",0,1,List.of()));assertEquals(clear,gson.fromJson(gson.toJson(clear),CommanderHudPayloads.PlanOverlay.class));
    }
    @Test void movementUvIsBoundedAndSurvivesPayloadSerialization(){
        var q=new CommanderHudPayloads.MovementQuad(1,65,2,.9f,4,.4f,.125f,.5f,.8f,1);var page=new MapAtlasScene.Page(UUID.randomUUID(),"hoi:army",0,1,List.of());var packet=new CommanderHudPayloads.PlanOverlay("KOR",page,List.of(q));var gson=new Gson();assertEquals(packet,gson.fromJson(gson.toJson(packet),CommanderHudPayloads.PlanOverlay.class));
        assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.MovementQuad(0,0,0,1,1,0,.7f,0,.5f,1));assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.MovementQuad(0,0,0,1,1,0,0,0,Float.NaN,1));assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.PlanOverlay("KOR",page,Collections.nCopies(1025,q)));
    }

    @Test void movementGeometryRoundTripsThroughTheActualBoundedWireCodec(){
        var q=new CommanderHudPayloads.MovementQuad(-12,66,7,.9f,4,.4f,.125f,.5f,.8f,1);var page=new MapAtlasScene.Page(UUID.randomUUID(),"hoi:army",0,1,List.of(new MapAtlasScene.Box(1,65,2,1,.1f,4,0,MapAtlasScene.Material.STRIPES,0x23ffff00)));var packet=new CommanderHudPayloads.PlanOverlay("KOR",page,Collections.nCopies(1024,q));var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
        try{CommanderHudPayloads.PlanOverlay.CODEC.encode(buffer,packet);assertEquals(packet,CommanderHudPayloads.PlanOverlay.CODEC.decode(buffer));assertEquals(0,buffer.readableBytes());}finally{buffer.release();}
    }

    @Test void planLinesRoundTripOnEveryPageAndRejectBadData(){
        var spots=List.of(new CommanderHudPayloads.PlanSpot(-12.25f,7.5f),new CommanderHudPayloads.PlanSpot(-11,8),new CommanderHudPayloads.PlanSpot(3,-4));var lines=new ArrayList<CommanderHudPayloads.PlanLine>();for(var style:CommanderHudPayloads.PlanStyle.values())lines.add(new CommanderHudPayloads.PlanLine(style,style==CommanderHudPayloads.PlanStyle.MOVE?"한국 - 57개 사단 - 1 집단군":"",style==CommanderHudPayloads.PlanStyle.MOVE?"57개 사단":"",48,spots));
        var plan=new CommanderHudPayloads.PlanPresentation("plan/1","group/1","line/1",57,true,true,lines);assertEquals(lines.size()*3,plan.points());var page=new MapAtlasScene.Page(UUID.randomUUID(),"hoi:army",1,2,List.of());var packet=new CommanderHudPayloads.PlanOverlay("KOR",page,List.of(),List.of(plan));var buffer=new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),net.minecraft.core.RegistryAccess.EMPTY);
        try{CommanderHudPayloads.PlanOverlay.CODEC.encode(buffer,packet);assertEquals(packet,CommanderHudPayloads.PlanOverlay.CODEC.decode(buffer));assertEquals(0,buffer.readableBytes());}finally{buffer.release();}
        assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.PlanLine(CommanderHudPayloads.PlanStyle.FRONT,"","",48,spots.subList(0,1)));assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.PlanLine(CommanderHudPayloads.PlanStyle.FRONT,"","",48,Collections.nCopies(CommanderHudPayloads.PlanLine.POINT_LIMIT+1,spots.getFirst())));assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.PlanLine(CommanderHudPayloads.PlanStyle.FRONT,"","",1,spots));assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.PlanLine(CommanderHudPayloads.PlanStyle.FRONT,"","가".repeat(257),48,spots));
        assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.PlanSpot(Float.NaN,0));assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.PlanPoint(Float.NaN,0,0));assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.PlanPresentation("plan/1","group/1","",57,false,false,List.of()));assertThrows(IllegalArgumentException.class,()->new CommanderHudPayloads.PlanOverlay("KOR",page,List.of(),List.of(plan,plan)));
    }
}
